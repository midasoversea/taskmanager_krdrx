package com.krdrx.systemtaskmanager.data

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.BatteryManager
import android.os.Build
import android.os.Process
import android.os.UserManager
import com.krdrx.systemtaskmanager.core.PrivilegeMode
import com.krdrx.systemtaskmanager.permissions.PrivilegeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class HistoryRange(val label: String, val durationMs: Long) {
    TODAY("24 Jam", 24L * 3600_000L),
    SEVEN_DAYS("7 Hari", 7L * 24L * 3600_000L),
    THIRTY_DAYS("30 Hari", 30L * 24L * 3600_000L)
}

data class AppHistoryEntry(
    val appName: String,
    val packageName: String,
    val uid: Int,
    val foregroundTimeMs: Long,
    val wifiBytes: Long,
    val mobileBytes: Long,
    val isSystem: Boolean
) {
    val totalNetworkBytes: Long get() = wifiBytes + mobileBytes
}

data class AppHistorySnapshot(
    val hasUsagePermission: Boolean,
    val entries: List<AppHistoryEntry>,
    val totalForegroundMs: Long,
    val totalWifiBytes: Long,
    val totalMobileBytes: Long,
    val batteryChargeCounterUah: Int?
)

data class StartupAppEntry(
    val appName: String,
    val packageName: String,
    val receiverClassName: String,
    val isEnabled: Boolean,
    val isSystem: Boolean
)

data class AndroidUserProfile(
    val userId: Int,
    val name: String,
    val isCurrent: Boolean,
    val isManaged: Boolean
)

data class UidGroupSummary(
    val category: String,
    val uidRange: String,
    val packageCount: Int,
    val samplePackages: List<String>
)

data class UsersSnapshot(
    val currentUid: Int,
    val currentUserId: Int,
    val profiles: List<AndroidUserProfile>,
    val uidGroups: List<UidGroupSummary>
)

data class ServiceEntry(
    val serviceName: String,
    val packageName: String,
    val pid: Int?,
    val isForeground: Boolean,
    val stateLabel: String
)

data class ServicesSnapshot(
    val sourceMode: PrivilegeMode,
    val services: List<ServiceEntry>,
    val note: String
)

data class DeepProcessResource(
    val pid: Int,
    val uid: Int,
    val name: String,
    val packageName: String,
    val cpuPercent: Float?,
    val rssKb: Long,
    val diskReadBytes: Long?,
    val diskWriteBytes: Long?,
    val openSocketsCount: Int?
)

data class ResourceMonitorSnapshot(
    val sourceMode: PrivilegeMode,
    val processes: List<DeepProcessResource>,
    val activeTcpSockets: Int?,
    val activeUdpSockets: Int?,
    val rootIoAvailable: Boolean
)

class AdvancedFeaturesRepository(private val context: Context) {

    fun hasUsageStatsPermission(): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }

    suspend fun fetchAppHistory(
        range: HistoryRange,
        includeSystem: Boolean
    ): AppHistorySnapshot = withContext(Dispatchers.IO) {
        val granted = hasUsageStatsPermission()
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val chargeCounter = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
            .takeIf { it != Int.MIN_VALUE && it > 0 }

        if (!granted) {
            return@withContext AppHistorySnapshot(
                hasUsagePermission = false,
                entries = emptyList(),
                totalForegroundMs = 0L,
                totalWifiBytes = 0L,
                totalMobileBytes = 0L,
                batteryChargeCounterUah = chargeCounter
            )
        }

        val endTime = System.currentTimeMillis()
        val startTime = endTime - range.durationMs

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val usageMap = usm.queryAndAggregateUsageStats(startTime, endTime)

        val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as NetworkStatsManager
        val wifiByUid = queryNetworkByUid(nsm, ConnectivityManager.TYPE_WIFI, startTime, endTime)
        val mobileByUid = queryNetworkByUid(nsm, ConnectivityManager.TYPE_MOBILE, startTime, endTime)

        val pm = context.packageManager
        val installed = pm.getInstalledApplications(PackageManager.GET_META_DATA)

        val entries = installed.mapNotNull { appInfo ->
            val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!includeSystem && isSys) return@mapNotNull null

            val fgMs = usageMap[appInfo.packageName]?.totalTimeInForeground ?: 0L
            val wifi = wifiByUid[appInfo.uid] ?: 0L
            val mobile = mobileByUid[appInfo.uid] ?: 0L
            if (fgMs <= 0L && wifi <= 0L && mobile <= 0L) return@mapNotNull null

            AppHistoryEntry(
                appName = appInfo.loadLabel(pm).toString(),
                packageName = appInfo.packageName,
                uid = appInfo.uid,
                foregroundTimeMs = fgMs,
                wifiBytes = wifi,
                mobileBytes = mobile,
                isSystem = isSys
            )
        }.sortedWith(
            compareByDescending<AppHistoryEntry> { it.foregroundTimeMs }
                .thenByDescending { it.totalNetworkBytes }
        )

        AppHistorySnapshot(
            hasUsagePermission = true,
            entries = entries,
            totalForegroundMs = entries.sumOf { it.foregroundTimeMs },
            totalWifiBytes = entries.sumOf { it.wifiBytes },
            totalMobileBytes = entries.sumOf { it.mobileBytes },
            batteryChargeCounterUah = chargeCounter
        )
    }

    private fun queryNetworkByUid(
        nsm: NetworkStatsManager,
        networkType: Int,
        startTime: Long,
        endTime: Long
    ): Map<Int, Long> {
        val result = mutableMapOf<Int, Long>()
        return try {
            val stats = nsm.querySummary(networkType, null, startTime, endTime)
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                val uid = bucket.uid
                if (uid >= 0) {
                    val bytes = bucket.rxBytes + bucket.txBytes
                    result[uid] = (result[uid] ?: 0L) + bytes
                }
            }
            stats.close()
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun fetchStartupApps(includeSystem: Boolean): List<StartupAppEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_BOOT_COMPLETED)
        val flags = PackageManager.GET_RECEIVERS or PackageManager.MATCH_DISABLED_COMPONENTS
        val receivers = pm.queryBroadcastReceivers(intent, flags)

        val restrictedPkgs = mutableSetOf<String>()
        val isRoot = PrivilegeManager.checkRootAvailable()
        if (!isRoot) {
            val opsRes = PrivilegeManager.executeElevatedCommand("cmd appops query-op --user 0 RUN_IN_BACKGROUND ignore 2>/dev/null")
            if (opsRes.exitCode == 0 && opsRes.stdout.isNotBlank()) {
                opsRes.stdout.lineSequence()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .forEach { restrictedPkgs.add(it) }
            }
        }

        receivers.mapNotNull { resolveInfo ->
            val actInfo = resolveInfo.activityInfo ?: return@mapNotNull null
            val appInfo = actInfo.applicationInfo ?: return@mapNotNull null
            val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!includeSystem && isSys) return@mapNotNull null

            val compName = ComponentName(actInfo.packageName, actInfo.name)
            val state = pm.getComponentEnabledSetting(compName)
            val compEnabled = when (state) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER -> false
                else -> actInfo.enabled
            }
            val appOpsAllowed = !restrictedPkgs.contains(actInfo.packageName)
            val enabled = if (isRoot) compEnabled else (compEnabled && appOpsAllowed)

            StartupAppEntry(
                appName = appInfo.loadLabel(pm).toString(),
                packageName = actInfo.packageName,
                receiverClassName = actInfo.name,
                isEnabled = enabled,
                isSystem = isSys
            )
        }.distinctBy { "${it.packageName}/${it.receiverClassName}" }
            .sortedBy { it.appName.lowercase() }
    }

    suspend fun setStartupComponentEnabled(
        packageName: String,
        receiverClassName: String,
        enable: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        val isRoot = PrivilegeManager.checkRootAvailable()
        val cmd = if (isRoot) {
            val action = if (enable) "enable" else "disable"
            "pm $action $packageName/$receiverClassName"
        } else {
            if (enable) {
                "cmd appops set --user 0 $packageName RUN_IN_BACKGROUND allow && cmd appops set --user 0 $packageName RUN_ANY_IN_BACKGROUND allow"
            } else {
                "cmd appops set --user 0 $packageName RUN_IN_BACKGROUND ignore && cmd appops set --user 0 $packageName RUN_ANY_IN_BACKGROUND ignore && am force-stop $packageName"
            }
        }
        val res = PrivilegeManager.executeElevatedCommand(cmd)
        if (res.exitCode == 0) {
            val label = if (isRoot) {
                "Komponen startup ${if (enable) "diaktifkan" else "dinonaktifkan"}"
            } else {
                if (enable) "Izin latar belakang & startup diizinkan (AppOps)" else "Latar belakang & startup dibatasi (AppOps, ikon tetap ada)"
            }
            Result.success("$label: $packageName")
        } else {
            Result.failure(IllegalStateException(res.stderr.ifBlank { res.stdout.ifBlank { "Gagal mengubah aturan startup" } }))
        }
    }

    suspend fun fetchUsersSnapshot(): UsersSnapshot = withContext(Dispatchers.IO) {
        val myUid = Process.myUid()
        val myUserId = myUid / 100_000
        val um = context.getSystemService(Context.USER_SERVICE) as UserManager
        val profiles = um.userProfiles.mapIndexed { idx, handle ->
            val hashId = handle.hashCode()
            AndroidUserProfile(
                userId = if (idx == 0) myUserId else hashId,
                name = if (idx == 0) "Owner (Primary User)" else "Secondary / Work Profile #$idx",
                isCurrent = idx == 0,
                isManaged = idx > 0
            )
        }

        val pm = context.packageManager
        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
        val rootApps = apps.filter { it.uid == 0 }
        val systemServiceApps = apps.filter { it.uid in 1..9999 }
        val userApps = apps.filter { it.uid >= 10000 }

        val groups = listOf(
            UidGroupSummary(
                category = "Root / Kernel Daemon",
                uidRange = "UID 0",
                packageCount = rootApps.size,
                samplePackages = rootApps.take(3).map { it.packageName }
            ),
            UidGroupSummary(
                category = "System & Shared UIDs",
                uidRange = "UID 1000 – 9999",
                packageCount = systemServiceApps.size,
                samplePackages = systemServiceApps.take(4).map { it.packageName }
            ),
            UidGroupSummary(
                category = "Installed User & App UIDs",
                uidRange = "UID 10000+",
                packageCount = userApps.size,
                samplePackages = userApps.take(4).map { it.packageName }
            )
        )

        UsersSnapshot(
            currentUid = myUid,
            currentUserId = myUserId,
            profiles = profiles,
            uidGroups = groups
        )
    }

    suspend fun fetchServicesSnapshot(privilegeMode: PrivilegeMode): ServicesSnapshot = withContext(Dispatchers.IO) {
        if (privilegeMode == PrivilegeMode.SHIZUKU || privilegeMode == PrivilegeMode.ROOT) {
            val res = PrivilegeManager.executeElevatedCommand("dumpsys activity services")
            if (res.exitCode == 0 && res.stdout.isNotBlank()) {
                val parsed = parseDumpsysServices(res.stdout)
                if (parsed.isNotEmpty()) {
                    return@withContext ServicesSnapshot(
                        sourceMode = privilegeMode,
                        services = parsed,
                        note = "Data layanan sistem & aplikasi aktual dari dumpsys activity services (${privilegeMode.label})."
                    )
                }
            }
        }

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        @Suppress("DEPRECATION")
        val legacyServices = am.getRunningServices(200).orEmpty().map { info ->
            ServiceEntry(
                serviceName = info.service.shortClassName,
                packageName = info.service.packageName,
                pid = info.pid.takeIf { it > 0 },
                isForeground = info.foreground,
                stateLabel = if (info.foreground) "Foreground" else "Background"
            )
        }

        ServicesSnapshot(
            sourceMode = PrivilegeMode.STANDARD,
            services = legacyServices,
            note = "Mode Standard Android 11 hanya mengekspos layanan milik aplikasi sendiri. Aktifkan Shizuku untuk melihat layanan sistem."
        )
    }

    private fun parseDumpsysServices(output: String): List<ServiceEntry> {
        val list = mutableListOf<ServiceEntry>()
        var currentPkg = ""
        var currentClass = ""
        var currentPid: Int? = null
        var isFg = false

        fun flush() {
            if (currentPkg.isNotBlank() && currentClass.isNotBlank()) {
                list.add(
                    ServiceEntry(
                        serviceName = currentClass,
                        packageName = currentPkg,
                        pid = currentPid,
                        isForeground = isFg,
                        stateLabel = if (isFg) "Foreground" else "Active"
                    )
                )
            }
            currentPkg = ""
            currentClass = ""
            currentPid = null
            isFg = false
        }

        output.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.startsWith("* ServiceRecord{")) {
                flush()
                val comp = line.substringAfter(" u0 ", "").substringBefore("}")
                if (comp.contains("/")) {
                    currentPkg = comp.substringBefore("/")
                    currentClass = comp.substringAfter("/")
                }
            } else if (line.startsWith("app=ProcessRecord{")) {
                val pidPart = line.substringAfter(":", "").substringBefore("/")
                currentPid = pidPart.toIntOrNull()
            } else if (line.startsWith("isForeground=true")) {
                isFg = true
            }
        }
        flush()
        return list.distinctBy { "${it.packageName}/${it.serviceName}" }.sortedByDescending { it.isForeground }
    }

    suspend fun fetchResourceMonitor(
        privilegeMode: PrivilegeMode,
        processRepo: ProcessRepository
    ): ResourceMonitorSnapshot = withContext(Dispatchers.IO) {
        val baseSnap = processRepo.fetchProcesses(privilegeMode)
        val isRoot = privilegeMode == PrivilegeMode.ROOT

        var tcpCount: Int? = null
        var udpCount: Int? = null
        if (isRoot) {
            val netRes = PrivilegeManager.executeElevatedCommand("wc -l /proc/net/tcp /proc/net/tcp6 /proc/net/udp /proc/net/udp6 2>/dev/null")
            if (netRes.exitCode == 0) {
                var tcp = 0
                var udp = 0
                netRes.stdout.lineSequence().forEach { line ->
                    val parts = line.trim().split(Regex("\\s+"))
                    val count = (parts.firstOrNull()?.toIntOrNull() ?: 1) - 1
                    val path = parts.getOrNull(1) ?: ""
                    if (path.contains("tcp")) tcp += count.coerceAtLeast(0)
                    if (path.contains("udp")) udp += count.coerceAtLeast(0)
                }
                tcpCount = tcp
                udpCount = udp
            }
        }

        val deepList = baseSnap.processes.take(35).map { proc ->
            var readB: Long? = null
            var writeB: Long? = null
            var fdSockets: Int? = null

            if (isRoot && proc.pid > 0) {
                val ioRes = PrivilegeManager.executeElevatedCommand(
                    "cat /proc/${proc.pid}/io 2>/dev/null; ls -l /proc/${proc.pid}/fd 2>/dev/null | grep -c socket:"
                )
                if (ioRes.exitCode == 0 && ioRes.stdout.isNotBlank()) {
                    ioRes.stdout.lineSequence().forEach { l ->
                        when {
                            l.startsWith("read_bytes:") -> readB = l.substringAfter(":").trim().toLongOrNull()
                            l.startsWith("write_bytes:") -> writeB = l.substringAfter(":").trim().toLongOrNull()
                            l.trim().all { ch -> ch.isDigit() } -> fdSockets = l.trim().toIntOrNull()
                        }
                    }
                }
            }

            DeepProcessResource(
                pid = proc.pid,
                uid = proc.uid,
                name = proc.processName,
                packageName = proc.packageName ?: proc.processName,
                cpuPercent = proc.cpuPercent,
                rssKb = (proc.memoryBytes ?: 0L) / 1024L,
                diskReadBytes = readB,
                diskWriteBytes = writeB,
                openSocketsCount = fdSockets
            )
        }

        ResourceMonitorSnapshot(
            sourceMode = privilegeMode,
            processes = deepList,
            activeTcpSockets = tcpCount,
            activeUdpSockets = udpCount,
            rootIoAvailable = isRoot && deepList.any { it.diskReadBytes != null || it.diskWriteBytes != null }
        )
    }
}
