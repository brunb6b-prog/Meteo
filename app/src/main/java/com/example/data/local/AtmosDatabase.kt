package com.example.data.local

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
}

/**
 * Explicit migration registry so future database upgrades preserve the user's saved cities.
 * Never add fallbackToDestructiveMigration here.
 */
object AtmosMigrations {
    val ALL: Array<androidx.room.migration.Migration> = emptyArray()
}

@Database(
    entities = [
        SavedLocationEntity::class,
        WeatherSnapshotEntity::class,
        OfficialAlertEntity::class
    ],
    version = 1,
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
