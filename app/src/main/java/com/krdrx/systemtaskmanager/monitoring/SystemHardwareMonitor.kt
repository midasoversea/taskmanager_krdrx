package com.krdrx.systemtaskmanager.monitoring

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.opengl.GLES20
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.system.Os
import com.krdrx.systemtaskmanager.permissions.PrivilegeManager
import java.io.File
import java.util.Locale
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import kotlin.math.abs

data class CoreClockInfo(
    val coreIndex: Int,
    val curMhz: Int?,
    val minMhz: Int?,
    val maxMhz: Int?,
    val governor: String?
)

data class CpuTelemetry(
    val totalUsagePercent: Float?,
    val perCoreUsagePercent: List<Float?>,
    val coreClocks: List<CoreClockInfo>,
    val temperatureCelsius: Float?,
    val architecture: String,
    val abi: String,
    val coreCount: Int,
    val hardwareName: String,
    val procStatReadable: Boolean
)

data class RamTelemetry(
    val totalBytes: Long,
    val availableBytes: Long,
    val usedBytes: Long,
    val usagePercent: Float,
    val cachedBytes: Long?,
    val buffersBytes: Long?,
    val lowMemory: Boolean
)

data class StorageVolumeInfo(
    val label: String,
    val path: String,
    val totalBytes: Long,
    val usedBytes: Long,
    val freeBytes: Long,
    val usagePercent: Float
)

data class StorageTelemetry(
    val volumes: List<StorageVolumeInfo>
)

data class NetworkTelemetry(
    val interfaceType: String,
    val downloadBytesPerSec: Long,
    val uploadBytesPerSec: Long,
    val totalRxBytes: Long,
    val totalTxBytes: Long,
    val graphLoadPercent: Float
)

data class BatteryTelemetry(
    val percent: Int,
    val statusLabel: String,
    val pluggedLabel: String,
    val voltageMv: Int?,
    val currentMa: Float?,
    val powerWatts: Float?,
    val temperatureCelsius: Float?,
    val healthLabel: String,
    val technology: String
)

data class GpuTelemetry(
    val model: String,
    val vendor: String,
    val utilizationPercent: Float?,
    val frequencyMhz: Int?,
    val temperatureCelsius: Float?
)

data class SystemSnapshot(
    val cpu: CpuTelemetry,
    val ram: RamTelemetry,
    val storage: StorageTelemetry,
    val network: NetworkTelemetry,
    val battery: BatteryTelemetry,
    val gpu: GpuTelemetry
)

data class StaticDeviceInfo(
    val manufacturer: String,
    val model: String,
    val deviceCode: String,
    val androidVersion: String,
    val sdkInt: Int,
    val buildNumber: String,
    val kernelVersion: String,
    val socHardware: String,
    val board: String,
    val cpuAbi: String,
    val cpuCores: Int,
    val gpuModel: String,
    val gpuVendor: String,
    val screenResolution: String,
    val screenDensityDpi: Int
)

class SystemHardwareMonitor(private val context: Context) {

    private var prevCpuTimes: Map<String, Pair<Long, Long>> = emptyMap()
    private var prevRxBytes: Long = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
    private var prevTxBytes: Long = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)
    private var prevNetTimeMs: Long = SystemClock.elapsedRealtime()

    private val cachedGpuInfo: Pair<String, String> by lazy { detectGpuRenderer() }

    fun getStaticDeviceInfo(): StaticDeviceInfo {
        val dm = context.resources.displayMetrics
        val uname = try {
            val u = Os.uname()
            "${u.sysname} ${u.release} (${u.machine})"
        } catch (_: Exception) {
            System.getProperty("os.version") ?: "N/A"
        }

        return StaticDeviceInfo(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL ?: "N/A",
            deviceCode = Build.DEVICE ?: "N/A",
            androidVersion = Build.VERSION.RELEASE ?: "N/A",
            sdkInt = Build.VERSION.SDK_INT,
            buildNumber = Build.DISPLAY ?: "N/A",
            kernelVersion = uname,
            socHardware = Build.HARDWARE ?: "N/A",
            board = Build.BOARD ?: "N/A",
            cpuAbi = Build.SUPPORTED_ABIS.joinToString(", ").ifEmpty { "N/A" },
            cpuCores = Runtime.getRuntime().availableProcessors(),
            gpuModel = cachedGpuInfo.first,
            gpuVendor = cachedGpuInfo.second,
            screenResolution = "${dm.widthPixels} x ${dm.heightPixels} px",
            screenDensityDpi = dm.densityDpi
        )
    }

    suspend fun collectSnapshot(allowElevatedFallback: Boolean = false): SystemSnapshot {
        return SystemSnapshot(
            cpu = readCpuTelemetry(allowElevatedFallback),
            ram = readRamTelemetry(),
            storage = readStorageTelemetry(),
            network = readNetworkTelemetry(),
            battery = readBatteryTelemetry(),
            gpu = readGpuTelemetry(allowElevatedFallback)
        )
    }

    private suspend fun readCpuTelemetry(allowElevatedFallback: Boolean): CpuTelemetry {
        val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val clocks = (0 until coreCount).map { idx ->
            val base = "/sys/devices/system/cpu/cpu$idx/cpufreq"
            CoreClockInfo(
                coreIndex = idx,
                curMhz = readLongFile("$base/scaling_cur_freq")?.div(1000L)?.toInt(),
                minMhz = readLongFile("$base/cpuinfo_min_freq")?.div(1000L)?.toInt(),
                maxMhz = readLongFile("$base/cpuinfo_max_freq")?.div(1000L)?.toInt(),
                governor = readTextFile("$base/scaling_governor")
            )
        }

        val currentTimes = readProcStatTimes(allowElevatedFallback)
        var totalUsage: Float? = null
        val perCoreUsage = MutableList<Float?>(coreCount) { null }

        if (currentTimes.isNotEmpty() && prevCpuTimes.isNotEmpty()) {
            totalUsage = computeCpuDelta(prevCpuTimes["cpu"], currentTimes["cpu"])
            for (i in 0 until coreCount) {
                perCoreUsage[i] = computeCpuDelta(prevCpuTimes["cpu$i"], currentTimes["cpu$i"])
            }
        }
        if (currentTimes.isNotEmpty()) {
            prevCpuTimes = currentTimes
        }

        val temp = readThermalTemperature(listOf("cpu", "soc", "mtktscpu", "ap"), allowElevatedFallback)

        return CpuTelemetry(
            totalUsagePercent = totalUsage,
            perCoreUsagePercent = perCoreUsage,
            coreClocks = clocks,
            temperatureCelsius = temp,
            architecture = System.getProperty("os.arch") ?: "N/A",
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "N/A",
            coreCount = coreCount,
            hardwareName = Build.HARDWARE ?: "N/A",
            procStatReadable = currentTimes.isNotEmpty()
        )
    }

    private suspend fun readProcStatTimes(allowElevatedFallback: Boolean): Map<String, Pair<Long, Long>> {
        val rawContent = readSystemNode("/proc/stat", allowElevatedFallback) ?: return emptyMap()
        return parseProcStatLines(rawContent)
    }

    private fun parseProcStatLines(content: String): Map<String, Pair<Long, Long>> {
        val result = mutableMapOf<String, Pair<Long, Long>>()
        content.lineSequence().forEach { line ->
            if (line.startsWith("cpu")) {
                val parts = line.trim().split(Regex("\\s+"))
                if (parts.size >= 5) {
                    val label = parts[0]
                    val values = parts.drop(1).mapNotNull { it.toLongOrNull() }
                    if (values.size >= 4) {
                        val idle = values[3] + values.getOrElse(4) { 0L }
                        val total = values.sum()
                        result[label] = total to idle
                    }
                }
            }
        }
        return result
    }

    private fun computeCpuDelta(prev: Pair<Long, Long>?, curr: Pair<Long, Long>?): Float? {
        if (prev == null || curr == null) return null
        val totalDelta = curr.first - prev.first
        val idleDelta = curr.second - prev.second
        if (totalDelta <= 0L) return null
        val active = (totalDelta - idleDelta).coerceAtLeast(0L)
        return ((active.toFloat() / totalDelta.toFloat()) * 100f).coerceIn(0f, 100f)
    }

    private suspend fun readThermalTemperature(
        keywords: List<String>,
        allowElevatedFallback: Boolean
    ): Float? {
        try {
            val thermalDir = File("/sys/class/thermal")
            val zones = thermalDir.listFiles { f -> f.name.startsWith("thermal_zone") }
            if (!zones.isNullOrEmpty()) {
                for (zone in zones.sortedBy { it.name }) {
                    val type = readSystemNode("${zone.absolutePath}/type", allowElevatedFallback)
                        ?.lowercase(Locale.US) ?: continue
                    if (keywords.any { type.contains(it) }) {
                        val raw = readSystemNode("${zone.absolutePath}/temp", allowElevatedFallback)
                            ?.trim()?.toLongOrNull() ?: continue
                        val celsius = if (raw > 1000L) raw / 1000f else raw.toFloat()
                        if (celsius in 15f..115f) return celsius
                    }
                }
            }
        } catch (_: Exception) {
        }

        if (allowElevatedFallback) {
            val res = PrivilegeManager.executeElevatedCommand(
                "for z in /sys/class/thermal/thermal_zone*; do echo \"$(cat \$z/type 2>/dev/null):$(cat \$z/temp 2>/dev/null)\"; done"
            )
            if (res.exitCode == 0 && res.stdout.isNotBlank()) {
                for (line in res.stdout.lineSequence()) {
                    val idx = line.indexOf(':')
                    if (idx <= 0) continue
                    val type = line.substring(0, idx).trim().lowercase(Locale.US)
                    val raw = line.substring(idx + 1).trim().toLongOrNull() ?: continue
                    if (keywords.any { type.contains(it) }) {
                        val celsius = if (raw > 1000L) raw / 1000f else raw.toFloat()
                        if (celsius in 15f..115f) return celsius
                    }
                }
            }
        }
        return null
    }

    private fun readRamTelemetry(): RamTelemetry {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val total = memInfo.totalMem.coerceAtLeast(1L)
        val avail = memInfo.availMem.coerceAtLeast(0L)
        val used = (total - avail).coerceAtLeast(0L)
        val pct = ((used.toFloat() / total.toFloat()) * 100f).coerceIn(0f, 100f)

        var cachedKb: Long? = null
        var buffersKb: Long? = null
        try {
            val procMem = File("/proc/meminfo")
            if (procMem.canRead()) {
                procMem.useLines { lines ->
                    lines.forEach { line ->
                        when {
                            line.startsWith("Cached:") -> cachedKb = extractMeminfoKb(line)
                            line.startsWith("Buffers:") -> buffersKb = extractMeminfoKb(line)
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }

        return RamTelemetry(
            totalBytes = total,
            availableBytes = avail,
            usedBytes = used,
            usagePercent = pct,
            cachedBytes = cachedKb?.times(1024L),
            buffersBytes = buffersKb?.times(1024L),
            lowMemory = memInfo.lowMemory
        )
    }

    private fun extractMeminfoKb(line: String): Long? {
        return line.split(Regex("\\s+")).getOrNull(1)?.toLongOrNull()
    }

    private fun readStorageTelemetry(): StorageTelemetry {
        val list = mutableListOf<StorageVolumeInfo>()

        val internalDir = Environment.getDataDirectory()
        buildVolumeInfo("Internal Storage", internalDir)?.let { list.add(it) }

        val externalDirs = context.getExternalFilesDirs(null)
        if (externalDirs.size > 1 && externalDirs[1] != null) {
            buildVolumeInfo("External Storage (SD)", externalDirs[1]!!)?.let { list.add(it) }
        }

        return StorageTelemetry(volumes = list)
    }

    private fun buildVolumeInfo(label: String, path: File): StorageVolumeInfo? {
        return try {
            val stat = StatFs(path.absolutePath)
            val total = stat.totalBytes.coerceAtLeast(1L)
            val free = stat.availableBytes.coerceAtLeast(0L)
            val used = (total - free).coerceAtLeast(0L)
            val pct = ((used.toFloat() / total.toFloat()) * 100f).coerceIn(0f, 100f)
            StorageVolumeInfo(
                label = label,
                path = path.absolutePath,
                totalBytes = total,
                usedBytes = used,
                freeBytes = free,
                usagePercent = pct
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun readNetworkTelemetry(): NetworkTelemetry {
        val nowMs = SystemClock.elapsedRealtime()
        val elapsedSec = ((nowMs - prevNetTimeMs).coerceAtLeast(100L)) / 1000.0

        val curRx = TrafficStats.getTotalRxBytes().coerceAtLeast(0L)
        val curTx = TrafficStats.getTotalTxBytes().coerceAtLeast(0L)

        val downRate = ((curRx - prevRxBytes).coerceAtLeast(0L) / elapsedSec).toLong()
        val upRate = ((curTx - prevTxBytes).coerceAtLeast(0L) / elapsedSec).toLong()

        prevRxBytes = curRx
        prevTxBytes = curTx
        prevNetTimeMs = nowMs

        val interfaceLabel = detectActiveNetworkInterface()
        val totalRate = downRate + upRate
        val graphPct = ((totalRate.toFloat() / 10_485_760f) * 100f).coerceIn(0f, 100f)

        return NetworkTelemetry(
            interfaceType = interfaceLabel,
            downloadBytesPerSec = downRate,
            uploadBytesPerSec = upRate,
            totalRxBytes = curRx,
            totalTxBytes = curTx,
            graphLoadPercent = graphPct
        )
    }

    private fun detectActiveNetworkInterface(): String {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return "Offline"
            val caps = cm.getNetworkCapabilities(network) ?: return "Offline"
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Connected"
            }
        } catch (_: Exception) {
            "N/A"
        }
    }

    private fun readBatteryTelemetry(): BatteryTelemetry {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percent = if (level >= 0 && scale > 0) ((level * 100) / scale).coerceIn(0, 100) else 0

        val statusInt = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val statusLabel = when (statusInt) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
            else -> "Unknown"
        }

        val pluggedInt = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val pluggedLabel = when (pluggedInt) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC Adapter"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Battery"
        }

        val voltageRaw = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1) ?: -1
        val voltageMv = if (voltageRaw > 0) voltageRaw else null

        val tempRaw = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val tempC = if (tempRaw > 0) tempRaw / 10f else null

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val rawCurrentUa = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val currentMa: Float? = if (rawCurrentUa != Int.MIN_VALUE && rawCurrentUa != 0) {
            if (abs(rawCurrentUa) > 10_000) rawCurrentUa / 1000f else rawCurrentUa.toFloat()
        } else {
            null
        }

        val powerWatts: Float? = if (voltageMv != null && currentMa != null) {
            (voltageMv * abs(currentMa)) / 1_000_000f
        } else {
            null
        }

        val healthInt = intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1
        val healthLabel = when (healthInt) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "N/A"
        }

        val tech = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.ifBlank { "N/A" } ?: "N/A"

        return BatteryTelemetry(
            percent = percent,
            statusLabel = statusLabel,
            pluggedLabel = pluggedLabel,
            voltageMv = voltageMv,
            currentMa = currentMa,
            powerWatts = powerWatts,
            temperatureCelsius = tempC,
            healthLabel = healthLabel,
            technology = tech
        )
    }

    private suspend fun readGpuTelemetry(allowElevatedFallback: Boolean): GpuTelemetry {
        val freqPaths = listOf(
            "/sys/class/misc/mali0/device/devfreq/gpufreq/cur_freq",
            "/sys/devices/platform/13040000.mali/devfreq/13040000.mali/cur_freq",
            "/sys/class/devfreq/13040000.mali/cur_freq",
            "/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq"
        )
        var freqMhz: Int? = null
        for (path in freqPaths) {
            val raw = readSystemNode(path, allowElevatedFallback)?.trim()?.toLongOrNull()
            if (raw != null && raw > 0L) {
                freqMhz = if (raw > 1_000_000L) (raw / 1_000_000L).toInt() else (raw / 1000L).toInt()
                break
            }
        }
        if (freqMhz == null) {
            val mtkDump = readSystemNode("/proc/gpufreq/gpufreq_var_dump", allowElevatedFallback)
            if (!mtkDump.isNullOrBlank()) {
                val match = Regex("freq:\\s*(\\d+)", RegexOption.IGNORE_CASE).find(mtkDump)
                val khz = match?.groupValues?.getOrNull(1)?.toLongOrNull()
                if (khz != null && khz > 0L) {
                    freqMhz = if (khz > 1_000_000L) (khz / 1_000_000L).toInt() else (khz / 1000L).toInt()
                }
            }
        }

        val loadPaths = listOf(
            "/sys/module/ged/parameters/gpu_loading",
            "/sys/kernel/ged/hal/gpu_utilization",
            "/sys/class/misc/mali0/device/utilization"
        )
        var utilization: Float? = null
        for (path in loadPaths) {
            val raw = readSystemNode(path, allowElevatedFallback)?.trim() ?: continue
            val firstToken = raw.split(Regex("[\\s,]+")).firstOrNull()?.toFloatOrNull()
            if (firstToken != null && firstToken in 0f..100f) {
                utilization = firstToken
                break
            }
        }

        val gpuTemp = readThermalTemperature(listOf("mtktsgpu", "gpu"), allowElevatedFallback)

        return GpuTelemetry(
            model = cachedGpuInfo.first,
            vendor = cachedGpuInfo.second,
            utilizationPercent = utilization,
            frequencyMhz = freqMhz,
            temperatureCelsius = gpuTemp
        )
    }

    private suspend fun readSystemNode(path: String, allowElevatedFallback: Boolean): String? {
        val direct = readTextFile(path)
        if (!direct.isNullOrBlank()) return direct
        if (!allowElevatedFallback) return null

        val res = PrivilegeManager.executeElevatedCommand("cat $path 2>/dev/null")
        return if (res.exitCode == 0 && res.stdout.isNotBlank()) res.stdout.trim() else null
    }

    private fun detectGpuRenderer(): Pair<String, String> {
        return try {
            val egl = EGLContext.getEGL() as EGL10
            val display = egl.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
            egl.eglInitialize(display, IntArray(2))
            val configSpec = intArrayOf(EGL10.EGL_RENDERABLE_TYPE, 4, EGL10.EGL_NONE)
            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            egl.eglChooseConfig(display, configSpec, configs, 1, numConfigs)
            val config = configs[0] ?: return "N/A" to "N/A"
            val surface = egl.eglCreatePbufferSurface(display, config, intArrayOf(EGL10.EGL_WIDTH, 1, EGL10.EGL_HEIGHT, 1, EGL10.EGL_NONE))
            val context = egl.eglCreateContext(display, config, EGL10.EGL_NO_CONTEXT, intArrayOf(0x3098, 2, EGL10.EGL_NONE))
            egl.eglMakeCurrent(display, surface, surface, context)

            val renderer = GLES20.glGetString(GLES20.GL_RENDERER) ?: "N/A"
            val vendor = GLES20.glGetString(GLES20.GL_VENDOR) ?: "N/A"

            egl.eglMakeCurrent(display, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT)
            egl.eglDestroySurface(display, surface)
            egl.eglDestroyContext(display, context)
            egl.eglTerminate(display)
            renderer to vendor
        } catch (_: Exception) {
            "N/A" to "N/A"
        }
    }

    private fun readLongFile(path: String): Long? {
        return readTextFile(path)?.toLongOrNull()
    }

    private fun readTextFile(path: String): String? {
        return try {
            val f = File(path)
            if (!f.canRead()) return null
            f.readText().trim().ifEmpty { null }
        } catch (_: Exception) {
            null
        }
    }
}

object FormatUtils {
    fun formatBytes(bytes: Long): String {
        val b = bytes.coerceAtLeast(0L)
        return when {
            b >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", b / 1_073_741_824.0)
            b >= 1_048_576L -> String.format(Locale.US, "%.1f MB", b / 1_048_576.0)
            b >= 1024L -> String.format(Locale.US, "%.1f KB", b / 1024.0)
            else -> "$b B"
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        return "${formatBytes(bytesPerSec)}/s"
    }
}
