package com.luxe.companion.puck

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files

/** The companion page as the pocket phone sees it: config injected into the page, assets, upload, then the verdict. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class PuckServerTest {
    private val dir: File = Files.createTempDirectory("pucks").toFile()
    private val page = """<script>window.LUXE = "__LUXE_CFG__";</script>"""
    @Volatile private var photo: Triple<String, String, File>? = null
    private val server = PuckServer(
        dir,
        langProvider = { "it" },
        asset = { name ->
            when (name) {
                "companion/companion.html" -> page.toByteArray()
                "companion/x/app.js" -> "console.log(1)".toByteArray()
                else -> null
            }
        },
        address = { "127.0.0.1" },
    ) { token, stage, file -> photo = Triple(token, stage, file) }

    @Before fun start() = server.start()
    @After fun stop() = server.stop()

    private fun local(url: String) = url

    private fun get(url: String): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        val code = c.responseCode
        val body = (if (code < 400) c.inputStream else c.errorStream).bufferedReader().readText()
        return code to body
    }

    private fun post(url: String, body: ByteArray): Int {
        val c = URL(url).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.doOutput = true
        c.setFixedLengthStreamingMode(body.size)
        c.outputStream.use { it.write(body) }
        return c.responseCode
    }

    private fun cfg(html: String) = JSONObject(html.substringAfter("window.LUXE = ").substringBefore(";</script>"))

    @Test fun clipCodeIsDroppedAfterTooManyWrongOnes() {
        val base = "http://127.0.0.1:${PuckServer.PORT}/c/"
        val pin = server.newClipsUrl("es601")!!.substringAfterLast('/')
        repeat(19) { assertEquals(410, get(base + "x$it").first) }
        assertEquals(200, get(base + pin).first)
        assertEquals(410, get(base + "x").first)
        assertEquals(410, get(base + pin).first)
        // A new code starts counting again.
        assertEquals(200, get(base + server.newClipsUrl("es601")!!.substringAfterLast('/')).first)
    }

    @Test fun puckPageUploadAndVerdict() {
        val url = server.newUrl("after")
        val pageUrl = local(url!!)
        val token = pageUrl.substringAfterLast('/')

        val (code, html) = get(pageUrl)
        assertEquals(200, code)
        val c = cfg(html)
        assertEquals("puck", c.getString("kind"))
        assertEquals("after", c.getString("stage"))
        assertEquals(token, c.getString("token"))
        assertEquals("it", c.getString("lang"))

        assertEquals(200, get("http://127.0.0.1:${PuckServer.PORT}/a/x/app.js").first)
        assertEquals(404, get("http://127.0.0.1:${PuckServer.PORT}/a/../secret").first)
        assertEquals(404, get("http://127.0.0.1:${PuckServer.PORT}/s/$token").first)

        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3)
        assertEquals(200, post("http://127.0.0.1:${PuckServer.PORT}/u/$token", jpeg))
        assertEquals("analysing", JSONObject(get("http://127.0.0.1:${PuckServer.PORT}/s/$token").second).getString("state"))
        assertEquals(token, photo?.first)
        assertEquals("after", photo?.second)

        server.report(token, JSONObject().put("state", "done").put("issue", "channeling"))
        val st = JSONObject(get("http://127.0.0.1:${PuckServer.PORT}/s/$token").second)
        assertEquals("done", st.getString("state"))
        assertEquals("channeling", st.getString("issue"))

        // One photo per QR code: the page now says it expired.
        assertEquals(410, post("http://127.0.0.1:${PuckServer.PORT}/u/$token", jpeg))
        val (gone, again) = get(pageUrl)
        assertEquals(410, gone)
        assertEquals("expired", cfg(again).getString("kind"))
    }

    /** "Scan the bag" from the dock: the QR's page asks for the bag, and the photo reaches the bean editor's stage. */
    @Test fun bagPhotoComesInThroughTheQr() {
        val url = server.newUrl("bag")!!
        val token = url.substringAfterLast('/')
        assertEquals("bag", cfg(get(url).second).getString("stage"))
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3)
        assertEquals(200, post("http://127.0.0.1:${PuckServer.PORT}/u/$token", jpeg))
        // The server answers the phone first, then hands the photo over.
        val until = System.currentTimeMillis() + 5_000
        while (photo == null && System.currentTimeMillis() < until) Thread.sleep(10)
        assertEquals("bag", photo?.second)
        assertTrue(photo!!.third.readBytes().contentEquals(jpeg))
    }

    @Test fun keyIsSentOnceAndTested() {
        // The key is handed on after the answer went out.
        val sent = java.util.concurrent.LinkedBlockingQueue<String>()
        val s = PuckServer(dir, asset = { page.toByteArray() }, onKey = { _, k -> sent.add(k) }, address = { "127.0.0.1" }) { _, _, _ -> }
        server.stop()
        s.start()
        try {
            val url = s.newKeyUrl()
            val token = local(url!!).substringAfterLast('/')
            assertEquals("key", cfg(get(local(url)).second).getString("kind"))
            assertEquals(400, post("http://127.0.0.1:${PuckServer.PORT}/k/$token", "short".toByteArray()))
            assertEquals(200, post("http://127.0.0.1:${PuckServer.PORT}/k/$token", "AIzaSy-0123456789".toByteArray()))
            assertEquals("AIzaSy-0123456789", sent.poll(5, java.util.concurrent.TimeUnit.SECONDS))
            assertEquals("testing", JSONObject(get("http://127.0.0.1:${PuckServer.PORT}/s/$token").second).getString("state"))
            assertTrue(get(local(url)).first == 410)
        } finally {
            s.stop()
        }
    }

    @Test fun backupIsSavedAndSentBack() {
        val got = mutableListOf<String>()
        val s = PuckServer(dir, asset = { page.toByteArray() }, backup = { """{"app":"luxe-web"}""" }, onBackup = { got += it; "luxe" in it }, address = { "127.0.0.1" }) { _, _, _ -> }
        server.stop()
        s.start()
        try {
            val url = s.newBackupUrl()!!
            val token = url.substringAfterLast('/')
            val file = url.replace("/b/", "/d/")
            assertEquals("backup", cfg(get(url).second).getString("kind"))
            val c = URL(file).openConnection() as HttpURLConnection
            assertTrue(c.getHeaderField("Content-Disposition").startsWith("attachment; filename=\"luxe-backup-"))
            assertEquals("""{"app":"luxe-web"}""", c.inputStream.bufferedReader().readText())
            assertEquals(422, post(url, "holiday.jpg".toByteArray()))
            assertEquals(200, post(url, "luxe".toByteArray()))
            assertEquals(listOf("holiday.jpg", "luxe"), got)
            // Other codes do not open it, and a new one ends the old.
            assertEquals(410, get(s.newKeyUrl()!!.replace("/k/", "/d/")).first)
            s.newBackupUrl()
            assertEquals(410, get(file).first)
            assertEquals(410, post(url, "luxe".toByteArray()))
        } finally {
            s.stop()
        }
    }
}
