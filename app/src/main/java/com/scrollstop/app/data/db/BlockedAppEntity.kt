package com.scrollstop.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blocked_apps")
data class BlockedAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isBlocked: Boolean = true,
    val blockShortsOnly: Boolean = false,
    val dailyLimitMinutes: Int = 15,
    val frictionDelaySeconds: Int = 10,
    val graceUntilEpochMs: Long = 0L
)

@Entity(tableName = "focus_stats")
data class FocusStatsEntity(
    @PrimaryKey val date: String, // YYYY-MM-DD
    val totalTimeSavedMinutes: Int = 0,
    val doomscrollInterventions: Int = 0,
    val currentStreakDays: Int = 1
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val strictModeEnabled: Boolean = false,
    val gracePeriodSeconds: Int = 120
)
