package com.luxe.scalelab

import android.app.Application
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration
import java.util.UUID

/** A pretend Lefu scale: connect, subscribe, weigh, lose it, find it again, export. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 34], application = Application::class)
class ScaleLinkTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private fun uuid(s: String) = UUID.fromString("0000$s-0000-1000-8000-00805f9b34fb")
    private fun idle(ms: Long = 0) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    private val notify = BluetoothGattCharacteristic(uuid("fff4"), BluetoothGattCharacteristic.PROPERTY_NOTIFY, 0).apply {
        addDescriptor(BluetoothGattDescriptor(uuid("2902"), 0x11))
    }
    private val write = BluetoothGattCharacteristic(uuid("fff1"), BluetoothGattCharacteristic.PROPERTY_WRITE, 0x10)

    private fun gatt(): BluetoothGatt {
        val adapter = app.getSystemService(BluetoothManager::class.java).adapter
        return shadowOf(adapter.getRemoteDevice(ADDRESS)).bluetoothGatts.last()
    }

    private fun message(grams: Double): ByteArray {
        val v = Math.round(Math.abs(grams) * 10).toInt()
        return byteArrayOf(0xcf.toByte(), 0, 0, v.toByte(), (v shr 8).toByte(), if (grams < 0) 1 else 0, 0, 0, 0)
    }

    @Suppress("DEPRECATION")
    private fun say(cb: BluetoothGattCallback, g: BluetoothGatt, grams: Double) {
        if (android.os.Build.VERSION.SDK_INT >= 33) cb.onCharacteristicChanged(g, notify, message(grams))
        else { notify.value = message(grams); cb.onCharacteristicChanged(g, notify) }
        idle(100)
    }

    @Test fun wholeSession() {
        val vm = LabViewModel(app)
        vm.pick(Heard(ADDRESS, "Kitchen", -40, listOf("fff0"), true, 0))
        idle(100)
        var g = gatt()
        val service = BluetoothGattService(uuid("fff0"), 0).apply { addCharacteristic(notify); addCharacteristic(write) }
        shadowOf(g).addDiscoverableService(service)
        val cb = shadowOf(g).gattCallback
        cb.onConnectionStateChange(g, 0, 2)
        idle(100)
        // The shadow answers the discovery; the descriptor write is answered here if it did not.
        idle(5000)
        assertEquals(Link.READY, vm.state.link)

        for (w in listOf(0.0, 7.5, 212.3, 468.9, 1504.6, 0.0, -212.3)) { say(cb, g, w); vm.save(w) }
        assertTrue(vm.state.solved)
        say(cb, g, 33.3)
        assertEquals(33.3, vm.state.reading!!, 0.01)
        say(cb, g, -12.4)
        assertEquals(-12.4, vm.state.reading!!, 0.01)
        assertEquals("unit", vm.state.current.id)
        assertTrue(vm.command("fff1 fd32"))
        assertTrue(!vm.command("fff9 00"))
        idle(5000)

        cb.onConnectionStateChange(g, 8, 0)
        idle(100)
        assertEquals(Link.LOST, vm.state.link)
        idle(3100)
        assertEquals(Link.CONNECTING, vm.state.link)
        assertTrue(gatt() !== g)

        val text = vm.log.export().readText()
        println(text)
        for (want in listOf("CHAR\tfff0/fff4", "SUBSCRIBED\tfff0/fff4 status=0", "NOTIFY\tfff0/fff4 cf0000", "WEIGHT\tstep=heavy shown=1504.6 unit=g", "WRITE\tfff0/fff1 fd32", "LINK\tstatus=8 state=0"))
            assertTrue(want, want in text)
    }

    /** A scale that never lets anyone in ends up being listened to. */
    @Test fun fallsBackToListening() {
        val vm = LabViewModel(app)
        vm.pick(Heard(ADDRESS, null, -40, emptyList(), false, 0))
        idle(100)
        repeat(3) { gatt().let { g -> shadowOf(g).gattCallback.onConnectionStateChange(g, 133, 0) }; idle(3100) }
        assertTrue(vm.state.listening)
        idle(10000)
        assertTrue(vm.state.silent)
        assertNotNull(vm.log.export())
    }

    companion object { const val ADDRESS = "AA:BB:CC:DD:EE:01" }
}
