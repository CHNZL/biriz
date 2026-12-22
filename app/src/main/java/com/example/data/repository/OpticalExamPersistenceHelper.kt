package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalPenaltyRule
import com.example.data.model.OpticalSheetLayoutType
import com.example.data.model.OpticalStudentScanResult
import com.example.data.model.OpticalSubjectConfig
import com.example.util.FirestoreProvider
import com.example.util.FirestoreQuotaGuard
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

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

    private val prefsLock = Any()
    private val lastExamsFetchMs = mutableMapOf<String, Long>()
    private val lastResultsFetchMs = mutableMapOf<String, Long>()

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
        return byId.values.sortedByDescending { it.updatedAt }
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
                out.sortedByDescending { it.updatedAt }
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
    // JSON & Firestore Dönüştürücüler
    // =========================================================================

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
            answerKeysByBooklet = keysMap,
            createdAt = obj.optLong("createdAt", 0L),
            updatedAt = obj.optLong("updatedAt", 0L)
        )
    }

    private fun examToFirestoreMap(e: OpticalExamDefinition): Map<String, Any> {
        return mapOf(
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
            "subjects" to e.subjects.map {
                mapOf("id" to it.id, "name" to it.name, "questionCount" to it.questionCount)
            },
            "answerKeysByBooklet" to e.answerKeysByBooklet,
            "createdAt" to e.createdAt,
            "updatedAt" to e.updatedAt
        )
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
            answerKeysByBooklet = keysMap,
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
