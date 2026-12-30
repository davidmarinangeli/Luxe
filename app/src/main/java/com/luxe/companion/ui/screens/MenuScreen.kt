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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.Guest
import com.luxe.companion.data.Ingredient
import com.luxe.companion.data.Need
import com.luxe.companion.data.Pantry
import com.luxe.companion.data.Shelf
import com.luxe.companion.data.machine.Category
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MyDrinks
import com.luxe.companion.ui.components.AlloyEdge
import com.luxe.companion.ui.components.DrinkGlass
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.RoundIcon
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.SteelButton
import com.luxe.companion.ui.components.Thing
import com.luxe.companion.ui.components.drinkName
import com.luxe.companion.ui.components.fadeBottom
import com.luxe.companion.ui.components.fitOneLine
import com.luxe.companion.ui.components.glassOf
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

/** On a recipe: what the kitchen lacks for it, "I have it" to add it without leaving, then where it went. Guests never see it. */
@Composable
internal fun MissingBar(vm: LuxeViewModel, drink: Drink, settings: Map<String, String>, onKitchen: () -> Unit) {
    val c = LocalLuxe.current
    val missing = Pantry.missing(drink, Pantry.have(settings))
    val text = needsText(missing)
    var added by rememberSaveable { mutableStateOf(false) }
    if (Guest.isOn(settings) || text == null && !added) return
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tone.now.pill.copy(alpha = .94f)).border(1.dp, c.line, RoundedCornerShape(16.dp))
            .padding(start = 16.dp, end = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(if (text != null) stringResource(R.string.menu_needs, text) else stringResource(R.string.kit_added), Modifier.weight(1f), size = 16.sp, maxLines = 2, lineHeight = 19.sp, minSize = 13.sp)
        if (text == null) LinkAction(stringResource(R.string.kit_open), onClick = onKitchen)
        else LinkAction(stringResource(if (missing.size > 1) R.string.unlock_have_all else R.string.unlock_have), arrow = false) {
            missing.forEach { vm.put(it.alts.first().key, "1") }
            added = true
        }
    }
}

/**
 * One item away (owner, 2026-12-15): each ingredient that would bring hidden drinks onto the Menu, most drinks first,
 * with "I have it" that ticks it in My kitchen.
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
            LinkAction(stringResource(R.string.inv_title), onClick = onInventory)
        }
    }
}

/** Where the plank of a shelf runs: right under the things, which stand on it. */
private val PLANK = 74.dp

/**
 * My kitchen: everything a recipe can ask for, standing on shelves (owner, 2026-12-30). A tap says it is at home, and the drinks
 * that makes wait at the end ([onDrinks]). The web's twin is Inventory in web/src/screens/pantry.tsx.
 */
@Composable
fun KitchenScreen(vm: LuxeViewModel, onBack: () -> Unit, onDrinks: () -> Unit) {
    val c = LocalLuxe.current
    val settings by vm.settings.collectAsState()
    val have = remember(settings) { Pantry.have(settings) }
    val all = allDrinks()
    val ready = remember(all, have) { Pantry.makeable(all, have) }
    var editing by remember { mutableStateOf<Ingredient?>(null) }
    val portrait = LocalPortrait.current
    val across = if (portrait) 4 else 8
    val see = stringResource(R.string.kit_see, ready.size)
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    BackButton(onBack)
                    Column(Modifier.weight(1f)) {
                        H(stringResource(R.string.inv_title), 24.sp, maxLines = 1)
                        Txt(stringResource(R.string.inv_sub), size = 14.sp, lineHeight = 16.sp, color = c.mute, maxLines = 2)
                    }
                }
                if (!portrait) SteelButton(see, onClick = onDrinks)
            }
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                // One size for every name: the longest single word has to fit under its thing.
                val names = Ingredient.entries.map { stringResource(it.nameRes) }
                val room = with(LocalDensity.current) { (maxWidth / across - 2.dp).roundToPx() }
                val size = fitOneLine(names.flatMap { it.split(' ', '-') }, room, 14.sp, 12.sp, heading = false) ?: 12.sp
                Column(
                    Modifier.fillMaxSize().fadeBottom(.92f).verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    for (shelf in Shelf.entries) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        H(stringResource(shelf.nameRes), 18.sp, maxLines = 1)
                        Ingredient.entries.filter { it.shelf == shelf }.chunked(across).forEach { some ->
                            // The shelf runs on where nothing stands.
                            val plank = AlloyEdge
                            Box(Modifier.fillMaxWidth()) {
                                Box(Modifier.padding(top = PLANK).fillMaxWidth().height(5.dp).background(plank))
                                Row(Modifier.fillMaxWidth()) {
                                    for (item in some) ThingTile(
                                        item, stringResource(item.nameRes), size, room, item in have, Pantry.note(settings, item), Modifier.weight(1f),
                                        onTap = { vm.put(item.key, if (item in have) "0" else "1") }, onNote = { editing = item },
                                    )
                                    repeat(across - some.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
            if (portrait) Row(
                Modifier.fillMaxWidth().padding(bottom = LocalMenuPad.current),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.Bottom) { ready.take(3).forEach { DrinkGlass(glassOf(it), .55f, max = 44f) } }
                SteelButton(see, Modifier.weight(1f), onClick = onDrinks)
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

/** One ingredient on its shelf: a tap ticks it, faded while it is not at home; once ticked, its pencil adds a brand or a note. */
@Composable
private fun ThingTile(item: Ingredient, name: String, size: TextUnit, room: Int, on: Boolean, note: String?, modifier: Modifier, onTap: () -> Unit, onNote: () -> Unit) {
    val c = LocalLuxe.current
    // A word too long even so gives up a little more, rather than break.
    val own = fitOneLine(name.split(' ', '-'), room, size, size, heading = false) ?: (size * .84f)
    Box(modifier) {
        Column(
            Modifier.fillMaxWidth().press(onClick = onTap).semantics(mergeDescendants = true) { selected = on },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.height(PLANK), contentAlignment = Alignment.BottomCenter) {
                Thing(item, 70.dp, here = on)
                if (on) Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = 2.dp).size(20.dp).clip(CircleShape).background(c.inv), contentAlignment = Alignment.Center,
                ) { LuxeIcon(Icons.Check, 12.dp, c.onInv) }
            }
            Txt(
                name, Modifier.padding(start = 1.dp, end = 1.dp, top = 9.dp), size = own, lineHeight = 16.sp, weight = FontWeight.SemiBold,
                color = if (on) c.ink else c.soft, align = TextAlign.Center, maxLines = 3,
            )
            if (on && note != null) Txt(note, Modifier.padding(horizontal = 3.dp), size = 12.sp, lineHeight = 15.sp, color = c.mute, align = TextAlign.Center, maxLines = 2)
        }
        if (on) {
            val pen = stringResource(R.string.inv_note_hint) + ": " + name
            Box(Modifier.size(44.dp).press(onClick = onNote).semantics { contentDescription = pen }.padding(start = 6.dp, top = 8.dp)) { LuxeIcon(Icons.Edit, 15.dp, c.soft) }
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
