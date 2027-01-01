package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "saved_locations")
data class SavedLocationEntity(
    @PrimaryKey val id: String,
    val name: String,
    val region: String,
    val country: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double,
    val timezone: String,
    val isFromGps: Boolean,
    val isPrimary: Boolean,
    val addedAtEpochMs: Long
)

@Entity(tableName = "weather_snapshots")
data class WeatherSnapshotEntity(
    @PrimaryKey val locationKey: String,
    val locationId: String,
    val payloadJson: String,
    val fetchedAtEpochMs: Long,
    val currentTempC: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val rainProbNext6h: Int
)

@Entity(tableName = "official_alerts")
data class OfficialAlertEntity(
    @PrimaryKey val locationKey: String,
    val status: String,
    val payloadJson: String,
    val fetchedAtEpochMs: Long
)

@Entity(
    tableName = "weather_observations",
    indices = [Index(value = ["locationKey", "observedAtEpochMs"])]
)
data class WeatherObservationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val locationKey: String,
    val observedAtEpochMs: Long,
    val validHourKey: String,
    val temperatureC: Double,
    val windSpeedKmh: Double,
    val precipitationMm: Double,
    val weatherCode: Int,
    val humidityPercent: Int,
    val pressureHpa: Double,
    val sourceName: String
)

@Entity(
    tableName = "forecast_archive",
    indices = [Index(value = ["locationKey", "validHourKey", "modelName"])]
)
data class ForecastArchiveEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val locationKey: String,
    val modelName: String,
    val generatedAtEpochMs: Long,
    val validHourKey: String,
    val horizonHours: Int,
    val tempC: Double,
    val windSpeedKmh: Double,
    val rainProbPercent: Int,
    val rainMm: Double,
    val verified: Boolean = false
)

@Entity(
    tableName = "forecast_verification",
    indices = [Index(value = ["locationKey", "modelName"])]
)
data class ForecastVerificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val locationKey: String,
    val modelName: String,
    val validHourKey: String,
    val horizonHours: Int,
    val verifiedAtEpochMs: Long,
    val tempAbsErrorC: Double,
    val windAbsErrorKmh: Double,
    val rainProbPredicted: Double,
    val rainOccurred: Boolean,
    val brierScore: Double
)

@Entity(
    tableName = "weather_diary_entries",
    indices = [Index(value = ["locationKey", "recordedAtEpochMs"])]
)
data class WeatherDiaryEntity(
    @PrimaryKey val id: String,
    val locationKey: String,
    val recordedAtEpochMs: Long,
    val category: String,
    val title: String,
    val detail: String,
    val isOfficial: Boolean
)

@Dao
interface AtmosDao {
    @Query("SELECT * FROM saved_locations ORDER BY isPrimary DESC, addedAtEpochMs ASC")
    fun observeSavedLocations(): Flow<List<SavedLocationEntity>>

    @Query("SELECT * FROM saved_locations ORDER BY isPrimary DESC, addedAtEpochMs ASC")
    suspend fun getSavedLocations(): List<SavedLocationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocation(entity: SavedLocationEntity)

    @Query("UPDATE saved_locations SET isPrimary = CASE WHEN id = :locationId THEN 1 ELSE 0 END")
    suspend fun setPrimaryLocation(locationId: String)

    @Query("DELETE FROM saved_locations WHERE id = :locationId")
    suspend fun deleteLocationById(locationId: String)

    @Query("SELECT * FROM weather_snapshots WHERE locationKey = :key LIMIT 1")
    suspend fun getSnapshot(key: String): WeatherSnapshotEntity?

    @Query("SELECT * FROM weather_snapshots")
    fun observeAllSnapshots(): Flow<List<WeatherSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSnapshot(entity: WeatherSnapshotEntity)

    @Query("DELETE FROM weather_snapshots")
    suspend fun clearSnapshots()

    @Query("SELECT * FROM official_alerts WHERE locationKey = :key LIMIT 1")
    suspend fun getOfficialAlerts(key: String): OfficialAlertEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOfficialAlerts(entity: OfficialAlertEntity)

    @Query("DELETE FROM official_alerts")
    suspend fun clearOfficialAlerts()

    @Query("DELETE FROM weather_snapshots WHERE locationId = :locationId")
    suspend fun deleteSnapshotsByLocationId(locationId: String)

    @Query("DELETE FROM weather_snapshots WHERE locationId NOT IN (SELECT id FROM saved_locations)")
    suspend fun deleteOrphanSnapshots()

    @Query("DELETE FROM official_alerts WHERE locationKey NOT IN (SELECT locationKey FROM weather_snapshots)")
    suspend fun deleteOrphanOfficialAlerts()

    // ── Weather Memory, Verification & Diary (v2) ──────────────────────

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertObservation(entity: WeatherObservationEntity)

    @Query("SELECT * FROM weather_observations WHERE locationKey = :key ORDER BY observedAtEpochMs DESC LIMIT :limit")
    suspend fun getRecentObservations(key: String, limit: Int = 48): List<WeatherObservationEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertForecastArchive(entries: List<ForecastArchiveEntity>)

    @Query("SELECT * FROM forecast_archive WHERE locationKey = :key AND validHourKey = :validHourKey AND verified = 0")
    suspend fun getUnverifiedForecastsForHour(key: String, validHourKey: String): List<ForecastArchiveEntity>

    @Query("UPDATE forecast_archive SET verified = 1 WHERE id IN (:ids)")
    suspend fun markForecastsVerified(ids: List<Long>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVerifications(entries: List<ForecastVerificationEntity>)

    @Query("SELECT * FROM forecast_verification WHERE locationKey = :key ORDER BY verifiedAtEpochMs DESC LIMIT 200")
    suspend fun getVerificationsForLocation(key: String): List<ForecastVerificationEntity>

    @Query("SELECT COUNT(*) FROM weather_observations")
    suspend fun countObservations(): Int

    @Query("SELECT COUNT(*) FROM forecast_archive")
    suspend fun countForecastArchive(): Int

    @Query("SELECT COUNT(*) FROM forecast_verification")
    suspend fun countVerifications(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDiaryEntry(entry: WeatherDiaryEntity)

    @Query("SELECT * FROM weather_diary_entries WHERE locationKey = :key ORDER BY recordedAtEpochMs DESC LIMIT :limit")
    fun observeDiaryEntries(key: String, limit: Int = 30): Flow<List<WeatherDiaryEntity>>

    @Query("DELETE FROM weather_observations WHERE observedAtEpochMs < :cutoffMs")
    suspend fun pruneObservationsBefore(cutoffMs: Long)

    @Query("DELETE FROM forecast_archive WHERE generatedAtEpochMs < :cutoffMs")
    suspend fun pruneForecastArchiveBefore(cutoffMs: Long)

    @Query("DELETE FROM weather_diary_entries WHERE recordedAtEpochMs < :cutoffMs")
    suspend fun pruneDiaryBefore(cutoffMs: Long)

    @Query("DELETE FROM forecast_verification WHERE verifiedAtEpochMs < :cutoffMs")
    suspend fun pruneVerificationsBefore(cutoffMs: Long)
}

/**
 * Explicit non-destructive migration registry so upgrades preserve saved cities and cache.
 * Never add fallbackToDestructiveMigration here.
 */
object AtmosMigrations {
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `weather_observations` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `locationKey` TEXT NOT NULL,
                    `observedAtEpochMs` INTEGER NOT NULL,
                    `validHourKey` TEXT NOT NULL,
                    `temperatureC` REAL NOT NULL,
                    `windSpeedKmh` REAL NOT NULL,
                    `precipitationMm` REAL NOT NULL,
                    `weatherCode` INTEGER NOT NULL,
                    `humidityPercent` INTEGER NOT NULL,
                    `pressureHpa` REAL NOT NULL,
                    `sourceName` TEXT NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_weather_observations_locationKey_observedAtEpochMs` ON `weather_observations` (`locationKey`, `observedAtEpochMs`)"
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `forecast_archive` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `locationKey` TEXT NOT NULL,
                    `modelName` TEXT NOT NULL,
                    `generatedAtEpochMs` INTEGER NOT NULL,
                    `validHourKey` TEXT NOT NULL,
                    `horizonHours` INTEGER NOT NULL,
                    `tempC` REAL NOT NULL,
                    `windSpeedKmh` REAL NOT NULL,
                    `rainProbPercent` INTEGER NOT NULL,
                    `rainMm` REAL NOT NULL,
                    `verified` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_forecast_archive_locationKey_validHourKey_modelName` ON `forecast_archive` (`locationKey`, `validHourKey`, `modelName`)"
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `forecast_verification` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `locationKey` TEXT NOT NULL,
                    `modelName` TEXT NOT NULL,
                    `validHourKey` TEXT NOT NULL,
                    `horizonHours` INTEGER NOT NULL,
                    `verifiedAtEpochMs` INTEGER NOT NULL,
                    `tempAbsErrorC` REAL NOT NULL,
                    `windAbsErrorKmh` REAL NOT NULL,
                    `rainProbPredicted` REAL NOT NULL,
                    `rainOccurred` INTEGER NOT NULL,
                    `brierScore` REAL NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_forecast_verification_locationKey_modelName` ON `forecast_verification` (`locationKey`, `modelName`)"
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `weather_diary_entries` (
                    `id` TEXT NOT NULL,
                    `locationKey` TEXT NOT NULL,
                    `recordedAtEpochMs` INTEGER NOT NULL,
                    `category` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `detail` TEXT NOT NULL,
                    `isOfficial` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_weather_diary_entries_locationKey_recordedAtEpochMs` ON `weather_diary_entries` (`locationKey`, `recordedAtEpochMs`)"
            )
        }
    }

    val ALL: Array<Migration> = arrayOf(MIGRATION_1_2)
}

@Database(
    entities = [
        SavedLocationEntity::class,
        WeatherSnapshotEntity::class,
        OfficialAlertEntity::class,
        WeatherObservationEntity::class,
        ForecastArchiveEntity::class,
        ForecastVerificationEntity::class,
        WeatherDiaryEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AtmosDatabase : RoomDatabase() {
    abstract fun atmosDao(): AtmosDao

    companion object {
        @Volatile
        private var instance: AtmosDatabase? = null

        fun getInstance(context: Context): AtmosDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AtmosDatabase::class.java,
                    "atmos_weather_cache.db"
                )
                    .addMigrations(*AtmosMigrations.ALL)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
