package com.luxe.companion.data.machine

import androidx.annotation.StringRes
import com.luxe.companion.R
import java.util.Locale

/** How the machine textures milk: automatic hands-free presets or a traditional manual steam wand. */
enum class FrothMode { AUTO, MANUAL }

/** Supported Ninja Luxe Café hardware tiers. */
enum class MachineModel(
    val id: String,
    val code: String,
    val promptName: String,
    val isMini: Boolean,
    @StringRes val nameRes: Int,
    @StringRes val shortRes: Int,
    @StringRes val summaryRes: Int,
    /** Official getting-started video opened via QR / link when clips aren't bundled. */
    val officialVideoUrl: String,
) {
    ES301(
        id = "es301",
        code = "ES301",
        promptName = "Mini ES301",
        isMini = true,
        nameRes = R.string.model_es301_name,
        shortRes = R.string.model_es301_short,
        summaryRes = R.string.model_es301_summary,
        officialVideoUrl = "https://www.youtube.com/results?search_query=Ninja+Luxe+Cafe+Mini+ES301+Getting+Started",
    ),
    ES351(
        id = "es351",
        code = "ES351",
        promptName = "Mini Plus ES351/ES352",
        isMini = true,
        nameRes = R.string.model_es351_name,
        shortRes = R.string.model_es351_short,
        summaryRes = R.string.model_es351_summary,
        officialVideoUrl = "https://www.youtube.com/results?search_query=Ninja+Luxe+Cafe+Mini+Plus+ES351+ES352+Getting+Started",
    ),
    ES501(
        id = "es501",
        code = "ES501",
        promptName = "Essential ES501",
        isMini = false,
        nameRes = R.string.model_es501_name,
        shortRes = R.string.model_es501_short,
        summaryRes = R.string.model_es501_summary,
        officialVideoUrl = "https://www.youtube.com/results?search_query=Ninja+Luxe+Cafe+Essential+ES501+Getting+Started",
    ),
    ES601(
        id = "es601",
        code = "ES601",
        promptName = "Premier ES601",
        isMini = false,
        nameRes = R.string.model_es601_name,
        shortRes = R.string.model_es601_short,
        summaryRes = R.string.model_es601_summary,
        officialVideoUrl = "https://www.youtube.com/watch?v=DIwZvdYx9jo",
    ),
    ES701(
        id = "es701",
        code = "ES701",
        promptName = "Pro ES701",
        isMini = false,
        nameRes = R.string.model_es701_name,
        shortRes = R.string.model_es701_short,
        summaryRes = R.string.model_es701_summary,
        officialVideoUrl = "https://vimeo.com/1084654605",
    );

    /** Regional model code shown in the UI (Mini Plus ships as ES351 in US/CA and ES352 in EU/UK). */
    fun codeFor(region: MachineRegion): String =
        if (this == ES351 && region == MachineRegion.EU_UK) "ES352" else code

    companion object {
        fun of(id: String?): MachineModel = entries.firstOrNull { it.id == id?.lowercase() } ?: ES601
    }
}

/** Regional electrical & unit standard: controls AC pump hum frequency (50 Hz vs 60 Hz) and regional defaults. */
enum class MachineRegion(
    val id: String,
    val mainsHz: Double,
    val defaultImperial: Boolean,
    @StringRes val labelRes: Int,
    @StringRes val shortRes: Int,
) {
    EU_UK("eu", 50.0, false, R.string.region_eu, R.string.region_eu_short),
    US_CA("us", 60.0, true, R.string.region_us, R.string.region_us_short);

    companion object {
        fun of(id: String?): MachineRegion = entries.firstOrNull { it.id == id?.lowercase() } ?: defaultForLocale()

        fun defaultForLocale(locale: Locale = Locale.getDefault()): MachineRegion =
            if (locale.country in setOf("US", "CA", "MX", "PR")) US_CA else EU_UK
    }
}

/**
 * Resolved capabilities of the owner's Ninja Luxe Café unit.
 * Drives drink lists, froth presets, jug fill lines, tamper instructions, audio pump frequency and Gemini prompts.
 */
data class MachineProfile(
    val model: MachineModel = MachineModel.ES601,
    val region: MachineRegion = MachineRegion.EU_UK,
    val singleBasketOverride: Boolean? = null,
    val useOzOverride: Boolean? = null,
) {
    val code: String get() = model.codeFor(region)
    val isMini: Boolean get() = model.isMini

    val grindMin: Int get() = MachineFacts.GRIND_FINEST
    val grindMax: Int get() = if (isMini) MachineFacts.GRIND_COARSEST_MINI else MachineFacts.GRIND_COARSEST
    val grindDefault: Int get() = 13
    /** Coach grind nudge in dial clicks (1 on 25-step models; 2 on 60-step Mini models). */
    val grindNudgeClicks: Int get() = if (isMini) 2 else 1

    val hasSingleBasket: Boolean
        get() = singleBasketOverride ?: when (model) {
            MachineModel.ES301, MachineModel.ES351 -> region == MachineRegion.EU_UK
            MachineModel.ES501 -> false
            MachineModel.ES601 -> region == MachineRegion.EU_UK
            MachineModel.ES701 -> true
        }

    /** Full-size models ship a 40 g quad Luxe basket; Mini models use a smaller ~27 g basket for filter (VERIFY). */
    val hasQuadBasket: Boolean get() = !isMini
    val luxeBasketG: Double get() = if (isMini) 27.0 else 40.0

    val hasColdBrew: Boolean get() = model == MachineModel.ES601 || model == MachineModel.ES701
    val hasColdPressed: Boolean get() = model == MachineModel.ES601 || model == MachineModel.ES701
    val hasRistrettoLungo: Boolean get() = model == MachineModel.ES701
    val hasIntegratedTamper: Boolean get() = model == MachineModel.ES701
    val hasHotWater: Boolean get() = model == MachineModel.ES701 || ((model == MachineModel.ES601 || isMini) && region == MachineRegion.EU_UK)
    val hasAmericano: Boolean get() = !(isMini && region == MachineRegion.US_CA)

    val frothMode: FrothMode get() = if (model == MachineModel.ES301) FrothMode.MANUAL else FrothMode.AUTO

    /** Automatic hands-free froth presets on the machine's control panel (empty for manual steam wand ES301). */
    val frothPresets: Set<Froth>
        get() = when (model) {
            MachineModel.ES301 -> emptySet()
            MachineModel.ES351 -> setOf(Froth.STEAMED, Froth.THIN, Froth.THICK)
            MachineModel.ES501 -> setOf(Froth.THIN, Froth.THICK)
            MachineModel.ES601 -> setOf(Froth.STEAMED, Froth.THIN, Froth.THICK, Froth.COLD_FOAM)
            MachineModel.ES701 -> setOf(Froth.STEAMED, Froth.THIN, Froth.THICK, Froth.EXTRA_THICK, Froth.COLD_FOAM)
        }

    /** Milk textures the machine can produce (AUTO presets, or hand-steamed hot textures on ES301). */
    val frothChoices: Set<Froth>
        get() = if (frothMode == FrothMode.MANUAL) setOf(Froth.STEAMED, Froth.THIN, Froth.THICK) else frothPresets

    /** Filter coffee cup sizes supported by the machine (Mini caps at M+ / 12 oz / 355 ml, VERIFY). */
    val filterSizes: List<String>
        get() = if (isMini) listOf("S", "S+", "M", "M+") else MachineFacts.FILTER_SIZES_ML.keys.toList()

    /** Mini models expose brew temp directly via long-press TEMP/STRENGTH (3 s) in addition to _h06 (VERIFY). */
    val hasTempButton: Boolean get() = isMini

    /** AutoFroth models expose milk froth temperature (_h07) in the hidden menu. */
    val hasMilkTempSetting: Boolean get() = frothMode == FrothMode.AUTO

    /** Milk jug minimum fill line (ml). */
    val jugMinMl: Int get() = MachineFacts.JUG_MIN_ML

    /** Milk jug maximum fill line (ml): standard jug ~235 ml (VERIFY for Mini), Pro XL jug ~355 ml. */
    val jugMaxMl: Int get() = if (model == MachineModel.ES701) MachineFacts.JUG_XL_MAX_ML else MachineFacts.JUG_MAX_ML

    val mainsHz: Double get() = region.mainsHz
    val useOz: Boolean get() = useOzOverride ?: region.defaultImperial

    val promptDescription: String
        get() = buildString {
            append("Ninja Luxe Café ")
            append(
                when (model) {
                    MachineModel.ES301 -> "Mini ES301"
                    MachineModel.ES351 -> "Mini Plus $code"
                    MachineModel.ES501 -> "Essential ES501"
                    MachineModel.ES601 -> "Premier ES601"
                    MachineModel.ES701 -> "Pro ES701"
                },
            )
            append(if (region == MachineRegion.EU_UK) " (EU/UK, 50 Hz)" else " (US/CA, 60 Hz)")
            if (isMini) append(", 60-step grinder, no quad basket")
            if (frothMode == FrothMode.MANUAL) append(", manual steam wand")
            if (hasIntegratedTamper) append(", integrated lever tamper")
            if (hasRistrettoLungo) append(", supports ristretto and lungo")
        }

    fun supports(drink: Drink): Boolean {
        if (drink.basket == Basket.SINGLE && !hasSingleBasket) return false
        if (drink.basket == Basket.LUXE && drink.kind in setOf(DrinkKind.ESPRESSO, DrinkKind.AMERICANO, DrinkKind.COLD_PRESSED) && !hasQuadBasket) return false
        if (drink.kind == DrinkKind.AMERICANO && !hasAmericano) return false
        if (drink.kind == DrinkKind.HOT_WATER && !hasHotWater) return false
        if (drink.kind == DrinkKind.COLD_PRESSED && !hasColdPressed) return false
        if (drink.id == "filter_cold_brew" && !hasColdBrew) return false
        if ((drink.id.startsWith("ristretto_") || drink.id.startsWith("lungo_")) && !hasRistrettoLungo) return false
        if (drink.kind == DrinkKind.FROTH && drink.froth != null && drink.froth !in frothChoices) return false
        // Official and community recipes: require both their froth texture and base coffee drink (if any).
        if (drink.kind == DrinkKind.RECIPE) {
            if (drink.froth != null && drink.froth !in frothChoices) return false
            val baseId = drink.recipe?.base ?: drink.community?.base
            if (baseId != null) {
                val base = MachineFacts.DRINKS.firstOrNull { it.id == baseId }
                if (base != null && !supports(base)) return false
            }
            if (drink.id == "cr_london_fog" && !hasHotWater) return false
        }
        return true
    }

    /** Formats a volume in ml or fl oz depending on user preference. */
    fun formatMl(ml: Int): String = if (useOz) {
        val oz = ml / 29.5735
        if (oz >= 10) "${Math.round(oz)} oz" else "${"%.1f".format(Locale.US, oz).removeSuffix(".0")} oz"
    } else "$ml ml"
}

/** Shared Room `setting` keys and parsers for app preferences. */
object AppPrefs {
    const val ONBOARDING_DONE = "app.onboarding"
    const val LANG = "app.lang" // "system" | "en" | "it" | "de" | "cs" | "es" | "pt" | "fr"
    const val MODEL = "machine.model" // "es301" | "es351" | "es501" | "es601" | "es701"
    const val REGION = "machine.region" // "eu" | "us"
    const val SINGLE_BASKET = "machine.single" // "auto" | "on" | "off"
    const val UNITS = "machine.units" // "auto" | "ml" | "oz"
    const val AUDIO_PUMP = "audio.pump" // "on" | "off"
    const val AUDIO_GRIND = "audio.grind" // "on" | "off"
    const val AUDIO_BEEP = "audio.beep" // "on" | "off"
    const val AI_SHOT = "ai.shot" // "on" | "off"
    const val DOCK_SHELF = "dock.shelf" // "on" | "off"
    const val DOCK_SHELF_MIN = "dock.shelf_min" // "5" | "10" | "30"
    const val DOCK_KEEP_ON = "dock.keep_on" // "on" | "off"
    const val CTA_STYLE = "cta.style" // "ring" | "turned"

    fun profile(s: Map<String, String>): MachineProfile = MachineProfile(
        model = MachineModel.of(s[MODEL]),
        region = MachineRegion.of(s[REGION]),
        singleBasketOverride = when (s[SINGLE_BASKET]) {
            "on" -> true
            "off" -> false
            else -> null
        },
        useOzOverride = when (s[UNITS]) {
            "oz" -> true
            "ml" -> false
            else -> null
        },
    )

    /** Effective language code: "en", "it", "de", "cs", "es", "pt", or "fr". */
    fun effectiveLang(s: Map<String, String>, deviceLocale: Locale = Locale.getDefault()): String = when (s[LANG]) {
        "it" -> "it"
        "de" -> "de"
        "cs" -> "cs"
        "es" -> "es"
        "pt" -> "pt"
        "fr" -> "fr"
        "en" -> "en"
        else -> when (deviceLocale.language.lowercase()) {
            "it" -> "it"
            "de" -> "de"
            "cs", "cz" -> "cs"
            "es" -> "es"
            "pt" -> "pt"
            "fr" -> "fr"
            else -> "en"
        }
    }

    fun isItalian(s: Map<String, String>, deviceLocale: Locale = Locale.getDefault()): Boolean =
        effectiveLang(s, deviceLocale) == "it"

    fun audioPumpOn(s: Map<String, String>): Boolean = s[AUDIO_PUMP] != "off"
    fun audioGrindOn(s: Map<String, String>): Boolean = s[AUDIO_GRIND] != "off"
    fun audioBeepOn(s: Map<String, String>): Boolean = s[AUDIO_BEEP] != "off"
    fun aiShotOn(s: Map<String, String>): Boolean = s[AI_SHOT] != "off"
    fun shelfOn(s: Map<String, String>): Boolean = s[DOCK_SHELF] != "off"
    fun shelfMinutes(s: Map<String, String>): Int = s[DOCK_SHELF_MIN]?.toIntOrNull()?.coerceIn(1, 120) ?: 10
    fun keepScreenOn(s: Map<String, String>): Boolean = s[DOCK_KEEP_ON] != "off"
    /** Debug WAV recording is OFF by default for regular users; opt-in only. */
    fun audioProbeSaveOn(s: Map<String, String>): Boolean = s["probe.audio"] == "on"
}
