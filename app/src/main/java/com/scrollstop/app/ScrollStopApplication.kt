package com.scrollstop.app

import android.app.Application
import androidx.room.Room
import com.scrollstop.app.data.db.AppDatabase

class ScrollStopApplication : Application() {

    lateinit var database: AppDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        database = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "scrollstop_db"
        ).fallbackToDestructiveMigration().build()
    }

    companion object {
        lateinit var instance: ScrollStopApplication
            private set
    }
}
