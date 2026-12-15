package com.luxe.companion.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.luxe.companion.data.Ingredient
import com.luxe.companion.data.MenuKind
import com.luxe.companion.data.Pantry
import com.luxe.companion.data.Shelf
import com.luxe.companion.data.machine.Category
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MyDrinks
import com.luxe.companion.ui.components.DrinkGlass
import com.luxe.companion.ui.components.Ghost
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.components.LinkAction
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.drinkName
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.glassOf
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.Jakarta
import com.luxe.companion.ui.theme.LocalLuxe
import com.luxe.companion.ui.theme.LocalMachineProfile
import kotlinx.coroutines.launch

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

/** "4 more with vanilla syrup · 2 with chai": the quiet line at the end of the Menu, or null when nothing waits. */
@Composable
private fun unlockLine(unlocks: List<Pair<Ingredient, List<Drink>>>): String? {
    if (unlocks.isEmpty()) return null
    val parts = unlocks.take(2).mapIndexed { i, (ing, ds) ->
        val name = stringResource(ing.nameRes).lowercase()
        if (i == 0) stringResource(R.string.menu_more_with, ds.size, name) else stringResource(R.string.menu_with, ds.size, name)
    }
    return parts.joinToString(" · ").replaceFirstChar { it.uppercase() }
}

/**
 * The Menu (owner, 2026-12-15): one list of composed drinks organised by kind, never by source. A selector column on
 * the left scrolls the tile grid on the right; no typing. Drinks missing an ingredient are hidden; one line at the end
 * says what would bring some back and opens the unlock view.
 */
@Composable
fun MenuScreen(vm: LuxeViewModel, onDrink: (Drink) -> Unit, onInventory: () -> Unit, onUnlock: () -> Unit) {
    val c = LocalLuxe.current
    val settings by vm.settings.collectAsState()
    val all = menuDrinks()
    val have = remember(settings) { Pantry.have(settings) }
    val shown = all.filter { Pantry.missing(it, have).isEmpty() }
    val unlocks = remember(all, have) { Pantry.unlocks(all, have) }
    val sections = MenuKind.entries.map { k -> k to shown.filter { Pantry.kind(it) == k } }.filter { it.second.isNotEmpty() }

    // Grid items: a header then the tiles, per section; the unlock line last.
    val headerAt = buildList {
        var i = 0
        for ((_, ds) in sections) { add(i); i += 1 + ds.size }
    }
    val grid = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val current by remember(sections) {
        derivedStateOf {
            val first = grid.firstVisibleItemIndex
            if (first == 0 && grid.firstVisibleItemScrollOffset == 0) -1
            else headerAt.indexOfLast { it <= first }
        }
    }
    val bean by vm.activeBean.collectAsState()

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            H(stringResource(R.string.menu_title), 26.sp, maxLines = 1)
            Spacer(Modifier.width(14.dp))
            Txt(
                listOfNotNull(
                    stringResource(R.string.menu_count, shown.size),
                    bean?.name,
                ).joinToString(" · "),
                Modifier.weight(1f), size = 14.sp, color = c.mute, maxLines = 1, minSize = 12.sp,
            )
            Ghost(stringResource(R.string.menu_inventory), icon = Icons.Check, onClick = onInventory)
        }
        Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Column(
                Modifier.width(184.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SelectorRow(stringResource(R.string.mk_all), shown.size, current == -1) {
                    scope.launch { grid.animateScrollToItem(0) }
                }
                sections.forEachIndexed { i, (k, ds) ->
                    SelectorRow(stringResource(k.nameRes), ds.size, current == i) {
                        scope.launch { grid.animateScrollToItem(headerAt[i]) }
                    }
                }
            }
            val tallest = shown.maxOfOrNull { glassOf(it).h } ?: 1f
            val scale = (62f / tallest).coerceIn(.35f, 1f)
            LazyVerticalGrid(
                GridCells.Fixed(3),
                Modifier.weight(1f).fillMaxHeight(),
                state = grid,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (shown.isEmpty()) {
                    item(span = { GridItemSpan(3) }) {
                        Txt(stringResource(R.string.menu_empty), Modifier.padding(top = 24.dp), size = 16.sp, color = c.soft)
                    }
                }
                for ((k, ds) in sections) {
                    item(key = "h_${k.name}", span = { GridItemSpan(3) }) {
                        Row(Modifier.padding(top = 6.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Lab(stringResource(k.nameRes) + " · " + ds.size, color = c.soft)
                        }
                    }
                    items(ds.size, key = { "d_${ds[it].id}" }) { i ->
                        MenuTile(ds[i], scale) { onDrink(ds[i]) }
                    }
                }
                val line = unlocks.takeIf { it.isNotEmpty() }
                if (line != null) {
                    item(key = "unlock", span = { GridItemSpan(3) }) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp, start = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Txt(unlockLine(line).orEmpty(), Modifier.weight(1f), size = 15.sp, color = c.mute, maxLines = 2)
                            LinkAction(stringResource(R.string.menu_unlock), onClick = onUnlock)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectorRow(label: String, count: Int, on: Boolean, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .press(onClick = onClick)
            .height(48.dp)
            .then(if (on) Modifier.clip(shape).background(c.inv) else Modifier.glass(shape))
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, Modifier.weight(1f), size = 15.sp, weight = FontWeight.SemiBold, color = if (on) c.onInv else c.ink, maxLines = 1, minSize = 12.sp)
        H(count.toString(), 15.sp, color = if (on) c.acc else c.mute, tabular = true, maxLines = 1)
    }
}

/** A Menu tile: the glass, the name, and where the recipe comes from as a small label. */
@Composable
private fun MenuTile(d: Drink, scale: Float, onClick: () -> Unit) {
    val c = LocalLuxe.current
    Column(
        Modifier
            .fillMaxWidth()
            .height(136.dp)
            .press(onClick = onClick)
            .glass(22.dp)
            .padding(start = 14.dp, end = 12.dp, top = 10.dp, bottom = 12.dp),
    ) {
        Box(Modifier.fillMaxWidth().weight(1f).padding(bottom = 8.dp), contentAlignment = Alignment.BottomCenter) {
            DrinkGlass(glassOf(d), scale = scale, pour = false, steam = false)
            Lab(stringResource(Pantry.source(d).nameRes), Modifier.align(Alignment.TopStart), color = if (d.mine != null) c.acc else c.mute)
        }
        H(drinkName(d), 16.sp, maxLines = 2, minSize = 13.sp)
    }
}

/**
 * One item away (owner, 2026-12-15): each ingredient that would bring hidden drinks onto the Menu, most drinks first,
 * with "I have it" that ticks it in My inventory.
 */
@Composable
fun UnlockScreen(vm: LuxeViewModel, onInventory: () -> Unit) {
    val c = LocalLuxe.current
    val settings by vm.settings.collectAsState()
    val all = menuDrinks()
    val have = remember(settings) { Pantry.have(settings) }
    val unlocks = remember(all, have) { Pantry.unlocks(all, have) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
            H(stringResource(R.string.unlock_title), 26.sp, maxLines = 1)
            Spacer(Modifier.width(14.dp))
            Txt(stringResource(R.string.unlock_sub), Modifier.weight(1f), size = 14.sp, color = c.mute, maxLines = 1, minSize = 12.sp)
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (unlocks.isEmpty()) item { Txt(stringResource(R.string.unlock_none), size = 16.sp, color = c.soft) }
            items(unlocks, key = { it.first.id }) { (ing, ds) ->
                Row(
                    Modifier.fillMaxWidth().glass(22.dp).padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(52.dp).clip(CircleShape).background(c.chip), contentAlignment = Alignment.Center) {
                        H("+${ds.size}", 18.sp, color = c.acc, tabular = true, maxLines = 1)
                    }
                    Column(Modifier.weight(1f)) {
                        H(stringResource(ing.nameRes), 20.sp, maxLines = 1, minSize = 15.sp)
                        Txt(ds.map { drinkName(it) }.joinToString(" · "), size = 14.sp, color = c.soft, maxLines = 2)
                    }
                    Ghost(stringResource(R.string.unlock_have), icon = Icons.Check) { vm.put(ing.key, "1") }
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
 * My inventory: generic ingredients in three groups, a tick each; a long press adds a brand or a note. The coffee in
 * the hopper heads the list as one read-only row that opens Beans.
 */
@OptIn(ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun InventoryScreen(vm: LuxeViewModel, onBeans: () -> Unit) {
    val c = LocalLuxe.current
    val settings by vm.settings.collectAsState()
    val have = remember(settings) { Pantry.have(settings) }
    val bean by vm.activeBean.collectAsState()
    var editing by remember { mutableStateOf<Ingredient?>(null) }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    H(stringResource(R.string.inv_title), 26.sp, maxLines = 1)
                    Txt(stringResource(R.string.inv_sub), size = 14.sp, color = c.mute, maxLines = 1, minSize = 12.sp)
                }
                // The coffee in use: read-only here, Beans owns it.
                Row(
                    Modifier.width(300.dp).height(52.dp).press(onClick = onBeans).glass(26.dp).padding(start = 10.dp, end = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val day = bean?.let { beanDay(it) }
                    FreshRing(if (day == null) 0f else day.toFloat() / BrewPrefs.BEAN_OK_DAYS, 30.dp)
                    Column(Modifier.weight(1f)) {
                        Lab(stringResource(R.string.inv_bean))
                        Txt(
                            listOfNotNull(bean?.name ?: stringResource(R.string.bean_none), day?.let { stringResource(R.string.bean_day_of, it, BrewPrefs.BEAN_OK_DAYS) })
                                .joinToString(" · "),
                            size = 14.sp, weight = FontWeight.SemiBold, maxLines = 1, minSize = 12.sp,
                        )
                    }
                    LuxeIcon(Icons.Arrow, 16.dp, c.mute)
                }
            }
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                for (shelf in Shelf.entries) {
                    Column(
                        Modifier.weight(if (shelf == Shelf.EXTRAS) 1.5f else 1f).fillMaxHeight().glass(22.dp)
                            .padding(12.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Lab(stringResource(shelf.nameRes), Modifier.padding(start = 6.dp, bottom = 2.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (ing in Ingredient.entries.filter { it.shelf == shelf }) {
                                TickChip(
                                    stringResource(ing.nameRes), Pantry.note(settings, ing), ing in have,
                                    onTap = { vm.put(ing.key, if (ing in have) "0" else "1") },
                                    onLong = { editing = ing },
                                )
                            }
                        }
                    }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TickChip(label: String, note: String?, on: Boolean, onTap: () -> Unit, onLong: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .height(if (note != null) 48.dp else 40.dp)
            .clip(shape)
            .combinedClickable(remember { MutableInteractionSource() }, null, onLongClick = onLong, onClick = onTap)
            .then(if (on) Modifier.background(c.inv) else Modifier.border(1.dp, c.line, shape))
            .padding(start = 6.dp, end = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(if (on) c.fill else c.chip),
            contentAlignment = Alignment.Center,
        ) { if (on) LuxeIcon(Icons.Check, 16.dp, c.onFill) }
        Column {
            Txt(label, size = 15.sp, weight = FontWeight.SemiBold, color = if (on) c.onInv else c.soft, maxLines = 1)
            if (note != null) Txt(note, size = 12.sp, color = if (on) c.onInv.copy(alpha = .7f) else c.mute, maxLines = 1)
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
            Modifier.width(460.dp).press { }.glass(26.dp).background(c.bg0.copy(alpha = .6f)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            H(title, 22.sp, maxLines = 1)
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
