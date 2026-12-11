package com.example.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuizOption
import com.example.data.model.DailyQuizQuestion
import com.example.data.model.StarCategory
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Öğretmenin hazırladığı nitelikli Günün Soruları maddelerini ders/kategori ve konu etiketiyle
 * cihazında kalıcı olarak saklamasını, aramasını ve sonraki haftalarda/yıllarda tek dokunuşla
 * yeni soru paketlerine eklemesini sağlayan kişisel soru bankası yöneticisi.
 *
 * Sıfır Firestore okuma/yazma kotası kullanır; tamamen cihaz içinde ve anlık çalışır.
 */
object DailyQuizQuestionBankHelper {

    private const val PREFS_NAME = "biriz_teacher_question_bank_prefs"
    private const val KEY_BANK_ITEMS_JSON = "question_bank_items_v1"
    const val MAX_BANK_ITEMS = 400
    const val EXPORT_SCHEMA_VERSION = 1
    const val MAX_IMPORT_BYTES = 2 * 1024 * 1024 // 2 MB güvenlik sınırı

    data class QuestionBankImportResult(
        val totalParsed: Int,
        val newlyAdded: Int,
        val updatedExisting: Int,
        val mergedList: List<QuestionBankItem>,
        val errorMessage: String? = null
    ) {
        val isSuccess: Boolean get() = errorMessage == null && totalParsed > 0
    }

    data class QuestionBankItem(
        val id: String,
        val categoryId: String,
        val topicTag: String,
        val question: DailyQuizQuestion,
        val createdAt: Long = System.currentTimeMillis(),
        val usageCount: Int = 0
    )

    fun normalizeTopicTag(raw: String): String {
        val cleaned = raw.trim().replace(Regex("\\s+"), " ")
        return cleaned.take(40).ifBlank { "Genel Tekrar" }
    }

    fun suggestedTopicsForCategory(categoryId: String): List<String> {
        return when (StarCategory.findById(categoryId).id) {
            "matematik" -> listOf(
                "Toplama - Çıkarma",
                "Çarpma - Bölme",
                "Problemler",
                "Kesirler",
                "Geometri",
                "Zaman ve Ölçme",
                "Doğal Sayılar"
            )
            "turkce" -> listOf(
                "Okuduğunu Anlama",
                "Yazım Kuralları",
                "Noktalama",
                "Eş ve Zıt Anlam",
                "Dil Bilgisi",
                "Sözcükte Anlam"
            )
            "hayat_bilgisi" -> listOf(
                "Okulda Hayat",
                "Evde Hayat",
                "Sağlıklı Yaşam",
                "Güvenli Hayat",
                "Doğada Hayat",
                "Ülkemizde Hayat"
            )
            "fen_bilimleri" -> listOf(
                "Canlılar Dünyası",
                "Madde ve Özellikleri",
                "Kuvvet ve Hareket",
                "Işık ve Ses",
                "Dünya ve Evren"
            )
            "sosyal_bilgiler" -> listOf(
                "Birey ve Toplum",
                "Kültür ve Miras",
                "İnsanlar ve Çevre",
                "Etkin Vatandaşlık"
            )
            "ingilizce" -> listOf(
                "Kelime Bilgisi",
                "Sayılar ve Renkler",
                "Günlük İfadeler",
                "Okuma Anlama"
            )
            "okuma_aliskanligi" -> listOf(
                "Kitap Anlama",
                "Hikâye Unsurları",
                "Ana Fikir"
            )
            else -> listOf(
                "Genel Tekrar",
                "Haftalık Değerlendirme",
                "Bilmece / Zekâ",
                "Sınıf Etkinliği"
            )
        }
    }

    fun filterItems(
        items: List<QuestionBankItem>,
        categoryIdFilter: String? = null,
        topicFilter: String? = null,
        query: String = ""
    ): List<QuestionBankItem> {
        val trLocale = Locale.forLanguageTag("tr")
        val cleanCat = categoryIdFilter?.trim()?.takeIf { it.isNotBlank() }
        val cleanTopic = topicFilter?.trim()?.takeIf { it.isNotBlank() }
        val cleanQuery = query.trim().lowercase(trLocale)

        return items.filter { item ->
            if (cleanCat != null && StarCategory.findById(item.categoryId).id != StarCategory.findById(cleanCat).id) {
                return@filter false
            }
            if (cleanTopic != null && !item.topicTag.equals(cleanTopic, ignoreCase = true)) {
                return@filter false
            }
            if (cleanQuery.isNotBlank()) {
                val haystack = buildString {
                    append(item.topicTag).append(' ')
                    append(StarCategory.findById(item.categoryId).name).append(' ')
                    append(item.question.prompt).append(' ')
                    append(item.question.explanation).append(' ')
                    append(item.question.correctTextAnswer).append(' ')
                    item.question.options.forEach { append(it.text).append(' ') }
                }.lowercase(trLocale)
                if (!haystack.contains(cleanQuery)) return@filter false
            }
            true
        }.sortedWith(
            compareByDescending<QuestionBankItem> { it.createdAt }
                .thenByDescending { it.usageCount }
        )
    }

    fun collectDistinctTopics(
        items: List<QuestionBankItem>,
        categoryIdFilter: String? = null
    ): List<String> {
        val cleanCat = categoryIdFilter?.trim()?.takeIf { it.isNotBlank() }
        return items
            .asSequence()
            .filter { item ->
                cleanCat == null || StarCategory.findById(item.categoryId).id == StarCategory.findById(cleanCat).id
            }
            .map { it.topicTag.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
            .toList()
    }

    /**
     * Bankadaki soruyu yeni bir soru paketine güvenle eklemek için taze soru/şık kimlikleriyle kopyalar.
     */
    fun toFreshQuizQuestion(item: QuestionBankItem): DailyQuizQuestion {
        val src = item.question
        val newQuestionId = "q_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val optionIdMap = mutableMapOf<String, String>()
        val freshOptions = src.options.mapIndexed { idx, opt ->
            val freshOptId = "opt_${UUID.randomUUID().toString().replace("-", "").take(8)}_$idx"
            optionIdMap[opt.id] = freshOptId
            opt.copy(id = freshOptId)
        }
        val mappedCorrectOptionId = src.correctOptionId?.let { oldId ->
            optionIdMap[oldId] ?: freshOptions.firstOrNull()?.id
        } ?: freshOptions.firstOrNull()?.id

        return src.copy(
            id = newQuestionId,
            categoryId = StarCategory.findById(item.categoryId).id,
            options = freshOptions,
            correctOptionId = if (src.type == DailyQuestionType.SHORT_ANSWER) null else mappedCorrectOptionId
        )
    }

    fun mergeOrUpsertItem(
        existing: List<QuestionBankItem>,
        candidate: QuestionBankItem
    ): List<QuestionBankItem> {
        val normPrompt = candidate.question.prompt.trim().lowercase(Locale.forLanguageTag("tr"))
        val normTopic = normalizeTopicTag(candidate.topicTag)
        val normCat = StarCategory.findById(candidate.categoryId).id
        val sanitizedCandidate = candidate.copy(
            categoryId = normCat,
            topicTag = normTopic,
            question = candidate.question.copy(categoryId = normCat)
        )

        val duplicateIndex = existing.indexOfFirst { item ->
            item.id == sanitizedCandidate.id || (
                normPrompt.isNotBlank() &&
                    item.question.prompt.trim().lowercase(Locale.forLanguageTag("tr")) == normPrompt &&
                    StarCategory.findById(item.categoryId).id == normCat &&
                    item.topicTag.equals(normTopic, ignoreCase = true)
                )
        }
        val mutable = existing.toMutableList()
        if (duplicateIndex >= 0) {
            val prev = mutable[duplicateIndex]
            mutable[duplicateIndex] = sanitizedCandidate.copy(
                id = prev.id,
                usageCount = prev.usageCount
            )
        } else {
            mutable.add(0, sanitizedCandidate)
        }
        return mutable
            .sortedByDescending { it.createdAt }
            .take(MAX_BANK_ITEMS)
    }

    fun loadBank(context: Context): List<QuestionBankItem> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_BANK_ITEMS_JSON, null)
            ?.trim()
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        return parseBankJson(raw)
    }

    fun saveQuestionToBank(
        context: Context,
        question: DailyQuizQuestion,
        topicTag: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<QuestionBankItem> {
        val existing = loadBank(context)
        val item = QuestionBankItem(
            id = "qb_${UUID.randomUUID().toString().replace("-", "").take(12)}",
            categoryId = StarCategory.findById(question.categoryId).id,
            topicTag = normalizeTopicTag(topicTag),
            question = question,
            createdAt = nowMs,
            usageCount = 0
        )
        val updated = mergeOrUpsertItem(existing, item)
        persistBank(context, updated)
        return updated
    }

    fun deleteFromBank(context: Context, itemId: String): List<QuestionBankItem> {
        val updated = loadBank(context).filterNot { it.id == itemId }
        persistBank(context, updated)
        return updated
    }

    fun incrementUsageCounts(context: Context, itemIds: Collection<String>): List<QuestionBankItem> {
        val targetSet = itemIds.toSet()
        if (targetSet.isEmpty()) return loadBank(context)
        val updated = loadBank(context).map { item ->
            if (item.id in targetSet) item.copy(usageCount = item.usageCount + 1) else item
        }
        persistBank(context, updated)
        return updated
    }

    private fun persistBank(context: Context, items: List<QuestionBankItem>) {
        try {
            val jsonStr = serializeBankJson(items)
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_BANK_ITEMS_JSON, jsonStr)
                .apply()
        } catch (_: Exception) {
        }
    }

    internal fun serializeBankJson(items: List<QuestionBankItem>): String {
        val arr = JSONArray()
        items.take(MAX_BANK_ITEMS).forEach { item ->
            val q = item.question
            val optsArr = JSONArray()
            q.options.forEach { opt ->
                optsArr.put(
                    JSONObject().apply {
                        put("id", opt.id)
                        put("text", opt.text)
                        if (!opt.imageMediaId.isNullOrBlank()) put("imageMediaId", opt.imageMediaId)
                        if (!opt.audioMediaId.isNullOrBlank()) put("audioMediaId", opt.audioMediaId)
                    }
                )
            }
            val qObj = JSONObject().apply {
                put("id", q.id)
                put("type", q.type.name)
                put("prompt", q.prompt)
                if (!q.imageMediaId.isNullOrBlank()) put("imageMediaId", q.imageMediaId)
                if (!q.audioMediaId.isNullOrBlank()) put("audioMediaId", q.audioMediaId)
                put("options", optsArr)
                if (!q.correctOptionId.isNullOrBlank()) put("correctOptionId", q.correctOptionId)
                put("correctTextAnswer", q.correctTextAnswer)
                put("explanation", q.explanation)
                put("categoryId", q.categoryId)
                put("starReward", q.starReward.coerceAtLeast(1))
            }
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("categoryId", item.categoryId)
                    put("topicTag", item.topicTag)
                    put("createdAt", item.createdAt)
                    put("usageCount", item.usageCount)
                    put("question", qObj)
                }
            )
        }
        return arr.toString()
    }

    internal fun parseBankJson(rawJson: String): List<QuestionBankItem> {
        return try {
            val arr = JSONArray(rawJson)
            val result = mutableListOf<QuestionBankItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val qObj = obj.optJSONObject("question") ?: continue
                val optsArr = qObj.optJSONArray("options")
                val options = mutableListOf<DailyQuizOption>()
                if (optsArr != null) {
                    for (j in 0 until optsArr.length()) {
                        val o = optsArr.optJSONObject(j) ?: continue
                        val oId = o.optString("id", "").trim()
                        if (oId.isBlank()) continue
                        options.add(
                            DailyQuizOption(
                                id = oId,
                                text = o.optString("text", ""),
                                imageMediaId = o.optString("imageMediaId", "").takeIf { it.isNotBlank() },
                                audioMediaId = o.optString("audioMediaId", "").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
                val qType = try {
                    DailyQuestionType.valueOf(qObj.optString("type", DailyQuestionType.MULTIPLE_CHOICE.name))
                } catch (_: Exception) {
                    DailyQuestionType.MULTIPLE_CHOICE
                }
                val catId = StarCategory.findById(
                    obj.optString("categoryId", qObj.optString("categoryId", "matematik"))
                ).id
                val question = DailyQuizQuestion(
                    id = qObj.optString("id", "").ifBlank { "q_${i}" },
                    type = qType,
                    prompt = qObj.optString("prompt", ""),
                    imageMediaId = qObj.optString("imageMediaId", "").takeIf { it.isNotBlank() },
                    audioMediaId = qObj.optString("audioMediaId", "").takeIf { it.isNotBlank() },
                    options = options,
                    correctOptionId = qObj.optString("correctOptionId", "").takeIf { it.isNotBlank() },
                    correctTextAnswer = qObj.optString("correctTextAnswer", ""),
                    explanation = qObj.optString("explanation", ""),
                    categoryId = catId,
                    starReward = qObj.optInt("starReward", 1).coerceAtLeast(1)
                )
                val itemId = obj.optString("id", "").ifBlank { "qb_$i" }
                result.add(
                    QuestionBankItem(
                        id = itemId,
                        categoryId = catId,
                        topicTag = normalizeTopicTag(obj.optString("topicTag", "")),
                        question = question,
                        createdAt = obj.optLong("createdAt", 0L),
                        usageCount = obj.optInt("usageCount", 0).coerceAtLeast(0)
                    )
                )
            }
            result.sortedByDescending { it.createdAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Saf Kotlin toplu içe aktarma birleştiricisi (JVM birim testleriyle doğrudan doğrulanabilir).
     * Mevcut soruları silmez; aynı soru+ders+konu varsa günceller, yenilerini başa ekler.
     */
    fun mergeImportedItems(
        existing: List<QuestionBankItem>,
        imported: List<QuestionBankItem>
    ): QuestionBankImportResult {
        val validImported = imported.filter { it.question.prompt.trim().isNotBlank() }
        if (validImported.isEmpty()) {
            return QuestionBankImportResult(
                totalParsed = 0,
                newlyAdded = 0,
                updatedExisting = 0,
                mergedList = existing,
                errorMessage = "Dosyada geçerli soru bulunamadı."
            )
        }
        var current = existing
        var newlyAdded = 0
        var updatedExisting = 0
        validImported.forEach { rawItem ->
            val sanitizedPrompt = rawItem.question.prompt.trim().take(1_200)
            val sanitizedExplanation = rawItem.question.explanation.trim().take(800)
            val sanitizedCorrectText = rawItem.question.correctTextAnswer.trim().take(300)
            val sanitizedOptions = rawItem.question.options.take(6).map { opt ->
                opt.copy(text = opt.text.trim().take(400))
            }
            val cleanItem = rawItem.copy(
                categoryId = StarCategory.findById(rawItem.categoryId).id,
                topicTag = normalizeTopicTag(rawItem.topicTag),
                question = rawItem.question.copy(
                    prompt = sanitizedPrompt,
                    explanation = sanitizedExplanation,
                    correctTextAnswer = sanitizedCorrectText,
                    options = sanitizedOptions,
                    categoryId = StarCategory.findById(rawItem.categoryId).id,
                    starReward = rawItem.question.starReward.coerceIn(1, 10)
                )
            )
            val sizeBefore = current.size
            val normPrompt = sanitizedPrompt.lowercase(Locale.forLanguageTag("tr"))
            val hadMatch = current.any { item ->
                item.id == cleanItem.id || (
                    item.question.prompt.trim().lowercase(Locale.forLanguageTag("tr")) == normPrompt &&
                        StarCategory.findById(item.categoryId).id == cleanItem.categoryId &&
                        item.topicTag.equals(cleanItem.topicTag, ignoreCase = true)
                    )
            }
            current = mergeOrUpsertItem(current, cleanItem)
            if (hadMatch) {
                updatedExisting++
            } else if (current.size >= sizeBefore) {
                newlyAdded++
            }
        }
        return QuestionBankImportResult(
            totalParsed = validImported.size,
            newlyAdded = newlyAdded,
            updatedExisting = updatedExisting,
            mergedList = current,
            errorMessage = null
        )
    }

    /**
     * Telefon değiştirme veya zümre paylaşımı için taşınabilir JSON yedek zarfı üretir.
     */
    fun buildExportEnvelopeJson(
        items: List<QuestionBankItem>,
        teacherLabel: String = "",
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val itemsArray = JSONArray(serializeBankJson(items))
        val envelope = JSONObject().apply {
            put("app", "Biriz")
            put("type", "question_bank_backup")
            put("schemaVersion", EXPORT_SCHEMA_VERSION)
            put("exportedAt", nowMs)
            if (teacherLabel.isNotBlank()) put("exportedBy", teacherLabel.trim().take(80))
            put("questionCount", itemsArray.length())
            put("items", itemsArray)
        }
        return envelope.toString(2)
    }

    /**
     * Hem Biriz yedek zarfı ({ "items": [...] }) hem de düz dizi ([...]) JSON formatlarını güvenle ayrıştırır.
     */
    fun parseAndMergeImportedJson(
        existing: List<QuestionBankItem>,
        rawJson: String
    ): QuestionBankImportResult {
        val trimmed = rawJson.trim()
        if (trimmed.isBlank()) {
            return QuestionBankImportResult(0, 0, 0, existing, "Seçilen dosya boş görünüyor.")
        }
        if (trimmed.toByteArray(Charsets.UTF_8).size > MAX_IMPORT_BYTES) {
            return QuestionBankImportResult(0, 0, 0, existing, "Dosya boyutu 2 MB sınırını aşıyor.")
        }
        val itemsJsonStr = try {
            when {
                trimmed.startsWith("{") -> {
                    val obj = JSONObject(trimmed)
                    val arr = obj.optJSONArray("items")
                        ?: return QuestionBankImportResult(
                            0, 0, 0, existing,
                            "Geçerli bir Biriz Soru Bankası yedek dosyası değil."
                        )
                    arr.toString()
                }
                trimmed.startsWith("[") -> trimmed
                else -> return QuestionBankImportResult(
                    0, 0, 0, existing,
                    "Dosya JSON biçiminde değil. Lütfen .json uzantılı bir yedek seçin."
                )
            }
        } catch (_: Exception) {
            return QuestionBankImportResult(0, 0, 0, existing, "JSON dosyası okunamadı veya bozuk.")
        }

        val parsed = parseBankJson(itemsJsonStr)
        return mergeImportedItems(existing, parsed)
    }

    data class ExcelBankExportResult(
        val shareUri: Uri,
        val fileName: String,
        val savedToDownloads: Boolean,
        val questionCount: Int
    )

    /**
     * Kişisel Soru Bankasını Günün Soruları Excel şablonuyla birebir uyumlu .xlsx dosyasına aktarır.
     * Android 10+ cihazlarda İndirilenler/BIRIZ klasörüne de kaydeder ve paylaşılabilir FileProvider URI döndürür.
     */
    fun exportBankToExcel(
        context: Context,
        items: List<QuestionBankItem>
    ): Result<ExcelBankExportResult> {
        if (items.isEmpty()) {
            return Result.failure(IllegalStateException("Dışa aktarılacak kayıtlı soru bulunmuyor."))
        }
        return try {
            val bytes = DailyQuizExcelHelper.writeQuestionBankXlsxBytes(items)
            val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.ROOT).format(Date())
            val fileName = "Biriz_Soru_Bankasi_$dateStamp.xlsx"

            var savedToDownloads = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, DailyQuizExcelHelper.XLSX_MIME)
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/BIRIZ")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val downloadUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    if (downloadUri != null) {
                        resolver.openOutputStream(downloadUri)?.use { out ->
                            out.write(bytes)
                            out.flush()
                        }
                        values.clear()
                        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                        resolver.update(downloadUri, values, null, null)
                        savedToDownloads = true
                    }
                }
            }

            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, fileName)
            outFile.writeBytes(bytes)
            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            Result.success(
                ExcelBankExportResult(
                    shareUri = shareUri,
                    fileName = fileName,
                    savedToDownloads = savedToDownloads,
                    questionCount = items.size
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Saf Kotlin Excel (.xlsx) veya CSV baytlarını ayrıştırıp mevcut soru bankasıyla birleştirir.
     * Günün Soruları 10 sütunlu şablonu ve Soru Bankası 11 sütunlu şablonu ile birebir uyumludur.
     */
    fun importFromExcelOrCsvBytes(
        existing: List<QuestionBankItem>,
        bytes: ByteArray,
        defaultCategoryId: String = "matematik",
        defaultStarReward: Int = 1,
        nowMs: Long = System.currentTimeMillis()
    ): QuestionBankImportResult {
        if (bytes.isEmpty()) {
            return QuestionBankImportResult(0, 0, 0, existing, "Seçilen dosya boş görünüyor.")
        }
        if (bytes.size > MAX_IMPORT_BYTES * 2) {
            return QuestionBankImportResult(0, 0, 0, existing, "Dosya boyutu 4 MB sınırını aşıyor.")
        }
        // Eski ikili .xls (OLE2) uyarısı
        if (bytes.size >= 4 &&
            bytes[0] == 0xD0.toByte() &&
            bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() &&
            bytes[3] == 0xE0.toByte()
        ) {
            return QuestionBankImportResult(
                0, 0, 0, existing,
                "Eski .xls biçimi desteklenmiyor. Lütfen dosyayı Excel'de '.xlsx' olarak kaydedip yükleyin."
            )
        }

        val isZip = bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        val rawRows = try {
            if (isZip) DailyQuizExcelHelper.parseXlsxBytes(bytes)
            else DailyQuizExcelHelper.parseCsvBytes(bytes)
        } catch (_: Exception) {
            return QuestionBankImportResult(0, 0, 0, existing, "Excel / CSV dosyası okunamadı veya bozuk.")
        }

        val parsed = DailyQuizExcelHelper.parseSpreadsheetRows(
            rows = rawRows,
            defaultCategoryId = defaultCategoryId,
            defaultStarReward = defaultStarReward
        )
        if (parsed.items.isEmpty()) {
            val detail = parsed.skippedRows.take(2).joinToString(" ")
            val err = if (detail.isNotBlank()) {
                "Geçerli soru bulunamadı. $detail"
            } else {
                "Dosyada içe aktarılacak soru satırı bulunamadı. Lütfen Günün Soruları Excel şablonunu kullandığınızdan emin olun."
            }
            return QuestionBankImportResult(0, 0, 0, existing, err)
        }

        val importedItems = parsed.items.mapIndexed { idx, item ->
            val q = item.question
            QuestionBankItem(
                id = "qb_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                categoryId = StarCategory.findById(q.categoryId).id,
                topicTag = normalizeTopicTag(item.topicTag),
                question = q,
                createdAt = nowMs + idx,
                usageCount = 0
            )
        }
        return mergeImportedItems(existing, importedItems)
    }

    /**
     * Kişisel Soru Bankasını depolama izni gerektirmeden FileProvider üzerinden paylaşılabilir JSON dosyasına yazar.
     */
    fun exportBankToShareableFile(
        context: Context,
        items: List<QuestionBankItem>,
        teacherLabel: String = ""
    ): Result<Pair<Uri, String>> {
        if (items.isEmpty()) {
            return Result.failure(IllegalStateException("Dışa aktarılacak kayıtlı soru bulunmuyor."))
        }
        return try {
            val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.ROOT).format(Date())
            val fileName = "Biriz_Soru_Bankasi_$dateStamp.json"
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(exportDir, fileName)
            val content = buildExportEnvelopeJson(items, teacherLabel)
            outFile.writeText(content, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            Result.success(uri to fileName)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Android belge seçicisinden (SAF - sıfır depolama izni) gelen Excel (.xlsx), CSV veya eski JSON yedeğini
     * otomatik tanır, doğrular ve mevcut soru bankasını silmeden birleştirir.
     */
    fun importBankFromUri(context: Context, uri: Uri): QuestionBankImportResult {
        val existing = loadBank(context)
        val maxBytes = MAX_IMPORT_BYTES * 2 // 4 MB
        val bytes = try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        return QuestionBankImportResult(0, 0, 0, existing, "Dosya boyutu 4 MB sınırını aşıyor.")
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray()
            } ?: return QuestionBankImportResult(0, 0, 0, existing, "Seçilen dosya açılamadı.")
        } catch (e: Exception) {
            return QuestionBankImportResult(0, 0, 0, existing, "Dosya okunamadı: ${e.message ?: "Bilinmeyen hata"}")
        }

        val isZip = bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        val result = if (isZip) {
            importFromExcelOrCsvBytes(existing, bytes)
        } else {
            val asText = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF").trim()
            if (asText.startsWith("{") || asText.startsWith("[")) {
                parseAndMergeImportedJson(existing, asText)
            } else {
                importFromExcelOrCsvBytes(existing, bytes)
            }
        }

        if (result.isSuccess) {
            persistBank(context, result.mergedList)
        }
        return result
    }
}
