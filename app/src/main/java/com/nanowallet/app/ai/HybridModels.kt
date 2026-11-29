package com.nanowallet.app.ai

import com.google.firebase.Firebase
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.InferenceSource
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.generationConfig
import com.nanowallet.app.BuildConfig
import com.nanowallet.app.data.Origin

/**
 * The two Firebase AI Logic hybrid models NanoWallet uses. No API key in code: the Gemini Developer
 * API key stays in Firebase, the project is identified by google-services.json, calls are App Check
 * protected.
 *
 *  - [parser]: PREFER_ON_DEVICE. Gemini Nano reads each notification locally; cloud only if the
 *    phone has no Nano (text is redacted first, see [Redactor]).
 *  - [strictParser]: ONLY_ON_DEVICE. "Strict privacy" switch: notification text never leaves the phone.
 *  - [analyst]: PREFER_IN_CLOUD. Month insights from AGGREGATES only (no raw notifications);
 *    when offline it falls back to Nano on the device.
 */
@OptIn(PublicPreviewAPI::class)
object HybridModels {
    private val ai get() = Firebase.ai(backend = GenerativeBackend.googleAI())

    private fun mode(name: String): InferenceMode = when (name.uppercase()) {
        "PREFER_IN_CLOUD" -> InferenceMode.PREFER_IN_CLOUD
        "ONLY_ON_DEVICE" -> InferenceMode.ONLY_ON_DEVICE
        "ONLY_IN_CLOUD" -> InferenceMode.ONLY_IN_CLOUD
        else -> InferenceMode.PREFER_ON_DEVICE
    }

    private const val PARSER_SYSTEM = "You read bank and payment app notifications and extract the transaction. " +
        "Notifications may be in Russian, Kazakh or English. Never invent amounts: copy the number from the text."

    val parser by lazy {
        ai.generativeModel(
            modelName = BuildConfig.CLOUD_MODEL,
            generationConfig = generationConfig { temperature = 0f },
            onDeviceConfig = OnDeviceConfig(
                mode = mode(BuildConfig.INFERENCE_MODE),
                maxOutputTokens = 200, // one small JSON object; on-device limit is 256
                temperature = 0f,
            ),
        )
    }

    val strictParser by lazy {
        ai.generativeModel(
            modelName = BuildConfig.CLOUD_MODEL,
            onDeviceConfig = OnDeviceConfig(mode = InferenceMode.ONLY_ON_DEVICE, maxOutputTokens = 200, temperature = 0f),
        )
    }

    val analyst by lazy {
        ai.generativeModel(
            modelName = BuildConfig.CLOUD_MODEL,
            generationConfig = generationConfig { temperature = 0.4f; maxOutputTokens = 700 },
            onDeviceConfig = OnDeviceConfig(mode = InferenceMode.PREFER_IN_CLOUD, maxOutputTokens = 256, temperature = 0.3f),
        )
    }

    fun originOf(source: InferenceSource?): Origin = when (source) {
        InferenceSource.ON_DEVICE -> Origin.ON_DEVICE
        else -> Origin.IN_CLOUD
    }

    internal const val PARSER_INSTRUCTIONS = PARSER_SYSTEM
}
