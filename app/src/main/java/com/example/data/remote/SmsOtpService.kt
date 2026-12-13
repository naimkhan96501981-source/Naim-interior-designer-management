package com.example.data.remote

import android.util.Base64
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface SmsDispatchResult {
    data class Sent(val providerMessageId: String) : SmsDispatchResult
    data class Failure(val reason: String, val isConfigMissing: Boolean = false) : SmsDispatchResult
}

interface SmsOtpService {
    fun isGatewayConfigured(): Boolean
    suspend fun sendOtpSms(e164Phone: String, otpCode: String, purposeLabel: String): SmsDispatchResult
}

class TwilioSmsOtpService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) : SmsOtpService {

    override fun isGatewayConfigured(): Boolean {
        val sid = BuildConfig.TWILIO_ACCOUNT_SID.trim()
        val token = BuildConfig.TWILIO_AUTH_TOKEN.trim()
        val from = BuildConfig.TWILIO_FROM_NUMBER.trim()
        return sid.isNotEmpty() &&
            token.isNotEmpty() &&
            from.isNotEmpty() &&
            !sid.startsWith("YOUR_") &&
            !token.startsWith("YOUR_") &&
            !from.startsWith("YOUR_")
    }

    override suspend fun sendOtpSms(
        e164Phone: String,
        otpCode: String,
        purposeLabel: String
    ): SmsDispatchResult = withContext(Dispatchers.IO) {
        val sid = BuildConfig.TWILIO_ACCOUNT_SID.trim()
        val token = BuildConfig.TWILIO_AUTH_TOKEN.trim()
        val from = BuildConfig.TWILIO_FROM_NUMBER.trim()

        if (!isGatewayConfigured()) {
            return@withContext SmsDispatchResult.Failure(
                reason = "SMS OTP gateway credentials are not configured. Set TWILIO_ACCOUNT_SID, TWILIO_AUTH_TOKEN, and TWILIO_FROM_NUMBER in the AI Studio Secrets panel to send real SMS OTPs.",
                isConfigMissing = true
            )
        }

        val messageBody = "NAIM INTERIOR DESIGNER PRO: Your $purposeLabel verification OTP is $otpCode. Valid for 5 minutes. Do not share this code."
        val formBody = FormBody.Builder()
            .add("To", e164Phone)
            .add("From", from)
            .add("Body", messageBody)
            .build()

        val credentials = "$sid:$token"
        val basicAuth = "Basic " + Base64.encodeToString(credentials.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

        val request = Request.Builder()
            .url("https://api.twilio.com/2010-04-01/Accounts/$sid/Messages.json")
            .header("Authorization", basicAuth)
            .post(formBody)
            .build()

        return@withContext try {
            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    val messageSid = runCatching {
                        JSONObject(rawBody).optString("sid", "SM_DISPATCHED")
                    }.getOrDefault("SM_DISPATCHED")
                    SmsDispatchResult.Sent(messageSid)
                } else {
                    val apiError = runCatching {
                        JSONObject(rawBody).optString("message").takeIf { it.isNotBlank() }
                    }.getOrNull() ?: "SMS gateway rejected request (HTTP ${response.code})."
                    SmsDispatchResult.Failure(apiError)
                }
            }
        } catch (e: Exception) {
            SmsDispatchResult.Failure(
                reason = "Network error sending SMS OTP: ${e.localizedMessage ?: "Please check internet connectivity."}"
            )
        }
    }
}
