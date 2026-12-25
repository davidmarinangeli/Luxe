package com.luxe.companion.ui.screens

import com.luxe.companion.ui.components.LocalPortrait
import com.luxe.companion.ui.components.LocalMenuPad
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.Guest
import com.luxe.companion.data.Ingredient
import com.luxe.companion.data.link.Linked
import com.luxe.companion.data.MenuKind
import com.luxe.companion.data.Need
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
import com.luxe.companion.ui.components.RoundIcon
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.drinkName
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.glassOf
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.Jakarta
import com.luxe.companion.ui.theme.LocalAppLocale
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

/** What a recipe lacks, in words: "vanilla syrup", "honey, cinnamon", "vanilla syrup + 4 more"; null when nothing. */
@Composable
internal fun needsText(missing: List<Need>): String? {
    if (missing.isEmpty()) return null
    val locale = LocalAppLocale.current
    // German nouns keep their capital.
    val names = missing.map { stringResource(it.alts.first().nameRes).let { n -> if (locale.language == "de") n else n.lowercase(locale) } }
    return if (names.size <= 2) names.joinToString(", ") else stringResource(R.string.menu_needs_more, names.first(), names.size - 1)
}

/** One cell of the Menu's shelf. */
private sealed interface Cell {
    data class Recipe(val drink: Drink, val missing: List<Need>) : Cell
    data object New : Cell
    data class Unlock(val item: Ingredient, val count: Int) : Cell
    data object All : Cell
}

/** Three cells under each other; [start] = the first column of its group. */
private class Shelf3(val kind: MenuKind?, val start: Boolean, val cells: List<Cell>)

/**
 * The Menu (owner, 2026-12-21, "B · Shelf"): opens in place on Home, under the same chip bar, and scrolls sideways like
 * every other list. Compact cells, three rows, the glass at the left, grouped by kind; kind chips jump to a group and
 * follow the scroll. The switch shows what My inventory can make or every recipe: one that misses something is dimmed,
 * names what it needs, and still opens.
 */
@Composable
fun MenuPanel(
    vm: LuxeViewModel, modifier: Modifier, onDrink: (Drink) -> Unit, onInventory: () -> Unit, onUnlock: () -> Unit,
    onNewDrink: () -> Unit = {},
) {
    val settings by vm.settings.collectAsState()
    val ready by vm.settingsReady.collectAsState()
    val all = menuDrinks()
    val have = remember(settings) { Pantry.have(settings) }
    val every = Pantry.showAll(settings)
    // Opening the Menu settles that first choice, so ticking the first item later does not hide the other recipes.
    LaunchedEffect(ready) {
        val now = vm.settings.value
        if (ready && Pantry.ALL_KEY !in now) vm.put(Pantry.ALL_KEY, if (Pantry.showAll(now)) "1" else "0")
    }
    val inKitchen = remember(all, have) { all.filter { Pantry.missing(it, have).isEmpty() } }
    val groups = remember(all, have, every) { Pantry.groups(if (every) all else inKitchen, have) }
    val fresh = remember(settings) { Linked.fresh(settings) }
    val portrait = LocalPortrait.current
    val columns = remember(groups, fresh, portrait) {
        val shelf = groups.map { (kind, drinks) ->
            kind to drinks.sortedBy { it.id !in fresh }.map { Cell.Recipe(it, Pantry.missing(it, have)) } + (if (kind == MenuKind.MINE) listOf(Cell.New) else emptyList())
        }
        val rest = if (every || inKitchen.size == all.size) emptyList()
        else listOf(null to Pantry.unlocks(all, have).take(2).map { (item, ds) -> Cell.Unlock(item, ds.size) } + Cell.All)
        (shelf + rest).flatMap { (kind, cells) -> cells.chunked(if (portrait) 1 else 3).mapIndexed { i, three -> Shelf3(kind, i == 0, three) } }
    }
    val chips = groups.filter { it.second.isNotEmpty() }
    val state = rememberLazyListState()
    val chipState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val groupGap = with(LocalDensity.current) { 12.dp.roundToPx() }
    val edgePx = with(LocalDensity.current) { 60.dp.roundToPx() }
    // A tapped chip stays lit until the shelf is dragged: a group near the end cannot reach the left edge.
    var tapped by remember(every) { mutableStateOf<MenuKind?>(null) }
    val dragged by state.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) { if (dragged) tapped = null }
    val inView by remember(columns) {
        derivedStateOf {
            // The last column that starts at the left edge or before it.
            val first = state.layoutInfo.visibleItemsInfo.lastOrNull { it.offset <= edgePx }?.index ?: 0
            val kind = columns.getOrNull(first)?.kind
            if (chips.any { it.first == kind }) kind else chips.firstOrNull()?.first
        }
    }
    val current = tapped?.takeIf { t -> chips.any { it.first == t } } ?: inView
    // The lit chip follows the list into view.
    LaunchedEffect(current) { chips.indexOfFirst { it.first == current }.takeIf { it >= 0 }?.let { chipState.animateScrollToItem(it) } }
    fun mode(all: Boolean) {
        vm.put(Pantry.ALL_KEY, if (all) "1" else "0")
        scope.launch { state.scrollToItem(0) }
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val switch: @Composable RowScope.() -> Unit = {
            Row(Modifier.glass(23.dp).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                ModeButton(stringResource(R.string.menu_inventory), inKitchen.size, !every) { mode(false) }
                ModeButton(stringResource(R.string.menu_all), all.size, every) { mode(true) }
            }
            RoundIcon(Icons.ShoppingList, stringResource(R.string.inv_edit), size = 46.dp, onClick = onInventory)
        }
        val kinds: @Composable (Modifier) -> Unit = { m ->
            LazyRow(
                m.fadeSides(back = false, more = chipState.canScrollForward, edge = 32.dp),
                state = chipState, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(chips, key = { it.first }) { (kind, drinks) ->
                    KindChip(stringResource(kind.nameRes), drinks.size, kind == current, news = kind == MenuKind.MINE && fresh.isNotEmpty()) {
                        tapped = kind
                        scope.launch {
                            val i = columns.indexOfFirst { it.kind == kind }
                            state.animateScrollToItem(i, if (i > 0) groupGap else 0)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            switch()
            if (!portrait) kinds(Modifier.weight(1f))
        }
        if (portrait) kinds(Modifier.fillMaxWidth())
        val cellOf: @Composable (Cell, Modifier) -> Unit = { cell, slot ->
            when (cell) {
                is Cell.Recipe -> RecipeCell(cell.drink, needsText(cell.missing), fresh[cell.drink.id], slot) { onDrink(cell.drink) }
                Cell.New -> ActCell(stringResource(R.string.my_new), slot, onClick = onNewDrink) {
                    Disc(LocalLuxe.current.fill) { LuxeIcon(Icons.Plus, 20.dp, LocalLuxe.current.onFill) }
                }
                is Cell.Unlock -> ActCell(stringResource(cell.item.nameRes), slot, stringResource(R.string.unlock_title), onUnlock) {
                    Disc { H("+${cell.count}", 16.sp, color = LocalLuxe.current.acc, tabular = true, maxLines = 1) }
                }
                Cell.All -> ActCell(stringResource(R.string.menu_all_recipes), slot, onClick = { mode(true) }) {
                    Disc { LuxeIcon(Icons.Book, 20.dp, LocalLuxe.current.acc) }
                }
            }
        }
        // Upright: one list, each kind under its name.
        if (portrait) LazyColumn(
            Modifier.fillMaxWidth().weight(1f), state = state, verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = LocalMenuPad.current),
        ) {
            itemsIndexed(columns) { i, col ->
                Column {
                    if (col.start && col.kind != null) H(stringResource(col.kind.nameRes), 18.sp, Modifier.padding(start = 4.dp, top = if (i > 0) 12.dp else 0.dp, bottom = 8.dp), maxLines = 1)
                    cellOf(col.cells.first(), Modifier.fillMaxWidth().height(74.dp))
                }
            }
        } else LazyRow(
            Modifier.fillMaxWidth().weight(1f).fadeSides(state.canScrollBackward, state.canScrollForward),
            state = state,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(columns) { i, col ->
                Column(
                    Modifier.padding(start = if (col.start && i > 0) 12.dp else 0.dp).width(232.dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val slot = Modifier.fillMaxWidth().weight(1f)
                    for (cell in col.cells) cellOf(cell, slot)
                    repeat(3 - col.cells.size) { Spacer(slot) }
                }
            }
        }
    }
}

/** Fades the left and right edge of a sideways list while there is more that way. */
private fun Modifier.fadeSides(back: Boolean, more: Boolean, edge: Dp = 48.dp) = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val e = edge.toPx() / size.width
        drawRect(
            Brush.horizontalGradient(
                0f to (if (back) Color.Transparent else Color.Black), e to Color.Black,
                1f - e to Color.Black, 1f to (if (more) Color.Transparent else Color.Black),
            ),
            blendMode = BlendMode.DstIn,
        )
    }

/** One side of the Menu's switch: its name and how many recipes it holds. */
@Composable
private fun ModeButton(label: String, count: Int, on: Boolean, onClick: () -> Unit) {
    val c = LocalLuxe.current
    Row(
        Modifier.press(onClick = onClick).height(40.dp).clip(RoundedCornerShape(20.dp)).background(if (on) c.inv else Color.Transparent)
            .semantics { selected = on }.padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, size = 14.sp, weight = if (on) FontWeight.Bold else FontWeight.SemiBold, color = if (on) c.onInv else c.soft, maxLines = 1)
        H(count.toString(), 14.sp, color = if (on) c.fill else c.mute, tabular = true, maxLines = 1)
    }
}

/** A recipe on the shelf: glass, name, and its sizes or what it still needs. */
@Composable
private fun RecipeCell(drink: Drink, needs: String?, from: String?, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val spec = remember(drink) { glassOf(drink) }
    // Came from another phone and not opened here yet: a dot, and whose it is in place of the sizes.
    CellFrame(modifier, onClick, glass = {
        if (from != null) com.luxe.companion.ui.components.NewsDot(Modifier.align(Alignment.TopStart).padding(start = 6.dp, top = 5.dp))
        DrinkGlass(
            spec, minOf(.72f, 44f / spec.h), Modifier.align(Alignment.BottomCenter).alpha(if (needs != null) .42f else 1f),
            steam = false, glow = false, pour = false,
        )
    }) {
        H(drinkName(drink), 16.sp, color = if (needs != null) c.soft else c.ink, maxLines = 2, minSize = 13.sp)
        // The longest names and needs give up a little size rather than a word.
        Txt(if (from != null) stringResource(R.string.link_from, from.ifBlank { stringResource(R.string.link_a_phone) }) else if (needs != null) "+ $needs" else tileSpec(drink).text, size = 14.sp, color = c.soft, maxLines = 2, lineHeight = 1.15.em, minSize = 12.sp)
    }
}

/** A cell that does something else: a new drink, what one more item would add, every recipe. */
@Composable
private fun ActCell(title: String, modifier: Modifier, sub: String? = null, onClick: () -> Unit, disc: @Composable BoxScope.() -> Unit) {
    val c = LocalLuxe.current
    CellFrame(modifier, onClick, glass = disc) {
        H(title, 16.sp, maxLines = 2, minSize = 14.sp)
        if (sub != null) Txt(sub, size = 14.sp, color = c.soft, maxLines = 1, minSize = 12.sp)
    }
}

@Composable
private fun CellFrame(modifier: Modifier, onClick: () -> Unit, glass: @Composable BoxScope.() -> Unit, text: @Composable ColumnScope.() -> Unit) {
    Row(
        modifier.press(onClick = onClick).glass(18.dp).padding(start = 6.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(64.dp, 60.dp), content = glass)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp), content = text)
    }
}

@Composable
private fun BoxScope.Disc(color: Color = LocalLuxe.current.chip, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.align(Alignment.Center).size(40.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center, content = content)
}

/** On a recipe: what the inventory lacks for it, and "I have it" to tick it without leaving. Guests never see it. */
@Composable
internal fun MissingBar(vm: LuxeViewModel, drink: Drink, settings: Map<String, String>) {
    val c = LocalLuxe.current
    val missing = Pantry.missing(drink, Pantry.have(settings))
    val text = needsText(missing)
    if (text == null || Guest.isOn(settings)) return
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.chip).border(1.dp, c.line, RoundedCornerShape(16.dp))
            .padding(start = 16.dp, end = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(stringResource(R.string.menu_needs, text), Modifier.weight(1f), size = 15.sp, maxLines = 2, lineHeight = 19.sp, minSize = 13.sp)
        LinkAction(stringResource(if (missing.size > 1) R.string.unlock_have_all else R.string.unlock_have), arrow = false) {
            missing.forEach { vm.put(it.alts.first().key, "1") }
        }
    }
}

/** A small kind chip of the Menu: name and count; lit while its group is in view. */
@Composable
private fun KindChip(label: String, count: Int, on: Boolean, news: Boolean = false, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier
            .press(onClick = onClick)
            .height(40.dp)
            .then(if (on) Modifier.clip(shape).background(c.inv) else Modifier.glass(shape))
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(label, size = 15.sp, weight = FontWeight.SemiBold, color = if (on) c.onInv else c.ink, maxLines = 1)
        H(count.toString(), 14.sp, color = if (on) c.fill else c.mute, tabular = true, maxLines = 1)
        if (news) com.luxe.companion.ui.components.NewsDot()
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
            Spacer(Modifier.width(12.dp))
            H(stringResource(R.string.unlock_title), 26.sp, maxLines = 1)
            Spacer(Modifier.width(14.dp))
            if (!portrait) Txt(stringResource(R.string.unlock_sub), Modifier.weight(1f), size = 14.sp, color = c.mute, maxLines = 1, minSize = 12.sp)
        }
        if (portrait) Txt(stringResource(R.string.unlock_sub), size = 15.sp, color = c.mute)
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
 * My inventory: generic ingredients in three groups, a tick each; a long press adds a brand or a note. The coffee in
 * the hopper heads the list as one read-only row that opens Beans.
 */
@OptIn(ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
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
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                BackButton(onBack)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    H(stringResource(R.string.inv_title), 26.sp, maxLines = 1)
                    Txt(stringResource(R.string.inv_sub), size = 14.sp, color = c.mute, maxLines = 1, minSize = 12.sp)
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
                                    onLong = { editing = ing },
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

/** Round glass "back" button at the start of a sub-screen's header. */
@Composable
internal fun BackButton(onBack: () -> Unit) {
    val c = LocalLuxe.current
    val desc = stringResource(R.string.rc_back)
    Box(
        Modifier.size(48.dp).semantics { contentDescription = desc }.press(onClick = onBack).glass(CircleShape),
        contentAlignment = Alignment.Center,
    ) { LuxeIcon(Icons.Back, 20.dp, c.ink) }
}
