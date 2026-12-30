package com.luxe.companion.ui.screens

import com.luxe.companion.ui.components.RoundLeave
import com.luxe.companion.ui.components.Tone
import com.luxe.companion.ui.components.LocalPortrait
import com.luxe.companion.ui.components.LocalMenuPad
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.Guest
import com.luxe.companion.data.Ingredient
import com.luxe.companion.data.Need
import com.luxe.companion.data.Pantry
import com.luxe.companion.data.Shelf
import com.luxe.companion.data.machine.Category
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MyDrinks
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.RoundIcon
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.drinkName
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.Jakarta
import com.luxe.companion.ui.theme.LocalAppLocale
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile

/** Every composed drink this machine can make: the manual's recipes, the community's and the owner's own. */
@Composable
fun menuDrinks(): List<Drink> {
    val profile = LocalMachineProfile.current
    val mine = MyDrinks.all
    return remember(profile, mine) {
        mine.filter { profile.supports(it) } +
            MachineFacts.drinksIn(Category.RECIPES, profile) + MachineFacts.drinksIn(Category.COMMUNITY, profile)
    }
}

/** Every drink of this machine: one's own, the ones it makes by itself, then the recipes. */
@Composable
fun allDrinks(): List<Drink> {
    val profile = LocalMachineProfile.current
    val composed = menuDrinks()
    return remember(profile, composed) {
        val (mine, recipes) = composed.partition { it.mine != null }
        mine + listOf(Category.ESPRESSO, Category.COLD, Category.COFFEE, Category.MILK).flatMap { MachineFacts.drinksIn(it, profile) } + recipes
    }
}

/** What a recipe lacks, in words: "vanilla syrup", "honey, cinnamon", "vanilla syrup + 4 more"; null when nothing. */
@Composable
internal fun needsText(missing: List<Need>): String? {
    if (missing.isEmpty()) return null
    val locale = LocalAppLocale.current
    // German nouns keep their capital.
    val names = missing.map { stringResource(it.alts.first().nameRes).let { n -> if (locale.language == "de") n else n.lowercase(locale) } }
    return if (names.size <= 2) names.joinToString(", ") else stringResource(R.string.menu_needs_more, names.first(), names.size - 1)
}

/** On a recipe: what the inventory lacks for it, and "I have it" to tick it without leaving. Guests never see it. */
@Composable
internal fun MissingBar(vm: LuxeViewModel, drink: Drink, settings: Map<String, String>) {
    val c = LocalLuxe.current
    val missing = Pantry.missing(drink, Pantry.have(settings))
    val text = needsText(missing)
    if (text == null || Guest.isOn(settings)) return
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tone.now.pill.copy(alpha = .94f)).border(1.dp, c.line, RoundedCornerShape(16.dp))
            .padding(start = 16.dp, end = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(stringResource(R.string.menu_needs, text), Modifier.weight(1f), size = 16.sp, maxLines = 2, lineHeight = 19.sp, minSize = 13.sp)
        LinkAction(stringResource(if (missing.size > 1) R.string.unlock_have_all else R.string.unlock_have), arrow = false) {
            missing.forEach { vm.put(it.alts.first().key, "1") }
        }
    }
}

/**
 * One item away (owner, 2026-12-15): each ingredient that would bring hidden drinks onto the Menu, most drinks first,
 * with "I have it" that ticks it in My inventory.
 */
@Composable
fun UnlockScreen(vm: LuxeViewModel, onBack: () -> Unit, onInventory: () -> Unit) {
    val c = LocalLuxe.current
    val settings by vm.settings.collectAsState()
    val all = menuDrinks()
    val have = remember(settings) { Pantry.have(settings) }
    val unlocks = remember(all, have) { Pantry.unlocks(all, have) }
    val portrait = LocalPortrait.current
    Column(Modifier.fillMaxSize().padding(bottom = if (portrait) LocalMenuPad.current else 0.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            BackButton(onBack)
            H(stringResource(R.string.unlock_title), 24.sp, maxLines = 1)
            Spacer(Modifier.width(14.dp))
            if (!portrait) Txt(stringResource(R.string.unlock_sub), Modifier.weight(1f), size = 14.sp, color = c.mute, maxLines = 1, minSize = 12.sp)
        }
        if (portrait) Txt(stringResource(R.string.unlock_sub), size = 16.sp, color = c.mute)
        LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (unlocks.isEmpty()) item { Txt(stringResource(R.string.unlock_none), size = 16.sp, color = c.soft) }
            items(unlocks, key = { it.first.id }) { (ing, ds) ->
                Row(
                    Modifier.fillMaxWidth().glass(22.dp).padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(52.dp).clip(CircleShape).background(c.chip), contentAlignment = Alignment.Center) {
                        H("+${ds.size}", 18.sp, color = c.soft, tabular = true, maxLines = 1)
                    }
                    Column(Modifier.weight(1f)) {
                        H(stringResource(ing.nameRes), 20.sp, maxLines = 1, minSize = 15.sp)
                        Txt(ds.map { drinkName(it) }.joinToString(" · "), size = 14.sp, color = c.soft, maxLines = 2)
                    }
                    if (portrait) RoundIcon(Icons.Check, stringResource(R.string.unlock_have), size = 48.dp) { vm.put(ing.key, "1") }
                    else Ghost(stringResource(R.string.unlock_have), icon = Icons.Check) { vm.put(ing.key, "1") }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Txt(stringResource(R.string.unlock_foot), Modifier.weight(1f), size = 14.sp, color = c.mute, maxLines = 2)
            LinkAction(stringResource(R.string.menu_inventory), onClick = onInventory)
        }
    }
}

/**
 * My inventory: generic ingredients in three groups, a tick each; the pencil of a ticked one adds a brand or a note. The coffee in
 * the hopper heads the list as one read-only row that opens Beans.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun InventoryScreen(vm: LuxeViewModel, onBack: () -> Unit, onBeans: () -> Unit) {
    val c = LocalLuxe.current
    val settings by vm.settings.collectAsState()
    val have = remember(settings) { Pantry.have(settings) }
    val bean by vm.activeBean.collectAsState()
    var editing by remember { mutableStateOf<Ingredient?>(null) }

    val portrait = LocalPortrait.current
    // The coffee in use: read-only here, Beans owns it.
    val coffee: @Composable (Modifier) -> Unit = { m ->
        Row(
            m.height(52.dp).press(onClick = onBeans).glass(26.dp).padding(start = 10.dp, end = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val day = bean?.let { beanDay(it) }
            FreshRing(if (day == null) 0f else day.toFloat() / BrewPrefs.BEAN_OK_DAYS, 30.dp)
            Column(Modifier.weight(1f)) {
                // The ring says how old it is: the name has the line to itself.
                Lab(stringResource(R.string.inv_bean))
                Txt(
                    bean?.name ?: stringResource(R.string.bean_none),
                    size = 14.sp, weight = FontWeight.SemiBold, maxLines = 1, minSize = 12.sp,
                )
            }
            LuxeIcon(Icons.Arrow, 16.dp, c.mute)
        }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                BackButton(onBack)
                Column(Modifier.weight(1f)) {
                    H(stringResource(R.string.inv_title), if (portrait) 24.sp else 24.sp, maxLines = 1)
                    Txt(stringResource(R.string.inv_sub), size = 14.sp, lineHeight = 16.sp, color = c.mute, maxLines = 2)
                }
                if (!portrait) coffee(Modifier.width(300.dp))
            }
            val shelfOf: @Composable (Shelf, Modifier) -> Unit = { shelf, box ->
                    Column(
                        box,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Lab(stringResource(shelf.nameRes), Modifier.padding(start = 6.dp, bottom = 2.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (ing in Ingredient.entries.filter { it.shelf == shelf }) {
                                TickChip(
                                    stringResource(ing.nameRes), Pantry.note(settings, ing), ing in have,
                                    onTap = { vm.put(ing.key, if (ing in have) "0" else "1") },
                                    onNote = { editing = ing },
                                )
                            }
                        }
                    }
            }
            if (portrait) Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(bottom = LocalMenuPad.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                coffee(Modifier.fillMaxWidth())
                Shelf.entries.forEach { shelfOf(it, Modifier.fillMaxWidth().glass(22.dp).padding(14.dp)) }
            } else Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Shelf.entries.forEach {
                    shelfOf(it, Modifier.weight(if (it == Shelf.EXTRAS) 1.5f else 1f).fillMaxHeight().glass(22.dp).padding(12.dp).verticalScroll(rememberScrollState()))
                }
            }
        }
        editing?.let { ing ->
            NoteEditor(
                stringResource(ing.nameRes), Pantry.note(settings, ing).orEmpty(),
                onSave = { vm.put(ing.noteKey, it.trim()); if (it.isNotBlank()) vm.put(ing.key, "1"); editing = null },
                onDismiss = { editing = null },
            )
        }
    }
}

/** One ingredient: a tap ticks it; once ticked, its pencil adds a brand or a note. */
@Composable
private fun TickChip(label: String, note: String?, on: Boolean, onTap: () -> Unit, onNote: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.heightIn(min = if (note != null) 48.dp else 44.dp).height(IntrinsicSize.Min).clip(shape)
            .then(if (on) Modifier.background(c.inv) else Modifier.border(1.dp, c.line, shape)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f, fill = false).fillMaxHeight().press(onClick = onTap).semantics { selected = on }.padding(start = 8.dp, end = if (on) 2.dp else 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(if (on) c.onInv.copy(alpha = .14f) else c.chip),
                contentAlignment = Alignment.Center,
            ) { if (on) LuxeIcon(Icons.Check, 16.dp, c.onInv) }
            Column(Modifier.padding(vertical = if (note != null) 5.dp else 0.dp)) {
                Txt(label, size = 16.sp, lineHeight = 17.sp, weight = FontWeight.SemiBold, color = if (on) c.onInv else c.soft, maxLines = 2, minSize = 12.sp)
                if (note != null) Txt(note, size = 12.sp, color = if (on) c.onInv.copy(alpha = .7f) else c.mute, maxLines = 1)
            }
        }
        if (on) {
            val pen = stringResource(R.string.inv_note_hint) + ": " + label
            Box(Modifier.fillMaxHeight().width(40.dp).press(onClick = onNote).semantics { contentDescription = pen }, contentAlignment = Alignment.Center) {
                LuxeIcon(Icons.Edit, 15.dp, c.onInv.copy(alpha = .7f))
            }
        }
    }
}

@Composable
private fun NoteEditor(title: String, start: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val c = LocalLuxe.current
    var text by remember { mutableStateOf(start) }
    Box(
        Modifier.fillMaxSize().background(c.bg0.copy(alpha = .72f)).press(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp).widthIn(max = 460.dp).press { }.glass(26.dp).background(c.bg0.copy(alpha = .6f)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            H(title, 24.sp, maxLines = 1)
            Box(
                Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(18.dp)).background(c.well)
                    .border(1.dp, c.line, RoundedCornerShape(18.dp)).padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (text.isEmpty()) Txt(stringResource(R.string.inv_note_hint), size = 18.sp, color = c.mute)
                BasicTextField(
                    value = text,
                    onValueChange = { text = it.take(32) },
                    singleLine = true,
                    textStyle = TextStyle(color = c.ink, fontSize = 18.sp, fontFamily = Jakarta, fontWeight = FontWeight.Bold),
                    cursorBrush = SolidColor(c.acc),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onSave(text) }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Spacer(Modifier.weight(1f))
                Ghost(stringResource(R.string.inv_note_clear)) { onSave("") }
                Ghost(stringResource(R.string.inv_note_save), icon = Icons.Check) { onSave(text) }
            }
        }
    }
}

/** The way back at the start of a page's header: in the header when upright, in the frame's corner when lying (where every page has it). */
@Composable
internal fun BackButton(onBack: () -> Unit) {
    if (LocalPortrait.current) RoundLeave(onBack, Modifier.padding(end = 12.dp)) else com.luxe.companion.ui.components.Leave(onBack = onBack)
}
