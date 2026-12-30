package com.luxe.scalelab

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.location.LocationManagerCompat

class MainActivity : ComponentActivity() {
    private val vm: LabViewModel by viewModels()
    private var blocked by mutableStateOf<Blocked?>(null)

    private val needed = if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    private fun granted() = needed.all { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }

    private val askPermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.log.add("PERMISSION", it.toString())
        if (granted()) search() else blocked = Blocked.PERMISSION
    }
    private val askSwitch = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { search() }

    private val saveCopy = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { to: Uri? ->
        if (to == null) return@registerForActivityResult
        val ok = runCatching {
            contentResolver.openOutputStream(to)!!.use { o -> vm.log.export().inputStream().use { it.copyTo(o) } }
        }.isSuccess
        Toast.makeText(this, if (ok) R.string.saved_copy else R.string.save_copy_failed, Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        // The scan stops when the screen goes off.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            LabApp(
                state = vm.state,
                blocked = blocked,
                on = Actions(
                    search = ::search, unblock = ::unblock, pick = vm::pick, wrongScale = vm::wrongScale, wake = vm::wake,
                    listen = vm::listenOnly, save = vm::save, skip = vm::skip, note = { vm.note(it) }, offDone = vm::offDone, back = vm::back,
                    another = vm::another, export = ::export, saveCopy = { saveCopy.launch("bilancia.txt") }, command = vm::command,
                ),
            )
        }
    }

    private fun locationOff() = Build.VERSION.SDK_INT < 31 &&
        !LocationManagerCompat.isLocationEnabled(getSystemService(LOCATION_SERVICE) as LocationManager)

    private fun search() {
        blocked = when {
            !granted() -> { askPermission.launch(needed); return }
            !vm.bluetoothOn -> Blocked.BLUETOOTH
            locationOff() -> Blocked.LOCATION
            else -> null
        }
        if (blocked == null) vm.scan()
    }

    private fun unblock() {
        val intent = when (blocked) {
            Blocked.PERMISSION -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            Blocked.BLUETOOTH -> Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            Blocked.LOCATION -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
            null -> return
        }
        runCatching { askSwitch.launch(intent) }.onFailure { vm.log.add("ERROR", "settings $it") }
    }

    private fun export() {
        runCatching {
            val uri = FileProvider.getUriForFile(this, "$packageName.files", vm.log.export())
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            send.clipData = ClipData.newRawUri(null, uri)
            startActivity(Intent.createChooser(send, getString(R.string.export)))
        }.onFailure {
            vm.log.add("ERROR", "export $it")
            Toast.makeText(this, R.string.export_failed, Toast.LENGTH_LONG).show()
        }
    }
}
