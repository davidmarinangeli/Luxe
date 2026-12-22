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
 * The radio side of the scale. Once paired it is always listening while the app is in front: a standing
 * connection request (Android waits for the scale with no scan of ours, so no location is needed on Android 10)
 * plus, where scanning is allowed, a scan that catches it sooner. Callbacks arrive on the main thread.
 */
@SuppressLint("MissingPermission")
class ScaleLink(private val context: Context, private val listener: Listener) {
    interface Listener {
        /** Pairing found it: remember [address]. */
        fun onFound(address: String)
        fun onConnected()
        fun onGone()
        fun onBytes(bytes: ByteArray)
    }

    private val main = Handler(Looper.getMainLooper())
    private val adapter get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    private var gatt: BluetoothGatt? = null
    private var scanning = false
    private var address: String? = null
    private var pairing = false
    private var up = false

    val bluetoothOn get() = runCatching { adapter?.isEnabled == true }.getOrDefault(false)

    /** Android 10 and 11 hear no Bluetooth advertisement while location is off. */
    val locationMissing get() = Build.VERSION.SDK_INT < 31 &&
        !(context.getSystemService(Context.LOCATION_SERVICE) as LocationManager).isLocationEnabled

    private fun has(p: String) = context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private val canConnect get() = Build.VERSION.SDK_INT < 31 || has(Manifest.permission.BLUETOOTH_CONNECT)
    private val canScan get() = PERMISSIONS.all(::has)

    fun pair() {
        close()
        pairing = true
        scan()
    }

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
        pairing = false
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
        // Paired: only its address, gently. Pairing: every name, since the scale pads its own with spaces.
        val filter = address?.let { listOf(ScanFilter.Builder().setDeviceAddress(it).build()) }
        val mode = if (pairing) ScanSettings.SCAN_MODE_LOW_LATENCY else ScanSettings.SCAN_MODE_BALANCED
        scanning = runCatching { scanner.startScan(filter, ScanSettings.Builder().setScanMode(mode).build(), scanCallback) }.isSuccess
    }

    private fun stopScan() {
        if (!scanning) return
        scanning = false
        runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(type: Int, r: ScanResult) { main.post { seen(r) } }
        override fun onScanFailed(code: Int) { main.post { scanning = false } }
    }

    private fun seen(r: ScanResult) {
        if (!scanning || up) return
        val name = r.scanRecord?.deviceName ?: runCatching { r.device.name }.getOrNull()
        if (pairing) {
            if (!NScale.isScale(name)) return
            pairing = false
            address = r.device.address
            listener.onFound(r.device.address)
        }
        stopScan()
        connect(r.device.address, auto = false)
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
            val c = g.getService(NScale.SERVICE)?.getCharacteristic(NScale.NOTIFY)
            val d = c?.getDescriptor(CCCD)
            if (c == null || d == null) { drop(); main.postDelayed(::await, 5000); return@on }
            g.setCharacteristicNotification(c, true)
            val value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            @Suppress("DEPRECATION")
            if (Build.VERSION.SDK_INT >= 33) g.writeDescriptor(d, value) else { d.value = value; g.writeDescriptor(d) }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) = on(g) {
            if (status == BluetoothGatt.GATT_SUCCESS) { up = true; listener.onConnected() }
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) =
            on(g) { if (up) listener.onBytes(value) }

        @Deprecated("Android 12 and older")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            // Cloned here: the next message reuses the same object.
            @Suppress("DEPRECATION") onCharacteristicChanged(g, c, c.value?.clone() ?: return)
        }
    }

    companion object {
        private val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        /** What pairing asks for. */
        val PERMISSIONS: Array<String> = if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }
}
