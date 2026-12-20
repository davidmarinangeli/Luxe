package com.luxe.companion.data.machine

import androidx.annotation.StringRes
import com.luxe.companion.R
import java.util.Locale

/** Supported Ninja Luxe Café hardware tiers. */
enum class MachineModel(
    val id: String,
    val code: String,
    @StringRes val nameRes: Int,
    @StringRes val shortRes: Int,
    @StringRes val summaryRes: Int,
    /** Official getting-started video opened via QR / link when clips aren't bundled. */
    val officialVideoUrl: String,
) {
    ES501(
        id = "es501",
        code = "ES501",
        nameRes = R.string.model_es501_name,
        shortRes = R.string.model_es501_short,
        summaryRes = R.string.model_es501_summary,
        officialVideoUrl = "https://www.youtube.com/results?search_query=Ninja+Luxe+Cafe+Essential+ES501+Getting+Started",
    ),
    ES601(
        id = "es601",
        code = "ES601",
        nameRes = R.string.model_es601_name,
        shortRes = R.string.model_es601_short,
        summaryRes = R.string.model_es601_summary,
        officialVideoUrl = "https://www.youtube.com/watch?v=DIwZvdYx9jo",
    ),
    ES701(
        id = "es701",
        code = "ES701",
        nameRes = R.string.model_es701_name,
        shortRes = R.string.model_es701_short,
        summaryRes = R.string.model_es701_summary,
        officialVideoUrl = "https://vimeo.com/1084654605",
    );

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
    val hasSingleBasket: Boolean
        get() = singleBasketOverride ?: when (model) {
            MachineModel.ES501 -> false
            MachineModel.ES601 -> region == MachineRegion.EU_UK
            MachineModel.ES701 -> true
        }

    val hasColdBrew: Boolean get() = model != MachineModel.ES501
    val hasColdPressed: Boolean get() = model != MachineModel.ES501
    val hasRistrettoLungo: Boolean get() = model == MachineModel.ES701
    val hasIntegratedTamper: Boolean get() = model == MachineModel.ES701
    val hasHotWater: Boolean get() = model == MachineModel.ES701 || (model == MachineModel.ES601 && region == MachineRegion.EU_UK)

    val frothPresets: Set<Froth>
        get() = when (model) {
            MachineModel.ES501 -> setOf(Froth.THIN, Froth.THICK)
            MachineModel.ES601 -> setOf(Froth.STEAMED, Froth.THIN, Froth.THICK, Froth.COLD_FOAM)
            MachineModel.ES701 -> setOf(Froth.STEAMED, Froth.THIN, Froth.THICK, Froth.EXTRA_THICK, Froth.COLD_FOAM)
        }

    /** Milk jug minimum fill line (ml). */
    val jugMinMl: Int get() = MachineFacts.JUG_MIN_ML

    /** Milk jug maximum fill line (ml): standard jug ~235 ml, Pro XL jug ~355 ml. */
    val jugMaxMl: Int get() = if (model == MachineModel.ES701) MachineFacts.JUG_XL_MAX_ML else MachineFacts.JUG_MAX_ML

    val mainsHz: Double get() = region.mainsHz
    val useOz: Boolean get() = useOzOverride ?: region.defaultImperial

    val promptDescription: String
        get() = buildString {
            append("Ninja Luxe Café ")
            append(
                when (model) {
                    MachineModel.ES501 -> "Essential ES501"
                    MachineModel.ES601 -> "Premier ES601"
                    MachineModel.ES701 -> "Pro ES701"
                },
            )
            append(if (region == MachineRegion.EU_UK) " (EU/UK, 50 Hz)" else " (US/CA, 60 Hz)")
            if (hasIntegratedTamper) append(", integrated lever tamper")
            if (hasRistrettoLungo) append(", supports ristretto and lungo")
        }

    fun supports(drink: Drink): Boolean {
        if (drink.basket == Basket.SINGLE && !hasSingleBasket) return false
        if (drink.kind == DrinkKind.HOT_WATER && !hasHotWater) return false
        if (drink.kind == DrinkKind.COLD_PRESSED && !hasColdPressed) return false
        if (drink.id == "filter_cold_brew" && !hasColdBrew) return false
        if ((drink.id.startsWith("ristretto_") || drink.id.startsWith("lungo_")) && !hasRistrettoLungo) return false
        if (drink.kind == DrinkKind.FROTH && drink.froth != null && drink.froth !in frothPresets) return false
        // Official and community recipes: require both their froth style and base coffee drink (if any).
        if (drink.kind == DrinkKind.RECIPE) {
            if (drink.froth != null && drink.froth !in frothPresets) return false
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
    const val LANG = "app.lang" // "system" | "en" | "it" | "de" | "cs" | "es" | "pt" | "fr" | "sv"
    const val MODEL = "machine.model" // "es501" | "es601" | "es701"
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

    /** Effective language code: "en", "it", "de", "cs", "es", "pt", "fr", or "sv". */
    fun effectiveLang(s: Map<String, String>, deviceLocale: Locale = Locale.getDefault()): String = when (s[LANG]) {
        "it" -> "it"
        "de" -> "de"
        "cs" -> "cs"
        "es" -> "es"
        "pt" -> "pt"
        "fr" -> "fr"
        "sv" -> "sv"
        "en" -> "en"
        else -> when (deviceLocale.language.lowercase()) {
            "it" -> "it"
            "de" -> "de"
            "cs", "cz" -> "cs"
            "es" -> "es"
            "pt" -> "pt"
            "fr" -> "fr"
            "sv" -> "sv"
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
