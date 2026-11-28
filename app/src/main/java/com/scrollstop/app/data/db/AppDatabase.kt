package com.scrollstop.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [BlockedAppEntity::class, FocusStatsEntity::class, AppSettingsEntity::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun blockedAppDao(): BlockedAppDao
}
