package com.example.shizuku

import androidx.annotation.Keep
import java.io.BufferedReader
import java.io.InputStreamReader
import kotlin.system.exitProcess

class ShizukuDiagnosticsService @Keep constructor() : IShizukuDiagnosticsService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun readReadOnlyCarrierProps(): String {
        val props = listOf(
            "ro.product.model",
            "ro.csc.sales_code",
            "ro.boot.carrierid",
            "gsm.sim.state",
            "gsm.operator.alpha",
            "gsm.operator.numeric",
            "ro.build.version.oneui"
        )
        return buildString {
            props.forEach { key ->
                val value = runGetProp(key).ifBlank { "—" }
                appendLine("$key: $value")
            }
        }.trimEnd()
    }

    private fun runGetProp(key: String): String {
        return try {
            val process = ProcessBuilder("getprop", key)
                .redirectErrorStream(true)
                .start()
            val output = BufferedReader(InputStreamReader(process.inputStream)).use {
                it.readText().trim()
            }
            process.waitFor()
            output
        } catch (_: Exception) {
            ""
        }
    }
}
