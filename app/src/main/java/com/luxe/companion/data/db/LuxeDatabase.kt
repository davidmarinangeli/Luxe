package com.luxe.companion.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

@Entity(tableName = "bean")
data class BeanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val roastEpochDay: Long,
    val active: Boolean,
) {
    /** Supermarket bags often print only a best-before date; -1 marks "roast date not given". */
    val roastKnown: Boolean get() = roastEpochDay >= 0

    companion object {
        const val ROAST_UNKNOWN = -1L
    }
}

@Entity(tableName = "shot")
data class ShotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val atMillis: Long,
    val drinkId: String,
    val beanId: Long?,
    val grindUsed: Int,
    val grindRec: Int?,
    val strengthDots: Int,
    val brewTemp: String?,
    val seconds: Double,
    val firstDripSeconds: Double?,
    val yieldMl: Double?,
    val taste: String? = null,
    val notes: String? = null,
    /** Set when the shot was pulled for a recipe (flat white, ...): drinkId stays the espresso. */
    val recipeId: String? = null,
    /**
     * Seconds from the start of the shot to the start of the main pump run, heard by the microphone.
     * The ES601EU pumps ~1.3 s, pauses ~9 s (pre-infusion), then runs the main extraction; the main
     * run is [seconds] minus this. Null when the pump was not heard (tapped by hand).
     */
    val mainStartS: Double? = null,
    /** Coffee in the basket, weighed after grinding (tare the empty portafilter). Null when not weighed. */
    val doseG: Double? = null,
    /** Grinder scale max when this shot was pulled (25 on full-size, 60 on Mini; null = legacy 25). */
    val grindMax: Int? = null,
) {
    /** Effective grind scale max (legacy rows without [grindMax] were pulled on a 1..25 grinder). */
    val scale: Int get() = grindMax ?: com.luxe.companion.data.machine.MachineFacts.GRIND_COARSEST
}

/**
 * A puck photo from the owner's Pixel (uploaded through the QR page). The before-brew photo is
 * taken before the shot exists, so [shotId] is filled in when the timer saves the shot.
 */
@Entity(tableName = "puck")
data class PuckEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val atMillis: Long,
    val shotId: Long?,
    /** "before" or "after". */
    val stage: String,
    /** Absolute path of the JPEG in the app's files dir. */
    val path: String,
    /** Short verdict headline, null until analysed. */
    val verdict: String? = null,
    /** Check lines, one per line, "+" for ok and "!" for a warning as the first character. */
    val checks: String? = null,
    /** "device" (our basic checks only) or "gemini". */
    val source: String? = null,
    /** Gemini's class of the puck ([com.luxe.companion.data.PuckIssue] key), null if not classified. */
    val issue: String? = null,
)

/**
 * The photo on disk. A database copied from another install keeps that install's paths, so
 * fall back to the same file name in this app's pucks folder.
 */
fun PuckEntity.file(filesDir: java.io.File): java.io.File =
    java.io.File(path).takeIf { it.exists() } ?: java.io.File(java.io.File(filesDir, "pucks"), java.io.File(path).name)

/** Small key/value store: theme, _h06 mirror, last grind and strength per drink. */
@Entity(tableName = "setting")
data class SettingEntity(@PrimaryKey val name: String, val value: String)

@Dao
interface LuxeDao {
    @Query("SELECT * FROM setting")
    fun settings(): Flow<List<SettingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(setting: SettingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putAll(settings: List<SettingEntity>)

    @Query("DELETE FROM setting WHERE name = :name")
    suspend fun deleteSetting(name: String)

    @Query("SELECT * FROM bean WHERE active = 1 ORDER BY id DESC LIMIT 1")
    fun activeBean(): Flow<BeanEntity?>

    @Query("SELECT * FROM bean ORDER BY active DESC, id DESC")
    fun beans(): Flow<List<BeanEntity>>

    @Insert
    suspend fun insertBean(bean: BeanEntity): Long

    @Update
    suspend fun updateBean(bean: BeanEntity)

    /** Exactly one bean is in the hopper. */
    @Query("UPDATE bean SET active = (id = :id)")
    suspend fun activateBean(id: Long)

    @Query("DELETE FROM bean WHERE id = :id")
    suspend fun deleteBean(id: Long)

    @Insert
    suspend fun insertShot(shot: ShotEntity): Long

    @Query("UPDATE shot SET yieldMl = :yieldMl WHERE id = :id")
    suspend fun setYield(id: Long, yieldMl: Double)

    @Query("UPDATE shot SET doseG = :doseG WHERE id = :id")
    suspend fun setDose(id: Long, doseG: Double?)

    @Query("UPDATE shot SET strengthDots = :dots WHERE id = :id")
    suspend fun setStrength(id: Long, dots: Int)

    @Query("UPDATE shot SET taste = :taste WHERE id = :id")
    suspend fun setTaste(id: Long, taste: String?)

    @Query("DELETE FROM shot WHERE id = :id")
    suspend fun deleteShot(id: Long)

    @Query("SELECT drinkId FROM shot GROUP BY drinkId ORDER BY COUNT(*) DESC, MAX(atMillis) DESC LIMIT 1")
    fun usualDrinkId(): Flow<String?>

    @Insert
    suspend fun insertPuck(p: PuckEntity): Long

    @Update
    suspend fun updatePuck(p: PuckEntity)

    @Query("SELECT * FROM puck ORDER BY atMillis DESC")
    fun pucks(): Flow<List<PuckEntity>>

    /** Attach recent loose puck photos (taken before the shot was saved) to the new shot. */
    @Query("UPDATE puck SET shotId = :shotId WHERE shotId IS NULL AND atMillis >= :since")
    suspend fun attachPucks(shotId: Long, since: Long)

    @Query("SELECT * FROM shot ORDER BY atMillis DESC")
    fun shots(): Flow<List<ShotEntity>>

    /* ----- restoring a backup (data/Backup.kt) ----- */

    @Query("DELETE FROM bean")
    suspend fun clearBeans()

    @Query("DELETE FROM shot")
    suspend fun clearShots()

    @Query("DELETE FROM setting WHERE name LIKE :prefix || '%'")
    suspend fun clearSettings(prefix: String)

    @Insert
    suspend fun insertBeans(beans: List<BeanEntity>)

    @Insert
    suspend fun insertShots(shots: List<ShotEntity>)

    @Query("UPDATE puck SET shotId = :to WHERE shotId = :from")
    suspend fun movePucks(from: Long, to: Long)

    /**
     * The backup's coffees and shots in place of these, all or nothing. Settings the file does not have stay, except those
     * of one coffee or shot. A puck photo whose shot is gone must not land on another shot with its number: it gets [NO_SHOT].
     */
    @Transaction
    suspend fun restore(b: com.luxe.companion.data.Backup.Contents) {
        val kept = b.shots.associate { it.id to it.atMillis }
        shots().first().filter { kept[it.id] != it.atMillis }.forEach { movePucks(it.id, NO_SHOT) }
        clearBeans()
        clearShots()
        com.luxe.companion.data.Backup.SCOPED.forEach { clearSettings(it) }
        insertBeans(b.beans)
        insertShots(b.shots)
        putAll(b.settings)
    }

    companion object { const val NO_SHOT = -1L }
}

@Database(entities = [BeanEntity::class, ShotEntity::class, SettingEntity::class, PuckEntity::class], version = 7, exportSchema = false)
abstract class LuxeDatabase : RoomDatabase() {
    abstract fun dao(): LuxeDao

    companion object {
        /** v2: shots remember the recipe they were pulled for. */
        private val V1_V2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shot ADD COLUMN recipeId TEXT")
            }
        }

        /** v3: puck photos. */
        private val V2_V3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `puck` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `atMillis` INTEGER NOT NULL, " +
                        "`shotId` INTEGER, `stage` TEXT NOT NULL, `path` TEXT NOT NULL, `verdict` TEXT, `checks` TEXT, `source` TEXT)",
                )
            }
        }

        /** v4: when the main pump run began (microphone timer). */
        private val V3_V4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shot ADD COLUMN mainStartS REAL")
            }
        }

        /** v5: the class Gemini gives a puck (ok, channeling, uneven, wet, unclear). */
        private val V4_V5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE puck ADD COLUMN issue TEXT")
            }
        }

        private val V5_V6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shot ADD COLUMN doseG REAL")
            }
        }

        /** v7: grinder scale max per shot (25 full-size, 60 Mini; null = legacy 25). */
        internal val V6_V7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shot ADD COLUMN grindMax INTEGER")
            }
        }

        @Volatile
        private var instance: LuxeDatabase? = null

        fun get(context: Context): LuxeDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, LuxeDatabase::class.java, "luxe.db")
                .addMigrations(V1_V2, V2_V3, V3_V4, V4_V5, V5_V6, V6_V7)
                .build().also { instance = it }
        }
    }
}
