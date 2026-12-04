package com.example.util

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.data.model.DailyQuestionAnswerRecord
import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizOption
import com.example.data.model.DailyQuizQuestion
import com.example.data.model.DailyQuizSubmission
import com.example.data.model.QuizMediaAsset
import com.example.data.model.QuizMediaKind
import com.example.data.model.Student
import com.example.data.repository.StarRewardPersistenceHelper
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

data class DailyQuizSubmitResult(
    val success: Boolean,
    val alreadySubmitted: Boolean = false,
    val submission: DailyQuizSubmission? = null,
    val awardedStars: Int = 0,
    val bonusStars: Int = 0,
    val message: String = ""
)

/**
 * Günün Yıldızlı Soruları kalıcı depolama ve gerçek zamanlı Firestore yöneticisi.
 *
 * Firestore Koleksiyonları (classrooms/{classId}/...):
 * - daily_quizzes/{quizId}
 * - daily_quiz_submissions/{quizId}_{studentId}
 * - daily_quiz_media/{mediaId} (Görsel ve ses kayıtları ayrı belgelerde saklanır)
 */
object DailyQuizPersistenceHelper {
    private const val TAG = "DailyQuizPersistence"
    private const val PREFS_NAME = "biriz_daily_quiz_prefs"
    private const val KEY_QUIZZES_PREFIX = "dq_quizzes_"
    private const val KEY_SUBMISSIONS_PREFIX = "dq_submissions_"

    private const val COLL_QUIZZES = "daily_quizzes"
    private const val COLL_SUBMISSIONS = "daily_quiz_submissions"
    private const val COLL_MEDIA = "daily_quiz_media"

    private val syncScope = CoroutineScope(Dispatchers.IO)
    private val prefsLock = Any()
    private val mediaMemoryCache = ConcurrentHashMap<String, QuizMediaAsset>()

    private fun getFirestore(context: Context): FirebaseFirestore? {
        return try {
            FirestoreProvider.get(context)
        } catch (_: Exception) {
            null
        }
    }

    // -------------------------------------------------------------------------
    // 1. QUIZZES (Yerel Önbellek + Firestore)
    // -------------------------------------------------------------------------

    fun loadQuizzes(context: Context, classId: String): List<DailyQuiz> {
        if (classId.isBlank()) return emptyList()
        val jsonStr = synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("$KEY_QUIZZES_PREFIX$classId", null)
        } ?: return emptyList()

        return try {
            val arr = JSONArray(jsonStr)
            val list = mutableListOf<DailyQuiz>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val quiz = deserializeQuiz(obj, classId)
                if (quiz.id.isNotBlank()) list.add(quiz)
            }
            list.distinctBy { it.id }
                .sortedWith(compareByDescending<DailyQuiz> { it.publishDateKey }.thenByDescending { it.updatedAt })
        } catch (e: Exception) {
            Log.e(TAG, "Günlük sorular önbellekten okunamadı: ${e.message}")
            emptyList()
        }
    }

    private fun saveQuizzesLocalOnly(context: Context, classId: String, quizzes: List<DailyQuiz>) {
        if (classId.isBlank()) return
        val sorted = quizzes.distinctBy { it.id }
            .sortedWith(compareByDescending<DailyQuiz> { it.publishDateKey }.thenByDescending { it.updatedAt })
        val arr = JSONArray()
        sorted.forEach { arr.put(serializeQuiz(it)) }
        synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("$KEY_QUIZZES_PREFIX$classId", arr.toString())
                .apply()
        }
    }

    fun saveQuiz(
        context: Context,
        classId: String,
        quiz: DailyQuiz,
        pendingMediaAssets: Map<String, QuizMediaAsset> = emptyMap()
    ): List<DailyQuiz> {
        val nowMs = System.currentTimeMillis()
        val cleanQuiz = quiz.copy(
            classId = classId,
            title = quiz.title.trim().ifBlank { "Günün Yıldızlı Soruları" },
            updatedAt = nowMs
        )

        // Önce yeni eklenen görsel/ses varlıklarını önbelleğe ve Firestore'a yükle
        val referencedMediaIds = buildSet {
            cleanQuiz.questions.forEach { q ->
                q.imageMediaId?.let { add(it) }
                q.audioMediaId?.let { add(it) }
                q.options.forEach { opt ->
                    opt.imageMediaId?.let { add(it) }
                    opt.audioMediaId?.let { add(it) }
                }
            }
        }
        referencedMediaIds.forEach { mediaId ->
            pendingMediaAssets[mediaId]?.let { asset ->
                cacheAndUploadMediaAsset(context, classId, asset)
            }
        }

        val current = loadQuizzes(context, classId).toMutableList()
        val idx = current.indexOfFirst { it.id == cleanQuiz.id }
        if (idx >= 0) current[idx] = cleanQuiz else current.add(0, cleanQuiz)
        saveQuizzesLocalOnly(context, classId, current)
        uploadQuizToFirestore(context, classId, cleanQuiz)
        return loadQuizzes(context, classId)
    }

    fun deleteQuiz(context: Context, classId: String, quizId: String): List<DailyQuiz> {
        if (classId.isBlank() || quizId.isBlank()) return loadQuizzes(context, classId)
        val filtered = loadQuizzes(context, classId).filterNot { it.id == quizId }
        saveQuizzesLocalOnly(context, classId, filtered)

        if (classId != "default") {
            syncScope.launch {
                try {
                    getFirestore(context)
                        ?.collection("classrooms")?.document(classId)
                        ?.collection(COLL_QUIZZES)?.document(quizId)
                        ?.delete()
                } catch (e: Exception) {
                    Log.e(TAG, "Quiz Firestore'dan silinemedi ($quizId): ${e.message}")
                }
            }
        }
        return filtered
    }

    private fun uploadQuizToFirestore(context: Context, classId: String, quiz: DailyQuiz) {
        if (classId.isBlank() || classId == "default") return
        syncScope.launch {
            try {
                val db = getFirestore(context) ?: return@launch
                val data = hashMapOf<String, Any?>(
                    "id" to quiz.id,
                    "classId" to classId,
                    "title" to quiz.title,
                    "publishDateKey" to quiz.publishDateKey,
                    "bonusEnabled" to quiz.bonusEnabled,
                    "bonusStars" to quiz.bonusStars,
                    "bonusCategoryId" to quiz.bonusCategoryId,
                    "defaultCategoryId" to quiz.defaultCategoryId,
                    "defaultStarReward" to quiz.defaultStarReward,
                    "shuffleOptions" to quiz.shuffleOptions,
                    "teacherName" to quiz.teacherName,
                    "createdAt" to quiz.createdAt,
                    "updatedAt" to quiz.updatedAt,
                    "questionsJson" to serializeQuestions(quiz.questions).toString()
                )
                db.collection("classrooms").document(classId)
                    .collection(COLL_QUIZZES).document(quiz.id)
                    .set(data, SetOptions.merge())
            } catch (e: Exception) {
                Log.e(TAG, "Quiz Firestore'a yüklenemedi (${quiz.id}): ${e.message}")
            }
        }
    }

    fun observeFirestoreQuizzes(
        context: Context,
        classId: String,
        onUpdate: (List<DailyQuiz>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        return db.collection("classrooms").document(classId)
            .collection(COLL_QUIZZES)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                try {
                    val list = snapshot.documents.mapNotNull { parseQuizDocument(it, classId) }
                        .distinctBy { it.id }
                        .sortedWith(compareByDescending<DailyQuiz> { it.publishDateKey }.thenByDescending { it.updatedAt })
                    saveQuizzesLocalOnly(appCtx, classId, list)
                    onUpdate(list)
                } catch (e: Exception) {
                    Log.e(TAG, "Quiz snapshot okunamadı: ${e.message}")
                }
            }
    }

    // -------------------------------------------------------------------------
    // 2. SUBMISSIONS (Öğrenci Cevapları + Otomatik Yıldız Ödüllendirme)
    // -------------------------------------------------------------------------

    fun loadSubmissions(context: Context, classId: String): List<DailyQuizSubmission> {
        if (classId.isBlank()) return emptyList()
        val jsonStr = synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("$KEY_SUBMISSIONS_PREFIX$classId", null)
        } ?: return emptyList()

        return try {
            val arr = JSONArray(jsonStr)
            val list = mutableListOf<DailyQuizSubmission>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val sub = deserializeSubmission(obj, classId)
                if (sub.id.isNotBlank() && sub.studentId.isNotBlank()) list.add(sub)
            }
            list.distinctBy { it.id }.sortedByDescending { it.completedAt }
        } catch (e: Exception) {
            Log.e(TAG, "Quiz çözümleri önbellekten okunamadı: ${e.message}")
            emptyList()
        }
    }

    private fun saveSubmissionsLocalOnly(context: Context, classId: String, submissions: List<DailyQuizSubmission>) {
        if (classId.isBlank()) return
        val sorted = submissions.distinctBy { it.id }.sortedByDescending { it.completedAt }
        val arr = JSONArray()
        sorted.forEach { arr.put(serializeSubmission(it)) }
        synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("$KEY_SUBMISSIONS_PREFIX$classId", arr.toString())
                .apply()
        }
    }

    /**
     * Öğrencinin tamamladığı Günün Soruları yanıtlarını kaydeder ve her sorunun kendi
     * kategorisine (+ tam puan bonusu varsa bonus kategorisine) yıldızları anında işler.
     * Belirleyici kimlik ("${quiz.id}_${student.id}") sayesinde mükerrer yıldız kazanımı önlenir.
     */
    fun submitStudentQuiz(
        context: Context,
        quiz: DailyQuiz,
        student: Student,
        answers: List<DailyQuestionAnswerRecord>,
        parentEmail: String,
        parentName: String
    ): DailyQuizSubmitResult {
        val classId = quiz.classId
        val submissionId = "${quiz.id}_${student.id}"
        val existing = loadSubmissions(context, classId).firstOrNull { it.id == submissionId }
        if (existing != null) {
            return DailyQuizSubmitResult(
                success = true,
                alreadySubmitted = true,
                submission = existing,
                awardedStars = existing.totalStarsEarned,
                bonusStars = existing.bonusStarsEarned,
                message = "Bu günün soruları daha önce tamamlanmış."
            )
        }

        val plan = DailyQuizAnalyticsHelper.buildSubmissionAndStarPlan(
            quiz = quiz,
            student = student,
            answers = answers,
            parentEmail = parentEmail,
            parentName = parentName
        )

        val updatedList = listOf(plan.submission) + loadSubmissions(context, classId).filterNot { it.id == submissionId }
        saveSubmissionsLocalOnly(context, classId, updatedList)
        uploadSubmissionToFirestore(context, classId, plan.submission)

        // Kazanılan yıldızları ilgili ders/değer kategorilerine + varsa bonus kategorisine işle
        if (plan.starRecords.isNotEmpty()) {
            StarRewardPersistenceHelper.addStarRecords(context, classId, plan.starRecords)
        }

        val msg = when {
            plan.submission.isLateSubmission ->
                "Telafi çözümü tamamlandı! Cevapların başarı istatistiklerine işlendi (süresi geçtiği için yıldız eklenmedi)."
            plan.submission.bonusStarsEarned > 0 ->
                "Tebrikler! Tüm soruları doğru bildin ve bonusla birlikte +${plan.submission.totalStarsEarned} ⭐ kazandın!"
            plan.submission.totalStarsEarned > 0 ->
                "Harika! +${plan.submission.totalStarsEarned} ⭐ hesabına eklendi."
            else ->
                "Cevapların kaydedildi. Bir sonraki sorularda başarılar!"
        }

        return DailyQuizSubmitResult(
            success = true,
            alreadySubmitted = false,
            submission = plan.submission,
            awardedStars = plan.submission.totalStarsEarned,
            bonusStars = plan.submission.bonusStarsEarned,
            message = msg
        )
    }

    private fun uploadSubmissionToFirestore(context: Context, classId: String, submission: DailyQuizSubmission) {
        if (classId.isBlank() || classId == "default") return
        syncScope.launch {
            try {
                val db = getFirestore(context) ?: return@launch
                val data = hashMapOf<String, Any?>(
                    "id" to submission.id,
                    "quizId" to submission.quizId,
                    "classId" to classId,
                    "publishDateKey" to submission.publishDateKey,
                    "studentId" to submission.studentId,
                    "studentName" to submission.studentName,
                    "studentNumber" to submission.studentNumber,
                    "submittedByParentEmail" to submission.submittedByParentEmail,
                    "submittedByParentName" to submission.submittedByParentName,
                    "correctCount" to submission.correctCount,
                    "wrongCount" to submission.wrongCount,
                    "totalQuestions" to submission.totalQuestions,
                    "questionStarsEarned" to submission.questionStarsEarned,
                    "bonusStarsEarned" to submission.bonusStarsEarned,
                    "totalStarsEarned" to submission.totalStarsEarned,
                    "isLateSubmission" to submission.isLateSubmission,
                    "completedAt" to submission.completedAt,
                    "answersJson" to serializeAnswers(submission.answers).toString()
                )
                db.collection("classrooms").document(classId)
                    .collection(COLL_SUBMISSIONS).document(submission.id)
                    .set(data, SetOptions.merge())
            } catch (e: Exception) {
                Log.e(TAG, "Quiz çözümü Firestore'a yüklenemedi (${submission.id}): ${e.message}")
            }
        }
    }

    fun observeFirestoreSubmissions(
        context: Context,
        classId: String,
        onUpdate: (List<DailyQuizSubmission>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        return db.collection("classrooms").document(classId)
            .collection(COLL_SUBMISSIONS)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                try {
                    val list = snapshot.documents.mapNotNull { parseSubmissionDocument(it, classId) }
                        .distinctBy { it.id }
                        .sortedByDescending { it.completedAt }
                    saveSubmissionsLocalOnly(appCtx, classId, list)
                    onUpdate(list)
                } catch (e: Exception) {
                    Log.e(TAG, "Quiz çözümleri snapshot okunamadı: ${e.message}")
                }
            }
    }

    // -------------------------------------------------------------------------
    // 3. MEDIA ASSETS (Fotoğraf & Ses Kayıtları — Bellek + Disk + Firestore)
    // -------------------------------------------------------------------------

    fun cacheAndUploadMediaAsset(context: Context, classId: String, asset: QuizMediaAsset) {
        mediaMemoryCache[asset.id] = asset
        QuizMediaHelper.writeAssetToLocalCache(context, asset)
        if (classId.isBlank() || classId == "default") return
        syncScope.launch {
            try {
                val db = getFirestore(context) ?: return@launch
                val payload = hashMapOf<String, Any?>(
                    "id" to asset.id,
                    "classId" to classId,
                    "kind" to asset.kind.name,
                    "mimeType" to asset.mimeType,
                    "base64Data" to asset.base64Data,
                    "durationMs" to asset.durationMs,
                    "createdAt" to asset.createdAt
                )
                db.collection("classrooms").document(classId)
                    .collection(COLL_MEDIA).document(asset.id)
                    .set(payload, SetOptions.merge())
            } catch (e: Exception) {
                Log.e(TAG, "Quiz medyası yüklenemedi (${asset.id}): ${e.message}")
            }
        }
    }

    fun loadMediaAsset(
        context: Context,
        classId: String,
        mediaId: String,
        expectedKind: QuizMediaKind,
        onResult: (QuizMediaAsset?) -> Unit
    ) {
        if (mediaId.isBlank()) {
            onResult(null)
            return
        }
        mediaMemoryCache[mediaId]?.let { cached ->
            onResult(cached)
            return
        }

        val appCtx = context.applicationContext ?: context
        syncScope.launch {
            // 1) Yerel disk önbelleğini kontrol et
            val localFile = QuizMediaHelper.getCachedMediaFile(appCtx, mediaId, expectedKind)
            if (localFile.exists() && localFile.length() > 0L) {
                try {
                    val bytes = localFile.readBytes()
                    val asset = QuizMediaAsset(
                        id = mediaId,
                        classId = classId,
                        kind = expectedKind,
                        mimeType = if (expectedKind == QuizMediaKind.IMAGE) "image/jpeg" else "audio/mp4",
                        base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP),
                        durationMs = 0L
                    )
                    mediaMemoryCache[mediaId] = asset
                    withContext(Dispatchers.Main) { onResult(asset) }
                    return@launch
                } catch (_: Exception) {}
            }

            // 2) Firestore'dan indir
            if (classId.isBlank() || classId == "default") {
                withContext(Dispatchers.Main) { onResult(null) }
                return@launch
            }
            val db = getFirestore(appCtx)
            if (db == null) {
                withContext(Dispatchers.Main) { onResult(null) }
                return@launch
            }
            db.collection("classrooms").document(classId)
                .collection(COLL_MEDIA).document(mediaId)
                .get()
                .addOnSuccessListener { doc ->
                    if (doc != null && doc.exists()) {
                        val b64 = doc.getString("base64Data") ?: ""
                        if (b64.isNotBlank()) {
                            val kindStr = doc.getString("kind") ?: expectedKind.name
                            val kind = QuizMediaKind.entries.firstOrNull { it.name == kindStr } ?: expectedKind
                            val asset = QuizMediaAsset(
                                id = mediaId,
                                classId = classId,
                                kind = kind,
                                mimeType = doc.getString("mimeType")
                                    ?: if (kind == QuizMediaKind.IMAGE) "image/jpeg" else "audio/mp4",
                                base64Data = b64,
                                durationMs = doc.getLong("durationMs") ?: 0L,
                                createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                            )
                            mediaMemoryCache[mediaId] = asset
                            syncScope.launch {
                                QuizMediaHelper.writeAssetToLocalCache(appCtx, asset)
                            }
                            onResult(asset)
                        } else {
                            onResult(null)
                        }
                    } else {
                        onResult(null)
                    }
                }
                .addOnFailureListener {
                    onResult(null)
                }
        }
    }

    // -------------------------------------------------------------------------
    // 4. SERIALIZATION / DESERIALIZATION
    // -------------------------------------------------------------------------

    private fun serializeQuestions(questions: List<DailyQuizQuestion>): JSONArray {
        val arr = JSONArray()
        questions.forEach { q ->
            val optArr = JSONArray()
            q.options.forEach { opt ->
                optArr.put(
                    JSONObject().apply {
                        put("id", opt.id)
                        put("text", opt.text)
                        opt.imageMediaId?.let { put("imageMediaId", it) }
                        opt.audioMediaId?.let { put("audioMediaId", it) }
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", q.id)
                    put("type", q.type.name)
                    put("prompt", q.prompt)
                    q.imageMediaId?.let { put("imageMediaId", it) }
                    q.audioMediaId?.let { put("audioMediaId", it) }
                    put("options", optArr)
                    q.correctOptionId?.let { put("correctOptionId", it) }
                    put("correctTextAnswer", q.correctTextAnswer)
                    put("explanation", q.explanation)
                    put("categoryId", q.categoryId)
                    put("starReward", q.starReward)
                }
            )
        }
        return arr
    }

    private fun deserializeQuestions(arr: JSONArray?): List<DailyQuizQuestion> {
        if (arr == null) return emptyList()
        val list = mutableListOf<DailyQuizQuestion>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val typeStr = obj.optString("type", DailyQuestionType.MULTIPLE_CHOICE.name)
            val qType = DailyQuestionType.entries.firstOrNull { it.name == typeStr } ?: DailyQuestionType.MULTIPLE_CHOICE
            val optArr = obj.optJSONArray("options")
            val options = mutableListOf<DailyQuizOption>()
            if (optArr != null) {
                for (j in 0 until optArr.length()) {
                    val o = optArr.optJSONObject(j) ?: continue
                    options.add(
                        DailyQuizOption(
                            id = o.optString("id", "opt_$j"),
                            text = o.optString("text", ""),
                            imageMediaId = o.optString("imageMediaId", "").takeIf { it.isNotBlank() && it != "null" },
                            audioMediaId = o.optString("audioMediaId", "").takeIf { it.isNotBlank() && it != "null" }
                        )
                    )
                }
            }
            list.add(
                DailyQuizQuestion(
                    id = obj.optString("id", "q_$i"),
                    type = qType,
                    prompt = obj.optString("prompt", ""),
                    imageMediaId = obj.optString("imageMediaId", "").takeIf { it.isNotBlank() && it != "null" },
                    audioMediaId = obj.optString("audioMediaId", "").takeIf { it.isNotBlank() && it != "null" },
                    options = options,
                    correctOptionId = obj.optString("correctOptionId", "").takeIf { it.isNotBlank() && it != "null" },
                    correctTextAnswer = obj.optString("correctTextAnswer", ""),
                    explanation = obj.optString("explanation", ""),
                    categoryId = obj.optString("categoryId", "matematik").ifBlank { "matematik" },
                    starReward = obj.optInt("starReward", 1).coerceAtLeast(1)
                )
            )
        }
        return list
    }

    private fun serializeQuiz(quiz: DailyQuiz): JSONObject {
        return JSONObject().apply {
            put("id", quiz.id)
            put("classId", quiz.classId)
            put("title", quiz.title)
            put("publishDateKey", quiz.publishDateKey)
            put("questions", serializeQuestions(quiz.questions))
            put("bonusEnabled", quiz.bonusEnabled)
            put("bonusStars", quiz.bonusStars)
            put("bonusCategoryId", quiz.bonusCategoryId)
            put("defaultCategoryId", quiz.defaultCategoryId)
            put("defaultStarReward", quiz.defaultStarReward)
            put("shuffleOptions", quiz.shuffleOptions)
            put("teacherName", quiz.teacherName)
            put("createdAt", quiz.createdAt)
            put("updatedAt", quiz.updatedAt)
        }
    }

    private fun deserializeQuiz(obj: JSONObject, fallbackClassId: String): DailyQuiz {
        return DailyQuiz(
            id = obj.optString("id", ""),
            classId = obj.optString("classId", fallbackClassId).ifBlank { fallbackClassId },
            title = obj.optString("title", "Günün Yıldızlı Soruları"),
            publishDateKey = obj.optString("publishDateKey", DailyQuizAnalyticsHelper.todayDateKey()),
            questions = deserializeQuestions(obj.optJSONArray("questions")),
            bonusEnabled = obj.optBoolean("bonusEnabled", false),
            bonusStars = obj.optInt("bonusStars", 2).coerceAtLeast(0),
            bonusCategoryId = obj.optString("bonusCategoryId", "ogretmen_ozel").ifBlank { "ogretmen_ozel" },
            defaultCategoryId = obj.optString("defaultCategoryId", "matematik").ifBlank { "matematik" },
            defaultStarReward = obj.optInt("defaultStarReward", 1).coerceAtLeast(1),
            shuffleOptions = obj.optBoolean("shuffleOptions", false),
            teacherName = obj.optString("teacherName", ""),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
        )
    }

    private fun parseQuizDocument(doc: DocumentSnapshot, classId: String): DailyQuiz? {
        val id = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id
        if (id.isBlank()) return null
        val questionsJson = doc.getString("questionsJson") ?: "[]"
        val questions = try {
            deserializeQuestions(JSONArray(questionsJson))
        } catch (_: Exception) {
            emptyList()
        }
        return DailyQuiz(
            id = id,
            classId = doc.getString("classId")?.takeIf { it.isNotBlank() } ?: classId,
            title = doc.getString("title") ?: "Günün Yıldızlı Soruları",
            publishDateKey = doc.getString("publishDateKey") ?: DailyQuizAnalyticsHelper.todayDateKey(),
            questions = questions,
            bonusEnabled = doc.getBoolean("bonusEnabled") ?: false,
            bonusStars = (doc.getLong("bonusStars") ?: 2L).toInt().coerceAtLeast(0),
            bonusCategoryId = doc.getString("bonusCategoryId")?.takeIf { it.isNotBlank() } ?: "ogretmen_ozel",
            defaultCategoryId = doc.getString("defaultCategoryId")?.takeIf { it.isNotBlank() } ?: "matematik",
            defaultStarReward = (doc.getLong("defaultStarReward") ?: 1L).toInt().coerceAtLeast(1),
            shuffleOptions = doc.getBoolean("shuffleOptions") ?: false,
            teacherName = doc.getString("teacherName") ?: "",
            createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
            updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
        )
    }

    private fun serializeAnswers(answers: List<DailyQuestionAnswerRecord>): JSONArray {
        val arr = JSONArray()
        answers.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("questionId", a.questionId)
                    put("categoryId", a.categoryId)
                    a.selectedOptionId?.let { put("selectedOptionId", it) }
                    put("typedAnswer", a.typedAnswer)
                    put("isCorrect", a.isCorrect)
                    put("earnedStars", a.earnedStars)
                    put("answeredAt", a.answeredAt)
                }
            )
        }
        return arr
    }

    private fun deserializeAnswers(arr: JSONArray?): List<DailyQuestionAnswerRecord> {
        if (arr == null) return emptyList()
        val list = mutableListOf<DailyQuestionAnswerRecord>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                DailyQuestionAnswerRecord(
                    questionId = o.optString("questionId", ""),
                    categoryId = o.optString("categoryId", "matematik").ifBlank { "matematik" },
                    selectedOptionId = o.optString("selectedOptionId", "").takeIf { it.isNotBlank() && it != "null" },
                    typedAnswer = o.optString("typedAnswer", ""),
                    isCorrect = o.optBoolean("isCorrect", false),
                    earnedStars = o.optInt("earnedStars", 0).coerceAtLeast(0),
                    answeredAt = o.optLong("answeredAt", System.currentTimeMillis())
                )
            )
        }
        return list
    }

    private fun serializeSubmission(sub: DailyQuizSubmission): JSONObject {
        return JSONObject().apply {
            put("id", sub.id)
            put("quizId", sub.quizId)
            put("classId", sub.classId)
            put("publishDateKey", sub.publishDateKey)
            put("studentId", sub.studentId)
            put("studentName", sub.studentName)
            put("studentNumber", sub.studentNumber)
            put("submittedByParentEmail", sub.submittedByParentEmail)
            put("submittedByParentName", sub.submittedByParentName)
            put("answers", serializeAnswers(sub.answers))
            put("correctCount", sub.correctCount)
            put("wrongCount", sub.wrongCount)
            put("totalQuestions", sub.totalQuestions)
            put("questionStarsEarned", sub.questionStarsEarned)
            put("bonusStarsEarned", sub.bonusStarsEarned)
            put("totalStarsEarned", sub.totalStarsEarned)
            put("isLateSubmission", sub.isLateSubmission)
            put("completedAt", sub.completedAt)
        }
    }

    private fun deserializeSubmission(obj: JSONObject, fallbackClassId: String): DailyQuizSubmission {
        return DailyQuizSubmission(
            id = obj.optString("id", ""),
            quizId = obj.optString("quizId", ""),
            classId = obj.optString("classId", fallbackClassId).ifBlank { fallbackClassId },
            publishDateKey = obj.optString("publishDateKey", ""),
            studentId = obj.optString("studentId", ""),
            studentName = obj.optString("studentName", ""),
            studentNumber = obj.optString("studentNumber", ""),
            submittedByParentEmail = obj.optString("submittedByParentEmail", ""),
            submittedByParentName = obj.optString("submittedByParentName", ""),
            answers = deserializeAnswers(obj.optJSONArray("answers")),
            correctCount = obj.optInt("correctCount", 0),
            wrongCount = obj.optInt("wrongCount", 0),
            totalQuestions = obj.optInt("totalQuestions", 0),
            questionStarsEarned = obj.optInt("questionStarsEarned", 0),
            bonusStarsEarned = obj.optInt("bonusStarsEarned", 0),
            totalStarsEarned = obj.optInt("totalStarsEarned", 0),
            isLateSubmission = obj.optBoolean("isLateSubmission", false),
            completedAt = obj.optLong("completedAt", System.currentTimeMillis())
        )
    }

    private fun parseSubmissionDocument(doc: DocumentSnapshot, classId: String): DailyQuizSubmission? {
        val id = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id
        val studentId = doc.getString("studentId") ?: ""
        if (id.isBlank() || studentId.isBlank()) return null
        val answersJson = doc.getString("answersJson") ?: "[]"
        val answers = try {
            deserializeAnswers(JSONArray(answersJson))
        } catch (_: Exception) {
            emptyList()
        }
        return DailyQuizSubmission(
            id = id,
            quizId = doc.getString("quizId") ?: "",
            classId = doc.getString("classId")?.takeIf { it.isNotBlank() } ?: classId,
            publishDateKey = doc.getString("publishDateKey") ?: "",
            studentId = studentId,
            studentName = doc.getString("studentName") ?: "",
            studentNumber = doc.getString("studentNumber") ?: "",
            submittedByParentEmail = doc.getString("submittedByParentEmail") ?: "",
            submittedByParentName = doc.getString("submittedByParentName") ?: "",
            answers = answers,
            correctCount = (doc.getLong("correctCount") ?: 0L).toInt(),
            wrongCount = (doc.getLong("wrongCount") ?: 0L).toInt(),
            totalQuestions = (doc.getLong("totalQuestions") ?: answers.size.toLong()).toInt(),
            questionStarsEarned = (doc.getLong("questionStarsEarned") ?: 0L).toInt(),
            bonusStarsEarned = (doc.getLong("bonusStarsEarned") ?: 0L).toInt(),
            totalStarsEarned = (doc.getLong("totalStarsEarned") ?: 0L).toInt(),
            isLateSubmission = doc.getBoolean("isLateSubmission") ?: false,
            completedAt = doc.getLong("completedAt") ?: System.currentTimeMillis()
        )
    }
}
