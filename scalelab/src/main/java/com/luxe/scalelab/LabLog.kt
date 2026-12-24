package com.luxe.scalelab

import android.content.Context
import android.os.Build
import android.os.SystemClock
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * One text file per run of the app, a line per event: `seconds  WHAT  details`. Written through at once, so
 * a crash or a dead battery loses nothing. The export joins every run.
 */
class LabLog(private val context: Context) {
    private val dir = File(context.filesDir, "log").apply { mkdirs() }
    private val start = SystemClock.elapsedRealtime()
    private val out = FileOutputStream(File(dir, "run_${stamp()}.txt"), true)

    init {
        add("RUN", "app=${BuildConfig.VERSION_NAME} phone=${Build.MANUFACTURER} ${Build.MODEL} android=${Build.VERSION.RELEASE} (sdk ${Build.VERSION.SDK_INT}) at=${SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())}")
    }

    @Synchronized fun add(what: String, details: String = "") {
        val t = (SystemClock.elapsedRealtime() - start) / 1000.0
        val line = "%.3f\t%s\t%s\n".format(Locale.US, t, what, details.replace('\n', '|').replace('\r', ' '))
        // A full disk must not take the app down with it.
        runCatching { out.write(line.toByteArray()) }
    }

    /** Every run, oldest first, in one file that other apps may read. */
    fun export(): File {
        add("EXPORT")
        val folder = File(context.cacheDir, "export").apply { mkdirs() }
        folder.listFiles()?.forEach { it.delete() }
        val file = File(folder, "bilancia_${stamp()}.txt")
        file.outputStream().use { to ->
            to.write("LUXE SCALE LOG v1\ncolumns: seconds since the app opened, event, details. bytes are hex.\n".toByteArray())
            dir.listFiles().orEmpty().sortedBy { it.name }.forEach { run ->
                to.write("\n=== ${run.name}\n".toByteArray())
                run.inputStream().use { it.copyTo(to) }
            }
        }
        return file
    }

    private fun stamp() = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
}
