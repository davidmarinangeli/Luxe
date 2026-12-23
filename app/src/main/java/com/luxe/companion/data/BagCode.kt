package com.luxe.companion.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.oned.MultiFormatUPCEANReader
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * The barcode on a coffee bag. The same photo that carries the label is searched for an EAN/UPC on the device (no
 * network); a code found is looked up in Open Food Facts, which needs no key. It knows supermarket coffees by name,
 * brand and front picture, seldom their origin or roast (measured on its export of 2026-12-22: 1,911 bean products,
 * 84 % with name and brand, 8 % with an origin, 8 % saying the roast), and few small roasters: it fills gaps beside
 * the label read by Gemini, never replaces it. The web side is `web/src/bagcode.ts`: same rules.
 */
object BagCode {
    private val HINTS = mapOf(
        DecodeHintType.TRY_HARDER to true,
        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.EAN_13, BarcodeFormat.UPC_A, BarcodeFormat.EAN_8),
    )

    /** Handheld shots are seldom level, and a bag's code may be printed sideways. */
    private val TURNS = listOf(0f, 90f, 15f, -15f, 105f, 75f, 45f, -45f)

    /** The EAN/UPC in the photo as 8 or 13 digits, or null. Slow (up to a second or two): run off the main thread. */
    fun read(photo: File): String? {
        val bmp = BitmapFactory.decodeFile(photo.path) ?: return null
        try {
            return TURNS.firstNotNullOfOrNull { deg ->
                val b = if (deg == 0f) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(deg) }, true)
                try { decode(b) } finally { if (b !== bmp) b.recycle() }
            }
        } finally {
            bmp.recycle()
        }
    }

    private fun decode(b: Bitmap): String? {
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return runCatching { MultiFormatUPCEANReader(HINTS).decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(b.width, b.height, px))), HINTS).text }
            .getOrNull()?.let(::normalise)
    }

    /** UPC-A is an EAN-13 with a leading zero: one spelling, so the same bag always matches. Null for a bad check digit. */
    fun normalise(code: String?): String? {
        val c = code?.trim()?.let { if (it.length == 12) "0$it" else it } ?: return null
        if ((c.length != 13 && c.length != 8) || !c.all { it in '0'..'9' }) return null
        val sum = c.dropLast(1).reversed().mapIndexed { i, d -> (d - '0') * if (i % 2 == 0) 3 else 1 }.sum()
        return c.takeIf { (10 - sum % 10) % 10 == it.last() - '0' }
    }

    /** What Open Food Facts knows: the fields it can fill and the address of the bag's front picture. */
    data class Product(val scan: BagScan, val image: String?)

    /** [product] null with [reached] true: the database does not have this coffee. */
    class Lookup(val product: Product?, val reached: Boolean)

    internal fun url(ean: String, lang: String) =
        "https://world.openfoodfacts.org/api/v2/product/$ean.json?lc=$lang&fields=" +
            "product_name,product_name_$lang,brands,origins,labels,ingredients_text,categories_tags,image_front_url"

    /** Network call: run off the main thread. Only the barcode and the language leave the phone. */
    fun lookup(ean: String, lang: String): Lookup = runCatching {
        val c = open(url(ean, lang))
        try {
            when (c.responseCode) {
                200 -> Lookup(parse(c.inputStream.bufferedReader().readText(), lang), true)
                404 -> Lookup(null, true)
                else -> Lookup(null, false)
            }
        } finally { c.disconnect() }
    }.getOrElse { Lookup(null, false) }

    /** The product's front picture into [out]; null when it cannot be had (the owner's own photo stays). */
    fun picture(url: String, out: File): File? = runCatching {
        val c = open(url)
        try {
            if (c.responseCode != 200) return null
            out.outputStream().use { o -> c.inputStream.use { it.copyTo(o) } }
        } finally { c.disconnect() }
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(out.path, b)
        out.takeIf { b.outWidth > 0 }
    }.getOrNull()

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 8_000
        readTimeout = 8_000
        setRequestProperty("User-Agent", "LuxeCompanion/1.0 (Android)")
    }

    private val COFFEE = Regex("coffee|caff|café|cafe|kaffee|koffie|káva|kava|arabi[ck]a|robusta", RegexOption.IGNORE_CASE)
    private val SIZE = Regex("""[\s,·\-–]*\b\d+([.,]\d+)?\s?(kg|g|gr|gramm|grammes?|grammi|oz|lbs?)\b\.?""", RegexOption.IGNORE_CASE)
    private val SPECIES = Regex("""(\d{1,3})\s?%\s?(?:de\s|di\s|café\s|caffè\s|pur\s)?(arabi[ck]a|robusta)|(arabi[ck]a|robusta)\s?:?\s?(\d{1,3})\s?%""", RegexOption.IGNORE_CASE)

    /** Only words that name a roast: "espresso" or "forte" in a product's name says how to brew it, not how dark it is. */
    private val ROASTS = listOf(
        RoastLevel.DARK to Regex("dark roast|tostatura scura|dunkle röstung|dunkel geröstet|torréfaction foncée|tueste oscuro|torra escura|tmavé pražení", RegexOption.IGNORE_CASE),
        RoastLevel.MEDIUM to Regex("medium roast|tostatura media|mittlere röstung|torréfaction moyenne|tueste medio|torra média|střední pražení", RegexOption.IGNORE_CASE),
        RoastLevel.LIGHT to Regex("light roast|blonde roast|tostatura chiara|helle röstung|hell geröstet|torréfaction claire|tueste claro|torra clara|světlé pražení", RegexOption.IGNORE_CASE),
    )

    /** The API's answer; null when it is no coffee, or holds nothing the editor can use. */
    internal fun parse(json: String, lang: String): Product? = runCatching {
        val p = JSONObject(json).optJSONObject("product") ?: return null
        fun str(k: String) = if (p.isNull(k)) "" else p.optString(k).trim()
        val name = str("product_name_$lang").ifEmpty { str("product_name") }
        val text = listOf(name, str("labels"), str("ingredients_text")).joinToString(" · ")
        val cats = p.optJSONArray("categories_tags")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        if (cats.none { it.contains("coffee") } && !COFFEE.containsMatchIn(text)) return null
        val brand = str("brands").substringBefore(',').trim()
        val out = JSONObject()
            .put("name", tidyName(name, brand).ifEmpty { null })
            .put("roaster", brand.ifEmpty { null })
            .put("origin", growers(str("origins")))
            .put("roastLevel", ROASTS.firstOrNull { it.second.containsMatchIn(text) }?.first?.key)
            .put("notes", species(text))
        // The same checks and length caps as a label's answer.
        val scan = BagScan.parse(out.toString()) ?: return null
        Product(scan, str("image_front_url").takeIf { it.startsWith("https://images.openfoodfacts.org/") })
    }.getOrNull()

    /** Where the beans grew: "Italy, Non European Union" (where they were roasted, what the law asks for) is no origin. */
    private val NOT_GROWN = Regex("""union|europ|\bnon\b|\beu\b|\bue\b|unspecified|unknown|ital|german|deutschland|allemagne|france|frankreich|francia""", RegexOption.IGNORE_CASE)
    internal fun growers(origins: String): String? =
        origins.split(',').map { it.trim() }.filter { it.isNotEmpty() && !NOT_GROWN.containsMatchIn(it) }.joinToString(", ").ifEmpty { null }

    /** "Lavazza Qualità Oro 1000 g" beside the brand Lavazza is "Qualità Oro". */
    internal fun tidyName(name: String, brand: String): String {
        val short = name.replace(SIZE, "").trim()
        val bare = if (brand.isNotEmpty() && short.startsWith(brand, true) && short.getOrNull(brand.length)?.isLetterOrDigit() != true)
            short.drop(brand.length).trim(' ', '-', '–', ',', ':', '·') else short
        // A long name ends at a word, not in the middle of one.
        val whole = bare.ifEmpty { short }
        if (whole.length <= BagScan.NAME_MAX) return whole
        return whole.take(BagScan.NAME_MAX + 1).substringBeforeLast(' ').take(BagScan.NAME_MAX).trimEnd(' ', ',', '-', '–', ':')
    }

    /** "80% Arabica, 20% Robusta" when the pack states the shares. */
    internal fun species(text: String): String? = SPECIES.findAll(text)
        .map { m -> (m.groupValues[1] + m.groupValues[4]).toInt() to if ((m.groupValues[2] + m.groupValues[3]).startsWith("r", true)) "Robusta" else "Arabica" }
        .filter { it.first in 1..100 }.distinctBy { it.second }.toList()
        .takeIf { it.isNotEmpty() && it.sumOf { s -> s.first } <= 100 }
        ?.joinToString(", ") { "${it.first}% ${it.second}" }

    /** The label in the photo is this very bag, so it wins; the database fills what the label did not give. */
    fun merge(label: BagScan?, db: BagScan?): BagScan? = if (label == null || db == null) label ?: db else BagScan(
        name = label.name ?: db.name, roaster = label.roaster ?: db.roaster, origin = label.origin ?: db.origin,
        roastLevel = label.roastLevel ?: db.roastLevel, roastDate = label.roastDate, notes = label.notes ?: db.notes,
    )
}
