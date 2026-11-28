package com.scrollstop.app.util

import com.scrollstop.app.data.db.BlockedAppDao
import com.scrollstop.app.data.db.FocusStatsEntity

object FocusStatsHelper {

    /**
     * Records an intervention (either auto-ejecting Shorts/Reels or choosing to close an app)
     * and keeps the daily streak accurate across calendar days.
     */
    suspend fun recordIntervention(dao: BlockedAppDao, estimatedMinutesSaved: Int = 3) {
        val today = UsageStatsHelper.todayDateKey()
        val yesterday = UsageStatsHelper.yesterdayDateKey()

        val existingToday = dao.getStatsForDate(today)
        if (existingToday != null) {
            dao.insertOrUpdateStats(
                existingToday.copy(
                    totalTimeSavedMinutes = existingToday.totalTimeSavedMinutes + estimatedMinutesSaved,
                    doomscrollInterventions = existingToday.doomscrollInterventions + 1
                )
            )
            return
        }

        val lastStats = dao.getMostRecentStats()
        val newStreak = when {
            lastStats == null -> 1
            lastStats.date == yesterday -> lastStats.currentStreakDays + 1
            lastStats.date == today -> lastStats.currentStreakDays
            else -> 1
        }

        dao.insertOrUpdateStats(
            FocusStatsEntity(
                date = today,
                totalTimeSavedMinutes = estimatedMinutesSaved,
                doomscrollInterventions = 1,
                currentStreakDays = newStreak
            )
        )
    }

    /**
     * Ensures today's stats row exists so the dashboard always displays an accurate streak.
     */
    suspend fun ensureTodayStats(dao: BlockedAppDao) {
        val today = UsageStatsHelper.todayDateKey()
        if (dao.getStatsForDate(today) != null) return

        val yesterday = UsageStatsHelper.yesterdayDateKey()
        val lastStats = dao.getMostRecentStats()
        val carryOverStreak = when {
            lastStats == null -> 0
            lastStats.date == yesterday -> lastStats.currentStreakDays
            else -> 0
        }

        dao.insertOrUpdateStats(
            FocusStatsEntity(
                date = today,
                totalTimeSavedMinutes = 0,
                doomscrollInterventions = 0,
                currentStreakDays = carryOverStreak
            )
        )
    }
}
