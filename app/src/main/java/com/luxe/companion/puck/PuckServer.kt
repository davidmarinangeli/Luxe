package com.luxe.companion.puck

import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import kotlin.concurrent.thread

/**
 * Tiny HTTP server on the local Wi-Fi for puck photos (decided direction in CLAUDE.md).
 *
 * The dock shows a QR code with `http://<lan ip>:PORT/p/<token>`. The owner scans it with the
 * Pixel's camera; the page (served from here) opens the rear camera through a file input,
 * shrinks the photo in the browser and POSTs the JPEG to `/u/<token>`. Each token is tied to one
 * stage (before/after), works once and expires after [TOKEN_TTL_MS]. No app on the Pixel.
 * Runs only while the puck screen is open.
 */
class PuckServer(
    private val dir: File,
    private val clipsDir: File = File(dir.parentFile ?: dir, "clips"),
    private val langProvider: () -> String = { "en" },
    private val onKey: (String) -> Unit = {},
    private val onClip: (model: String, name: String) -> Unit = { _, _ -> },
    private val onPhoto: (stage: String, file: File) -> Unit,
) {
    private class Token(val stage: String, val created: Long)

    private val tokens = ConcurrentHashMap<String, Token>()
    private var socket: ServerSocket? = null
    private val random = SecureRandom()

    val running: Boolean get() = socket?.isClosed == false

    fun start() {
        if (running) return
        val s = runCatching { ServerSocket(PORT) }.getOrNull() ?: return
        socket = s
        thread(name = "puck-server", isDaemon = true) {
            while (!s.isClosed) {
                val client = try { s.accept() } catch (_: SocketException) { break }
                thread(name = "puck-client", isDaemon = true) { runCatching { handle(client) }; runCatching { client.close() } }
            }
        }
    }

    fun stop() {
        runCatching { socket?.close() }
        socket = null
        tokens.clear()
    }

    /** New one-time upload URL for [stage], or null without a Wi-Fi address. */
    fun newUrl(stage: String): String? {
        val ip = lanAddress() ?: return null
        tokens.entries.removeIf { it.value.stage == stage }
        val bytes = ByteArray(9).also { random.nextBytes(it) }
        val t = bytes.joinToString("") { "%02x".format(it) }
        tokens[t] = Token(stage, System.currentTimeMillis())
        return "http://$ip:$PORT/p/$t"
    }

    /** New one-time URL to paste a Gemini API key from a pocket phone over local Wi-Fi. */
    fun newKeyUrl(): String? {
        val ip = lanAddress() ?: return null
        tokens.entries.removeIf { it.value.stage == STAGE_KEY }
        val bytes = ByteArray(9).also { random.nextBytes(it) }
        val t = bytes.joinToString("") { "%02x".format(it) }
        tokens[t] = Token(STAGE_KEY, System.currentTimeMillis())
        return "http://$ip:$PORT/k/$t"
    }

    /** Multi-file upload URL (15 min TTL, easy 4-digit PIN) to push step video clips + posters over Wi-Fi. */
    fun newClipsUrl(modelId: String): String? {
        val ip = lanAddress() ?: return null
        val stage = "$STAGE_CLIPS$modelId"
        tokens.entries.removeIf { it.value.stage.startsWith(STAGE_CLIPS) }
        val pin = "%04d".format(random.nextInt(10_000))
        tokens[pin] = Token(stage, System.currentTimeMillis())
        return "http://$ip:$PORT/c/$pin"
    }

    private fun valid(token: String): Token? {
        val t = tokens[token] ?: return null
        if (System.currentTimeMillis() - t.created > TOKEN_TTL_MS) { tokens.remove(token); return null }
        return t
    }

    private fun handle(client: Socket) {
        client.soTimeout = 30_000
        val input = BufferedInputStream(client.getInputStream())
        val out = client.getOutputStream()
        val request = readLine(input) ?: return
        val headers = mutableMapOf<String, String>()
        while (true) {
            val line = readLine(input) ?: return
            if (line.isEmpty()) break
            val i = line.indexOf(':')
            if (i > 0) headers[line.substring(0, i).trim().lowercase()] = line.substring(i + 1).trim()
        }
        val parts = request.split(" ")
        if (parts.size < 2) return respond(out, 400, "text/plain", "bad request")
        val method = parts[0]
        val rawPath = parts[1]
        val path = rawPath.substringBefore('?')
        val query = rawPath.substringAfter('?', "")
        when {
            // Connectivity check: http://<dock>:8765/ answers while the puck screen is open.
            method == "GET" && path == "/" -> {
                val it = langProvider() == "it"
                val okTitle = if (it) "Dock raggiungibile ✓" else "Dock reachable ✓"
                val okBody = if (it) "Ora inquadra il QR sul dock." else "Now scan the QR code on the dock."
                respond(
                    out, 200, HTML,
                    "<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width'>" +
                        "<body style='font:20px sans-serif;background:#16181b;color:#eee;padding:32px'>" +
                        "<h2 style='color:#e8b26a'>$okTitle</h2>$okBody</body>",
                )
            }
            method == "GET" && path.startsWith("/c/") -> {
                val token = path.removePrefix("/c/")
                val t = valid(token)?.takeIf { it.stage.startsWith(STAGE_CLIPS) }
                    ?: return respond(out, 410, HTML, clipsPage(null, ""))
                val model = t.stage.removePrefix(STAGE_CLIPS)
                respond(out, 200, HTML, clipsPage(token, model))
            }
            method == "POST" && path.startsWith("/c/") -> {
                val token = path.removePrefix("/c/")
                val t = valid(token)?.takeIf { it.stage.startsWith(STAGE_CLIPS) }
                    ?: return respond(out, 410, "application/json", """{"ok":false,"error":"expired"}""")
                val model = t.stage.removePrefix(STAGE_CLIPS)
                val fileName = query.split('&')
                    .firstOrNull { it.startsWith("file=") }
                    ?.substringAfter("file=")
                    ?.let { java.net.URLDecoder.decode(it, "UTF-8") }
                    ?.trim()
                    .orEmpty()
                if (!CLIP_NAME.matches(fileName)) return respond(out, 400, "text/plain", "invalid clip filename")
                val length = headers["content-length"]?.toIntOrNull() ?: return respond(out, 411, "text/plain", "length required")
                if (length <= 0 || length > MAX_CLIP_BYTES) return respond(out, 413, "text/plain", "too large")
                val bytes = readFully(input, length) ?: return respond(out, 400, "text/plain", "short body")
                val targetDir = File(clipsDir, model).apply { mkdirs() }
                val tmp = File(targetDir, "$fileName.part")
                val dest = File(targetDir, fileName)
                tmp.writeBytes(bytes)
                if (!tmp.renameTo(dest)) { dest.writeBytes(bytes); tmp.delete() }
                respond(out, 200, "application/json", """{"ok":true,"file":"$fileName"}""")
                onClip(model, fileName)
            }
            method == "GET" && path.startsWith("/k/") -> {
                val token = path.removePrefix("/k/")
                val t = valid(token)?.takeIf { it.stage == STAGE_KEY }
                    ?: return respond(out, 410, HTML, keyPage(null))
                respond(out, 200, HTML, keyPage(token))
            }
            method == "POST" && path.startsWith("/k/") -> {
                val token = path.removePrefix("/k/")
                val t = valid(token)?.takeIf { it.stage == STAGE_KEY }
                    ?: return respond(out, 410, "application/json", """{"ok":false,"error":"expired"}""")
                val length = headers["content-length"]?.toIntOrNull() ?: return respond(out, 411, "text/plain", "length required")
                if (length <= 0 || length > 512) return respond(out, 413, "text/plain", "too large")
                val bytes = readFully(input, length) ?: return respond(out, 400, "text/plain", "short body")
                val key = bytes.toString(Charsets.UTF_8).trim()
                if (key.length < 10) return respond(out, 400, "text/plain", "key too short")
                tokens.remove(token)
                respond(out, 200, "application/json", """{"ok":true}""")
                onKey(key)
            }
            method == "GET" && path.startsWith("/p/") -> {
                val token = path.removePrefix("/p/")
                val t = valid(token) ?: return respond(out, 410, HTML, page(null, null))
                respond(out, 200, HTML, page(token, t.stage))
            }
            method == "POST" && path.startsWith("/u/") -> {
                val token = path.removePrefix("/u/")
                val t = valid(token) ?: return respond(out, 410, "application/json", """{"ok":false,"error":"expired"}""")
                val length = headers["content-length"]?.toIntOrNull() ?: return respond(out, 411, "text/plain", "length required")
                if (length <= 0 || length > MAX_BYTES) return respond(out, 413, "text/plain", "too large")
                val bytes = readFully(input, length) ?: return respond(out, 400, "text/plain", "short body")
                // JPEG starts with FF D8; anything else is refused.
                if (bytes.size < 3 || bytes[0] != 0xFF.toByte() || bytes[1] != 0xD8.toByte()) {
                    return respond(out, 415, "text/plain", "jpeg only")
                }
                tokens.remove(token)
                dir.mkdirs()
                val f = File(dir, "puck_${System.currentTimeMillis()}_${t.stage}.jpg")
                f.writeBytes(bytes)
                respond(out, 200, "application/json", """{"ok":true}""")
                onPhoto(t.stage, f)
            }
            method == "GET" && path == "/favicon.ico" -> respond(out, 404, "text/plain", "")
            else -> respond(out, 404, "text/plain", "not found")
        }
    }

    private fun readLine(input: InputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val b = input.read()
            if (b == -1) return if (sb.isEmpty()) null else sb.toString()
            if (b == '\n'.code) return sb.toString().trimEnd('\r')
            sb.append(b.toChar())
            if (sb.length > 8192) return null
        }
    }

    private fun readFully(input: InputStream, n: Int): ByteArray? {
        val buf = ByteArray(n)
        var off = 0
        while (off < n) {
            val r = input.read(buf, off, n - off)
            if (r < 0) return null
            off += r
        }
        return buf
    }

    private fun respond(out: OutputStream, code: Int, type: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val status = when (code) { 200 -> "OK"; 404 -> "Not Found"; 410 -> "Gone"; else -> "Error" }
        out.write(
            ("HTTP/1.1 $code $status\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\n" +
                "Cache-Control: no-store\r\nConnection: close\r\n\r\n").toByteArray(),
        )
        out.write(bytes)
        out.flush()
    }

    /** The upload page, localized to active language, styled like the app (dark graphite, amber). */
    private fun page(token: String?, stage: String?): String {
        val it = langProvider() == "it"
        val title = when (stage) {
            "before" -> if (it) "Puck prima dell'erogazione" else "Puck before brewing"
            "after" -> if (it) "Puck dopo l'erogazione" else "Puck after brewing"
            else -> if (it) "Codice scaduto" else "Code expired"
        }
        val expiredMsg = if (it) "Questo QR è già stato usato o è scaduto. Generane uno nuovo sul telefono del dock."
        else "This QR code was already used or expired. Generate a new one on the dock screen."
        val hintMsg = if (it) "Inquadra il portafiltro dall'alto, tutto il bordo nella foto, luce senza riflessi."
        else "Frame the portafilter from straight above, full basket rim in view, even lighting without glare."
        val btnText = if (it) "Scatta la foto" else "Take photo"
        val prepMsg = if (it) "Preparo la foto…" else "Preparing photo…"
        val sendMsg = if (it) "Invio al dock…" else "Sending to dock…"
        val doneMsg = if (it) "Inviata ✓ Puoi chiudere questa pagina." else "Sent ✓ You can close this page."
        val rejMsg = if (it) "Il dock ha rifiutato la foto (" else "Dock rejected the photo ("
        val rejTail = if (it) "). Genera un nuovo QR." else "). Generate a new QR."
        val errMsg = if (it) "Non raggiungo il dock: stessa rete Wi-Fi?" else "Cannot reach dock: same Wi-Fi network?"
        val body = if (token == null) {
            "<p class=s>$expiredMsg</p>"
        } else {
            """
<p class=s>$hintMsg</p>
<label class=cta id=pick>$btnText<input id=f type=file accept="image/*" capture="environment" hidden></label>
<p id=st class=s></p>
<script>
const f=document.getElementById('f'),st=document.getElementById('st'),pick=document.getElementById('pick');
f.onchange=async()=>{const file=f.files[0];if(!file)return;st.textContent='$prepMsg';
 const img=await createImageBitmap(file);const k=Math.min(1,1600/Math.max(img.width,img.height));
 const c=document.createElement('canvas');c.width=Math.round(img.width*k);c.height=Math.round(img.height*k);
 c.getContext('2d').drawImage(img,0,0,c.width,c.height);
 const blob=await new Promise(r=>c.toBlob(r,'image/jpeg',.85));st.textContent='$sendMsg';
 try{const r=await fetch('/u/$token',{method:'POST',headers:{'Content-Type':'image/jpeg'},body:blob});
  if(r.ok){st.textContent='$doneMsg';pick.style.display='none';}
  else st.textContent='$rejMsg'+r.status+'$rejTail';}
 catch(e){st.textContent='$errMsg';}};
</script>"""
        }
        val htmlLang = if (it) "it" else "en"
        return """<!doctype html><html lang=$htmlLang><head><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
<title>Luxe · $title</title><style>
body{margin:0;min-height:100vh;background:#15181b;color:#f1e9de;font:16px/1.5 system-ui,sans-serif;display:flex;align-items:center;justify-content:center}
main{max-width:420px;padding:24px}h1{font-size:28px;line-height:1.15;margin:0 0 12px;letter-spacing:-.02em}
.l{font-size:12px;letter-spacing:.14em;text-transform:uppercase;color:#8d867d}.s{color:#b9b1a6}
.cta{display:block;margin:28px 0 12px;padding:18px;border-radius:32px;background:#e8b26a;color:#1b1410;font-weight:700;text-align:center;font-size:18px}
</style></head><body><main><div class=l>Luxe · dock</div><h1>$title</h1>$body</main></body></html>"""
    }

    /** Companion webpage to paste a Gemini API key from a pocket phone over local Wi-Fi. */
    private fun keyPage(token: String?): String {
        val it = langProvider() == "it"
        val title = if (it) "Chiave API Gemini" else "Gemini API key"
        val expiredMsg = if (it) "Questo QR è già stato usato o è scaduto. Riapri le Impostazioni sul dock."
        else "This QR code was already used or expired. Re-open Settings on the dock."
        val hintMsg = if (it) "Incolla qui la tua chiave gratuita di <a href='https://aistudio.google.com/apikey' target=_blank style='color:#e8b26a'>Google AI Studio</a> e inviala al dock sulla Wi-Fi locale."
        else "Paste your free <a href='https://aistudio.google.com/apikey' target=_blank style='color:#e8b26a'>Google AI Studio</a> API key and send it to the dock over local Wi-Fi."
        val ph = if (it) "AIzaSy…" else "AIzaSy…"
        val btn = if (it) "Invia al dock" else "Send to dock"
        val sending = if (it) "Invio al dock…" else "Sending to dock…"
        val done = if (it) "Chiave salvata sul dock ✓ Puoi chiudere questa pagina." else "Key saved on dock ✓ You can close this page."
        val bad = if (it) "Chiave troppo corta o QR scaduto." else "Key too short or QR expired."
        val netErr = if (it) "Non raggiungo il dock: stessa rete Wi-Fi?" else "Cannot reach dock: same Wi-Fi network?"
        val body = if (token == null) {
            "<p class=s>$expiredMsg</p>"
        } else {
            """
<p class=s>$hintMsg</p>
<input id=k type=text autocomplete=off autocapitalize=off spellcheck=false placeholder="$ph"
 style="width:100%;box-sizing:border-box;margin-top:16px;padding:14px 16px;border-radius:14px;border:1px solid #3a3e44;background:#1e2226;color:#f1e9de;font:16px monospace">
<button class=cta id=go style="width:100%;border:0;cursor:pointer">$btn</button>
<p id=st class=s></p>
<script>
const k=document.getElementById('k'),st=document.getElementById('st'),go=document.getElementById('go');
go.onclick=async()=>{const v=k.value.trim();if(v.length<10){st.textContent='$bad';return;}
 st.textContent='$sending';
 try{const r=await fetch('/k/$token',{method:'POST',headers:{'Content-Type':'text/plain'},body:v});
  if(r.ok){st.textContent='$done';go.style.display='none';k.disabled=true;}
  else st.textContent='$bad ('+r.status+')';}
 catch(e){st.textContent='$netErr';}};
</script>"""
        }
        val htmlLang = if (it) "it" else "en"
        return """<!doctype html><html lang=$htmlLang><head><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
<title>Luxe · $title</title><style>
body{margin:0;min-height:100vh;background:#15181b;color:#f1e9de;font:16px/1.5 system-ui,sans-serif;display:flex;align-items:center;justify-content:center}
main{max-width:420px;width:100%;padding:24px;box-sizing:border-box}h1{font-size:28px;line-height:1.15;margin:0 0 12px;letter-spacing:-.02em}
.l{font-size:12px;letter-spacing:.14em;text-transform:uppercase;color:#8d867d}.s{color:#b9b1a6}
.cta{display:block;margin:20px 0 12px;padding:16px;border-radius:32px;background:#e8b26a;color:#1b1410;font-weight:700;text-align:center;font-size:18px}
</style></head><body><main><div class=l>Luxe · dock</div><h1>$title</h1>$body</main></body></html>"""
    }

    /** Browser upload page for pushing local .mp4 / .jpg clips to the dock over Wi-Fi. */
    private fun clipsPage(token: String?, model: String): String {
        val it = langProvider() == "it"
        val title = if (it) "Clip video (${model.uppercase()})" else "Step video clips (${model.uppercase()})"
        val expiredMsg = if (it) "Sessione scaduta. Riapri Impostazioni → Macchina sul dock."
        else "Session expired. Re-open Settings → Machine on the dock."
        val hintMsg = if (it) "Seleziona tutti i file <code>.mp4</code> e <code>.jpg</code> generati da <code>build_clips.py</code>, oppure usa <code>--push</code> da terminale."
        else "Select all <code>.mp4</code> and <code>.jpg</code> files generated by <code>build_clips.py</code>, or push directly with <code>--push</code> from your terminal."
        val btn = if (it) "Seleziona file .mp4 / .jpg" else "Choose .mp4 / .jpg files"
        val copyBtn = if (it) "Copia comando Mac/PC" else "Copy Mac/PC command"
        val copiedMsg = if (it) "Comando copiato ✓" else "Command copied ✓"
        val doneMsg = if (it) " caricati sul dock ✓ (salvati anche dopo futuri aggiornamenti)" else " uploaded to dock ✓ (persisted across future updates)"
        val body = if (token == null) {
            "<p class=s>$expiredMsg</p>"
        } else {
            """
<p class=s>$hintMsg</p>
<label class=cta id=pick>$btn<input id=f type=file accept=".mp4,.jpg,video/mp4,image/jpeg" multiple hidden></label>
<button id=cp style="width:100%;padding:12px;border-radius:16px;border:1px solid #3a3e44;background:#1e2226;color:#e8b26a;font:600 15px system-ui,sans-serif;cursor:pointer">$copyBtn</button>
<p id=st class=s></p>
<script>
const f=document.getElementById('f'),st=document.getElementById('st'),cp=document.getElementById('cp');
cp.onclick=async()=>{const cmd='python3 tools/setup-video/build_clips.py --model $model --download --push '+location.href;
 try{await navigator.clipboard.writeText(cmd);st.textContent='$copiedMsg';}catch(e){st.textContent=cmd;}};
f.onchange=async()=>{const list=[...f.files];if(!list.length)return;let ok=0;
 for(let i=0;i<list.length;i++){const file=list[i];st.textContent=(i+1)+'/'+list.length+' · '+file.name+'…';
  try{const r=await fetch('/c/$token?file='+encodeURIComponent(file.name),{method:'POST',body:file});if(r.ok)ok++;}catch(e){}}
 st.textContent=ok+'/'+list.length+'$doneMsg';};
</script>"""
        }
        val htmlLang = if (it) "it" else "en"
        return """<!doctype html><html lang=$htmlLang><head><meta charset=utf-8><meta name=viewport content="width=device-width,initial-scale=1">
<title>Luxe · $title</title><style>
body{margin:0;min-height:100vh;background:#15181b;color:#f1e9de;font:16px/1.5 system-ui,sans-serif;display:flex;align-items:center;justify-content:center}
main{max-width:460px;width:100%;padding:24px;box-sizing:border-box}h1{font-size:26px;line-height:1.15;margin:0 0 12px}
.l{font-size:12px;letter-spacing:.14em;text-transform:uppercase;color:#8d867d}.s{color:#b9b1a6}
code{background:#23272c;padding:2px 6px;border-radius:6px;font-size:14px;color:#e8b26a}
.cta{display:block;margin:20px 0 12px;padding:16px;border-radius:32px;background:#e8b26a;color:#1b1410;font-weight:700;text-align:center;font-size:18px;cursor:pointer}
</style></head><body><main><div class=l>Luxe · dock</div><h1>$title</h1>$body</main></body></html>"""
    }

    companion object {
        const val PORT = 8765
        private const val STAGE_KEY = "key"
        private const val STAGE_CLIPS = "clips:"
        private val CLIP_NAME = Regex("""^[a-z0-9_]+\.(mp4|jpg)$""")
        private const val HTML = "text/html; charset=utf-8"
        private const val MAX_BYTES = 8 * 1024 * 1024
        private const val MAX_CLIP_BYTES = 12 * 1024 * 1024
        private const val TOKEN_TTL_MS = 15 * 60_000L

        fun lanAddress(): String? = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .sortedBy { if (it.name.startsWith("wlan")) 0 else 1 }
                .flatMap { it.inetAddresses.toList() }
                .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
        }.getOrNull()
    }
}
