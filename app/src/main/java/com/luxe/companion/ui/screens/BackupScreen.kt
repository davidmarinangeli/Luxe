package com.luxe.companion.ui.screens

import android.app.ActivityManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.Backup
import com.luxe.companion.puck.PuckServer
import com.luxe.companion.ui.components.Cta
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.Leave
import com.luxe.companion.ui.components.Paged
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalLuxe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** A dock in kiosk mode cannot open another app: no file picker, so another phone holds the file. */
private fun locked(ctx: Context) =
    ctx.getSystemService(ActivityManager::class.java)?.lockTaskModeState.let { it != null && it != ActivityManager.LOCK_TASK_MODE_NONE }

/**
 * Saving everything to a file and taking it back (data/Backup.kt), a page over Settings. At the left what is on this phone, or
 * the code another phone scans; at the right what to do. Nothing is replaced before the owner has seen both counts.
 */
@Composable
internal fun BackupScreen(vm: LuxeViewModel, kiosk: Boolean = locked(LocalContext.current), onDone: () -> Unit) {
    val c = LocalLuxe.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val shots by vm.shots.collectAsState()
    val beans by vm.beans.collectAsState()
    val found by vm.backupFound.collectAsState()
    /** What just happened, as a string's number, and whether it went wrong. */
    var said by rememberSaveable { mutableStateOf<Int?>(null) }
    var bad by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    fun say(what: Int, wrong: Boolean) { said = what; bad = wrong }
    fun back() { if (found != null) vm.backupFound.value = null else onDone() }
    BackHandler(onBack = ::back)
    Leave(onBack = ::back)
    DisposableEffect(Unit) { onDispose { vm.backupFound.value = null } }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(vm.backupText().toByteArray()) } }.isSuccess
            }
            say(if (ok) R.string.bk_saved else R.string.bk_failed, !ok)
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val b = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.openInputStream(uri)!!.use { Backup.read(it.reader().readText()) } }.getOrNull() }
            if (b == null) say(R.string.bk_bad, true) else { said = null; vm.backupFound.value = b }
        }
    }

    var url by remember { mutableStateOf(PreviewHooks.fakeUrl) }
    if (kiosk) {
        DisposableEffect(Unit) { onDispose { vm.stopBagServer() } }
        LaunchedEffect(Unit) {
            if (PreviewHooks.fakeUrl != null) return@LaunchedEffect
            while (true) {
                url = vm.backupQrUrl()
                delay(if (url == null) 2_000L else PuckServer.TOKEN_TTL_MS - 30_000L)
            }
        }
    }

    val file = found
    Paged(leftWidth = 300.dp, topHeight = if (kiosk && file == null) 300.dp else if (file != null) 230.dp else 130.dp, gap = 20.dp, picture = { box ->
        Box(box) {
            if (kiosk && file == null) QrCard(url)
            else Column(Modifier.fillMaxWidth().align(Alignment.Center).glass(24.dp).padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                if (file != null) Count(stringResource(R.string.bk_file), file.shots.size, file.beans.size, strong = true)
                Count(stringResource(R.string.bk_here), shots.size, beans.size, strong = file == null)
            }
        }
    }, words = { box ->
        Column(box) {
            if (file != null) {
                val day = file.at?.atZone(ZoneId.systemDefault())?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(LocalAppLocale.current))
                Words(stringResource(R.string.bk_ask), listOfNotNull(day?.let { stringResource(R.string.bk_from, it) }, stringResource(R.string.bk_replace)).joinToString(" "))
                Spacer(Modifier.weight(1f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Ghost(stringResource(R.string.ed_cancel), Modifier.width(130.dp), height = 56.dp) { vm.backupFound.value = null }
                    Cta(stringResource(R.string.bk_yes), Modifier.weight(1f)) {
                        if (!busy) {
                            busy = true
                            scope.launch {
                                val ok = runCatching { vm.restoreBackup(file) }.isSuccess
                                busy = false
                                vm.backupFound.value = null
                                say(if (ok) R.string.bk_done else R.string.bk_bad, !ok)
                            }
                        }
                    }
                }
            } else {
                Words(stringResource(R.string.bk_title), stringResource(if (kiosk) R.string.bk_dock else R.string.bk_body))
                Txt(
                    stringResource(said ?: if (com.luxe.companion.Edition.PLAY) R.string.bk_out_play else R.string.bk_out), Modifier.padding(top = 14.dp), size = 16.sp, lineHeight = 21.sp,
                    color = if (said == null) c.mute else if (bad) c.acc else c.ink,
                )
                Spacer(Modifier.weight(1f))
                if (!kiosk) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Any kind of file: mail apps and drives give a .json all sorts of types.
                    Ghost(stringResource(R.string.bk_yes), Modifier.weight(.8f), height = 56.dp) { runCatching { open.launch(arrayOf("*/*")) }.onFailure { say(R.string.bk_failed, true) } }
                    Cta(stringResource(R.string.bk_save), Modifier.weight(1f)) { runCatching { save.launch("luxe-backup-${LocalDate.now()}.json") }.onFailure { say(R.string.bk_failed, true) } }
                }
            }
        }
    })
}

@Composable
private fun Count(where: String, shots: Int, beans: Int, strong: Boolean) {
    val c = LocalLuxe.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Lab(where)
        H(stringResource(R.string.bk_counts, shots, beans), 20.sp, color = if (strong) c.ink else c.soft, maxLines = 2, minSize = 16.sp)
    }
}
