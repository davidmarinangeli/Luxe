package com.luxe.companion.data.machine

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.luxe.companion.R
import org.json.JSONObject

/**
 * A drink the owner wrote down (issue #1 and the Reddit thread, 2026-12-14: "my husband writes down my drink
 * recipes"). Built from parts the machine knows: an optional coffee from the machine, an optional milk (frothed in
 * one of the machine's styles, or poured cold), ice, what goes in the cup first and a finishing touch. The steps
 * and the glass are generated from these parts, so the brew guide, the timer and the froth ear all work as for
 * the other recipes.
 */
data class MyDrink(
    val id: String,
    val name: String,
    /** A machine drink id (espresso_double, americano_single, cold_pressed_double…), or null: no coffee. */
    val base: String? = "espresso_double",
    /** Milk in ml; 0 is none. */
    val milkMl: Int = 0,
    /** How the milk is frothed; null with milk = poured cold, straight from the fridge. */
    val froth: Froth? = null,
    val ice: Boolean = false,
    /** What goes in the cup before anything else: "1 tsp vanilla syrup". Blank: nothing. */
    val inCup: String = "",
    /** The last touch: "dust with cocoa". Blank: none. */
    val finish: String = "",
) {
    val hasMilk: Boolean get() = milkMl > 0
}

/** The steps a [MyDrink] is made of, in order. */
enum class MyStep { CUP, COLD_MILK_FIRST, BASKET, BREW, JUG, FROTH, POUR, COLD_MILK, FINISH }

/** The bands of its glass, bottom-up. */
enum class MyLayer { CUP, COFFEE, MILK, FOAM }

object MyDrinks {
    const val ID_PREFIX = "my_"
    private const val KEY_PREFIX = "mydrink."

    fun key(id: String) = KEY_PREFIX + id

    fun newId(now: Long = System.currentTimeMillis()) = ID_PREFIX + now.toString(36)

    /** Coffee bases offered in the editor, in this order; the machine profile filters them. */
    val BASES = listOf(
        "espresso_single", "espresso_double", "espresso_quad",
        "americano_single", "americano_double",
        "cold_pressed_double", "cold_pressed_quad",
    )

    /** The owner's drinks as [Drink]s, newest first. Compose state, so Home and the recipe screen follow edits. */
    var all: List<Drink> by mutableStateOf(emptyList())
        private set

    /** Rebuilds [all] from the settings table (one JSON row per drink). */
    fun sync(settings: Map<String, String>) {
        val list = settings.entries
            .filter { it.key.startsWith(KEY_PREFIX) }
            .mapNotNull { (k, v) -> decode(k.removePrefix(KEY_PREFIX), v) }
            .sortedByDescending { it.id }
            .map(::toDrink)
        if (list.map { it.mine } != all.map { it.mine }) all = list
    }

    /** Right away, before the database round trip: the screen that opens next must find it. */
    fun upsert(m: MyDrink) {
        all = (listOf(toDrink(m)) + all.filter { it.id != m.id }).sortedByDescending { it.id }
    }

    fun remove(id: String) {
        all = all.filter { it.id != id }
    }

    fun find(id: String?): MyDrink? = all.firstOrNull { it.id == id }?.mine

    /** Iced with cold milk: milk and ice go in first and the coffee floats on top, like an iced latte. */
    private fun milkFirst(m: MyDrink) = m.ice && m.hasMilk && m.froth == null

    fun steps(m: MyDrink): List<MyStep> = buildList {
        if (m.inCup.isNotBlank() || m.ice) add(MyStep.CUP)
        if (milkFirst(m)) add(MyStep.COLD_MILK_FIRST)
        if (m.base != null) { add(MyStep.BASKET); add(MyStep.BREW) }
        if (m.hasMilk && m.froth != null) { add(MyStep.JUG); add(MyStep.FROTH); add(MyStep.POUR) }
        else if (m.hasMilk && !milkFirst(m)) add(MyStep.COLD_MILK)
        if (m.finish.isNotBlank()) add(MyStep.FINISH)
    }

    fun layers(m: MyDrink): List<MyLayer> = buildList {
        if (m.inCup.isNotBlank()) add(MyLayer.CUP)
        if (milkFirst(m)) { add(MyLayer.MILK); if (m.base != null) add(MyLayer.COFFEE) }
        else {
            if (m.base != null) add(MyLayer.COFFEE)
            if (m.hasMilk) add(MyLayer.MILK)
            if (m.hasMilk && m.froth != null) add(MyLayer.FOAM)
        }
    }

    /** The step that pours each layer of [layers]. */
    fun pours(m: MyDrink): List<Int> {
        val st = steps(m)
        fun at(vararg k: MyStep) = k.map { st.indexOf(it) }.firstOrNull { it >= 0 } ?: st.lastIndex
        return layers(m).map {
            when (it) {
                MyLayer.CUP -> at(MyStep.CUP)
                MyLayer.COFFEE -> at(MyStep.BREW)
                MyLayer.MILK -> at(MyStep.COLD_MILK_FIRST, MyStep.POUR, MyStep.COLD_MILK)
                MyLayer.FOAM -> at(MyStep.POUR)
            }
        }
    }

    /** What the editor checks before saving: a name, and coffee or milk. */
    fun valid(m: MyDrink) = m.name.isNotBlank() && (m.base != null || m.hasMilk)

    fun encode(d: MyDrink): String = JSONObject().apply {
        put("name", d.name)
        d.base?.let { put("base", it) }
        put("milk", d.milkMl)
        d.froth?.let { put("froth", it.name) }
        put("ice", d.ice)
        put("cup", d.inCup)
        put("finish", d.finish)
    }.toString()

    fun decode(id: String, json: String): MyDrink? = runCatching {
        val o = JSONObject(json)
        MyDrink(
            id = id,
            name = o.optString("name").ifBlank { return null },
            base = o.optString("base").takeIf { it.isNotBlank() },
            milkMl = o.optInt("milk", 0),
            froth = o.optString("froth").takeIf { it.isNotBlank() }?.let { f -> Froth.entries.firstOrNull { it.name == f } },
            ice = o.optBoolean("ice", false),
            inCup = o.optString("cup"),
            finish = o.optString("finish"),
        )
    }.getOrNull()

    fun toDrink(m: MyDrink): Drink = Drink(
        m.id, R.string.my_drink, Category.MINE, DrinkKind.RECIPE,
        froth = m.froth.takeIf { m.hasMilk },
        community = CommunityRecipe(m.base, m.milkMl.takeIf { it > 0 }, sourceRes = R.string.my_source),
        label = m.name.trim(),
        mine = m,
    )
}
