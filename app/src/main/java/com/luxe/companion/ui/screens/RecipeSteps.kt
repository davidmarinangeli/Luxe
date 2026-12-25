package com.luxe.companion.ui.screens

import com.luxe.companion.ui.components.EarRow
import com.luxe.companion.ui.components.drinkName
import androidx.compose.ui.platform.LocalContext
import com.luxe.companion.ui.theme.LocalMachineProfile
import android.os.SystemClock
import androidx.compose.runtime.mutableLongStateOf
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luxe.companion.LuxeViewModel
import com.luxe.companion.R
import com.luxe.companion.data.machine.Basket
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.Froth
import com.luxe.companion.data.machine.FrothMode
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MyDrinks
import com.luxe.companion.data.machine.MyStep
import com.luxe.companion.ui.components.H
import com.luxe.companion.ui.components.density
import com.luxe.companion.scale.WeighTask
import com.luxe.companion.ui.components.Lab
import com.luxe.companion.ui.theme.LocalLuxe

/**
 * [froth]: the START FROTH step, where the mic listens for the frother's beeps. [video]: the clip from Ninja's
 * "Getting started" video the left panel plays on this step (owner chose V1, 2026-12-12).
 */
internal class RStep(
    /** The title's string name: the guide names the step from it. */
    val k: String,
    val title: String, val detail: String, val guide: Boolean = false, val froth: Boolean = false,
    val video: RecipeClip? = if (froth) RecipeClip.FROTH else null,
    /** What this step pours, for the scale. */
    val weigh: WeighTask.Fill? = null,
    /** The foam a froth step makes. */
    val foam: Froth? = null,
)

private fun milkG(ml: Int, inJug: Boolean) = WeighTask.Fill(WeighTask.Label.MILK, ml * WeighTask.Label.MILK.density(), inJug)

/** The filter guide's "grind" step (0-based). */
internal const val FILTER_GRIND = 3

/**
 * What step [i] (0-based) weighs: what the step itself says, else the recipes' single-ingredient amounts, from their
 * own texts. Spoonfuls and mixed glasses are left alone.
 */
internal fun weighOf(d: Drink, i: Int, own: WeighTask.Fill?, single: Boolean): WeighTask.Fill? {
    if (own != null) return own
    val milk = d.community?.milkMl?.let { if (single) it / 2 else it }
    fun fill(l: WeighTask.Label, g: Double) = WeighTask.Fill(l, g, inJug = false)
    return when (d.id to i) {
        "cr_cortado" to 4, "cr_marocchino" to 5, "cr_honey_cinnamon" to 5, "cr_caramel_macchiato" to 5, "cr_cookie_butter" to 5,
        "cr_cinnamon_dolce" to 5, "cr_flat_white_cafe" to 4, "cr_spanish_latte" to 3, "cr_oatmeal_cookie" to 3, "cr_brown_sugar" to 3,
        "cr_pistachio_latte" to 3, "cr_iced_mocha" to 3, "cr_dirty_matcha" to 1,
        -> milk?.let { milkG(it, inJug = false) }
        "recipe_cold_brew_foam" to 2, "cr_salted_caramel_cold" to 3, "cr_pumpkin_cream" to 3, "cr_vanilla_sweet_cold_brew" to 3, "cr_cheesecake_foam" to 3,
        -> WeighTask.Fill(WeighTask.Label.CREAM, 90 * WeighTask.Label.CREAM.density(), inJug = true)
        "recipe_hot_cocoa" to 1 -> milkG(150, inJug = true)
        "cr_espresso_tonic" to 0 -> fill(WeighTask.Label.TONIC, if (single) 100.0 else 150.0)
        "cr_affogato" to 0 -> fill(WeighTask.Label.GELATO, 90.0)
        "cr_cookie_butter" to 0, "cr_pistachio_latte" to 0 -> fill(WeighTask.Label.SPREAD, 15.0)
        else -> null
    }
}

/** Optional local step clip name and aspect ratio (`assets/clips/<model>/<name>.mp4`). */
internal enum class RecipeClip(val clipName: String, val w: Float, val h: Float) {
    MILK_TYPE("froth_01", 520f, 520f),
    FROTH("froth_02", 520f, 520f),
    POUR("brew_06", 600f, 480f),
}

/** The machine drink a recipe brews, when it brews one (the single variant is built from an espresso double). */
internal fun espressoBase(d: Drink): Drink? {
    // A filter base (Vietnamese iced coffee, the cold-brew foams) has no espresso to scale: the recipe brews it itself.
    val id = d.recipe?.base?.takeIf { it.startsWith("espresso") } ?: d.community?.base?.takeIf { !it.startsWith("filter_") }
    return id?.let { MachineFacts.drink(it) }
}

/** Milk of the double version, used for the coffee-to-milk ratio of the single version. */
internal fun baseMilk(d: Drink): Int? = d.recipe?.milkMl ?: d.community?.milkMl

/** How many steps the double version of [d] has, on the machine in LocalMachineProfile (tests: pours vs steps). */
@Composable
internal fun recipeStepCount(d: Drink): Int = recipeSteps(d, espressoBase(d), baseMilk(d), null, "M").size

/** The step (0-based) that pours each layer of [recipeGlass], bottom-up; exported to the web's machine.json for parity. */
internal fun pourMap(id: String): List<Int>? = when (id) {
    "recipe_flat_white", "recipe_cappuccino", "recipe_latte" -> listOf(1, 4, 4)
    "recipe_cafe_au_lait" -> listOf(1, 4)
    "recipe_cold_brew_foam" -> listOf(1, 4)
    "recipe_hot_cocoa" -> listOf(3, 3)
    "cr_matcha_cloud" -> listOf(2, 3)
    "cr_matcha_hot" -> listOf(2, 2)
    "cr_matcha_iced" -> listOf(0, 1, 2)
    "cr_brown_sugar" -> listOf(0, 3, 2)
    "cr_sweet_cream" -> listOf(0, 2)
    "cr_ice_cubes" -> listOf(1)
    "cr_cortado" -> listOf(1, 4, 4)
    "cr_marocchino" -> listOf(0, 2, 5, 5)
    "cr_mocha" -> listOf(0, 2, 5, 5)
    "cr_honey_cinnamon" -> listOf(0, 2, 5, 5)
    "cr_caramel_macchiato" -> listOf(0, 5, 6, 5)
    "cr_affogato" -> listOf(0, 3)
    "cr_shakerato" -> listOf(4, 4)
    "cr_freddo_cappuccino" -> listOf(4, 4)
    "cr_spanish_latte" -> listOf(0, 2, 3)
    "cr_oatmeal_cookie" -> listOf(0, 2, 3)
    "cr_espresso_tonic" -> listOf(0, 3)
    "cr_dirty_chai" -> listOf(0, 0, 3)
    "cr_london_fog" -> listOf(0, 4, 4)
    "cr_cookie_butter", "cr_white_mocha", "cr_maple_latte", "cr_lavender_oat", "cr_cinnamon_dolce", "cr_irish_cream" -> listOf(0, 2, 5, 5)
    "cr_pistachio_latte", "cr_iced_mocha" -> listOf(0, 2, 3)
    "cr_dirty_matcha" -> listOf(0, 1, 4)
    "cr_proffee" -> listOf(0, 3)
    "cr_espresso_martini" -> listOf(4, 4)
    "cr_cheesecake_foam" -> listOf(0, 0, 2, 6)
    "cr_vietnamese_iced" -> listOf(1, 2)
    "cr_salted_caramel_cold", "cr_vanilla_sweet_cold_brew" -> listOf(1, 2, 5)
    "cr_pumpkin_cream" -> listOf(1, 2, 6)
    "cr_flat_white_cafe" -> listOf(1, 4, 4)
    else -> null
}

/** The string's own name in strings.xml. */
@Composable
private fun keyOf(id: Int): String = LocalContext.current.resources.getResourceEntryName(id)

@Composable
internal fun recipeSteps(d: Drink, base: Drink?, milk: Int?, grind: Int?, temp: String): List<RStep> {
    @Composable fun s(t: Int, dt: Int) = RStep(keyOf(t), stringResource(t), stringResource(dt))
    val baseName = base?.let { drinkName(it).lowercase() } ?: ""
    val profile = LocalMachineProfile.current

    @Composable fun basketStep(): RStep = RStep(
        "rs_basket", stringResource(R.string.rs_basket, stringResource(base!!.basket!!.nameRes).lowercase()),
        stringResource(R.string.rs_basket_detail_esp, baseName, num(base.doseG ?: 0.0), num(base.outputMl.values.firstOrNull() ?: 0.0)),
    )

    /** Filter coffee's basket: the Luxe basket on full-size models; on the Minis the double (and Luxe for 10–12 oz in the US). */
    @Composable fun filterBasketStep(): RStep = when {
        !profile.isMini -> s(R.string.rs_filter_basket, R.string.rs_filter_basket_detail)
        profile.hasLuxeBasket -> s(R.string.rs_filter_basket_size, R.string.rs_filter_basket_detail_mini_us)
        else -> RStep(
            "rs_basket", stringResource(R.string.rs_basket, stringResource(Basket.DOUBLE.nameRes).lowercase()),
            stringResource(R.string.rs_filter_basket_detail_mini_eu),
        )
    }

    /** Brew straight onto what is in the cup (a spread, sauce or syrup): the hot shot melts it. */
    @Composable fun brewOver(): RStep = RStep("cs_brew_over", stringResource(R.string.cs_brew_over, baseName), stringResource(R.string.cs_melt), guide = true)

    @Composable fun brewStep(): RStep = RStep(
        "rs_brew", stringResource(R.string.rs_brew, baseName),
        if (grind != null) stringResource(R.string.rs_brew_detail, grind.toString()) else stringResource(R.string.rs_brew_detail_nogrind),
        guide = true, video = RecipeClip.POUR,
    )

    val jugMin = profile.jugMinMl
    val jugMax = profile.jugMaxMl

    /** Fill the jug between its MIN and MAX lines (65–235 ml standard, 65–355 ml Pro XL). */
    @Composable fun jugStep(m: Int): RStep = when {
        m < jugMin -> RStep("rs_jug_min", stringResource(R.string.rs_jug_min), stringResource(R.string.rs_jug_min_detail, m, jugMin), weigh = milkG(jugMin, true))
        m > jugMax -> RStep("rs_jug_max", stringResource(R.string.rs_jug_max), stringResource(if (profile.isMini) R.string.rs_jug_max_detail_mini else R.string.rs_jug_max_detail, m, jugMax), weigh = milkG(jugMax, true))
        else -> RStep("rs_jug", stringResource(R.string.rs_jug, m), stringResource(if (profile.isMini) R.string.gs_froth_jug_detail_mini else R.string.rs_jug_detail), weigh = milkG(m, true))
    }

    @Composable fun manualStretchRes(f: Froth): Pair<Int, Int> = when (f) {
        Froth.STEAMED -> R.string.gs_wand_stretch_steamed to R.string.gs_wand_stretch_steamed_detail
        Froth.THICK, Froth.EXTRA_THICK -> R.string.gs_wand_stretch_thick to R.string.gs_wand_stretch_thick_detail
        Froth.THIN, Froth.COLD_FOAM -> R.string.gs_wand_stretch_thin to R.string.gs_wand_stretch_thin_detail
    }

    @Composable fun frothStep(f: Froth): RStep = if (profile.frothMode == FrothMode.MANUAL) {
        val (titleRes, detailRes) = manualStretchRes(f)
        RStep(
            keyOf(titleRes), stringResource(titleRes),
            listOf(
                stringResource(R.string.gs_wand_purge_detail),
                stringResource(detailRes),
                stringResource(R.string.gs_wand_heat_detail),
                stringResource(R.string.gs_wand_clean_detail),
            ).joinToString(" "),
            foam = f,
        )
    } else {
        RStep(
            "rs_froth", stringResource(R.string.rs_froth, stringResource(f.nameRes)),
            stringResource(if (profile.isMini) R.string.rs_froth_detail_plus else R.string.rs_froth_detail), froth = true, foam = f,
        )
    }

    /** Pour the frothed milk; below the MIN line only part of the jug goes in. */
    @Composable fun pourStep(m: Int) = RStep(
        "rs_pour", stringResource(R.string.rs_pour),
        if (m < MachineFacts.JUG_MIN_ML) stringResource(R.string.rs_pour_part, m) else stringResource(R.string.rs_pour_detail),
        weigh = milkG(m, false),
    )

    d.mine?.let { m ->
        val milkMl = m.milkMl
        return MyDrinks.steps(m).map { k ->
            when (k) {
                MyStep.CUP -> RStep(
                    "my_s_cup", stringResource(R.string.my_s_cup),
                    (m.cup.map { extraText(it) } + listOfNotNull(if (m.ice) stringResource(R.string.my_s_ice) else null))
                        .joinToString(" + ").replaceFirstChar { it.uppercase() } + ".",
                )
                MyStep.COLD_MILK_FIRST, MyStep.COLD_MILK -> RStep("my_s_cold_milk", stringResource(R.string.my_s_cold_milk, milkMl), stringResource(R.string.my_s_cold_milk_detail), weigh = milkG(milkMl, false))
                MyStep.BASKET -> RStep(
                    "rs_basket", stringResource(R.string.rs_basket, stringResource(base!!.basket!!.nameRes).lowercase()),
                    stringResource(R.string.my_s_basket_detail, baseName),
                )
                MyStep.BREW -> brewStep()
                MyStep.JUG -> jugStep(milkMl)
                MyStep.FROTH -> if (profile.frothMode == FrothMode.MANUAL) {
                    frothStep(m.froth!!)
                } else {
                    RStep(
                        "rs_froth", stringResource(R.string.rs_froth, stringResource(m.froth!!.nameRes)),
                        stringResource(if (m.plant) R.string.my_s_froth_plant else R.string.my_s_froth_dairy), froth = true, foam = m.froth,
                    )
                }
                MyStep.POUR -> pourStep(milkMl)
                MyStep.FINISH -> RStep("my_s_finish", stringResource(R.string.my_s_finish), m.top.map { extraText(it) }.joinToString(", ").replaceFirstChar { it.uppercase() } + ".")
            }
        }
    }
    return when (d.id) {
        "recipe_flat_white", "recipe_cappuccino", "recipe_latte" -> buildList {
            add(basketStep()); add(brewStep()); add(jugStep(milk!!)); add(frothStep(d.froth!!))
            val partial = milk < MachineFacts.JUG_MIN_ML
            add(RStep("rs_pour", stringResource(R.string.rs_pour), if (partial) stringResource(R.string.rs_pour_part, milk) else stringResource(R.string.rs_pour_detail), weigh = milkG(milk, false)))
        }
        "recipe_cafe_au_lait" -> listOf(
            filterBasketStep(),
            s(R.string.rs_filter_classic, R.string.rs_filter_classic_detail),
            s(R.string.rs_aulait_jug, if (profile.isMini) R.string.rs_aulait_jug_detail_mini else R.string.rs_aulait_jug_detail),
            frothStep(Froth.STEAMED),
            RStep("rs_pour", stringResource(R.string.rs_pour), stringResource(R.string.rs_aulait_pour_detail)),
        )
        "recipe_cold_brew_foam" -> listOf(
            filterBasketStep(),
            s(R.string.rs_coldbrew, R.string.rs_coldbrew_detail),
            s(R.string.rs_cream_jug, R.string.rs_cream_jug_detail),
            frothStep(Froth.COLD_FOAM),
            RStep("rs_pour", stringResource(R.string.rs_pour), stringResource(R.string.rs_foam_top)),
        )
        "recipe_hot_cocoa" -> listOf(
            s(R.string.rs_cocoa_cup, R.string.rs_cocoa_cup_detail),
            RStep("rs_jug", stringResource(R.string.rs_jug, 150), stringResource(R.string.rs_jug_detail)),
            frothStep(Froth.THICK),
            RStep("rs_pour", stringResource(R.string.rs_pour), stringResource(R.string.rs_cocoa_pour)),
        )
        // ----- first batch from the owner's catalogue (2026-12-11): flavourings in the cup, only milk in the jug -----
        "cr_cortado" -> listOf(
            basketStep(), brewStep(), jugStep(milk!!), frothStep(Froth.THIN),
            RStep("rs_pour", stringResource(R.string.rs_pour), stringResource(R.string.cs_cortado_pour, milk)),
        )
        "cr_marocchino" -> listOf(
            s(R.string.cs_maro_glass, R.string.cs_maro_glass_detail),
            basketStep(),
            RStep("cs_brew_into", stringResource(R.string.cs_brew_into, baseName), stringResource(R.string.cs_maro_brew_detail), guide = true),
            jugStep(milk!!), frothStep(Froth.THIN),
            RStep("cs_maro_pour", stringResource(R.string.cs_maro_pour), stringResource(R.string.cs_maro_pour_detail, milk)),
        )
        "cr_mocha" -> listOf(
            s(R.string.cs_mocha_cup, R.string.cs_mocha_cup_detail),
            basketStep(),
            RStep("cs_brew_on_chocolate", stringResource(R.string.cs_brew_on_chocolate, baseName), stringResource(R.string.cs_stir_smooth), guide = true),
            jugStep(milk!!), frothStep(Froth.THIN), pourStep(milk),
        )
        "cr_honey_cinnamon" -> listOf(
            s(R.string.cs_honey_cup, R.string.cs_honey_cup_detail),
            basketStep(),
            RStep("cs_brew_on_honey", stringResource(R.string.cs_brew_on_honey, baseName), stringResource(R.string.cs_honey_brew_detail), guide = true),
            jugStep(milk!!), frothStep(Froth.THIN),
            RStep("cs_honey_pour", stringResource(R.string.cs_honey_pour), stringResource(R.string.cs_honey_pour_detail)),
        )
        "cr_caramel_macchiato" -> listOf(
            s(R.string.cs_cm_glass, R.string.cs_cm_glass_detail),
            basketStep(),
            jugStep(milk!!),
            RStep("cs_brew_aside", stringResource(R.string.cs_brew_aside, baseName), stringResource(R.string.cs_cm_brew_detail), guide = true),
            frothStep(Froth.THIN),
            RStep("cs_cm_milk", stringResource(R.string.cs_cm_milk), stringResource(R.string.cs_cm_milk_detail)),
            RStep("cs_cm_top", stringResource(R.string.cs_cm_top), stringResource(R.string.cs_cm_top_detail)),
        )
        "cr_affogato" -> listOf(
            s(R.string.cs_aff_cup, R.string.cs_aff_cup_detail),
            basketStep(),
            RStep("cs_brew_aside", stringResource(R.string.cs_brew_aside, baseName), stringResource(R.string.cs_aff_brew_detail), guide = true),
            s(R.string.cs_aff_pour, R.string.cs_aff_pour_detail),
        )
        "cr_shakerato" -> listOf(
            s(R.string.cs_shk_sugar, R.string.cs_shk_sugar_detail),
            basketStep(),
            RStep("cs_brew_on_sugar", stringResource(R.string.cs_brew_on_sugar, baseName), stringResource(R.string.cs_strong_stir), guide = true),
            s(R.string.cs_shk_shake, R.string.cs_shk_shake_detail),
            s(R.string.cs_shk_pour, R.string.cs_shk_pour_detail),
        )
        "cr_freddo_cappuccino" -> listOf(
            basketStep(),
            RStep("cs_brew_on_sugar", stringResource(R.string.cs_brew_on_sugar, baseName), stringResource(R.string.cs_freddo_brew_detail), guide = true),
            jugStep(milk!!), frothStep(Froth.COLD_FOAM),
            s(R.string.cs_freddo_glass, R.string.cs_freddo_glass_detail),
        )
        "cr_spanish_latte" -> listOf(
            s(R.string.cs_sp_glass, R.string.cs_sp_glass_detail),
            basketStep(),
            RStep("cs_brew_on_condensed", stringResource(R.string.cs_brew_on_condensed, baseName), stringResource(R.string.cs_strong_stir), guide = true),
            RStep("cs_ice_milk", stringResource(R.string.cs_ice_milk, milk ?: 170), stringResource(R.string.cs_sp_milk_detail)),
        )
        "cr_oatmeal_cookie" -> listOf(
            s(R.string.cs_oat_glass, R.string.cs_oat_glass_detail),
            basketStep(),
            RStep("cs_oat_brew", stringResource(R.string.cs_oat_brew), stringResource(R.string.cs_oat_brew_detail), guide = true),
            RStep("cs_oat_milk", stringResource(R.string.cs_oat_milk, milk ?: 240), stringResource(R.string.cs_oat_milk_detail)),
        )
        "cr_espresso_tonic" -> listOf(
            s(R.string.cs_tonic_glass, R.string.cs_tonic_glass_detail),
            basketStep(),
            RStep("cs_brew_aside", stringResource(R.string.cs_brew_aside, baseName), stringResource(R.string.cs_tonic_brew_detail), guide = true),
            s(R.string.cs_tonic_pour, R.string.cs_tonic_pour_detail),
        )
        "cr_dirty_chai" -> listOf(
            RStep("cs_chai_glass", stringResource(R.string.cs_chai_glass), stringResource(R.string.cs_chai_glass_detail, milk ?: 150)),
            basketStep(),
            RStep("cs_brew_aside", stringResource(R.string.cs_brew_aside, baseName), stringResource(R.string.cs_chai_brew_detail), guide = true),
            s(R.string.cs_chai_pour, R.string.cs_chai_pour_detail),
        )
        "cr_london_fog" -> listOf(
            s(R.string.cs_fog_tea, R.string.cs_fog_tea_detail),
            s(R.string.cs_fog_vanilla, R.string.cs_fog_vanilla_detail),
            jugStep(milk ?: 120), frothStep(Froth.THIN),
            RStep("rs_pour", stringResource(R.string.rs_pour), stringResource(R.string.cs_fog_pour)),
        )
        "cr_matcha_cloud" -> listOf(
            s(R.string.cs_cloud_jug, R.string.cs_cloud_jug_detail),
            frothStep(Froth.COLD_FOAM),
            s(R.string.cs_cloud_glass, R.string.cs_cloud_glass_detail),
            RStep("rs_pour", stringResource(R.string.rs_pour), stringResource(R.string.cs_cloud_pour)),
        )
        "cr_matcha_hot" -> listOf(
            s(R.string.cs_hot_jug, R.string.cs_hot_jug_detail),
            frothStep(Froth.STEAMED),
            RStep("rs_pour", stringResource(R.string.rs_pour), stringResource(R.string.cs_hot_pour)),
        )
        "cr_matcha_iced" -> listOf(
            s(R.string.cs_iced_paste, R.string.cs_iced_paste_detail),
            s(R.string.cs_iced_milk, R.string.cs_iced_milk_detail),
            s(R.string.cs_iced_foam, R.string.cs_iced_foam_detail),
        )
        "cr_brown_sugar" -> listOf(
            s(R.string.cs_bs_glass, R.string.cs_bs_glass_detail),
            basketStep(),
            RStep("cs_bs_brew", stringResource(R.string.cs_bs_brew, baseName), stringResource(R.string.cs_bs_brew_detail), guide = true),
            RStep("cs_bs_milk", stringResource(R.string.cs_bs_milk, milk ?: 165), stringResource(R.string.cs_bs_milk_detail)),
        )
        "cr_sweet_cream" -> listOf(
            s(R.string.cs_sc_jug, R.string.cs_sc_jug_detail),
            frothStep(Froth.COLD_FOAM),
            RStep("rs_pour", stringResource(R.string.rs_pour), stringResource(R.string.cs_on_top)),
            s(R.string.cs_sc_clean, R.string.cs_sc_clean_detail),
        )
        "cr_ice_cubes" -> listOf(
            filterBasketStep(),
            s(R.string.cs_ice_brew, R.string.cs_ice_brew_detail),
            s(R.string.cs_ice_tray, R.string.cs_ice_tray_detail),
        )
        // ----- second batch (2026-12-21): flavourings in the cup (or folded into the foam after), only milk/cream in the jug -----
        "cr_cookie_butter" -> listOf(
            s(R.string.cs_cb_cup, R.string.cs_cb_cup_detail), basketStep(), brewOver(), jugStep(milk!!), frothStep(Froth.THIN),
            s(R.string.cs_cb_pour, R.string.cs_cb_pour_detail),
        )
        "cr_white_mocha" -> listOf(
            s(R.string.cs_wm_cup, R.string.cs_wm_cup_detail), basketStep(),
            RStep("cs_brew_on_chocolate", stringResource(R.string.cs_brew_on_chocolate, baseName), stringResource(R.string.cs_stir_smooth), guide = true),
            jugStep(milk!!), frothStep(Froth.THIN), pourStep(milk),
        )
        "cr_pistachio_latte" -> listOf(
            s(R.string.cs_pi_cup, R.string.cs_pi_cup_detail), basketStep(), brewOver(),
            RStep("cs_ice_milk", stringResource(R.string.cs_ice_milk, milk ?: 180), stringResource(R.string.cs_pi_milk_detail)),
            s(R.string.cs_pi_top, R.string.cs_pi_top_detail),
        )
        "cr_dirty_matcha" -> listOf(
            s(R.string.cs_dm_paste, R.string.cs_dm_paste_detail),
            RStep("cs_ice_milk", stringResource(R.string.cs_ice_milk, milk ?: 170), stringResource(R.string.cs_dm_milk_detail)),
            basketStep(),
            RStep("cs_brew_aside", stringResource(R.string.cs_brew_aside, baseName), stringResource(R.string.cs_dm_brew_detail), guide = true),
            s(R.string.cs_dm_pour, R.string.cs_dm_pour_detail),
        )
        "cr_proffee" -> listOf(
            s(R.string.cs_pf_glass, R.string.cs_pf_glass_detail), basketStep(),
            RStep("cs_brew_aside", stringResource(R.string.cs_brew_aside, baseName), stringResource(R.string.cs_pf_brew_detail), guide = true),
            s(R.string.cs_pf_pour, R.string.cs_pf_pour_detail),
        )
        "cr_espresso_martini" -> listOf(
            basketStep(),
            RStep("cs_brew_aside", stringResource(R.string.cs_brew_aside, baseName), stringResource(R.string.cs_em_brew_detail), guide = true),
            s(R.string.cs_em_shaker, R.string.cs_em_shaker_detail),
            s(R.string.cs_em_shake, R.string.cs_em_shake_detail),
            s(R.string.cs_em_strain, R.string.cs_em_strain_detail),
        )
        "cr_maple_latte" -> listOf(
            s(R.string.cs_mp_cup, R.string.cs_mp_cup_detail), basketStep(), brewOver(), jugStep(milk!!), frothStep(Froth.THIN), pourStep(milk),
        )
        "cr_cheesecake_foam" -> listOf(
            s(R.string.cs_ck_glass, R.string.cs_ck_glass_detail), basketStep(),
            RStep("cs_brew_aside", stringResource(R.string.cs_brew_aside, baseName), stringResource(R.string.cs_ck_brew_detail), guide = true),
            s(R.string.cs_ck_jug, R.string.cs_ck_jug_detail), frothStep(Froth.COLD_FOAM),
            s(R.string.cs_ck_mix, R.string.cs_ck_mix_detail),
            s(R.string.cs_spoon_top, R.string.cs_ck_top_detail),
        )
        "cr_vietnamese_iced" -> listOf(
            filterBasketStep(), s(R.string.cs_vn_glass, R.string.cs_vn_glass_detail),
            s(R.string.cs_vn_brew, R.string.cs_vn_brew_detail), s(R.string.cs_vn_stir, R.string.cs_vn_stir_detail),
        )
        "cr_salted_caramel_cold" -> listOf(
            filterBasketStep(), s(R.string.cs_sco_glass, R.string.cs_sco_glass_detail), s(R.string.cs_sco_brew, R.string.cs_sco_brew_detail),
            s(R.string.rs_cream_jug, R.string.rs_cream_jug_detail), frothStep(Froth.COLD_FOAM), s(R.string.cs_sco_top, R.string.cs_sco_top_detail),
        )
        "cr_pumpkin_cream" -> listOf(
            filterBasketStep(), s(R.string.cs_ice_vanilla, R.string.cs_pk_glass_detail), s(R.string.rs_coldbrew, R.string.rs_coldbrew_detail),
            s(R.string.rs_cream_jug, R.string.rs_cream_jug_detail), frothStep(Froth.COLD_FOAM),
            s(R.string.cs_pk_mix, R.string.cs_pk_mix_detail), s(R.string.cs_spoon_top, R.string.cs_pk_top_detail),
        )
        "cr_vanilla_sweet_cold_brew" -> listOf(
            filterBasketStep(), s(R.string.cs_ice_vanilla, R.string.cs_vs_glass_detail), s(R.string.rs_coldbrew, R.string.rs_coldbrew_detail),
            s(R.string.rs_cream_jug, R.string.rs_cream_jug_detail), frothStep(Froth.COLD_FOAM), s(R.string.cs_vs_top, R.string.cs_vs_top_detail),
        )
        "cr_lavender_oat" -> listOf(
            s(R.string.cs_lv_cup, R.string.cs_lv_cup_detail), basketStep(), brewOver(), jugStep(milk!!), frothStep(Froth.THIN), pourStep(milk),
        )
        "cr_cinnamon_dolce" -> listOf(
            s(R.string.cs_cd_cup, R.string.cs_cd_cup_detail), basketStep(), brewOver(), jugStep(milk!!), frothStep(Froth.THIN),
            s(R.string.cs_honey_pour, R.string.cs_cd_pour_detail),
        )
        "cr_iced_mocha" -> listOf(
            s(R.string.cs_im_glass, R.string.cs_im_glass_detail), basketStep(),
            RStep("cs_brew_on_chocolate", stringResource(R.string.cs_brew_on_chocolate, baseName), stringResource(R.string.cs_stir_smooth), guide = true),
            RStep("cs_ice_milk", stringResource(R.string.cs_ice_milk, milk ?: 180), stringResource(R.string.cs_im_milk_detail)),
        )
        "cr_flat_white_cafe" -> listOf(
            basketStep(),
            RStep("rs_brew", stringResource(R.string.rs_brew, baseName), stringResource(R.string.cs_fw_brew_detail, grind?.toString() ?: "RECOMMENDED"), guide = true, video = RecipeClip.POUR),
            jugStep(milk!!), frothStep(Froth.THIN), s(R.string.cs_fw_pour, R.string.cs_fw_pour_detail),
        )
        "cr_irish_cream" -> listOf(
            s(R.string.cs_ir_cup, R.string.cs_ir_cup_detail), basketStep(), brewOver(), jugStep(milk!!), frothStep(Froth.THIN), pourStep(milk),
        )
        else -> when (d.kind) {
            DrinkKind.FILTER -> buildList {
                val minKey = profile.filterSizes.first()
                val maxKey = profile.filterSizes.last()
                // The Mini guides name sizes by volume only (175 / 235 ml), not by the full-size S…XL letters.
                fun label(k: String) = profile.formatMl(MachineFacts.FILTER_SIZES_ML.getValue(k)).let { if (profile.isMini) it else "$k ($it)" }
                val minLabel = label(minKey)
                val maxLabel = label(maxKey)
                add(filterBasketStep())
                add(RStep("gs_filter_size", stringResource(R.string.gs_filter_size), stringResource(R.string.gs_filter_size_detail_range, drinkName(d), minLabel, maxLabel)))
                add(s(R.string.gs_filter_strength, R.string.gs_filter_strength_detail))
                add(s(R.string.gs_filter_grind, R.string.gs_filter_grind_detail))
                add(s(R.string.gs_filter_tamp, if (profile.isMini) R.string.gs_filter_tamp_detail_mini else R.string.gs_filter_tamp_detail))
                if (!d.tempControl) add(s(R.string.gs_ice, R.string.gs_ice_detail))
                add(
                    RStep(
                        "gs_filter_brew", stringResource(R.string.gs_filter_brew),
                        if (d.tempControl) profile.codes(stringResource(R.string.gs_filter_brew_detail_temp, temp)) else stringResource(R.string.gs_filter_brew_detail),
                    ),
                )
            }
            DrinkKind.FROTH -> if (profile.frothMode == FrothMode.MANUAL) {
                val (stretchTitle, stretchDetail) = manualStretchRes(d.froth!!)
                listOf(
                    s(R.string.gs_froth_jug, R.string.gs_froth_jug_detail_mini),
                    s(R.string.gs_wand_purge, R.string.gs_wand_purge_detail),
                    s(stretchTitle, stretchDetail),
                    s(R.string.gs_wand_heat, R.string.gs_wand_heat_detail),
                    s(R.string.gs_wand_clean, R.string.gs_wand_clean_detail),
                )
            } else {
                val mini = profile.isMini // Mini Plus: no whisk, FROTH button, froth temperature on _h06
                listOf(
                    s(R.string.gs_froth_jug, if (mini) R.string.gs_froth_jug_detail_mini else R.string.gs_froth_jug_detail),
                    RStep("gs_froth_type", stringResource(R.string.gs_froth_type), stringResource(R.string.gs_froth_type_detail, stringResource(d.froth!!.nameRes)), video = RecipeClip.MILK_TYPE),
                    RStep(
                        "gs_froth_go", stringResource(if (mini) R.string.gs_froth_go_plus else R.string.gs_froth_go),
                        when {
                            d.froth == Froth.COLD_FOAM -> stringResource(R.string.gs_froth_go_cold)
                            mini -> stringResource(R.string.gs_froth_go_detail_plus)
                            else -> profile.codes(stringResource(R.string.gs_froth_go_detail))
                        },
                        froth = true, foam = d.froth,
                    ),
                )
            }
            DrinkKind.HOT_WATER -> listOf(
                s(R.string.gs_hw_cup, R.string.gs_hw_cup_detail),
                s(R.string.gs_hw_temp, R.string.gs_hw_temp_detail),
                s(R.string.gs_hw_go, R.string.gs_hw_go_detail),
            )
            else -> emptyList()
        }
    }
}

/** Filter dose as weighed by the owner (portafilter after minus before grinding); the manual gives none. */
@Composable
internal fun DoseStepper(dose: Double?, onChange: (String) -> Unit) {
    val c = LocalLuxe.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Lab(stringResource(R.string.gs_dose))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            com.luxe.companion.ui.components.RoundButton("−", "−") { onChange(((dose ?: 20.0) - 0.5).coerceAtLeast(5.0).toString()) }
            H(dose?.let { num(it) + " g" } ?: stringResource(R.string.gs_dose_unknown), 22.sp, tabular = true)
            com.luxe.companion.ui.components.RoundButton("+", "+") { onChange(((dose ?: 19.5) + 0.5).toString()) }
        }
    }
}

/** The frother's ear, the same row as the grinder's and the pump's. Shown only when the mic is open. */
@Composable
internal fun FrothEar(vm: LuxeViewModel) {
    if (!vm.frothListening) return
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(vm.frothing) {
        while (vm.frothing) {
            now = SystemClock.elapsedRealtime()
            delay(250)
        }
    }
    EarRow(
        if (vm.frothing) stringResource(R.string.froth_ear_on, ((now - vm.frothStartedAt) / 1000).toInt())
        else stringResource(R.string.froth_ear_listening),
        heard = vm.frothing, level = vm::frothLevel,
    )
}
