package com.scrollstop.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat
import com.scrollstop.app.ScrollStopApplication
import com.scrollstop.app.overlay.OverlayService
import com.scrollstop.app.util.FocusStatsHelper
import com.scrollstop.app.util.UsageStatsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class ScrollStopAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    @Volatile
    private var lastInterventionTime = 0L
    private val debounceMs = 1500L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val packageName = event.packageName?.toString() ?: return
        if (packageName == this.packageName) return

        val rootNode = rootInActiveWindow ?: return

        serviceScope.launch {
            val dao = ScrollStopApplication.instance.database.blockedAppDao()
            val settings = dao.getSettings()

            // 1. Strict Mode Anti-Bypass Shield
            if (settings?.strictModeEnabled == true && handleAntiBypass(packageName, rootNode)) {
                return@launch
            }

            val blockedApp = dao.getBlockedApp(packageName) ?: return@launch
            if (!blockedApp.isBlocked) return@launch

            // 2. Check Daily Time Limit via UsageStatsManager (if permission granted and limit > 0)
            if (blockedApp.dailyLimitMinutes > 0) {
                val usedMinutes = UsageStatsHelper.getTodayUsageMinutesMap(this@ScrollStopAccessibilityService)[packageName] ?: 0
                if (usedMinutes >= blockedApp.dailyLimitMinutes) {
                    triggerOverlayIfDebounced(
                        pkg = blockedApp.packageName,
                        name = blockedApp.appName,
                        waitSec = blockedApp.frictionDelaySeconds,
                        isShorts = false,
                        isLimitReached = true
                    )
                    return@launch
                }
            }

            // 3. In-App Shorts / Reels Specific Detection
            if (blockedApp.blockShortsOnly) {
                if (isShortFormVideoFeed(packageName, rootNode)) {
                    triggerShortsBlock(dao, blockedApp.packageName, blockedApp.appName)
                }
                return@launch
            }

            // 4. Whole-App Friction Delay (respects active grace window)
            if (System.currentTimeMillis() < blockedApp.graceUntilEpochMs) {
                return@launch
            }

            triggerOverlayIfDebounced(
                pkg = blockedApp.packageName,
                name = blockedApp.appName,
                waitSec = blockedApp.frictionDelaySeconds,
                isShorts = false,
                isLimitReached = false
            )
        }
    }

    /**
     * Inspects the accessibility node hierarchy for known short-form video feed containers.
     */
    private fun isShortFormVideoFeed(packageName: String, root: AccessibilityNodeInfo): Boolean {
        val candidateIds = when (packageName) {
            "com.google.android.youtube" -> listOf(
                "com.google.android.youtube:id/reel_recycler",
                "com.google.android.youtube:id/shorts_container",
                "com.google.android.youtube:id/reel_player_page_container"
            )
            "com.instagram.android" -> listOf(
                "com.instagram.android:id/clips_video_container",
                "com.instagram.android:id/clips_viewer_view_pager"
            )
            "com.zhiliaoapp.musically", "com.ss.android.ugc.trill" -> return true
            else -> emptyList()
        }

        return candidateIds.any { viewId ->
            root.findAccessibilityNodeInfosByViewId(viewId).isNotEmpty()
        }
    }

    private suspend fun triggerShortsBlock(
        dao: com.scrollstop.app.data.db.BlockedAppDao,
        pkg: String,
        appName: String
    ) {
        val now = SystemClock.uptimeMillis()
        if (now - lastInterventionTime < debounceMs) return
        lastInterventionTime = now

        performGlobalAction(GLOBAL_ACTION_BACK)
        FocusStatsHelper.recordIntervention(dao, estimatedMinutesSaved = 3)

        if (Settings.canDrawOverlays(this)) {
            val intent = Intent(this, OverlayService::class.java).apply {
                putExtra(OverlayService.EXTRA_PACKAGE_NAME, pkg)
                putExtra(OverlayService.EXTRA_APP_NAME, "$appName Shorts")
                putExtra(OverlayService.EXTRA_WAIT_SECONDS, 5)
                putExtra(OverlayService.EXTRA_IS_SHORTS_BLOCK, true)
                putExtra(OverlayService.EXTRA_IS_LIMIT_REACHED, false)
            }
            ContextCompat.startForegroundService(this, intent)
        }
    }

    private fun triggerOverlayIfDebounced(
        pkg: String,
        name: String,
        waitSec: Int,
        isShorts: Boolean,
        isLimitReached: Boolean
    ) {
        val now = SystemClock.uptimeMillis()
        if (now - lastInterventionTime < debounceMs) return
        lastInterventionTime = now

        if (Settings.canDrawOverlays(this)) {
            val intent = Intent(this, OverlayService::class.java).apply {
                putExtra(OverlayService.EXTRA_PACKAGE_NAME, pkg)
                putExtra(OverlayService.EXTRA_APP_NAME, name)
                putExtra(OverlayService.EXTRA_WAIT_SECONDS, waitSec)
                putExtra(OverlayService.EXTRA_IS_SHORTS_BLOCK, isShorts)
                putExtra(OverlayService.EXTRA_IS_LIMIT_REACHED, isLimitReached)
            }
            ContextCompat.startForegroundService(this, intent)
        } else if (isLimitReached) {
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    /**
     * Prevents force-stop or uninstall via Settings / Play Store when Strict Mode is enabled.
     */
    private fun handleAntiBypass(currentPkg: String, root: AccessibilityNodeInfo): Boolean {
        if (currentPkg == "com.android.settings" || currentPkg == "com.android.vending") {
            val targetNodes = root.findAccessibilityNodeInfosByText("ScrollStop")
            if (targetNodes.isNotEmpty()) {
                performGlobalAction(GLOBAL_ACTION_BACK)
                return true
            }
        }
        return false
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onInterrupt() {}
}
