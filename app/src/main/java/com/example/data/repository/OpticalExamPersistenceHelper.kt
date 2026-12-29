package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.model.NotificationType
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalLongitudinalAnalyticsEngine
import com.example.data.model.OpticalPenaltyRule
import com.example.data.model.OpticalSectionSummary
import com.example.data.model.OpticalSheetLayoutType
import com.example.data.model.OpticalStudentScanResult
import com.example.data.model.OpticalSubjectConfig
import com.example.data.model.PublishedOpticalExamStats
import com.example.data.model.PublishedStudentStanding
import com.example.data.model.PublishedSubjectClassStat
import com.example.util.ActivityPulseDomain
import com.example.util.ClassActivityPulseHelper
import com.example.util.CloudflarePushRelayHelper
import com.example.util.FirestoreProvider
import com.example.util.FirestoreQuotaGuard
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Optik Sınav Tanımları ve Okunan Sonuçlar için Kota Dostu Kalıcılık Yöneticisi.
 *
 * - Yerel SharedPreferences JSON önbelleği anında UI'ı besler (0 ms bekleme).
 * - Bulut Firestore senkronizasyonu (`classrooms/{classId}/optical_exams` ve `optical_results`)
 *   yalnızca tek seferlik .get() ve 30 sn cooldown korumasıyla çalışır (0 canlı dinleyici!).
 */
object OpticalExamPersistenceHelper {

    private const val TAG = "OpticalExamPersistence"
    private const val PREFS_NAME = "biriz_optical_exams_prefs"
    private const val KEY_EXAMS_PREFIX = "exams_"
    private const val KEY_RESULTS_PREFIX = "results_"
    private const val KEY_DELETED_EXAMS_PREFIX = "deleted_exams_"
    private const val KEY_PENDING_DELETE_EXAMS_PREFIX = "pending_del_exams_"
    private const val KEY_SEEDED_DEFAULT_PREFIX = "seeded_default_"
    private const val COLL_EXAMS = "optical_exams"
    private const val COLL_RESULTS = "optical_results"
    private const val FETCH_COOLDOWN_MS = 30_000L
    private const val KEY_PARENT_PUB_EXAMS_PREFIX = "parent_pub_exams_"
    private const val KEY_PARENT_PUB_RESULTS_PREFIX = "parent_pub_results_"
    private const val KEY_PARENT_PUB_SYNC_PREFIX = "parent_pub_sync_"
    private const val KEY_PARENT_PUB_PULSE_TS_PREFIX = "parent_pub_pulse_ts_"
    private const val KEY_PARENT_NUM_CHECKED_EXAMS_PREFIX = "parent_num_checked_exams_"
    private const val KEY_CLOUD_SYNCED_RESULT_SIGS_PREFIX = "cloud_synced_res_sigs_"
    private const val KEY_TEACHER_ALL_RESULTS_SYNC_PREFIX = "teacher_all_results_sync_"
    const val PARENT_EXAMS_TTL_MS = 15L * 60_000L
    private const val ALL_RESULTS_COOLDOWN_MS = 15L * 60_000L
    internal const val ALL_RESULTS_PERSISTED_TTL_MS = 6L * 60L * 60_000L
    internal const val SELECTIVE_EXAM_FETCH_MAX = 4

    private val prefsLock = Any()
    private val lastExamsFetchMs = mutableMapOf<String, Long>()
    private val lastResultsFetchMs = mutableMapOf<String, Long>()
    private val lastAllResultsFetchMs = ConcurrentHashMap<String, Long>()
    private val lastParentExamsFetchMs = ConcurrentHashMap<String, Long>()

    data class ParentOpticalExamsBundle(
        val publishedExams: List<OpticalExamDefinition> = emptyList(),
        val studentResultsByExamId: Map<String, OpticalStudentScanResult> = emptyMap()
    )

    private fun getFirestore(context: Context): FirebaseFirestore? {
        return try {
            FirestoreProvider.get(context)
        } catch (_: Exception) {
            null
        }
    }

    fun hasSeededDefaultExam(context: Context, classId: String): Boolean {
        if (classId.isBlank() || classId == "default") return false
        return synchronized(prefsLock) {
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getBoolean("$KEY_SEEDED_DEFAULT_PREFIX$classId", false)
            } catch (_: Exception) {
                false
            }
        }
    }

    fun markDefaultExamSeeded(context: Context, classId: String) {
        if (classId.isBlank() || classId == "default") return
        synchronized(prefsLock) {
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean("$KEY_SEEDED_DEFAULT_PREFIX$classId", true)
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    private fun loadStringSet(context: Context, key: String): Set<String> {
        return synchronized(prefsLock) {
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getStringSet(key, emptySet())
                    ?.toSet()
                    .orEmpty()
            } catch (_: Exception) {
                emptySet()
            }
        }
    }

    private fun saveStringSet(context: Context, key: String, values: Set<String>) {
        synchronized(prefsLock) {
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putStringSet(key, values.toSet())
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    private fun resultSyncSignature(res: OpticalStudentScanResult): String {
        val answersDigest = res.answersBySubject.entries
            .sortedBy { it.key }
            .joinToString(";") { (subjId, ans) -> "$subjId:${ans.joinToString("")}" }
            .hashCode()
        return "${res.id}|${res.scannedAt}|${res.studentId.trim()}|${res.studentNumber.trim()}|${res.booklet}|$answersDigest"
    }

    private fun cloudSyncedSigsKey(classId: String, examId: String): String =
        "$KEY_CLOUD_SYNCED_RESULT_SIGS_PREFIX${classId}_$examId"

    private fun loadCloudSyncedResultSigs(context: Context, classId: String, examId: String): Set<String> {
        if (classId.isBlank() || examId.isBlank()) return emptySet()
        return loadStringSet(context, cloudSyncedSigsKey(classId, examId))
    }

    private fun recordCloudSyncedResults(
        context: Context,
        classId: String,
        examId: String,
        results: List<OpticalStudentScanResult>
    ) {
        if (classId.isBlank() || examId.isBlank() || results.isEmpty()) return
        val key = cloudSyncedSigsKey(classId, examId)
        val updatedIds = results.map { it.id }.toSet()
        val kept = loadStringSet(context, key).filterNot { sig ->
            val idPart = sig.substringBefore('|')
            idPart in updatedIds
        }
        val newSigs = results.map { resultSyncSignature(it) }
        saveStringSet(context, key, (kept + newSigs).toSet())
    }

    private fun removeCloudSyncedResultId(context: Context, classId: String, examId: String, resultId: String) {
        if (classId.isBlank() || examId.isBlank() || resultId.isBlank()) return
        val key = cloudSyncedSigsKey(classId, examId)
        val current = loadStringSet(context, key)
        if (current.isEmpty()) return
        val filtered = current.filterNot { it.substringBefore('|') == resultId }.toSet()
        if (filtered.size != current.size) {
            saveStringSet(context, key, filtered)
        }
    }

    fun loadDeletedExamIds(context: Context, classId: String): Set<String> {
        if (classId.isBlank() || classId == "default") return emptySet()
        return loadStringSet(context, "$KEY_DELETED_EXAMS_PREFIX$classId")
    }

    /**
     * Saf birim test edilebilir birleştirici:
     * - Silinmiş (tombstone) sınav ID'lerini her iki listeden de kesin olarak çıkarır.
     * - Buluta henüz yüklenememiş (ör. çevrimdışı/kota) yerel sınavları silmeden korur.
     * - Aynı ID'de daha güncel `updatedAt` sürümünü tercih eder.
     */
    fun mergeRemoteAndLocalExams(
        local: List<OpticalExamDefinition>,
        remote: List<OpticalExamDefinition>,
        deletedIds: Set<String>
    ): List<OpticalExamDefinition> {
        val byId = LinkedHashMap<String, OpticalExamDefinition>()
        local.forEach { ex ->
            if (ex.id.isNotBlank() && ex.id !in deletedIds) {
                byId[ex.id] = ex
            }
        }
        remote.forEach { ex ->
            if (ex.id.isNotBlank() && ex.id !in deletedIds) {
                val existing = byId[ex.id]
                // Eşit zaman damgasında yerel değişiklik (cevap anahtarı vb.) her zaman korunur
                if (existing == null || ex.updatedAt > existing.updatedAt) {
                    byId[ex.id] = ex
                }
            }
        }
        return OpticalLongitudinalAnalyticsEngine.sortExamsNewestFirst(byId.values.toList())
    }

    // =========================================================================
    // 1. Optik Sınav Tanımları (CRUD + Bulut Eşitleme)
    // =========================================================================

    fun loadExamsLocal(context: Context, classId: String): List<OpticalExamDefinition> {
        if (classId.isBlank() || classId == "default") return emptyList()
        return synchronized(prefsLock) {
            try {
                val raw = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("$KEY_EXAMS_PREFIX$classId", null)
                    ?: return@synchronized emptyList()
                val arr = JSONArray(raw)
                val out = mutableListOf<OpticalExamDefinition>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { parseExamFromJson(it, classId)?.let(out::add) }
                }
                OpticalLongitudinalAnalyticsEngine.sortExamsNewestFirst(out)
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    private fun saveExamsLocal(context: Context, classId: String, exams: List<OpticalExamDefinition>) {
        if (classId.isBlank() || classId == "default") return
        synchronized(prefsLock) {
            try {
                val arr = JSONArray()
                exams.distinctBy { it.id }.forEach { arr.put(examToJson(it)) }
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString("$KEY_EXAMS_PREFIX$classId", arr.toString())
                    .commit()
            } catch (_: Exception) {
            }
        }
    }

    fun saveExamLocalOnly(
        context: Context,
        classId: String,
        exam: OpticalExamDefinition
    ): OpticalExamDefinition {
        if (classId.isBlank() || classId == "default") return exam
        val appCtx = context.applicationContext ?: context
        val current = loadExamsLocal(appCtx, classId)
        val prevSame = current.firstOrNull { it.id == exam.id }
        val nextTimestamp = maxOf(System.currentTimeMillis(), (prevSame?.updatedAt ?: 0L) + 1L)
        val stamped = exam.copy(classId = classId, updatedAt = nextTimestamp)

        markDefaultExamSeeded(appCtx, classId)
        val deletedIds = loadDeletedExamIds(appCtx, classId)
        if (stamped.id in deletedIds) {
            saveStringSet(appCtx, "$KEY_DELETED_EXAMS_PREFIX$classId", deletedIds - stamped.id)
        }
        val pendingDeletes = loadStringSet(appCtx, "$KEY_PENDING_DELETE_EXAMS_PREFIX$classId")
        if (stamped.id in pendingDeletes) {
            saveStringSet(appCtx, "$KEY_PENDING_DELETE_EXAMS_PREFIX$classId", pendingDeletes - stamped.id)
        }
        saveExamsLocal(appCtx, classId, listOf(stamped) + current.filterNot { it.id == stamped.id })
        return stamped
    }

    suspend fun fetchExamsIfStale(
        context: Context,
        classId: String,
        force: Boolean = false
    ): List<OpticalExamDefinition> {
        if (classId.isBlank() || classId == "default") return emptyList()
        val appCtx = context.applicationContext ?: context
        val deletedIds = loadDeletedExamIds(appCtx, classId)
        val local = loadExamsLocal(appCtx, classId).filterNot { it.id in deletedIds }
        val now = System.currentTimeMillis()
        if (!force && now - (lastExamsFetchMs[classId] ?: 0L) < FETCH_COOLDOWN_MS) {
            return local
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return local
        val db = getFirestore(appCtx) ?: return local

        // Önce bekleyen bulut silme işlemlerini sessizce temizlemeyi dene
        val pendingDeletes = loadStringSet(appCtx, "$KEY_PENDING_DELETE_EXAMS_PREFIX$classId")
        if (pendingDeletes.isNotEmpty()) {
            val remainingPending = pendingDeletes.toMutableSet()
            for (delId in pendingDeletes) {
                try {
                    deleteExamFromCloudOnly(db, classId, delId)
                    remainingPending.remove(delId)
                } catch (e: Exception) {
                    if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "opt_exam_del:$delId", classId, "optical")
                        break
                    }
                }
            }
            saveStringSet(appCtx, "$KEY_PENDING_DELETE_EXAMS_PREFIX$classId", remainingPending)
        }

        return try {
            val snap = db.collection("classrooms").document(classId)
                .collection(COLL_EXAMS)
                .get()
                .await()
            lastExamsFetchMs[classId] = System.currentTimeMillis()
            val remote = snap.documents.mapNotNull { parseExamFromSnapshot(it, classId) }
            // Ağ isteği sürerken kaydedilen cevap anahtarlarını ezmemek için yereli taze oku
            val freshDeletedIds = loadDeletedExamIds(appCtx, classId)
            val freshLocal = loadExamsLocal(appCtx, classId).filterNot { it.id in freshDeletedIds }
            val merged = mergeRemoteAndLocalExams(freshLocal, remote, freshDeletedIds)
            saveExamsLocal(appCtx, classId, merged)
            if (merged.isNotEmpty()) {
                markDefaultExamSeeded(appCtx, classId)
            }
            merged
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "opt_exams:$classId", classId, "optical")
            } else {
                Log.w(TAG, "fetchExamsIfStale hatası: ${e.message}")
            }
            loadExamsLocal(appCtx, classId).filterNot { it.id in loadDeletedExamIds(appCtx, classId) }
        }
    }

    suspend fun saveExam(
        context: Context,
        classId: String,
        exam: OpticalExamDefinition
    ): Boolean {
        if (classId.isBlank() || classId == "default") return false
        val appCtx = context.applicationContext ?: context
        val stamped = saveExamLocalOnly(appCtx, classId, exam)

        val db = getFirestore(appCtx) ?: return true
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return true
        return try {
            withContext(NonCancellable) {
                db.collection("classrooms").document(classId)
                    .collection(COLL_EXAMS).document(stamped.id)
                    .set(examToFirestoreMap(stamped))
                    .await()
            }
            true
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "opt_exam_save:${stamped.id}", classId, "optical")
            } else {
                Log.w(TAG, "saveExam hatası: ${e.message}")
            }
            false
        }
    }

    private suspend fun deleteExamFromCloudOnly(
        db: FirebaseFirestore,
        classId: String,
        examId: String
    ) {
        db.collection("classrooms").document(classId)
            .collection(COLL_EXAMS).document(examId)
            .delete()
            .await()
        val resSnap = db.collection("classrooms").document(classId)
            .collection(COLL_RESULTS)
            .whereEqualTo("examId", examId)
            .get()
            .await()
        if (resSnap.documents.isNotEmpty()) {
            resSnap.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
    }

    suspend fun deleteExam(
        context: Context,
        classId: String,
        examId: String
    ): Boolean {
        if (classId.isBlank() || examId.isBlank()) return false
        val appCtx = context.applicationContext ?: context
        // 1. Mezar taşı (tombstone) yaz ve varsayılan şablonun tekrar otomatik üretilmesini engelle
        markDefaultExamSeeded(appCtx, classId)
        val nextDeleted = loadDeletedExamIds(appCtx, classId) + examId
        saveStringSet(appCtx, "$KEY_DELETED_EXAMS_PREFIX$classId", nextDeleted)
        val nextPending = loadStringSet(appCtx, "$KEY_PENDING_DELETE_EXAMS_PREFIX$classId") + examId
        saveStringSet(appCtx, "$KEY_PENDING_DELETE_EXAMS_PREFIX$classId", nextPending)

        // 2. Yerel sınav ve sonuçları anında sil
        val remaining = loadExamsLocal(appCtx, classId).filterNot { it.id == examId }
        saveExamsLocal(appCtx, classId, remaining)
        saveResultsLocal(appCtx, classId, examId, emptyList())

        val db = getFirestore(appCtx) ?: return true
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return false
        return try {
            withContext(NonCancellable) {
                deleteExamFromCloudOnly(db, classId, examId)
            }
            val cleanedPending = loadStringSet(appCtx, "$KEY_PENDING_DELETE_EXAMS_PREFIX$classId") - examId
            saveStringSet(appCtx, "$KEY_PENDING_DELETE_EXAMS_PREFIX$classId", cleanedPending)
            true
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "opt_exam_del:$examId", classId, "optical")
            } else {
                Log.w(TAG, "deleteExam hatası: ${e.message}")
            }
            false
        }
    }

    // =========================================================================
    // 2. Okunan Öğrenci Sonuçları (Anında Kayıt + Bulut Senkronizasyonu)
    // =========================================================================

    private const val KEY_DELETED_RESULTS_PREFIX = "deleted_results_"
    private const val KEY_PENDING_DELETE_RESULTS_PREFIX = "pending_del_results_"

    /**
     * Saf birim test edilebilir sonuç birleştirici:
     * - Silinmiş (tombstone) sonuç ID'lerini her iki listeden de kesin çıkarır.
     * - Buluta henüz yüklenememiş (kota/çevrimdışı) yerel taramaları ASLA silmez;
     *   aynı ID'de daha güncel `scannedAt` sürümünü korur.
     */
    fun mergeRemoteAndLocalResults(
        local: List<OpticalStudentScanResult>,
        remote: List<OpticalStudentScanResult>,
        deletedIds: Set<String>
    ): List<OpticalStudentScanResult> {
        val byId = LinkedHashMap<String, OpticalStudentScanResult>()
        local.forEach { r ->
            if (r.id.isNotBlank() && r.id !in deletedIds) {
                byId[r.id] = r
            }
        }
        remote.forEach { r ->
            if (r.id.isNotBlank() && r.id !in deletedIds) {
                val existing = byId[r.id]
                // Eşit zaman damgasında yerel düzenleme her zaman korunur; yalnızca daha yeni bulut kaydı ezer
                if (existing == null || r.scannedAt > existing.scannedAt) {
                    byId[r.id] = r
                }
            }
        }
        return byId.values.sortedByDescending { it.scannedAt }
    }

    fun loadResultsLocal(context: Context, classId: String, examId: String): List<OpticalStudentScanResult> {
        if (classId.isBlank() || examId.isBlank()) return emptyList()
        val deletedIds = loadStringSet(context, "$KEY_DELETED_RESULTS_PREFIX${classId}_$examId")
        return synchronized(prefsLock) {
            try {
                val raw = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("$KEY_RESULTS_PREFIX${classId}_$examId", null)
                    ?: return@synchronized emptyList()
                val arr = JSONArray(raw)
                val out = mutableListOf<OpticalStudentScanResult>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let {
                        parseResultFromJson(it, classId, examId)
                            ?.takeIf { r -> r.id !in deletedIds }
                            ?.let(out::add)
                    }
                }
                out.sortedByDescending { it.scannedAt }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    private fun saveResultsLocal(
        context: Context,
        classId: String,
        examId: String,
        results: List<OpticalStudentScanResult>
    ) {
        if (classId.isBlank() || examId.isBlank()) return
        synchronized(prefsLock) {
            try {
                val arr = JSONArray()
                results.distinctBy { it.id }.forEach { arr.put(resultToJson(it)) }
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString("$KEY_RESULTS_PREFIX${classId}_$examId", arr.toString())
                    .commit()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Cevap düzenleme sırasında her şık dokunuşunda Firestore kotası harcamadan
     * yerel depolamayı anında ve senkron olarak günceller.
     */
    fun saveScanResultLocalOnly(
        context: Context,
        classId: String,
        result: OpticalStudentScanResult,
        replacedOldId: String? = null
    ): OpticalStudentScanResult {
        if (classId.isBlank() || result.examId.isBlank()) return result
        val appCtx = context.applicationContext ?: context
        val deletedKey = "$KEY_DELETED_RESULTS_PREFIX${classId}_${result.examId}"
        val pendingDelKey = "$KEY_PENDING_DELETE_RESULTS_PREFIX${classId}_${result.examId}"

        val currentLocal = loadResultsLocal(appCtx, classId, result.examId)
        val prevSame = currentLocal.firstOrNull {
            it.id == result.id || (replacedOldId != null && it.id == replacedOldId)
        }
        val nextTimestamp = maxOf(System.currentTimeMillis(), (prevSame?.scannedAt ?: 0L) + 1L)
        val stamped = result.copy(classId = classId, scannedAt = nextTimestamp)

        val deletedIds = loadStringSet(appCtx, deletedKey).toMutableSet()
        deletedIds.remove(stamped.id)
        if (!replacedOldId.isNullOrBlank() && replacedOldId != stamped.id) {
            deletedIds.add(replacedOldId)
            val pendingDeletes = loadStringSet(appCtx, pendingDelKey) + replacedOldId
            saveStringSet(appCtx, pendingDelKey, pendingDeletes)
        }
        saveStringSet(appCtx, deletedKey, deletedIds)

        val pendingDeletesClean = loadStringSet(appCtx, pendingDelKey) - stamped.id
        saveStringSet(appCtx, pendingDelKey, pendingDeletesClean)

        val existing = currentLocal.filterNot {
            it.id == stamped.id ||
                (!replacedOldId.isNullOrBlank() && it.id == replacedOldId) ||
                (stamped.studentId.isNotBlank() && it.studentId == stamped.studentId)
        }
        saveResultsLocal(appCtx, classId, stamped.examId, listOf(stamped) + existing)
        return stamped
    }

    suspend fun fetchResultsForExamIfStale(
        context: Context,
        classId: String,
        examId: String,
        force: Boolean = false
    ): List<OpticalStudentScanResult> {
        if (classId.isBlank() || examId.isBlank()) return emptyList()
        val appCtx = context.applicationContext ?: context
        val deletedKey = "$KEY_DELETED_RESULTS_PREFIX${classId}_$examId"
        val pendingDelKey = "$KEY_PENDING_DELETE_RESULTS_PREFIX${classId}_$examId"
        val deletedIds = loadStringSet(appCtx, deletedKey)
        val local = loadResultsLocal(appCtx, classId, examId).filterNot { it.id in deletedIds }
        val key = "${classId}_$examId"
        val now = System.currentTimeMillis()
        if (!force && now - (lastResultsFetchMs[key] ?: 0L) < FETCH_COOLDOWN_MS) {
            return local
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return local
        val db = getFirestore(appCtx) ?: return local

        // Bekleyen bulut silmelerini sessizce temizle
        val pendingDeletes = loadStringSet(appCtx, pendingDelKey)
        if (pendingDeletes.isNotEmpty()) {
            val remainingPending = pendingDeletes.toMutableSet()
            for (delId in pendingDeletes) {
                try {
                    db.collection("classrooms").document(classId)
                        .collection(COLL_RESULTS).document(delId)
                        .delete()
                        .await()
                    remainingPending.remove(delId)
                } catch (e: Exception) {
                    if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "opt_res_del:$delId", classId, "optical")
                        break
                    }
                }
            }
            saveStringSet(appCtx, pendingDelKey, remainingPending)
        }

        return try {
            val snap = db.collection("classrooms").document(classId)
                .collection(COLL_RESULTS)
                .whereEqualTo("examId", examId)
                .get()
                .await()
            lastResultsFetchMs[key] = System.currentTimeMillis()
            val remote = snap.documents.mapNotNull { parseResultFromSnapshot(it, classId, examId) }
            // Ağ isteği sürerken yapılmış yerel düzenlemeleri kaybetmemek için yereli TAZE oku!
            val freshDeletedIds = loadStringSet(appCtx, deletedKey)
            val freshLocal = loadResultsLocal(appCtx, classId, examId).filterNot { it.id in freshDeletedIds }
            val merged = mergeRemoteAndLocalResults(freshLocal, remote, freshDeletedIds)
            saveResultsLocal(appCtx, classId, examId, merged)
            merged
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "opt_res:$key", classId, "optical")
            } else {
                Log.w(TAG, "fetchResultsForExamIfStale hatası: ${e.message}")
            }
            loadResultsLocal(appCtx, classId, examId)
        }
    }

    /**
     * Öğretmen Genel Gelişim görünümü için tüm sınavların yerel sonuçlarını 0 ms / 0 okuma ile yükler.
     */
    fun loadAllResultsLocalByExamId(
        context: Context,
        classId: String,
        exams: List<OpticalExamDefinition>
    ): Map<String, List<OpticalStudentScanResult>> {
        if (classId.isBlank() || classId == "default" || exams.isEmpty()) return emptyMap()
        val appCtx = context.applicationContext ?: context
        val out = LinkedHashMap<String, List<OpticalStudentScanResult>>()
        exams.forEach { exam ->
            val list = loadResultsLocal(appCtx, classId, exam.id)
            if (list.isNotEmpty()) {
                out[exam.id] = list
            }
        }
        return out
    }

    internal enum class TeacherLongitudinalSyncMode {
        SKIP_CACHE_FRESH,
        SELECTIVE_EXAMS,
        FULL_BULK_SYNC
    }

    internal data class TeacherLongitudinalSyncPlan(
        val mode: TeacherLongitudinalSyncMode,
        val targetExamIds: List<String> = emptyList()
    )

    internal fun selectTeacherLongitudinalSyncPlan(
        exams: List<OpticalExamDefinition>,
        localResultsByExamId: Map<String, List<OpticalStudentScanResult>>,
        lastPersistedSyncMs: Long,
        nowMs: Long,
        pulseChanged: Boolean?,
        force: Boolean,
        persistedTtlMs: Long = ALL_RESULTS_PERSISTED_TTL_MS,
        selectiveMaxExams: Int = SELECTIVE_EXAM_FETCH_MAX
    ): TeacherLongitudinalSyncPlan {
        if (exams.isEmpty()) {
            return TeacherLongitudinalSyncPlan(TeacherLongitudinalSyncMode.SKIP_CACHE_FRESH)
        }
        if (force) {
            return TeacherLongitudinalSyncPlan(TeacherLongitudinalSyncMode.FULL_BULK_SYNC)
        }
        if (lastPersistedSyncMs <= 0L) {
            return if (exams.size <= selectiveMaxExams) {
                TeacherLongitudinalSyncPlan(TeacherLongitudinalSyncMode.SELECTIVE_EXAMS, exams.map { it.id })
            } else {
                TeacherLongitudinalSyncPlan(TeacherLongitudinalSyncMode.FULL_BULK_SYNC)
            }
        }

        val missingOrUpdatedIds = exams.filter { exam ->
            val hasLocal = !localResultsByExamId[exam.id].isNullOrEmpty()
            val examUpdatedAfterSync = exam.updatedAt > lastPersistedSyncMs
            val examCreatedAfterSync = exam.createdAt > lastPersistedSyncMs
            val publishedAfterSync = exam.publishedAt > lastPersistedSyncMs
            (!hasLocal && (examUpdatedAfterSync || examCreatedAfterSync || publishedAfterSync)) ||
                examUpdatedAfterSync ||
                publishedAfterSync
        }.map { it.id }

        val withinPersistedTtl = nowMs >= lastPersistedSyncMs && (nowMs - lastPersistedSyncMs) < persistedTtlMs
        if (missingOrUpdatedIds.isEmpty() && pulseChanged != true && withinPersistedTtl) {
            return TeacherLongitudinalSyncPlan(TeacherLongitudinalSyncMode.SKIP_CACHE_FRESH)
        }
        if (missingOrUpdatedIds.isNotEmpty() && missingOrUpdatedIds.size <= selectiveMaxExams) {
            return TeacherLongitudinalSyncPlan(TeacherLongitudinalSyncMode.SELECTIVE_EXAMS, missingOrUpdatedIds)
        }
        if (missingOrUpdatedIds.isEmpty() && pulseChanged == false) {
            return TeacherLongitudinalSyncPlan(TeacherLongitudinalSyncMode.SKIP_CACHE_FRESH)
        }
        return TeacherLongitudinalSyncPlan(TeacherLongitudinalSyncMode.FULL_BULK_SYNC)
    }

    private fun loadTeacherAllResultsLastSyncMs(context: Context, classId: String): Long {
        if (classId.isBlank()) return 0L
        return synchronized(prefsLock) {
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getLong("$KEY_TEACHER_ALL_RESULTS_SYNC_PREFIX$classId", 0L)
            } catch (_: Exception) {
                0L
            }
        }
    }

    private fun saveTeacherAllResultsLastSyncMs(context: Context, classId: String, timestampMs: Long) {
        if (classId.isBlank() || timestampMs <= 0L) return
        synchronized(prefsLock) {
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong("$KEY_TEACHER_ALL_RESULTS_SYNC_PREFIX$classId", timestampMs)
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Onlarca sınavda öğretmen Genel Gelişim sekmesi için nabız + seçici önbellek korumalı eşitleme.
     * - Değişiklik yoksa uygulama yeniden açılsa bile 0 okuma ile yerel önbellekten döner.
     * - Yalnızca 1–4 yeni/güncel sınav varsa tüm koleksiyonu değil yalnızca ilgili sınavları çeker.
     * - Yeni cihaz kurulumu veya manuel yenilemede tek sorguyla toplu senkronizasyon yapar.
     */
    suspend fun fetchAllClassResultsIfStale(
        context: Context,
        classId: String,
        exams: List<OpticalExamDefinition>,
        force: Boolean = false
    ): Map<String, List<OpticalStudentScanResult>> = withContext(Dispatchers.IO) {
        if (classId.isBlank() || classId == "default" || exams.isEmpty()) return@withContext emptyMap()
        val appCtx = context.applicationContext ?: context
        val localMap = loadAllResultsLocalByExamId(appCtx, classId, exams)
        val now = System.currentTimeMillis()
        if (!force && now - (lastAllResultsFetchMs[classId] ?: 0L) < ALL_RESULTS_COOLDOWN_MS) {
            return@withContext localMap
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return@withContext localMap
        }

        val lastPersistedSyncMs = loadTeacherAllResultsLastSyncMs(appCtx, classId)
        val pulseChanged = if (!force) {
            val pulse = ClassActivityPulseHelper.fetchActivityPulseCached(appCtx, classId)
            if (pulse != null && pulse.initialized) {
                ClassActivityPulseHelper.hasDomainChangedSince(
                    pulse = pulse,
                    domain = ActivityPulseDomain.OPTICAL_EXAMS,
                    lastLocalSyncMs = lastPersistedSyncMs,
                    requirePositiveDomainStamp = false
                )
            } else {
                null
            }
        } else {
            null
        }

        val plan = selectTeacherLongitudinalSyncPlan(
            exams = exams,
            localResultsByExamId = localMap,
            lastPersistedSyncMs = lastPersistedSyncMs,
            nowMs = now,
            pulseChanged = pulseChanged,
            force = force
        )
        if (plan.mode == TeacherLongitudinalSyncMode.SKIP_CACHE_FRESH) {
            lastAllResultsFetchMs[classId] = now
            return@withContext localMap
        }

        val db = getFirestore(appCtx) ?: return@withContext localMap
        val validExamIds = exams.map { it.id }.toSet()

        try {
            if (plan.mode == TeacherLongitudinalSyncMode.SELECTIVE_EXAMS && plan.targetExamIds.isNotEmpty()) {
                val mergedMap = LinkedHashMap<String, List<OpticalStudentScanResult>>(localMap)
                val syncedNow = System.currentTimeMillis()
                for (targetExamId in plan.targetExamIds) {
                    if (FirestoreQuotaGuard.isForegroundCoolingDown()) break
                    val snap = db.collection("classrooms").document(classId)
                        .collection(COLL_RESULTS)
                        .whereEqualTo("examId", targetExamId)
                        .get()
                        .await()
                    val deletedKey = "$KEY_DELETED_RESULTS_PREFIX${classId}_$targetExamId"
                    val deletedIds = loadStringSet(appCtx, deletedKey)
                    val freshLocal = loadResultsLocal(appCtx, classId, targetExamId).filterNot { it.id in deletedIds }
                    val remoteList = snap.documents.mapNotNull { parseResultFromSnapshot(it, classId, targetExamId) }
                    if (remoteList.isNotEmpty()) {
                        recordCloudSyncedResults(appCtx, classId, targetExamId, remoteList)
                    }
                    val merged = mergeRemoteAndLocalResults(freshLocal, remoteList, deletedIds)
                    if (merged.isNotEmpty() || remoteList.isNotEmpty()) {
                        saveResultsLocal(appCtx, classId, targetExamId, merged)
                    }
                    lastResultsFetchMs["${classId}_$targetExamId"] = syncedNow
                    if (merged.isNotEmpty()) {
                        mergedMap[targetExamId] = merged
                    } else {
                        mergedMap.remove(targetExamId)
                    }
                }
                lastAllResultsFetchMs[classId] = syncedNow
                saveTeacherAllResultsLastSyncMs(appCtx, classId, syncedNow)
                return@withContext mergedMap
            }

            val snap = db.collection("classrooms").document(classId)
                .collection(COLL_RESULTS)
                .get()
                .await()
            val syncedNow = System.currentTimeMillis()
            lastAllResultsFetchMs[classId] = syncedNow

            val remoteByExam = LinkedHashMap<String, MutableList<OpticalStudentScanResult>>()
            snap.documents.forEach { doc ->
                val parsed = parseResultFromSnapshot(doc, classId, "")
                if (parsed != null && parsed.examId in validExamIds) {
                    remoteByExam.getOrPut(parsed.examId) { mutableListOf() }.add(parsed)
                }
            }

            val mergedMap = LinkedHashMap<String, List<OpticalStudentScanResult>>()
            exams.forEach { exam ->
                val deletedKey = "$KEY_DELETED_RESULTS_PREFIX${classId}_${exam.id}"
                val deletedIds = loadStringSet(appCtx, deletedKey)
                val freshLocal = loadResultsLocal(appCtx, classId, exam.id).filterNot { it.id in deletedIds }
                val remoteList = remoteByExam[exam.id].orEmpty()
                if (remoteList.isNotEmpty()) {
                    recordCloudSyncedResults(appCtx, classId, exam.id, remoteList)
                }
                val merged = mergeRemoteAndLocalResults(freshLocal, remoteList, deletedIds)
                if (merged.isNotEmpty() || remoteList.isNotEmpty()) {
                    saveResultsLocal(appCtx, classId, exam.id, merged)
                }
                lastResultsFetchMs["${classId}_${exam.id}"] = syncedNow
                if (merged.isNotEmpty()) {
                    mergedMap[exam.id] = merged
                }
            }
            saveTeacherAllResultsLastSyncMs(appCtx, classId, syncedNow)
            mergedMap
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "opt_all_res:$classId", classId, "optical")
            } else {
                Log.w(TAG, "fetchAllClassResultsIfStale hatası: ${e.message}")
            }
            loadAllResultsLocalByExamId(appCtx, classId, exams)
        }
    }

    suspend fun saveScanResult(
        context: Context,
        classId: String,
        result: OpticalStudentScanResult,
        replacedOldId: String? = null
    ): Boolean {
        if (classId.isBlank() || result.examId.isBlank()) return false
        val appCtx = context.applicationContext ?: context
        val stamped = saveScanResultLocalOnly(appCtx, classId, result, replacedOldId)

        val db = getFirestore(appCtx) ?: return true
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return true
        return try {
            withContext(NonCancellable) {
                if (!replacedOldId.isNullOrBlank() && replacedOldId != stamped.id) {
                    runCatching {
                        db.collection("classrooms").document(classId)
                            .collection(COLL_RESULTS).document(replacedOldId)
                            .delete()
                            .await()
                    }
                }
                db.collection("classrooms").document(classId)
                    .collection(COLL_RESULTS).document(stamped.id)
                    .set(resultToFirestoreMap(stamped))
                    .await()
            }
            if (!replacedOldId.isNullOrBlank() && replacedOldId != stamped.id) {
                removeCloudSyncedResultId(appCtx, classId, stamped.examId, replacedOldId)
            }
            recordCloudSyncedResults(appCtx, classId, stamped.examId, listOf(stamped))
            true
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "opt_res_save:${stamped.id}", classId, "optical")
            } else {
                Log.w(TAG, "saveScanResult hatası: ${e.message}")
            }
            false
        }
    }

    suspend fun deleteScanResult(
        context: Context,
        classId: String,
        examId: String,
        resultId: String
    ): Boolean {
        if (classId.isBlank() || examId.isBlank() || resultId.isBlank()) return false
        val appCtx = context.applicationContext ?: context
        val deletedKey = "$KEY_DELETED_RESULTS_PREFIX${classId}_$examId"
        val pendingDelKey = "$KEY_PENDING_DELETE_RESULTS_PREFIX${classId}_$examId"
        saveStringSet(appCtx, deletedKey, loadStringSet(appCtx, deletedKey) + resultId)
        saveStringSet(appCtx, pendingDelKey, loadStringSet(appCtx, pendingDelKey) + resultId)

        val remaining = loadResultsLocal(appCtx, classId, examId).filterNot { it.id == resultId }
        saveResultsLocal(appCtx, classId, examId, remaining)

        val db = getFirestore(appCtx) ?: return true
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return false
        return try {
            withContext(NonCancellable) {
                db.collection("classrooms").document(classId)
                    .collection(COLL_RESULTS).document(resultId)
                    .delete()
                    .await()
            }
            saveStringSet(appCtx, pendingDelKey, loadStringSet(appCtx, pendingDelKey) - resultId)
            removeCloudSyncedResultId(appCtx, classId, examId, resultId)
            true
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "opt_res_del:$resultId", classId, "optical")
            } else {
                Log.w(TAG, "deleteScanResult hatası: ${e.message}")
            }
            false
        }
    }

    // =========================================================================
    // 3. Veli Portalı Yayınlama & Kota Dostu Veli Senkronizasyonu
    // =========================================================================

    suspend fun publishExamToParents(
        context: Context,
        classId: String,
        exam: OpticalExamDefinition,
        results: List<OpticalStudentScanResult>,
        notifyParents: Boolean = true,
        previewStudentIds: List<String> = emptyList()
    ): Result<OpticalExamDefinition> = withContext(Dispatchers.IO) {
        if (classId.isBlank() || classId == "default") {
            return@withContext Result.failure(IllegalArgumentException("Geçersiz sınıf kimliği"))
        }
        val appCtx = context.applicationContext ?: context
        val now = System.currentTimeMillis()
        val cleanPreviewIds = previewStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val isTestPreview = cleanPreviewIds.isNotEmpty()
        val stats = OpticalExamAnalyticsEngine.buildPublishedClassStats(exam, results)
        val publishedExam = exam.copy(
            classId = classId,
            isPublishedToParents = !isTestPreview,
            previewStudentIds = if (isTestPreview) cleanPreviewIds else emptyList(),
            publishedAt = if (!isTestPreview && exam.isPublishedToParents && exam.publishedAt > 0L) exam.publishedAt else now,
            publishedClassStats = stats,
            updatedAt = maxOf(now, exam.updatedAt + 1L)
        )
        val stampedLocal = saveExamLocalOnly(appCtx, classId, publishedExam)
        saveResultsLocal(appCtx, classId, stampedLocal.id, results)

        val db = getFirestore(appCtx)
            ?: return@withContext Result.failure(IllegalStateException("Bulut bağlantısı hazır değil"))
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return@withContext Result.failure(IllegalStateException("Veritabanı kotası geçici beklemede. Birazdan tekrar deneyin."))
        }

        val resultsToSync = if (isTestPreview) {
            results.filter { it.studentId.trim() in cleanPreviewIds }
        } else {
            results
        }

        val alreadySyncedSigs = loadCloudSyncedResultSigs(appCtx, classId, stampedLocal.id)
        val dirtyResultsToSync = resultsToSync
            .distinctBy { it.id }
            .filter { resultSyncSignature(it.copy(classId = classId)) !in alreadySyncedSigs }

        try {
            withContext(NonCancellable) {
                // 1) Yalnızca henüz buluta yazılmamış / değişmiş öğrenci taramalarını batch ile senkronize et
                if (dirtyResultsToSync.isNotEmpty()) {
                    dirtyResultsToSync.chunked(400).forEach { chunk ->
                        val batch = db.batch()
                        chunk.forEach { res ->
                            val normalized = res.copy(classId = classId)
                            val ref = db.collection("classrooms").document(classId)
                                .collection(COLL_RESULTS).document(normalized.id)
                            batch.set(ref, resultToFirestoreMap(normalized))
                        }
                        batch.commit().await()
                        recordCloudSyncedResults(appCtx, classId, stampedLocal.id, chunk.map { it.copy(classId = classId) })
                    }
                }
                // 2) Sınav tanımını + önceden hesaplanmış KVKK uyumlu sınıf özetini yayınla
                db.collection("classrooms").document(classId)
                    .collection(COLL_EXAMS).document(stampedLocal.id)
                    .set(examToFirestoreMap(stampedLocal))
                    .await()
            }
            ClassActivityPulseHelper.markActivity(appCtx, classId, ActivityPulseDomain.OPTICAL_EXAMS)

            if (notifyParents && !isTestPreview) {
                CloudflarePushRelayHelper.notifyPush(
                    classId = classId,
                    targetRole = "PARENT",
                    title = "📊 Sınav Sonuç Belgesi Yayınlandı",
                    body = "${stampedLocal.title} kişisel sonuç belgeniz ve sınıf karşılaştırması Sınavlar bölümünde hazır!",
                    type = NotificationType.ANNOUNCEMENT,
                    notifId = "opt_pub_${stampedLocal.id}_${now / 60_000L}",
                    targetSubPage = "EXAMS",
                    targetId = stampedLocal.id
                )
            }
            Result.success(stampedLocal)
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "opt_publish:${stampedLocal.id}", classId, "optical")
            } else {
                Log.w(TAG, "publishExamToParents hatası: ${e.message}")
            }
            Result.failure(e)
        }
    }

    suspend fun unpublishExamFromParents(
        context: Context,
        classId: String,
        exam: OpticalExamDefinition
    ): Result<OpticalExamDefinition> = withContext(Dispatchers.IO) {
        if (classId.isBlank() || classId == "default") {
            return@withContext Result.failure(IllegalArgumentException("Geçersiz sınıf kimliği"))
        }
        val appCtx = context.applicationContext ?: context
        val now = System.currentTimeMillis()
        val unpublished = exam.copy(
            classId = classId,
            isPublishedToParents = false,
            previewStudentIds = emptyList(),
            updatedAt = maxOf(now, exam.updatedAt + 1L)
        )
        val stampedLocal = saveExamLocalOnly(appCtx, classId, unpublished)

        val db = getFirestore(appCtx)
            ?: return@withContext Result.failure(IllegalStateException("Bulut bağlantısı hazır değil"))
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return@withContext Result.failure(IllegalStateException("Veritabanı kotası geçici beklemede."))
        }
        try {
            withContext(NonCancellable) {
                db.collection("classrooms").document(classId)
                    .collection(COLL_EXAMS).document(stampedLocal.id)
                    .set(examToFirestoreMap(stampedLocal))
                    .await()
            }
            ClassActivityPulseHelper.markActivity(appCtx, classId, ActivityPulseDomain.OPTICAL_EXAMS)
            Result.success(stampedLocal)
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "opt_unpublish:${stampedLocal.id}", classId, "optical")
            } else {
                Log.w(TAG, "unpublishExamFromParents hatası: ${e.message}")
            }
            Result.failure(e)
        }
    }

    private fun parentCacheKey(classId: String, studentId: String): String = "${classId}_$studentId"

    fun loadParentPublishedBundleLocal(
        context: Context,
        classId: String,
        studentId: String,
        studentNumber: String = ""
    ): ParentOpticalExamsBundle {
        if (classId.isBlank() || classId == "default" || studentId.isBlank()) {
            return ParentOpticalExamsBundle()
        }
        return synchronized(prefsLock) {
            try {
                val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val examsRaw = prefs.getString("$KEY_PARENT_PUB_EXAMS_PREFIX$classId", null)
                val exams = mutableListOf<OpticalExamDefinition>()
                if (!examsRaw.isNullOrBlank()) {
                    val arr = JSONArray(examsRaw)
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let {
                            parseExamFromJson(it, classId)?.takeIf { ex -> ex.isVisibleToStudent(studentId) }?.let(exams::add)
                        }
                    }
                }
                val resRaw = prefs.getString("$KEY_PARENT_PUB_RESULTS_PREFIX${parentCacheKey(classId, studentId)}", null)
                val resultsMap = LinkedHashMap<String, OpticalStudentScanResult>()
                if (!resRaw.isNullOrBlank()) {
                    val arr = JSONArray(resRaw)
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let {
                            val r = parseResultFromJson(it, classId, "")
                            if (r != null && r.examId.isNotBlank()) {
                                val matchesChild = r.studentId == studentId ||
                                    (studentNumber.isNotBlank() && r.studentNumber.trim() == studentNumber.trim())
                                if (matchesChild) {
                                    resultsMap[r.examId] = r
                                }
                            }
                        }
                    }
                }
                ParentOpticalExamsBundle(
                    publishedExams = OpticalLongitudinalAnalyticsEngine.sortExamsNewestFirst(exams),
                    studentResultsByExamId = resultsMap
                )
            } catch (_: Exception) {
                ParentOpticalExamsBundle()
            }
        }
    }

    private fun saveParentPublishedBundleLocal(
        context: Context,
        classId: String,
        studentId: String,
        bundle: ParentOpticalExamsBundle,
        pulseDomainTs: Long = 0L
    ) {
        if (classId.isBlank() || studentId.isBlank()) return
        synchronized(prefsLock) {
            try {
                val examsArr = JSONArray()
                bundle.publishedExams.distinctBy { it.id }.forEach { examsArr.put(examToJson(it)) }
                val resArr = JSONArray()
                bundle.studentResultsByExamId.values.distinctBy { it.examId }.forEach { resArr.put(resultToJson(it)) }
                val cacheKey = parentCacheKey(classId, studentId)
                val editor = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString("$KEY_PARENT_PUB_EXAMS_PREFIX$classId", examsArr.toString())
                    .putString("$KEY_PARENT_PUB_RESULTS_PREFIX$cacheKey", resArr.toString())
                    .putLong("$KEY_PARENT_PUB_SYNC_PREFIX$cacheKey", System.currentTimeMillis())
                if (pulseDomainTs > 0L) {
                    editor.putLong("$KEY_PARENT_PUB_PULSE_TS_PREFIX$cacheKey", pulseDomainTs)
                }
                editor.apply()
            } catch (_: Exception) {
            }
        }
    }

    private fun saveParentSyncTimestampsOnly(
        context: Context,
        classId: String,
        studentId: String,
        syncedAtMs: Long,
        pulseDomainTs: Long = 0L
    ) {
        if (classId.isBlank() || studentId.isBlank()) return
        synchronized(prefsLock) {
            try {
                val cacheKey = parentCacheKey(classId, studentId)
                val editor = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong("$KEY_PARENT_PUB_SYNC_PREFIX$cacheKey", syncedAtMs)
                if (pulseDomainTs > 0L) {
                    editor.putLong("$KEY_PARENT_PUB_PULSE_TS_PREFIX$cacheKey", pulseDomainTs)
                }
                editor.apply()
            } catch (_: Exception) {
            }
        }
    }

    private fun loadParentLastSyncMs(context: Context, classId: String, studentId: String): Long {
        if (classId.isBlank() || studentId.isBlank()) return 0L
        return synchronized(prefsLock) {
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getLong("$KEY_PARENT_PUB_SYNC_PREFIX${parentCacheKey(classId, studentId)}", 0L)
            } catch (_: Exception) {
                0L
            }
        }
    }

    private fun loadParentLastPulseTs(context: Context, classId: String, studentId: String): Long {
        if (classId.isBlank() || studentId.isBlank()) return 0L
        return synchronized(prefsLock) {
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getLong("$KEY_PARENT_PUB_PULSE_TS_PREFIX${parentCacheKey(classId, studentId)}", 0L)
            } catch (_: Exception) {
                0L
            }
        }
    }

    /**
     * Veli Sınavlar sekmesi için ultra kota dostu veri çekici:
     * - Saat kaymasına dayanıklı nabız (`pulseDomainTs` eşitlik kontrolü) + kalıcı 15 dk TTL ile
     *   değişiklik yoksa soğuk başlangıçta dahi 0 ek okuma yapar!
     * - Okuma gerektiğinde taslak sınavları taramadan yalnızca yayınlanmış/önizleme sınavları ve
     *   YALNIZCA bu öğrencinin kendi sonuçlarını (`whereEqualTo("studentId", studentId)`) çeker.
     */
    suspend fun fetchPublishedExamsAndStudentResultsForParent(
        context: Context,
        classId: String,
        studentId: String,
        studentNumber: String = "",
        ttlMs: Long = PARENT_EXAMS_TTL_MS,
        force: Boolean = false
    ): ParentOpticalExamsBundle = withContext(Dispatchers.IO) {
        if (classId.isBlank() || classId == "default" || studentId.isBlank()) {
            return@withContext ParentOpticalExamsBundle()
        }
        val appCtx = context.applicationContext ?: context
        val local = loadParentPublishedBundleLocal(appCtx, classId, studentId, studentNumber)
        val cacheKey = parentCacheKey(classId, studentId)
        val now = System.currentTimeMillis()
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return@withContext local
        }

        val pulse = ClassActivityPulseHelper.fetchActivityPulseCached(
            context = appCtx,
            classId = classId,
            ttlMs = ClassActivityPulseHelper.FOREGROUND_PULSE_CACHE_TTL_MS,
            force = false
        )
        val pulseExamTs = pulse?.timestampFor(ActivityPulseDomain.OPTICAL_EXAMS) ?: 0L

        if (!force) {
            if (pulse != null && pulse.initialized && pulseExamTs <= 0L) {
                // Öğretmen hiç optik sınav yayınlamadı -> 0 ek okuma!
                lastParentExamsFetchMs[cacheKey] = now
                saveParentSyncTimestampsOnly(appCtx, classId, studentId, now, 0L)
                return@withContext local
            }
            val lastSyncedPulseTs = loadParentLastPulseTs(appCtx, classId, studentId)
            val lastLocalSyncMs = maxOf(
                lastParentExamsFetchMs[cacheKey] ?: 0L,
                loadParentLastSyncMs(appCtx, classId, studentId)
            )
            val shouldFetch = ClassActivityPulseHelper.shouldFetchWithPulseAndTtl(
                pulse = pulse,
                domain = ActivityPulseDomain.OPTICAL_EXAMS,
                lastSyncedDomainTs = lastSyncedPulseTs,
                lastLocalSyncAtMs = lastLocalSyncMs,
                hasLocalData = local.publishedExams.isNotEmpty() || lastSyncedPulseTs > 0L,
                nowMs = now,
                fallbackTtlMs = ttlMs,
                force = false
            )
            if (!shouldFetch) {
                lastParentExamsFetchMs[cacheKey] = now
                saveParentSyncTimestampsOnly(appCtx, classId, studentId, now, pulseExamTs)
                return@withContext local
            }
        }

        val db = getFirestore(appCtx) ?: return@withContext local
        try {
            val examsCol = db.collection("classrooms").document(classId).collection(COLL_EXAMS)
            // 1) Taslak sınavları okumadan yalnızca velilere yayınlanmış + bu öğrenciye özel önizleme sınavlarını çek
            //    (her ikisi tek alanlı standart indeks kullanır, sıfır bileşik indeks gerektirir)
            val publishedSnap = examsCol
                .whereEqualTo("isPublishedToParents", true)
                .get()
                .await()
            val previewSnap = runCatching {
                examsCol
                    .whereArrayContains("previewStudentIds", studentId)
                    .get()
                    .await()
            }.getOrNull()

            val combinedExamDocs = LinkedHashMap<String, DocumentSnapshot>()
            publishedSnap.documents.forEach { combinedExamDocs[it.id] = it }
            previewSnap?.documents?.forEach { combinedExamDocs[it.id] = it }

            val publishedExams = OpticalLongitudinalAnalyticsEngine.sortExamsNewestFirst(
                combinedExamDocs.values
                    .mapNotNull { parseExamFromSnapshot(it, classId) }
                    .filter { it.isVisibleToStudent(studentId) }
            )

            // 2) Yalnızca bu öğrencinin kendi tarama sonuçlarını çek (KVKK + kota koruması)
            val resultsByExam = LinkedHashMap<String, OpticalStudentScanResult>()
            if (publishedExams.isNotEmpty()) {
                val publishedIds = publishedExams.map { it.id }.toSet()
                val resByIdSnap = db.collection("classrooms").document(classId)
                    .collection(COLL_RESULTS)
                    .whereEqualTo("studentId", studentId)
                    .get()
                    .await()
                resByIdSnap.documents
                    .mapNotNull { parseResultFromSnapshot(it, classId, "") }
                    .filter { it.examId in publishedIds }
                    .sortedByDescending { it.scannedAt }
                    .forEach { res ->
                        if (res.examId !in resultsByExam) {
                            resultsByExam[res.examId] = res
                        }
                    }

                // Bazı eski taramalar yalnızca okul numarasıyla eşleşmiş olabilir ->
                // ancak sınava girmemiş öğrenciler için her senkronizasyonda tekrar sorgu atmamak için
                // yalnızca daha önce numara kontrolü yapılmamış / güncellenmiş eksik sınav varsa sorgula
                val cleanNum = studentNumber.trim()
                val missingExams = publishedExams.filter { it.id !in resultsByExam }
                if (cleanNum.isNotBlank() && missingExams.isNotEmpty()) {
                    val checkedKey = "$KEY_PARENT_NUM_CHECKED_EXAMS_PREFIX$cacheKey"
                    val checkedSigs = loadStringSet(appCtx, checkedKey)
                    val uncheckedMissing = missingExams.filter { ex ->
                        "${ex.id}|${ex.updatedAt}" !in checkedSigs
                    }
                    if (force || uncheckedMissing.isNotEmpty()) {
                        val resByNumSnap = db.collection("classrooms").document(classId)
                            .collection(COLL_RESULTS)
                            .whereEqualTo("studentNumber", cleanNum)
                            .get()
                            .await()
                        resByNumSnap.documents
                            .mapNotNull { parseResultFromSnapshot(it, classId, "") }
                            .filter { it.examId in publishedIds && (it.studentId.isBlank() || it.studentId == studentId) }
                            .sortedByDescending { it.scannedAt }
                            .forEach { res ->
                                if (res.examId !in resultsByExam) {
                                    resultsByExam[res.examId] = res
                                }
                            }
                        val updatedChecked = (checkedSigs + missingExams.map { "${it.id}|${it.updatedAt}" })
                            .filter { sig -> sig.substringBefore('|') in publishedIds }
                            .toSet()
                        saveStringSet(appCtx, checkedKey, updatedChecked)
                    }
                }
            }

            val bundle = ParentOpticalExamsBundle(
                publishedExams = publishedExams,
                studentResultsByExamId = resultsByExam
            )
            lastParentExamsFetchMs[cacheKey] = System.currentTimeMillis()
            saveParentPublishedBundleLocal(
                context = appCtx,
                classId = classId,
                studentId = studentId,
                bundle = bundle,
                pulseDomainTs = pulseExamTs
            )
            bundle
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "opt_parent_fetch:$classId", classId, "optical")
            } else {
                Log.w(TAG, "fetchPublishedExamsAndStudentResultsForParent hatası: ${e.message}")
            }
            local
        }
    }

    // =========================================================================
    // JSON & Firestore Dönüştürücüler
    // =========================================================================

    private fun publishedStatsToJsonString(stats: PublishedOpticalExamStats): String {
        val root = JSONObject().apply {
            put("participantCount", stats.participantCount)
            put("avgScore100", stats.avgScore100)
            put("avgNet", stats.avgNet)
            put("highestScore100", stats.highestScore100)
            put("lowestScore100", stats.lowestScore100)
            put("medianScore100", stats.medianScore100)

            val bucketsObj = JSONObject()
            stats.scoreBuckets.forEach { (k, v) -> bucketsObj.put(k, v) }
            put("scoreBuckets", bucketsObj)

            val subjArr = JSONArray()
            stats.subjectAverages.forEach { s ->
                subjArr.put(
                    JSONObject().apply {
                        put("subjectId", s.subjectId)
                        put("subjectName", s.subjectName)
                        put("questionCount", s.questionCount)
                        put("avgCorrect", s.avgCorrect)
                        put("avgWrong", s.avgWrong)
                        put("avgBlank", s.avgBlank)
                        put("avgNet", s.avgNet)
                        put("successPercent", s.successPercent)
                        put("highestNet", s.highestNet)
                    }
                )
            }
            put("subjectAverages", subjArr)

            val secArr = JSONArray()
            stats.sectionSummaries.forEach { sec ->
                secArr.put(
                    JSONObject().apply {
                        put("sectionLabel", sec.sectionLabel)
                        put("studentCount", sec.studentCount)
                        put("avgScore100", sec.avgScore100)
                        put("avgNet", sec.avgNet)
                        put("maxScore100", sec.maxScore100)
                        put("minScore100", sec.minScore100)
                    }
                )
            }
            put("sectionSummaries", secArr)

            val qPctObj = JSONObject()
            stats.questionSuccessPercents.forEach { (sid, list) ->
                val arr = JSONArray()
                list.forEach { arr.put(it) }
                qPctObj.put(sid, arr)
            }
            put("questionSuccessPercents", qPctObj)

            val rankObj = JSONObject()
            stats.studentRankings.forEach { (key, st) ->
                rankObj.put(
                    key,
                    JSONObject().apply {
                        put("rank", st.rank)
                        put("percentile", st.percentile)
                        if (st.sectionLabel.isNotBlank()) put("sectionLabel", st.sectionLabel)
                        if (st.sectionRank > 0) put("sectionRank", st.sectionRank)
                        if (st.sectionParticipantCount > 0) put("sectionParticipantCount", st.sectionParticipantCount)
                    }
                )
            }
            put("studentRankings", rankObj)
        }
        return root.toString()
    }

    private fun parsePublishedStatsFromJson(raw: String?): PublishedOpticalExamStats? {
        if (raw.isNullOrBlank()) return null
        return try {
            val obj = JSONObject(raw)
            val buckets = LinkedHashMap<String, Int>()
            obj.optJSONObject("scoreBuckets")?.let { bObj ->
                val keys = bObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    buckets[k] = bObj.optInt(k, 0)
                }
            }
            val subjList = mutableListOf<PublishedSubjectClassStat>()
            obj.optJSONArray("subjectAverages")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val s = arr.optJSONObject(i) ?: continue
                    subjList.add(
                        PublishedSubjectClassStat(
                            subjectId = s.optString("subjectId", ""),
                            subjectName = s.optString("subjectName", ""),
                            questionCount = s.optInt("questionCount", 0),
                            avgCorrect = s.optDouble("avgCorrect", 0.0),
                            avgWrong = s.optDouble("avgWrong", 0.0),
                            avgBlank = s.optDouble("avgBlank", 0.0),
                            avgNet = s.optDouble("avgNet", 0.0),
                            successPercent = s.optDouble("successPercent", 0.0),
                            highestNet = s.optDouble("highestNet", 0.0)
                        )
                    )
                }
            }
            val secList = mutableListOf<OpticalSectionSummary>()
            obj.optJSONArray("sectionSummaries")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val sec = arr.optJSONObject(i) ?: continue
                    secList.add(
                        OpticalSectionSummary(
                            sectionLabel = sec.optString("sectionLabel", ""),
                            studentCount = sec.optInt("studentCount", 0),
                            avgScore100 = sec.optDouble("avgScore100", 0.0),
                            avgNet = sec.optDouble("avgNet", 0.0),
                            maxScore100 = sec.optDouble("maxScore100", 0.0),
                            minScore100 = sec.optDouble("minScore100", 0.0)
                        )
                    )
                }
            }
            val qPctMap = LinkedHashMap<String, List<Double>>()
            obj.optJSONObject("questionSuccessPercents")?.let { qObj ->
                val keys = qObj.keys()
                while (keys.hasNext()) {
                    val sid = keys.next()
                    val arr = qObj.optJSONArray(sid) ?: continue
                    qPctMap[sid] = List(arr.length()) { idx -> arr.optDouble(idx, 0.0) }
                }
            }
            val rankMap = LinkedHashMap<String, PublishedStudentStanding>()
            obj.optJSONObject("studentRankings")?.let { rObj ->
                val keys = rObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val sObj = rObj.optJSONObject(k) ?: continue
                    rankMap[k] = PublishedStudentStanding(
                        rank = sObj.optInt("rank", 0),
                        percentile = sObj.optDouble("percentile", 0.0),
                        sectionLabel = sObj.optString("sectionLabel", ""),
                        sectionRank = sObj.optInt("sectionRank", 0),
                        sectionParticipantCount = sObj.optInt("sectionParticipantCount", 0)
                    )
                }
            }
            PublishedOpticalExamStats(
                participantCount = obj.optInt("participantCount", 0),
                avgScore100 = obj.optDouble("avgScore100", 0.0),
                avgNet = obj.optDouble("avgNet", 0.0),
                highestScore100 = obj.optDouble("highestScore100", 0.0),
                lowestScore100 = obj.optDouble("lowestScore100", 0.0),
                medianScore100 = obj.optDouble("medianScore100", 0.0),
                scoreBuckets = buckets,
                subjectAverages = subjList,
                sectionSummaries = secList,
                questionSuccessPercents = qPctMap,
                studentRankings = rankMap
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun examToJson(e: OpticalExamDefinition): JSONObject {
        return JSONObject().apply {
            put("id", e.id)
            put("classId", e.classId)
            put("title", e.title)
            put("subtitle", e.subtitle)
            put("gradeBadge", e.gradeBadge)
            put("examDateYmd", e.examDateYmd)
            put("choiceCount", e.choiceCount)
            put("bookletCount", e.bookletCount)
            put("penaltyRule", e.penaltyRule.name)
            put("layoutType", e.layoutType.name)
            put("continuousNumbering", e.continuousNumbering)
            put("isPublishedToParents", e.isPublishedToParents)
            if (e.previewStudentIds.isNotEmpty()) {
                val pArr = JSONArray()
                e.previewStudentIds.forEach { pArr.put(it) }
                put("previewStudentIds", pArr)
            }
            put("publishedAt", e.publishedAt)
            e.publishedClassStats?.let { put("publishedClassStatsJson", publishedStatsToJsonString(it)) }
            put("createdAt", e.createdAt)
            put("updatedAt", e.updatedAt)

            val subArr = JSONArray()
            e.subjects.forEach { s ->
                subArr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("questionCount", s.questionCount)
                    }
                )
            }
            put("subjects", subArr)

            val keysObj = JSONObject()
            e.answerKeysByBooklet.forEach { (booklet, subjMap) ->
                val sObj = JSONObject()
                subjMap.forEach { (sid, list) ->
                    val arr = JSONArray()
                    list.forEach { arr.put(it) }
                    sObj.put(sid, arr)
                }
                keysObj.put(booklet, sObj)
            }
            put("answerKeysByBooklet", keysObj)
        }
    }

    private fun parseExamFromJson(obj: JSONObject, fallbackClassId: String): OpticalExamDefinition? {
        val id = obj.optString("id", "").trim()
        if (id.isBlank()) return null
        val subjects = mutableListOf<OpticalSubjectConfig>()
        val subArr = obj.optJSONArray("subjects")
        if (subArr != null) {
            for (i in 0 until subArr.length()) {
                val s = subArr.optJSONObject(i) ?: continue
                val sid = s.optString("id", "").ifBlank { "subj_$i" }
                val sName = s.optString("name", "").ifBlank { "Ders ${i + 1}" }
                val qCnt = s.optInt("questionCount", 20).coerceIn(1, 50)
                subjects.add(OpticalSubjectConfig(sid, sName, qCnt))
            }
        }
        val keysMap = mutableMapOf<String, Map<String, List<String>>>()
        val keysObj = obj.optJSONObject("answerKeysByBooklet")
        if (keysObj != null) {
            val bKeys = keysObj.keys()
            while (bKeys.hasNext()) {
                val b = bKeys.next()
                val sObj = keysObj.optJSONObject(b) ?: continue
                val sm = mutableMapOf<String, List<String>>()
                val sKeys = sObj.keys()
                while (sKeys.hasNext()) {
                    val sid = sKeys.next()
                    val arr = sObj.optJSONArray(sid) ?: continue
                    val list = List(arr.length()) { idx -> arr.optString(idx, "") }
                    sm[sid] = list
                }
                keysMap[b] = sm
            }
        }
        val penalty = runCatching { OpticalPenaltyRule.valueOf(obj.optString("penaltyRule", "NONE")) }
            .getOrDefault(OpticalPenaltyRule.NONE)
        val layoutType = runCatching {
            OpticalSheetLayoutType.valueOf(obj.optString("layoutType", OpticalSheetLayoutType.FULL_A4.name))
        }.getOrDefault(OpticalSheetLayoutType.FULL_A4)
        val previewIds = mutableListOf<String>()
        val previewArr = obj.optJSONArray("previewStudentIds")
        if (previewArr != null) {
            for (i in 0 until previewArr.length()) {
                val sid = previewArr.optString(i, "").trim()
                if (sid.isNotBlank()) previewIds.add(sid)
            }
        }
        return OpticalExamDefinition(
            id = id,
            classId = obj.optString("classId", fallbackClassId).ifBlank { fallbackClassId },
            title = obj.optString("title", "Optik Sınav"),
            subtitle = obj.optString("subtitle", ""),
            gradeBadge = obj.optString("gradeBadge", "4. SINIF"),
            examDateYmd = obj.optString("examDateYmd", ""),
            subjects = subjects.ifEmpty { listOf(OpticalSubjectConfig("genel", "GENEL", 20)) },
            choiceCount = obj.optInt("choiceCount", 4).coerceIn(3, 5),
            bookletCount = obj.optInt("bookletCount", 2).coerceIn(1, 4),
            penaltyRule = penalty,
            layoutType = layoutType,
            continuousNumbering = obj.optBoolean("continuousNumbering", false),
            answerKeysByBooklet = keysMap,
            isPublishedToParents = obj.optBoolean("isPublishedToParents", false),
            previewStudentIds = previewIds.distinct(),
            publishedAt = obj.optLong("publishedAt", 0L),
            publishedClassStats = parsePublishedStatsFromJson(obj.optString("publishedClassStatsJson", "")),
            createdAt = obj.optLong("createdAt", 0L),
            updatedAt = obj.optLong("updatedAt", 0L)
        )
    }

    internal fun serializeExamToJsonStringForTest(e: OpticalExamDefinition): String = examToJson(e).toString()

    internal fun deserializeExamFromJsonStringForTest(json: String, fallbackClassId: String = "cls"): OpticalExamDefinition? =
        runCatching { parseExamFromJson(JSONObject(json), fallbackClassId) }.getOrNull()

    private fun examToFirestoreMap(e: OpticalExamDefinition): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "id" to e.id,
            "classId" to e.classId,
            "title" to e.title,
            "subtitle" to e.subtitle,
            "gradeBadge" to e.gradeBadge,
            "examDateYmd" to e.examDateYmd,
            "choiceCount" to e.choiceCount,
            "bookletCount" to e.bookletCount,
            "penaltyRule" to e.penaltyRule.name,
            "layoutType" to e.layoutType.name,
            "continuousNumbering" to e.continuousNumbering,
            "subjects" to e.subjects.map {
                mapOf("id" to it.id, "name" to it.name, "questionCount" to it.questionCount)
            },
            "answerKeysByBooklet" to e.answerKeysByBooklet,
            "isPublishedToParents" to e.isPublishedToParents,
            "previewStudentIds" to e.previewStudentIds,
            "publishedAt" to e.publishedAt,
            "createdAt" to e.createdAt,
            "updatedAt" to e.updatedAt
        )
        e.publishedClassStats?.let { stats ->
            map["publishedClassStatsJson"] = publishedStatsToJsonString(stats)
        }
        return map
    }

    private fun parseExamFromSnapshot(snap: DocumentSnapshot, fallbackClassId: String): OpticalExamDefinition? {
        if (!snap.exists()) return null
        val id = snap.getString("id")?.ifBlank { snap.id } ?: snap.id
        val rawSubjects = snap.get("subjects") as? List<*>
        val subjects = rawSubjects?.mapIndexedNotNull { idx, item ->
            val m = item as? Map<*, *> ?: return@mapIndexedNotNull null
            OpticalSubjectConfig(
                id = (m["id"] as? String)?.ifBlank { "subj_$idx" } ?: "subj_$idx",
                name = (m["name"] as? String)?.ifBlank { "Ders ${idx + 1}" } ?: "Ders ${idx + 1}",
                questionCount = ((m["questionCount"] as? Number)?.toInt() ?: 20).coerceIn(1, 50)
            )
        }.orEmpty()

        val keysMap = mutableMapOf<String, Map<String, List<String>>>()
        val rawKeys = snap.get("answerKeysByBooklet") as? Map<*, *>
        rawKeys?.forEach { (bk, sv) ->
            val booklet = bk as? String ?: return@forEach
            val sMap = sv as? Map<*, *> ?: return@forEach
            val parsedSubj = mutableMapOf<String, List<String>>()
            sMap.forEach { (sk, lv) ->
                val sid = sk as? String ?: return@forEach
                val list = (lv as? List<*>)?.map { it?.toString().orEmpty() }.orEmpty()
                parsedSubj[sid] = list
            }
            keysMap[booklet] = parsedSubj
        }
        val penalty = runCatching {
            OpticalPenaltyRule.valueOf(snap.getString("penaltyRule") ?: "NONE")
        }.getOrDefault(OpticalPenaltyRule.NONE)
        val layoutType = runCatching {
            OpticalSheetLayoutType.valueOf(snap.getString("layoutType") ?: OpticalSheetLayoutType.FULL_A4.name)
        }.getOrDefault(OpticalSheetLayoutType.FULL_A4)

        val previewIds = (snap.get("previewStudentIds") as? List<*>)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotBlank) }
            ?.distinct()
            .orEmpty()

        return OpticalExamDefinition(
            id = id,
            classId = snap.getString("classId")?.ifBlank { fallbackClassId } ?: fallbackClassId,
            title = snap.getString("title").orEmpty().ifBlank { "Optik Sınav" },
            subtitle = snap.getString("subtitle").orEmpty(),
            gradeBadge = snap.getString("gradeBadge").orEmpty().ifBlank { "4. SINIF" },
            examDateYmd = snap.getString("examDateYmd").orEmpty(),
            subjects = subjects.ifEmpty { listOf(OpticalSubjectConfig("genel", "GENEL", 20)) },
            choiceCount = (snap.getLong("choiceCount")?.toInt() ?: 4).coerceIn(3, 5),
            bookletCount = (snap.getLong("bookletCount")?.toInt() ?: 2).coerceIn(1, 4),
            penaltyRule = penalty,
            layoutType = layoutType,
            continuousNumbering = snap.getBoolean("continuousNumbering") ?: false,
            answerKeysByBooklet = keysMap,
            isPublishedToParents = snap.getBoolean("isPublishedToParents") ?: false,
            previewStudentIds = previewIds,
            publishedAt = snap.getLong("publishedAt") ?: 0L,
            publishedClassStats = parsePublishedStatsFromJson(snap.getString("publishedClassStatsJson")),
            createdAt = snap.getLong("createdAt") ?: 0L,
            updatedAt = snap.getLong("updatedAt") ?: 0L
        )
    }

    private fun resultToJson(r: OpticalStudentScanResult): JSONObject {
        return JSONObject().apply {
            put("id", r.id)
            put("examId", r.examId)
            put("classId", r.classId)
            put("studentId", r.studentId)
            put("studentName", r.studentName)
            put("studentNumber", r.studentNumber)
            put("gradeSectionLabel", r.gradeSectionLabel)
            put("booklet", r.booklet)
            put("scannedAt", r.scannedAt)
            put("scanSource", r.scanSource)
            val ansObj = JSONObject()
            r.answersBySubject.forEach { (sid, list) ->
                val arr = JSONArray()
                list.forEach { arr.put(it) }
                ansObj.put(sid, arr)
            }
            put("answersBySubject", ansObj)
        }
    }

    private fun parseResultFromJson(
        obj: JSONObject,
        fallbackClassId: String,
        fallbackExamId: String
    ): OpticalStudentScanResult? {
        val id = obj.optString("id", "").trim()
        if (id.isBlank()) return null
        val ansMap = mutableMapOf<String, List<String>>()
        val ansObj = obj.optJSONObject("answersBySubject")
        if (ansObj != null) {
            val keys = ansObj.keys()
            while (keys.hasNext()) {
                val sid = keys.next()
                val arr = ansObj.optJSONArray(sid) ?: continue
                ansMap[sid] = List(arr.length()) { idx -> arr.optString(idx, "") }
            }
        }
        return OpticalStudentScanResult(
            id = id,
            examId = obj.optString("examId", fallbackExamId).ifBlank { fallbackExamId },
            classId = obj.optString("classId", fallbackClassId).ifBlank { fallbackClassId },
            studentId = obj.optString("studentId", ""),
            studentName = obj.optString("studentName", "Öğrenci"),
            studentNumber = obj.optString("studentNumber", ""),
            gradeSectionLabel = obj.optString("gradeSectionLabel", ""),
            booklet = obj.optString("booklet", "A").ifBlank { "A" },
            answersBySubject = ansMap,
            scannedAt = obj.optLong("scannedAt", 0L),
            scanSource = obj.optString("scanSource", "camera")
        )
    }

    private fun resultToFirestoreMap(r: OpticalStudentScanResult): Map<String, Any> {
        return mapOf(
            "id" to r.id,
            "examId" to r.examId,
            "classId" to r.classId,
            "studentId" to r.studentId,
            "studentName" to r.studentName,
            "studentNumber" to r.studentNumber,
            "gradeSectionLabel" to r.gradeSectionLabel,
            "booklet" to r.booklet,
            "answersBySubject" to r.answersBySubject,
            "scannedAt" to r.scannedAt,
            "scanSource" to r.scanSource
        )
    }

    private fun parseResultFromSnapshot(
        snap: DocumentSnapshot,
        fallbackClassId: String,
        fallbackExamId: String
    ): OpticalStudentScanResult? {
        if (!snap.exists()) return null
        val id = snap.getString("id")?.ifBlank { snap.id } ?: snap.id
        val ansMap = mutableMapOf<String, List<String>>()
        val rawAns = snap.get("answersBySubject") as? Map<*, *>
        rawAns?.forEach { (k, v) ->
            val sid = k as? String ?: return@forEach
            val list = (v as? List<*>)?.map { it?.toString().orEmpty() }.orEmpty()
            ansMap[sid] = list
        }
        return OpticalStudentScanResult(
            id = id,
            examId = snap.getString("examId")?.ifBlank { fallbackExamId } ?: fallbackExamId,
            classId = snap.getString("classId")?.ifBlank { fallbackClassId } ?: fallbackClassId,
            studentId = snap.getString("studentId").orEmpty(),
            studentName = snap.getString("studentName").orEmpty().ifBlank { "Öğrenci" },
            studentNumber = snap.getString("studentNumber").orEmpty(),
            gradeSectionLabel = snap.getString("gradeSectionLabel").orEmpty(),
            booklet = snap.getString("booklet").orEmpty().ifBlank { "A" },
            answersBySubject = ansMap,
            scannedAt = snap.getLong("scannedAt") ?: 0L,
            scanSource = snap.getString("scanSource").orEmpty().ifBlank { "camera" }
        )
    }
}
