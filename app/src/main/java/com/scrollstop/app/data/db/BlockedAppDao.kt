package com.scrollstop.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockedAppDao {

    @Query("SELECT * FROM blocked_apps ORDER BY appName ASC")
    fun getAllTrackedAppsFlow(): Flow<List<BlockedAppEntity>>

    @Query("SELECT * FROM blocked_apps")
    suspend fun getAllTrackedApps(): List<BlockedAppEntity>

    @Query("SELECT * FROM blocked_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getBlockedApp(packageName: String): BlockedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(app: BlockedAppEntity)

    @Update
    suspend fun update(app: BlockedAppEntity)

    @Delete
    suspend fun delete(app: BlockedAppEntity)

    @Query("UPDATE blocked_apps SET graceUntilEpochMs = :graceUntilMs WHERE packageName = :packageName")
    suspend fun setGraceUntil(packageName: String, graceUntilMs: Long)

    // Focus & Streak Stats
    @Query("SELECT * FROM focus_stats WHERE date = :date LIMIT 1")
    fun getStatsForDateFlow(date: String): Flow<FocusStatsEntity?>

    @Query("SELECT * FROM focus_stats WHERE date = :date LIMIT 1")
    suspend fun getStatsForDate(date: String): FocusStatsEntity?

    @Query("SELECT * FROM focus_stats ORDER BY date DESC LIMIT 1")
    suspend fun getMostRecentStats(): FocusStatsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateStats(stats: FocusStatsEntity)

    // Global App Settings (Strict Mode, Grace Period)
    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    fun getSettingsFlow(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateSettings(settings: AppSettingsEntity)
}
