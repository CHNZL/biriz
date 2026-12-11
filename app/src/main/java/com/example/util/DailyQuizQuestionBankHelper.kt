package com.example.util

import android.content.Context
import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuizOption
import com.example.data.model.DailyQuizQuestion
import com.example.data.model.StarCategory
import org.json.JSONArray
import org.json.JSONObject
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
}
