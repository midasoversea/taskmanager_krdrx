package com.krdrx.systemtaskmanager.ui.navigation

import android.os.Build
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.krdrx.systemtaskmanager.core.AccentPreset
import com.krdrx.systemtaskmanager.core.PrivilegeMode
import com.krdrx.systemtaskmanager.core.ThemeMode
import com.krdrx.systemtaskmanager.ui.components.Windows11LineChart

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
    APP_HISTORY("App History", "Riwayat CPU, jaringan, & konsumsi baterai aplikasi", PrivilegeMode.STANDARD, Icons.Outlined.History),
    STARTUP_APPS("Startup Apps", "Aplikasi dengan receiver BOOT_COMPLETED", PrivilegeMode.SHIZUKU, Icons.Outlined.PowerSettingsNew),
    USERS("Users", "Profil pengguna Android & daftar paket per UID", PrivilegeMode.STANDARD, Icons.Outlined.PeopleOutline),
    SERVICES("Services", "Layanan Android & status foreground service", PrivilegeMode.SHIZUKU, Icons.Outlined.Build),
    RESOURCE_MONITOR("Resource Monitor", "Pemantauan mendalam per proses & aktivitas I/O", PrivilegeMode.ROOT, Icons.Outlined.ListAlt),
    SYSTEM_INFO("System Information", "Spesifikasi lengkap SoC, Kernel, RAM, & Layar", PrivilegeMode.STANDARD, Icons.Outlined.Info),
    PROCESS_INSPECTOR("Process Inspector", "Inspeksi PID, UID, state, memori, & komponen", PrivilegeMode.SHIZUKU, Icons.Outlined.Apps)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskManagerShell(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    accentPreset: AccentPreset,
    onAccentPresetChange: (AccentPreset) -> Unit
) {
    var selectedTab by rememberSaveable { mutableStateOf(MainTab.RESOURCES) }
    var selectedResource by rememberSaveable { mutableStateOf(ResourceSubTab.CPU) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var activeSecondaryMenu by rememberSaveable { mutableStateOf<SecondaryMenu?>(null) }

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
                            PrivilegeBadge(mode = PrivilegeMode.STANDARD)
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            showSettings = false
                            activeSecondaryMenu = SecondaryMenu.SYSTEM_INFO
                        }) {
                            Icon(Icons.Outlined.NotificationsNone, contentDescription = "System Status")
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
                showSettings -> SettingsPlaceholderScreen(themeMode, onThemeModeChange, accentPreset, onAccentPresetChange)
                activeSecondaryMenu != null -> SecondaryMenuPlaceholderScreen(activeSecondaryMenu!!) { activeSecondaryMenu = null }
                selectedTab == MainTab.RESOURCES -> ResourcesSplitLayout(selectedResource) { selectedResource = it }
                selectedTab == MainTab.PROCESSES -> ModulePlaceholderScreen(
                    "Processes",
                    PrivilegeMode.SHIZUKU,
                    "Tabel proses Windows 11 style (Name, Status, CPU, Memory, Disk, Network, Battery) siap dihubungkan pada Phase 3."
                )
                selectedTab == MainTab.DETAILS -> ModulePlaceholderScreen(
                    "Details",
                    PrivilegeMode.SHIZUKU,
                    "Tabel teknis proses (Process Name, PID, Status, User/UID, CPU, Memory, Package Name, Priority) siap dihubungkan pada Phase 3."
                )
                selectedTab == MainTab.MORE -> MoreMenuHubScreen { activeSecondaryMenu = it }
            }
        }
    }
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
    onSelectResource: (ResourceSubTab) -> Unit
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
            Windows11LineChart(points = emptyList())
            Text(
                text = "${selectedResource.shortLabel} - N/A",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when (selectedResource) {
                ResourceSubTab.CPU -> {
                    Text("Processor Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    InfoPairRow("Hardware", Build.HARDWARE ?: "N/A", "Board", Build.BOARD ?: "N/A")
                    InfoPairRow("Architecture", System.getProperty("os.arch") ?: "N/A", "ABI", Build.SUPPORTED_ABIS.firstOrNull() ?: "N/A")
                    InfoPairRow("Cores", Runtime.getRuntime().availableProcessors().toString(), "Governor", "N/A (Phase 2)")
                    InfoPairRow("Temperature", "N/A", "Frequency", "N/A (Phase 2)")
                }
                else -> {
                    Text(selectedResource.fullTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Pembacaan sensor dan metrik aktual ${selectedResource.fullTitle} akan diaktifkan pada Phase 2: System Monitor.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                    text = "Keterangan izin: ${menu.requiredPrivilege.description}. Modul ini akan diisi dengan data sistem aktual sesuai roadmap Phase 2–4.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ModulePlaceholderScreen(title: String, privilege: PrivilegeMode, description: String) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.width(8.dp))
            PrivilegeBadge(mode = privilege)
        }
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Text(text = description, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
        }
    }
}

@Composable
private fun SettingsPlaceholderScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    accentPreset: AccentPreset,
    onAccentPresetChange: (AccentPreset) -> Unit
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

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Text("System Access & Telemetry", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("• Refresh Interval & Graph Rate: Dikonfigurasi pada Phase 2")
                Text("• Shizuku Integration: Dikonfigurasi pada Phase 3")
                Text("• Root Access (Optional): Dikonfigurasi pada Phase 3")
                Text("• Device Target: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})")
                Text("• Package: com.krdrx.systemtaskmanager • License: GPL-3.0")
            }
        }
    }
}
