package com.krdrx.systemtaskmanager.permissions

import android.content.pm.PackageManager
import com.krdrx.systemtaskmanager.core.PrivilegeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit

data class ShellCommandResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String
)

data class PrivilegeStatus(
    val activeMode: PrivilegeMode,
    val shizukuRunning: Boolean,
    val shizukuGranted: Boolean,
    val rootAvailable: Boolean
)

object PrivilegeManager {

    private const val SHIZUKU_REQUEST_CODE = 3001
    private var cachedRootAvailable: Boolean? = null

    fun isShizukuRunning(): Boolean {
        return try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
    }

    fun isShizukuPermissionGranted(): Boolean {
        return try {
            if (!isShizukuRunning()) return false
            if (Shizuku.isPreV11()) false
            else Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
    }

    fun requestShizukuPermission(): Boolean {
        return try {
            if (!isShizukuRunning()) return false
            if (Shizuku.isPreV11()) return false
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return true
            if (Shizuku.shouldShowRequestPermissionRationale()) return false
            Shizuku.requestPermission(SHIZUKU_REQUEST_CODE)
            true
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun checkRootAvailable(forceRecheck: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        if (!forceRecheck && cachedRootAvailable != null) {
            return@withContext cachedRootAvailable!!
        }
        val available = try {
            val proc = ProcessBuilder("su", "-c", "id").start()
            val finished = proc.waitFor(2500, TimeUnit.MILLISECONDS)
            if (!finished) {
                proc.destroyForcibly()
                false
            } else {
                val out = proc.inputStream.bufferedReader().readText()
                proc.exitValue() == 0 && out.contains("uid=0")
            }
        } catch (_: Throwable) {
            false
        }
        cachedRootAvailable = available
        available
    }

    suspend fun inspectPrivilegeStatus(forceRootRecheck: Boolean = false): PrivilegeStatus {
        val shizukuRun = isShizukuRunning()
        val shizukuPerm = isShizukuPermissionGranted()
        val rootOk = checkRootAvailable(forceRootRecheck)

        val mode = when {
            rootOk -> PrivilegeMode.ROOT
            shizukuRun && shizukuPerm -> PrivilegeMode.SHIZUKU
            else -> PrivilegeMode.STANDARD
        }

        return PrivilegeStatus(
            activeMode = mode,
            shizukuRunning = shizukuRun,
            shizukuGranted = shizukuPerm,
            rootAvailable = rootOk
        )
    }

    suspend fun executeElevatedCommand(command: String): ShellCommandResult = withContext(Dispatchers.IO) {
        if (checkRootAvailable()) {
            return@withContext runStandardProcess(listOf("su", "-c", command))
        }
        if (isShizukuRunning() && isShizukuPermissionGranted()) {
            return@withContext runShizukuProcess(listOf("sh", "-c", command))
        }
        runStandardProcess(listOf("sh", "-c", command))
    }

    private fun runStandardProcess(cmd: List<String>): ShellCommandResult {
        return try {
            val process = ProcessBuilder(cmd).start()
            val outText = BufferedReader(InputStreamReader(process.inputStream)).readText()
            val errText = BufferedReader(InputStreamReader(process.errorStream)).readText()
            val code = process.waitFor()
            ShellCommandResult(exitCode = code, stdout = outText, stderr = errText)
        } catch (e: Throwable) {
            ShellCommandResult(-1, "", e.message ?: "Execution failed")
        }
    }

    private fun runShizukuProcess(cmd: List<String>): ShellCommandResult {
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            val process = method.invoke(null, cmd.toTypedArray(), null, null) as ShizukuRemoteProcess
            val outText = BufferedReader(InputStreamReader(process.inputStream)).readText()
            val errText = BufferedReader(InputStreamReader(process.errorStream)).readText()
            val code = process.waitFor()
            ShellCommandResult(exitCode = code, stdout = outText, stderr = errText)
        } catch (e: Throwable) {
            ShellCommandResult(-1, "", e.cause?.message ?: e.message ?: "Shizuku execution error")
        }
    }
}
