package com.luxe.companion

import com.luxe.companion.data.machine.MyDrink
import com.luxe.companion.data.machine.MyDrinks
import android.app.Application
import android.os.SystemClock
import androidx.compose.runtime.mutableStateMapOf
import com.luxe.companion.data.CoachAdvice
import com.luxe.companion.data.Taste
import com.luxe.companion.gemini.BeanInfo
import com.luxe.companion.gemini.Current
import com.luxe.companion.gemini.ShotReader
import com.luxe.companion.gemini.ShotReading
import com.luxe.companion.gemini.ruleChange
import com.luxe.companion.gemini.shotPrompt
import org.json.JSONObject
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.luxe.companion.data.BrewPrefs
import com.luxe.companion.data.Cup
import com.luxe.companion.data.CupChoice
import com.luxe.companion.ui.components.Skins
import com.luxe.companion.data.Backup
import com.luxe.companion.data.BagCode
import com.luxe.companion.data.BeanMeta
import com.luxe.companion.data.BagScan
import com.luxe.companion.gemini.BagScanner
import com.luxe.companion.data.Coach
import com.luxe.companion.data.machine.AppPrefs
import com.luxe.companion.data.machine.MachineFacts
import com.luxe.companion.data.machine.MachineProfile
import com.luxe.companion.data.db.BeanEntity
import com.luxe.companion.data.db.LuxeDatabase
import com.luxe.companion.data.db.SettingEntity
import com.luxe.companion.data.db.ShotEntity
import com.luxe.companion.data.machine.BrewTemp
import com.luxe.companion.data.machine.Drink
import com.luxe.companion.data.machine.DrinkKind
import com.luxe.companion.data.machine.Strength
import com.luxe.companion.data.db.PuckEntity
import com.luxe.companion.data.db.file
import com.luxe.companion.audio.GrindDetector
import com.luxe.companion.audio.BeepDetector
import com.luxe.companion.audio.Chime
import com.luxe.companion.audio.Chimes
import com.luxe.companion.audio.MicDetector
import com.luxe.companion.audio.MotionLog
import com.luxe.companion.audio.debugJson
import com.luxe.companion.audio.PumpDetector
import com.luxe.companion.audio.PumpProbe
import com.luxe.companion.puck.PuckCheck
import com.luxe.companion.guide.GuidePhotoStore
import com.luxe.companion.puck.PuckResult
import com.luxe.companion.puck.PuckServer
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.luxe.companion.scale.CupMeter
import com.luxe.companion.scale.ScaleDemo
import com.luxe.companion.scale.ScaleHub
import com.luxe.companion.scale.WeighTask

/** What the brew guide hands to the timer. */
/** A beep and the noise's end within this time are one grind ending, not two. */
private const val SAME_END_MS = 3000L
/** Recordings in one "Share recordings" zip (a grind is ~1 MB of WAV). */
private const val SHARE_MAX = 20
/** Mailboxes stop at 25 MB and a mail makes a file a third bigger (issue #24): older recordings stay out of the zip past this (their size before zipping). */
internal const val SHARE_MAX_BYTES = 18_000_000L
/** "Macino…" shows once a heard grind has lasted this long past the detector's on-edge (phantom starts are 0.7–1.6 s). */
private const val GRIND_SHOW_MS = 1000L
/** A grinder beep heard sooner than this after the grinder started is the START GRIND press, not the end. */
private const val BEEP_MIN_RUN_MS = 3000L

/** The frother's three end beeps come a second apart: all three within this window. */
private const val FROTH_END_WINDOW_MS = 3500L

class BrewSetup(
    val drink: Drink,
    val grindUsed: Int,
    val grindRec: Int?,
    val strength: Strength,
    val brewTemp: BrewTemp?,
    /** The recipe this shot is for (flat white, ...), or null for a plain drink. */
    val recipe: Drink? = null,
) {
    /** Preset output for the chosen strength (or espresso ratio × dose); null when the manual does not state it. */
    val targetMl: Double? get() = drink.outputFor(strength)
}

/** Setting key for a Gemini API key typed on the dock; overrides the one built in from local.properties. */
const val GEMINI_KEY = "gemini.key"

/** Upload stage of the bag photo on the companion page (the dock's camera is blocked in kiosk mode). */
const val BAG_STAGE = "bag"

/** Long edge of the bag thumbnail kept with the bean. */
private const val BAG_THUMB_PX = 480

/** The Gemini key in use: typed on the dock, else built in (local.properties `gemini.key`), else null. */
fun geminiKey(settings: Map<String, String>): String? = if (Edition.PLAY) null else
    settings[GEMINI_KEY]?.takeIf { it.isNotBlank() } ?: BuildConfig.GEMINI_KEY.takeIf { it.isNotBlank() }

enum class TimerPhase { READY, RUNNING, DONE }

/** Where Gemini's reading of a shot stands: pieces arriving, done, or failed (the coach stays as it is). */
sealed interface GemState {
    data class Reading(val partial: ShotReading) : GemState
    data class Done(val reading: ShotReading) : GemState
    data class Failed(val why: String) : GemState
}

/** A pump run at least this long is the main extraction; shorter ones are the pre-infusion pulse. */
private const val MAIN_MIN_MS = 5_000L

/**
 * Cold-pressed coffee is pumped in bursts, and the machine takes about 2 min 20 s over it. On a recorded one (issue #46)
 * the pump ran 5.4 s, paused 14.6 s, ran 4 s and was then silent for at least 39 s, so no short silence can mean the end:
 * the shot is never ended by silence before [COLD_BREW_MS], and after that only by this much of it.
 */
internal const val COLD_QUIET_MS = 30_000L
/** Longer than a cold-pressed brew takes on the machine (~142 s on issue #46, 2.5 min in a review). */
internal const val COLD_BREW_MS = 180_000L

/** How long the pump must stay silent after a cold-pressed burst that stopped [sinceStart] ms into the shot. */
fun coldQuietMs(sinceStart: Long): Long = maxOf(COLD_QUIET_MS, COLD_BREW_MS - sinceStart)

/** A silence at least this long between two runs is the soak (8 to 22 s on recorded shots); a shorter one is a gap in the hearing. */
private const val SOAK_MIN_MS = 3_000L
/** Longer than any soak: what was heard before it was not this shot. */
private const val SOAK_MAX_MS = 30_000L

/** What a pump run that just began is: part of what came before, the main extraction, or the first of a new shot. */
enum class RunStart { SAME, MAIN, AGAIN }

/**
 * What a pump run means as it begins, [quiet] ms after the last one stopped. The main extraction is the last run that
 * follows a soak: a noise taken for a pulse before the real one used to make the real pulse the "main run", and the soak,
 * 8 to 10 s, was counted as extraction. A shot begun by something heard long before begins again, unless it was started by hand.
 */
fun runStart(quiet: Long, pulses: Int, mainKnown: Boolean, byEar: Boolean, coldPressed: Boolean = false): RunStart = when {
    pulses == 0 -> RunStart.SAME
    coldPressed -> if (mainKnown) RunStart.SAME else RunStart.MAIN
    byEar && quiet > SOAK_MAX_MS -> RunStart.AGAIN
    !mainKnown || quiet >= SOAK_MIN_MS -> RunStart.MAIN
    else -> RunStart.SAME
}

/** What a pump run that just stopped was. */
enum class PumpRun { PULSE, WATER, MAIN, BURST }

/**
 * Names a finished pump run. Short runs are the pre-infusion pulse. On an americano the machine pours the hot
 * water with the same pump (owner, 2026-12-18: the timer stopped as soon as the water was in), so a long run
 * before any pulse is the water, once; the long run after the pulse is the espresso and ends the shot.
 * A cold-pressed run is never the last one by its length (issue #46: the first, 5.3 s long, ended the shot): it is a
 * burst, and a long silence ends the shot ([coldQuietMs]).
 */
fun pumpRun(ms: Long, pulses: Int, americano: Boolean, waterDone: Boolean, coldPressed: Boolean = false): PumpRun = when {
    coldPressed -> PumpRun.BURST
    ms < MAIN_MIN_MS -> PumpRun.PULSE
    americano && pulses == 0 && !waterDone -> PumpRun.WATER
    else -> PumpRun.MAIN
}

class LuxeViewModel(app: Application) : AndroidViewModel(app) {
    companion object {
        /** Bluetooth address of the paired scale; blank = none. */
        const val SCALE_ADDRESS = "scale.addr"
        /** Test build only: a pretend scale that plays the owner's part. */
        const val SCALE_DEMO = "scale.demo"

        /** Weight of the portafilter with this basket in it, empty: one or two numbers, with the funnel and without. */
        fun emptyKey(b: com.luxe.companion.data.machine.Basket) = "scale.empty.${b.name.lowercase()}"

        /** "1": the last dose in this basket fitted no known empty weight, so the guide asks for it again. */
        fun emptyAgainKey(b: com.luxe.companion.data.machine.Basket) = "scale.again.${b.name.lowercase()}"

        fun empties(s: Map<String, String>, b: com.luxe.companion.data.machine.Basket): List<Double> =
            s[emptyKey(b)].orEmpty().split(',').mapNotNull { it.toDoubleOrNull() }

        /** The empty portafilter is weighed once per basket, not at every coffee. */
        fun asksEmpty(s: Map<String, String>, b: com.luxe.companion.data.machine.Basket) = empties(s, b).isEmpty() || s[emptyAgainKey(b)] == "1"

        /** The clip for this kind of weighing was seen through once. */
        fun taughtKey(t: WeighTask) = "scale.taught." + when (t) {
            WeighTask.EmptyPortafilter -> "empty"
            is WeighTask.Dose -> "dose"
            is WeighTask.Fill -> if (t.inJug) "jug" else "glass"
            else -> "cup"
        }
    }

    private val dao = LuxeDatabase.get(app).dao()

    val settings: StateFlow<Map<String, String>> = dao.settings()
        .map { list -> list.associate { it.name to it.value } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    /** True once the Room settings flow has emitted at least once (avoids flashing onboarding on cold start). */
    val settingsReady: StateFlow<Boolean> = dao.settings()
        .map { true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val activeBean: StateFlow<BeanEntity?> =
        dao.activeBean().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val usualDrinkId: StateFlow<String?> =
        dao.usualDrinkId().stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** A setting as it is stored, also right after the app opened, when [settings] may still be empty. */
    suspend fun stored(name: String): String? = dao.settings().first().firstOrNull { it.name == name }?.value

    /** Where Luxe lives ([AppPrefs.PLACE]), with what follows from it: by the machine the screen stays on and shows the clock. */
    fun setPlace(place: String) {
        put(AppPrefs.PLACE, place)
        val on = if (place == AppPrefs.DOCK) "on" else "off"
        put(AppPrefs.DOCK_SHELF, on)
        put(AppPrefs.DOCK_KEEP_ON, on)
    }

    /** What the tips go by ([com.luxe.companion.data.Tips]). */
    fun tipFacts(): com.luxe.companion.data.TipFacts {
        val s = settings.value
        return com.luxe.companion.data.TipFacts(
            app = "android", place = s[AppPrefs.PLACE], shots = shots.value.size, beans = beans.value.size, kitchen = s.keys.any { it.startsWith("inv.") },
            // No relay built in: nothing to link to.
            linked = !link.available || com.luxe.companion.data.link.Linked.phones.isNotEmpty() || s["link.state"] != null,
            scale = s[SCALE_ADDRESS] != null || s[SCALE_DEMO] == "on", key = geminiKey(s) != null, filter = s["care.filter"] != null,
            mini = currentProfile().isMini, store = com.luxe.companion.data.STORE,
            seen = com.luxe.companion.data.Tip.entries.filter { s[it.key] == "1" }.map { it.id }.toSet(), last = s[com.luxe.companion.data.Tip.LAST]?.toLongOrNull(),
            today = java.time.LocalDate.now().toEpochDay(),
        )
    }

    fun tipSeen(t: com.luxe.companion.data.Tip) {
        put(t.key, "1")
        if (!t.firstCoffee) put(com.luxe.companion.data.Tip.LAST, java.time.LocalDate.now().toEpochDay().toString())
    }

    fun put(name: String, value: String) {
        // Guest / Airbnb mode: the host's grind, intensity and temperature are read-only (Guest.isLockedKey).
        if (com.luxe.companion.data.Guest.isOn(settings.value) && com.luxe.companion.data.Guest.isLockedKey(name)) return
        viewModelScope.launch { dao.put(SettingEntity(name, value)) }
    }

    /** A recipe / froth / filter guide was walked to its end: it counts towards Home's "your usual". */
    fun markMade(drinkId: String) {
        put(com.luxe.companion.data.Usual.MADE_KEY,
            com.luxe.companion.data.Usual.addMade(settings.value[com.luxe.companion.data.Usual.MADE_KEY], drinkId, System.currentTimeMillis()))
    }

    /* ----- the owner's own drinks (MyDrinks): one JSON row each in the setting table ----- */

    init {
        Skins.assets = app.assets
        viewModelScope.launch { settings.collect { MyDrinks.sync(it); CupChoice.sync(it) } }
    }

    /** The cup a drink is served in from now on; without a drink, every one of them. */
    fun pickCup(drinkId: String?, cup: Cup) {
        val gone = CupChoice.pick(drinkId, cup)
        viewModelScope.launch { gone.forEach { dao.deleteSetting(it) }; dao.put(SettingEntity(drinkId?.let(CupChoice::key) ?: CupChoice.ALL, cup.key)) }
    }

    private val chimes = Chimes(app)

    /** The sound of a moment, unless sounds are off in Settings. */
    fun chime(c: Chime) {
        if (AppPrefs.soundsOn(settings.value)) chimes.play(c)
    }

    /** Settings: switched on, it lets itself be heard (the setting itself lands a moment later). */
    fun setSounds(on: Boolean) {
        put(AppPrefs.SOUNDS, if (on) "on" else "off")
        if (on) chimes.play(Chime.STEP)
    }

    /** Phones linked to this dock: drinks and inventory kept the same on all of them. */
    val link = com.luxe.companion.data.link.LinkSync(dao)

    init {
        viewModelScope.launch { settings.collect { link.changed(it) } }
    }

    fun saveMyDrink(d: MyDrink) {
        MyDrinks.upsert(d)
        put(MyDrinks.key(d.id), MyDrinks.encode(d))
    }

    fun deleteMyDrink(id: String) {
        MyDrinks.remove(id)
        viewModelScope.launch { dao.deleteSetting(MyDrinks.key(id)) }
    }

    /* ----- Ninja's photos for the guides (downloaded, never bundled) ----- */

    val photos = GuidePhotoStore(File(app.filesDir, "photos"))

    /** Onboarding calls this as soon as the machine is picked; it runs on after the screen moves on. */
    fun syncPhotos(model: com.luxe.companion.data.machine.MachineModel = currentProfile().model) {
        viewModelScope.launch { photos.sync(model) }
    }

    init {
        // Until every photo of the chosen machine is on disk: try again, backing off from 1 to 30 minutes.
        viewModelScope.launch {
            var wait = 60_000L
            while (true) {
                val model = currentProfile().model
                photos.refresh(model)
                if (settings.value[AppPrefs.ONBOARDING_DONE] != null && photos.missing(model).isNotEmpty() && !photos.status.value.running) {
                    wait = if (photos.sync(model)) 60_000L else (wait * 2).coerceAtMost(30 * 60_000L)
                }
                delay(wait)
            }
        }
    }

    /* ----- beans ----- */

    val beans: StateFlow<List<BeanEntity>> =
        dao.beans().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val shots: StateFlow<List<ShotEntity>> =
        dao.shots().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * A different coffee goes into the hopper. The very first bean inherits what was set
     * before beans existed (scope "none"), so the owner's grind and LO are not lost.
     */
    fun addBean(name: String, roastEpochDay: Long, temp: BrewTemp, meta: BeanMeta? = null, photo: File? = null) {
        val s = settings.value
        val first = beans.value.isEmpty()
        viewModelScope.launch {
            val id = dao.insertBean(BeanEntity(name = name.trim(), roastEpochDay = roastEpochDay, active = false))
            dao.activateBean(id)
            val scope = id.toString()
            val rows = mutableListOf(SettingEntity(BrewPrefs.tempKey(scope), temp.name))
            // The first bean is the one already in the hopper and already dialled in: no settling.
            if (!first) rows += SettingEntity(BrewPrefs.bagKey(scope), System.currentTimeMillis().toString())
            if (first) {
                val scale = currentProfile().grindMax
                MachineFacts.DRINKS.filter { it.hasBrewGuide }.forEach { d ->
                    BrewPrefs.mine(s, "none", d.id, scale)?.let { rows += SettingEntity(BrewPrefs.mineKey(scope, d.id, scale), it.toString()) }
                    BrewPrefs.rec(s, "none", d.id, scale)?.let { rows += SettingEntity(BrewPrefs.recKey(scope, d.id, scale), it.toString()) }
                }
            }
            metaRow(id, meta ?: BeanMeta(), photo)?.let { rows += it }
            dao.putAll(rows)
        }
    }

    /** Same coffee, fresh bag: keep the settings, new roast date, settling count restarts. */
    fun newBag(bean: BeanEntity, roastEpochDay: Long) {
        viewModelScope.launch {
            dao.updateBean(bean.copy(roastEpochDay = roastEpochDay))
            dao.activateBean(bean.id)
            dao.put(SettingEntity(BrewPrefs.bagKey(bean.id.toString()), System.currentTimeMillis().toString()))
        }
    }

    /** Name, roast date and what the bag says; [temp] (the _h06 the roast level suggested) only when it changed. */
    fun editBean(bean: BeanEntity, name: String, roastEpochDay: Long, meta: BeanMeta? = null, photo: File? = null, temp: BrewTemp? = null) {
        viewModelScope.launch {
            dao.updateBean(bean.copy(name = name.trim(), roastEpochDay = roastEpochDay))
            val rows = mutableListOf<SettingEntity>()
            if (meta != null) metaRow(bean.id, meta, photo)?.let { rows += it }
            if (temp != null) rows += SettingEntity(BrewPrefs.tempKey(bean.id.toString()), temp.name)
            if (rows.isNotEmpty()) dao.putAll(rows)
        }
    }

    /** Switching back to a bean already in the list (hopper emptied and refilled). */
    fun switchTo(bean: BeanEntity) {
        viewModelScope.launch {
            dao.activateBean(bean.id)
            dao.put(SettingEntity(BrewPrefs.bagKey(bean.id.toString()), System.currentTimeMillis().toString()))
        }
    }

    fun deleteBean(bean: BeanEntity) {
        viewModelScope.launch {
            dao.deleteBean(bean.id)
            dao.deleteSetting(BeanMeta.key(bean.id))
            withContext(Dispatchers.IO) { File(beanPhotoDir, BeanMeta.photoName(bean.id)).delete() }
        }
    }

    /* ----- backup: one file with shots, coffees and settings (data/Backup.kt) ----- */

    /** What a backup holds now. Read from the database, not from the screens' flows, which start empty. */
    suspend fun backupText(): String = withContext(Dispatchers.IO) {
        Backup.write(dao.beans().first(), dao.shots().first(), dao.settings().first().associate { it.name to it.value }) { name ->
            val f = File(beanPhotoDir, File(name).name)
            if (!f.exists()) null else "data:image/jpeg;base64," + android.util.Base64.encodeToString(f.readBytes(), android.util.Base64.NO_WRAP)
        }
    }

    /** A backup read from a file or sent by another phone, waiting for the owner's yes. */
    val backupFound = kotlinx.coroutines.flow.MutableStateFlow<Backup.Contents?>(null)

    suspend fun restoreBackup(b: Backup.Contents) {
        val rows = withContext(Dispatchers.IO) { b.settings.map(::photoToFile) }
        dao.restore(Backup.Contents(b.at, b.beans, b.shots, rows))
        // A shot just timed may no longer be there.
        shotId = null
        puckShot = null
    }

    /** The web keeps a bag's photo inside the setting; here it is a file with its name there. */
    private fun photoToFile(s: SettingEntity): SettingEntity {
        val id = s.name.removePrefix("bean.meta.").takeIf { it != s.name }?.toLongOrNull() ?: return s
        val meta = BeanMeta.fromJson(s.value) ?: return s
        val data = meta.photo?.takeIf { it.startsWith("data:image/jpeg;base64,") } ?: return s
        return runCatching {
            beanPhotoDir.mkdirs()
            File(beanPhotoDir, BeanMeta.photoName(id)).writeBytes(android.util.Base64.decode(data.substringAfter(','), android.util.Base64.DEFAULT))
            SettingEntity(s.name, meta.copy(photo = BeanMeta.photoName(id)).toJson())
        }.getOrDefault(s)
    }

    /** One-time address where another phone saves a backup or sends one (the dock has no file picker). Starts the server. */
    fun backupQrUrl(): String? { server.start(); return server.newBackupUrl() }

    /** The only thing Android's own backup takes (res/xml/backup_rules.xml). */
    private val copy get() = File(getApplication<Application>().filesDir, "copy/luxe.json")

    /** Called as the app leaves the screen. Nothing before the welcome is done: a copy still to be taken back must not be lost. */
    fun keepCopy() {
        viewModelScope.launch(Dispatchers.IO) {
            if (stored(AppPrefs.ONBOARDING_DONE) == null && dao.shots().first().isEmpty() && dao.beans().first().isEmpty()) return@launch
            runCatching {
                copy.parentFile?.mkdirs()
                val part = File(copy.path + ".part")
                part.writeText(backupText())
                part.renameTo(copy)
            }
        }
    }

    init {
        // A new phone: Android brought the copy, the app itself is empty.
        viewModelScope.launch {
            val b = withContext(Dispatchers.IO) { copy.takeIf { it.exists() }?.let { f -> runCatching { Backup.read(f.readText()) }.getOrNull() } } ?: return@launch
            if (stored(AppPrefs.ONBOARDING_DONE) == null && dao.shots().first().isEmpty() && dao.beans().first().isEmpty()) restoreBackup(b)
        }
    }

    /* ----- the bag: photo, label read by Gemini (BagScanner) ----- */

    private val beanPhotoDir get() = File(getApplication<Application>().filesDir, BeanMeta.PHOTO_DIR)

    /** A bag photo for [BeanMeta.photo]: a file name under `filesDir/beans`, a web data URL, or null. */
    fun beanPhoto(ref: String?): Any? = when {
        ref == null -> null
        ref.startsWith("data:image/") -> ref
        else -> File(beanPhotoDir, File(ref).name).takeIf { it.exists() }
    }

    /**
     * The setting row for a bean's [meta]; a new [photo] (the editor's thumbnail) is copied to `filesDir/beans/bag_<id>.jpg`
     * and named in it. Null when there is nothing to store and nothing was stored before.
     */
    private suspend fun metaRow(id: Long, meta: BeanMeta, photo: File?): SettingEntity? {
        var m = meta.clean()
        if (photo != null && photo.exists()) {
            val name = BeanMeta.photoName(id)
            val ok = withContext(Dispatchers.IO) { runCatching { beanPhotoDir.mkdirs(); photo.copyTo(File(beanPhotoDir, name), overwrite = true) }.isSuccess }
            if (ok) m = m.copy(photo = name)
        }
        if (m.isEmpty && settings.value[BeanMeta.key(id)] == null) return null
        return SettingEntity(BeanMeta.key(id), m.toJson())
    }

    /** What the bean editor's "Scan bag" is doing; null when no photo has been taken in this editor. */
    data class BagScanUi(val thumb: File? = null, val busy: Boolean = false, val scan: BagScan? = null, val failure: BagScanner.Failure? = null, val noKey: Boolean = false, val seq: Int = 0,
        /** The barcode in the photo, what Open Food Facts made of it, and the owner's own coffee that carries it. */
        val ean: String? = null, val code: CodeResult? = null, val known: Long? = null)

    enum class CodeResult { FOUND, UNKNOWN, OFFLINE }

    val bagScan = kotlinx.coroutines.flow.MutableStateFlow<BagScanUi?>(null)
    private var bagJob: Job? = null

    /** A new coffee is being added: only then does a barcode of the owner's mean "a new bag of that one". */
    var bagIsNew = false

    /** One-time upload URL for the bag photo (the dock: its own camera is blocked in kiosk mode). Starts the server. */
    fun bagQrUrl(): String? { server.start(); return server.newUrl(BAG_STAGE) }

    fun stopBagServer() { server.stop(); puckIncoming.value = null }

    fun clearBagScan() { bagJob?.cancel(); bagScan.value = null }

    /**
     * A bag photo came in ([raw]: the camera app's file or an upload). Always kept as the thumbnail (480 px); with a
     * Gemini key the label is read too (1600 px). The same photo is searched for a barcode, on the phone: a coffee of the
     * owner's with that code is recognised at once, any other is looked up in Open Food Facts (no key needed) beside the
     * label. Neither = the photo only and a hint.
     */
    fun scanBag(raw: File) {
        bagJob?.cancel()
        val seq = (bagScan.value?.seq ?: 0) + 1
        val key = geminiKey(settings.value)
        bagScan.value = BagScanUi(busy = true, noKey = key == null, seq = seq)
        bagJob = viewModelScope.launch {
            val app = getApplication<Application>()
            val dir = File(app.cacheDir, "bagscan").apply { mkdirs() }
            val stamp = System.currentTimeMillis()
            val (thumb, big) = withContext(Dispatchers.IO) {
                dir.listFiles()?.filter { it != raw }?.forEach { it.delete() }
                val t = com.luxe.companion.puck.CameraPhoto.resize(raw, File(dir, "thumb_$stamp.jpg"), BAG_THUMB_PX, 82)
                val b = com.luxe.companion.puck.CameraPhoto.resize(raw, File(dir, "scan_$stamp.jpg"), com.luxe.companion.puck.CameraPhoto.MAX_PX)
                raw.delete()
                t to b
            }
            if (thumb == null) { bagScan.value = BagScanUi(failure = BagScanner.Failure.UNREADABLE, noKey = key == null, seq = seq); return@launch }
            if (big == null) { bagScan.value = BagScanUi(thumb = thumb, noKey = key == null, seq = seq); return@launch }
            bagScan.value = BagScanUi(thumb = thumb, busy = true, seq = seq)
            val lang = activeLang()
            val ean = withContext(Dispatchers.Default) { runCatching { BagCode.read(big) }.getOrNull() }
            val known = ean?.takeIf { bagIsNew }?.let { e -> beans.value.firstOrNull { BeanMeta.of(settings.value, it.id).ean == e }?.id }
            if (known != null) {
                withContext(Dispatchers.IO) { big.delete() }
                bagScan.value = BagScanUi(thumb = thumb, seq = seq, ean = ean, known = known)
                return@launch
            }
            // The label and the database at the same time: neither waits for the other.
            val label = async(Dispatchers.IO) {
                if (key == null) null
                else runCatching { BagScanner.scan(big, key, lang) }.getOrElse { BagScanner.Outcome(null, BagScanner.Failure.ERROR) }
            }
            val found = ean?.let { e -> withContext(Dispatchers.IO) { BagCode.lookup(e, lang) } }
            // A photo of the barcode shows the back of the bag: the database's front picture makes the better badge.
            val front = found?.product?.image?.let { url ->
                withContext(Dispatchers.IO) {
                    BagCode.picture(url, File(dir, "front_$stamp"))?.let { com.luxe.companion.puck.CameraPhoto.resize(it, File(dir, "front_$stamp.jpg"), BAG_THUMB_PX, 82) }
                }
            }
            val out = label.await()
            withContext(Dispatchers.IO) { big.delete() }
            val scan = BagCode.merge(out?.scan, found?.product?.scan)
            bagScan.value = BagScanUi(
                thumb = front ?: thumb, scan = scan, failure = if (scan == null) out?.failure else null, noKey = key == null, seq = seq, ean = ean,
                code = when { found == null -> null; found.product != null -> CodeResult.FOUND; found.reached -> CodeResult.UNKNOWN; else -> CodeResult.OFFLINE },
            )
        }
    }

    /* ----- shot log and coach ----- */

    /**
     * Taste rating from the coach. Balanced also stores the shot's settings as this bean's
     * known-good ones for the drink, and makes its grind "my grind".
     */
    fun rate(shot: ShotEntity, taste: String, next: List<Pair<String, String>> = emptyList()) {
        viewModelScope.launch {
            dao.setTaste(shot.id, taste)
            // The coach's one step becomes the next guide's setting (owner, 2026-12-12: it suggested
            // intensity • and the next guide still showed ••).
            if (next.isNotEmpty()) dao.putAll(next.map { (k, v) -> SettingEntity(k, v) })
            if (taste == "balanced") {
                val scope = shot.beanId?.toString() ?: "none"
                val scale = shot.scale
                dao.putAll(
                    listOf(
                        SettingEntity(BrewPrefs.goodKey(scope, shot.drinkId, scale), "${shot.grindUsed}|${shot.strengthDots}|${shot.brewTemp.orEmpty()}"),
                        SettingEntity(BrewPrefs.mineKey(scope, shot.drinkId, scale), shot.grindUsed.toString()),
                    ),
                )
            }
        }
    }

    fun deleteShot(shot: ShotEntity) {
        viewModelScope.launch { dao.deleteShot(shot.id) }
    }

    /* ----- puck check ----- */

    val pucks: StateFlow<List<PuckEntity>> =
        dao.pucks().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Photos currently being analysed (puck ids). */
    var analysing by mutableStateOf(emptySet<Long>())
        private set

    fun activeLang(): String = AppPrefs.effectiveLang(settings.value)
    fun currentProfile(): MachineProfile = AppPrefs.profile(settings.value)

    private val server = PuckServer(
        File(app.filesDir, "pucks"),
        clipsDir = File(app.filesDir, "clips"),
        langProvider = { activeLang() },
        asset = { name -> runCatching { app.assets.open(name).use { it.readBytes() } }.getOrNull() },
        onKey = { token, key -> onCompanionKey(token, key) },
        onClip = { _, _ -> viewModelScope.launch { com.luxe.companion.ui.components.ClipAssets.invalidate() } },
        onIncoming = { started -> puckIncoming.value = if (started) "receiving" else null },
        backup = { kotlinx.coroutines.runBlocking { backupText() } },
        onBackup = { text -> Backup.read(text)?.also { backupFound.value = it } != null },
    ) { token, stage, file -> onPuckPhoto(token, stage, file) }

    /** A puck photo on its way in, before its row exists: "receiving" (upload from the QR) or "preparing" (this phone's camera). */
    val puckIncoming = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    fun startPuckServer() = server.start()
    fun stopPuckServer() { server.stop(); puckIncoming.value = null }
    fun puckUrl(stage: String): String? = server.newUrl(stage)
    fun keyQrUrl(): String? = server.newKeyUrl()
    fun clipsUploadUrl(modelId: String = currentProfile().model.id): String? = server.newClipsUrl(modelId)

    /**
     * A photo taken with this phone's own camera (one-device users: no QR to scan). The camera app wrote [raw];
     * it is shrunk to the size the companion page sends, then goes the same way as an uploaded one.
     */
    fun addCameraPuck(stage: String, raw: File) {
        puckIncoming.value = "preparing"
        viewModelScope.launch {
            val f = withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.luxe.companion.puck.CameraPhoto.shrink(raw, File(getApplication<Application>().filesDir, "pucks"), stage)
            }
            if (f == null) puckIncoming.value = null else savePuck(stage, f)
        }
    }

    private fun onPuckPhoto(token: String, stage: String, file: File) {
        if (stage == BAG_STAGE) {
            puckIncoming.value = null
            server.report(token, org.json.JSONObject().put("state", "done").put("kind", "bag"))
            scanBag(file)
            return
        }
        viewModelScope.launch {
            val done = savePuck(stage, file)
            // The phone that sent the photo shows the verdict too.
            server.report(
                token,
                org.json.JSONObject()
                    .put("state", if (done != null) "done" else "failed")
                    .put("verdict", done?.verdict)
                    .put("issue", done?.issue)
                    .put("source", done?.source)
                    .put("checks", org.json.JSONArray(done?.checks?.lines()?.filter { it.isNotBlank() } ?: emptyList<String>())),
            )
        }
    }

    /**
     * The shot an after-brew photo goes to when the puck screen was opened for one (the coach's "Take photo", issue #25:
     * a shot already left behind, or reopened from the log). Null: the shot just timed.
     */
    var puckShot: Long? = null

    /** Stores the photo's row and analyses it. An after-brew photo belongs to [puckShot] or the shot just timed; a before-brew one is attached when the shot is saved. */
    private suspend fun savePuck(stage: String, file: File): PuckEntity? {
        val linkTo = if (stage == "after") puckShot ?: shotId else null
        val p = PuckEntity(atMillis = System.currentTimeMillis(), shotId = linkTo, stage = stage, path = file.path)
        val row = p.copy(id = dao.insertPuck(p))
        puckIncoming.value = null
        return analyse(row)
    }

    /** A key sent from the companion page: saved, then tested, and the page shows the test's answer. */
    private fun onCompanionKey(token: String, key: String) {
        put(GEMINI_KEY, key)
        viewModelScope.launch {
            val err = withContext(Dispatchers.IO) { ShotReader.testKey(key, activeLang()) }
            server.report(token, org.json.JSONObject().put("state", if (err == null) "done" else "failed").put("error", err))
        }
    }

    /**
     * Classify a photo that has no verdict class yet (an older row, or a Gemini call that failed):
     * the coach's "Rianalizza" link.
     */
    fun reanalyse(p: PuckEntity) {
        if (p.id in analysing) return
        viewModelScope.launch { analyse(p) }
    }

    /** Runs the checks (and Gemini, with a key) on [p] and saves them; returns the updated row, or null on failure. */
    private suspend fun analyse(p: PuckEntity): PuckEntity? {
        analysing = analysing + p.id
        try {
            val file = p.file(getApplication<Application>().filesDir)
            val shot = p.shotId?.let { id -> shots.value.firstOrNull { it.id == id } }
            val context = if (shot != null) shotContext(p.stage, shot) else puckContext()
            val key = geminiKey(settings.value)
            val lang = activeLang()
            val result = withContext(Dispatchers.IO) {
                val basic = PuckCheck.basic(file, lang)
                val usable = basic.checks.all { it.startsWith("+") }
                if (key != null && usable) PuckCheck.gemini(file, p.stage, context, key, lang)
                    ?: PuckResult(
                        basic.verdict,
                        basic.checks + (if (lang == "it") "!Verdetto Gemini non disponibile: ${PuckCheck.lastError ?: "errore"}"
                        else "!Gemini verdict unavailable: ${PuckCheck.lastError ?: "error"}"),
                        basic.source,
                    )
                else basic
            }
            val done = p.copy(
                path = file.path, verdict = result.verdict, checks = result.checks.joinToString("\n"),
                source = result.source, issue = result.issue,
            )
            dao.updatePuck(done)
            return done
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            return null
        } finally {
            analysing = analysing - p.id
        }
    }

    /* ----- Gemini's reading of a shot (coach) ----- */

    /** Readings in progress or done this session, by [gemSig]; done ones are also kept in `gem.<shotId>`. */
    val gemReads = mutableStateMapOf<String, GemState>()

    /** Screenshots only: shown in place of any reading, and no call is made. */
    var gemPreview by mutableStateOf<GemState?>(null)

    /** What a reading depends on: the shot, taste, coach step, machine and language. */
    fun gemSig(shot: ShotEntity, taste: Taste, a: CoachAdvice) =
        "${shot.id}|${taste.key}|${a.step}|${ruleChange(a)?.let { "${it.lever.key}${it.to}" }}|${a.puck?.key}|${activeLang()}|${currentProfile().model.id}|${shot.strengthDots}|${shot.doseG}|v2"

    /** The reading for [sig]: this session's, else the one kept for the shot, else null (not asked yet). */
    fun gemFor(shotId: Long, sig: String): GemState? = if (Edition.PLAY) null else gemPreview ?: gemReads[sig] ?: settings.value["gem.$shotId"]?.let { kept ->
        runCatching { JSONObject(kept) }.getOrNull()?.takeIf { it.optString("sig") == sig }
            ?.let { ShotReading.fromJson(it.optString("reading")) }?.let { GemState.Done(it) }
    }

    /**
     * Ask Gemini about a shot the coach has just read: looks up the coffee once (Google Search, kept in
     * `bean.info.<id>`), then streams the reading. Without a key, or on any failure, the coach stays as it is.
     */
    fun readShot(shot: ShotEntity, taste: Taste, a: CoachAdvice, force: Boolean = false) {
        if (Edition.PLAY || !AppPrefs.aiShotOn(settings.value)) return
        val sig = gemSig(shot, taste, a)
        if (gemPreview != null || (!force && gemFor(shot.id, sig) != null)) return
        val lang = activeLang()
        val key = geminiKey(settings.value)
        if (key == null) {
            gemReads[sig] = GemState.Failed(if (lang == "it") "nessuna chiave Gemini" else "no Gemini API key")
            return
        }
        gemReads[sig] = GemState.Reading(ShotReading())
        val profile = currentProfile()
        viewModelScope.launch {
            val bean = beans.value.firstOrNull { it.id == shot.beanId }
            var info = bean?.let { BeanInfo.fromJson(settings.value["bean.info.${it.id}"]) }
            if (bean != null && info == null) {
                info = withContext(Dispatchers.IO) { ShotReader.lookup(bean.name, key, lang) }
                info?.let { dao.put(SettingEntity("bean.info.${bean.id}", it.toJson())) }
            }
            val after = pucks.value.filter { it.shotId == shot.id && it.stage == "after" }.maxByOrNull { it.atMillis }
            val earlier = shots.value.filter { it.beanId == shot.beanId && it.drinkId == shot.drinkId && it.atMillis < shot.atMillis }
                .sortedByDescending { it.atMillis }
            val prompt = shotPrompt(
                shot, MachineFacts.drink(shot.drinkId), taste, a.reading, a,
                bean?.name, bean?.let { b -> b.roastEpochDay.takeIf { it >= 0 }?.let { (java.time.LocalDate.now().toEpochDay() - it).toInt() } },
                info, a.puck, after?.checks?.lines()?.firstOrNull { it.startsWith("!") }?.drop(1), earlier,
                profile = profile, lang = lang,
            )
            val cur = Current(shot.grindUsed, shot.strengthDots, shot.brewTemp?.let { BrewTemp.of(it) }, grindMax = shot.grindMax ?: profile.grindMax)
            val r = withContext(Dispatchers.IO) {
                ShotReader.read(prompt, cur, ruleChange(a), key, lang, taste) { p -> viewModelScope.launch { if (gemReads[sig] is GemState.Reading) gemReads[sig] = GemState.Reading(p) } }
            }
            if (r != null) {
                gemReads[sig] = GemState.Done(r)
                dao.put(SettingEntity("gem.${shot.id}", JSONObject().put("sig", sig).put("reading", r.toJson()).toString()))
            } else {
                gemReads[sig] = GemState.Failed(ShotReader.lastError ?: (if (lang == "it") "errore" else "error"))
            }
        }
    }

    /** What Gemini is told for a photo not yet tied to a shot: the brew being set up. */
    private fun puckContext(): String {
        val s = setup ?: return "not set"
        val profile = currentProfile()
        return listOfNotNull(
            "machine ${profile.promptDescription}",
            s.drink.basket?.name?.lowercase()?.let { "$it basket" },
            s.drink.doseG?.let { "dose $it g" },
            "grind ${s.grindUsed}" + (s.grindRec?.let { " (machine RECOMMENDED $it, scale 1 fine – ${profile.grindMax} coarse)" } ?: ""),
            "strength ${s.strength.dots} dots",
            s.brewTemp?.let { "temp ${it.name}" },
            beanAge(activeBean.value),
        ).joinToString(", ")
    }

    /** What Gemini is told for a photo of a saved shot: its settings, and for an after photo how it went. */
    private fun shotContext(stage: String, shot: ShotEntity): String {
        val drink = MachineFacts.drink(shot.drinkId)
        val target = drink?.outputMl?.entries?.firstOrNull { it.key.dots == shot.strengthDots }?.value
        val profile = currentProfile()
        return listOfNotNull(
            "machine ${profile.promptDescription}",
            drink?.basket?.name?.lowercase()?.let { "$it basket" },
            drink?.doseG?.let { "nominal dose $it g" },
            "grind ${shot.grindUsed}" + (shot.grindRec?.let { " (machine RECOMMENDED $it, scale 1 fine – ${shot.scale} coarse)" } ?: ""),
            "strength ${shot.strengthDots} dots",
            shot.brewTemp?.let { "temp $it" },
            beanAge(beans.value.firstOrNull { it.id == shot.beanId }),
            if (stage == "after") "shot: ${"%.1f".format(java.util.Locale.US, shot.seconds)} s from START (machine runs ~10 s pre-infusion with pause)" +
                (shot.firstDripSeconds?.let { ", first drip at ${"%.1f".format(java.util.Locale.US, it)} s" } ?: "") +
                (shot.yieldMl?.let { y ->
                    val usual = Coach.usualYield(shots.value, shot.drinkId, shot.strengthDots, shot.atMillis)
                    ", weighed yield $y g" + (usual?.let { u -> " (this machine usually pours $u g; the manual's nominal ${target ?: "-"} ml is not a target, so a yield near the usual is normal)" }
                        ?: " (the manual's nominal ${target ?: "-"} ml is not a target: this machine pours more; do not judge the yield against it)")
                } ?: "") +
                (shot.doseG?.let { d -> ", dose weighed $d g" } ?: "") +
                (shot.taste?.let { ", taste $it" } ?: "") else null,
        ).joinToString(", ")
    }

    private fun beanAge(b: BeanEntity?): String? = b?.let {
        "coffee ${it.name}" + (if (it.roastEpochDay >= 0) ", ${java.time.LocalDate.now().toEpochDay() - it.roastEpochDay} days since roast" else "")
    }

    /* ----- the Bluetooth scale (scale/ScaleHub.kt): nothing shows until one is paired ----- */

    val scale = ScaleHub(app).apply {
        onSound = ::chime
        shotPhase = { phase.ordinal - 1 }
        onCup = { e ->
            when (e) {
                // On an americano the first drops are the water's.
                CupMeter.Event.FIRST_DRIP -> if (setup?.drink?.kind == DrinkKind.ESPRESSO) markFirstDrip()
                CupMeter.Event.SETTLED -> if (phase == TimerPhase.DONE) weighedYield(cup.net)
            }
        }
    }
    private val demo = ScaleDemo(scale, viewModelScope)

    /** "Does your scale work with Luxe?": finds, tries and pairs one. */
    val scaleCheck = com.luxe.companion.scale.ScaleProbe(app).let { radio -> com.luxe.companion.scale.ScaleCheck(radio).also { radio.check = it } }

    /** The app is in front and a scale is paired: wait for it, for as long as it takes. */
    fun scaleListen() {
        val s = settings.value
        if (s[SCALE_DEMO] == "on") { scale.pretend(true); demo.start(); return }
        s[SCALE_ADDRESS]?.takeIf { it.isNotBlank() }?.let(scale::listen)
    }

    fun scaleRest() { demo.stop(); scale.close() }

    fun scaleForget() {
        scaleRest()
        put(SCALE_ADDRESS, "")
        scale.setCup(null)
        com.luxe.companion.data.machine.Basket.entries.forEach { put(emptyKey(it), ""); put(emptyAgainKey(it), "") }
    }

    /** [known]: as they were when the step opened, so that weighing again corrects this one and does not add another. */
    fun emptyWeighed(b: com.luxe.companion.data.machine.Basket, known: List<Double>, grams: Double) {
        put(emptyKey(b), com.luxe.companion.scale.Weigher.remember(known, grams).joinToString(","))
        put(emptyAgainKey(b), "")
    }

    /** The dose in this basket could be told ([known]) or not; a funnel put on or taken off meanwhile teaches the other weight. */
    fun emptyFits(b: com.luxe.companion.data.machine.Basket, known: Boolean) {
        if (!known) return put(emptyAgainKey(b), "1")
        val other = scale.shown?.learned
        if (other != null) {
            val e = empties(settings.value, b)
            if (e.size == 1) put(emptyKey(b), (e + other).joinToString(","))
        }
        if (settings.value[emptyAgainKey(b)] == "1") put(emptyAgainKey(b), "")
    }

    /** Weighed on the grind step, before the timer knows the shot: kept for the next shot of that drink. */
    private var pendingDose: Triple<String, Double, Long>? = null

    private fun doseFor(d: Drink?) = pendingDose?.takeIf { it.first == d?.id && SystemClock.elapsedRealtime() - it.third < 20 * 60_000L }?.second

    fun doseWeighed(d: Drink) = doseFor(d) != null

    fun weighedDose(d: Drink, grams: Double) {
        pendingDose = Triple(d.id, Math.round(grams * 10) / 10.0, SystemClock.elapsedRealtime())
    }

    /** The shot's own yield, as the scale read it. */
    var yieldWeighed by mutableStateOf(false)
        private set

    fun weighedYield(grams: Double) {
        yieldMl = Math.round(grams * 10) / 10.0
        yieldWeighed = true
        touchYield()
    }

    /** Grams a second over the main run of the finished shot, as the coach counts it. */
    fun shotFlow(): Double? = mainStartS?.let { elapsedS - it }?.takeIf { it > 3 && yieldWeighed }?.let { yieldMl / it }

    override fun onCleared() {
        scaleRest()
        scaleCheck.leave()
        server.stop()
        probe.stop()
        grindProbe.stop()
        frothProbe.stop()
        chimes.release()
    }

    /* ----- the grinder's ear (brew guide, grind step) ----- */

    private var grindDetector: GrindDetector? = null
    private val grindProbe = PumpProbe(
        File(app.filesDir, "audio"), prefix = "grind", keepMark = "next", event = "grind", motion = { p -> MotionLog(app, p::vibrationMark) { currentProfile().mainsHz } },
        detector = { cb ->
            // The grinder's noise, and its beep at the end of the dose (owner's recording, 2026-12-12): either ends the step.
            val noise = GrindDetector(cb).also { grindDetector = it }
            val beep = BeepDetector { _, _ -> viewModelScope.launch { onGrindBeep() } }
            object : MicDetector {
                override fun feed(buf: ShortArray, n: Int) { noise.feed(buf, n); beep.feed(buf, n) }
                override fun debug() = noise.debugJson()
            }
        },
        tags = { recordingTags() },
    ) { on, at -> viewModelScope.launch { onGrind(on, at) } }

    /** Machine and settings, written into each saved recording (issue #24: tuning on other people's machines). */
    private fun recordingTags(): Map<String, String> {
        val p = currentProfile()
        val s = settings.value
        return mapOf(
            "machine" to p.model.id, "mainsHz" to p.mainsHz.toString(), "app" to com.luxe.companion.BuildConfig.VERSION_NAME,
            "grindEar" to AppPrefs.audioGrindOn(s).toString(), "beep" to AppPrefs.audioBeepOn(s).toString(),
        )
    }

    /**
     * The saved debug recordings (newest [SHARE_MAX] of them, up to [SHARE_MAX_BYTES], with their JSON and motion logs) zipped in the cache,
     * for "Share recordings" in Settings: a release build's files are private, so this is how they leave the phone.
     */
    fun recordingsZip(): File? {
        val app = getApplication<Application>()
        val dir = File(app.filesDir, "audio")
        val wavs = dir.listFiles { f -> f.name.endsWith(".wav") }?.sortedByDescending { it.lastModified() }?.take(SHARE_MAX) ?: return null
        if (wavs.isEmpty()) return null
        val out = File(app.cacheDir, "share").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val zip = File(out, "luxe-recordings-${System.currentTimeMillis()}.zip")
        val sets = wavs.map { w -> dir.listFiles { f -> f.name.startsWith(w.name.removeSuffix(".wav") + ".") }?.toList().orEmpty() }
        java.util.zip.ZipOutputStream(zip.outputStream().buffered()).use { z ->
            var left = SHARE_MAX_BYTES
            // The newest one always goes, whatever its size.
            sets.takeWhile { set -> left -= set.sumOf { it.length() }; left >= 0 || set === sets[0] }.forEach { set ->
                set.forEach { f ->
                    z.putNextEntry(java.util.zip.ZipEntry(f.name))
                    f.inputStream().use { it.copyTo(z) }
                    z.closeEntry()
                }
            }
        }
        return zip
    }

    /** Deletes every debug recording with its JSON and motion log, and the last zip made of them. */
    fun deleteRecordings() {
        val app = getApplication<Application>()
        listOf(File(app.filesDir, "audio"), File(app.cacheDir, "share")).forEach { d -> d.listFiles()?.forEach { it.delete() } }
    }

    /** How many debug recordings are saved (Settings shows "Share recordings (N)"). */
    fun recordingsCount(): Int =
        File(getApplication<Application>().filesDir, "audio").listFiles { f -> f.name.endsWith(".wav") }?.size ?: 0

    /** When the last grind was counted as finished (elapsedRealtime): a beep and the noise's end count once. */
    private var grindEndedAt = 0L

    /** Listening on the grind step (false: no microphone, or the step is not open). */
    var grindListening by mutableStateOf(false)
        private set
    /** The grinder is running right now, as heard; when it started (elapsedRealtime). */
    var grinding by mutableStateOf(false)
        private set
    var grindStartedAt by mutableStateOf(0L)
        private set
    /** When the row began to say so, a second or two after the start: its seconds run up from 0 ([runUp]). */
    var grindShownAt = 0L
        private set
    /** Counts up each time a full grind (≥ [GrindDetector.MIN_GRIND_S]) is heard ending: the step moves on. */
    var grindsHeard by mutableStateOf(0)
        private set
    /** Seconds of the last grind heard. */
    var lastGrindS by mutableStateOf<Double?>(null)
        private set

    /** Grind step open: listen for the grinder (opt-in debug WAV saving; respects Settings audio toggles). */
    fun startGrindEar() {
        grinding = false
        grindHeard = false
        grindShow?.cancel()
        val s = settings.value
        if (!AppPrefs.audioGrindOn(s) && !AppPrefs.audioBeepOn(s)) { grindListening = false; return }
        grindProbe.start(keep = AppPrefs.audioProbeSaveOn(s))
        grindListening = grindProbe.listening
    }

    fun stopGrindEar() {
        grindProbe.stop()
        grindDetector = null
        grindListening = false
        grindHeard = false
        grindShow?.cancel()
        grinding = false
    }

    /** The owner tapped on to the next step: ground truth for tuning. */
    fun markGrindNext() = grindProbe.mark("next")

    /** How loud the treble is over the room, 0..1, for the step's meter. */
    fun grindLevel(): Float = ((grindDetector?.overFloor ?: 0.0) / 30.0).coerceIn(0.0, 1.0).toFloat()

    /** The detector's on-edge, before "Macino…" shows: a run shorter than [GRIND_SHOW_MS] stays off screen. */
    private var grindHeard = false
    private var grindShow: Job? = null

    private fun onGrind(on: Boolean, at: Long) {
        if (on) {
            grindHeard = true
            grindStartedAt = at
            grindShow?.cancel()
            // A start the detector took two seconds over has already lasted longer than a phantom.
            val wait = if (SystemClock.elapsedRealtime() - at >= GRIND_SHOW_MS) 0 else GRIND_SHOW_MS
            grindShow = viewModelScope.launch { delay(wait); if (grindHeard) { grindShownAt = SystemClock.elapsedRealtime(); grinding = true } }
            return
        }
        grindShow?.cancel()
        if (!grindHeard) return
        grindHeard = false
        grinding = false
        val s = (at - grindStartedAt) / 1000.0
        if (s >= GrindDetector.MIN_GRIND_S && at - grindEndedAt > SAME_END_MS) {
            grindEndedAt = at
            lastGrindS = s
            grindsHeard++
        }
    }

    /**
     * The grinder beeps as the dose ends, but also when START GRIND is pressed (owner, 2026-12-16: the step jumped to
     * Tamp as grinding began). With the grinder ear on, a beep only counts once the grinder has been heard running for
     * [BEEP_MIN_RUN_MS]; with the beep alone it still moves the step on.
     */
    private fun onGrindBeep() {
        val now = SystemClock.elapsedRealtime()
        if (now - grindEndedAt <= SAME_END_MS) return
        if (AppPrefs.audioGrindOn(settings.value) && (!grindHeard || now - grindStartedAt < BEEP_MIN_RUN_MS)) {
            grindProbe.mark("beep_early")
            return
        }
        grindEndedAt = now
        if (grindHeard) lastGrindS = (now - grindStartedAt) / 1000.0
        grindHeard = false
        grindShow?.cancel()
        grinding = false
        grindProbe.mark("beep")
        grindsHeard++
    }

    /* ----- the frother's ear (recipes and froth guides, the START FROTH step) ----- */

    private var frothDetector: BeepDetector? = null
    private val frothBeeps = ArrayDeque<Long>()
    private val frothProbe = PumpProbe(
        File(app.filesDir, "audio"), prefix = "froth", keepMark = "next", event = "beep", motion = { p -> MotionLog(app, p::vibrationMark) { currentProfile().mainsHz } },
        detector = { cb -> BeepDetector { a, b -> cb(true, a); cb(false, b) }.also { frothDetector = it } },
    ) { on, at -> if (on) viewModelScope.launch { onFrothBeep(at) } }

    var frothListening by mutableStateOf(false)
        private set

    /** Frothing now, as heard from its start beep; when it started (elapsedRealtime). */
    var frothing by mutableStateOf(false)
        private set
    var frothStartedAt by mutableStateOf(0L)
        private set

    /** Counts up each time the frother's three end beeps are heard: the step moves on. */
    var frothsDone by mutableStateOf(0)
        private set

    fun startFrothEar() {
        frothing = false
        frothBeeps.clear()
        val s = settings.value
        if (!AppPrefs.audioBeepOn(s)) { frothListening = false; return }
        frothProbe.start(keep = AppPrefs.audioProbeSaveOn(s))
        frothListening = frothProbe.listening
    }

    fun stopFrothEar() {
        frothProbe.stop()
        frothDetector = null
        frothListening = false
        frothing = false
    }

    fun markFrothNext() = frothProbe.mark("next")

    fun frothLevel(): Float = ((frothDetector?.overFloor ?: 0.0) / 40.0).coerceIn(0.0, 1.0).toFloat()

    /**
     * One beep starts the frother, three about a second apart end it (owner's recording, 2026-12-12). The start
     * beep can be missed (it was, in both recordings): the end's three still finish the step.
     */
    private fun onFrothBeep(at: Long) {
        frothBeeps.addLast(at)
        while (frothBeeps.isNotEmpty() && at - frothBeeps.first() > FROTH_END_WINDOW_MS) frothBeeps.removeFirst()
        if (frothBeeps.size >= BeepDetector.FROTH_END_BEEPS) {
            frothBeeps.clear()
            frothing = false
            frothsDone++
        } else if (!frothing) {
            frothing = true
            frothStartedAt = at
        }
    }

    /* ----- the microphone timer ----- */

    private var pumpDetector: PumpDetector? = null
    private val probe = PumpProbe(
        File(app.filesDir, "audio"),
        motion = { p -> MotionLog(app, p::vibrationMark) { currentProfile().mainsHz } },
        detector = { cb ->
            PumpDetector(mainsHz = currentProfile().mainsHz, onChange = cb).also { pumpDetector = it }
        },
        tags = { recordingTags() + ("drink" to (setup?.drink?.id ?: "")) },
    ) { on, at -> viewModelScope.launch { onPump(on, at) } }

    /** How loud the pump's AC mains hum is over the room, 0..1, for the listening row's meter. */
    fun pumpLevel(): Float = ((pumpDetector?.overFloor ?: 0.0) / 40.0).coerceIn(0.0, 1.0).toFloat()

    /**
     * Who holds the microphone: the brew guide's last step ("brew") and the timer screen ("timer").
     * The guide hands it to the timer when the pump starts, so it stays open across the switch.
     */
    private val probeHolders = mutableSetOf<String>()

    /** Listen for the pump (debug audio saved only when explicitly opted in). */
    fun startProbe(holder: String = "timer") {
        val s = settings.value
        if (!AppPrefs.audioPumpOn(s)) { pumpListening = false; return }
        probeHolders += holder
        probe.start(keep = AppPrefs.audioProbeSaveOn(s))
        pumpListening = probe.listening
    }
    fun stopProbe(holder: String = "timer") {
        probeHolders -= holder
        // With nobody listening the silence means nothing.
        if (probeHolders.isEmpty()) { probe.stop(); pumpOn = false; pumpListening = false; quiet?.cancel() }
    }
    /** The microphone is open for the pump (false: no permission or no recorder). */
    var pumpListening by mutableStateOf(false)
        private set

    /** The pump is running right now (as heard). */
    var pumpOn by mutableStateOf(false)
        private set
    /** The shot was started by the microphone, not a tap. */
    var heard by mutableStateOf(false)
        private set
    /** Seconds from the start to the main pump run, once heard. */
    var mainStartS by mutableStateOf<Double?>(null)
        private set
    private var runStartedAt = 0L
    private var runEndedAt = 0L
    /** Short pump runs (pre-infusion pulses) heard in this shot. */
    private var pulses = 0
    /** Cold-pressed only: ends the shot once the pump has been silent for [coldQuietMs]. */
    private var quiet: Job? = null
    /** An americano's hot water has been poured; the next pump start is the espresso and restarts the clock. */
    private var waterDone = false
    /** An americano heard from its start whose espresso has not begun yet: the pump is pouring (or about to pour) the water. */
    var americanoWater by mutableStateOf(false)
        private set

    /**
     * Pump on/off from the microphone. The machine pumps ~1.3 s, pauses ~9 s, then runs the main
     * extraction; a run of [MAIN_MIN_MS] or more that stops ends the shot. An americano pours its water
     * first: that run is skipped and the espresso after it is timed from its own first pulse ([pumpRun]).
     * Cold-pressed comes in bursts: the shot ends where the last one did, once no other has followed.
     */
    internal fun onPump(on: Boolean, at: Long) {
        pumpOn = on
        if (on) {
            quiet?.cancel()
            if (phase == TimerPhase.READY) {
                startShot(at)
                heard = true
                americanoWater = setup?.drink?.kind == DrinkKind.AMERICANO
            }
            if (phase == TimerPhase.RUNNING && waterDone && americanoWater) {
                // The water is in; the espresso starts now and is timed like any shot.
                startedAt = at
                elapsedS = 0.0
                firstDripS = null
                americanoWater = false
                probe.mark("espresso")
            }
            if (phase == TimerPhase.RUNNING) {
                // The run after the pre-infusion pause is the main extraction.
                val start = runStart(at - runEndedAt, pulses, mainStartS != null, heard, setup?.drink?.kind == DrinkKind.COLD_PRESSED)
                if (start == RunStart.AGAIN) {
                    startedAt = at
                    elapsedS = 0.0
                    firstDripS = null
                    mainStartS = null
                    pulses = 0
                    probe.mark("again")
                }
                runStartedAt = maxOf(at, startedAt)
                if (start == RunStart.MAIN) mainStartS = (runStartedAt - startedAt) / 1000.0
            }
            return
        }
        if (phase != TimerPhase.RUNNING || runStartedAt == 0L) return
        runEndedAt = at
        val americano = setup?.drink?.kind == DrinkKind.AMERICANO
        when (pumpRun(at - runStartedAt, pulses, americano, waterDone, setup?.drink?.kind == DrinkKind.COLD_PRESSED)) {
            PumpRun.MAIN -> {
                if (mainStartS == null) mainStartS = (runStartedAt - startedAt) / 1000.0
                stopShot(at)
            }
            PumpRun.WATER -> {
                waterDone = true
                runStartedAt = 0L
            }
            PumpRun.PULSE -> {
                pulses++
                runStartedAt = 0L
            }
            PumpRun.BURST -> {
                pulses++
                runStartedAt = 0L
                quiet?.cancel()
                quiet = viewModelScope.launch { delay(coldQuietMs(at - startedAt)); stopShot(at) }
            }
        }
    }

    /* ----- brew setup ----- */

    var setup by mutableStateOf<BrewSetup?>(null)
        private set

    /** Set by the recipe screen before it opens the brew guide, so the shot is logged for the recipe. */
    var recipeFor by mutableStateOf<Drink?>(null)

    /** Set when the timer sends the owner back to the recipe: it reopens on the step after the espresso. */
    var recipeBack by mutableStateOf<String?>(null)

    fun startTimerFor(s: BrewSetup) {
        val r = recipeFor
        setup = if (r != null && s.recipe == null) BrewSetup(s.drink, s.grindUsed, s.grindRec, s.strength, s.brewTemp, r) else s
        resetTimer()
        usualYieldG = Coach.usualYield(shots.value, s.drink.id, s.strength.dots)
        // The seconds this cup should take: the flow band (personal, else the references) over the usual cup, else
        // the balanced shots' seconds, else null (the community window).
        timeBand = Coach.expectedSeconds(shots.value, activeBean.value?.id, s.drink.id, usualYieldG)
        timeBandPersonal = Coach.flowBand(shots.value, activeBean.value?.id, s.drink.id) != null ||
            (usualYieldG == null && Coach.timeBand(shots.value, activeBean.value?.id, s.drink.id) != null)
        // Start the stepper where the scale usually lands, so weighing takes a tap or two.
        yieldMl = usualYieldG?.let { Math.round(it * 2) / 2.0 } ?: s.targetMl ?: 0.0
        // The dose starts at the last one weighed for this drink, else the machine's nominal dose.
        doseG = shots.value.filter { it.drinkId == s.drink.id && it.doseG != null }.maxByOrNull { it.atMillis }?.doseG ?: s.drink.doseG ?: 0.0
        doseFor(s.drink)?.let { doseG = it }
    }

    /** Main-run range of the owner's balanced shots of this coffee and drink; null until there are two. */
    var timeBand by mutableStateOf<ClosedFloatingPointRange<Double>?>(null)
        private set
    /** Whether [timeBand] comes from the owner's own balanced shots (else the references for the usual cup). */
    var timeBandPersonal by mutableStateOf(false)
        private set

    /** Coffee weighed in the basket for the shot being timed (grams); counts only once [doseTouched]. */
    var doseG by mutableStateOf(0.0)
        private set
    var doseTouched by mutableStateOf(false)
        private set

    fun nudgeDose(delta: Double) = enterDose(doseG + delta)

    /** The dose as typed on the keypad. */
    fun enterDose(grams: Double) {
        doseG = (Math.round(grams * 10) / 10.0).coerceAtLeast(0.0)
        touchDose()
    }

    /** "Ho pesato anche la dose": the value shown counts as weighed. */
    fun touchDose() {
        doseTouched = true
        val id = shotId ?: return
        val d = doseG
        viewModelScope.launch { dao.setDose(id, d) }
    }

    /** The machine was on another intensity than the app logged: correct the shot (its coach reading follows). */
    fun setShotStrength(id: Long, dots: Int) {
        viewModelScope.launch { dao.setStrength(id, dots) }
    }

    /** What this machine usually pours for the drink being timed (grams), null until a few shots are weighed. */
    var usualYieldG by mutableStateOf<Double?>(null)
        private set

    /* ----- manual shot timer ----- */

    var phase by mutableStateOf(TimerPhase.READY)
        private set
    var elapsedS by mutableStateOf(0.0)
        private set
    var firstDripS by mutableStateOf<Double?>(null)
        private set
    var yieldMl by mutableStateOf(0.0)
        private set

    private var startedAt = 0L
    private var ticker: Job? = null
    /** Id of the shot just saved by the timer (for the coach). */
    var shotId by mutableStateOf<Long?>(null)
        private set
    /** The cup was weighed ("L'ho pesata", the arrows or the keypad): the card stays open and the shot keeps the value. */
    var yieldTouched by mutableStateOf(false)
        private set

    private fun now() = (SystemClock.elapsedRealtime() - startedAt) / 1000.0

    fun startShot(at: Long = SystemClock.elapsedRealtime()) {
        resetTimer()
        scale.shotStarted()
        startedAt = at
        // A pump already running when Avvia is tapped counts from now.
        runStartedAt = if (pumpOn) at else 0L
        phase = TimerPhase.RUNNING
        probe.mark("start")
        chime(Chime.SHOT_START)
        ticker = viewModelScope.launch {
            while (true) {
                elapsedS = now()
                // To the next tenth, not "a tenth from now": else the count skips one every second or so.
                delay(100 - (SystemClock.elapsedRealtime() - startedAt).mod(100L))
            }
        }
    }

    fun markFirstDrip() {
        if (phase == TimerPhase.RUNNING && firstDripS == null) { firstDripS = now(); probe.mark("drip") }
    }

    fun stopShot(at: Long = SystemClock.elapsedRealtime()) {
        if (phase != TimerPhase.RUNNING) return
        ticker?.cancel()
        quiet?.cancel()
        elapsedS = (at - startedAt) / 1000.0
        // Stopped by hand during a long pump run: that run was the main extraction.
        if (mainStartS == null && !americanoWater && pumpOn && runStartedAt > 0 && at - runStartedAt >= MAIN_MIN_MS) mainStartS = (runStartedAt - startedAt) / 1000.0
        probe.mark("stop")
        phase = TimerPhase.DONE
        scale.shotStopped()
        pendingDose = null
        chime(Chime.SHOT_END)
        val s = setup ?: return
        val shot = ShotEntity(
            atMillis = System.currentTimeMillis(),
            drinkId = s.drink.id,
            beanId = activeBean.value?.id,
            grindUsed = s.grindUsed,
            grindRec = s.grindRec,
            strengthDots = s.strength.dots,
            brewTemp = s.brewTemp?.name,
            seconds = elapsedS,
            firstDripSeconds = firstDripS,
            yieldMl = if (yieldTouched) yieldMl else null,
            doseG = if (doseTouched) doseG else null,
            recipeId = s.recipe?.id,
            mainStartS = mainStartS?.takeIf { it < elapsedS },
            grindMax = currentProfile().grindMax,
        )
        viewModelScope.launch {
            val id = dao.insertShot(shot)
            shotId = id
            // The before-brew puck photo was taken before this shot existed.
            dao.attachPucks(id, shot.atMillis - 30 * 60_000L)
        }
    }

    fun resetTimer() {
        ticker?.cancel()
        quiet?.cancel()
        if (phase == TimerPhase.DONE) scale.newShot()
        yieldWeighed = false
        phase = TimerPhase.READY
        elapsedS = 0.0
        firstDripS = null
        shotId = null
        heard = false
        mainStartS = null
        runStartedAt = 0L
        pulses = 0
        waterDone = false
        americanoWater = false
        yieldTouched = false
        val weighed = doseFor(setup?.drink)
        doseTouched = weighed != null
        if (weighed != null) doseG = weighed
    }

    fun nudgeYield(delta: Double) = enterYield(yieldMl + delta)

    /** The yield as typed on the keypad. */
    fun enterYield(grams: Double) {
        yieldMl = (Math.round(grams * 10) / 10.0).coerceAtLeast(0.0)
        touchYield()
    }

    /** "L'ho pesata": the value shown counts as weighed even if it needs no nudge. */
    fun touchYield() {
        yieldTouched = true
        val id = shotId ?: return
        val y = yieldMl
        viewModelScope.launch { dao.setYield(id, y) }
    }
}
