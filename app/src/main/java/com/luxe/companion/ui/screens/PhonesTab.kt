package com.luxe.companion.ui.screens

import com.luxe.companion.ui.components.LocalPortrait
import com.luxe.companion.ui.components.Sides
import com.luxe.companion.ui.components.tall
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.R
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.data.link.Linked
import com.luxe.companion.data.link.LinkedPhone
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.QrCode
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.theme.LocalLuxe

/** Settings → Phones: the pairing code at the left, the phones already linked at the right. */
@Composable
internal fun PhonesTab(vm: LuxeViewModel) {
    val c = LocalLuxe.current
    val scope = rememberCoroutineScope()
    // While this is on screen the dock offers a code and answers whoever uses it; leaving withdraws the code.
    LaunchedEffect(Unit) {
        val since = System.currentTimeMillis()
        try {
            while (true) {
                vm.link.attend()
                delay(if (System.currentTimeMillis() - since < 10 * 60_000L) 2_500L else 20_000L)
            }
        } finally {
            withContext(NonCancellable) { vm.link.leave() }
        }
    }
    val offer = Linked.offer
    val phones = Linked.phones
    val portrait = LocalPortrait.current
    Sides(share = .57f, left = { box ->
        val body: @Composable (Modifier) -> Unit = { words ->
            if (Linked.offline) {
                Txt(stringResource(R.string.link_offline), size = 16.sp, color = c.soft)
            } else {
                if (offer != null) QrCode(offer.url, 188.dp) else Box(Modifier.size(188.dp).clip(RoundedCornerShape(18.dp)).background(c.chip))
                Column(words, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    H(stringResource(R.string.link_scan), 22.sp, maxLines = 2, minSize = 18.sp)
                    Txt(stringResource(R.string.link_scan_body), size = 15.sp, color = c.soft, lineHeight = 20.sp)
                    Spacer(Modifier.size(2.dp))
                    Lab(stringResource(R.string.link_code))
                    H(offer?.code ?: "···· ····", 26.sp, color = c.acc, tabular = true, maxLines = 1, minSize = 20.sp)
                }
            }
        }
        if (portrait) Column(box.glass(24.dp).padding(20.dp), Arrangement.spacedBy(18.dp), Alignment.CenterHorizontally) { body(Modifier.fillMaxWidth()) }
        else Row(box.glass(24.dp).padding(20.dp), Arrangement.spacedBy(20.dp), Alignment.CenterVertically) { body(Modifier.weight(1f)) }
    }, right = { box ->
        Column(
            box.glass(24.dp).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Lab(stringResource(R.string.link_phones))
            if (phones.isEmpty()) {
                Column(tall(), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
                    H(stringResource(R.string.link_none), 20.sp)
                    Txt(stringResource(R.string.link_none_body), size = 15.sp, color = c.soft, lineHeight = 20.sp)
                }
            } else {
                Column(if (portrait) Modifier else Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    phones.forEach { PhoneRow(it) { scope.launch { vm.link.unlink(it) } } }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                LuxeIcon(Icons.Lock, 16.dp, c.mute)
                Txt(stringResource(R.string.link_private), size = 14.sp, color = c.mute, maxLines = 2, lineHeight = 18.sp)
            }
        }
    })
}

@Composable
private fun PhoneRow(p: LinkedPhone, onUnlink: () -> Unit) {
    val c = LocalLuxe.current
    var ask by remember(p.id) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(if (p.added != null) c.fill else c.chip), contentAlignment = Alignment.Center) {
            LuxeIcon(if (p.added != null) Icons.Check else Icons.Phone, 20.dp, if (p.added != null) c.onFill else c.soft)
        }
        Column(Modifier.weight(1f)) {
            H(p.name.ifBlank { stringResource(R.string.link_a_phone) }, 17.sp, maxLines = 1, minSize = 14.sp)
            Txt(
                when {
                    p.added != null -> pluralStringResource(R.plurals.link_just_now, p.added, p.added)
                    p.syncedMinutesAgo < 1 -> stringResource(R.string.link_synced_now)
                    else -> stringResource(R.string.link_synced, p.syncedMinutesAgo)
                },
                size = 14.sp, color = c.soft, maxLines = 2, lineHeight = 18.sp,
            )
        }
        LinkAction(stringResource(if (ask) R.string.link_remove_sure else R.string.link_remove), arrow = false) {
            if (ask) onUnlink() else ask = true
        }
    }
}
