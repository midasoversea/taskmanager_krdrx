package com.krdrx.systemtaskmanager.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PeopleOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.krdrx.systemtaskmanager.core.AccentPreset
import com.krdrx.systemtaskmanager.core.PrivilegeMode
import com.krdrx.systemtaskmanager.core.ThemeMode
import com.krdrx.systemtaskmanager.data.ProcessItem
import com.krdrx.systemtaskmanager.data.ProcessRepository
import com.krdrx.systemtaskmanager.data.ProcessSnapshotResult
import com.krdrx.systemtaskmanager.monitoring.FormatUtils
import com.krdrx.systemtaskmanager.monitoring.StaticDeviceInfo
import com.krdrx.systemtaskmanager.monitoring.SystemHardwareMonitor
import com.krdrx.systemtaskmanager.monitoring.SystemSnapshot
import com.krdrx.systemtaskmanager.permissions.PrivilegeManager
import com.krdrx.systemtaskmanager.permissions.PrivilegeStatus
import com.krdrx.systemtaskmanager.ui.components.DetailsScreen
import com.krdrx.systemtaskmanager.ui.components.ProcessInspectorScreen
import com.krdrx.systemtaskmanager.ui.components.ProcessesScreen
import com.krdrx.systemtaskmanager.ui.components.Windows11LineChart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.util.Locale

enum class MainTab(val title: String, val icon: ImageVector) {
    RESOURCES("Resources", Icons.Outlined.Speed),
    PROCESSES("Processes", Icons.Outlined.PlayArrow),
    DETAILS("Details", Icons.Outlined.TableChart),
    MORE("More", Icons.Outlined.MoreHoriz)
}

enum class ResourceSubTab(val shortLabel: String, val fullTitle: String, val icon: ImageVector) {
    CPU("CPU", "CPU Performance", Icons.Outlined.DeveloperBoard),
    RAM("RAM", "Memory (RAM)", Icons.Outlined.Memory),
    GPU("GPU", "GPU Performance", Icons.Outlined.Memory),
    NET("NET", "Network Activity", Icons.Outlined.Wifi),
    BAT("BAT", "Battery Telemetry", Icons.Outlined.BatteryChargingFull),
    DISK("DISK", "Storage I/O", Icons.Outlined.Storage)
}

enum class SecondaryMenu(val title: String, val subtitle: String, val requiredPrivilege: PrivilegeMode, val icon: ImageVector) {
    SYSTEM_INFO("System Information", "Spesifikasi lengkap SoC, Kernel, RAM, & Layar", PrivilegeMode.STANDARD, Icons.Outlined.Info),
    PROCESS_INSPECTOR("Process Inspector", "Inspeksi PID, UID, state, memori, & kontrol proses", PrivilegeMode.SHIZUKU, Icons.Outlined.Apps),
    APP_HISTORY("App History", "Riwayat CPU, jaringan, & konsumsi baterai aplikasi", PrivilegeMode.STANDARD, Icons.Outlined.History),
    STARTUP_APPS("Startup Apps", "Aplikasi dengan receiver BOOT_COMPLETED", PrivilegeMode.SHIZUKU, Icons.Outlined.PowerSettingsNew),
    USERS("Users", "Profil pengguna Android & daftar paket per UID", PrivilegeMode.STANDARD, Icons.Outlined.PeopleOutline),
    SERVICES("Services", "Layanan Android & status foreground service", PrivilegeMode.SHIZUKU, Icons.Outlined.Build),
    RESOURCE_MONITOR("Resource Monitor", "Pemantauan mendalam per proses & aktivitas I/O", PrivilegeMode.ROOT, Icons.Outlined.ListAlt)
}

enum class RefreshIntervalOption(val label: String, val millis: Long) {
    FAST("500 ms", 500L),
    NORMAL("1 detik", 1000L),
    RELAXED("2 detik", 2000L),
    BATTERY_SAVER("5 detik", 5000L)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskManagerShell(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    accentPreset: AccentPreset,
    onAccentPresetChange: (AccentPreset) -> Unit,
    refreshIntervalMs: Long,
    onRefreshIntervalChange: (Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val monitor = remember(context) { SystemHardwareMonitor(context.applicationContext) }
    val processRepo = remember(context) { ProcessRepository(context.applicationContext) }
    val staticInfo = remember(monitor) { monitor.getStaticDeviceInfo() }

    var privilegeStatus by remember {
        mutableStateOf(
            PrivilegeStatus(
                activeMode = PrivilegeMode.STANDARD,
                shizukuRunning = false,
                shizukuGranted = false,
                rootAvailable = false
            )
        )
    }
    var privilegeTrigger by remember { mutableIntStateOf(0) }
    var processRefreshTrigger by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        val permListener = Shizuku.OnRequestPermissionResultListener { _, _ ->
            privilegeTrigger++
            processRefreshTrigger++
        }
        val binderListener = Shizuku.OnBinderReceivedListener {
            privilegeTrigger++
            processRefreshTrigger++
        }
        try {
            Shizuku.addRequestPermissionResultListener(permListener)
            Shizuku.addBinderReceivedListener(binderListener)
        } catch (_: Throwable) {
        }
        onDispose {
            try {
                Shizuku.removeRequestPermissionResultListener(permListener)
                Shizuku.removeBinderReceivedListener(binderListener)
            } catch (_: Throwable) {
            }
        }
    }

    LaunchedEffect(privilegeTrigger) {
        privilegeStatus = PrivilegeManager.inspectPrivilegeStatus(forceRootRecheck = privilegeTrigger > 0)
    }

    var snapshot by remember { mutableStateOf<SystemSnapshot?>(null) }
    var processSnapshot by remember { mutableStateOf<ProcessSnapshotResult?>(null) }
    var inspectedProcess by remember { mutableStateOf<ProcessItem?>(null) }
    var inspectorFeedback by remember { mutableStateOf<String?>(null) }

    val cpuHistory = remember { mutableStateListOf<Float>() }
    val ramHistory = remember { mutableStateListOf<Float>() }
    val netHistory = remember { mutableStateListOf<Float>() }
    val batHistory = remember { mutableStateListOf<Float>() }
    val diskHistory = remember { mutableStateListOf<Float>() }
    val gpuHistory = remember { mutableStateListOf<Float>() }

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.RESOURCES) }
    var selectedResource by rememberSaveable { mutableStateOf(ResourceSubTab.CPU) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var activeSecondaryMenu by rememberSaveable { mutableStateOf<SecondaryMenu?>(null) }

    val allowElevatedProcStat =
        privilegeStatus.activeMode == PrivilegeMode.SHIZUKU || privilegeStatus.activeMode == PrivilegeMode.ROOT

    // Loop telemetri hardware (Resources) dengan dukungan fallback Shizuku/Root untuk /proc/stat
    LaunchedEffect(refreshIntervalMs, allowElevatedProcStat) {
        while (true) {
            val next = withContext(Dispatchers.IO) {
                monitor.collectSnapshot(allowElevatedFallback = allowElevatedProcStat)
            }
            snapshot = next

            next.cpu.totalUsagePercent?.let { appendPoint(cpuHistory, it) }
            appendPoint(ramHistory, next.ram.usagePercent)
            appendPoint(netHistory, next.network.graphLoadPercent)
            appendPoint(batHistory, next.battery.percent.toFloat())
            next.storage.volumes.firstOrNull()?.let { appendPoint(diskHistory, it.usagePercent) }
            next.gpu.utilizationPercent?.let { appendPoint(gpuHistory, it) }

            delay(refreshIntervalMs)
        }
    }

    // Loop daftar proses (Processes / Details / Inspector)
    LaunchedEffect(selectedTab, activeSecondaryMenu, privilegeStatus.activeMode, processRefreshTrigger, refreshIntervalMs) {
        val needsProcessPolling = !showSettings && (
            selectedTab == MainTab.PROCESSES ||
                selectedTab == MainTab.DETAILS ||
                activeSecondaryMenu == SecondaryMenu.PROCESS_INSPECTOR
            )
        if (needsProcessPolling) {
            while (true) {
                val res = processRepo.fetchProcesses(privilegeStatus.activeMode)
                processSnapshot = res
                inspectedProcess?.let { current ->
                    val updated = res.processes.find { it.pid == current.pid }
                    if (updated != null) inspectedProcess = updated
                }
                delay(refreshIntervalMs.coerceAtLeast(1000L))
            }
        }
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = when {
                                    showSettings -> "Settings"
                                    activeSecondaryMenu != null -> activeSecondaryMenu!!.title
                                    else -> "System Task Manager"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            PrivilegeBadge(mode = privilegeStatus.activeMode)
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            showSettings = false
                            activeSecondaryMenu = SecondaryMenu.SYSTEM_INFO
                        }) {
                            Icon(Icons.Outlined.NotificationsNone, contentDescription = "System Information")
                        }
                        IconButton(onClick = {
                            showSettings = !showSettings
                            if (showSettings) activeSecondaryMenu = null
                        }) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Settings",
                                tint = if (showSettings) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    MainTab.entries.forEach { tab ->
                        val isSelected = !showSettings && activeSecondaryMenu == null && selectedTab == tab
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                showSettings = false
                                activeSecondaryMenu = null
                                selectedTab = tab
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.title) },
                            label = { Text(tab.title, style = MaterialTheme.typography.labelMedium) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            when {
                showSettings -> SettingsScreen(
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    accentPreset = accentPreset,
                    onAccentPresetChange = onAccentPresetChange,
                    refreshIntervalMs = refreshIntervalMs,
                    onRefreshIntervalChange = onRefreshIntervalChange,
                    privilegeStatus = privilegeStatus,
                    onRequestShizuku = {
                        PrivilegeManager.requestShizukuPermission()
                        privilegeTrigger++
                    },
                    onRecheckPrivileges = {
                        privilegeTrigger++
                        processRefreshTrigger++
                    },
                    staticInfo = staticInfo
                )
                activeSecondaryMenu == SecondaryMenu.SYSTEM_INFO -> SystemInformationScreen(
                    staticInfo = staticInfo,
                    snapshot = snapshot,
                    privilegeMode = privilegeStatus.activeMode,
                    onBack = { activeSecondaryMenu = null }
                )
                activeSecondaryMenu == SecondaryMenu.PROCESS_INSPECTOR -> ProcessInspectorScreen(
                    process = inspectedProcess,
                    privilegeStatus = privilegeStatus,
                    actionFeedback = inspectorFeedback,
                    onBack = {
                        inspectorFeedback = null
                        activeSecondaryMenu = null
                    },
                    onForceStop = { pkg ->
                        scope.launch {
                            val result = processRepo.forceStopPackage(pkg)
                            inspectorFeedback = result.fold(
                                onSuccess = { it },
                                onFailure = { "Error: ${it.message}" }
                            )
                            processRefreshTrigger++
                        }
                    },
                    onKillPid = { pid ->
                        scope.launch {
                            val result = processRepo.killProcessByPid(pid)
                            inspectorFeedback = result.fold(
                                onSuccess = { it },
                                onFailure = { "Error: ${it.message}" }
                            )
                            processRefreshTrigger++
                        }
                    }
                )
                activeSecondaryMenu != null -> SecondaryMenuPlaceholderScreen(activeSecondaryMenu!!) { activeSecondaryMenu = null }
                selectedTab == MainTab.RESOURCES -> ResourcesSplitLayout(
                    selectedResource = selectedResource,
                    onSelectResource = { selectedResource = it },
                    snapshot = snapshot,
                    cpuHistory = cpuHistory,
                    ramHistory = ramHistory,
                    netHistory = netHistory,
                    batHistory = batHistory,
                    diskHistory = diskHistory,
                    gpuHistory = gpuHistory
                )
                selectedTab == MainTab.PROCESSES -> ProcessesScreen(
                    snapshotResult = processSnapshot,
                    privilegeStatus = privilegeStatus,
                    onRequestShizuku = {
                        PrivilegeManager.requestShizukuPermission()
                        privilegeTrigger++
                    },
                    onRefreshNow = { processRefreshTrigger++ },
                    onInspectProcess = { item ->
                        inspectedProcess = item
                        inspectorFeedback = null
                        activeSecondaryMenu = SecondaryMenu.PROCESS_INSPECTOR
                    }
                )
                selectedTab == MainTab.DETAILS -> DetailsScreen(
                    snapshotResult = processSnapshot,
                    privilegeStatus = privilegeStatus,
                    onRequestShizuku = {
                        PrivilegeManager.requestShizukuPermission()
                        privilegeTrigger++
                    },
                    onRefreshNow = { processRefreshTrigger++ },
                    onInspectProcess = { item ->
                        inspectedProcess = item
                        inspectorFeedback = null
                        activeSecondaryMenu = SecondaryMenu.PROCESS_INSPECTOR
                    }
                )
                selectedTab == MainTab.MORE -> MoreMenuHubScreen { activeSecondaryMenu = it }
            }
        }
    }
}

private fun appendPoint(list: MutableList<Float>, value: Float, maxPoints: Int = 60) {
    if (list.size >= maxPoints) {
        list.removeAt(0)
    }
    list.add(value)
}

@Composable
private fun PrivilegeBadge(mode: PrivilegeMode) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = mode.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ResourcesSplitLayout(
    selectedResource: ResourceSubTab,
    onSelectResource: (ResourceSubTab) -> Unit,
    snapshot: SystemSnapshot?,
    cpuHistory: List<Float>,
    ramHistory: List<Float>,
    netHistory: List<Float>,
    batHistory: List<Float>,
    diskHistory: List<Float>,
    gpuHistory: List<Float>
) {
    Row(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .width(72.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surface)
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ResourceSubTab.entries.forEach { item ->
                val selected = item == selectedResource
                Column(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectResource(item) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.shortLabel,
                            modifier = Modifier.size(20.dp),
                            tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = item.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedResource) {
                ResourceSubTab.CPU -> {
                    val cpu = snapshot?.cpu
                    Windows11LineChart(
                        points = cpuHistory,
                        emptyMessage = if (cpu?.procStatReadable == false)
                            "N/A (/proc/stat dibatasi SELinux Android 11)"
                        else
                            "Mengumpulkan sampel CPU..."
                    )
                    val headline = cpu?.totalUsagePercent?.let {
                        String.format(Locale.US, "CPU - %.1f%%", it)
                    } ?: "CPU - N/A"
                    Text(headline, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text("Processor Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    InfoPairRow("SoC / Hardware", cpu?.hardwareName ?: "N/A", "Architecture", cpu?.architecture ?: "N/A")
                    InfoPairRow("ABI", cpu?.abi ?: "N/A", "Cores", cpu?.coreCount?.toString() ?: "N/A")
                    InfoPairRow(
                        "Governor",
                        cpu?.coreClocks?.firstOrNull()?.governor ?: "N/A",
                        "Temperature",
                        cpu?.temperatureCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "N/A"
                    )

                    if (!cpu?.coreClocks.isNullOrEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text("Per-Core Clocks & Utilization", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        cpu!!.coreClocks.forEach { core ->
                            val corePct = cpu.perCoreUsagePercent.getOrNull(core.coreIndex)
                            val freqText = if (core.curMhz != null && core.maxMhz != null) {
                                "${core.curMhz} / ${core.maxMhz} MHz"
                            } else if (core.curMhz != null) {
                                "${core.curMhz} MHz"
                            } else {
                                "N/A"
                            }
                            val pctText = corePct?.let { String.format(Locale.US, "%.0f%%", it) } ?: "N/A"
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text("Core ${core.coreIndex}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text("$freqText  •  $pctText", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                val progress = when {
                                    corePct != null -> (corePct / 100f).coerceIn(0f, 1f)
                                    core.curMhz != null && core.maxMhz != null && core.maxMhz > 0 ->
                                        (core.curMhz.toFloat() / core.maxMhz.toFloat()).coerceIn(0f, 1f)
                                    else -> 0f
                                }
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }
                }

                ResourceSubTab.RAM -> {
                    val ram = snapshot?.ram
                    Windows11LineChart(points = ramHistory, emptyMessage = "Membaca memori...")
                    val pctText = ram?.let { String.format(Locale.US, "RAM - %.1f%%", it.usagePercent) } ?: "RAM - N/A"
                    Text(pctText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text("Memory Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    InfoPairRow(
                        "Total RAM",
                        ram?.let { FormatUtils.formatBytes(it.totalBytes) } ?: "N/A",
                        "Used RAM",
                        ram?.let { FormatUtils.formatBytes(it.usedBytes) } ?: "N/A"
                    )
                    InfoPairRow(
                        "Available RAM",
                        ram?.let { FormatUtils.formatBytes(it.availableBytes) } ?: "N/A",
                        "Low Memory State",
                        ram?.let { if (it.lowMemory) "Yes" else "No" } ?: "N/A"
                    )
                    InfoPairRow(
                        "Cached",
                        ram?.cachedBytes?.let { FormatUtils.formatBytes(it) } ?: "N/A",
                        "Buffers",
                        ram?.buffersBytes?.let { FormatUtils.formatBytes(it) } ?: "N/A"
                    )
                }

                ResourceSubTab.GPU -> {
                    val gpu = snapshot?.gpu
                    Windows11LineChart(
                        points = gpuHistory,
                        emptyMessage = "N/A (Load GPU tidak diekspos API Android 11)"
                    )
                    val gpuHeadline = gpu?.utilizationPercent?.let {
                        String.format(Locale.US, "GPU - %.1f%%", it)
                    } ?: "GPU - N/A"
                    Text(gpuHeadline, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text("Graphics Processor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    InfoPairRow("GPU Model", gpu?.model ?: "N/A", "Vendor", gpu?.vendor ?: "N/A")
                    InfoPairRow(
                        "Frequency",
                        gpu?.frequencyMhz?.let { "$it MHz" } ?: "N/A",
                        "Temperature",
                        gpu?.temperatureCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "N/A"
                    )
                }

                ResourceSubTab.NET -> {
                    val net = snapshot?.network
                    Windows11LineChart(points = netHistory, emptyMessage = "Memantau trafik jaringan...")
                    val downStr = net?.let { FormatUtils.formatSpeed(it.downloadBytesPerSec) } ?: "N/A"
                    val upStr = net?.let { FormatUtils.formatSpeed(it.uploadBytesPerSec) } ?: "N/A"
                    Text("↓ $downStr   •   ↑ $upStr", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text("Network Telemetry", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    InfoPairRow("Active Interface", net?.interfaceType ?: "N/A", "Download Speed", downStr)
                    InfoPairRow("Upload Speed", upStr, "Total Received", net?.let { FormatUtils.formatBytes(it.totalRxBytes) } ?: "N/A")
                    InfoPairRow("Total Transmitted", net?.let { FormatUtils.formatBytes(it.totalTxBytes) } ?: "N/A", "Scope", "Device Global")
                }

                ResourceSubTab.BAT -> {
                    val bat = snapshot?.battery
                    Windows11LineChart(points = batHistory, emptyMessage = "Membaca telemetri baterai...")
                    val batTitle = bat?.let { "Battery - ${it.percent}% (${it.statusLabel})" } ?: "Battery - N/A"
                    Text(batTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text("Battery Telemetry", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    InfoPairRow("Power Source", bat?.pluggedLabel ?: "N/A", "Health", bat?.healthLabel ?: "N/A")
                    InfoPairRow(
                        "Voltage",
                        bat?.voltageMv?.let { "$it mV" } ?: "N/A",
                        "Temperature",
                        bat?.temperatureCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "N/A"
                    )
                    InfoPairRow(
                        "Current",
                        bat?.currentMa?.let { String.format(Locale.US, "%.0f mA", it) } ?: "N/A",
                        "Est. Power",
                        bat?.powerWatts?.let { String.format(Locale.US, "%.2f W", it) } ?: "N/A"
                    )
                    InfoPairRow("Technology", bat?.technology ?: "N/A", "Status", bat?.statusLabel ?: "N/A")
                }

                ResourceSubTab.DISK -> {
                    val volumes = snapshot?.storage?.volumes.orEmpty()
                    Windows11LineChart(points = diskHistory, emptyMessage = "Membaca kapasitas penyimpanan...")
                    val primaryVol = volumes.firstOrNull()
                    val diskTitle = primaryVol?.let {
                        String.format(Locale.US, "Storage - %.1f%% Used", it.usagePercent)
                    } ?: "Storage - N/A"
                    Text(diskTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    volumes.forEach { vol ->
                        Text(vol.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        LinearProgressIndicator(
                            progress = { (vol.usagePercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                        )
                        InfoPairRow("Used Space", FormatUtils.formatBytes(vol.usedBytes), "Free Space", FormatUtils.formatBytes(vol.freeBytes))
                        InfoPairRow("Total Capacity", FormatUtils.formatBytes(vol.totalBytes), "Disk I/O Rate", "N/A (Requires Root)")
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoPairRow(leftLabel: String, leftValue: String, rightLabel: String, rightValue: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(leftLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(leftValue, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(rightLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(rightValue, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SystemInformationScreen(
    staticInfo: StaticDeviceInfo,
    snapshot: SystemSnapshot?,
    privilegeMode: PrivilegeMode,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "← Kembali",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onBack() }
            )
            Spacer(modifier = Modifier.weight(1f))
            PrivilegeBadge(mode = privilegeMode)
        }

        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Device & OS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                InfoPairRow("Manufacturer", staticInfo.manufacturer, "Device Model", staticInfo.model)
                InfoPairRow("Codename", staticInfo.deviceCode, "Android Version", "Android ${staticInfo.androidVersion} (API ${staticInfo.sdkInt})")
                Text("Build Number", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(staticInfo.buildNumber, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                Text("Kernel Version", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(staticInfo.kernelVersion, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            }
        }

        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Hardware & Display", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                InfoPairRow("CPU Chipset", staticInfo.socHardware, "Board", staticInfo.board)
                InfoPairRow("CPU Cores", staticInfo.cpuCores.toString(), "Supported ABIs", staticInfo.cpuAbi)
                InfoPairRow("GPU Chipset", staticInfo.gpuModel, "GPU Vendor", staticInfo.gpuVendor)
                InfoPairRow("Screen Resolution", staticInfo.screenResolution, "Density", "${staticInfo.screenDensityDpi} dpi")
                InfoPairRow(
                    "Total RAM",
                    snapshot?.ram?.let { FormatUtils.formatBytes(it.totalBytes) } ?: "N/A",
                    "Internal Storage",
                    snapshot?.storage?.volumes?.firstOrNull()?.let { FormatUtils.formatBytes(it.totalBytes) } ?: "N/A"
                )
            }
        }
    }
}

@Composable
private fun MoreMenuHubScreen(onOpenMenu: (SecondaryMenu) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Task Manager Modules", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        SecondaryMenu.entries.forEach { menu ->
            OutlinedCard(onClick = { onOpenMenu(menu) }, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(menu.icon, contentDescription = menu.title, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(menu.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(menu.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    PrivilegeBadge(mode = menu.requiredPrivilege)
                }
            }
        }
    }
}

@Composable
private fun SecondaryMenuPlaceholderScreen(menu: SecondaryMenu, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "← Kembali ke More",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onBack() }
            )
            Spacer(modifier = Modifier.weight(1f))
            PrivilegeBadge(mode = menu.requiredPrivilege)
        }
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(menu.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(menu.subtitle, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "Keterangan izin: ${menu.requiredPrivilege.description}. Modul ini akan diisi dengan data sistem aktual sesuai roadmap Phase 4.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    accentPreset: AccentPreset,
    onAccentPresetChange: (AccentPreset) -> Unit,
    refreshIntervalMs: Long,
    onRefreshIntervalChange: (Long) -> Unit,
    privilegeStatus: PrivilegeStatus,
    onRequestShizuku: () -> Unit,
    onRecheckPrivileges: () -> Unit,
    staticInfo: StaticDeviceInfo
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Appearance & Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(selected = themeMode == mode, onClick = { onThemeModeChange(mode) }, label = { Text(mode.label) })
            }
        }

        Text("Accent Color (Turquoise Identity)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentPreset.entries.forEach { preset ->
                FilterChip(selected = accentPreset == preset, onClick = { onAccentPresetChange(preset) }, label = { Text(preset.label) })
            }
        }

        Text("Monitoring Refresh Interval", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RefreshIntervalOption.entries.forEach { opt ->
                FilterChip(
                    selected = refreshIntervalMs == opt.millis,
                    onClick = { onRefreshIntervalChange(opt.millis) },
                    label = { Text(opt.label) }
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Text("Privilege & System Access (Shizuku / Root)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("• Mode Aktif Saat Ini: ${privilegeStatus.activeMode.label}", fontWeight = FontWeight.SemiBold)
                Text("• Layanan Shizuku: ${if (privilegeStatus.shizukuRunning) "Berjalan" else "Tidak Aktif"}")
                Text("• Izin Shizuku: ${if (privilegeStatus.shizukuGranted) "Diizinkan (Granted)" else "Belum Diizinkan"}")
                Text("• Akses Root (su): ${if (privilegeStatus.rootAvailable) "Tersedia (UID 0)" else "Tidak Tersedia"}")

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (privilegeStatus.shizukuRunning && !privilegeStatus.shizukuGranted) {
                        Button(onClick = onRequestShizuku) {
                            Text("Minta Izin Shizuku")
                        }
                    }
                    OutlinedButton(onClick = onRecheckPrivileges) {
                        Text("Periksa Ulang Izin")
                    }
                }
            }
        }

        Text("About Application", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("• Device: ${staticInfo.manufacturer} ${staticInfo.model} (Android ${staticInfo.androidVersion})")
                Text("• Package: com.krdrx.systemtaskmanager")
                Text("• Version: 0.3.0-phase3 (Build 3) • License: GPL-3.0")
            }
        }
    }
}
