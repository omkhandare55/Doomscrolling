package com.scrollstop.app.ui

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.scrollstop.app.ScrollStopApplication
import com.scrollstop.app.data.db.AppSettingsEntity
import com.scrollstop.app.data.db.BlockedAppEntity
import com.scrollstop.app.service.ScrollStopAccessibilityService
import com.scrollstop.app.util.FocusStatsHelper
import com.scrollstop.app.util.InstalledAppInfo
import com.scrollstop.app.util.UsageStatsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val dao = ScrollStopApplication.instance.database.blockedAppDao()
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            if (dao.getAllTrackedApps().isEmpty()) {
                dao.insertOrUpdate(
                    BlockedAppEntity(
                        packageName = "com.google.android.youtube",
                        appName = "YouTube",
                        isBlocked = true,
                        blockShortsOnly = true,
                        dailyLimitMinutes = 30,
                        frictionDelaySeconds = 8
                    )
                )
                dao.insertOrUpdate(
                    BlockedAppEntity(
                        packageName = "com.instagram.android",
                        appName = "Instagram",
                        isBlocked = true,
                        blockShortsOnly = true,
                        dailyLimitMinutes = 20,
                        frictionDelaySeconds = 10
                    )
                )
            }
            if (dao.getSettings() == null) {
                dao.insertOrUpdateSettings(AppSettingsEntity())
            }
            FocusStatsHelper.ensureTodayStats(dao)
        }

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF0F172A)
                ) {
                    ScrollStopDashboard(
                        onOpenAccessibilitySettings = {
                            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        },
                        onOpenOverlaySettings = {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:$packageName")
                            )
                            startActivity(intent)
                        },
                        onOpenUsageAccessSettings = {
                            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        },
                        checkAccessibilityEnabled = { isAccessibilityServiceEnabled() },
                        checkOverlayEnabled = { Settings.canDrawOverlays(this) },
                        checkUsageAccessEnabled = { UsageStatsHelper.hasUsageStatsPermission(this) }
                    )
                }
            }
        }
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expectedComponent = ComponentName(this, ScrollStopAccessibilityService::class.java)
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.split(':').any { entry ->
            val parsed = ComponentName.unflattenFromString(entry)
            parsed == expectedComponent
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScrollStopDashboard(
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    checkAccessibilityEnabled: () -> Boolean,
    checkOverlayEnabled: () -> Boolean,
    checkUsageAccessEnabled: () -> Boolean
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val dao = ScrollStopApplication.instance.database.blockedAppDao()
    val coroutineScope = rememberCoroutineScope()

    val trackedApps by dao.getAllTrackedAppsFlow().collectAsState(initial = emptyList())
    val todayStats by dao.getStatsForDateFlow(UsageStatsHelper.todayDateKey()).collectAsState(initial = null)
    val settings by dao.getSettingsFlow().collectAsState(initial = AppSettingsEntity())

    var isAccessibilityGranted by remember { mutableStateOf(checkAccessibilityEnabled()) }
    var isOverlayGranted by remember { mutableStateOf(checkOverlayEnabled()) }
    var isUsageAccessGranted by remember { mutableStateOf(checkUsageAccessEnabled()) }
    var todayUsageMap by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }

    var showAppPicker by remember { mutableStateOf(false) }
    var showDisableStrictDialog by remember { mutableStateOf(false) }

    // Refresh permissions & daily app usage every time user returns from Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isAccessibilityGranted = checkAccessibilityEnabled()
                isOverlayGranted = checkOverlayEnabled()
                isUsageAccessGranted = checkUsageAccessEnabled()
                coroutineScope.launch(Dispatchers.IO) {
                    val map = UsageStatsHelper.getTodayUsageMinutesMap(context)
                    withContext(Dispatchers.Main) {
                        todayUsageMap = map
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = Color(0xFF0F172A),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "ScrollStop",
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .background(Color(0xFF10B981).copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("OPEN SOURCE", color = Color(0xFF10B981), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF1E293B))
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAppPicker = true },
                containerColor = Color(0xFF10B981),
                contentColor = Color.Black
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add App")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Permission Banner
            if (!isAccessibilityGranted || !isOverlayGranted || !isUsageAccessGranted) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF332A15)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFFBBF24))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Setup Required", fontWeight = FontWeight.Bold, color = Color(0xFFFBBF24))
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "Enable these Android permissions so ScrollStop can detect Shorts/Reels, show the breathing timer, and enforce daily limits:",
                                color = Color(0xFFE2E8F0),
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            if (!isAccessibilityGranted) {
                                Button(
                                    onClick = onOpenAccessibilitySettings,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("1. Enable Accessibility Service", color = Color.Black, fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            if (!isOverlayGranted) {
                                Button(
                                    onClick = onOpenOverlaySettings,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("2. Grant Overlay Permission", color = Color.Black, fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                            if (!isUsageAccessGranted) {
                                Button(
                                    onClick = onOpenUsageAccessSettings,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("3. Grant Usage Access (Daily Limits)", color = Color.Black, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            // Live Focus Stats Header
            item {
                val streak = todayStats?.currentStreakDays ?: 0
                val stopped = todayStats?.doomscrollInterventions ?: 0
                val savedMin = todayStats?.totalTimeSavedMinutes ?: 0

                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Streak", color = Color(0xFF94A3B8), fontSize = 12.sp)
                            Text("$streak Days", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Loops Stopped", color = Color(0xFF94A3B8), fontSize = 12.sp)
                            Text("$stopped", color = Color(0xFF38BDF8), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Time Saved", color = Color(0xFF94A3B8), fontSize = 12.sp)
                            Text("${savedMin}m", color = Color(0xFF10B981), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Strict Mode Card (Free Anti-Bypass)
            item {
                val isStrict = settings?.strictModeEnabled == true
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Strict Mode", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Prevents force-stopping or uninstalling from Settings & Play Store",
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = isStrict,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    coroutineScope.launch {
                                        dao.insertOrUpdateSettings((settings ?: AppSettingsEntity()).copy(strictModeEnabled = true))
                                    }
                                } else {
                                    showDisableStrictDialog = true
                                }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFF59E0B))
                        )
                    }
                }
            }

            // Active Protections Header
            item {
                Text(
                    text = "Protected Apps (${trackedApps.size})",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            items(trackedApps, key = { it.packageName }) { app ->
                val usedTodayMin = todayUsageMap[app.packageName] ?: 0
                AppProtectionCard(
                    app = app,
                    usedTodayMinutes = usedTodayMin,
                    hasUsageAccess = isUsageAccessGranted,
                    onUpdate = { updated ->
                        coroutineScope.launch { dao.update(updated) }
                    },
                    onDelete = {
                        coroutineScope.launch { dao.delete(app) }
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            alreadyTrackedPackages = trackedApps.map { it.packageName }.toSet(),
            onAddApp = { info ->
                coroutineScope.launch {
                    dao.insertOrUpdate(
                        BlockedAppEntity(
                            packageName = info.packageName,
                            appName = info.appName,
                            isBlocked = true,
                            blockShortsOnly = false,
                            dailyLimitMinutes = 20,
                            frictionDelaySeconds = 10
                        )
                    )
                }
                showAppPicker = false
            },
            onDismiss = { showAppPicker = false }
        )
    }

    if (showDisableStrictDialog) {
        DisableStrictModeDialog(
            onConfirmDisable = {
                coroutineScope.launch {
                    dao.insertOrUpdateSettings((settings ?: AppSettingsEntity()).copy(strictModeEnabled = false))
                }
                showDisableStrictDialog = false
            },
            onDismiss = { showDisableStrictDialog = false }
        )
    }
}

@Composable
fun AppProtectionCard(
    app: BlockedAppEntity,
    usedTodayMinutes: Int,
    hasUsageAccess: Boolean,
    onUpdate: (BlockedAppEntity) -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(app.appName, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 17.sp)
                    val usageSuffix = if (hasUsageAccess) " • Used ${usedTodayMinutes}m today" else ""
                    Text(
                        text = (if (app.blockShortsOnly) "Blocking Shorts/Reels only" else "Pause before opening") + usageSuffix,
                        color = Color(0xFF94A3B8),
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove app", tint = Color(0xFF64748B))
                }
                Switch(
                    checked = app.isBlocked,
                    onCheckedChange = { onUpdate(app.copy(isBlocked = it)) },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF10B981))
                )
            }

            if (app.isBlocked) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = Color(0xFF334155))
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Block Shorts / Reels only", color = Color(0xFFCBD5E1), fontSize = 14.sp)
                    Switch(
                        checked = app.blockShortsOnly,
                        onCheckedChange = { onUpdate(app.copy(blockShortsOnly = it)) }
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text("Daily Limit (0 = no limit)", color = Color(0xFF94A3B8), fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 15, 30, 60).forEach { mins ->
                        FilterChip(
                            selected = app.dailyLimitMinutes == mins,
                            onClick = { onUpdate(app.copy(dailyLimitMinutes = mins)) },
                            label = { Text(if (mins == 0) "Off" else "${mins}m", fontSize = 12.sp) }
                        )
                    }
                }

                if (!app.blockShortsOnly) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Breathing Delay", color = Color(0xFF94A3B8), fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 20, 30).forEach { secs ->
                            FilterChip(
                                selected = app.frictionDelaySeconds == secs,
                                onClick = { onUpdate(app.copy(frictionDelaySeconds = secs)) },
                                label = { Text("${secs}s", fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppPickerDialog(
    alreadyTrackedPackages: Set<String>,
    onAddApp: (InstalledAppInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }

    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) {
            UsageStatsHelper.getInstalledLaunchableApps(context)
                .filterNot { it.packageName in alreadyTrackedPackages }
        }
    }

    val filtered = remember(installedApps, searchQuery) {
        if (searchQuery.isBlank()) installedApps
        else installedApps.filter {
            it.appName.contains(searchQuery, ignoreCase = true) ||
                it.packageName.contains(searchQuery, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Any App (Unlimited)") },
        text = {
            Column {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search apps...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                    items(filtered, key = { it.packageName }) { info ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAddApp(info) }
                                .padding(vertical = 10.dp)
                        ) {
                            Text(info.appName, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text(info.packageName, fontSize = 11.sp, color = Color.Gray)
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun DisableStrictModeDialog(
    onConfirmDisable: () -> Unit,
    onDismiss: () -> Unit
) {
    var waitSeconds by remember { mutableIntStateOf(10) }

    LaunchedEffect(Unit) {
        while (waitSeconds > 0) {
            delay(1000L)
            waitSeconds--
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Disable Strict Mode?") },
        text = {
            Text(
                if (waitSeconds > 0) {
                    "Take a moment to confirm you intentionally want to turn off Strict Mode. Available in ${waitSeconds}s."
                } else {
                    "Strict Mode cooldown complete. You can disable it now."
                }
            )
        },
        confirmButton = {
            OutlinedButton(
                onClick = onConfirmDisable,
                enabled = waitSeconds == 0
            ) {
                Text(if (waitSeconds > 0) "Wait (${waitSeconds}s)" else "Disable")
            }
        },
        dismissButton = {
            Button(onClick = onDismiss) { Text("Keep Strict Mode") }
        }
    )
}
