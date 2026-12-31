package com.tiendatv.player.data.network

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.tiendatv.player.config.AppConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.MessageDigest
import java.util.Locale

data class PromoFlyer(
    val id: String = "",
    val title: String = "",
    val imageEn: String = "",
    val imageEs: String = "",
    val qrUrl: String = "",
    val qrLabel: String = "",
    val durationSec: Int = 9
)

data class MacActivationResponse(
    val status: String = "pending", // active | pending | paused | expired | error
    val mac: String = "",
    val client: String = "",
    val screen: String = "",
    val serverUrl: String = "",
    val backupServerUrls: String = "",
    val contentLanguage: String = "ALL",
    val username: String = "",
    val password: String = "",
    val expiresAt: String = "",
    val daysLeft: Int = 0,
    val message: String = ""
)

object MacActivationClient {
    private val gson = Gson()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    @SuppressLint("HardwareIds")
    fun getDeviceMacId(context: Context): String {
        val rawId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty().ifBlank {
            "${Build.BRAND}_${Build.MODEL}_${Build.FINGERPRINT}"
        }
        val digest = MessageDigest.getInstance("SHA-256").digest("tiendatv_mac:$rawId".toByteArray(Charsets.UTF_8))
        return (0 until 6).joinToString(":") { i ->
            String.format(Locale.US, "%02X", digest[i].toInt() and 0xFF)
        }
    }

    suspend fun checkActivation(
        macId: String,
        existingUsername: String = "",
        existingPassword: String = "",
        existingLabel: String = ""
    ): Result<MacActivationResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val modelName = listOf(Build.MANUFACTURER, Build.MODEL)
                .map { it.orEmpty().trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(" ")
            val bodyMap = LinkedHashMap<String, String>()
            bodyMap["mac"] = macId
            bodyMap["app_key"] = AppConfig.MAC_API_SECRET
            bodyMap["model"] = modelName
            if (existingUsername.isNotBlank() && existingPassword.isNotBlank()) {
                bodyMap["existing_user"] = existingUsername
                bodyMap["existing_pass"] = existingPassword
                bodyMap["existing_label"] = existingLabel
            }
            val payload = gson.toJson(bodyMap)
            val req = Request.Builder()
                .url(AppConfig.MAC_API_URL)
                .header("User-Agent", AppConfig.USER_AGENT)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            NetworkModule.apiClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful && raw.isBlank()) {
                    error("HTTP ${resp.code}")
                }
                val obj = JsonParser.parseString(raw).asJsonObject
                MacActivationResponse(
                    status = obj.get("status")?.asString ?: "pending",
                    mac = obj.get("mac")?.asString ?: macId,
                    client = obj.get("client")?.asString ?: "",
                    screen = obj.get("screen")?.asString ?: "",
                    serverUrl = obj.get("serverUrl")?.asString ?: "",
                    backupServerUrls = obj.get("backupServerUrls")?.asString ?: "",
                    contentLanguage = obj.get("contentLanguage")?.takeIf { !it.isJsonNull }?.asString ?: "ALL",
                    username = obj.get("username")?.asString ?: "",
                    password = obj.get("password")?.asString ?: "",
                    expiresAt = obj.get("expiresAt")?.asString ?: "",
                    daysLeft = obj.get("daysLeft")?.asInt ?: 0,
                    message = obj.get("message")?.asString ?: ""
                )
            }
        }
    }

    suspend fun fetchActivePromos(): List<PromoFlyer> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = gson.toJson(
                mapOf(
                    "action" to "promos",
                    "app_key" to AppConfig.MAC_API_SECRET
                )
            )
            val req = Request.Builder()
                .url(AppConfig.MAC_API_URL)
                .header("User-Agent", AppConfig.USER_AGENT)
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            NetworkModule.apiClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful || raw.isBlank()) return@use emptyList<PromoFlyer>()
                val obj = JsonParser.parseString(raw).asJsonObject
                val arr = obj.getAsJsonArray("promos") ?: return@use emptyList<PromoFlyer>()
                buildList<PromoFlyer> {
                    for (el in arr) {
                        if (!el.isJsonObject) continue
                        val p = el.asJsonObject
                        val imgEn = p.get("imageEn")?.takeIf { !it.isJsonNull }?.asString.orEmpty().trim()
                        val imgEs = p.get("imageEs")?.takeIf { !it.isJsonNull }?.asString.orEmpty().trim()
                        if (imgEn.isBlank() && imgEs.isBlank()) continue
                        val dur = (p.get("durationSec")?.takeIf { !it.isJsonNull }?.asInt ?: 9).coerceIn(5, 20)
                        add(
                            PromoFlyer(
                                id = p.get("id")?.takeIf { !it.isJsonNull }?.asString.orEmpty(),
                                title = p.get("title")?.takeIf { !it.isJsonNull }?.asString.orEmpty(),
                                imageEn = imgEn,
                                imageEs = imgEs,
                                qrUrl = p.get("qrUrl")?.takeIf { !it.isJsonNull }?.asString.orEmpty().trim(),
                                qrLabel = p.get("qrLabel")?.takeIf { !it.isJsonNull }?.asString.orEmpty().trim(),
                                durationSec = dur
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}
