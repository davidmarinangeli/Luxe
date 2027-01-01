package com.luxe.companion.ui.screens

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.CupNudge
import com.luxe.companion.data.Guest
import com.luxe.companion.data.Ingredient
import com.luxe.companion.data.STORE
import com.luxe.companion.data.machine.AppPrefs
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MyDrinks
import com.luxe.companion.ui.components.DrinkGlass
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.IconSpec
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Leave
import com.luxe.companion.ui.components.LocalPortrait
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.PlaceArt
import com.luxe.companion.ui.components.Thing
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.fadeBottom
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.glassOf
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile
import com.luxe.companion.ui.theme.LocalMicGranted

/** One thing the app can do: its picture, one sentence, where it is ([to], a route), and whether it was [used]. */
private class Can(val title: Int, val body: Int, val to: String, val used: Boolean, val pic: @Composable () -> Unit)

/**
 * "What Luxe can do" (can.tsx on the web): everything on one page, each with its picture and one sentence; a tap goes there. What was used has
 * a tick, so what is left to try stands out.
 */
@Composable
fun CanScreen(vm: LuxeViewModel, onBack: () -> Unit, onGo: (String) -> Unit) {
    val s by vm.settings.collectAsState()
    val shots by vm.shots.collectAsState()
    val beans by vm.beans.collectAsState()
    val p = LocalMachineProfile.current
    val portrait = LocalPortrait.current
    val f = vm.tipFacts()
    val first = MachineFacts.SINGLE_ESPRESSO.takeIf(p::supports) ?: MachineFacts.drink("espresso_double")!!
    val glass: @Composable (String) -> Unit = { id -> DrinkGlass(glassOf(MachineFacts.drink(id)?.takeIf(p::supports) ?: first), .8f, max = 62f) }
    val last = shots.maxByOrNull { it.atMillis }
    val settings = "settings?tab="
    val groups = listOf(
        R.string.can_coffee to listOf(
            Can(R.string.can_guide, R.string.can_guide_body, "guide/${first.id}", shots.isNotEmpty()) { glass("recipe_cappuccino") },
            Can(R.string.can_mic, R.string.can_mic_body, "$settings${SettingsTab.APP}", LocalMicGranted.current) { Sign(Icons.Mic) },
            Can(R.string.can_coach, R.string.can_coach_body, last?.let { "coach/${it.id}" } ?: "guide/${first.id}", shots.any { it.taste != null }) { Sign(Icons.Dial) },
            Can(R.string.can_log, R.string.can_log_body, "log", shots.isNotEmpty()) { Sign(Icons.Chart) },
        ),
        R.string.can_more to listOfNotNull(
            Can(R.string.can_beans, R.string.can_beans_body, if (beans.isEmpty()) "beans/new" else "beans", beans.isNotEmpty()) { Sign(Icons.Bean) },
            Can(R.string.inv_title, R.string.can_kitchen_body, "inventory", f.kitchen) { Thing(Ingredient.OAT_MILK, 56.dp); Thing(Ingredient.VANILLA, 56.dp) },
            Can(R.string.can_scale, R.string.can_scale_body, "$settings${SettingsTab.APP}&scale=true", f.scale) { Sign(Icons.Scale) },
            Can(R.string.can_own, R.string.can_own_body, "mydrink/new", MyDrinks.all.isNotEmpty()) { glass("cr_caramel_macchiato") },
            Can(R.string.can_cups, R.string.can_cups_body, "cup/${first.id}", s[CupNudge.KEY] == CupNudge.DONE || s.keys.any { it == "cup" || it.startsWith("cup.") }) { Sign(Icons.Cup) },
            if (STORE) null else Can(R.string.can_puck, R.string.can_puck_body, "$settings${SettingsTab.AI}", f.key) { Sign(Icons.Camera) },
        ),
        R.string.can_machine to listOfNotNull(
            Can(R.string.can_care, R.string.can_care_body, "care", s.keys.any { it.startsWith("care.") }) { Sign(Icons.Drop) },
            Can(R.string.can_guest, R.string.can_guest_body, "$settings${SettingsTab.GUEST}", s[Guest.DRINKS] != null) { Sign(Icons.People) },
            Can(R.string.can_dock, R.string.can_dock_body, "$settings${SettingsTab.APP}", s[AppPrefs.PLACE] == AppPrefs.DOCK) { Box(Modifier.width(76.dp)) { PlaceArt("dock") } },
            if (!vm.link.available) null else Can(R.string.can_phone, R.string.can_phone_body, "$settings${SettingsTab.PHONES}", f.linked) { Sign(Icons.Phone) },
        ),
    )
    val title = stringResource(R.string.can_title)
    BackHandler(onBack = onBack)
    Leave({ H(title, 24.sp, maxLines = 1, minSize = 16.sp) }, onBack = onBack)
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!portrait) H(title, 24.sp, maxLines = 1)
        Column(Modifier.weight(1f).fillMaxWidth().fadeBottom(.94f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            groups.forEach { (head, list) ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    H(stringResource(head), 20.sp)
                    list.chunked(if (portrait) 1 else 2).forEach { pair ->
                        Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { CanRow(it, Modifier.weight(1f).fillMaxHeight()) { onGo(it.to) } }
                            if (!portrait && pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CanRow(x: Can, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val used = stringResource(R.string.can_used)
    Row(
        modifier.press(onClick = onClick).glass(20.dp).heightIn(min = 92.dp).padding(start = 10.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.size(76.dp, 72.dp), Arrangement.Center, Alignment.Bottom) { x.pic() }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            H(stringResource(x.title), 18.sp, maxLines = 3)
            Txt(stringResource(x.body), size = 16.sp, lineHeight = 21.sp, color = c.soft)
        }
        if (x.used) Box(Modifier.size(28.dp).background(c.inv, CircleShape).semantics { contentDescription = used }, contentAlignment = Alignment.Center) { LuxeIcon(Icons.Check, 16.dp, c.onInv) }
        else LuxeIcon(Icons.Chevron, 18.dp, c.mute)
    }
}

@Composable
private fun Sign(icon: IconSpec) {
    val c = LocalLuxe.current
    Box(Modifier.padding(bottom = 8.dp).size(56.dp).background(c.ink.copy(alpha = .1f), CircleShape), contentAlignment = Alignment.Center) { LuxeIcon(icon, 30.dp, c.ink) }
}
