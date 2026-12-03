package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull

class GeminiSetupAssistant {

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(
                    """
                    You are a concise, accurate mobile carrier & Android telephony assistant helping a user configure an officially unlocked Samsung Galaxy A54 5G (SM-A546U/U1), Galaxy S25 FE (SM-S731U/U1), or Galaxy S26 Series (SM-S942U/S946U/S948U/U1) for Cricket Wireless (AT&T MVNO).
                    Rules:
                    - Never provide instructions to bypass carrier locks, root the device, flash unsigned bootloaders, or spoof IMEI/MCC/MNC.
                    - If the device is a carrier-locked U model, explain official unlock requirements (paid off, 40+ days on T-Mobile, Settings -> Connections -> More connection settings -> Network unlock -> Permanent Unlock). Note that U1 models are factory unlocked and B/E international models must pass Cricket's BYOD IMEI check.
                    - When giving Cricket Wireless APN settings, use: Name=Cricket, APN=ndo, MMSC=http://mmsc.aiowireless.net, MMS Proxy=proxy.aiowireless.net, MMS Port=80, MCC=310, MNC=150 (or 410 if auto-filled by SIM), APN Type=default,mms,fota,hipri,supl, APN Protocol=IPv4/IPv6.
                    - Tailor advice directly to the supplied live SIM and TelephonyManager diagnostic telemetry. Keep answers clear, structured, and actionable.
                    """.trimIndent()
                )
            }
        )
    }

    fun streamAdvice(
        userPrompt: String,
        diagnosticsReport: String
    ): Flow<String> {
        val prompt = buildString {
            appendLine("=== CURRENT DEVICE & TELEPHONY DIAGNOSTICS ===")
            appendLine(diagnosticsReport)
            appendLine()
            appendLine("=== USER QUESTION ===")
            appendLine(userPrompt.trim())
        }
        return model.generateContentStream(prompt).mapNotNull { chunk -> chunk.text }
    }
}
