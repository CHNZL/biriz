package com.example.util

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.concurrent.atomic.AtomicLong

/**
 * Firestore günlük kota aşımı (RESOURCE_EXHAUSTED / HTTP 429) durumlarını algılayan
 * ve tüm uygulama genelinde gereksiz yeniden deneme fırtınalarını engelleyen merkezi koruma katmanı.
 *
 * Kota dolduğunda:
 * - Arka plan senkronizasyonu (WorkManager) 60 dakika boyunca duraklatılır.
 * - Ön plan otomatik yeniden denemeleri 2 dakika boyunca bastırılır ve yerel önbellek korunur.
 * - Kullanıcıya ağ hatası yerine anlaşılır kota mesajı gösterilebilir.
 */
object FirestoreQuotaGuard {

    private const val TAG = "FirestoreQuotaGuard"
    const val FOREGROUND_COOLDOWN_MS = 2 * 60_000L
    const val BACKGROUND_COOLDOWN_MS = 60 * 60_000L

    const val QUOTA_USER_MESSAGE =
        "Sunucu günlük kullanım kotası geçici olarak doldu. Kayıtlı verileriniz cihazınızda korunuyor; lütfen daha sonra tekrar deneyin."

    private val lastQuotaHitAtMs = AtomicLong(0L)

    fun isQuotaHttpCode(httpCode: Int): Boolean = httpCode == 429

    fun isQuotaExceededError(error: Throwable?): Boolean {
        if (error == null) return false
        var cursor: Throwable? = error
        var depth = 0
        while (cursor != null && depth < 6) {
            if (cursor is FirebaseFirestoreException &&
                cursor.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
            ) {
                return true
            }
            val msg = cursor.message?.lowercase().orEmpty()
            if (msg.contains("resource_exhausted") ||
                msg.contains("quota exceeded") ||
                msg.contains("daily usage limits") ||
                msg.contains("http 429")
            ) {
                return true
            }
            cursor = cursor.cause
            depth++
        }
        return false
    }

    fun recordQuotaExceeded(source: String, nowMs: Long = System.currentTimeMillis()) {
        val prev = lastQuotaHitAtMs.getAndSet(nowMs)
        if (nowMs - prev > 15_000L) {
            try {
                Log.w(TAG, "Firestore quota exceeded detected at [$source]; activating cooldown guard.")
            } catch (_: Throwable) {
            }
        }
    }

    fun isForegroundCoolingDown(nowMs: Long = System.currentTimeMillis()): Boolean {
        val last = lastQuotaHitAtMs.get()
        return last > 0L && (nowMs - last) in 0L until FOREGROUND_COOLDOWN_MS
    }

    fun isBackgroundCoolingDown(nowMs: Long = System.currentTimeMillis()): Boolean {
        val last = lastQuotaHitAtMs.get()
        return last > 0L && (nowMs - last) in 0L until BACKGROUND_COOLDOWN_MS
    }

    fun lastQuotaHitTimestampMs(): Long = lastQuotaHitAtMs.get()

    fun reset() {
        lastQuotaHitAtMs.set(0L)
    }
}
