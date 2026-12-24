package com.luxe.companion.scale

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.util.UUID

/**
 * The radio of [ScaleCheck]: hears every Bluetooth device nearby, connects to the one picked and listens to everything it
 * sends. It only listens: nothing is written to an unknown scale but the request to be told. A scale that gives a known name is
 * paired with, or told to use grams, where its kind needs it.
 */
@SuppressLint("MissingPermission")
class ScaleProbe(private val context: Context) : ScaleCheck.Radio {
    lateinit var check: ScaleCheck

    private val main = Handler(Looper.getMainLooper())
    private val adapter get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    private var gatt: BluetoothGatt? = null
    private var scanning = false
    private var failures = 0
    private var kind: ScaleKind? = null

    override fun scan() {
        close()
        // A scale another app on this phone is holding advertises nothing, but its connection can be shared.
        runCatching {
            (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).getConnectedDevices(BluetoothProfile.GATT)
                .firstOrNull { ScaleKind.named(it.name) != null }
        }.getOrNull()?.let { return check.heard(it.address, it.name, 0) }
        start(0)
    }

    /** Android sometimes refuses to start a scan. A moment later it often agrees; if not, only restarting Bluetooth helps. */
    private fun start(tries: Int) {
        failures = tries
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        scanning = true
        runCatching { adapter!!.bluetoothLeScanner!!.startScan(null, settings, scanCallback) }.onFailure { refused() }
    }

    private fun refused() {
        if (!scanning) return
        scanning = false
        if (failures < RETRY_MS.size) main.postDelayed({ start(failures + 1) }, RETRY_MS[failures]) else check.deaf()
    }

    override fun connect(address: String) {
        close()
        gatt = runCatching { adapter!!.getRemoteDevice(address).connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE) }.getOrNull()
        if (gatt == null) check.lost() else main.postDelayed(::fail, CONNECT_MS)
    }

    override fun close() {
        main.removeCallbacksAndMessages(null)
        queue.clear()
        if (scanning) runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
        scanning = false
        gatt?.let { g -> runCatching { g.disconnect() }; runCatching { g.close() } }
        gatt = null
    }

    private fun fail() { close(); check.lost() }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(type: Int, r: ScanResult) {
            val name = r.scanRecord?.deviceName ?: runCatching { r.device.name }.getOrNull()
            main.post { if (scanning) check.heard(r.device.address, name, r.rssi) }
        }
        override fun onScanFailed(code: Int) { main.post(::refused) }
    }

    /** Android does one request at a time and drops the others without a word: they wait here. */
    private val queue = ArrayDeque<BluetoothGattCharacteristic>()

    private fun next(g: BluetoothGatt) {
        while (true) {
            val c = queue.removeFirstOrNull() ?: return kind.let { if (it != null) sayHello(g, it) }
            val d = c.getDescriptor(CCCD) ?: continue
            g.setCharacteristicNotification(c, true)
            val value = if (c.properties and NOTIFY != 0) BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            @Suppress("DEPRECATION")
            val asked = if (Build.VERSION.SDK_INT >= 33) g.writeDescriptor(d, value) == 0 else { d.value = value; g.writeDescriptor(d) }
            if (asked) return
        }
    }

    private fun name(c: BluetoothGattCharacteristic) = "${short(c.service.uuid)}/${short(c.uuid)}"

    private val callback = object : BluetoothGattCallback() {
        private fun on(g: BluetoothGatt, block: () -> Unit) { main.post { if (g === gatt) block() } }

        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, state: Int) = on(g) {
            if (state == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                main.removeCallbacksAndMessages(null)
                main.postDelayed(::fail, CONNECT_MS)
                g.discoverServices()
            } else fail()
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) = on(g) {
            val all = g.services.flatMap { it.characteristics }
            all.forEach { check.offered("${name(it)} ${it.properties.toString(16)}") }
            queue += all.filter { it.properties and (NOTIFY or BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0 }
            kind = ScaleKind.named(check.picked?.name)
            main.removeCallbacksAndMessages(null)
            bondFirst(main, g.device, kind) {
                if (g === gatt) { main.postDelayed({ check.waited() }, LISTEN_MS); next(g) }
            }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) = on(g) { next(g) }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) = on(g) { check.frame(name(c), value) }

        @Deprecated("Android 12 and older")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            // Cloned here: the next message reuses the same object.
            @Suppress("DEPRECATION") onCharacteristicChanged(g, c, c.value?.clone() ?: return)
        }
    }

    companion object {
        private val RETRY_MS = longArrayOf(1_000, 3_000)
        private const val CONNECT_MS = 15_000L
        /** Long enough to put something on it: some scales only speak when the weight changes. */
        private const val LISTEN_MS = 15_000L
        private const val NOTIFY = BluetoothGattCharacteristic.PROPERTY_NOTIFY
        private val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        /** "ffb2" for the standard ones, the whole id for a maker's own. */
        fun short(u: UUID): String = u.toString().let { if (it.startsWith("0000") && it.endsWith("-0000-1000-8000-00805f9b34fb")) it.substring(4, 8) else it }
    }
}
