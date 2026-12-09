package com.luxe.companion.puck

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * One analysed photo: a short headline, check lines ("+" ok, "!" warning, first character) and,
 * from Gemini, the puck's class ([com.luxe.companion.data.PuckIssue] key) for the coach.
 */
class PuckResult(val verdict: String, val checks: List<String>, val source: String, val issue: String? = null)

/**
 * Puck checks. The manual has no puck criteria, so every rule here is ours (or Gemini's):
 * - on the device: is the photo usable at all (exposure, sharpness);
 * - with a Gemini key: a verdict on the puck itself, using the rules in [prompt].
 */
object PuckCheck {
    /**
     * Free-tier models with image input, tried in order. gemini-2.5-flash is closed to new keys
     * (404, 2026-11); "latest" follows Google's current Flash, the others cover a busy (503) or retired one.
     */
    private val MODELS = listOf(
        // Measured 2026-11-12 on a real puck photo: lite answers in ~2 s every time, 3.5 Flash took
        // 12–200 s under load and flash-latest was often "busy". So lite first, each with a time limit.
        "gemini-3.1-flash-lite" to 25_000,
        "gemini-3.5-flash" to 45_000,
        "gemini-flash-latest" to 45_000,
    )

    /** Why the last Gemini call failed (shown under the on-device checks), null after a success. */
    @Volatile var lastError: String? = null
        private set

    fun basic(file: File): PuckResult {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, opts)
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / (sample * 2) >= 320) sample *= 2
        val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return PuckResult("Foto non leggibile", listOf("!Il file ricevuto non è un'immagine valida"), "device")
        val (mean, sharp) = stats(bmp)
        bmp.recycle()
        val checks = buildList {
            add(
                when {
                    mean < 45 -> "!Foto troppo scura: accendi una luce"
                    mean > 215 -> "!Foto troppo chiara o con riflessi"
                    else -> "+Esposizione buona"
                },
            )
            add(if (sharp < 60) "!Foto mossa o sfocata: riprova più fermo" else "+Foto nitida")
        }
        val ok = checks.all { it.startsWith("+") }
        return PuckResult(if (ok) "Foto ricevuta" else "Rifai la foto", checks, "device")
    }

    /** Mean luminance (0..255) and variance of the Laplacian (sharpness) on a small grey copy. */
    private fun stats(b: Bitmap): Pair<Double, Double> {
        val w = b.width
        val h = b.height
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        val g = DoubleArray(px.size) { i ->
            val p = px[i]
            .299 * (p shr 16 and 0xFF) + .587 * (p shr 8 and 0xFF) + .114 * (p and 0xFF)
        }
        val mean = g.average()
        var sum = 0.0
        var sum2 = 0.0
        var n = 0
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val i = y * w + x
            val lap = g[i - 1] + g[i + 1] + g[i - w] + g[i + w] - 4 * g[i]
            sum += lap
            sum2 += lap * lap
            n++
        }
        val m = sum / n
        return mean to (sum2 / n - m * m)
    }

    private fun prompt(stage: String, context: String): String = """
Sei un esperto di espresso. Guarda la foto di un portafiltro (macchina Ninja Luxe Café).
Fase: ${if (stage == "before") "PRIMA dell'erogazione, caffè macinato e pressato" else "DOPO l'erogazione, puck esausto"}.
Contesto: $context
Valuta solo ciò che si vede. Criteri ${if (stage == "before")
        "prima: superficie piana e livellata, pressatura uniforme, bordo del filtro pulito senza polvere di caffè, niente grumi o crepe."
    else
        "dopo: puck compatto e intero, niente buchi o fori di channeling, niente crepe, colore uniforme, niente pozza d'acqua (sul quad un po' d'acqua è normale secondo il manuale)."}
Se il contesto descrive l'erogazione, collega ciò che vedi ai numeri (per esempio puck fangoso o acquoso con erogazione lenta: macinatura troppo fine; buchi o crepe con erogazione veloce: channeling) e usa un check per l'indicazione principale. Non inventare dati che non vedi.
Se la foto non mostra un portafiltro, dillo.
Classifica il puck in "issue", una sola parola:
- "ok": ${if (stage == "before") "superficie piana, pressatura uniforme, bordo pulito" else "puck compatto e intero, niente buchi né crepe, colore uniforme"};
- "channeling": buchi, fori, crepe o bordi staccati dal filtro, segni che l'acqua ha trovato una via facile;
- "uneven": pressatura storta o non livellata, caffè ammucchiato da un lato, polvere sul bordo del filtro;
- "wet": puck fangoso o con acqua in superficie${if (stage == "after") " (sul quad un po' d'acqua è normale: allora non usare wet)" else ""};
- "unclear": la foto non permette di giudicare.
Rispondi solo in JSON: {"verdict": "titolo di 2-4 parole in italiano, massimo 28 caratteri", "issue": "ok|channeling|uneven|wet|unclear", "checks": [{"ok": true|false, "text": "frase breve in italiano, max 6 parole, indica la posizione a ore se serve"}]} con 3-5 checks.
""".trimIndent()

    /** Gemini verdict. Network call: run off the main thread. Null on any failure ([lastError] says why). */
    fun gemini(file: File, stage: String, context: String, key: String): PuckResult? {
        val img = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        val body = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray()
                            .put(JSONObject().put("text", prompt(stage, context)))
                            .put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", img))),
                    ),
                ),
            )
            .put(
                "generationConfig",
                JSONObject().put("response_mime_type", "application/json").put("temperature", 0.2)
                    // Low thinking: a short visual check does not need long reasoning, and it cut 80 s to 3 s.
                    .put("thinkingConfig", JSONObject().put("thinkingLevel", "low")),
            )
            .toString().toByteArray()
        var error = "nessuna risposta"
        for (attempt in 0 until 2) {
          if (attempt > 0) Thread.sleep(3_000)
          for ((model, timeout) in MODELS) {
            val r = runCatching { call(model, body, key, timeout) }
            val res = r.getOrNull()
            if (res is PuckResult) { lastError = null; return res }
            val code = res as? Int
            error = when (code) {
                null -> "nessuna risposta in tempo"
                400, 401, 403 -> "chiave Gemini non valida ($code)"
                429 -> "limite gratuito raggiunto, riprova più tardi"
                503 -> "Gemini occupato, riprova tra poco"
                else -> "errore Gemini $code"
            }
            if (code in setOf(400, 401, 403)) { lastError = error; return null }
          }
        }
        lastError = error
        return null
    }

    /** One request: a [PuckResult], or the HTTP status when it failed. */
    private fun call(model: String, body: ByteArray, key: String, timeout: Int): Any {
        val conn = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 15_000
        conn.readTimeout = timeout
        conn.doOutput = true
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("x-goog-api-key", key)
        conn.outputStream.use { it.write(body) }
        if (conn.responseCode != 200) return conn.responseCode
        val text = JSONObject(conn.inputStream.bufferedReader().readText())
            .getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
        val j = JSONObject(text)
        val arr = j.getJSONArray("checks")
        val checks = (0 until arr.length()).map { i ->
            val c = arr.getJSONObject(i)
            (if (c.optBoolean("ok")) "+" else "!") + c.optString("text")
        }
        val issue = j.optString("issue").lowercase().trim().takeIf { it in setOf("ok", "channeling", "uneven", "wet", "unclear") }
        return PuckResult(j.optString("verdict", "Verdetto"), checks, "gemini", issue)
    }
}
