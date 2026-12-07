package com.krdrx.systemtaskmanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.krdrx.systemtaskmanager.core.PrivilegeMode
import com.krdrx.systemtaskmanager.data.ProcessItem
import com.krdrx.systemtaskmanager.data.ProcessSnapshotResult
import com.krdrx.systemtaskmanager.monitoring.FormatUtils
import com.krdrx.systemtaskmanager.permissions.PrivilegeStatus
import java.util.Locale

enum class ProcessFilterType(val label: String) {
    ALL("Semua"),
    USER_APPS("Aplikasi Pengguna"),
    SYSTEM("Sistem & Kernel")
}

enum class ProcessSortField(val label: String) {
    MEMORY("Memory"),
    CPU("CPU %"),
    NAME("Nama"),
    PID("PID")
}

@Composable
fun ProcessesScreen(
    snapshotResult: ProcessSnapshotResult?,
    privilegeStatus: PrivilegeStatus,
    onRequestShizuku: () -> Unit,
    onRefreshNow: () -> Unit,
    onInspectProcess: (ProcessItem) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filterType by rememberSaveable { mutableStateOf(ProcessFilterType.ALL) }
    var sortField by rememberSaveable { mutableStateOf(ProcessSortField.MEMORY) }

    val allProcesses = snapshotResult?.processes.orEmpty()
    val filteredProcesses = remember(allProcesses, searchQuery, filterType, sortField) {
        val q = searchQuery.trim().lowercase(Locale.US)
        allProcesses
            .filter { item ->
                when (filterType) {
                    ProcessFilterType.ALL -> true
                    ProcessFilterType.USER_APPS -> !item.isSystemApp && !item.isKernelOrNative
                    ProcessFilterType.SYSTEM -> item.isSystemApp || item.isKernelOrNative
                }
            }
            .filter { item ->
                q.isEmpty() ||
                    item.displayName.lowercase(Locale.US).contains(q) ||
                    item.processName.lowercase(Locale.US).contains(q) ||
                    (item.packageName?.lowercase(Locale.US)?.contains(q) == true) ||
                    item.pid.toString().contains(q)
            }
            .sortedWith(
                when (sortField) {
                    ProcessSortField.MEMORY -> compareByDescending<ProcessItem> { it.memoryBytes ?: -1L }.thenBy { it.displayName }
                    ProcessSortField.CPU -> compareByDescending<ProcessItem> { it.cpuPercent ?: -1f }.thenByDescending { it.memoryBytes ?: -1L }
                    ProcessSortField.NAME -> compareBy<ProcessItem> { it.displayName.lowercase(Locale.US) }
                    ProcessSortField.PID -> compareBy<ProcessItem> { it.pid }
                }
            )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PrivilegeBannerCard(
            privilegeStatus = privilegeStatus,
            limitationNote = snapshotResult?.limitationNote,
            onRequestShizuku = onRequestShizuku,
            onRefreshNow = onRefreshNow
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Cari nama aplikasi, package, atau PID...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search") },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear")
                    }
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProcessFilterType.entries.forEach { f ->
                FilterChip(
                    selected = filterType == f,
                    onClick = { filterType = f },
                    label = { Text(f.label) }
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            ProcessSortField.entries.forEach { s ->
                FilterChip(
                    selected = sortField == s,
                    onClick = { sortField = s },
                    label = { Text("Sort: ${s.label}") }
                )
            }
        }

        // Header Kolom ala Windows 11 Task Manager
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Name (${filteredProcesses.size})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1.8f)
            )
            Text(
                text = "CPU",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(54.dp)
            )
            Text(
                text = "Memory",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(74.dp)
            )
        }

        if (filteredProcesses.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (snapshotResult == null) "Memuat daftar proses..." else "Tidak ada proses yang cocok dengan filter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filteredProcesses, key = { "${it.pid}_${it.processName}" }) { item ->
                    ProcessSummaryRow(
                        item = item,
                        onClick = { onInspectProcess(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ProcessSummaryRow(
    item: ProcessItem,
    onClick: () -> Unit
) {
    OutlinedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1.8f).padding(end = 6.dp)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "PID ${item.pid} •${item.stateLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.isSystemApp || item.isKernelOrNative) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = if (item.isKernelOrNative) "System/Native" else "System App",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = item.cpuPercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "N/A",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                color = if ((item.cpuPercent ?: 0f) >= 15f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.width(54.dp)
            )

            Text(
                text = item.memoryBytes?.let { FormatUtils.formatBytes(it) } ?: "N/A",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(74.dp)
            )
        }
    }
}

@Composable
fun DetailsScreen(
    snapshotResult: ProcessSnapshotResult?,
    privilegeStatus: PrivilegeStatus,
    onRequestShizuku: () -> Unit,
    onRefreshNow: () -> Unit,
    onInspectProcess: (ProcessItem) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var sortField by rememberSaveable { mutableStateOf(ProcessSortField.PID) }

    val allProcesses = snapshotResult?.processes.orEmpty()
    val filtered = remember(allProcesses, searchQuery, sortField) {
        val q = searchQuery.trim().lowercase(Locale.US)
        allProcesses
            .filter { item ->
                q.isEmpty() ||
                    item.processName.lowercase(Locale.US).contains(q) ||
                    item.displayName.lowercase(Locale.US).contains(q) ||
                    item.pid.toString().contains(q) ||
                    item.userLabel.lowercase(Locale.US).contains(q)
            }
            .sortedWith(
                when (sortField) {
                    ProcessSortField.PID -> compareBy<ProcessItem> { it.pid }
                    ProcessSortField.NAME -> compareBy<ProcessItem> { it.processName.lowercase(Locale.US) }
                    ProcessSortField.CPU -> compareByDescending<ProcessItem> { it.cpuPercent ?: -1f }
                    ProcessSortField.MEMORY -> compareByDescending<ProcessItem> { it.memoryBytes ?: -1L }
                }
            )
    }

    val horizontalScroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PrivilegeBannerCard(
            privilegeStatus = privilegeStatus,
            limitationNote = snapshotResult?.limitationNote,
            onRequestShizuku = onRequestShizuku,
            onRefreshNow = onRefreshNow
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("Filter PID, User, Process...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Filter") }
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ProcessSortField.entries.forEach { field ->
                FilterChip(
                    selected = sortField == field,
                    onClick = { sortField = field },
                    label = { Text("Urut: ${field.label}") }
                )
            }
        }

        // Tabel Teknis Horizontal Scrollable
        Column(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(horizontalScroll)
        ) {
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Process Name", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(190.dp))
                Text("PID", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(64.dp))
                Text("State", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(86.dp))
                Text("User / UID", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(105.dp))
                Text("CPU %", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(66.dp))
                Text("Memory", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(84.dp))
                Text("Priority", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(64.dp))
            }

            Spacer(modifier = Modifier.height(4.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(filtered, key = { "det_${it.pid}_${it.processName}" }) { item ->
                    Surface(
                        modifier = Modifier.clickable { onInspectProcess(item) },
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.processName,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(190.dp).padding(end = 6.dp)
                            )
                            Text(
                                text = item.pid.toString(),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.width(64.dp)
                            )
                            Text(
                                text = "${item.stateCode} (${item.stateLabel})",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(86.dp)
                            )
                            Text(
                                text = "${item.userLabel} (${item.uid})",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(105.dp)
                            )
                            Text(
                                text = item.cpuPercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "N/A",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.width(66.dp)
                            )
                            Text(
                                text = item.memoryBytes?.let { FormatUtils.formatBytes(it) } ?: "N/A",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.width(84.dp)
                            )
                            Text(
                                text = item.priority?.toString() ?: "N/A",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.width(64.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
fun ProcessInspectorScreen(
    process: ProcessItem?,
    privilegeStatus: PrivilegeStatus,
    actionFeedback: String?,
    onBack: () -> Unit,
    onForceStop: (String) -> Unit,
    onKillPid: (Int) -> Unit
) {
    var confirmActionType by remember { mutableStateOf<String?>(null) } // "FORCE_STOP" atau "KILL_PID"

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
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(6.dp)) {
                Text(
                    text = privilegeStatus.activeMode.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        if (process == null) {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Process Inspector", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Pilih salah satu proses dari tab Processes atau Details untuk melihat rincian PID, UID, state, memori, CPU, serta opsi penghentian proses.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return
        }

        val isCriticalSystem = process.uid < 10000 || process.isKernelOrNative

        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(process.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    text = process.processName,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                InspectorPair("PID", process.pid.toString(), "UID / User", "${process.uid} (${process.userLabel})")
                InspectorPair("Package Name", process.packageName ?: "N/A (Native/Kernel)", "Process State", "${process.stateCode} —${process.stateLabel}")
                InspectorPair(
                    "Memory (RSS/PSS)",
                    process.memoryBytes?.let { FormatUtils.formatBytes(it) } ?: "N/A",
                    "CPU Usage",
                    process.cpuPercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "N/A"
                )
                InspectorPair(
                    "Priority (PR)",
                    process.priority?.toString() ?: "N/A",
                    "Nice Value (NI)",
                    process.nice?.toString() ?: "N/A"
                )
                InspectorPair(
                    "Kategori Proses",
                    when {
                        process.isKernelOrNative -> "Kernel / Native Daemon"
                        process.isSystemApp -> "System Application"
                        else -> "User Application"
                    },
                    "Associated Services",
                    "Lihat tab More → Services"
                )
            }
        }

        if (isCriticalSystem) {
            OutlinedCard(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f))
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.WarningAmber, contentDescription = "Warning", tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Peringatan Keamanan: Proses ini berjalan dengan UID sistem (${process.uid}). Menghentikan proses sistem inti dapat menyebabkan perangkat freeze atau reboot.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (actionFeedback != null) {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Info, contentDescription = "Info", tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(actionFeedback, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        val canElevate = privilegeStatus.activeMode == PrivilegeMode.SHIZUKU || privilegeStatus.activeMode == PrivilegeMode.ROOT

        if (!canElevate) {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Aksi Force Stop dan Kill Process membutuhkan akses Shizuku (UID 2000) atau Root (UID 0). Aktifkan Shizuku terlebih dahulu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (process.packageName != null) {
                    Button(
                        onClick = { confirmActionType = "FORCE_STOP" },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Force Stop")
                    }
                }
                OutlinedButton(
                    onClick = { confirmActionType = "KILL_PID" },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Kill PID (${process.pid})", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (confirmActionType != null && process != null) {
        val isForceStop = confirmActionType == "FORCE_STOP"
        val isCritical = process.uid < 10000 || process.isKernelOrNative
        AlertDialog(
            onDismissRequest = { confirmActionType = null },
            title = {
                Text(
                    text = if (isCritical) "Konfirmasi Proses Sistem Kritis" else if (isForceStop) "Konfirmasi Force Stop" else "Konfirmasi Kill Process"
                )
            },
            text = {
                Text(
                    text = if (isCritical) {
                        "PERINGATAN: Anda akan menghentikan proses sistem '${process.processName}' (PID ${process.pid}, UID${process.uid}). Tindakan ini dapat membuat sistem Android/MIUI tidak stabil. Lanjutkan?"
                    } else if (isForceStop) {
                        "Hentikan aplikasi '${process.displayName}' (${process.packageName}) menggunakan am force-stop?"
                    } else {
                        "Kirim sinyal SIGKILL (-9) ke proses '${process.processName}' (PID${process.pid})?"
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val action = confirmActionType
                        confirmActionType = null
                        if (action == "FORCE_STOP" && process.packageName != null) {
                            onForceStop(process.packageName)
                        } else if (action == "KILL_PID") {
                            onKillPid(process.pid)
                        }
                    }
                ) {
                    Text("Ya, Hentikan", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmActionType = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun InspectorPair(leftLabel: String, leftValue: String, rightLabel: String, rightValue: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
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
private fun PrivilegeBannerCard(
    privilegeStatus: PrivilegeStatus,
    limitationNote: String?,
    onRequestShizuku: () -> Unit,
    onRefreshNow: () -> Unit
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Security,
                contentDescription = "Privilege",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Mode Akses: ${privilegeStatus.activeMode.label}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                if (limitationNote != null) {
                    Text(
                        text = limitationNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (privilegeStatus.activeMode == PrivilegeMode.STANDARD && privilegeStatus.shizukuRunning && !privilegeStatus.shizukuGranted) {
                TextButton(onClick = onRequestShizuku) {
                    Text("Izinkan Shizuku")
                }
            }
            IconButton(onClick = onRefreshNow) {
                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh Processes")
            }
        }
    }
}
