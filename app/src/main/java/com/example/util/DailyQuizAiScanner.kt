package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuizOption
import com.example.data.model.DailyQuizQuestion
import com.example.data.model.StarCategory
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Yapay zekanın test/çalışma sayfası fotoğrafından çıkardığı tekil soru taslağı.
 * Öğretmen doğru cevabı kendisi işaretleyeceği için tarama yalnızca hızlı metin/şık ayrıştırması yapar.
 */
data class ScannedQuizQuestionDraft(
    val tempId: String,
    val type: DailyQuestionType,
    val prompt: String,
    val options: List<String>,
    val correctOptionIndex: Int? = null, // Öğretmen kendisi işaretler (null)
    val correctTextAnswer: String = "",
    val suggestedCategoryId: String,
    val explanation: String = "",
    val hasVisualDiagram: Boolean = false
)

sealed interface QuizScanUiState {
    data object Idle : QuizScanUiState
    data class Scanning(val statusText: String = "Sorular ve şıklar okunuyor...") : QuizScanUiState
    data class Preview(
        val drafts: List<ScannedQuizQuestionDraft>,
        val sourceBitmap: Bitmap
    ) : QuizScanUiState
    data class Error(val message: String) : QuizScanUiState
}

/**
 * Test sayfası tarama sonuçlarını ayrıştırma ve DailyQuizQuestion modeline dönüştürme
 * saf iş mantığı yardımcısı (birim testlerine açık).
 */
object DailyQuizAiParser {
    // 1024px: Basılı test metinleri için cam gibi net, aynı zamanda ~%60 daha küçük ve hızlı yükleme
    private const val MAX_VISION_EDGE_PX = 1024

    private val OPTION_PREFIX_REGEX = Regex("^\\s*[A-Ea-e][).:\\-]\\s*")

    fun cleanOptionText(raw: String): String {
        return raw.trim().replace(OPTION_PREFIX_REGEX, "").trim()
    }

    fun resolveValidCategoryId(rawCategoryId: String?, fallbackCategoryId: String): String {
        val candidate = rawCategoryId?.trim()?.lowercase().orEmpty()
        if (candidate.isBlank()) return StarCategory.findById(fallbackCategoryId).id
        val exact = StarCategory.ALL_CATEGORIES.firstOrNull { it.id == candidate }
        if (exact != null) return exact.id
        val byName = StarCategory.ALL_CATEGORIES.firstOrNull {
            it.name.equals(rawCategoryId?.trim(), ignoreCase = true)
        }
        return byName?.id ?: StarCategory.findById(fallbackCategoryId).id
    }

    /**
     * Gemini structured JSON yanıtını (responseSchema) ScannedQuizQuestionDraft listesine dönüştürür.
     */
    fun parseScannedQuestionsJson(
        rawJson: String,
        fallbackCategoryId: String = "matematik"
    ): List<ScannedQuizQuestionDraft> {
        val root = JSONObject(rawJson)
        val arr = root.optJSONArray("questions") ?: JSONArray()
        val result = mutableListOf<ScannedQuizQuestionDraft>()

        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val prompt = obj.optString("prompt", "").trim()
            val rawType = obj.optString("questionType", "MULTIPLE_CHOICE").trim().uppercase()
            val qType = when (rawType) {
                "TRUE_FALSE" -> DailyQuestionType.TRUE_FALSE
                "SHORT_ANSWER" -> DailyQuestionType.SHORT_ANSWER
                else -> DailyQuestionType.MULTIPLE_CHOICE
            }

            val optsArr = obj.optJSONArray("options")
            val parsedOptions = mutableListOf<String>()
            if (optsArr != null) {
                for (j in 0 until optsArr.length()) {
                    val cleaned = cleanOptionText(optsArr.optString(j, ""))
                    if (cleaned.isNotBlank()) parsedOptions.add(cleaned)
                }
            }

            val normalizedOptions = when (qType) {
                DailyQuestionType.TRUE_FALSE -> listOf("Doğru", "Yanlış")
                DailyQuestionType.SHORT_ANSWER -> emptyList()
                DailyQuestionType.MULTIPLE_CHOICE -> parsedOptions.take(4)
            }

            val rawCorrectIdx = if (obj.has("correctOptionIndex") && !obj.isNull("correctOptionIndex")) {
                obj.optInt("correctOptionIndex", -1)
            } else -1

            val validCorrectIdx = when (qType) {
                DailyQuestionType.SHORT_ANSWER -> null
                else -> rawCorrectIdx.takeIf { it in normalizedOptions.indices }
            }

            val correctText = obj.optString("correctTextAnswer", "").trim()
            val explanation = obj.optString("explanation", "").trim()
            val hasDiagram = obj.optBoolean("hasVisualDiagram", false)
            val categoryId = resolveValidCategoryId(obj.optString("suggestedCategoryId", ""), fallbackCategoryId)

            if (prompt.isBlank() && normalizedOptions.isEmpty()) continue

            val finalType = if (qType == DailyQuestionType.MULTIPLE_CHOICE && normalizedOptions.size < 2) {
                DailyQuestionType.SHORT_ANSWER
            } else qType

            result.add(
                ScannedQuizQuestionDraft(
                    tempId = "scan_${i}_${UUID.randomUUID().toString().take(6)}",
                    type = finalType,
                    prompt = prompt,
                    options = if (finalType == DailyQuestionType.SHORT_ANSWER) emptyList() else normalizedOptions,
                    correctOptionIndex = if (finalType == DailyQuestionType.SHORT_ANSWER) null else validCorrectIdx,
                    correctTextAnswer = correctText,
                    suggestedCategoryId = categoryId,
                    explanation = explanation,
                    hasVisualDiagram = hasDiagram
                )
            )
        }
        return result
    }

    /**
     * Onaylanan tarama taslağını öğretmen düzenleyicisinin kullandığı DailyQuizQuestion nesnesine çevirir.
     * Taslakta doğru şık seçili değilse (null), öğretmen kendisi işaretlesin diye correctOptionId null bırakılır.
     */
    fun toDailyQuizQuestion(
        draft: ScannedQuizQuestionDraft,
        starReward: Int,
        attachedImageMediaId: String? = null,
        existingQuestionId: String? = null
    ): DailyQuizQuestion {
        val qId = existingQuestionId ?: "q_${UUID.randomUUID().toString().take(8)}"
        val options = when (draft.type) {
            DailyQuestionType.MULTIPLE_CHOICE -> {
                val base = draft.options.ifEmpty { listOf("", "", "") }
                base.mapIndexed { idx, txt ->
                    DailyQuizOption(
                        id = "opt_${UUID.randomUUID().toString().take(8)}_$idx",
                        text = txt
                    )
                }
            }
            DailyQuestionType.TRUE_FALSE -> listOf(
                DailyQuizOption("tf_true_$qId", "Doğru"),
                DailyQuizOption("tf_false_$qId", "Yanlış")
            )
            DailyQuestionType.SHORT_ANSWER -> emptyList()
        }

        val correctOptId = when (draft.type) {
            DailyQuestionType.SHORT_ANSWER -> null
            else -> draft.correctOptionIndex?.takeIf { it in options.indices }?.let { options[it].id }
        }

        return DailyQuizQuestion(
            id = qId,
            type = draft.type,
            prompt = draft.prompt,
            imageMediaId = attachedImageMediaId,
            options = options,
            correctOptionId = correctOptId,
            correctTextAnswer = draft.correctTextAnswer,
            explanation = draft.explanation,
            categoryId = draft.suggestedCategoryId,
            starReward = starReward.coerceAtLeast(1)
        )
    }

    fun scaleBitmapForVision(source: Bitmap, maxEdge: Int = MAX_VISION_EDGE_PX): Bitmap {
        val w = source.width
        val h = source.height
        val longest = maxOf(w, h)
        if (longest <= maxEdge) return source
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    fun decodeBitmapFromUriForVision(context: Context, uri: Uri, maxEdge: Int = MAX_VISION_EDGE_PX): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val longest = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sample = 1
            while (longest / (sample * 2) >= maxEdge) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null
            scaleBitmapForVision(raw, maxEdge)
        } catch (e: Exception) {
            Log.e("DailyQuizAiScanner", "Görsel taranmak üzere okunamadı: ${e.message}", e)
            null
        }
    }
}

/**
 * Firebase AI Logic (Gemini 4 Hydrogen + Gemini 3.5 Flash-Lite otomatik yedekli) ile
 * test/çalışma sayfası fotoğrafından yalnızca soru metnini, şıkları ve ders kategorisini çıkaran ViewModel.
 */
class DailyQuizScannerViewModel : ViewModel() {

    companion object {
        private const val TAG = "DailyQuizAiScanner"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }

    private val allowedCategoryIds = listOf(
        "matematik",
        "turkce",
        "fen_bilimleri",
        "hayat_bilgisi",
        "sosyal_bilgiler",
        "ingilizce",
        "gorsel_sanatlar",
        "muzik",
        "beden_egitimi",
        "kitap_kurdu",
        "ogretmen_ozel"
    )

    // Yalnızca hızlı metin/şık ayrıştırma şeması — soru çözme veya açıklama üretimi yok!
    private val scanSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "questionType" to Schema.enumeration(
                                values = listOf("MULTIPLE_CHOICE", "TRUE_FALSE", "SHORT_ANSWER"),
                                description = "Soru türü"
                            ),
                            "prompt" to Schema.string(
                                description = "Sorunun temiz Türkçe metni (başında soru numarası olmadan)"
                            ),
                            "options" to Schema.array(
                                items = Schema.string(),
                                description = "Şık metinleri (başında A), B), C), D) harfleri OLMADAN, en fazla 4 şık)"
                            ),
                            "suggestedCategoryId" to Schema.enumeration(
                                values = allowedCategoryIds,
                                description = "Ders kategorisi"
                            ),
                            "hasVisualDiagram" to Schema.boolean(
                                description = "Soru bir şekil/grafik/tabloya atıf yapıyorsa true, yoksa false"
                            )
                        )
                    ),
                    description = "Fotoğraftaki okunaklı sorular (en fazla 6 soru)"
                )
            )
        )
    }

    private fun createScannerModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.0f
                maxOutputTokens = 4096
                responseMimeType = "application/json"
                responseSchema = scanSchema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryScannerModel by lazy {
        createScannerModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackScannerModel by lazy {
        createScannerModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val _scanState = MutableStateFlow<QuizScanUiState>(QuizScanUiState.Idle)
    val scanState: StateFlow<QuizScanUiState> = _scanState.asStateFlow()

    private var activeScanJob: Job? = null

    fun resetState() {
        activeScanJob?.cancel()
        activeScanJob = null
        _scanState.value = QuizScanUiState.Idle
    }

    fun scanFromUri(
        context: Context,
        uri: Uri,
        defaultCategoryId: String,
        singleQuestionHint: Boolean = false
    ) {
        activeScanJob?.cancel()
        activeScanJob = viewModelScope.launch {
            _scanState.value = QuizScanUiState.Scanning("Görsel hazırlanıyor...")
            val bitmap = withContext(Dispatchers.IO) {
                DailyQuizAiParser.decodeBitmapFromUriForVision(context, uri)
            }
            if (bitmap == null) {
                _scanState.value = QuizScanUiState.Error("Seçilen fotoğraf okunamadı. Lütfen net bir test sayfası seçin.")
                return@launch
            }
            analyzeBitmapInternal(bitmap, defaultCategoryId, singleQuestionHint)
        }
    }

    fun scanFromBitmap(
        bitmap: Bitmap,
        defaultCategoryId: String,
        singleQuestionHint: Boolean = false
    ) {
        activeScanJob?.cancel()
        activeScanJob = viewModelScope.launch {
            _scanState.value = QuizScanUiState.Scanning("Görsel hazırlanıyor...")
            val scaled = withContext(Dispatchers.IO) {
                DailyQuizAiParser.scaleBitmapForVision(bitmap)
            }
            analyzeBitmapInternal(scaled, defaultCategoryId, singleQuestionHint)
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryScannerModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary scanner model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary scanner model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackScannerModel) }
    }

    private suspend fun analyzeBitmapInternal(
        bitmap: Bitmap,
        defaultCategoryId: String,
        singleQuestionHint: Boolean
    ) {
        try {
            // Firebase.ai SDK App Check belirtecini dahili olarak yönetir; manuel ön kontrol
            // çağırmak "Too many attempts." kilitlenmesine yol açabildiği için doğrudan tarama başlatılır.
            _scanState.value = QuizScanUiState.Scanning("Soru ve şıklar okunuyor...")

            val scopeInstruction = if (singleQuestionHint) {
                "Fotoğraftaki soruyu (birden fazla net soru varsa en fazla 6 soruyu) çıkar."
            } else {
                "Fotoğraftaki okunaklı soruları (en fazla 6 soru) sırasıyla çıkar."
            }

            val instructionText = """
                Fotoğraftaki Türkçe test/çalışma sorularını HIZLICA metne aktar.
                $scopeInstruction
                SADECE şunları yap:
                - Soruyu ÇÖZME, doğru cevabı arama, açıklama yazma.
                - prompt: Soru metnini başındaki soru numarasını atarak temiz Türkçe yaz.
                - options: Çoktan seçmeli şıkları başındaki A), B), C), D) harflerini kaldırarak sırayla yaz.
                - questionType: MULTIPLE_CHOICE, TRUE_FALSE veya SHORT_ANSWER seç.
                - suggestedCategoryId: Ders kategorisini seç.
                - hasVisualDiagram: Soru bir şekle/tabloya/grafiğe bakmayı gerektiriyorsa true yap.
            """.trimIndent()

            val promptContent = content {
                image(bitmap)
                text(instructionText)
            }

            val rawJson = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (rawJson.isBlank()) {
                _scanState.value = QuizScanUiState.Error("Fotoğraftan metin çıkarılamadı. Lütfen daha aydınlık ve net bir fotoğraf deneyin.")
                return
            }

            val drafts = DailyQuizAiParser.parseScannedQuestionsJson(rawJson, defaultCategoryId)
            if (drafts.isEmpty()) {
                _scanState.value = QuizScanUiState.Error("Fotoğrafta okunabilir bir soru bulunamadı. Lütfen soruyu kadraja daha net alarak tekrar deneyin.")
                return
            }

            _scanState.value = QuizScanUiState.Preview(
                drafts = drafts,
                sourceBitmap = bitmap
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Test sayfası tarama zaman aşımına uğradı", e)
            _scanState.value = QuizScanUiState.Error(
                "Soru okuma zaman aşımına uğradı. Fotoğrafı daha yakından çekerek veya internet bağlantınızı kontrol ederek tekrar deneyin."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Test sayfası yapay zeka taraması başarısız", e)
            val rawMsg = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Bilinmeyen hata"
            val lower = rawMsg.lowercase()
            val friendlyMessage = when {
                lower.contains("too many attempts") ->
                    "Güvenlik doğrulaması geçici olarak bekleme süresine girdi. Lütfen uygulamayı tamamen kapatıp 1-2 dakika sonra yeniden açarak tekrar deneyin.\n\nTeknik detay: $rawMsg (${getAppCheckDiagnosticSummary()})"
                lower.contains("app check") || lower.contains("attestation") || lower.contains("token") || lower.contains("403") ->
                    "Güvenlik doğrulaması (App Check) tamamlanamadı. İnternet bağlantınızı ve Google Play Hizmetleri'ni kontrol edip tekrar deneyin.\n\nTeknik detay: $rawMsg (${getAppCheckDiagnosticSummary()})"
                lower.contains("network") || lower.contains("unable to resolve host") || lower.contains("connection") ->
                    "İnternet bağlantısı kurulamadı. Bağlantınızı kontrol edip tekrar deneyin.\n\nTeknik detay: $rawMsg"
                else ->
                    "Tarama sırasında hata oluştu: $rawMsg"
            }
            _scanState.value = QuizScanUiState.Error(friendlyMessage)
        }
    }
}
