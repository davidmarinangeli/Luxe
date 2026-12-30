package com.luxe.scalelab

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
import android.os.SystemClock
import java.util.UUID

/** A device heard while scanning. */
data class Heard(
    val address: String,
    val name: String?,
    val rssi: Int,
    val services: List<String>,
    val connectable: Boolean,
    val lastSeen: Long,
)

enum class Link { OFF, CONNECTING, READING, READY, LOST }

/**
 * The Bluetooth side: hears every advertisement, connects to one device, lists all it offers, subscribes to
 * everything that can speak and reads everything readable. Every byte in or out goes to the log.
 * Callbacks come on Binder threads and are moved to the main thread, in order.
 */
@SuppressLint("MissingPermission")
class ScaleLink(private val context: Context, private val log: LabLog, private val listener: Listener) {
    interface Listener {
        fun onHeard(device: Heard)
        fun onLink(state: Link)
        /** A message from the scale; [key] names its source and kind. */
        fun onFrame(key: String, bytes: ByteArray)
        fun onScanFailed(code: Int)
    }

    private val main = Handler(Looper.getMainLooper())
    private val adapter get() = (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
    private var gatt: BluetoothGatt? = null
    private var scanning = false
    /** The scale once chosen: from then on only its advertisements are recorded, all of them. */
    private var target: String? = null
    private val lastAdvert = HashMap<String, Pair<String, Long>>()

    val bluetoothOn get() = adapter?.isEnabled == true

    // ---- scanning

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) { main.post { heard(result) } }
        override fun onBatchScanResults(results: List<ScanResult>) { main.post { results.forEach(::heard) } }
        override fun onScanFailed(errorCode: Int) {
            main.post {
                scanning = false
                log.add("SCAN_FAILED", "code=$errorCode")
                listener.onScanFailed(errorCode)
            }
        }
    }

    fun startScan() {
        if (scanning) return
        val scanner = adapter?.bluetoothLeScanner ?: return log.add("SCAN", "no scanner")
        log.add("SCAN", "start")
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        runCatching { scanner.startScan(null, settings, scanCallback) }
            .onSuccess { scanning = true }
            .onFailure { log.add("SCAN_FAILED", it.toString()); listener.onScanFailed(-1) }
    }

    fun stopScan() {
        if (!scanning) return
        scanning = false
        log.add("SCAN", "stop")
        runCatching { adapter?.bluetoothLeScanner?.stopScan(scanCallback) }
    }

    private fun heard(r: ScanResult) {
        val address = r.device.address
        if (target != null && target != address) return
        val record = r.scanRecord
        val bytes = record?.bytes ?: ByteArray(0)
        // The buffer is padded with zeros to 62 bytes: cut it after the last field.
        val data = bytes.copyOf(advertLength(bytes))
        val hex = data.hex()
        val now = SystemClock.elapsedRealtime()
        val name = record?.deviceName ?: runCatching { r.device.name }.getOrNull()
        val connectable = Build.VERSION.SDK_INT < 26 || r.isConnectable
        val last = lastAdvert[address]
        // Neighbours repeat themselves many times a second; the chosen scale is kept whole.
        if (address == target || last == null || last.first != hex || now - last.second > 5000) {
            lastAdvert[address] = hex to now
            log.add("ADV", "$address rssi=${r.rssi} connectable=$connectable name=${name ?: "-"} $hex")
        }
        listener.onHeard(Heard(address, name, r.rssi, record?.serviceUuids.orEmpty().map { it.uuid.short() }, connectable, now))
        if (address == target) {
            // Some scales never talk over a connection: the weight is inside the advertisement.
            val maker = record?.manufacturerSpecificData
            if (maker != null) for (i in 0 until maker.size()) listener.onFrame("adv-mfr", le16(maker.keyAt(i)) + maker.valueAt(i))
            record?.serviceData?.forEach { (uuid, value) -> listener.onFrame("adv-${uuid.uuid.short()}", value) }
        }
    }

    private fun le16(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte())

    // ---- connection

    private class Op(val name: String, val run: (BluetoothGatt) -> Boolean)

    // Android does one GATT operation at a time and drops the others without a word: they wait here.
    private val ops = ArrayDeque<Op>()
    private var current: Op? = null
    private val opTimeout = Runnable { current?.let { log.add("TIMEOUT", it.name) }; done() }

    private fun enqueue(op: Op) { ops.addLast(op); next() }

    private fun next() {
        if (current != null) return
        val g = gatt ?: return
        val op = ops.removeFirstOrNull() ?: return
        current = op
        main.postDelayed(opTimeout, 4000)
        val started = runCatching { op.run(g) }.getOrElse { log.add("ERROR", "${op.name} $it"); false }
        if (!started) { log.add("REFUSED", op.name); done() }
    }

    private fun done() {
        main.removeCallbacks(opTimeout)
        current = null
        next()
    }

    private fun clearOps() { ops.clear(); main.removeCallbacks(opTimeout); current = null }

    private val connectTimeout = Runnable {
        log.add("CONNECT_TIMEOUT")
        dropGatt()
        listener.onLink(Link.LOST)
    }

    fun connect(address: String) {
        target = address
        dropGatt()
        listener.onLink(Link.CONNECTING)
        log.add("CONNECT", address)
        main.postDelayed(connectTimeout, 15000)
        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull()
        gatt = runCatching { device?.connectGatt(context, false, callback, BluetoothDevice.TRANSPORT_LE) }
            .onFailure { log.add("ERROR", "connect $it") }.getOrNull()
        if (gatt == null) { main.removeCallbacks(connectTimeout); listener.onLink(Link.LOST) }
    }

    /** Stay out of the connection and only hear what the scale advertises. */
    fun listenOnly() {
        log.add("LISTEN_ONLY", target ?: "-")
        dropGatt()
        listener.onLink(Link.OFF)
        startScan()
    }

    fun forget() {
        log.add("FORGET", target ?: "-")
        dropGatt()
        target = null
        listener.onLink(Link.OFF)
    }

    fun close() { stopScan(); dropGatt() }

    private fun dropGatt() {
        clearOps()
        main.removeCallbacks(connectTimeout)
        gatt?.let { g -> runCatching { g.disconnect() }; runCatching { g.close() } }
        gatt = null
    }

    private val callback = object : BluetoothGattCallback() {
        private fun on(g: BluetoothGatt, block: () -> Unit) { main.post { if (g === gatt) block() } }

        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) = on(g) {
            log.add("LINK", "status=$status state=$newState")
            main.removeCallbacks(connectTimeout)
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                listener.onLink(Link.READING)
                enqueue(Op("discover") { it.discoverServices() })
            } else {
                dropGatt()
                listener.onLink(Link.LOST)
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) = on(g) {
            log.add("SERVICES", "status=$status count=${g.services.size}")
            explore(g)
            done()
        }

        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, status: Int) = on(g) {
            log.add("READ", "${name(c)} status=$status ${value.hex()} ${printable(value)}")
            done()
        }

        @Deprecated("Android 12 and older")
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            @Suppress("DEPRECATION") onCharacteristicRead(g, c, c.value?.clone() ?: ByteArray(0), status)
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) = on(g) {
            log.add("NOTIFY", "${name(c)} ${value.hex()}")
            listener.onFrame(name(c), value)
        }

        @Deprecated("Android 12 and older")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            // Cloned here: the next message reuses the same object.
            @Suppress("DEPRECATION") onCharacteristicChanged(g, c, c.value?.clone() ?: ByteArray(0))
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) = on(g) {
            log.add("SUBSCRIBED", "${name(d.characteristic)} status=$status")
            done()
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) = on(g) {
            log.add("WRITTEN", "${name(c)} status=$status")
            done()
        }

        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) = on(g) {
            log.add("MTU", "$mtu status=$status")
            // The scale may ask for it on its own, while something else is running.
            if (current?.name?.startsWith("mtu") == true) done()
        }
    }

    private fun name(c: BluetoothGattCharacteristic) = "${c.service?.uuid?.short() ?: "?"}/${c.uuid.short()}"

    private fun printable(b: ByteArray) = String(b, Charsets.US_ASCII).takeIf { s -> s.isNotEmpty() && s.all { it in ' '..'~' } }?.let { "\"$it\"" } ?: ""

    private fun explore(g: BluetoothGatt) {
        val all = g.services.flatMap { s ->
            log.add("SERVICE", s.uuid.toString())
            s.characteristics.onEach { c ->
                log.add("CHAR", "${name(c)} ${c.uuid} props=${props(c.properties)} descriptors=${c.descriptors.joinToString(",") { it.uuid.short() }}")
            }
        }
        // Listen first: a scale that wants a greeting may hang up while we are still reading.
        all.filter { it.properties and (NOTIFY or INDICATE) != 0 }.forEach(::subscribe)
        enqueue(Op("ready") { main.post { log.add("READY"); listener.onLink(Link.READY); done() }; true })
        all.filter { it.properties and BluetoothGattCharacteristic.PROPERTY_READ != 0 }
            .forEach { c -> enqueue(Op("read ${name(c)}") { it.readCharacteristic(c) }) }
    }

    @Suppress("DEPRECATION")
    private fun subscribe(c: BluetoothGattCharacteristic) = enqueue(Op("subscribe ${name(c)}") { g ->
        g.setCharacteristicNotification(c, true)
        val d = c.getDescriptor(CCCD)
        if (d == null) { log.add("NO_CCCD", name(c)); false } else {
            val value = if (c.properties and NOTIFY != 0) BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            if (Build.VERSION.SDK_INT >= 33) g.writeDescriptor(d, value) == 0 else { d.value = value; g.writeDescriptor(d) }
        }
    })

    private fun props(p: Int) = listOf(
        BluetoothGattCharacteristic.PROPERTY_READ to "read", BluetoothGattCharacteristic.PROPERTY_WRITE to "write",
        BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE to "writeNR", NOTIFY to "notify", INDICATE to "indicate",
        BluetoothGattCharacteristic.PROPERTY_BROADCAST to "broadcast",
    ).filter { p and it.first != 0 }.joinToString("+") { it.second }

    // ---- commands

    private fun find(uuid: String) = gatt?.services?.flatMap { it.characteristics }?.firstOrNull { it.uuid.short().equals(uuid, true) }

    /**
     * The one greeting we know that does no harm: "show grams" of the Lefu / Futula family (from
     * Beanconqueror), and only when the scale has that family's pair of characteristics.
     */
    fun wake(): Boolean {
        val known = find("fff1") != null && find("fff4") != null
        log.add("WAKE", "lefu=$known")
        return known && command("fff1 fd000400000000000000f9")
    }

    /** "fff1 fd0004…" writes those bytes there, "mtu 185" asks for longer messages. One command per line. */
    fun command(text: String): Boolean = text.lines().map { it.trim() }.filter { it.isNotEmpty() }.map(::one).let { r -> r.isNotEmpty() && r.all { it } }

    private fun one(line: String): Boolean {
        val where = line.substringBefore(' ')
        val rest = line.substringAfter(' ', "")
        if (gatt == null) { log.add("COMMAND", "not connected: $line"); return false }
        if (where.equals("mtu", true)) {
            val mtu = rest.trim().toIntOrNull()?.takeIf { it in 23..517 } ?: return false
            log.add("COMMAND", line)
            enqueue(Op("mtu $mtu") { it.requestMtu(mtu) })
            return true
        }
        val c = find(where)
        val bytes = parseHex(rest)
        if (c == null || bytes == null) { log.add("COMMAND", "not valid: $line"); return false }
        enqueue(Op("write ${name(c)}") { g -> log.add("WRITE", "${name(c)} ${bytes.hex()}"); write(g, c, bytes) })
        return true
    }

    @Suppress("DEPRECATION")
    private fun write(g: BluetoothGatt, c: BluetoothGattCharacteristic, bytes: ByteArray): Boolean {
        val type = if (c.properties and BluetoothGattCharacteristic.PROPERTY_WRITE != 0) BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        else BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        if (Build.VERSION.SDK_INT >= 33) return g.writeCharacteristic(c, bytes, type) == 0
        c.writeType = type
        c.value = bytes
        return g.writeCharacteristic(c)
    }

    companion object {
        private const val NOTIFY = BluetoothGattCharacteristic.PROPERTY_NOTIFY
        private const val INDICATE = BluetoothGattCharacteristic.PROPERTY_INDICATE
        private val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

        /** Length of the advertisement without its padding: fields are [length][type][data]. */
        fun advertLength(b: ByteArray): Int {
            var i = 0
            while (i < b.size) {
                val n = b[i].toInt() and 0xff
                if (n == 0) {
                    // The scan response starts at byte 31 when the first part is shorter.
                    if (i < 31 && b.size > 31 && b[31].toInt() != 0) { i = 31; continue }
                    break
                }
                if (i + 1 + n > b.size) return b.size
                i += 1 + n
            }
            return i
        }
    }
}
