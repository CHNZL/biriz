package com.example.util

import android.content.Context

data class TeacherHomeLayoutConfig(
    val orderedIds: List<String>,
    val hiddenIds: Set<String> = emptySet(),
    val compactColumns: Int = 3
)

object TeacherHomeLayoutHelper {
    private const val PREFS_NAME = "biriz_teacher_home_layout_v1"
    private const val KEY_ORDER = "shortcut_order_csv"
    private const val KEY_HIDDEN = "shortcut_hidden_csv"
    private const val KEY_COMPACT_COLUMNS = "shortcut_compact_columns"

    val DEFAULT_SHORTCUT_IDS: List<String> = listOf(
        "seating_plan",
        "groups",
        "lucky_student",
        "duty_rotation",
        "stars",
        "library",
        "daily_quiz",
        "optical_exam",
        "tournaments",
        "gift_event",
        "announcements",
        "parent_messages"
    )

    fun defaultConfig(allKnownIds: List<String> = DEFAULT_SHORTCUT_IDS): TeacherHomeLayoutConfig {
        return TeacherHomeLayoutConfig(
            orderedIds = allKnownIds.distinct(),
            hiddenIds = emptySet(),
            compactColumns = 3
        )
    }

    /**
     * Kayıtlı düzeni bilinen tüm kısayol kimlikleriyle senkronize eder:
     * - Geçersiz / eski ID'leri temizler
     * - Yeni eklenen kısayolları sona ekler
     * - En az 1 kısayolun görünür kalmasını garanti eder
     */
    fun normalizeConfig(
        rawOrder: List<String>,
        rawHidden: Set<String>,
        compactColumns: Int,
        allKnownIds: List<String> = DEFAULT_SHORTCUT_IDS
    ): TeacherHomeLayoutConfig {
        val knownSet = allKnownIds.toSet()
        val cleanedOrder = rawOrder.filter { it in knownSet }.distinct().toMutableList()
        allKnownIds.forEach { id ->
            if (id !in cleanedOrder) {
                cleanedOrder.add(id)
            }
        }
        val cleanedHidden = rawHidden.filter { it in knownSet }.toMutableSet()
        if (cleanedOrder.isNotEmpty() && cleanedHidden.size >= cleanedOrder.size) {
            cleanedHidden.remove(cleanedOrder.first())
        }
        val safeCols = if (compactColumns == 2) 2 else 3
        return TeacherHomeLayoutConfig(
            orderedIds = cleanedOrder,
            hiddenIds = cleanedHidden,
            compactColumns = safeCols
        )
    }

    fun moveItem(order: List<String>, fromId: String, toId: String): List<String> {
        if (fromId == toId) return order
        val fromIdx = order.indexOf(fromId)
        val toIdx = order.indexOf(toId)
        if (fromIdx == -1 || toIdx == -1) return order
        val mutable = order.toMutableList()
        val item = mutable.removeAt(fromIdx)
        mutable.add(toIdx, item)
        return mutable
    }

    fun swapItems(order: List<String>, firstId: String, secondId: String): List<String> {
        if (firstId == secondId) return order
        val firstIdx = order.indexOf(firstId)
        val secondIdx = order.indexOf(secondId)
        if (firstIdx == -1 || secondIdx == -1) return order
        val mutable = order.toMutableList()
        val temp = mutable[firstIdx]
        mutable[firstIdx] = mutable[secondIdx]
        mutable[secondIdx] = temp
        return mutable
    }

    fun shiftVisibleItem(
        config: TeacherHomeLayoutConfig,
        itemId: String,
        delta: Int
    ): TeacherHomeLayoutConfig {
        if (delta == 0) return config
        val visible = config.orderedIds.filter { it !in config.hiddenIds }
        val currentVisibleIdx = visible.indexOf(itemId)
        if (currentVisibleIdx == -1) return config
        val targetVisibleIdx = (currentVisibleIdx + delta).coerceIn(0, visible.lastIndex)
        if (targetVisibleIdx == currentVisibleIdx) return config
        val targetId = visible[targetVisibleIdx]
        return config.copy(orderedIds = moveItem(config.orderedIds, itemId, targetId))
    }

    fun toggleHidden(
        config: TeacherHomeLayoutConfig,
        itemId: String
    ): TeacherHomeLayoutConfig {
        if (itemId !in config.orderedIds) return config
        val mutableHidden = config.hiddenIds.toMutableSet()
        if (itemId in mutableHidden) {
            mutableHidden.remove(itemId)
        } else {
            val visibleCount = config.orderedIds.count { it !in mutableHidden }
            if (visibleCount <= 1) return config
            mutableHidden.add(itemId)
        }
        return config.copy(hiddenIds = mutableHidden)
    }

    fun loadLayoutConfig(
        context: Context,
        allKnownIds: List<String> = DEFAULT_SHORTCUT_IDS
    ): TeacherHomeLayoutConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawOrder = prefs.getString(KEY_ORDER, null)
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()
        val rawHidden = prefs.getString(KEY_HIDDEN, null)
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            ?: emptySet()
        val cols = prefs.getInt(KEY_COMPACT_COLUMNS, 3)
        return normalizeConfig(
            rawOrder = rawOrder,
            rawHidden = rawHidden,
            compactColumns = cols,
            allKnownIds = allKnownIds
        )
    }

    fun saveLayoutConfig(context: Context, config: TeacherHomeLayoutConfig) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_ORDER, config.orderedIds.joinToString(","))
            .putString(KEY_HIDDEN, config.hiddenIds.joinToString(","))
            .putInt(KEY_COMPACT_COLUMNS, if (config.compactColumns == 2) 2 else 3)
            .apply()
    }

    fun resetLayoutConfig(
        context: Context,
        allKnownIds: List<String> = DEFAULT_SHORTCUT_IDS
    ): TeacherHomeLayoutConfig {
        val defaults = defaultConfig(allKnownIds)
        saveLayoutConfig(context, defaults)
        return defaults
    }
}
