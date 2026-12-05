package com.example.util

import android.util.Log
import com.example.data.model.NotificationType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Sıfır Firestore okuma/yazma kotası tüketen Cloudflare Workers + Ücretsiz FCM HTTP v1
 * anlık bildirim rölesi istemcisi.
 *
 * - Cihaz FCM token'ını sınıf bazında Cloudflare Durable Object'e kaydeder (/tahta/api/push/register).
 * - Duyuru, mesaj, yıldız ödülü veya Günün Soruları yayınlandığında uygulama tamamen kapalı olsa
 *   dahi hedef velilere/öğretmene 1-2 saniye içinde anlık FCM bildirimi tetikler (/tahta/api/push/notify).
 * - Cloudflare Worker tarafında push rotası henüz yayında değilse (404/405) 10 dakika sessizce
 *   geri çekilir; uygulama yerel/zamanlanmış bildirim akışıyla sorunsuz çalışmaya devam eder.
 */
object CloudflarePushRelayHelper {

    private const val TAG = "BirizCfPushRelay"
    private const val BASE_PUSH_URL = "https://cihanogretmen.com/tahta/api/push"
    private const val UNSUPPORTED_BACKOFF_MS = 10L * 60_000L
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(6, TimeUnit.SECONDS)
            .writeTimeout(6, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var endpointUnsupportedUntilMs: Long = 0L

    fun cleanClassId(raw: String?): String {
        return raw.orEmpty().trim().replace(Regex("[^A-Za-z0-9_-]"), "")
    }

    data class PushRegisterPayload(
        val classId: String,
        val token: String,
        val role: String,
        val email: String,
        val studentIds: List<String>
    )

    data class PushNotifyPayload(
        val classId: String,
        val targetRole: String,
        val targetStudentIds: List<String>,
        val targetEmail: String,
        val title: String,
        val body: String,
        val type: String,
        val notifId: String,
        val targetSubPage: String,
        val targetId: String
    )

    fun buildRegisterRequest(
        classId: String,
        token: String,
        role: String,
        email: String,
        studentIds: Collection<String>
    ): PushRegisterPayload {
        return PushRegisterPayload(
            classId = cleanClassId(classId),
            token = token.trim(),
            role = if (role.equals("teacher", ignoreCase = true)) "teacher" else "parent",
            email = email.trim().lowercase(),
            studentIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        )
    }

    fun buildNotifyRequest(
        classId: String,
        targetRole: String,
        targetStudentIds: Collection<String> = emptyList(),
        targetEmail: String = "",
        title: String,
        body: String,
        type: NotificationType,
        notifId: String,
        targetSubPage: String,
        targetId: String = ""
    ): PushNotifyPayload {
        return PushNotifyPayload(
            classId = cleanClassId(classId),
            targetRole = targetRole.trim().lowercase(),
            targetStudentIds = targetStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            targetEmail = targetEmail.trim().lowercase(),
            title = title.trim().take(120),
            body = body.trim().take(240),
            type = type.name,
            notifId = notifId.trim().ifBlank { "push_${System.currentTimeMillis()}" },
            targetSubPage = targetSubPage.trim().ifBlank { "HOME" },
            targetId = targetId.trim()
        )
    }

    fun buildRegisterPayload(
        classId: String,
        token: String,
        role: String,
        email: String,
        studentIds: Collection<String>
    ): JSONObject {
        val model = buildRegisterRequest(classId, token, role, email, studentIds)
        val arr = JSONArray()
        model.studentIds.forEach { arr.put(it) }
        return JSONObject().apply {
            put("classId", model.classId)
            put("token", model.token)
            put("role", model.role)
            put("email", model.email)
            put("studentIds", arr)
        }
    }

    fun buildNotifyPayload(
        classId: String,
        targetRole: String,
        targetStudentIds: Collection<String> = emptyList(),
        targetEmail: String = "",
        title: String,
        body: String,
        type: NotificationType,
        notifId: String,
        targetSubPage: String,
        targetId: String = ""
    ): JSONObject {
        val model = buildNotifyRequest(
            classId = classId,
            targetRole = targetRole,
            targetStudentIds = targetStudentIds,
            targetEmail = targetEmail,
            title = title,
            body = body,
            type = type,
            notifId = notifId,
            targetSubPage = targetSubPage,
            targetId = targetId
        )
        val arr = JSONArray()
        model.targetStudentIds.forEach { arr.put(it) }
        return JSONObject().apply {
            put("classId", model.classId)
            put("targetRole", model.targetRole)
            put("targetStudentIds", arr)
            if (model.targetEmail.isNotBlank()) put("targetEmail", model.targetEmail)
            put("title", model.title)
            put("body", model.body)
            put("type", model.type)
            put("notifId", model.notifId)
            put("targetSubPage", model.targetSubPage)
            if (model.targetId.isNotBlank()) put("targetId", model.targetId)
        }
    }

    fun registerDeviceToken(
        classId: String,
        token: String,
        role: String,
        email: String,
        studentIds: Collection<String> = emptyList()
    ) {
        val cleanId = cleanClassId(classId)
        val cleanToken = token.trim()
        if (cleanId.length < 2 || cleanId == "default" || cleanToken.length < 10) return
        if (System.currentTimeMillis() < endpointUnsupportedUntilMs) return

        val payload = buildRegisterPayload(cleanId, cleanToken, role, email, studentIds)
        postAsync("$BASE_PUSH_URL/register?classId=$cleanId", payload)
    }

    fun unregisterDeviceToken(classId: String, token: String) {
        val cleanId = cleanClassId(classId)
        val cleanToken = token.trim()
        if (cleanId.length < 2 || cleanId == "default" || cleanToken.length < 10) return
        if (System.currentTimeMillis() < endpointUnsupportedUntilMs) return

        val payload = JSONObject().apply {
            put("classId", cleanId)
            put("token", cleanToken)
        }
        postAsync("$BASE_PUSH_URL/unregister?classId=$cleanId", payload)
    }

    fun notifyPush(
        classId: String,
        targetRole: String,
        targetStudentIds: Collection<String> = emptyList(),
        targetEmail: String = "",
        title: String,
        body: String,
        type: NotificationType,
        notifId: String,
        targetSubPage: String,
        targetId: String = ""
    ) {
        val cleanId = cleanClassId(classId)
        if (cleanId.length < 2 || cleanId == "default" || title.isBlank()) return
        if (System.currentTimeMillis() < endpointUnsupportedUntilMs) return

        val payload = buildNotifyPayload(
            classId = cleanId,
            targetRole = targetRole,
            targetStudentIds = targetStudentIds,
            targetEmail = targetEmail,
            title = title,
            body = body,
            type = type,
            notifId = notifId,
            targetSubPage = targetSubPage,
            targetId = targetId
        )
        postAsync("$BASE_PUSH_URL/notify?classId=$cleanId", payload)
    }

    private fun postAsync(url: String, payload: JSONObject) {
        scope.launch {
            try {
                val req = Request.Builder()
                    .url(url)
                    .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                    .header("Accept", "application/json")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.code == 404 || resp.code == 405 || resp.code == 501) {
                        endpointUnsupportedUntilMs = System.currentTimeMillis() + UNSUPPORTED_BACKOFF_MS
                    }
                }
            } catch (e: Exception) {
                Log.d(TAG, "Push relay skipped: ${e.message}")
            }
        }
    }

    internal fun resetBackoffForTests() {
        endpointUnsupportedUntilMs = 0L
    }
}
