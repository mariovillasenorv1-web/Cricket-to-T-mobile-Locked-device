package com.example.data

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import com.example.BuildConfig
import com.example.shizuku.IShizukuDiagnosticsService
import com.example.shizuku.ShizukuDiagnosticsService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import kotlin.coroutines.resume

enum class ShizukuConnectionState {
    CONNECTED_AUTHORIZED,
    CONNECTED_NEEDS_PERMISSION,
    INSTALLED_NOT_RUNNING,
    NOT_INSTALLED
}

data class AdvancedToolsStatus(
    val shizukuInstalled: Boolean = false,
    val shizukuBinderAlive: Boolean = false,
    val shizukuPermissionGranted: Boolean = false,
    val shizukuUid: Int? = null,
    val shizukuApiVersion: Int? = null,
    val isRunningShizukuCheck: Boolean = false,
    val shizukuOutput: String? = null,
    val shizukuError: String? = null,
    val kernelSuNextInstalled: Boolean = false,
    val legacyKernelSuInstalled: Boolean = false,
    val suBinaryPath: String? = null,
    val isRunningKernelSuNextCheck: Boolean = false,
    val kernelSuNextOutput: String? = null,
    val kernelSuNextError: String? = null
) {
    val shizukuConnectionState: ShizukuConnectionState
        get() = toShizukuConnectionState(
            installed = shizukuInstalled,
            binderAlive = shizukuBinderAlive,
            permissionGranted = shizukuPermissionGranted
        )

    val hasAnyKernelSuManager: Boolean
        get() = kernelSuNextInstalled || legacyKernelSuInstalled
}

fun toShizukuConnectionState(
    installed: Boolean,
    binderAlive: Boolean,
    permissionGranted: Boolean
): ShizukuConnectionState = when {
    binderAlive && permissionGranted -> ShizukuConnectionState.CONNECTED_AUTHORIZED
    binderAlive -> ShizukuConnectionState.CONNECTED_NEEDS_PERMISSION
    installed -> ShizukuConnectionState.INSTALLED_NOT_RUNNING
    else -> ShizukuConnectionState.NOT_INSTALLED
}

object AdvancedToolsBridge {

    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val SHIZUKU_INFO_URL = "https://shizuku.rikka.app/"
    const val KERNELSU_NEXT_PACKAGE = "com.rifsxd.ksunext"
    const val LEGACY_KERNELSU_PACKAGE = "me.weishu.kernelsu"
    const val KERNELSU_NEXT_INFO_URL = "https://github.com/KernelSU-Next/KernelSU-Next"
    const val SHIZUKU_REQUEST_CODE = 4201

    private val suCandidatePaths = listOf(
        "/data/adb/ksud",
        "/data/adb/ksu/bin/su",
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/vendor/bin/su"
    )

    fun readStatus(
        context: Context,
        previous: AdvancedToolsStatus = AdvancedToolsStatus()
    ): AdvancedToolsStatus {
        val shizukuInstalled = isPackageInstalled(context, SHIZUKU_PACKAGE)
        val binderAlive = try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }
        val permissionGranted = if (binderAlive) {
            try {
                !Shizuku.isPreV11() &&
                    Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
            } catch (_: Throwable) {
                false
            }
        } else {
            false
        }
        val uid = if (binderAlive) {
            try {
                Shizuku.getUid()
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
        val version = if (binderAlive) {
            try {
                Shizuku.getVersion()
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }

        val ksuNextInstalled = isPackageInstalled(context, KERNELSU_NEXT_PACKAGE)
        val legacyKsuInstalled = isPackageInstalled(context, LEGACY_KERNELSU_PACKAGE)
        val suPath = suCandidatePaths.firstOrNull { path ->
            try {
                File(path).exists()
            } catch (_: SecurityException) {
                false
            }
        }

        return previous.copy(
            shizukuInstalled = shizukuInstalled,
            shizukuBinderAlive = binderAlive,
            shizukuPermissionGranted = permissionGranted,
            shizukuUid = uid,
            shizukuApiVersion = version,
            kernelSuNextInstalled = ksuNextInstalled,
            legacyKernelSuInstalled = legacyKsuInstalled,
            suBinaryPath = suPath
        )
    }

    fun requestShizukuPermission(): Boolean {
        return try {
            if (!Shizuku.pingBinder() || Shizuku.isPreV11()) {
                false
            } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                true
            } else {
                Shizuku.requestPermission(SHIZUKU_REQUEST_CODE)
                true
            }
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun runShizukuDiagnostics(context: Context): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (!Shizuku.pingBinder()) {
                return@withContext Result.failure(
                    IllegalStateException("Shizuku service is not running. Start Shizuku via Wireless Debugging or ADB first.")
                )
            }
            if (Shizuku.isPreV11()) {
                return@withContext Result.failure(
                    IllegalStateException("Shizuku v11+ is required.")
                )
            }
            if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
                return@withContext Result.failure(
                    IllegalStateException("Shizuku permission is not granted yet. Tap Grant Permission first.")
                )
            }

            val output = withTimeoutOrNull(8_000L) {
                bindAndReadShizukuService(context)
            } ?: return@withContext Result.failure(
                IllegalStateException("Timed out connecting to Shizuku diagnostics UserService.")
            )
            Result.success(output)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private suspend fun bindAndReadShizukuService(context: Context): String =
        suspendCancellableCoroutine { cont ->
            val userServiceArgs = Shizuku.UserServiceArgs(
                ComponentName(context.packageName, ShizukuDiagnosticsService::class.java.name)
            )
                .daemon(false)
                .processNameSuffix("shizuku_diag")
                .debuggable(BuildConfig.DEBUG)
                .version(1)

            val connection = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                    val binder = IShizukuDiagnosticsService.Stub.asInterface(service)
                    val result = try {
                        binder?.readReadOnlyCarrierProps() ?: "No data returned from Shizuku service"
                    } catch (e: Exception) {
                        "Shizuku service error: ${e.localizedMessage ?: "Unknown"}"
                    } finally {
                        try {
                            Shizuku.unbindUserService(userServiceArgs, this, true)
                        } catch (_: Throwable) {
                        }
                    }
                    if (cont.isActive) cont.resume(result)
                }

                override fun onServiceDisconnected(name: ComponentName?) {
                    if (cont.isActive) {
                        cont.resume("Shizuku service disconnected before returning telemetry.")
                    }
                }
            }

            Shizuku.bindUserService(userServiceArgs, connection)
            cont.invokeOnCancellation {
                try {
                    Shizuku.unbindUserService(userServiceArgs, connection, true)
                } catch (_: Throwable) {
                }
            }
        }

    suspend fun runKernelSuNextReadOnlyDiagnostics(): Result<String> = withContext(Dispatchers.IO) {
        try {
            val command = "getprop ro.product.model; getprop ro.csc.sales_code; getprop ro.boot.carrierid; getprop gsm.sim.state; getprop gsm.operator.alpha; getprop ro.build.version.oneui"
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            val raw = BufferedReader(InputStreamReader(process.inputStream)).use {
                it.readText().trim()
            }
            val exit = process.waitFor()
            if (exit != 0) {
                return@withContext Result.failure(
                    IllegalStateException(
                        raw.ifBlank { "KernelSU-Next su denied or unavailable (exit code $exit)." }
                    )
                )
            }
            val lines = raw.lines()
            val labels = listOf(
                "ro.product.model",
                "ro.csc.sales_code",
                "ro.boot.carrierid",
                "gsm.sim.state",
                "gsm.operator.alpha",
                "ro.build.version.oneui"
            )
            val formatted = labels.mapIndexed { index, key ->
                "$key: ${lines.getOrNull(index)?.ifBlank { "—" } ?: "—"}"
            }.joinToString("\n")
            Result.success(formatted)
        } catch (t: Throwable) {
            Result.failure(
                IllegalStateException(
                    "KernelSU-Next / su is not active on this device (${t.localizedMessage ?: "unavailable"})."
                )
            )
        }
    }

    fun openPackageOrUrl(
        context: Context,
        packageName: String,
        fallbackUrl: String
    ): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            return try {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                true
            } catch (_: ActivityNotFoundException) {
                openUrl(context, fallbackUrl)
            }
        }
        return openUrl(context, fallbackUrl)
    }

    private fun openUrl(context: Context, url: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    private fun isPackageInstalled(context: Context, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
