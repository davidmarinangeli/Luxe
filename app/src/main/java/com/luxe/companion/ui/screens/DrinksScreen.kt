package com.luxe.companion.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.Ingredient
import com.luxe.companion.data.MenuKind
import com.luxe.companion.data.Need
import com.luxe.companion.data.Pantry
import com.luxe.companion.data.link.Linked
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.Strength
import com.luxe.companion.ui.components.AlloyEdge
import com.luxe.companion.ui.components.AlloyInk
import com.luxe.companion.ui.components.DrinkGlass
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.Icons
import com.luxe.companion.ui.components.LocalMenuPad
import com.luxe.companion.ui.components.LocalPortrait
import com.luxe.companion.ui.components.LuxeIcon
import com.luxe.companion.ui.components.NewsDot
import com.luxe.companion.ui.components.Cross
import com.luxe.companion.ui.theme.DmSans
import com.luxe.companion.ui.components.Thing
import com.luxe.companion.ui.components.Txt
import com.luxe.companion.ui.components.drinkName
import com.luxe.companion.ui.components.fitOneLine
import com.luxe.companion.ui.components.glass
import com.luxe.companion.ui.components.cupSize
import com.luxe.companion.ui.components.glassOf
import com.luxe.companion.ui.components.press
import com.luxe.companion.ui.theme.LocalLuxe
import java.text.Normalizer

/** One cell of the drinks page. */
private sealed interface Cell {
    data class Of(val drink: Drink, val missing: List<Need>) : Cell
    data object New : Cell
    data class Unlock(val item: Ingredient, val count: Int) : Cell
}

/** A column of the shelf (upright: one row of the list); [start] = the first of its kind. */
private class Slot(val kind: MenuKind?, val start: Boolean, val cells: List<Cell>)

/** Small letters without accents, so "cafe" finds "Café au lait". */
private fun plain(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(MARKS, "")
private val MARKS = Regex("\\p{M}+")

/**
 * Every drink there is, on one page (owner, 2026-12-26): a search field and one row of tabs, My kitchen first (owner,
 * 2026-12-30): the things at home standing on a shelf, and the drinks they make. Elsewhere a recipe that misses something is
 * dimmed, says what, and still opens. All of them are a list upright and a shelf of three rows lying down; a kind with few
 * drinks fills the page with big tiles. [start] is the kind to open on, [kitchen] opens My kitchen.
 */
@Composable
fun DrinksScreen(
    vm: LuxeViewModel, onDrink: (Drink) -> Unit, onBack: () -> Unit, start: MenuKind? = null, kitchen: Boolean = false, onNewDrink: () -> Unit = {},
    onInventory: () -> Unit = {}, onUnlock: () -> Unit = {}, startQuery: String = "",
) {
    val settings by vm.settings.collectAsState()
    val portrait = LocalPortrait.current
    val all = allDrinks()
    val have = remember(settings) { Pantry.have(settings) }
    val fresh = remember(settings) { Linked.fresh(settings) }
    val groups = remember(all, have) { Pantry.groups(all, have) }
    val ready = remember(all, have) { Pantry.makeable(all, have) }
    var mine by rememberSaveable { mutableStateOf(kitchen) }
    var picked by rememberSaveable { mutableStateOf(start) }
    val kind = picked?.takeIf { k -> !mine && groups.any { it.first == k && it.second.isNotEmpty() } }

    var query by rememberSaveable { mutableStateOf(startQuery) }
    val typing = remember { MutableInteractionSource() }
    val focused by typing.collectIsFocusedAsState()
    val focus = LocalFocusManager.current
    val searching = focused || query.isNotBlank()
    val endSearch = { query = ""; focus.clearFocus() }
    BackHandler(searching, endSearch)

    fun cell(d: Drink) = Cell.Of(d, Pantry.missing(d, have))
    fun cellsOf(k: MenuKind, ds: List<Drink>) = ds.sortedBy { it.id !in fresh }.map(::cell) + if (k == MenuKind.MINE) listOf(Cell.New) else emptyList()
    // A drink is found by its name or by what goes in it, wherever the search starts.
    val words = if (query.isBlank()) emptyList() else all.map { d -> plain((listOf(drinkName(d)) + Pantry.needs(d).flatMap { n -> n.alts.map { stringResource(it.nameRes) } }).joinToString(" ")) }
    val found = remember(query, words) { plain(query.trim()).let { q -> all.filterIndexed { i, _ -> " ${words.getOrNull(i)}".contains(" $q") } } }
    // After the drinks of the kitchen, what one more thing would add.
    val beyond = Pantry.unlocks(all, have).take(2).map { (item, ds) -> Cell.Unlock(item, ds.size) }
    val sections: List<Pair<MenuKind?, List<Cell>>> = when {
        query.isNotBlank() -> listOf(null to found.sortedBy { !plain(it.label ?: "").contains(plain(query)) }.map(::cell))
        mine -> listOf(null to ready.map(::cell) + beyond)
        kind != null -> listOf(null to cellsOf(kind, groups.first { it.first == kind }.second))
        else -> groups.map { (k, ds) -> k to cellsOf(k, ds) }
    }
    val state = rememberLazyListState()
    val chipState = rememberLazyListState()
    val chips = groups.filter { it.second.isNotEmpty() }
    LaunchedEffect(kind, mine, query) { state.scrollToItem(0) }
    LaunchedEffect(kind) { chipState.animateScrollToItem(chips.indexOfFirst { it.first == kind }.let { if (it < 0) 0 else it + 1 }) }

    val cellOf: @Composable (Cell, Modifier) -> Unit = { cell, slot ->
        when (cell) {
            is Cell.Of -> DrinkCell(cell.drink, needsText(cell.missing), fresh[cell.drink.id], savedStrength(settings, cell.drink), slot) { onDrink(cell.drink) }
            Cell.New -> ActCell(stringResource(R.string.my_new), slot, onClick = onNewDrink) {
                Disc(LocalLuxe.current.fill) { LuxeIcon(Icons.Plus, 20.dp, LocalLuxe.current.onFill) }
            }
            is Cell.Unlock -> ActCell(stringResource(cell.item.nameRes), slot, stringResource(R.string.unlock_title), onUnlock) {
                Disc { H("+${cell.count}", 16.sp, color = LocalLuxe.current.acc, tabular = true, maxLines = 1) }
            }
        }
    }

    Column(Modifier.fillMaxSize().imePadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val tabs: @Composable (Modifier) -> Unit = { m ->
            LazyRow(
                m.fadeSides(chipState.canScrollBackward, chipState.canScrollForward, edge = 32.dp),
                state = chipState, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item { KindChip(stringResource(R.string.inv_title), mine, thing = Ingredient.VANILLA) { mine = true } }
                item { KindChip(stringResource(R.string.menu_all), !mine && kind == null) { mine = false; picked = null } }
                items(chips, key = { it.first }) { (k, _) ->
                    KindChip(stringResource(k.nameRes), k == kind, news = k == MenuKind.MINE && fresh.isNotEmpty()) { mine = false; picked = k }
                }
            }
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(if (portrait) 0.dp else 14.dp), verticalAlignment = Alignment.CenterVertically) {
            BackButton(if (searching) endSearch else onBack)
            SearchField(query, { query = it }, typing, if (portrait || searching) Modifier.weight(1f) else Modifier.width(196.dp)) { focus.clearFocus() }
            // While one searches the tabs step aside: the results need the room above the keyboard.
            if (!portrait && !searching) tabs(Modifier.weight(1f))
        }
        if (portrait && !searching) tabs(Modifier.fillMaxWidth())
        val board = mine && !searching
        val cells = sections.flatMap { it.second }
        val box = Modifier.fillMaxWidth().weight(1f)
        when {
            cells.isEmpty() -> Txt(stringResource(R.string.find_none), Modifier.padding(start = 4.dp, top = 8.dp), size = 16.sp, color = LocalLuxe.current.soft)
            kind != null && !searching && cells.size <= (if (portrait) 6 else 8) -> androidx.compose.runtime.key(kind) { BigTiles(cells, settings, fresh, box, onDrink, onNewDrink, onUnlock) }
            // Upright: one list, each kind under its name.
            portrait -> LazyColumn(
                box, state = state, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = LocalMenuPad.current),
            ) {
                if (board) {
                    item { Board(have, Modifier.fillMaxWidth(), onInventory) }
                    item { H(stringResource(R.string.kit_drinks, ready.size), 24.sp, Modifier.padding(start = 4.dp, top = 10.dp), maxLines = 2) }
                }
                sections.forEachIndexed { s, (k, list) ->
                    if (k != null) item { H(stringResource(k.nameRes), 18.sp, Modifier.padding(start = 4.dp, top = if (s > 0) 12.dp else 0.dp), maxLines = 1) }
                    items(list) { cellOf(it, Modifier.fillMaxWidth().height(74.dp)) }
                }
            }
            // Lying down: as many rows as there is height for, three on the dock, one above its keyboard.
            else -> Row(box, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (board) Board(have, Modifier.width(252.dp).fillMaxHeight(), onInventory)
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (board) H(stringResource(R.string.kit_drinks, ready.size), 16.sp, Modifier.padding(start = 4.dp), maxLines = 1)
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                        val rows = ((maxHeight + 8.dp) / 88.dp).toInt().coerceIn(1, 4)
                        val slots = remember(sections, rows) { sections.flatMap { (k, list) -> list.chunked(rows).mapIndexed { i, some -> Slot(k, i == 0, some) } } }
                        LazyRow(
                            Modifier.fillMaxSize().fadeSides(state.canScrollBackward, state.canScrollForward), state = state,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            itemsIndexed(slots) { i, col ->
                                Column(
                                    Modifier.padding(start = if (col.start && i > 0) 12.dp else 0.dp).width(232.dp).fillMaxHeight(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    val slot = Modifier.fillMaxWidth().weight(1f)
                                    for (one in col.cells) cellOf(one, slot)
                                    repeat(rows - col.cells.size) { Spacer(slot) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** What is at home, standing on the metal edge of a shelf: a tap opens My kitchen to add more. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Board(have: Set<Ingredient>, modifier: Modifier, onClick: () -> Unit) {
    val things = Ingredient.entries.filter { it in have }
    val ink = AlloyInk
    val edge = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    Column(modifier.press(onClick = onClick), verticalArrangement = Arrangement.Bottom) {
        if (!LocalPortrait.current) FlowRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.Center, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            things.take(8).forEach { Thing(it, 74.dp) }
        } else BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 4.dp)) {
            // Up to seven stand apart; more of them close ranks, each before the last.
            val some = things.take(12)
            val step = minOf(53.dp, (maxWidth - 52.dp) / (some.size - 1).coerceAtLeast(1))
            some.forEachIndexed { i, it -> Thing(it, 72.dp, Modifier.offset(x = step * i)) }
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(edge).background(AlloyEdge).padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Txt(stringResource(R.string.kit_n, things.size), Modifier.weight(1f), size = 16.sp, weight = FontWeight.SemiBold, color = ink, maxLines = 2)
            LuxeIcon(Icons.Plus, 18.dp, ink)
            Txt(stringResource(R.string.kit_add), size = 16.sp, weight = FontWeight.Bold, color = ink, maxLines = 1)
        }
    }
}

/** The page's own search: a dark well with a lens, and a cross that empties it. */
@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, typing: MutableInteractionSource, modifier: Modifier, onDone: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(24.dp)
    BasicTextField(
        value = query, onValueChange = { onChange(it.take(32)) }, modifier = modifier, singleLine = true, interactionSource = typing,
        textStyle = TextStyle(color = c.ink, fontSize = 16.sp, fontFamily = DmSans, fontWeight = FontWeight.Medium), cursorBrush = SolidColor(c.acc),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { onDone() }),
        decorationBox = { field ->
            Row(
                Modifier.height(48.dp).glass(shape).padding(start = 16.dp, end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                LuxeIcon(Icons.Search, 20.dp, c.soft)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Txt(stringResource(R.string.find_hint), size = 16.sp, color = c.soft, maxLines = 1, minSize = 13.sp)
                    field()
                }
                if (query.isNotEmpty()) {
                    val label = stringResource(R.string.find_clear)
                    Box(Modifier.size(40.dp).press { onChange("") }.semantics { contentDescription = label }, contentAlignment = Alignment.Center) { LuxeIcon(Cross, 18.dp, c.soft) }
                }
            }
        },
    )
}

/**
 * The few drinks of one kind, as big as the page lets them be: two wide upright, one or two rows lying down. The names (and
 * the lines under them) share one size and one line count, taken from the longest, so every tile has the same layout.
 */
@Composable
private fun BigTiles(cells: List<Cell>, settings: Map<String, String>, fresh: Map<String, String>, modifier: Modifier, onDrink: (Drink) -> Unit, onNewDrink: () -> Unit, onUnlock: () -> Unit) {
    val gap = 12.dp
    val portrait = LocalPortrait.current
    BoxWithConstraints(modifier) {
        val rows = if (portrait) (cells.size + 1) / 2 else if (cells.size <= 4) 1 else 2
        val across = if (portrait) 2 else ((cells.size + rows - 1) / rows).coerceAtLeast(3)
        val tileW = (maxWidth - gap * (across - 1)) / across
        // A tile much wider than it is high (two rows on the dock) has its cup beside the words, not over them.
        val beside = !portrait && rows == 2
        val cup = if (beside) tileW * .36f else 0.dp
        val textW = with(LocalDensity.current) { (tileW - 28.dp - cup).roundToPx() }
        val drinks = cells.filterIsInstance<Cell.Of>()
        val names = drinks.map { drinkName(it.drink) }
        val lines = drinks.map { tileLine(it.drink, needsText(it.missing), fresh[it.drink.id], savedStrength(settings, it.drink)).text }
        val nameOne = fitOneLine(names, textW, 20.sp, 16.sp)
        // On two lines a single long word still has to fit: "Quad-Americano" beside its cup.
        val nameSize = nameOne ?: fitOneLine(names.flatMap { it.split(' ') }, textW, 16.sp, 14.sp) ?: 14.sp
        val nameLines = if (nameOne != null) 1 else 2
        val lineOne = fitOneLine(lines, textW, 16.sp, 14.sp, heading = false)
        val lineSize = lineOne ?: 14.sp
        val lineCount = if (lineOne != null) 1 else 2
        val textH = (nameSize.value * 1.15f * nameLines).dp + 3.dp + (lineSize.value * 1.25f * lineCount).dp
        val pad = if (portrait) LocalMenuPad.current else 0.dp
        val fair = (maxHeight - pad - gap * (rows - 1f)) / rows
        val tileH = if (portrait) fair.coerceIn(150.dp + textH, 300.dp) else fair
        // Room left for the glass, the steam above it and the floor glow under it.
        val stage = if (beside) tileH - 28.dp else tileH - 32.dp - textH
        val tallest = drinks.maxOfOrNull { cupSize(glassOf(it.drink)).second } ?: 1f
        val widest = drinks.maxOfOrNull { cupSize(glassOf(it.drink)).first } ?: 1f
        val scale = minOf((stage.value - 14f) / tallest, ((if (beside) cup else tileW).value - (if (beside) 8f else 44f)) / widest).coerceIn(.5f, 2f)
        Column(if (portrait) Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = pad) else Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
            cells.chunked(across).forEachIndexed { r, some ->
                Row(Modifier.fillMaxWidth().height(tileH), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    some.forEachIndexed { i, one ->
                        val slot = Modifier.weight(1f).fillMaxHeight()
                        if (one is Cell.Of) DrinkTile(
                            one.drink, r * across + i, scale, nameSize, nameLines, lineSize, lineCount, slot,
                            strength = savedStrength(settings, one.drink), needs = needsText(one.missing), from = fresh[one.drink.id], cup = cup,
                        ) { onDrink(one.drink) }
                        else {
                            val c = LocalLuxe.current
                            val (title, act) = when (one) {
                                is Cell.Unlock -> stringResource(one.item.nameRes) to onUnlock
                                else -> stringResource(R.string.my_new) to onNewDrink
                            }
                            val disc: @Composable BoxScope.() -> Unit = {
                                when (one) {
                                    is Cell.Unlock -> Disc { H("+${one.count}", 16.sp, color = c.acc, tabular = true, maxLines = 1) }
                                    else -> Disc(c.fill) { LuxeIcon(Icons.Plus, 20.dp, c.onFill) }
                                }
                            }
                            TileFrame(slot.press(onClick = act).glass(24.dp), cup, disc) {
                                H(title, nameSize, maxLines = 2, minSize = 13.sp)
                                if (one is Cell.Unlock) Txt(stringResource(R.string.unlock_title), size = lineSize, color = c.soft, maxLines = 2)
                            }
                        }
                    }
                    repeat(across - some.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** A tab of the row; the one in use is lit. My kitchen's carries a [thing] of it. */
@Composable
private fun KindChip(label: String, on: Boolean, news: Boolean = false, thing: Ingredient? = null, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.press(onClick = onClick).height(44.dp).then(if (on) Modifier.clip(shape).background(c.inv) else Modifier.glass(shape))
            .semantics { selected = on }.padding(start = if (thing != null) 12.dp else 18.dp, end = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (thing != null) Thing(thing, 30.dp)
        Txt(label, size = 16.sp, weight = FontWeight.SemiBold, color = if (on) c.onInv else c.ink, maxLines = 1)
        if (news) NewsDot()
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

/** A drink on the shelf: glass, name, and its sizes or what it still needs. */
@Composable
private fun DrinkCell(drink: Drink, needs: String?, from: String?, strength: Strength, modifier: Modifier, onClick: () -> Unit) {
    val c = LocalLuxe.current
    val spec = glassOf(drink)
    // Came from another phone and not opened here yet: a dot, and whose it is in place of the sizes.
    CellFrame(modifier, onClick, glass = {
        if (from != null) NewsDot(Modifier.align(Alignment.TopStart).padding(start = 6.dp, top = 5.dp))
        DrinkGlass(
            spec, .62f, Modifier.align(Alignment.BottomCenter).alpha(if (needs != null) .42f else 1f), max = 60f,
        )
    }) {
        H(drinkName(drink), 16.sp, color = if (needs != null) c.soft else c.ink, maxLines = 2, minSize = 13.sp)
        // The longest names and needs give up a little size rather than a word.
        Txt(tileLine(drink, needs, from, strength), size = 14.sp, color = c.soft, maxLines = 2, lineHeight = 17.sp)
    }
}

/** A cell that does something else: a new drink, what one more item would add. */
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
