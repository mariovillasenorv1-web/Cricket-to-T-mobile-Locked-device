package com.example.data

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ZipBundleExporter {

    fun suggestedZipFileName(diagnostics: DeviceDiagnostics): String {
        val safeModel = diagnostics.model
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "android" }
        val dateStamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        return "cricket-samsung-bundle-$safeModel-$dateStamp.zip"
    }

    fun buildBundleEntries(
        diagnostics: DeviceDiagnostics,
        liveSnapshot: LiveTelephonySnapshot?,
        selectedFamily: SupportedSamsungFamily? = diagnostics.matchedFamily
    ): Map<String, String> {
        val activeProfile = CricketS25FeSpecs.profileFor(
            selectedFamily ?: diagnostics.matchedFamily ?: SupportedSamsungFamily.GALAXY_S25_FE
        )
        val reportTxt = DiagnosticsReportFormatter.format(diagnostics, liveSnapshot)
        val apnTxt = CricketS25FeSpecs.formatAllApnAsText(activeProfile.family.displayTitle)
        val guideTxt = buildString {
            appendLine("=== ${activeProfile.family.displayTitle} (${activeProfile.family.primaryBadge}) -> Cricket Wireless Guide ===")
            appendLine("Compatible Series: Galaxy A54 5G • Galaxy S25 FE • Galaxy S26 Series")
            appendLine("SIM Hardware: ${activeProfile.simHardwareNote}")
            appendLine("One UI Unlock Note: ${activeProfile.oneUiUnlockNote}")
            appendLine()
            appendLine("[1. Carrier Unlock Steps]")
            CricketS25FeSpecs.unlockSteps.forEach { step ->
                appendLine("${step.stepNumber}. ${step.title}")
                appendLine("   ${step.detail}")
                step.pathHint?.let { appendLine("   Path: $it") }
            }
            appendLine()
            appendLine("[2. eSIM Activation]")
            CricketS25FeSpecs.esimActivationSteps.forEach { step ->
                appendLine("${step.stepNumber}. ${step.title}")
                appendLine("   ${step.detail}")
                step.pathHint?.let { appendLine("   Path: $it") }
            }
            appendLine()
            appendLine("[3. Manual Cricket APN Steps (One UI)]")
            CricketS25FeSpecs.manualApnGuideSteps.forEach { step ->
                appendLine("${step.stepNumber}. ${step.title}")
                appendLine("   Path: ${step.oneUiPath}")
                appendLine("   ${step.instructions}")
            }
        }.trimEnd()

        val apnJson = buildString {
            appendLine("{")
            appendLine("  \"targetDevice\": \"${escapeJson(activeProfile.family.displayTitle)}\",")
            appendLine("  \"supportedFamilies\": [\"Samsung Galaxy A54 5G\", \"Samsung Galaxy S25 FE\", \"Samsung Galaxy S26 Series\"],")
            appendLine("  \"carrier\": \"Cricket Wireless\",")
            appendLine("  \"byodUrl\": \"${escapeJson(CricketS25FeSpecs.CRICKET_BYOD_URL)}\",")
            append("  \"supportedLteBands\": [")
            append(activeProfile.supportedLteBands.joinToString(", ") { "\"${escapeJson(it)}\"" })
            appendLine("],")
            append("  \"supported5gBands\": [")
            append(activeProfile.supported5gBands.joinToString(", ") { "\"${escapeJson(it)}\"" })
            appendLine("],")
            appendLine("  \"apnProfile\": {")
            CricketS25FeSpecs.cricketApnFields.forEachIndexed { idx, field ->
                val comma = if (idx < CricketS25FeSpecs.cricketApnFields.lastIndex) "," else ""
                appendLine("    \"${escapeJson(field.key)}\": \"${escapeJson(field.value)}\"$comma")
            }
            appendLine("  }")
            append("}")
        }

        return linkedMapOf(
            "diagnostics-report.txt" to reportTxt,
            "cricket-apn-values.txt" to apnTxt,
            "cricket-apn-profile.json" to apnJson,
            "samsung-unlock-and-apn-guide.txt" to guideTxt
        )
    }

    private fun escapeJson(value: String): String =
        value.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")

    fun createZipBytes(
        diagnostics: DeviceDiagnostics,
        liveSnapshot: LiveTelephonySnapshot?
    ): ByteArray {
        val entries = buildBundleEntries(diagnostics, liveSnapshot)
        val baos = ByteArrayOutputStream()
        writeZipEntries(entries, baos)
        return baos.toByteArray()
    }

    private fun writeZipEntries(entries: Map<String, String>, outputStream: OutputStream) {
        ZipOutputStream(outputStream.buffered()).use { zip ->
            entries.forEach { (name, body) ->
                val entry = ZipEntry(name)
                zip.putNextEntry(entry)
                zip.write(body.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            zip.finish()
        }
    }

    fun saveBundleToDownloads(
        context: Context,
        fileName: String,
        diagnostics: DeviceDiagnostics,
        liveSnapshot: LiveTelephonySnapshot?
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/zip")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
        val entries = buildBundleEntries(diagnostics, liveSnapshot)
        return try {
            val wrote = resolver.openOutputStream(uri)?.use { stream ->
                writeZipEntries(entries, stream)
                true
            } ?: false
            if (wrote) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } else {
                resolver.delete(uri, null, null)
            }
            wrote
        } catch (_: Exception) {
            resolver.delete(uri, null, null)
            false
        }
    }

    fun writeBundleToUri(
        context: Context,
        uri: Uri,
        diagnostics: DeviceDiagnostics,
        liveSnapshot: LiveTelephonySnapshot?
    ): Boolean {
        val entries = buildBundleEntries(diagnostics, liveSnapshot)
        return try {
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                writeZipEntries(entries, stream)
                true
            } ?: false
        } catch (_: Exception) {
            false
        }
    }

    fun shareZipBundle(
        context: Context,
        fileName: String,
        diagnostics: DeviceDiagnostics,
        liveSnapshot: LiveTelephonySnapshot?
    ): Boolean {
        return try {
            val bundlesDir = File(context.cacheDir, "bundles").apply { mkdirs() }
            val outFile = File(bundlesDir, fileName)
            outFile.outputStream().use { stream ->
                writeZipEntries(buildBundleEntries(diagnostics, liveSnapshot), stream)
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Cricket Samsung Setup Bundle ($fileName)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Share Setup .zip Bundle").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }
}
