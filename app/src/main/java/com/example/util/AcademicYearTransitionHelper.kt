package com.example.util

import android.content.Context
import android.util.Log
import com.example.data.model.ClassRoom
import com.example.data.model.Student
import com.example.data.repository.StarRewardPersistenceHelper
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/**
 * Yeni Eğitim Yılına Geçiş Sihirbazı (Örn. 3/A → 4/A) Motoru.
 *
 * - Öğrenci listesini, bağlı tüm veli hesaplarını, veli katılım kodlarını,
 *   sınıf kitaplığı envanterini ve öğretmenin Kişisel Soru Bankasını %100 KORUR.
 * - Aynı sınıf kimliği (classroomId) üzerinde kademe/şube bilgisini yükselterek
 *   velilerin yeniden kod girmesine gerek kalmadan yeni eğitim yılına geçmesini sağlar.
 * - Yalnızca öğretmenin seçtiği dönem sayaçlarını (yıldızlar, okuma geçmişi, Günün Soruları,
 *   isteğe bağlı duyurular) hem yerelde hem bulutta temizler.
 */
object AcademicYearTransitionHelper {

    private const val TAG = "AcademicYearTransition"

    data class TransitionPlan(
        val classId: String,
        val currentGradeLevel: Int,
        val currentSection: String,
        val targetGradeLevel: Int,
        val targetSection: String,
        val studentCount: Int,
        val linkedParentCount: Int,
        val resetStars: Boolean = true,
        val resetReadingHistory: Boolean = true,
        val resetDailyQuizzes: Boolean = true,
        val resetAnnouncements: Boolean = false
    ) {
        val currentLabel: String get() = "$currentGradeLevel/${currentSection.trim()}".trim('/')
        val targetLabel: String get() = "$targetGradeLevel/${targetSection.trim()}".trim('/')

        val isValid: Boolean
            get() = classId.isNotBlank() &&
                targetGradeLevel in 1..12 &&
                targetSection.trim().isNotBlank()

        fun preservedSummaryItems(): List<String> = listOf(
            "Tüm öğrenci listesi ($studentCount öğrenci)",
            "Bağlı veli hesapları ve davet kodları ($linkedParentCount bağlı öğrenci)",
            "Sınıf kitaplığı kitap envanteri (ödünç kitaplar rafa döner)",
            "Öğretmen Kişisel Soru Bankası"
        )

        fun resetSummaryItems(): List<String> = buildList {
            if (resetStars) add("Yıldız kayıtları ve dönemlik yıldız özetleri sıfırlanır")
            if (resetReadingHistory) add("Okuma geçmişi kayıtları sıfırlanır, ödünç kitaplar rafa alınır")
            if (resetDailyQuizzes) add("Eski Günün Soruları görevleri ve çözümleri temizlenir")
            if (resetAnnouncements) add("Geçmiş dönem duyuruları temizlenir")
        }
    }

    data class TransitionResult(
        val success: Boolean,
        val updatedClassRoom: ClassRoom,
        val message: String
    )

    /**
     * Mevcut kademeden bir sonraki eğitim yılı kademesini akıllıca önerir (örn. 3 -> 4, 4 -> 1).
     */
    fun suggestNextGradeLevel(currentGrade: Int): Int {
        return when (currentGrade) {
            in 1..3 -> currentGrade + 1
            4 -> 1
            in 5..7 -> currentGrade + 1
            8 -> 5
            in 9..11 -> currentGrade + 1
            12 -> 9
            else -> 1
        }
    }

    fun parseGradeLevel(raw: String, fallback: Int): Int {
        val parsed = Regex("\\d+").find(raw.trim())?.value?.toIntOrNull()
        return if (parsed != null && parsed in 1..12) parsed else fallback.coerceIn(1, 12)
    }

    fun normalizeSection(rawSection: String, fallback: String = "A"): String {
        val cleaned = rawSection.trim().uppercase(Locale.forLanguageTag("tr"))
            .filter { it.isLetterOrDigit() }
            .take(4)
        return cleaned.ifBlank { fallback.trim().uppercase(Locale.forLanguageTag("tr")).ifBlank { "A" } }
    }

    fun buildTransitionPlan(
        classRoom: ClassRoom,
        students: List<Student>,
        targetGradeLevel: Int,
        targetSection: String,
        resetStars: Boolean = true,
        resetReadingHistory: Boolean = true,
        resetDailyQuizzes: Boolean = true,
        resetAnnouncements: Boolean = false
    ): TransitionPlan {
        val cleanGrade = targetGradeLevel.coerceIn(1, 12)
        val cleanSection = normalizeSection(targetSection, classRoom.section)
        return TransitionPlan(
            classId = classRoom.id,
            currentGradeLevel = classRoom.gradeLevel,
            currentSection = classRoom.section.trim(),
            targetGradeLevel = cleanGrade,
            targetSection = cleanSection,
            studentCount = students.size,
            linkedParentCount = students.count { it.isParentLinked },
            resetStars = resetStars,
            resetReadingHistory = resetReadingHistory,
            resetDailyQuizzes = resetDailyQuizzes,
            resetAnnouncements = resetAnnouncements
        )
    }

    /**
     * Seçilen dönem sayaçlarının cihaz içi yerel önbelleğini temizler.
     * Öğrencileri, veli bağlantılarını, kitap envanterini ve Kişisel Soru Bankasını KORUR.
     */
    fun resetLocalCachesForNewYear(context: Context, plan: TransitionPlan) {
        val appCtx = context.applicationContext ?: context
        val classId = plan.classId
        if (classId.isBlank()) return

        if (plan.resetStars) {
            val starPrefs = appCtx.getSharedPreferences("biriz_star_rewards_prefs", Context.MODE_PRIVATE)
            val editor = starPrefs.edit()
            starPrefs.all.keys.forEach { key ->
                if (key.contains(classId)) editor.remove(key)
            }
            editor.apply()
        }

        if (plan.resetReadingHistory) {
            // Kitap envanterini koru; sadece ödünç durumundaki kitapları "Rafta" yap ve okuma geçmişini sıfırla
            val existingBooks = LibraryPersistenceHelper.loadBooks(appCtx, classId)
            if (existingBooks.isNotEmpty()) {
                val shelfBooks = existingBooks.map { book ->
                    book.copy(
                        status = "Rafta",
                        activeAssignments = emptyList(),
                        currentStudentId = null,
                        currentStudentName = null,
                        assignmentDate = null,
                        updatedAt = System.currentTimeMillis()
                    )
                }
                LibraryPersistenceHelper.saveBooks(appCtx, classId, shelfBooks)
            }
            val libPrefs = appCtx.getSharedPreferences("biriz_library_prefs", Context.MODE_PRIVATE)
            val editor = libPrefs.edit()
            libPrefs.all.keys.forEach { key ->
                val isReadingKey = key.startsWith("lib_records_") ||
                    key.startsWith("lib_pending_record_sync_") ||
                    key.startsWith("lib_reading_summary_") ||
                    key.startsWith("lib_student_reading_summary_")
                if (isReadingKey && key.contains(classId)) {
                    editor.remove(key)
                }
            }
            editor.apply()
        }

        if (plan.resetDailyQuizzes) {
            val dqPrefs = appCtx.getSharedPreferences("biriz_daily_quiz_prefs", Context.MODE_PRIVATE)
            val editor = dqPrefs.edit()
            dqPrefs.all.keys.forEach { key ->
                if (key.contains(classId)) editor.remove(key)
            }
            editor.apply()
        }

        if (plan.resetAnnouncements) {
            CommunicationPersistenceHelper.saveAnnouncementsLocalOnly(appCtx, classId, emptyList())
        }
    }

    /**
     * Yeni eğitim yılına geçişi hem yerelde hem Firestore'da güvenli biçimde uygular.
     */
    suspend fun executeTransition(
        context: Context,
        classRoom: ClassRoom,
        plan: TransitionPlan
    ): TransitionResult = withContext(Dispatchers.IO) {
        if (!plan.isValid) {
            return@withContext TransitionResult(
                success = false,
                updatedClassRoom = classRoom,
                message = "Lütfen geçerli bir hedef sınıf ve şube bilgisi girin."
            )
        }

        val updatedRoom = classRoom.copy(
            gradeLevel = plan.targetGradeLevel,
            section = plan.targetSection
        )

        // 1. Önce yerel önbellekleri temizle ve kitap envanterini rafa al
        resetLocalCachesForNewYear(context, plan)

        // 2. Bulut Firestore güncellemesi (aynı classId üzerinde -> tüm veliler bağlı kalır)
        val db = try {
            SmartBoardHelper.getMainFirestore(context)
        } catch (e: Exception) {
            Log.e(TAG, "Firestore instance error during year transition", e)
            null
        }

        if (db != null && classRoom.id.isNotBlank() && classRoom.id != "default") {
            try {
                val classRef = db.collection("classrooms").document(classRoom.id)
                withTimeoutOrNull(8_000L) {
                    classRef.update(
                        mapOf(
                            "gradeLevel" to plan.targetGradeLevel,
                            "section" to plan.targetSection,
                            "previousGradeLabel" to plan.currentLabel,
                            "academicYearUpdatedAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }

                if (plan.resetStars) {
                    deleteCollectionPaginated(classRef.collection("stars"))
                    deleteCollectionPaginated(classRef.collection("star_records"))
                    deleteCollectionPaginated(classRef.collection(StarRewardPersistenceHelper.STUDENT_STAR_SUMMARIES_COLLECTION))
                    runCatching {
                        withTimeoutOrNull(4_000L) {
                            classRef.collection("meta").document("stars_summary").delete().await()
                        }
                    }
                    ClassActivityPulseHelper.markActivity(context, classRoom.id, ActivityPulseDomain.STARS)
                }

                if (plan.resetReadingHistory) {
                    deleteCollectionPaginated(classRef.collection("reading_records"))
                    deleteCollectionPaginated(classRef.collection("student_reading_summaries"))
                    runCatching {
                        withTimeoutOrNull(4_000L) {
                            classRef.collection("meta").document("reading_summary").delete().await()
                        }
                    }
                    ClassActivityPulseHelper.markActivity(context, classRoom.id, ActivityPulseDomain.READING)
                    ClassActivityPulseHelper.markActivity(context, classRoom.id, ActivityPulseDomain.BOOKS)
                }

                if (plan.resetDailyQuizzes) {
                    deleteCollectionPaginated(classRef.collection("daily_quizzes"))
                    deleteCollectionPaginated(classRef.collection("daily_quiz_submissions"))
                    deleteCollectionPaginated(classRef.collection("daily_quiz_media"))
                }

                if (plan.resetAnnouncements) {
                    deleteCollectionPaginated(classRef.collection("announcements"))
                    deleteCollectionPaginated(classRef.collection("announcement_receipts"))
                    ClassActivityPulseHelper.markActivity(context, classRoom.id, ActivityPulseDomain.ANNOUNCEMENTS)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Cloud year transition partially completed: ${e.message}")
            }
        }

        TransitionResult(
            success = true,
            updatedClassRoom = updatedRoom,
            message = "🎓 ${plan.currentLabel} → ${plan.targetLabel} yeni eğitim yılı geçişi tamamlandı! Tüm öğrenci ve veli bağlantılarınız korundu."
        )
    }

    private suspend fun deleteCollectionPaginated(
        col: CollectionReference,
        batchSize: Long = 100L,
        maxPages: Int = 25
    ) {
        for (page in 0 until maxPages) {
            val snap = try {
                withTimeoutOrNull(6_000L) { col.limit(batchSize).get().await() }
            } catch (_: Exception) {
                null
            } ?: break
            if (snap.isEmpty) break
            try {
                val batch = col.firestore.batch()
                snap.documents.forEach { batch.delete(it.reference) }
                withTimeoutOrNull(6_000L) { batch.commit().await() }
            } catch (_: Exception) {
                break
            }
            if (snap.size() < batchSize) break
        }
    }
}
