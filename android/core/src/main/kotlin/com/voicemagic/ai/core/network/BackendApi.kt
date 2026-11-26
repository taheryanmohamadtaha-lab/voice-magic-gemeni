package com.voicemagic.ai.core.network

import com.voicemagic.ai.audio.DspParameters
import com.voicemagic.ai.audio.WavAudioProcessor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import java.io.File
import java.util.concurrent.TimeUnit

data class HealthResponse(
    val status: String,
    val ai_provider: String,
    val cloud_ai_configured: Boolean
)

data class AiConvertResponse(
    val status: String,
    val provider: String,
    val credits_remaining: Int,
    val is_ai_generated: Boolean,
    val message: String,
    val audio_base64: String? = null
)

data class PurchaseVerifyRequest(
    val purchase_token: String,
    val product_id: String,
    val user_id: String
)

data class PurchaseVerifyResponse(
    val valid: Boolean,
    val is_premium: Boolean,
    val credits_added: Int,
    val total_credits: Int
)

interface VoiceMagicApiService {
    @GET("api/v1/health")
    suspend fun health(): HealthResponse

    @Multipart
    @POST("api/v1/ai/convert")
    suspend fun convertVoice(
        @Part file: MultipartBody.Part,
        @Part("target_profile") targetProfile: okhttp3.RequestBody,
        @Part("consent_confirmed") consentConfirmed: okhttp3.RequestBody
    ): AiConvertResponse

    @POST("api/v1/billing/verify")
    suspend fun verifyPurchase(@Body req: PurchaseVerifyRequest): PurchaseVerifyResponse
}

object BackendClientFactory {
    fun create(baseUrl: String): VoiceMagicApiService? {
        if (baseUrl.isBlank() || (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://"))) {
            return null
        }
        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(VoiceMagicApiService::class.java)
    }
}

sealed class AiConversionResult {
    data class Success(
        val outputFile: File,
        val providerLabel: String,
        val isDemoMode: Boolean,
        val message: String
    ) : AiConversionResult()

    data class Unavailable(val reasonFa: String, val reasonEn: String) : AiConversionResult()
}

interface AiVoiceProvider {
    suspend fun convert(
        inputWav: File,
        outputWav: File,
        profileName: String,
        pitchBias: Float,
        formantBias: Float,
        consentConfirmed: Boolean
    ): AiConversionResult
}

/**
 * Honest local demonstration mode: applies deterministic DSP profile shaping locally
 * and clearly labels the output as Local Demo (not neural cloud cloning).
 */
class LocalDemoAiProvider : AiVoiceProvider {
    override suspend fun convert(
        inputWav: File,
        outputWav: File,
        profileName: String,
        pitchBias: Float,
        formantBias: Float,
        consentConfirmed: Boolean
    ): AiConversionResult {
        if (!consentConfirmed) {
            return AiConversionResult.Unavailable(
                reasonFa = "تایید رضایت صریح کاربر الزامی است.",
                reasonEn = "Explicit user consent is required."
            )
        }
        val wav = WavAudioProcessor.readWav(inputWav)
        val processed = WavAudioProcessor.applyEffect(
            wav,
            DspParameters(
                pitchSemitones = pitchBias,
                formantShift = formantBias,
                eqHighDb = 2f,
                noiseGateThreshold = 0.01f
            )
        )
        WavAudioProcessor.writeWav(outputWav, processed)
        return AiConversionResult.Success(
            outputFile = outputWav,
            providerLabel = "Local DSP Demo",
            isDemoMode = true,
            message = "Processed locally in Demo Mode (no cloud AI server configured)."
        )
    }
}

class BackendCloudAiProvider(private val baseUrl: String) : AiVoiceProvider {
    override suspend fun convert(
        inputWav: File,
        outputWav: File,
        profileName: String,
        pitchBias: Float,
        formantBias: Float,
        consentConfirmed: Boolean
    ): AiConversionResult {
        if (!consentConfirmed) {
            return AiConversionResult.Unavailable(
                reasonFa = "پیش از ارسال صدا به سرور، تایید رضایت صریح الزامی است.",
                reasonEn = "Explicit consent is required before uploading audio."
            )
        }
        val api = BackendClientFactory.create(baseUrl)
            ?: return AiConversionResult.Unavailable(
                reasonFa = "آدرس سرور بک‌اند در تنظیمات وارد نشده است.",
                reasonEn = "Backend server URL is not configured in Settings."
            )
        return try {
            val health = api.health()
            if (!health.cloud_ai_configured) {
                return AiConversionResult.Unavailable(
                    reasonFa = "سرویس هوش مصنوعی ابری روی سرور پیکربندی نشده است (${health.ai_provider}).",
                    reasonEn = "Cloud AI provider is not configured on backend (${health.ai_provider})."
                )
            }
            val filePart = MultipartBody.Part.createFormData(
                "file",
                inputWav.name,
                inputWav.asRequestBody("audio/wav".toMediaTypeOrNull())
            )
            val res = api.convertVoice(
                file = filePart,
                targetProfile = profileName.toRequestBody("text/plain".toMediaTypeOrNull()),
                consentConfirmed = "true".toRequestBody("text/plain".toMediaTypeOrNull())
            )
            if (!res.audio_base64.isNullOrBlank()) {
                val bytes = android.util.Base64.decode(res.audio_base64, android.util.Base64.DEFAULT)
                outputWav.writeBytes(bytes)
                AiConversionResult.Success(
                    outputFile = outputWav,
                    providerLabel = res.provider,
                    isDemoMode = false,
                    message = res.message
                )
            } else {
                AiConversionResult.Unavailable(res.message, res.message)
            }
        } catch (e: Exception) {
            AiConversionResult.Unavailable(
                reasonFa = "خطا در ارتباط با سرور: ${e.localizedMessage ?: "نامشخص"}",
                reasonEn = "Backend connection error: ${e.localizedMessage ?: "Unknown"}"
            )
        }
    }
}
