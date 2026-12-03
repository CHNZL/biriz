package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuizOption
import com.example.data.model.DailyQuizQuestion
import com.example.data.model.StarCategory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

/**
 * Test veya çalışma sayfası fotoğrafından cihaz içi metin okuma (OCR) ile çıkarılan tekil soru taslağı.
 * Öğretmen doğru cevabı kendisi işaretleyeceği için correctOptionIndex varsayılan olarak null bırakılır.
 */
data class ScannedQuizQuestionDraft(
    val tempId: String,
    val type: DailyQuestionType,
    val prompt: String,
    val options: List<String>,
    val correctOptionIndex: Int? = null,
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
    // 1600px: Basılı Türkçe test metinlerindeki noktalı harfleri (ğ, ü, ş, ı, İ, ö, ç) net okumak için ideal
    private const val MAX_VISION_EDGE_PX = 1600
    private const val MAX_EXTRACTED_QUESTIONS = 6
    private val TR_LOCALE = Locale("tr", "TR")

    private val OPTION_PREFIX_REGEX = Regex("^\\s*(?:\\(([A-Ea-e])\\)|([A-Ea-e])\\s*[).:\\-])\\s*")

    // Satır başında tekil şık: A) ..., B. ..., C: ..., D- ..., (A) ...
    private val LINE_START_OPTION_REGEX = Regex(
        "^\\s*(?:\\(([A-Da-d])\\)|([A-Da-d])\\s*[).:\\-])\\s*(.*)$"
    )

    // Aynı satırda yan yana şıklar: "A) 12   B) 16   C) 20   D) 24"
    private val INLINE_OPTION_MARKER_REGEX = Regex(
        "(?:^|\\s{2,}|(?<=\\s))(?:\\(([A-Da-d])\\)|([A-Da-d])\\s*[).:\\-])\\s+"
    )

    // Soru numarası başlangıcı: "1. ...", "2) ...", "3- ...", "Soru 1: ...", "1. Soru ..."
    private val QUESTION_NUMBER_REGEX = Regex(
        "^\\s*(?:(?:[Ss]oru\\s+)?(\\d{1,2})\\s*[.)\\-:]\\s*(?:[Ss]oru\\s*[:.\\-]?\\s*)?)(.+)$"
    )

    // Yalnızca sayfa numarası / tek karakter gürültü filtresi
    private val LONE_PAGE_NUMBER_REGEX = Regex("^\\s*[-–—]?\\s*\\d{1,3}\\s*[-–—]?\\s*$")

    private val VISUAL_DIAGRAM_KEYWORDS = listOf(
        "şekle", "şekilde", "şekli", "grafiğe", "grafikte", "grafik",
        "tabloya", "tabloda", "tablo", "görsele", "görselde", "görseli",
        "resme", "resimde", "resmi", "yukarıdaki", "yandaki", "aşağıdaki şekil",
        "şemaya", "şemada", "haritaya", "haritada", "taralı"
    )

    private val CATEGORY_KEYWORDS: Map<String, List<String>> = mapOf(
        "matematik" to listOf(
            "sayı", "rakam", "toplam", "fark", "çarpım", "çarpma", "bölme", "bölüm", "kalan",
            "kesir", "payda", "üçgen", "kare", "dikdörtgen", "çevre", "alan", "birim kare",
            "açı", "simetri", "saat", "dakika", "metre", "santimetre", "kilometre", "litre",
            "kilogram", "gram", "lira", "kuruş", "örün", "basamak", "onluk", "birlik", "yüzlük"
        ),
        "turkce" to listOf(
            "cümle", "kelime", "sözcük", "eş anlam", "zıt anlam", "eş sesli", "noktalama",
            "nokta", "virgül", "soru işareti", "ünlem", "hece", "ünlü harf", "ünsüz",
            "paragraf", "metne göre", "parçada", "atasözü", "deyim", "hikaye", "şiir",
            "dörtlük", "kıta", "yazım yanlışı", "büyük harf", "alfabetik", "özel isim"
        ),
        "fen_bilimleri" to listOf(
            "madde", "katı", "sıvı", "gaz", "güneş", "dünya", "gezegen", "dönme", "dolanma",
            "elektrik", "devre", "ampul", "pil", "ışık", "gölge", "ses kaynağı", "kuvvet",
            "mıknatıs", "duyu organ", "besin", "vitamin", "protein", "karbonhidrat", "solunum",
            "iskelet", "kas", "bitki", "hayvan", "canlı", "cansız", "geri dönüşüm", "kayaç", "fosil"
        ),
        "hayat_bilgisi" to listOf(
            "trafik", "yaya", "kaldırım", "komşu", "aile", "akraba", "kroki", "yön", "pusula",
            "mevsim", "sağlık", "temizlik", "diş", "bayram", "cumhuriyet", "atatürk", "okul kural",
            "acil durum", "112", "itfaiye", "tasarruf", "bilinçli tüketici", "doğal afet", "deprem"
        ),
        "sosyal_bilgiler" to listOf(
            "harita", "ölçek", "tarih", "kültür", "miras", "milli mücadele", "kurtuluş",
            "tüketici", "bütçe", "üretim", "dağıtım", "tüketim", "hak", "sorumluluk",
            "vatandaş", "belediye", "vali", "kaymakam", "coğrafya", "iklim", "yeryüzü şekil",
            "nüfus", "ekonomi", "teknoloji", "icat"
        ),
        "ingilizce" to listOf(
            "what is", "where is", "how many", "how old", "choose the", "complete the",
            "hello", "good morning", "pencil", "classroom", "color", "colour", "number",
            "english", "answer the question", "which one", "is this", "are you"
        )
    )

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

    fun inferCategoryId(text: String, fallbackCategoryId: String): String {
        val lower = text.lowercase(TR_LOCALE)
        var bestCategory: String? = null
        var bestScore = 0
        for ((catId, keywords) in CATEGORY_KEYWORDS) {
            var score = 0
            for (kw in keywords) {
                if (lower.contains(kw)) score++
            }
            if (catId == "matematik" && Regex("\\d+\\s*[+\\-×x÷/=]\\s*\\d+").containsMatchIn(lower)) {
                score += 2
            }
            if (score > bestScore) {
                bestScore = score
                bestCategory = catId
            }
        }
        return if (bestScore >= 1 && bestCategory != null) {
            resolveValidCategoryId(bestCategory, fallbackCategoryId)
        } else {
            StarCategory.findById(fallbackCategoryId).id
        }
    }

    fun detectVisualDiagramReference(prompt: String): Boolean {
        val lower = prompt.lowercase(TR_LOCALE)
        return VISUAL_DIAGRAM_KEYWORDS.any { lower.contains(it) }
    }

    /**
     * Satır içi yan yana yazılmış şıkları ("A) 12   B) 16   C) 20   D) 24") ayrı şıklara böler.
     * En az 1 şık işareti bulunursa (letter -> text) listesi döndürür; yoksa null.
     */
    internal fun splitLineIntoOptions(line: String): List<Pair<Char, String>>? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null

        val matches = INLINE_OPTION_MARKER_REGEX.findAll(trimmed).toList()
        if (matches.isEmpty()) {
            val single = LINE_START_OPTION_REGEX.matchEntire(trimmed) ?: return null
            val letter = (single.groupValues[1].ifEmpty { single.groupValues[2] }).uppercase().firstOrNull()
                ?: return null
            val text = single.groupValues[3].trim()
            return listOf(letter to text)
        }

        // İlk şıktan önce anlamlı bir soru metni varsa bu satır şık satırı değildir (yalnızca başlangıç şıkkıysa böl)
        val firstMatch = matches.first()
        if (firstMatch.range.first > 0) {
            // Eğer satırın sonuna doğru en az 2 ardışık şık (örn. A) ... B) ...) yoksa normal metin say
            val lettersFound = matches.mapNotNull { m ->
                (m.groupValues[1].ifEmpty { m.groupValues[2] }).uppercase().firstOrNull()
            }
            val looksLikeInlineOptions = lettersFound.size >= 2 && lettersFound.first() == 'A'
            if (!looksLikeInlineOptions) return null
        }

        val parsed = mutableListOf<Pair<Char, String>>()
        for (idx in matches.indices) {
            val m = matches[idx]
            val letter = (m.groupValues[1].ifEmpty { m.groupValues[2] }).uppercase().firstOrNull() ?: continue
            val contentStart = m.range.last + 1
            val contentEnd = if (idx + 1 < matches.size) matches[idx + 1].range.first else trimmed.length
            val value = trimmed.substring(contentStart, contentEnd).trim()
            parsed.add(letter to value)
        }
        return parsed.takeIf { it.isNotEmpty() }
    }

    /**
     * Cihaz içi ML Kit OCR çıktısındaki ham satırlardan Türkçe test sorularını ve şıkları ayrıştırır.
     */
    fun parseOcrTextToQuestions(
        rawText: String,
        fallbackCategoryId: String = "matematik",
        singleQuestionHint: Boolean = false
    ): List<ScannedQuizQuestionDraft> {
        val rawLines = rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
            .map { it.trim().replace(Regex("[\\t ]+"), " ") }
            .filter { it.isNotBlank() }

        if (rawLines.isEmpty()) return emptyList()

        // Başta/sonda tek başına duran sayfa numaralarını temizle
        val cleanedLines = rawLines.filterIndexed { index, line ->
            val isEdge = index == 0 || index == rawLines.lastIndex
            !(isEdge && LONE_PAGE_NUMBER_REGEX.matches(line))
        }
        if (cleanedLines.isEmpty()) return emptyList()

        data class MutableQuestionBlock(
            var questionNumber: Int? = null,
            val promptLines: MutableList<String> = mutableListOf(),
            val options: MutableList<Pair<Char, StringBuilder>> = mutableListOf()
        ) {
            fun hasContent(): Boolean = promptLines.isNotEmpty() || options.isNotEmpty()
        }

        val blocks = mutableListOf<MutableQuestionBlock>()
        var current = MutableQuestionBlock()

        fun flushCurrent() {
            if (current.hasContent()) {
                blocks.add(current)
                current = MutableQuestionBlock()
            }
        }

        for (line in cleanedLines) {
            // 1. Önce satırın başında/içinde şık var mı kontrol et
            val inlineOptions = splitLineIntoOptions(line)
            if (inlineOptions != null) {
                val firstMatchIdx = INLINE_OPTION_MARKER_REGEX.find(line)?.range?.first ?: 0
                if (firstMatchIdx > 0) {
                    val prefixText = line.substring(0, firstMatchIdx).trim()
                    if (prefixText.isNotBlank()) {
                        if (current.options.isNotEmpty()) {
                            flushCurrent()
                        }
                        val qMatch = QUESTION_NUMBER_REGEX.matchEntire(prefixText)
                        if (qMatch != null) {
                            current.questionNumber = qMatch.groupValues[1].toIntOrNull()
                            current.promptLines.add(qMatch.groupValues[2].trim())
                        } else {
                            current.promptLines.add(prefixText)
                        }
                    }
                }

                // Eğer önceki soruda zaten A ve B şıkkı toplandıysa ve tekrar A şıkkı geldiyse yeni soru başlar
                val firstLetter = inlineOptions.first().first
                if (firstLetter == 'A' && current.options.size >= 2 && !singleQuestionHint) {
                    flushCurrent()
                }

                for ((letter, optText) in inlineOptions) {
                    val existingIdx = current.options.indexOfFirst { it.first == letter }
                    if (existingIdx >= 0 && current.options.size >= 2 && letter == 'A' && !singleQuestionHint) {
                        flushCurrent()
                        current.options.add(letter to StringBuilder(optText))
                    } else if (existingIdx >= 0) {
                        if (optText.isNotBlank()) {
                            if (current.options[existingIdx].second.isNotEmpty()) {
                                current.options[existingIdx].second.append(' ')
                            }
                            current.options[existingIdx].second.append(optText)
                        }
                    } else {
                        current.options.add(letter to StringBuilder(optText))
                    }
                }
                continue
            }

            // 2. Yeni soru numarası kontrolü ("1. ...", "2) ...", "Soru 3: ...")
            val qMatch = QUESTION_NUMBER_REGEX.matchEntire(line)
            if (qMatch != null) {
                val parsedNum = qMatch.groupValues[1].toIntOrNull()
                val restText = qMatch.groupValues[2].trim()
                val looksLikeDecimalOrDate = restText.firstOrNull()?.isDigit() == true &&
                    line.trim().matches(Regex("^\\d{1,2}\\.\\d+.*"))
                val looksLikeOrdinalInSentence = current.options.isEmpty() &&
                    current.promptLines.isNotEmpty() &&
                    parsedNum != null &&
                    (current.questionNumber == null || parsedNum != current.questionNumber!! + 1) &&
                    !current.promptLines.last().trimEnd().let { it.endsWith("?") || it.endsWith(".") || it.endsWith(":") }

                val shouldStartNewBlock = !looksLikeDecimalOrDate && !looksLikeOrdinalInSentence && (
                    !current.hasContent() ||
                        current.options.isNotEmpty() ||
                        (!singleQuestionHint && parsedNum != null && current.questionNumber != null && parsedNum == current.questionNumber!! + 1)
                    )

                if (shouldStartNewBlock) {
                    if (current.hasContent() && !singleQuestionHint) {
                        flushCurrent()
                    }
                    if (current.questionNumber == null) {
                        current.questionNumber = parsedNum
                    }
                    if (restText.isNotBlank()) {
                        current.promptLines.add(restText)
                    }
                    continue
                }
            }

            // 3. Şıklar zaten başladıysa: uzun şık devam satırı mı yoksa yeni soru mu?
            if (current.options.isNotEmpty()) {
                val isLikelyNewQuestionStart = !singleQuestionHint &&
                    current.options.size >= 3 &&
                    line.length >= 18 &&
                    (line.endsWith("?") || line.first().isUpperCase())
                if (isLikelyNewQuestionStart) {
                    flushCurrent()
                    current.promptLines.add(line)
                } else {
                    val lastOpt = current.options.last().second
                    if (lastOpt.isNotEmpty()) lastOpt.append(' ')
                    lastOpt.append(line)
                }
            } else {
                current.promptLines.add(line)
            }
        }
        flushCurrent()

        val result = mutableListOf<ScannedQuizQuestionDraft>()
        val limitedBlocks = if (singleQuestionHint) {
            blocks.take(MAX_EXTRACTED_QUESTIONS)
        } else {
            blocks.take(MAX_EXTRACTED_QUESTIONS)
        }

        for ((index, block) in limitedBlocks.withIndex()) {
            val prompt = block.promptLines
                .joinToString(" ")
                .replace(Regex("\\s+"), " ")
                .trim()

            val cleanedOptions = block.options
                .map { cleanOptionText(it.second.toString()) }
                .filter { it.isNotBlank() }
                .take(4)

            if (prompt.isBlank() && cleanedOptions.isEmpty()) continue

            val isTrueFalse = isTrueFalseQuestion(prompt, cleanedOptions)
            val questionType = when {
                isTrueFalse -> DailyQuestionType.TRUE_FALSE
                cleanedOptions.size >= 2 -> DailyQuestionType.MULTIPLE_CHOICE
                else -> DailyQuestionType.SHORT_ANSWER
            }

            val finalOptions = when (questionType) {
                DailyQuestionType.TRUE_FALSE -> listOf("Doğru", "Yanlış")
                DailyQuestionType.SHORT_ANSWER -> emptyList()
                DailyQuestionType.MULTIPLE_CHOICE -> cleanedOptions
            }

            val fullTextForCategory = "$prompt ${finalOptions.joinToString(" ")}"
            val suggestedCategory = inferCategoryId(fullTextForCategory, fallbackCategoryId)
            val hasDiagram = detectVisualDiagramReference(prompt)

            result.add(
                ScannedQuizQuestionDraft(
                    tempId = "scan_${index}_${UUID.randomUUID().toString().take(6)}",
                    type = questionType,
                    prompt = prompt.ifBlank { "Fotoğraftan okunan ${index + 1}. soru" },
                    options = finalOptions,
                    correctOptionIndex = null,
                    correctTextAnswer = "",
                    suggestedCategoryId = suggestedCategory,
                    explanation = "",
                    hasVisualDiagram = hasDiagram
                )
            )
        }

        return result
    }

    private fun isTrueFalseQuestion(prompt: String, options: List<String>): Boolean {
        if (options.size == 2) {
            val normalized = options.map { it.lowercase(TR_LOCALE).trim() }.toSet()
            if (normalized == setOf("doğru", "yanlış") || normalized == setOf("d", "y")) {
                return true
            }
        }
        if (options.isEmpty()) {
            val lowerPrompt = prompt.lowercase(TR_LOCALE)
            if (lowerPrompt.contains("(d/y)") || lowerPrompt.contains("doğru / yanlış") || lowerPrompt.contains("doğru-yanlış")) {
                return true
            }
        }
        return false
    }

    /**
     * Yapılandırılmış JSON soru listesini ScannedQuizQuestionDraft listesine dönüştürür.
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

    private fun readExifRotationDegrees(context: Context, uri: Uri): Int {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        } catch (_: Exception) {
            0
        }
    }

    private fun rotateBitmapIfNeeded(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Exception) {
            bitmap
        }
    }

    fun decodeBitmapFromUriForVision(context: Context, uri: Uri, maxEdge: Int = MAX_VISION_EDGE_PX): Bitmap? {
        return try {
            val rotationDegrees = readExifRotationDegrees(context, uri)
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
            val scaled = scaleBitmapForVision(raw, maxEdge)
            rotateBitmapIfNeeded(scaled, rotationDegrees)
        } catch (e: Exception) {
            Log.e("DailyQuizOcrScanner", "Görsel taranmak üzere okunamadı: ${e.message}", e)
            null
        }
    }

    /**
     * ML Kit Text çıktısındaki satırları görsel koordinatlarına göre yukarıdan aşağıya,
     * aynı yatay satırdaki yan yana şıkları ise soldan sağa doğru sıraya dizer.
     */
    fun extractSpaciallyOrderedText(visionText: Text): String {
        val lines = visionText.textBlocks.flatMap { it.lines }
        if (lines.isEmpty()) return visionText.text

        val linesWithBox = lines.mapNotNull { line ->
            val box = line.boundingBox
            if (box != null && line.text.isNotBlank()) line to box else null
        }
        if (linesWithBox.isEmpty()) return visionText.text

        val heights = linesWithBox.map { it.second.height().coerceAtLeast(1) }.sorted()
        val medianHeight = heights[heights.size / 2].toFloat().coerceAtLeast(12f)
        val sameRowTolerance = medianHeight * 0.58f

        val sortedByTop = linesWithBox.sortedWith(compareBy({ it.second.centerY() }, { it.second.left }))
        val rows = mutableListOf<MutableList<Pair<Text.Line, android.graphics.Rect>>>()

        for (item in sortedByTop) {
            val itemCenterY = item.second.centerY().toFloat()
            val matchingRow = rows.firstOrNull { row ->
                val rowCenterY = row.map { it.second.centerY() }.average().toFloat()
                abs(itemCenterY - rowCenterY) <= sameRowTolerance
            }
            if (matchingRow != null) {
                matchingRow.add(item)
            } else {
                rows.add(mutableListOf(item))
            }
        }

        return rows
            .sortedBy { row -> row.map { it.second.centerY() }.average() }
            .joinToString("\n") { row ->
                val ordered = row.sortedBy { it.second.left }
                val sb = StringBuilder()
                for (i in ordered.indices) {
                    val (line, rect) = ordered[i]
                    if (i > 0) {
                        val prevRight = ordered[i - 1].second.right
                        val horizontalGap = rect.left - prevRight
                        if (horizontalGap > medianHeight * 0.75f) {
                            sb.append("   ")
                        } else {
                            sb.append(' ')
                        }
                    }
                    sb.append(line.text.trim())
                }
                sb.toString().trim()
            }
    }
}

/**
 * Cihaz içi Google ML Kit Metin Tanıma (OCR) ile test/çalışma sayfası fotoğrafından
 * internet veya sunucu doğrulaması gerektirmeden soru metnini ve şıkları okuyan ViewModel.
 */
class DailyQuizScannerViewModel : ViewModel() {

    companion object {
        private const val TAG = "DailyQuizOcrScanner"
    }

    private val textRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val _scanState = MutableStateFlow<QuizScanUiState>(QuizScanUiState.Idle)
    val scanState: StateFlow<QuizScanUiState> = _scanState.asStateFlow()

    private var activeScanJob: Job? = null

    fun resetState() {
        activeScanJob?.cancel()
        activeScanJob = null
        _scanState.value = QuizScanUiState.Idle
    }

    override fun onCleared() {
        activeScanJob?.cancel()
        try {
            textRecognizer.close()
        } catch (_: Exception) {
        }
        super.onCleared()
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
                _scanState.value = QuizScanUiState.Error(
                    "Seçilen fotoğraf okunamadı. Lütfen net bir test sayfası fotoğrafı seçin."
                )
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

    private suspend fun recognizeTextOnDevice(bitmap: Bitmap): Text =
        suspendCancellableCoroutine { cont ->
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            textRecognizer.process(inputImage)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result)
                }
                .addOnFailureListener { error ->
                    if (cont.isActive) cont.resumeWithException(error)
                }
        }

    private suspend fun analyzeBitmapInternal(
        bitmap: Bitmap,
        defaultCategoryId: String,
        singleQuestionHint: Boolean
    ) {
        try {
            _scanState.value = QuizScanUiState.Scanning("Fotoğraftaki soru ve şıklar okunuyor...")

            val visionText = recognizeTextOnDevice(bitmap)
            val orderedText = withContext(Dispatchers.Default) {
                DailyQuizAiParser.extractSpaciallyOrderedText(visionText)
            }

            if (orderedText.isBlank()) {
                _scanState.value = QuizScanUiState.Error(
                    "Fotoğrafta okunabilir metin bulunamadı. Lütfen sayfayı daha aydınlık ortamda, net ve düz çekerek tekrar deneyin."
                )
                return
            }

            val drafts = withContext(Dispatchers.Default) {
                DailyQuizAiParser.parseOcrTextToQuestions(
                    rawText = orderedText,
                    fallbackCategoryId = defaultCategoryId,
                    singleQuestionHint = singleQuestionHint
                )
            }

            if (drafts.isEmpty()) {
                _scanState.value = QuizScanUiState.Error(
                    "Fotoğraftaki metinden soru ayrıştırılamadı. Lütfen soruyu kadraja daha net alarak tekrar deneyin."
                )
                return
            }

            _scanState.value = QuizScanUiState.Preview(
                drafts = drafts,
                sourceBitmap = bitmap
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cihaz içi soru metni taraması başarısız", e)
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Bilinmeyen hata"
            _scanState.value = QuizScanUiState.Error(
                "Fotoğraf taranırken bir sorun oluştu. Lütfen daha net bir fotoğraf seçerek tekrar deneyin.\n\nTeknik detay: $detail"
            )
        }
    }
}
