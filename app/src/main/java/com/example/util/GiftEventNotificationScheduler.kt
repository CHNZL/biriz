package com.example.util

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.model.BirizNotification
import com.example.data.model.GiftEventConfig
import com.example.data.model.GiftEventEngine
import com.example.data.model.GiftEventWindowStatus
import com.example.data.model.NotificationType
import com.example.data.repository.GiftEventPersistenceHelper
import java.util.concurrent.TimeUnit

/**
 * Google Play politikalarına %100 uyumlu (SCHEDULE_EXACT_ALARM gerektirmeyen)
 * zamanlanmış Sürpriz Hediye açılış bildirimi işçisi.
 *
 * Planlanan saat (varsayılan 31 Aralık 18:00) geldiğinde veli cihazında yerel olarak tetiklenir,
 * kampanyanın hâlâ aktif olduğunu doğrular ve tema uyumlu bildirimi gösterir.
 */
class GiftEventRevealWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val classId = inputData.getString(KEY_CLASS_ID).orEmpty().trim()
        val expectedCampaignId = inputData.getString(KEY_CAMPAIGN_ID).orEmpty().trim()
        val linkedIdsCsv = inputData.getString(KEY_LINKED_STUDENT_IDS).orEmpty().trim()
        if (classId.isBlank() || expectedCampaignId.isBlank()) return Result.success()

        val linkedIds = linkedIdsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
        // Sunucudan 1 belgelik güncel durumu kontrol et (az önce ön planda çekildiyse önbellekten kullan)
        val config = GiftEventPersistenceHelper.fetchConfigIfStale(
            context = applicationContext,
            classId = classId,
            force = false,
            ttlMs = 2L * 60_000L
        ) ?: GiftEventPersistenceHelper.loadConfigLocal(applicationContext, classId)
            ?: return Result.success()

        if (!config.isEnabled || config.campaignId != expectedCampaignId) {
            return Result.success()
        }

        val status = GiftEventEngine.resolveWindowStatus(config)
        if (status != GiftEventWindowStatus.ACTIVE) {
            return Result.success()
        }

        // Test öğrencisi kısıtı varsa yalnızca o öğrencinin velisine bildirim göster
        val visibleForDevice = linkedIds.isEmpty() || linkedIds.any {
            GiftEventEngine.isVisibleForStudent(config, it)
        }
        if (!visibleForDevice) {
            return Result.success()
        }

        if (GiftEventPersistenceHelper.hasNotifiedCampaignLocally(applicationContext, classId, config.campaignId)) {
            return Result.success()
        }

        val notif = BirizNotification(
            id = "gift_reveal_${config.campaignId}",
            title = config.theme.notificationOpenTitle,
            message = config.theme.notificationOpenBody,
            timestamp = System.currentTimeMillis(),
            type = NotificationType.STAR_REWARD,
            targetSubPageName = "GIFT_EVENT",
            targetId = linkedIds.firstOrNull { GiftEventEngine.isVisibleForStudent(config, it) }.orEmpty(),
            isRead = false
        )
        SystemActivityNotificationHelper.showNotification(
            context = applicationContext,
            notification = notif,
            isRecipientTeacher = false
        )
        GiftEventPersistenceHelper.markCampaignNotifiedLocally(applicationContext, classId, config.campaignId)
        return Result.success()
    }

    companion object {
        const val KEY_CLASS_ID = "class_id"
        const val KEY_CAMPAIGN_ID = "campaign_id"
        const val KEY_LINKED_STUDENT_IDS = "linked_student_ids"
    }
}

object GiftEventNotificationScheduler {

    private fun uniqueWorkName(classId: String): String = "biriz_gift_reveal_${classId.trim()}"

    fun syncScheduledNotification(
        context: Context,
        classId: String,
        config: GiftEventConfig?,
        linkedStudentIds: List<String>
    ) {
        if (classId.isBlank() || classId == "default") return
        val appCtx = context.applicationContext ?: context
        val workManager = try {
            WorkManager.getInstance(appCtx)
        } catch (_: Exception) {
            return
        }

        if (config == null || !config.isEnabled || config.campaignId.isBlank()) {
            workManager.cancelUniqueWork(uniqueWorkName(classId))
            return
        }

        val visibleForAnyChild = linkedStudentIds.isEmpty() || linkedStudentIds.any {
            GiftEventEngine.isVisibleForStudent(config, it)
        }
        if (!visibleForAnyChild) {
            workManager.cancelUniqueWork(uniqueWorkName(classId))
            return
        }

        if (GiftEventPersistenceHelper.hasNotifiedCampaignLocally(appCtx, classId, config.campaignId)) {
            workManager.cancelUniqueWork(uniqueWorkName(classId))
            return
        }

        val nowMs = System.currentTimeMillis()
        if (config.hasEndTime && config.endAtMs > 0L && nowMs >= config.endAtMs) {
            workManager.cancelUniqueWork(uniqueWorkName(classId))
            return
        }

        // Manuel hemen açılmışsa FCM üzerinden zaten bildirim gidiyor; yerel zamanlayıcıya gerek yok
        if (config.openImmediately) {
            workManager.cancelUniqueWork(uniqueWorkName(classId))
            return
        }

        val delayMs = config.scheduledRevealAtMs - nowMs
        if (delayMs <= 0L) {
            // Açılış saati geçmiş: son 24 saat içinde açıldıysa ve bildirilmediyse 1 kez nazikçe bildir
            if (nowMs - config.scheduledRevealAtMs <= 24L * 60L * 60_000L) {
                enqueueRevealWork(workManager, classId, config.campaignId, linkedStudentIds, 2_000L)
            } else {
                workManager.cancelUniqueWork(uniqueWorkName(classId))
            }
            return
        }

        enqueueRevealWork(workManager, classId, config.campaignId, linkedStudentIds, delayMs)
    }

    private fun enqueueRevealWork(
        workManager: WorkManager,
        classId: String,
        campaignId: String,
        linkedStudentIds: List<String>,
        delayMs: Long
    ) {
        val data = Data.Builder()
            .putString(GiftEventRevealWorker.KEY_CLASS_ID, classId)
            .putString(GiftEventRevealWorker.KEY_CAMPAIGN_ID, campaignId)
            .putString(GiftEventRevealWorker.KEY_LINKED_STUDENT_IDS, linkedStudentIds.joinToString(","))
            .build()

        val request = OneTimeWorkRequestBuilder<GiftEventRevealWorker>()
            .setInitialDelay(delayMs.coerceAtLeast(1_000L), TimeUnit.MILLISECONDS)
            .setInputData(data)
            .build()

        workManager.enqueueUniqueWork(
            uniqueWorkName(classId),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
