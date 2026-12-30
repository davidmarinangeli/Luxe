package com.luxe.companion.scale

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.util.UUID

/**
 * The radio side of a scale already paired ([ScaleCheck] does that). Once paired it is always listening while the app is in front: a standing
 * connection request (Android waits for the scale with no scan of ours, so no location is needed on Android 10)
 * plus, where scanning is allowed, a scan that catches it sooner. Callbacks arrive on the main thread.
 */
@SuppressLint("MissingPermission")
class ScaleLink(private val context: Context, private val listener: Listener) {
    interface Listener {
        fun onConnected()
        fun onGone()
        fun onReading(r: ScaleReading)
    }

    private val main = Handler(Looper.getMainLooper())
    private val adapter get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    private var gatt: BluetoothGatt? = null
    private var scanning = false
    private var address: String? = null
    private var up = false
    private var kind: ScaleKind? = null
    private var reader: ScaleReader? = null

    val bluetoothOn get() = runCatching { adapter?.isEnabled == true }.getOrDefault(false)

    /** Android 10 and 11 hear no Bluetooth advertisement while location is off. */
    val locationMissing get() = Build.VERSION.SDK_INT < 31 &&
        !(context.getSystemService(Context.LOCATION_SERVICE) as LocationManager).isLocationEnabled

    private fun has(p: String) = context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private val canConnect get() = Build.VERSION.SDK_INT < 31 || has(Manifest.permission.BLUETOOTH_CONNECT)
    private val canScan get() = PERMISSIONS.all(::has)

    /** Wait for a scale already paired, however long it takes. */
    fun listen(mac: String) {
        if (address == mac && gatt != null) return
        close()
        address = mac
        await()
    }

    fun close() {
        main.removeCallbacksAndMessages(null)
        stopScan()
        drop()
        address = null
    }

    private fun await() {
        val mac = address ?: return
        if (!bluetoothOn || !canConnect) { main.postDelayed(::await, 5000); return }
        connect(mac, auto = true)
        scan()
    }

    private fun connect(mac: String, auto: Boolean) {
        drop()
        val device = runCatching { adapter?.getRemoteDevice(mac) }.getOrNull() ?: return
        gatt = runCatching { device.connectGatt(context, auto, callback, BluetoothDevice.TRANSPORT_LE) }.getOrNull()
        if (!auto) main.postDelayed(tooLong, 12_000)
    }

    /** Seen, but it did not answer: back to waiting. */
    private val tooLong = Runnable { if (!up) { drop(); main.postDelayed(::await, 500) } }

    private fun drop() {
        main.removeCallbacks(tooLong)
        up = false
        gatt?.let { g -> runCatching { g.disconnect() }; runCatching { g.close() } }
        gatt = null
    }

    private fun scan() {
        if (scanning || !canScan || !bluetoothOn) return
        val scanner = adapter?.bluetoothLeScanner ?: return
        val filter = listOf(ScanFilter.Builder().setDeviceAddress(address ?: return).build())
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_BALANCED).build()
        scanning = runCatching { scanner.startScan(filter, settings, scanCallback) }.isSuccess
    }

    private fun stopScan() {
        if (!scanning) return
        scanning = false
        runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(type: Int, r: ScanResult) { main.post { seen(r) } }
        override fun onScanFailed(code: Int) {
            // The standing request goes on without it; the scan is only quicker.
            main.post { scanning = false; if (!up) main.postDelayed({ if (!up) scan() }, 30_000) }
        }
    }

    private fun seen(r: ScanResult) {
        if (!scanning || up) return
        stopScan()
        connect(r.device.address, auto = false)
    }

    private fun subscribe(g: BluetoothGatt, k: ScaleKind) {
        val c = g.getService(k.service)?.getCharacteristic(k.notify)
        val d = c?.getDescriptor(CCCD) ?: return
        g.setCharacteristicNotification(c, true)
        val value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT >= 33) g.writeDescriptor(d, value) else { d.value = value; g.writeDescriptor(d) }
    }

    private val callback = object : BluetoothGattCallback() {
        private fun on(g: BluetoothGatt, block: () -> Unit) { main.post { if (g === gatt) block() } }

        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, state: Int) = on(g) {
            if (state == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                main.removeCallbacks(tooLong)
                stopScan()
                g.discoverServices()
            } else {
                val was = up
                drop()
                if (was) listener.onGone()
                main.postDelayed(::await, 1000)
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) = on(g) {
            val k = ScaleKind.entries.firstOrNull { g.getService(it.service)?.getCharacteristic(it.notify)?.getDescriptor(CCCD) != null }
            if (k == null) { drop(); main.postDelayed(::await, 5000); return@on }
            kind = k
            reader = k.reader()
            bondFirst(main, g.device, k) { if (g === gatt) subscribe(g, k) }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) = on(g) {
            if (status == BluetoothGatt.GATT_SUCCESS) { up = true; kind?.let { sayHello(g, it) }; listener.onConnected() }
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) =
            on(g) { if (up) reader?.read(value)?.forEach(listener::onReading) }

        @Deprecated("Android 12 and older")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            // Cloned here: the next message reuses the same object.
            @Suppress("DEPRECATION") onCharacteristicChanged(g, c, c.value?.clone() ?: return)
        }
    }

    companion object {
        private val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        /** What finding a scale asks for. */
        val PERMISSIONS: Array<String> = if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
}

/** Pairs with a scale that asks for it, then goes on ([then]); also after [BOND_MS], as some phones pair by themselves later. */
@SuppressLint("MissingPermission")
internal fun bondFirst(main: Handler, device: BluetoothDevice, kind: ScaleKind?, then: () -> Unit) {
    if (kind?.bonds != true || device.bondState == BluetoothDevice.BOND_BONDED) return then()
    runCatching { device.createBond() }
    var waited = 0L
    fun look() {
        waited += 300
        if (device.bondState == BluetoothDevice.BOND_BONDED || waited >= BOND_MS) then() else main.postDelayed(::look, 300)
    }
    main.postDelayed(::look, 300)
}

private const val BOND_MS = 15_000L

/** What a scale wants to hear once it is listened to ("weigh in grams"). */
@SuppressLint("MissingPermission")
internal fun sayHello(g: BluetoothGatt, k: ScaleKind) {
    val c = k.write?.let { g.getService(k.service)?.getCharacteristic(it) } ?: return
    val hello = k.hello ?: return
    val type = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
    @Suppress("DEPRECATION")
    if (Build.VERSION.SDK_INT >= 33) g.writeCharacteristic(c, hello, type) else { c.writeType = type; c.value = hello; g.writeCharacteristic(c) }
}
