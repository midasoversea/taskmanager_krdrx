package com.krdrx.systemtaskmanager.permissions

import android.content.pm.PackageManager
import com.krdrx.systemtaskmanager.core.PrivilegeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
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
            return@withContext runProcess(listOf("su", "-c", command))
        }
        if (isShizukuRunning() && isShizukuPermissionGranted()) {
            return@withContext runShizukuProcess(listOf("sh", "-c", command))
        }
        runProcess(listOf("sh", "-c", command))
    }

    private fun runProcess(cmd: List<String>): ShellCommandResult {
        return try {
            val process = ProcessBuilder(cmd).start()
            val outBuilder = StringBuilder()
            val errBuilder = StringBuilder()

            val outThread = Thread {
                BufferedReader(InputStreamReader(process.inputStream)).useLines { lines ->
                    lines.forEach { outBuilder.append(it).append('\n') }
                }
            }
            val errThread = Thread {
                BufferedReader(InputStreamReader(process.errorStream)).useLines { lines ->
                    lines.forEach { errBuilder.append(it).append('\n') }
                }
            }
            outThread.start()
            errThread.start()

            val finished = process.waitFor(6000, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                return ShellCommandResult(-1, outBuilder.toString(), "Command timeout")
            }
            outThread.join(1000)
            errThread.join(1000)

            ShellCommandResult(
                exitCode = process.exitValue(),
                stdout = outBuilder.toString(),
                stderr = errBuilder.toString()
            )
        } catch (e: Throwable) {
            ShellCommandResult(-1, "", e.message ?: "Execution failed")
        }
    }

    @Suppress("DEPRECATION")
    private fun runShizukuProcess(cmd: List<String>): ShellCommandResult {
        return try {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            method.isAccessible = true
            val process = method.invoke(null, cmd.toTypedArray(), null, null) as Process

            val outBuilder = StringBuilder()
            val errBuilder = StringBuilder()

            val outThread = Thread {
                BufferedReader(InputStreamReader(process.inputStream)).useLines { lines ->
                    lines.forEach { outBuilder.append(it).append('\n') }
                }
            }
            val errThread = Thread {
                BufferedReader(InputStreamReader(process.errorStream)).useLines { lines ->
                    lines.forEach { errBuilder.append(it).append('\n') }
                }
            }
            outThread.start()
            errThread.start()

            val finished = process.waitFor(6000, TimeUnit.MILLISECONDS)
            if (!finished) {
                process.destroyForcibly()
                return ShellCommandResult(-1, outBuilder.toString(), "Shizuku command timeout")
            }
            outThread.join(1000)
            errThread.join(1000)

            ShellCommandResult(
                exitCode = process.exitValue(),
                stdout = outBuilder.toString(),
                stderr = errBuilder.toString()
            )
        } catch (e: Throwable) {
            ShellCommandResult(-1, "", e.cause?.message ?: e.message ?: "Shizuku execution error")
        }
    }
}
