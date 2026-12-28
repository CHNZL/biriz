package com.example.util

import android.content.Context
import com.example.data.model.Student
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Akıllı Tahta "Sınıf Nöbetçisi & Görevli Rotasyonu" motoru.
 *
 * - Haftalık adil rotasyon uygular: aynı öğrenci üst üste iki hafta görevlendirilmez ve
 *   aynı hafta içinde birden fazla görev almaz; dönem boyu tüm öğrencilere eşit sıra verilir.
 * - Tamamen cihaz içinde saklanır (sıfır ek Firestore okuma/yazma kotası); yalnızca Akıllı Tahta
 *   bağlıysa mevcut tahta oturumu üzerinden ana ekrandaki mini görevli şeridine yansıtılır.
 */
object ClassroomDutyRotationHelper {

    private const val PREFS_NAME = "biriz_duty_rotation_prefs"
    private const val KEY_STATE_PREFIX = "duty_state_v1_"

    data class DutyRole(
        val id: String,
        val title: String,
        val emoji: String,
        val enabled: Boolean = true
    )

    data class DutyAssignment(
        val roleId: String,
        val roleTitle: String,
        val roleEmoji: String,
        val studentId: String,
        val studentName: String,
        val studentNumber: String
    )

    data class DutyRotationState(
        val weekKey: String = "",
        val weekLabel: String = "",
        val roles: List<DutyRole> = defaultRoles(),
        val assignments: List<DutyAssignment> = emptyList(),
        val previousWeekStudentIds: Set<String> = emptySet(),
        val assignmentCounts: Map<String, Int> = emptyMap(),
        val showOnSmartBoard: Boolean = true,
        val updatedAt: Long = 0L
    )

    fun defaultRoles(): List<DutyRole> = listOf(
        DutyRole(id = "tahta", title = "Tahta Nöbetçisi", emoji = "📋", enabled = true),
        DutyRole(id = "kitaplik", title = "Kitaplık Sorumlusu", emoji = "📚", enabled = true),
        DutyRole(id = "cicek", title = "Çiçek & Doğa Görevlisi", emoji = "🌱", enabled = true),
        DutyRole(id = "duzen", title = "Düzen & Temizlik", emoji = "✨", enabled = true),
        DutyRole(id = "sira", title = "Sıra Nöbetçisi", emoji = "🪑", enabled = false),
        DutyRole(id = "teknoloji", title = "Teknoloji Yardımcısı", emoji = "💻", enabled = false)
    )

    fun currentWeekKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance(Locale.forLanguageTag("tr")).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = nowMs
        }
        val weekYear = if (cal.isWeekDateSupported) cal.weekYear else cal.get(Calendar.YEAR)
        val weekOfYear = cal.get(Calendar.WEEK_OF_YEAR)
        return String.format(Locale.ROOT, "%04d-W%02d", weekYear, weekOfYear)
    }

    fun formatWeekLabel(nowMs: Long = System.currentTimeMillis()): String {
        val tr = Locale.forLanguageTag("tr")
        val cal = Calendar.getInstance(tr).apply {
            firstDayOfWeek = Calendar.MONDAY
            timeInMillis = nowMs
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        }
        val mon = cal.time
        cal.add(Calendar.DAY_OF_YEAR, 4)
        val fri = cal.time
        val dayFmt = SimpleDateFormat("d", tr)
        val dayMonthFmt = SimpleDateFormat("d MMM", tr)
        val monMonth = SimpleDateFormat("MMM", tr).format(mon)
        val friMonth = SimpleDateFormat("MMM", tr).format(fri)
        return if (monMonth == friMonth) {
            "${dayFmt.format(mon)}–${dayMonthFmt.format(fri)}"
        } else {
            "${dayMonthFmt.format(mon)} – ${dayMonthFmt.format(fri)}"
        }
    }

    /**
     * Saf Kotlin adil haftalık görevli dağıtım motoru.
     * - Aynı öğrenci üst üste iki hafta seçilmez (mevcut öğrenci sayısı elverdiği sürece).
     * - Aynı hafta içinde bir öğrenci yalnızca 1 görev alır.
     * - Dönem içinde en az görev yapmış öğrenciler öncelik kazanır.
     */
    fun rotateFairly(
        currentState: DutyRotationState,
        students: List<Student>,
        weekKey: String = currentWeekKey(),
        weekLabel: String = formatWeekLabel(),
        nowMs: Long = System.currentTimeMillis()
    ): DutyRotationState {
        val activeRoles = currentState.roles.filter { it.enabled }
        val cleanStudents = students
            .filter { it.id.isNotBlank() && it.fullName.isNotBlank() }
            .distinctBy { it.id }
            .sortedWith(
                compareBy<Student>(
                    { it.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE },
                    { it.fullName.lowercase(Locale.forLanguageTag("tr")) }
                )
            )

        if (activeRoles.isEmpty() || cleanStudents.isEmpty()) {
            return currentState.copy(
                weekKey = weekKey,
                weekLabel = weekLabel,
                assignments = emptyList(),
                updatedAt = nowMs
            )
        }

        val lastAssignedIds = if (currentState.assignments.isNotEmpty()) {
            currentState.assignments.map { it.studentId }.toSet()
        } else {
            currentState.previousWeekStudentIds
        }

        val counts = currentState.assignmentCounts.toMutableMap()
        val chosenThisWeek = LinkedHashSet<String>()
        val newAssignments = mutableListOf<DutyAssignment>()

        activeRoles.forEach { role ->
            // 1. Öncelik: Bu hafta seçilmemiş VE geçen hafta görev almamış, toplam görevi en az olan öğrenci
            val candidatePool = cleanStudents.filterNot { it.id in chosenThisWeek }
                .ifEmpty { cleanStudents }

            val nonRepeatingPool = candidatePool.filterNot { it.id in lastAssignedIds }
            val effectivePool = nonRepeatingPool.ifEmpty { candidatePool }

            val selected = effectivePool.minWithOrNull(
                compareBy<Student>(
                    { counts[it.id] ?: 0 },
                    { it.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE },
                    { it.fullName.lowercase(Locale.forLanguageTag("tr")) }
                )
            ) ?: return@forEach

            chosenThisWeek.add(selected.id)
            counts[selected.id] = (counts[selected.id] ?: 0) + 1
            newAssignments.add(
                DutyAssignment(
                    roleId = role.id,
                    roleTitle = role.title,
                    roleEmoji = role.emoji,
                    studentId = selected.id,
                    studentName = selected.fullName.trim(),
                    studentNumber = selected.studentNumber.trim()
                )
            )
        }

        return currentState.copy(
            weekKey = weekKey,
            weekLabel = weekLabel,
            assignments = newAssignments,
            previousWeekStudentIds = lastAssignedIds,
            assignmentCounts = counts,
            updatedAt = nowMs
        )
    }

    /**
     * Belirli bir görevdeki öğrenciyi manuel olarak değiştirir (örn. öğrenci o gün okula gelmediyse).
     */
    fun replaceStudentForRole(
        state: DutyRotationState,
        roleId: String,
        newStudent: Student,
        nowMs: Long = System.currentTimeMillis()
    ): DutyRotationState {
        val role = state.roles.firstOrNull { it.id == roleId } ?: return state
        val existingIdx = state.assignments.indexOfFirst { it.roleId == roleId }
        val updatedCounts = state.assignmentCounts.toMutableMap()
        if (existingIdx >= 0) {
            val prevId = state.assignments[existingIdx].studentId
            if (prevId != newStudent.id) {
                updatedCounts[prevId] = ((updatedCounts[prevId] ?: 1) - 1).coerceAtLeast(0)
                updatedCounts[newStudent.id] = (updatedCounts[newStudent.id] ?: 0) + 1
            }
        } else {
            updatedCounts[newStudent.id] = (updatedCounts[newStudent.id] ?: 0) + 1
        }
        val replacement = DutyAssignment(
            roleId = role.id,
            roleTitle = role.title,
            roleEmoji = role.emoji,
            studentId = newStudent.id,
            studentName = newStudent.fullName.trim(),
            studentNumber = newStudent.studentNumber.trim()
        )
        val updatedAssignments = if (existingIdx >= 0) {
            state.assignments.toMutableList().apply { this[existingIdx] = replacement }
        } else {
            state.assignments + replacement
        }
        return state.copy(
            assignments = updatedAssignments,
            assignmentCounts = updatedCounts,
            updatedAt = nowMs
        )
    }

    private fun pickFairStudentForSingleRole(
        role: DutyRole,
        students: List<Student>,
        existingAssignments: List<DutyAssignment>,
        previousWeekStudentIds: Set<String>,
        counts: MutableMap<String, Int>
    ): DutyAssignment? {
        val cleanStudents = students
            .filter { it.id.isNotBlank() && it.fullName.isNotBlank() }
            .distinctBy { it.id }
            .sortedWith(
                compareBy<Student>(
                    { it.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE },
                    { it.fullName.lowercase(Locale.forLanguageTag("tr")) }
                )
            )
        if (cleanStudents.isEmpty()) return null

        val chosenThisWeek = existingAssignments.map { it.studentId }.toSet()
        val candidatePool = cleanStudents.filterNot { it.id in chosenThisWeek }
            .ifEmpty { cleanStudents }
        val nonRepeatingPool = candidatePool.filterNot { it.id in previousWeekStudentIds }
        val effectivePool = nonRepeatingPool.ifEmpty { candidatePool }

        val selected = effectivePool.minWithOrNull(
            compareBy<Student>(
                { counts[it.id] ?: 0 },
                { it.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE },
                { it.fullName.lowercase(Locale.forLanguageTag("tr")) }
            )
        ) ?: return null

        counts[selected.id] = (counts[selected.id] ?: 0) + 1
        return DutyAssignment(
            roleId = role.id,
            roleTitle = role.title,
            roleEmoji = role.emoji,
            studentId = selected.id,
            studentName = selected.fullName.trim(),
            studentNumber = selected.studentNumber.trim()
        )
    }

    /**
     * Bir görev tanımını kalıcı olarak siler; diğer görevlilerin mevcut atamalarını bozmaz.
     * En az 1 görev tanımı korunur; silinen görev son aktif görevse kalan ilk görev otomatik aktif edilir.
     */
    fun removeRole(
        state: DutyRotationState,
        roleId: String,
        students: List<Student>,
        nowMs: Long = System.currentTimeMillis()
    ): DutyRotationState {
        if (state.roles.size <= 1 || state.roles.none { it.id == roleId }) return state

        val remainingRoles = state.roles.filterNot { it.id == roleId }.toMutableList()
        val updatedCounts = state.assignmentCounts.toMutableMap()
        val remainingAssignments = mutableListOf<DutyAssignment>()
        state.assignments.forEach { assignment ->
            if (assignment.roleId == roleId) {
                updatedCounts[assignment.studentId] =
                    ((updatedCounts[assignment.studentId] ?: 1) - 1).coerceAtLeast(0)
            } else {
                remainingAssignments.add(assignment)
            }
        }

        if (remainingRoles.none { it.enabled } && remainingRoles.isNotEmpty()) {
            val fallbackRole = remainingRoles[0].copy(enabled = true)
            remainingRoles[0] = fallbackRole
            if (remainingAssignments.none { it.roleId == fallbackRole.id }) {
                pickFairStudentForSingleRole(
                    role = fallbackRole,
                    students = students,
                    existingAssignments = remainingAssignments,
                    previousWeekStudentIds = state.previousWeekStudentIds,
                    counts = updatedCounts
                )?.let { remainingAssignments.add(it) }
            }
        }

        val roleOrder = remainingRoles.mapIndexed { idx, r -> r.id to idx }.toMap()
        val orderedAssignments = remainingAssignments.sortedBy { roleOrder[it.roleId] ?: Int.MAX_VALUE }

        return state.copy(
            roles = remainingRoles,
            assignments = orderedAssignments,
            assignmentCounts = updatedCounts,
            updatedAt = nowMs
        )
    }

    /**
     * Bir görevi aktif/pasif yapar; diğer görevlerdeki öğrencileri karıştırmadan yalnızca ilgili görevi günceller.
     */
    fun toggleRoleEnabled(
        state: DutyRotationState,
        roleId: String,
        students: List<Student>,
        nowMs: Long = System.currentTimeMillis()
    ): DutyRotationState {
        val target = state.roles.firstOrNull { it.id == roleId } ?: return state
        val activeCount = state.roles.count { it.enabled }
        if (target.enabled && activeCount <= 1) return state

        val willEnable = !target.enabled
        val updatedRoles = state.roles.map {
            if (it.id == roleId) it.copy(enabled = willEnable) else it
        }
        val updatedCounts = state.assignmentCounts.toMutableMap()
        val updatedAssignments = state.assignments.toMutableList()

        if (!willEnable) {
            val idx = updatedAssignments.indexOfFirst { it.roleId == roleId }
            if (idx >= 0) {
                val removed = updatedAssignments.removeAt(idx)
                updatedCounts[removed.studentId] =
                    ((updatedCounts[removed.studentId] ?: 1) - 1).coerceAtLeast(0)
            }
        } else if (updatedAssignments.none { it.roleId == roleId }) {
            pickFairStudentForSingleRole(
                role = target.copy(enabled = true),
                students = students,
                existingAssignments = updatedAssignments,
                previousWeekStudentIds = state.previousWeekStudentIds,
                counts = updatedCounts
            )?.let { updatedAssignments.add(it) }
        }

        val roleOrder = updatedRoles.mapIndexed { idx, r -> r.id to idx }.toMap()
        return state.copy(
            roles = updatedRoles,
            assignments = updatedAssignments.sortedBy { roleOrder[it.roleId] ?: Int.MAX_VALUE },
            assignmentCounts = updatedCounts,
            updatedAt = nowMs
        )
    }

    /**
     * Yeni görev tanımı ekler ve mevcut diğer görevlileri değiştirmeden sadece yeni göreve adil atama yapar.
     */
    fun addRole(
        state: DutyRotationState,
        role: DutyRole,
        students: List<Student>,
        nowMs: Long = System.currentTimeMillis()
    ): DutyRotationState {
        val updatedRoles = state.roles + role
        val updatedCounts = state.assignmentCounts.toMutableMap()
        val updatedAssignments = state.assignments.toMutableList()
        if (role.enabled) {
            pickFairStudentForSingleRole(
                role = role,
                students = students,
                existingAssignments = updatedAssignments,
                previousWeekStudentIds = state.previousWeekStudentIds,
                counts = updatedCounts
            )?.let { updatedAssignments.add(it) }
        }
        return state.copy(
            roles = updatedRoles,
            assignments = updatedAssignments,
            assignmentCounts = updatedCounts,
            updatedAt = nowMs
        )
    }

    /**
     * Aktif haftayı kontrol eder; yeni haftaya girildiyse veya henüz dağıtım yapılmadıysa
     * otomatik adil rotasyon uygular ve kaydeder.
     */
    fun loadOrAutoRotateForCurrentWeek(
        context: Context,
        classId: String,
        students: List<Student>,
        nowMs: Long = System.currentTimeMillis()
    ): DutyRotationState {
        val stored = loadState(context, classId)
        val weekKey = currentWeekKey(nowMs)
        val weekLabel = formatWeekLabel(nowMs)
        val validStudentIds = students.map { it.id }.toSet()

        val needsAutoRotate = students.isNotEmpty() && (
            stored.weekKey != weekKey ||
                stored.assignments.isEmpty() ||
                stored.assignments.any { it.studentId !in validStudentIds }
            )

        return if (needsAutoRotate) {
            val rotated = rotateFairly(
                currentState = stored,
                students = students,
                weekKey = weekKey,
                weekLabel = weekLabel,
                nowMs = nowMs
            )
            saveState(context, classId, rotated)
            rotated
        } else if (stored.weekLabel.isBlank()) {
            val fixed = stored.copy(weekLabel = weekLabel)
            saveState(context, classId, fixed)
            fixed
        } else {
            stored
        }
    }

    fun loadState(context: Context, classId: String): DutyRotationState {
        val key = "$KEY_STATE_PREFIX${classId.trim().ifBlank { "default" }}"
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(key, null)
            ?.trim()
            .orEmpty()
        if (raw.isBlank()) return DutyRotationState()
        return parseStateJson(raw)
    }

    fun saveState(context: Context, classId: String, state: DutyRotationState) {
        val key = "$KEY_STATE_PREFIX${classId.trim().ifBlank { "default" }}"
        try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(key, serializeStateJson(state))
                .apply()
        } catch (_: Exception) {
        }
    }

    /**
     * Akıllı Tahta ana ekranı için hafif görevli kartı veri haritası üretir.
     */
    fun buildSmartBoardDutyPayload(
        context: Context,
        classId: String,
        students: List<Student>
    ): Map<String, Any?> {
        val state = loadOrAutoRotateForCurrentWeek(context, classId, students)
        if (!state.showOnSmartBoard || state.assignments.isEmpty()) {
            return mapOf(
                "enabled" to false,
                "weekLabel" to state.weekLabel,
                "assignments" to emptyList<Map<String, Any?>>()
            )
        }
        return mapOf(
            "enabled" to true,
            "weekKey" to state.weekKey,
            "weekLabel" to state.weekLabel,
            "updatedAt" to state.updatedAt,
            "assignments" to state.assignments.map { a ->
                mapOf(
                    "roleId" to a.roleId,
                    "roleTitle" to a.roleTitle,
                    "roleEmoji" to a.roleEmoji,
                    "studentName" to a.studentName,
                    "studentNumber" to a.studentNumber
                )
            }
        )
    }

    internal fun serializeStateJson(state: DutyRotationState): String {
        val rolesArr = JSONArray()
        state.roles.forEach { r ->
            rolesArr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("emoji", r.emoji)
                    put("enabled", r.enabled)
                }
            )
        }
        val assignArr = JSONArray()
        state.assignments.forEach { a ->
            assignArr.put(
                JSONObject().apply {
                    put("roleId", a.roleId)
                    put("roleTitle", a.roleTitle)
                    put("roleEmoji", a.roleEmoji)
                    put("studentId", a.studentId)
                    put("studentName", a.studentName)
                    put("studentNumber", a.studentNumber)
                }
            )
        }
        val prevArr = JSONArray()
        state.previousWeekStudentIds.forEach { prevArr.put(it) }
        val countsObj = JSONObject()
        state.assignmentCounts.forEach { (k, v) -> countsObj.put(k, v) }

        return JSONObject().apply {
            put("weekKey", state.weekKey)
            put("weekLabel", state.weekLabel)
            put("roles", rolesArr)
            put("assignments", assignArr)
            put("previousWeekStudentIds", prevArr)
            put("assignmentCounts", countsObj)
            put("showOnSmartBoard", state.showOnSmartBoard)
            put("updatedAt", state.updatedAt)
        }.toString()
    }

    internal fun parseStateJson(rawJson: String): DutyRotationState {
        return try {
            val obj = JSONObject(rawJson)
            val rolesArr = obj.optJSONArray("roles")
            val roles = mutableListOf<DutyRole>()
            if (rolesArr != null) {
                for (i in 0 until rolesArr.length()) {
                    val r = rolesArr.optJSONObject(i) ?: continue
                    val id = r.optString("id", "").trim()
                    val title = r.optString("title", "").trim()
                    if (id.isBlank() || title.isBlank()) continue
                    roles.add(
                        DutyRole(
                            id = id,
                            title = title,
                            emoji = r.optString("emoji", "🏅").ifBlank { "🏅" },
                            enabled = r.optBoolean("enabled", true)
                        )
                    )
                }
            }
            val assignArr = obj.optJSONArray("assignments")
            val assignments = mutableListOf<DutyAssignment>()
            if (assignArr != null) {
                for (i in 0 until assignArr.length()) {
                    val a = assignArr.optJSONObject(i) ?: continue
                    val sId = a.optString("studentId", "").trim()
                    val rId = a.optString("roleId", "").trim()
                    if (sId.isBlank() || rId.isBlank()) continue
                    assignments.add(
                        DutyAssignment(
                            roleId = rId,
                            roleTitle = a.optString("roleTitle", ""),
                            roleEmoji = a.optString("roleEmoji", "🏅"),
                            studentId = sId,
                            studentName = a.optString("studentName", ""),
                            studentNumber = a.optString("studentNumber", "")
                        )
                    )
                }
            }
            val prevSet = mutableSetOf<String>()
            val prevArr = obj.optJSONArray("previousWeekStudentIds")
            if (prevArr != null) {
                for (i in 0 until prevArr.length()) {
                    val v = prevArr.optString(i, "").trim()
                    if (v.isNotBlank()) prevSet.add(v)
                }
            }
            val counts = mutableMapOf<String, Int>()
            val countsObj = obj.optJSONObject("assignmentCounts")
            if (countsObj != null) {
                val keys = countsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    counts[k] = countsObj.optInt(k, 0).coerceAtLeast(0)
                }
            }
            DutyRotationState(
                weekKey = obj.optString("weekKey", ""),
                weekLabel = obj.optString("weekLabel", ""),
                roles = roles.ifEmpty { defaultRoles() },
                assignments = assignments,
                previousWeekStudentIds = prevSet,
                assignmentCounts = counts,
                showOnSmartBoard = obj.optBoolean("showOnSmartBoard", true),
                updatedAt = obj.optLong("updatedAt", 0L)
            )
        } catch (_: Exception) {
            DutyRotationState()
        }
    }
}
