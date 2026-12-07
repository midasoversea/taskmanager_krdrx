package com.krdrx.systemtaskmanager.data

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.krdrx.systemtaskmanager.core.PrivilegeMode
import com.krdrx.systemtaskmanager.permissions.PrivilegeManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ProcessItem(
    val pid: Int,
    val uid: Int,
    val userLabel: String,
    val processName: String,
    val displayName: String,
    val packageName: String?,
    val stateCode: String,
    val stateLabel: String,
    val cpuPercent: Float?,
    val memoryBytes: Long?,
    val priority: Int?,
    val nice: Int?,
    val isSystemApp: Boolean,
    val isKernelOrNative: Boolean
)

data class ProcessSnapshotResult(
    val processes: List<ProcessItem>,
    val privilegeMode: PrivilegeMode,
    val limitationNote: String?
)

class ProcessRepository(private val context: Context) {

    private val pm: PackageManager = context.packageManager

    private data class AppMeta(
        val label: String,
        val isSystem: Boolean
    )

    private val appMetaCache: Map<String, AppMeta> by lazy {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            PackageManager.MATCH_UNINSTALLED_PACKAGES
        } else {
            0
        }
        try {
            pm.getInstalledApplications(flags).associate { info ->
                val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                    (info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                val label = try {
                    pm.getApplicationLabel(info).toString().ifBlank { info.packageName }
                } catch (_: Exception) {
                    info.packageName
                }
                info.packageName to AppMeta(label = label, isSystem = isSys)
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    suspend fun fetchProcesses(mode: PrivilegeMode): ProcessSnapshotResult = withContext(Dispatchers.IO) {
        if (mode == PrivilegeMode.SHIZUKU || mode == PrivilegeMode.ROOT) {
            val elevated = readViaElevatedPs(mode)
            if (elevated.isNotEmpty()) {
                return@withContext ProcessSnapshotResult(
                    processes = elevated,
                    privilegeMode = mode,
                    limitationNote = null
                )
            }
        }

        val fallback = readViaStandardApi()
        ProcessSnapshotResult(
            processes = fallback,
            privilegeMode = PrivilegeMode.STANDARD,
            limitationNote = "Mode Standard: Android 11 membatasi visibilitas proses lintas aplikasi (hidepid=2). Aktifkan Shizuku atau Root untuk melihat seluruh proses sistem, CPU %, RSS memori, serta Force Stop."
        )
    }

    private suspend fun readViaElevatedPs(mode: PrivilegeMode): List<ProcessItem> {
        val cpuMap = readTopCpuMap()
        val psResult = PrivilegeManager.executeElevatedCommand("ps -A -o PID,USER,UID,PR,NI,RSS,S,NAME")
        if (psResult.exitCode != 0 || psResult.stdout.isBlank()) return emptyList()

        val items = mutableListOf<ProcessItem>()
        val lines = psResult.stdout.lineSequence().drop(1) // Lewati header

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val parts = line.split(Regex("\\s+"), limit = 8)
            if (parts.size < 8) continue

            val pid = parts[0].toIntOrNull() ?: continue
            val user = parts[1]
            val uid = parts[2].toIntOrNull() ?: 0
            val pr = parts[3].toIntOrNull()
            val ni = parts[4].toIntOrNull()
            val rssKb = parts[5].toLongOrNull()
            val stateCode = parts[6]
            val rawName = parts[7]

            // Lewati proses helper ps/top milik shell sementara
            if (rawName == "ps" || rawName == "top" || rawName == "sh") continue

            val cleanName = rawName.removePrefix("[").removeSuffix("]")
            val pkgCandidate = cleanName.substringBefore(':').trim()
            val meta = appMetaCache[pkgCandidate]

            val isKernelOrNative = meta == null && (rawName.startsWith("[") || rawName.startsWith("/") || uid < 10000)
            val isSystem = meta?.isSystem ?: (uid < 10000)
            val displayName = when {
                meta != null && cleanName.contains(':') -> "${meta.label} (${cleanName.substringAfter(':')})"
                meta != null -> meta.label
                else -> cleanName
            }

            items.add(
                ProcessItem(
                    pid = pid,
                    uid = uid,
                    userLabel = user,
                    processName = cleanName,
                    displayName = displayName,
                    packageName = if (meta != null) pkgCandidate else null,
                    stateCode = stateCode,
                    stateLabel = mapStateLabel(stateCode),
                    cpuPercent = cpuMap[pid],
                    memoryBytes = rssKb?.times(1024L),
                    priority = pr,
                    nice = ni,
                    isSystemApp = isSystem,
                    isKernelOrNative = isKernelOrNative
                )
            )
        }
        return items
    }

    private suspend fun readTopCpuMap(): Map<Int, Float> {
        val topRes = PrivilegeManager.executeElevatedCommand("top -b -n 1 -o PID,%CPU")
        if (topRes.exitCode != 0 || topRes.stdout.isBlank()) return emptyMap()

        val map = mutableMapOf<Int, Float>()
        for (raw in topRes.stdout.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            val cols = line.split(Regex("\\s+"))
            if (cols.size >= 2) {
                val pid = cols[0].toIntOrNull() ?: continue
                val cpu = cols[1].removeSuffix("%").toFloatOrNull() ?: continue
                map[pid] = cpu
            }
        }
        return map
    }

    private fun readViaStandardApi(): List<ProcessItem> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val running = am.runningAppProcesses.orEmpty()
        val pids = running.map { it.pid }.toIntArray()
        val memInfos = if (pids.isNotEmpty()) {
            try {
                am.getProcessMemoryInfo(pids)
            } catch (_: Exception) {
                emptyArray()
            }
        } else {
            emptyArray()
        }

        return running.mapIndexed { index, proc ->
            val pkg = proc.pkgList?.firstOrNull() ?: proc.processName.substringBefore(':')
            val meta = appMetaCache[pkg]
            val pssKb = memInfos.getOrNull(index)?.totalPss?.toLong()

            ProcessItem(
                pid = proc.pid,
                uid = proc.uid,
                userLabel = "u0_a${(proc.uid % 100000)}",
                processName = proc.processName,
                displayName = meta?.label ?: proc.processName,
                packageName = if (meta != null) pkg else null,
                stateCode = "S",
                stateLabel = "Running (Self/Visible)",
                cpuPercent = null,
                memoryBytes = pssKb?.times(1024L),
                priority = proc.importance,
                nice = null,
                isSystemApp = meta?.isSystem ?: (proc.uid < 10000),
                isKernelOrNative = false
            )
        }
    }

    suspend fun forceStopPackage(packageName: String): Result<String> {
        val safePkg = packageName.trim()
        if (!safePkg.matches(Regex("^[a-zA-Z0-9._]+$"))) {
            return Result.failure(IllegalArgumentException("Package name tidak valid: $safePkg"))
        }
        val res = PrivilegeManager.executeElevatedCommand("am force-stop $safePkg")
        return if (res.exitCode == 0) {
            Result.success("Berhasil menjalankan Force Stop pada $safePkg")
        } else {
            Result.failure(IllegalStateException(res.stderr.ifBlank { "Gagal menjalankan am force-stop (exit ${res.exitCode})" }))
        }
    }

    suspend fun killProcessByPid(pid: Int): Result<String> {
        if (pid <= 1) {
            return Result.failure(IllegalArgumentException("PID $pid dilindungi sistem dan tidak boleh dihentikan"))
        }
        val res = PrivilegeManager.executeElevatedCommand("kill -9 $pid")
        return if (res.exitCode == 0) {
            Result.success("Sinyal SIGKILL (-9) dikirim ke PID $pid")
        } else {
            Result.failure(IllegalStateException(res.stderr.ifBlank { "Gagal menghentikan PID $pid (exit ${res.exitCode})" }))
        }
    }

    private fun mapStateLabel(code: String): String {
        return when (code.firstOrNull()?.uppercaseChar()) {
            'R' -> "Running"
            'S' -> "Sleeping"
            'D' -> "Disk Sleep"
            'T' -> "Stopped"
            'Z' -> "Zombie"
            'I' -> "Idle"
            else -> code
        }
    }
}
