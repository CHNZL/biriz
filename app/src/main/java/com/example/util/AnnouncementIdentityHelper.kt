package com.example.util

import com.example.data.model.Announcement
import com.example.data.model.AnnouncementPoll
import com.example.data.model.AnnouncementTargetType
import com.example.data.model.PollOption
import com.example.data.model.Student

/**
 * Duyuru anket oylamaları ve okunma/teslim raporlarında:
 * - Öğretmenin her oy ve okuma kaydında velinin HANGİ ÖĞRENCİNİN velisi olduğunu net görmesini,
 * - Ankette oy kullandıktan sonra cevabın kilitlenip değiştirilememesini (tek oy kuralı)
 * deterministik şekilde sağlar.
 */
object AnnouncementIdentityHelper {

    fun formatStudentParentLabel(student: Student, rawParentName: String?): String {
        val cleanNum = student.studentNumber.trim()
        val numPrefix = if (cleanNum.isNotBlank()) "$cleanNum " else ""
        val studentPart = "${numPrefix}${student.fullName.trim()}"
        val cleanParent = rawParentName
            ?.trim()
            ?.takeIf { it.isNotBlank() && !it.equals("Veli", ignoreCase = true) }

        return if (cleanParent != null) {
            if (cleanParent.contains(student.fullName.trim(), ignoreCase = true)) {
                cleanParent
            } else {
                "$studentPart Velisi ($cleanParent)"
            }
        } else {
            "$studentPart Velisi"
        }
    }

    fun formatParentActionLabel(
        activeStudent: Student?,
        linkedStudents: List<Student>,
        rawParentName: String
    ): String {
        val cleanRaw = rawParentName.trim().ifBlank { "Veli" }
        val distinctLinked = (listOfNotNull(activeStudent) + linkedStudents)
            .distinctBy { it.id }

        if (distinctLinked.isEmpty()) {
            return cleanRaw
        }
        if (distinctLinked.size == 1) {
            return formatStudentParentLabel(distinctLinked.first(), cleanRaw)
        }

        val studentSummary = distinctLinked.joinToString(" & ") { s ->
            val num = s.studentNumber.trim()
            if (num.isNotBlank()) "$num ${s.fullName.trim()}" else s.fullName.trim()
        }
        val cleanParent = cleanRaw.takeIf { !it.equals("Veli", ignoreCase = true) }
        return if (cleanParent != null) {
            "$studentSummary Velisi ($cleanParent)"
        } else {
            "$studentSummary Velisi"
        }
    }

    fun formatExpectedRecipientsForAnnouncement(
        targetType: AnnouncementTargetType,
        targetStudentIds: List<String>,
        allStudents: List<Student>
    ): List<String> {
        val targets = if (targetType == AnnouncementTargetType.ALL_CLASS) {
            allStudents
        } else {
            allStudents.filter { it.id in targetStudentIds }
        }
        return targets.map { student ->
            val primaryParentName = student.allLinkedParents.firstOrNull()?.name ?: student.parentName
            formatStudentParentLabel(student, primaryParentName)
        }
    }

    fun resolveDisplayLabelForTeacher(rawLabel: String, students: List<Student>): String {
        val trimmed = rawLabel.trim()
        if (trimmed.isEmpty()) return rawLabel
        if (trimmed.contains("Velisi (", ignoreCase = true)) return trimmed

        val matchedByParentName = students.filter { s ->
            s.parentName?.trim().equals(trimmed, ignoreCase = true) ||
                s.allLinkedParents.any { it.name.trim().equals(trimmed, ignoreCase = true) } ||
                "${s.fullName.trim()} Velisi".equals(trimmed, ignoreCase = true) ||
                "${s.studentNumber.trim()} ${s.fullName.trim()} Velisi".trim().equals(trimmed, ignoreCase = true)
        }
        if (matchedByParentName.size == 1) {
            val s = matchedByParentName.first()
            val effectiveParent = if ("${s.fullName.trim()} Velisi".equals(trimmed, ignoreCase = true)) {
                s.allLinkedParents.firstOrNull()?.name ?: s.parentName
            } else {
                trimmed
            }
            return formatStudentParentLabel(s, effectiveParent)
        }
        if (matchedByParentName.size > 1) {
            val studentsDesc = matchedByParentName.joinToString(" & ") { s ->
                val num = s.studentNumber.trim()
                if (num.isNotBlank()) "$num ${s.fullName.trim()}" else s.fullName.trim()
            }
            return "$studentsDesc Velisi ($trimmed)"
        }
        return trimmed
    }

    fun formatStudentVoteLabel(student: Student?, rawParentName: String): String {
        val cleanRaw = rawParentName.trim().ifBlank { "Veli" }
        return if (student != null) {
            formatStudentParentLabel(student, cleanRaw)
        } else {
            cleanRaw
        }
    }

    fun voterAliasesForParent(
        activeStudent: Student?,
        linkedStudents: List<Student>,
        rawParentName: String
    ): Set<String> {
        val aliases = mutableSetOf<String>()
        val cleanRaw = rawParentName.trim()
        val distinctLinked = linkedStudents.distinctBy { it.id }

        if (activeStudent != null) {
            // Çok çocuklu velide kardeşlerin oyları birbirini kilitlememesi için yalnızca aktif öğrenci kapsamı alınır.
            val allowBareParentAliases = distinctLinked.size <= 1
            if (allowBareParentAliases && cleanRaw.isNotEmpty()) {
                aliases.add(cleanRaw)
            }
            if (allowBareParentAliases) {
                val combinedLabel = formatParentActionLabel(activeStudent, linkedStudents, cleanRaw)
                if (combinedLabel.isNotBlank()) aliases.add(combinedLabel)
            } else {
                val singleLabel = formatStudentVoteLabel(activeStudent, cleanRaw)
                if (singleLabel.isNotBlank()) aliases.add(singleLabel)
            }

            aliases.add(formatStudentParentLabel(activeStudent, cleanRaw))
            aliases.add(formatStudentParentLabel(activeStudent, activeStudent.parentName))
            aliases.add("${activeStudent.fullName.trim()} Velisi")
            val numPrefixed = "${activeStudent.studentNumber.trim()} ${activeStudent.fullName.trim()} Velisi".trim()
            if (numPrefixed.isNotBlank()) aliases.add(numPrefixed)
            if (allowBareParentAliases) {
                activeStudent.parentName?.trim()?.takeIf { it.isNotEmpty() }?.let { aliases.add(it) }
            }
            activeStudent.allLinkedParents.forEach { lp ->
                val lpName = lp.name.trim()
                if (lpName.isNotEmpty()) {
                    if (allowBareParentAliases) aliases.add(lpName)
                    aliases.add(formatStudentParentLabel(activeStudent, lpName))
                }
            }
            return aliases
        }

        if (cleanRaw.isNotEmpty()) {
            aliases.add(cleanRaw)
        }
        val combinedLabel = formatParentActionLabel(null, linkedStudents, cleanRaw)
        if (combinedLabel.isNotBlank()) aliases.add(combinedLabel)
        distinctLinked.forEach { s ->
            aliases.add(formatStudentParentLabel(s, cleanRaw))
            aliases.add(formatStudentParentLabel(s, s.parentName))
            aliases.add("${s.fullName.trim()} Velisi")
            val numPrefixed = "${s.studentNumber.trim()} ${s.fullName.trim()} Velisi".trim()
            if (numPrefixed.isNotBlank()) aliases.add(numPrefixed)
            s.parentName?.trim()?.takeIf { it.isNotEmpty() }?.let { aliases.add(it) }
            s.allLinkedParents.forEach { lp ->
                val lpName = lp.name.trim()
                if (lpName.isNotEmpty()) {
                    aliases.add(lpName)
                    aliases.add(formatStudentParentLabel(s, lpName))
                }
            }
        }
        return aliases
    }

    fun buildVoterAccountKeys(
        userId: String = "",
        userEmail: String = "",
        studentId: String = ""
    ): Set<String> {
        val cleanStudentId = studentId.trim()
        if (cleanStudentId.isNotEmpty()) {
            // Adalet kuralı: Anket oy hakkı veli hesabına/cihazına değil doğrudan öğrenciye bağlıdır.
            return setOf("student:$cleanStudentId")
        }
        val keys = mutableSetOf<String>()
        val cleanUid = userId.trim()
        if (cleanUid.isNotEmpty()) {
            keys.add("uid:$cleanUid")
        }
        val cleanEmail = userEmail.trim().lowercase()
        if (cleanEmail.isNotEmpty() && cleanEmail != "veli@biriz.app") {
            keys.add("email:$cleanEmail")
        }
        return keys
    }

    private fun matchesStudentVotePrefix(rawVoterName: String, student: Student): Boolean {
        val tr = java.util.Locale("tr", "TR")
        val norm = rawVoterName.trim().lowercase(tr)
        if (norm.isEmpty()) return false
        val cleanName = student.fullName.trim().lowercase(tr)
        if (cleanName.isEmpty()) return false
        val cleanNum = student.studentNumber.trim().lowercase(tr)
        if (cleanNum.isNotEmpty()) {
            val prefixWithNum = "$cleanNum $cleanName velisi"
            if (norm == prefixWithNum || norm.startsWith("$prefixWithNum (")) return true
            if (norm.firstOrNull()?.isDigit() == true) return false
        }
        val prefixNameOnly = "$cleanName velisi"
        return norm == prefixNameOnly || norm.startsWith("$prefixNameOnly (")
    }

    fun isOptionVotedByParent(
        option: PollOption,
        voterAliases: Set<String>,
        voterAccountKeys: Set<String> = emptySet(),
        activeStudent: Student? = null
    ): Boolean {
        val normalizedAliases = voterAliases.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        if (option.voterParentNames.any { rawName ->
                val clean = rawName.trim().lowercase()
                clean in normalizedAliases ||
                    (activeStudent != null && matchesStudentVotePrefix(rawName, activeStudent))
            }
        ) {
            return true
        }
        val studentKey = activeStudent?.id?.trim()?.takeIf { it.isNotEmpty() }?.let { "student:$it".lowercase() }
        val normalizedKeys = buildSet {
            voterAccountKeys.forEach { k ->
                val clean = k.trim().lowercase()
                if (clean.isNotEmpty()) add(clean)
            }
            if (studentKey != null) add(studentKey)
        }
        if (normalizedKeys.isNotEmpty() && option.voterIds.isNotEmpty()) {
            if (option.voterIds.any { it.trim().lowercase() in normalizedKeys }) {
                return true
            }
        }
        return false
    }

    fun findVotedOption(
        poll: AnnouncementPoll,
        voterAliases: Set<String>,
        voterAccountKeys: Set<String> = emptySet(),
        activeStudent: Student? = null
    ): PollOption? {
        return poll.options.firstOrNull {
            isOptionVotedByParent(it, voterAliases, voterAccountKeys, activeStudent)
        }
    }

    fun hasVotedInPoll(
        poll: AnnouncementPoll,
        voterAliases: Set<String>,
        voterAccountKeys: Set<String> = emptySet(),
        activeStudent: Student? = null
    ): Boolean {
        return findVotedOption(poll, voterAliases, voterAccountKeys, activeStudent) != null
    }

    /**
     * Tek oy kuralı: Öğrenci için bu ankette daha önce oy verildiyse null döner ve oy değişikliğine/çift oya izin vermez.
     */
    fun applySingleVote(
        poll: AnnouncementPoll,
        optionId: String,
        voterLabel: String,
        voterAliases: Set<String>,
        voterAccountKeys: Set<String> = emptySet(),
        activeStudent: Student? = null
    ): AnnouncementPoll? {
        val allAliases = voterAliases + voterLabel
        if (hasVotedInPoll(poll, allAliases, voterAccountKeys, activeStudent)) {
            return null
        }
        val targetExists = poll.options.any { it.id == optionId }
        if (!targetExists) return null

        val studentKey = activeStudent?.id?.trim()?.takeIf { it.isNotEmpty() }?.let { "student:$it" }
        val cleanKeys = (voterAccountKeys.map { it.trim() }.filter { it.isNotEmpty() } + listOfNotNull(studentKey))
            .distinct()
        val updatedOptions = poll.options.map { opt ->
            if (opt.id == optionId) {
                opt.copy(
                    voterParentNames = opt.voterParentNames + voterLabel,
                    voterIds = (opt.voterIds + cleanKeys).distinct()
                )
            } else {
                opt
            }
        }
        return poll.copy(options = updatedOptions)
    }

    fun findStudentReadTimestamp(student: Student, readReceipts: Map<String, Long>): Long? {
        if (readReceipts.isEmpty()) return null
        val tr = java.util.Locale("tr", "TR")
        val candidateKeys = buildList {
            add(formatStudentParentLabel(student, student.allLinkedParents.firstOrNull()?.name ?: student.parentName))
            add("${student.studentNumber.trim()} ${student.fullName.trim()} Velisi".trim())
            add("${student.fullName.trim()} Velisi")
            student.parentName?.trim()?.takeIf { it.isNotEmpty() }?.let { p ->
                add(p)
                add(formatStudentParentLabel(student, p))
            }
            student.allLinkedParents.forEach { lp ->
                val n = lp.name.trim()
                if (n.isNotEmpty()) {
                    add(n)
                    add(formatStudentParentLabel(student, n))
                }
            }
        }.flatMap { listOf(it.trim().lowercase(), it.trim().lowercase(tr)) }.toSet()

        val fullNameLowerRoot = student.fullName.trim().lowercase()
        val fullNameLowerTr = student.fullName.trim().lowercase(tr)
        var latestMatchTs: Long? = null
        readReceipts.forEach { (key, ts) ->
            val normKeyRoot = key.trim().lowercase()
            val normKeyTr = key.trim().lowercase(tr)
            val isMatch = normKeyRoot in candidateKeys ||
                normKeyTr in candidateKeys ||
                (fullNameLowerRoot.isNotEmpty() && normKeyRoot.contains("$fullNameLowerRoot velisi")) ||
                (fullNameLowerTr.isNotEmpty() && normKeyTr.contains("$fullNameLowerTr velisi")) ||
                (fullNameLowerRoot.isNotEmpty() && normKeyRoot.contains(fullNameLowerRoot) && normKeyRoot.contains("velisi")) ||
                (fullNameLowerTr.isNotEmpty() && normKeyTr.contains(fullNameLowerTr) && normKeyTr.contains("velisi"))
            if (isMatch && (latestMatchTs == null || ts > latestMatchTs!!)) {
                latestMatchTs = ts
            }
        }
        return latestMatchTs
    }

    /**
     * Aynı öğrencinin birden fazla velisi (ör. anne + baba) okuduğunda veya oy verdiğinde
     * öğrenci listesi bellekte olmasa bile ("45 Ali Yılmaz Velisi (Ayşe)" ile
     * "45 Ali Yılmaz Velisi (Mehmet)") aynı öğrenci altında tekilleştirilir (0 Firestore okuması).
     */
    private fun extractCanonicalStudentKeysFromLabel(rawLabel: String): List<String> {
        val tr = java.util.Locale("tr", "TR")
        val norm = rawLabel.trim().lowercase(tr)
        if (norm.isEmpty()) return emptyList()
        val parenMarker = " velisi ("
        val base = when {
            norm.contains(parenMarker) -> norm.substringBefore(parenMarker).trim() + " velisi"
            else -> norm
        }
        if (base.endsWith(" velisi")) {
            val studentPrefix = base.removeSuffix(" velisi").trim()
            if (studentPrefix.contains(" & ")) {
                val parts = studentPrefix.split(" & ").map { it.trim() }.filter { it.isNotEmpty() }
                if (parts.isNotEmpty()) {
                    return parts.map { "$it velisi" }
                }
            }
        }
        return listOf(base)
    }

    fun countDistinctReadersWithoutRoster(readReceipts: Map<String, Long>): Int {
        if (readReceipts.isEmpty()) return 0
        val distinctKeys = HashSet<String>(readReceipts.size)
        readReceipts.keys.forEach { label ->
            distinctKeys.addAll(extractCanonicalStudentKeysFromLabel(label))
        }
        return distinctKeys.size
    }

    private fun countDistinctPollVotersWithoutRoster(poll: AnnouncementPoll): Int {
        val allNames = poll.options.flatMap { it.voterParentNames }.filter { it.isNotBlank() }
        if (allNames.isNotEmpty()) {
            val distinctKeys = HashSet<String>(allNames.size)
            allNames.forEach { label ->
                distinctKeys.addAll(extractCanonicalStudentKeysFromLabel(label))
            }
            return distinctKeys.size
        }
        val allIds = poll.options.flatMap { it.voterIds }.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        return if (allIds.isNotEmpty()) allIds.toSet().size else poll.totalVotes
    }

    fun buildReadReportRows(
        announcement: Announcement,
        students: List<Student>
    ): List<Triple<String, Boolean, Long?>> {
        val comparator = compareByDescending<Triple<String, Boolean, Long?>> { it.second }
            .thenByDescending { it.third ?: Long.MIN_VALUE }
            .thenBy { it.first.lowercase() }

        val targetStudents = if (announcement.targetType == AnnouncementTargetType.ALL_CLASS) {
            students
        } else {
            students.filter { it.id in announcement.targetStudentIds }
        }
        return if (targetStudents.isNotEmpty()) {
            val studentRows = targetStudents.map { student ->
                val primaryParent = student.allLinkedParents.firstOrNull()?.name ?: student.parentName
                val formattedLabel = formatStudentParentLabel(student, primaryParent)
                val ts = findStudentReadTimestamp(student, announcement.readReceipts)
                Triple(formattedLabel, ts != null, ts)
            }
            val matchedStudentsSet = targetStudents.filter {
                findStudentReadTimestamp(it, announcement.readReceipts) != null
            }
            val unmatchedReceipts = announcement.readReceipts.entries.filter { (key, _) ->
                matchedStudentsSet.none { s ->
                    findStudentReadTimestamp(s, mapOf(key to 1L)) != null
                }
            }.map { (key, ts) ->
                Triple(resolveDisplayLabelForTeacher(key, students), true, ts as Long?)
            }
            (studentRows + unmatchedReceipts).sortedWith(comparator)
        } else {
            announcement.deliveredToParentNames.map { raw ->
                val resolved = resolveDisplayLabelForTeacher(raw, students)
                val ts = announcement.readReceipts[raw] ?: announcement.readReceipts[resolved]
                Triple(resolved, ts != null, ts)
            }.sortedWith(comparator)
        }
    }

    fun resolveAnnouncementReadSummary(
        announcement: Announcement,
        allStudents: List<Student>
    ): Pair<Int, Int> {
        val targetStudents = if (announcement.targetType == AnnouncementTargetType.ALL_CLASS) {
            allStudents
        } else {
            allStudents.filter { it.id in announcement.targetStudentIds }
        }
        if (targetStudents.isEmpty()) {
            val delivered = announcement.deliveredCount
            val distinctReads = countDistinctReadersWithoutRoster(announcement.readReceipts)
            val effectiveRead = if (delivered > 0) distinctReads.coerceAtMost(delivered) else distinctReads
            return effectiveRead to delivered
        }
        // Aynı öğrencinin birden fazla velisi (anne + baba) okusa bile öğrenci yalnızca 1 kez sayılır
        val readStudentCount = targetStudents.count { findStudentReadTimestamp(it, announcement.readReceipts) != null }
        val effectiveDelivered = targetStudents.size
        return readStudentCount.coerceAtMost(effectiveDelivered) to effectiveDelivered
    }

    fun resolvePollVoteSummary(
        announcement: Announcement,
        poll: AnnouncementPoll,
        allStudents: List<Student>
    ): Pair<Int, Int> {
        val targetStudents = if (announcement.targetType == AnnouncementTargetType.ALL_CLASS) {
            allStudents
        } else {
            allStudents.filter { it.id in announcement.targetStudentIds }
        }
        if (targetStudents.isEmpty()) {
            val delivered = announcement.deliveredCount
            val distinctVotes = countDistinctPollVotersWithoutRoster(poll)
            val effectiveVotes = if (delivered > 0) distinctVotes.coerceAtMost(delivered) else distinctVotes
            return effectiveVotes to delivered
        }
        val votedStudentCount = targetStudents.count { student ->
            val primaryParent = student.allLinkedParents.firstOrNull()?.name ?: student.parentName.orEmpty()
            val aliases = voterAliasesForParent(
                activeStudent = student,
                linkedStudents = listOf(student),
                rawParentName = primaryParent
            )
            val accountKeys = buildVoterAccountKeys(studentId = student.id)
            hasVotedInPoll(
                poll = poll,
                voterAliases = aliases,
                voterAccountKeys = accountKeys,
                activeStudent = student
            )
        }
        val effectiveDelivered = targetStudents.size
        return votedStudentCount.coerceAtMost(effectiveDelivered) to effectiveDelivered
    }
}
