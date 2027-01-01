package com.luxe.companion.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.Note
import com.luxe.companion.data.ReleaseNotes
import com.luxe.companion.data.VersionNotes
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Leave
import com.luxe.companion.ui.components.LocalMenuPad
import com.luxe.companion.ui.components.LocalPortrait
import com.luxe.companion.ui.components.Tag
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.fadeBottom
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.markBold
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.update.Updater
import com.luxe.companion.update.UpdateState
import java.time.format.DateTimeFormatter

/** The notes of a version that is out but not in this app yet: what the update would bring. */
private fun coming(u: UpdateState): VersionNotes? {
    val r = when (u) {
        is UpdateState.Available -> u.release
        is UpdateState.Downloading -> u.release
        is UpdateState.Ready -> u.release
        is UpdateState.Installing -> u.release
        is UpdateState.Failed -> u.ready?.release
        else -> null
    } ?: return null
    return ReleaseNotes.parse(versionLabel(r.code), r.notes).takeIf { it.notes.isNotEmpty() }
}

/** The newest notes, while nobody has read them. */
@Composable
internal fun unreadNews(s: Map<String, String>): VersionNotes? {
    val newest = ReleaseNotes.all(LocalContext.current, LocalAppLocale.current.language).firstOrNull() ?: return null
    return newest.takeIf { ReleaseNotes.isNew(it.version, s[ReleaseNotes.SEEN], it.version) }
}

/** "What's new" (a user's request, 2027-01-01): every version's notes, newest first, without going to GitHub. */
@Composable
internal fun NewsPage(vm: LuxeViewModel, onBack: () -> Unit) {
    val all = ReleaseNotes.all(LocalContext.current, LocalAppLocale.current.language)
    val newest = all.firstOrNull()?.version
    // What was unread when the page opened stays marked while it is open.
    val seen = remember { vm.settings.value[ReleaseNotes.SEEN] }
    LaunchedEffect(newest) { if (newest != null) vm.put(ReleaseNotes.SEEN, newest) }
    val update by Updater.state.collectAsState()
    val next = remember(update) { coming(update) }
    val portrait = LocalPortrait.current
    val title = stringResource(R.string.news_title)
    BackHandler(onBack = onBack)
    Leave({ H(title, 24.sp, maxLines = 1, minSize = 16.sp) }, onBack = onBack)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!portrait) H(title, 24.sp, maxLines = 1)
        Column(
            Modifier.weight(1f).fillMaxWidth().fadeBottom(.94f).verticalScroll(rememberScrollState()).padding(bottom = if (portrait) LocalMenuPad.current else 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (next != null) VersionCard(next, stringResource(R.string.news_coming))
            all.forEach { v -> VersionCard(v, if (ReleaseNotes.isNew(v.version, seen, newest)) stringResource(R.string.news_new) else null) }
        }
    }
}

@Composable
private fun VersionCard(v: VersionNotes, tag: String?) {
    val c = LocalLuxe.current
    val day = v.date?.format(DateTimeFormatter.ofPattern("d MMMM", LocalAppLocale.current))
    val card = Modifier.fillMaxWidth().glass(22.dp).padding(horizontal = 18.dp, vertical = 16.dp)
    val notes: @Composable (Modifier) -> Unit = { m -> Column(m, verticalArrangement = Arrangement.spacedBy(16.dp)) { v.notes.forEach { NoteText(it) } } }
    if (LocalPortrait.current) Column(card, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Txt(listOfNotNull(v.version, day).joinToString(" · "), Modifier.weight(1f), size = 14.sp, color = c.mute)
            if (tag != null) Tag(tag, height = 26.dp)
        }
        notes(Modifier)
    } else Row(card, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(Modifier.width(132.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            H(v.version, 18.sp, tabular = true, maxLines = 1)
            if (day != null) Txt(day, size = 14.sp, color = c.mute)
            if (tag != null) Tag(tag, modifier = Modifier.padding(top = 4.dp), height = 26.dp)
        }
        notes(Modifier.weight(1f))
    }
}

@Composable
private fun NoteText(n: Note) {
    val c = LocalLuxe.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (n.title.isNotEmpty()) H(n.title, 18.sp, maxLines = 5)
        if (n.body.isNotEmpty()) Txt(markBold(n.body), size = 16.sp, color = c.soft, lineHeight = 22.sp)
        n.points.forEach {
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Txt("•", size = 16.sp, color = c.mute, lineHeight = 22.sp)
                Txt(markBold(it), Modifier.weight(1f), size = 16.sp, color = c.soft, lineHeight = 22.sp)
            }
        }
    }
}
