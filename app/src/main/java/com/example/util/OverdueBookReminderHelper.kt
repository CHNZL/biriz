package com.example.util

import android.content.Context
import com.example.data.model.Book
import com.example.data.model.NotificationType
import com.example.data.model.Student

/**
 * Sınıf Kitaplığında belirlenen süreyi (varsayılan 14 gün) aşan aktif kitap ödünçlerini
 * otomatik tespit edip yalnızca ilgili öğrencilerin velilerine mevcut Cloudflare/FCM push
 * hattından (sıfır Firestore kotasıyla) nazik hatırlatma gönderen yardımcı motor.
 */
object OverdueBookReminderHelper {

    const val DEFAULT_OVERDUE_DAYS = 14
    const val REMINDER_COOLDOWN_MS = 12L * 60L * 60L * 1000L // Aynı gün mükerrer bildirimi önler
    private const val PREFS_NAME = "biriz_overdue_book_reminders_prefs"
    private const val KEY_LAST_SENT_PREFIX = "overdue_remind_ms_"
    private const val DAY_MS = 86_400_000L

    data class OverdueLoanItem(
        val bookId: String,
        val bookName: String,
        val registrationNo: Int,
        val studentId: String,
        val studentName: String,
        val studentNumber: String,
        val isParentLinked: Boolean,
        val assignmentDateMs: Long,
        val daysElapsed: Int
    )

    data class OverdueReminderDispatchSummary(
        val overdueLoansCount: Int,
        val notifiedStudentCount: Int,
        val unlinkedStudentCount: Int,
        val alreadyRemindedTodayCount: Int
    )

    /**
     * Saf Kotlin geciken kitap tarayıcısı (JVM birim testleriyle doğrudan doğrulanabilir).
     * Hem yeni `activeAssignments` listesini hem de eski tekil `currentStudentId` alanını tarar.
     */
    fun findOverdueLoans(
        books: List<Book>,
        students: List<Student>,
        thresholdDays: Int = DEFAULT_OVERDUE_DAYS,
        nowMs: Long = System.currentTimeMillis()
    ): List<OverdueLoanItem> {
        val safeThreshold = thresholdDays.coerceAtLeast(1)
        val studentById = students.associateBy { it.id }
        val results = mutableListOf<OverdueLoanItem>()
        val seenKeys = HashSet<String>()

        books.forEach { book ->
            val loans = if (book.activeAssignments.isNotEmpty()) {
                book.activeAssignments.map { Triple(it.studentId, it.studentName, it.assignmentDate) }
            } else if (!book.currentStudentId.isNullOrBlank()) {
                listOf(
                    Triple(
                        book.currentStudentId,
                        book.currentStudentName.orEmpty(),
                        book.assignmentDate ?: book.updatedAt
                    )
                )
            } else {
                emptyList()
            }

            loans.forEach { (studentId, fallbackName, assignedAt) ->
                if (studentId.isBlank() || assignedAt <= 0L) return@forEach
                val dedupKey = "${book.id}_$studentId"
                if (!seenKeys.add(dedupKey)) return@forEach
                val elapsedDays = ((nowMs - assignedAt) / DAY_MS).toInt()
                if (elapsedDays >= safeThreshold) {
                    val student = studentById[studentId]
                    results.add(
                        OverdueLoanItem(
                            bookId = book.id,
                            bookName = book.name.trim(),
                            registrationNo = book.registrationNo,
                            studentId = studentId,
                            studentName = student?.fullName?.takeIf { it.isNotBlank() } ?: fallbackName.ifBlank { "Öğrenci" },
                            studentNumber = student?.studentNumber.orEmpty(),
                            isParentLinked = student?.isParentLinked == true,
                            assignmentDateMs = assignedAt,
                            daysElapsed = elapsedDays
                        )
                    )
                }
            }
        }

        return results.sortedWith(
            compareByDescending<OverdueLoanItem> { it.daysElapsed }
                .thenBy { it.studentName }
        )
    }

    /**
     * Bir öğrencinin geciken kitap(lar)ı için sıcak, nazik Türkçe bildirim metni oluşturur.
     */
    fun buildPoliteReminderMessage(
        studentName: String,
        studentLoans: List<OverdueLoanItem>
    ): Pair<String, String> {
        val firstName = studentName.trim().substringBefore(" ").ifBlank { "Öğrencimiz" }
        val maxDays = studentLoans.maxOfOrNull { it.daysElapsed } ?: DEFAULT_OVERDUE_DAYS
        val title = "📚 Nazik Kitaplık Hatırlatması"
        val body = if (studentLoans.size == 1) {
            val loan = studentLoans.first()
            "Sevgili velimiz, $firstName için sınıf kitaplığımızdan alınan \"${loan.bookName}\" kitabı $maxDays gündür okunuyor görünüyor. Tamamlandıysa müsait bir günde okula getirebilirsiniz."
        } else {
            val previewNames = studentLoans.take(2).joinToString(", ") { "\"${it.bookName}\"" }
            "Sevgili velimiz, sınıf kitaplığımızdan alınan ${studentLoans.size} kitap ($previewNames) $maxDays günü aştı. Tamamlananları müsait bir günde okula gönderebilirsiniz."
        }
        return title.take(120) to body.take(240)
    }

    fun isLoanRemindedRecently(
        context: Context,
        classId: String,
        studentId: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastMs = prefs.getLong("$KEY_LAST_SENT_PREFIX${classId}_${studentId}", 0L)
        return lastMs > 0L && (nowMs - lastMs) in 0L until REMINDER_COOLDOWN_MS
    }

    /**
     * Geciken kitaplara sahip öğrencilerin bağlı velilerine tek dokunuşla (sıfır Firestore kotasıyla)
     * Cloudflare/FCM push hatırlatma gönderir.
     */
    fun sendPoliteRemindersToOverdueParents(
        context: Context,
        classId: String,
        overdueLoans: List<OverdueLoanItem>,
        nowMs: Long = System.currentTimeMillis()
    ): OverdueReminderDispatchSummary {
        if (overdueLoans.isEmpty() || classId.isBlank()) {
            return OverdueReminderDispatchSummary(0, 0, 0, 0)
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        val groupedByStudent = overdueLoans.groupBy { it.studentId }

        var notified = 0
        var unlinked = 0
        var skippedCooldown = 0

        groupedByStudent.forEach { (studentId, loans) ->
            val first = loans.first()
            if (!first.isParentLinked) {
                unlinked++
                return@forEach
            }
            if (isLoanRemindedRecently(context, classId, studentId, nowMs)) {
                skippedCooldown++
                return@forEach
            }
            val (title, body) = buildPoliteReminderMessage(first.studentName, loans)
            val dayBucket = nowMs / REMINDER_COOLDOWN_MS
            CloudflarePushRelayHelper.notifyPush(
                classId = classId,
                targetRole = "parent",
                targetStudentIds = listOf(studentId),
                title = title,
                body = body,
                type = NotificationType.LIBRARY,
                notifId = "lib_overdue_${studentId}_$dayBucket",
                targetSubPage = "HOME",
                targetId = first.bookId
            )
            editor.putLong("$KEY_LAST_SENT_PREFIX${classId}_${studentId}", nowMs)
            notified++
        }
        editor.apply()

        return OverdueReminderDispatchSummary(
            overdueLoansCount = overdueLoans.size,
            notifiedStudentCount = notified,
            unlinkedStudentCount = unlinked,
            alreadyRemindedTodayCount = skippedCooldown
        )
    }
}
