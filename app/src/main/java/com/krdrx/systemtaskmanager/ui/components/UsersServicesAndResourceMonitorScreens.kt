package com.krdrx.systemtaskmanager.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.krdrx.systemtaskmanager.core.PrivilegeMode
import com.krdrx.systemtaskmanager.data.AdvancedFeaturesRepository
import com.krdrx.systemtaskmanager.data.ProcessRepository
import com.krdrx.systemtaskmanager.data.ResourceMonitorSnapshot
import com.krdrx.systemtaskmanager.data.ServicesSnapshot
import com.krdrx.systemtaskmanager.data.UsersSnapshot
import com.krdrx.systemtaskmanager.monitoring.FormatUtils
import java.util.Locale

@Composable
fun UsersScreen(
    repo: AdvancedFeaturesRepository,
    onBack: () -> Unit
) {
    var snapshot by remember { mutableStateOf<UsersSnapshot?>(null) }

    LaunchedEffect(Unit) {
        snapshot = repo.fetchUsersSnapshot()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "← Kembali ke More",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onBack() }
            )
            Spacer(modifier = Modifier.weight(1f))
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
                Text(
                    text = "Standard API",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        val snap = snapshot
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Current Android User Session", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("• User ID: ${snap?.currentUserId ?: 0}  •  App UID: ${snap?.currentUid ?: "N/A"}")
                snap?.profiles?.forEach { p ->
                    Text(
                        text = "• Profil #${p.userId}: ${p.name} (${if (p.isCurrent) "Aktif" else "Terpasang"})",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        Text("Packages Grouped by UID", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(snap?.uidGroups.orEmpty(), key = { it.uidRange }) { group ->
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(group.category, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(group.uidRange, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Text("Jumlah Paket: ${group.packageCount}", style = MaterialTheme.typography.bodySmall)
                        if (group.samplePackages.isNotEmpty()) {
                            Text(
                                text = "Contoh: ${group.samplePackages.joinToString(", ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ServicesScreen(
    repo: AdvancedFeaturesRepository,
    privilegeMode: PrivilegeMode,
    onBack: () -> Unit
) {
    var foregroundOnly by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var snapshot by remember { mutableStateOf<ServicesSnapshot?>(null) }

    LaunchedEffect(privilegeMode, refreshTrigger) {
        snapshot = repo.fetchServicesSnapshot(privilegeMode)
    }

    val filtered = remember(snapshot, foregroundOnly) {
        val all = snapshot?.services.orEmpty()
        if (foregroundOnly) all.filter { it.isForeground } else all
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "← Kembali ke More",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onBack() }
            )
            Spacer(modifier = Modifier.weight(1f))
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
                Text(
                    text = snapshot?.sourceMode?.label ?: privilegeMode.label,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        snapshot?.note?.let { noteText ->
            Text(text = noteText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = foregroundOnly,
                onClick = { foregroundOnly = !foregroundOnly },
                label = { Text("Foreground Only") }
            )
            OutlinedButton(onClick = { refreshTrigger++ }) {
                Text("Refresh (${filtered.size})")
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered, key = { "${it.packageName}/${it.serviceName}_${it.pid}" }) { srv ->
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = srv.serviceName.substringAfterLast('.'),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (srv.isForeground) "FOREGROUND" else "SERVICE",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (srv.isForeground) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(srv.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("PID: ${srv.pid ?: "N/A"}  •  Status: ${srv.stateLabel}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
fun ResourceMonitorScreen(
    repo: AdvancedFeaturesRepository,
    processRepo: ProcessRepository,
    privilegeMode: PrivilegeMode,
    onBack: () -> Unit
) {
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var snapshot by remember { mutableStateOf<ResourceMonitorSnapshot?>(null) }

    LaunchedEffect(privilegeMode, refreshTrigger) {
        snapshot = repo.fetchResourceMonitor(privilegeMode, processRepo)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "← Kembali ke More",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onBack() }
            )
            Spacer(modifier = Modifier.weight(1f))
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
                Text(
                    text = if (privilegeMode == PrivilegeMode.ROOT) "Root Deep I/O" else "Requires Root (I/O & Sockets)",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        val snap = snapshot
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Kernel Network & Disk I/O", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { refreshTrigger++ }) {
                        Text("Refresh")
                    }
                }
                Text(
                    text = "Active Sockets — TCP: ${snap?.activeTcpSockets ?: "N/A (Requires Root)"}  •  UDP: ${snap?.activeUdpSockets ?: "N/A (Requires Root)"}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = if (snap?.rootIoAvailable == true)
                        "Membaca /proc/[pid]/io dan soket FD langsung via Root (UID 0)."
                    else
                        "CPU & RSS RAM dibaca via ${privilegeMode.label}; Disk I/O (/proc/[pid]/io) membutuhkan akses Root (UID 0).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(snap?.processes.orEmpty(), key = { "${it.pid}_${it.name}" }) { item ->
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            val cpuText = item.cpuPercent?.let { String.format(Locale.US, "CPU %.1f%%", it) } ?: "CPU N/A"
                            Text(cpuText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            text = "PID ${item.pid}  •  UID ${item.uid}  •  RAM: ${FormatUtils.formatBytes(item.rssKb * 1024L)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        val diskText = if (item.diskReadBytes != null || item.diskWriteBytes != null) {
                            "Disk R: ${FormatUtils.formatBytes(item.diskReadBytes ?: 0L)} / W: ${FormatUtils.formatBytes(item.diskWriteBytes ?: 0L)}  •  Sockets: ${item.openSocketsCount ?: "N/A"}"
                        } else {
                            "Disk I/O & Sockets: N/A (Requires Root)"
                        }
                        Text(diskText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
