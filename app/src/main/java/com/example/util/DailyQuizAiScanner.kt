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
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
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
 */
data class ScannedQuizQuestionDraft(
    val tempId: String,
    val type: DailyQuestionType,
    val prompt: String,
    val options: List<String>,
    val correctOptionIndex: Int?, // 0..3 arası veya belirsizse null
    val correctTextAnswer: String,
    val suggestedCategoryId: String,
    val explanation: String,
    val hasVisualDiagram: Boolean
)

sealed interface QuizScanUiState {
    data object Idle : QuizScanUiState
    data object Scanning : QuizScanUiState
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
    private const val MAX_VISION_EDGE_PX = 1600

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

            // Boş veya anlamsız kayıtları ele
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
            else -> {
                val idx = draft.correctOptionIndex?.takeIf { it in options.indices } ?: 0
                options.getOrNull(idx)?.id
            }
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
 * Firebase AI Logic (Gemini 3.8 Flash) ile test/çalışma sayfası fotoğrafından
 * soruları, şıkları, doğru cevabı ve kategori önerisini yapılandırılmış JSON olarak çıkaran ViewModel.
 */
class DailyQuizScannerViewModel : ViewModel() {

    companion object {
        private const val TAG = "DailyQuizAiScanner"
        private const val SCAN_TIMEOUT_MS = 60_000L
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

    private val scanSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "questions" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "questionType" to Schema.enumeration(
                                values = listOf("MULTIPLE_CHOICE", "TRUE_FALSE", "SHORT_ANSWER"),
                                description = "Soru türü: çoktan seçmeli, doğru/yanlış veya kısa cevap"
                            ),
                            "prompt" to Schema.string(
                                description = "Sorunun tam, temiz ve imla kurallarına uygun Türkçe metni"
                            ),
                            "options" to Schema.array(
                                items = Schema.string(),
                                description = "Çoktan seçmeli şıklar (başında A), B), C), D) harfleri OLMADAN yalnızca şık metni, en fazla 4 şık)"
                            ),
                            "correctOptionIndex" to Schema.integer(
                                description = "Doğru şıkkın 0 tabanlı indeksi (A=0, B=1, C=2, D=3). Kısa cevap ise veya emin değilsen -1.",
                                nullable = true
                            ),
                            "correctTextAnswer" to Schema.string(
                                description = "Kısa cevap sorusuysa beklenen doğru yanıt; değilse boş string"
                            ),
                            "suggestedCategoryId" to Schema.enumeration(
                                values = allowedCategoryIds,
                                description = "Sorunun dersine en uygun kategori kimliği"
                            ),
                            "explanation" to Schema.string(
                                description = "İlkokul/ortaokul öğrencisinin anlayacağı 1 cümlelik kısa ve yapıcı Türkçe çözüm açıklaması"
                            ),
                            "hasVisualDiagram" to Schema.boolean(
                                description = "Soru metni resimdeki bir şekle, grafiğe, tabloya veya çizime atıfta bulunuyorsa true, yalnızca metinse false"
                            )
                        ),
                        optionalProperties = listOf("correctOptionIndex", "correctTextAnswer", "explanation")
                    ),
                    description = "Fotoğrafta okunabilen tüm soruların listesi (en fazla 6 soru)"
                )
            )
        )
    }

    // Lazy initialization — yalnızca ilk taramada değerlendirilir
    private val scannerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = scanSchema
            }
        )
    }

    private val _scanState = MutableStateFlow<QuizScanUiState>(QuizScanUiState.Idle)
    val scanState: StateFlow<QuizScanUiState> = _scanState.asStateFlow()

    fun resetState() {
        _scanState.value = QuizScanUiState.Idle
    }

    fun scanFromUri(
        context: Context,
        uri: Uri,
        defaultCategoryId: String,
        singleQuestionHint: Boolean = false
    ) {
        viewModelScope.launch {
            _scanState.value = QuizScanUiState.Scanning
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
        viewModelScope.launch {
            _scanState.value = QuizScanUiState.Scanning
            val scaled = withContext(Dispatchers.IO) {
                DailyQuizAiParser.scaleBitmapForVision(bitmap)
            }
            analyzeBitmapInternal(scaled, defaultCategoryId, singleQuestionHint)
        }
    }

    private suspend fun analyzeBitmapInternal(
        bitmap: Bitmap,
        defaultCategoryId: String,
        singleQuestionHint: Boolean
    ) {
        try {
            val scopeInstruction = if (singleQuestionHint) {
                "Fotoğraftaki ana soruyu (birden fazla net soru varsa en fazla 6 soruyu) çıkar."
            } else {
                "Fotoğraftaki tüm okunaklı test sorularını sırasıyla çıkar (en fazla 6 soru)."
            }

            val instructionText = """
                Sen deneyimli bir Türk sınıf öğretmenisin. Sana verilen ders kitabı / test sayfası fotoğrafını dikkatle incele.
                $scopeInstruction
                Kurallar:
                1. Soru metnini Türkçe imla ve noktalama kurallarına uygun, satır kırılmalarını düzelterek temiz şekilde yaz (soru numarasını başa yazma).
                2. Çoktan seçmeli sorularda şıkları sırasıyla options dizisine ekle; şık metinlerinin başına "A)", "B)", "C)", "D)" gibi harf önekleri KOYMA.
                3. Soruyu kendin dikkatlice çöz ve doğru şıkkın 0 tabanlı indeksini (correctOptionIndex) belirle. Eğer soru fotoğraf eksikliği nedeniyle çözülemiyorsa -1 ver.
                4. Kısa cevap sorusuysa questionType="SHORT_ANSWER" seç ve doğru yanıtı correctTextAnswer alanına yaz.
                5. Doğru/Yanlış sorusuysa questionType="TRUE_FALSE" seç (Doğru=0, Yanlış=1).
                6. Sorunun hangi derse ait olduğunu tahmin edip suggestedCategoryId alanını doldur.
                7. Öğrencinin cevapladıktan sonra öğrenebilmesi için explanation alanına 1 cümlelik kısa, sade Türkçe açıklama yaz.
                8. Soru "yukarıdaki şekle göre", "görseldeki", "tabloya göre" gibi bir görsele dayanıyorsa hasVisualDiagram=true yap.
            """.trimIndent()

            val response = withTimeout(SCAN_TIMEOUT_MS) {
                scannerModel.generateContent(
                    content {
                        image(bitmap)
                        text(instructionText)
                    }
                )
            }

            val rawJson = response.text
            if (rawJson.isNullOrBlank()) {
                _scanState.value = QuizScanUiState.Error("Yapay zeka fotoğraftan metin çıkaramadı. Lütfen daha aydınlık ve net bir fotoğraf deneyin.")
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
            _scanState.value = QuizScanUiState.Error("Tarama 60 saniyeyi aştı. İnternet bağlantınızı kontrol edip tekrar deneyin.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Test sayfası yapay zeka taraması başarısız", e)
            val rawMsg = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Bilinmeyen hata"
            val lower = rawMsg.lowercase()
            val friendlyMessage = when {
                lower.contains("app check") || lower.contains("attestation") || lower.contains("token") || lower.contains("403") ->
                    "Güvenlik doğrulaması (App Check) tamamlanamadı. İnternet bağlantınızı ve Google Play Hizmetleri'ni kontrol edip tekrar deneyin.\n\nTeknik detay: $rawMsg"
                lower.contains("network") || lower.contains("unable to resolve host") || lower.contains("connection") ->
                    "İnternet bağlantısı kurulamadı. Bağlantınızı kontrol edip tekrar deneyin.\n\nTeknik detay: $rawMsg"
                else ->
                    "Tarama sırasında hata oluştu: $rawMsg"
            }
            _scanState.value = QuizScanUiState.Error(friendlyMessage)
        }
    }
}
