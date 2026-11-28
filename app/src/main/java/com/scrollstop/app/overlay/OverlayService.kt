package com.scrollstop.app.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.scrollstop.app.ScrollStopApplication
import com.scrollstop.app.util.FocusStatsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class OverlayService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private var windowManager: WindowManager? = null
    private var overlayView: ComposeView? = null

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_package_name"
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_WAIT_SECONDS = "extra_wait_seconds"
        const val EXTRA_IS_SHORTS_BLOCK = "extra_is_shorts_block"
        const val EXTRA_IS_LIMIT_REACHED = "extra_is_limit_reached"
        private const val CHANNEL_ID = "scrollstop_overlay_channel"
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }

        val packageName = intent?.getStringExtra(EXTRA_PACKAGE_NAME) ?: ""
        val appName = intent?.getStringExtra(EXTRA_APP_NAME) ?: "App"
        val waitSeconds = intent?.getIntExtra(EXTRA_WAIT_SECONDS, 10) ?: 10
        val isShorts = intent?.getBooleanExtra(EXTRA_IS_SHORTS_BLOCK, false) ?: false
        val isLimitReached = intent?.getBooleanExtra(EXTRA_IS_LIMIT_REACHED, false) ?: false

        showOverlay(packageName, appName, waitSeconds, isShorts, isLimitReached)
        return START_NOT_STICKY
    }

    private fun showOverlay(
        packageName: String,
        appName: String,
        waitSeconds: Int,
        isShorts: Boolean,
        isLimitReached: Boolean
    ) {
        if (overlayView != null) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        overlayView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OverlayService)
            setViewTreeViewModelStoreOwner(this@OverlayService)
            setViewTreeSavedStateRegistryOwner(this@OverlayService)

            setContent {
                MaterialTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = Color(0xEE111827)
                    ) {
                        FrictionBreathingScreen(
                            appName = appName,
                            totalSeconds = waitSeconds,
                            isShorts = isShorts,
                            isLimitReached = isLimitReached,
                            onLeaveApp = {
                                serviceScope.launch {
                                    val dao = ScrollStopApplication.instance.database.blockedAppDao()
                                    FocusStatsHelper.recordIntervention(dao, estimatedMinutesSaved = 5)
                                }
                                navigateHome()
                                removeOverlay()
                            },
                            onContinueToApp = {
                                if (packageName.isNotBlank()) {
                                    serviceScope.launch {
                                        val dao = ScrollStopApplication.instance.database.blockedAppDao()
                                        val graceSec = dao.getSettings()?.gracePeriodSeconds ?: 120
                                        dao.setGraceUntil(
                                            packageName,
                                            System.currentTimeMillis() + graceSec * 1000L
                                        )
                                    }
                                }
                                removeOverlay()
                            }
                        )
                    }
                }
            }
        }

        windowManager?.addView(overlayView, params)
    }

    private fun navigateHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
    }

    private fun removeOverlay() {
        overlayView?.let { view ->
            runCatching { windowManager?.removeView(view) }
            overlayView = null
        }
        stopSelf()
    }

    override fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        serviceScope.cancel()
        overlayView?.let { view ->
            runCatching { windowManager?.removeView(view) }
            overlayView = null
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundNotification() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Focus Overlay",
            NotificationManager.IMPORTANCE_LOW
        )
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)

        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("ScrollStop Active")
            .setContentText("Focus session intervention active")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1001, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1001, notification)
        }
    }
}

@Composable
fun FrictionBreathingScreen(
    appName: String,
    totalSeconds: Int,
    isShorts: Boolean,
    isLimitReached: Boolean,
    onLeaveApp: () -> Unit,
    onContinueToApp: () -> Unit
) {
    var secondsRemaining by remember { mutableIntStateOf(totalSeconds) }

    LaunchedEffect(totalSeconds) {
        while (secondsRemaining > 0) {
            delay(1000L)
            secondsRemaining--
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(160.dp)
                .scale(scale)
                .background(Color(0xFF6366F1).copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .background(Color(0xFF6366F1), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (secondsRemaining > 0) "$secondsRemaining" else "Ready",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(36.dp))

        Text(
            text = when {
                isShorts -> "Shorts Paused"
                isLimitReached -> "Daily Limit Reached"
                else -> "Pause & Reflect"
            },
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = when {
                isShorts -> "You stepped into a short-form feed on $appName. Take a breath and step back to stay focused."
                isLimitReached -> "You have reached your daily time limit for $appName today."
                else -> "Take a deep breath before opening $appName. Stay intentional with your attention."
            },
            fontSize = 15.sp,
            color = Color(0xFFD1D5DB),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(40.dp))

        Button(
            onClick = onLeaveApp,
            modifier = Modifier.size(width = 240.dp, height = 50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
        ) {
            Icon(Icons.Default.Close, contentDescription = null)
            Spacer(modifier = Modifier.size(8.dp))
            Text("I'll do something else", fontWeight = FontWeight.SemiBold)
        }

        if (secondsRemaining == 0 && !isLimitReached) {
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onContinueToApp,
                modifier = Modifier.size(width = 240.dp, height = 46.dp)
            ) {
                Text(
                    text = if (isShorts) "Dismiss" else "Continue (2 min grace)",
                    color = Color(0xFF9CA3AF)
                )
            }
        }
    }
}
