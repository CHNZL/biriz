package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.example.data.model.ClassRoom
import com.example.data.model.OpticalClassEvaluationReport
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalStudentEvaluation
import com.example.data.model.Student

/**
 * Doğrudan Veli WhatsApp Paylaşım & Telefon Normalizasyon Yardımcısı.
 *
 * KOTA DOSTU TASARIM:
 * - Firestore'a 0 okuma / 0 yazma yapar.
 * - `READ_CONTACTS`, `SEND_SMS` veya `CALL_PHONE` izni KULLANMAZ (Google Play uyumlu).
 * - PDF paylaşımında FileProvider URI + `jid` hedeflemesi kullanır; WhatsApp kurulu değilse
 *   veya hedefleme desteklenmezse Android sistem paylaşım penceresine güvenli geçiş yapar.
 */
object DirectWhatsAppHelper {

    private const val TAG = "DirectWhatsAppHelper"
    const val WHATSAPP_PACKAGE = "com.whatsapp"
    const val WHATSAPP_BUSINESS_PACKAGE = "com.whatsapp.w4b"
    const val GMAIL_PACKAGE = "com.google.android.gm"
    private const val PLACEHOLDER_PARENT_EMAIL = "veli@biriz.app"

    data class ParentWhatsAppContact(
        val label: String,
        val name: String,
        val relationship: String,
        val email: String?,
        val rawPhone: String,
        val e164Digits: String,
        val displayPhone: String
    )

    data class ParentEmailContact(
        val label: String,
        val name: String,
        val relationship: String,
        val email: String
    )

    private val INVISIBLE_AND_FORMAT_CHARS = setOf(
        '\u200B', '\u200C', '\u200D', '\u200E', '\u200F',
        '\u202A', '\u202B', '\u202C', '\u202D', '\u202E',
        '\u2060', '\u2061', '\u2062', '\u2063', '\u2064',
        '\u2066', '\u2067', '\u2068', '\u2069',
        '\uFEFF', '\u00A0', '\u202F', '\u2007'
    )

    private fun toAsciiDigitOrNull(ch: Char): Char? {
        if (ch in '0'..'9') return ch
        if (ch.isDigit()) {
            val d = Character.digit(ch, 10)
            if (d in 0..9) return ('0'.code + d).toChar()
        }
        return null
    }

    /**
     * Yapıştırılan metni temizler: görünmez Unicode yön/boşluk karakterlerini siler,
     * çok satırlı yapıştırmalarda (ör. Google Kişiler/Gmail) rakam içeren ilk satırı alır.
     */
    private fun extractPrimaryPhoneLine(raw: String): String {
        val cleaned = buildString(raw.length) {
            raw.forEach { ch ->
                if (ch !in INVISIBLE_AND_FORMAT_CHARS) append(ch)
            }
        }
        val lines = cleaned.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (lines.isEmpty()) return ""
        return lines.firstOrNull { line -> line.any { toAsciiDigitOrNull(it) != null } } ?: lines.first()
    }

    private fun extractAsciiDigits(text: String): String = buildString(text.length) {
        text.forEach { ch ->
            toAsciiDigitOrNull(ch)?.let { append(it) }
        }
    }

    private fun formatTurkishLocalGrouped(digits: String): String {
        if (digits.isEmpty()) return ""
        val sb = StringBuilder(digits.length + 3)
        for (i in digits.indices) {
            if (i == 4 || i == 7 || i == 9) sb.append(' ')
            sb.append(digits[i])
        }
        return sb.toString()
    }

    /**
     * Girilen veya yapıştırılan telefon numarasını WhatsApp E.164 rakam biçimine çevirir (ör. "905063814141").
     * Google Kişiler/Gmail kaynaklı görünmez karakterleri, çok satırlı yapıştırmaları, tam genişlikli
     * rakamları ve `+90 05XX...` gibi çift sıfırlı girişleri otomatik temizler.
     * Geçersiz veya çok kısa numaralarda `null` döner.
     */
    fun normalizePhoneToWhatsAppDigits(raw: String?): String? {
        val primaryLine = extractPrimaryPhoneLine(raw.orEmpty())
        if (primaryLine.isBlank()) return null

        val hasExplicitInternationalPrefix = primaryLine.startsWith("+") || primaryLine.startsWith("00")
        val digitsOnly = extractAsciiDigits(primaryLine)
        if (digitsOnly.length < 10) return null

        // 0090 05XX... -> 905XXXXXXXXX
        if (digitsOnly.startsWith("00900") && digitsOnly.length == 15) {
            val local10 = digitsOnly.drop(5)
            return if (!local10.startsWith("0")) "90$local10" else null
        }

        // 00 ile başlayan uluslararası format (ör. 00905321234567 -> 905321234567)
        if (digitsOnly.startsWith("00")) {
            val stripped = digitsOnly.drop(2)
            return if (stripped.length in 10..15 && !stripped.startsWith("0")) stripped else null
        }

        // +90 05XX... veya 90 05XX... -> 905XXXXXXXXX
        if (digitsOnly.startsWith("900") && digitsOnly.length == 13) {
            val local10 = digitsOnly.drop(3)
            return if (!local10.startsWith("0")) "90$local10" else null
        }

        // Türkiye 11 hane: 05321234567 -> 905321234567
        if (digitsOnly.length == 11 && digitsOnly.startsWith("0")) {
            val local10 = digitsOnly.drop(1)
            return if (!local10.startsWith("0")) "90$local10" else null
        }

        // Türkiye 10 hane: 5321234567 -> 905321234567
        if (digitsOnly.length == 10 && !digitsOnly.startsWith("0")) {
            return "90$digitsOnly"
        }

        // Türkiye 12 hane: 905321234567
        if (digitsOnly.length == 12 && digitsOnly.startsWith("90")) {
            return if (digitsOnly[2] != '0') digitsOnly else null
        }

        // Diğer uluslararası numaralar (+49..., +1..., vb.)
        if (hasExplicitInternationalPrefix && digitsOnly.length in 10..15 && !digitsOnly.startsWith("0")) {
            return digitsOnly
        }
        if (digitsOnly.length in 11..15 && !digitsOnly.startsWith("0")) {
            return digitsOnly
        }

        return null
    }

    fun isValidPhone(raw: String?): Boolean = normalizePhoneToWhatsAppDigits(raw) != null

    /**
     * Telefon numarasını ekranda okunabilir biçimde formatlar (ör. "0506 381 41 41").
     */
    fun formatPhoneForDisplay(raw: String?): String {
        val digits = normalizePhoneToWhatsAppDigits(raw) ?: return extractPrimaryPhoneLine(raw.orEmpty())
        if (digits.length == 12 && digits.startsWith("90")) {
            return "0${digits.substring(2, 5)} ${digits.substring(5, 8)} ${digits.substring(8, 10)} ${digits.substring(10, 12)}"
        }
        return "+$digits"
    }

    /**
     * Kullanıcının yazdığı veya yapıştırdığı numarayı temizleyip anlık olarak
     * `0506 381 41 41` biçimine getirir. Türk dışı uluslararası numaralarda (`+49...` vb.) `+` önekini korur.
     */
    fun formatPhoneInputLive(raw: String): String {
        val primaryLine = extractPrimaryPhoneLine(raw)
        if (primaryLine.isBlank()) return ""

        val hasPlus = primaryLine.startsWith("+")
        val rawDigits = extractAsciiDigits(primaryLine)
        if (rawDigits.isEmpty()) return if (hasPlus) "+" else ""

        if (hasPlus) {
            return when {
                rawDigits == "9" -> "+9"
                rawDigits.startsWith("90") -> {
                    val rest = rawDigits.drop(2)
                    val normalizedLocal = if (rest.startsWith("0")) rest else "0$rest"
                    formatTurkishLocalGrouped(normalizedLocal.take(11))
                }
                else -> "+${rawDigits.take(15)}"
            }
        }

        if (rawDigits.startsWith("00") && !rawDigits.startsWith("0090")) {
            return rawDigits.take(15)
        }

        val localDigits = when {
            rawDigits.startsWith("0090") -> {
                val rest = rawDigits.drop(4)
                if (rest.startsWith("0")) rest else "0$rest"
            }
            rawDigits.startsWith("90") && rawDigits.length >= 12 && (rawDigits[2] == '5' || rawDigits[2] == '0') -> {
                val rest = rawDigits.drop(2)
                if (rest.startsWith("0")) rest else "0$rest"
            }
            rawDigits.startsWith("0") -> rawDigits
            rawDigits.startsWith("5") -> "0$rawDigits"
            rawDigits.length == 10 -> "0$rawDigits"
            else -> rawDigits
        }.take(11)

        return formatTurkishLocalGrouped(localDigits)
    }

    /**
     * Telefon kutucuğunda her tuş vuruşu veya yapıştırmada numarayı otomatik `0506 381 41 41`
     * biçimine getirir ve imleci doğru rakam konumunda tutar.
     */
    fun formatPhoneInputWithCursor(
        previousFormatted: String,
        newRaw: String,
        newCursorIndex: Int
    ): Pair<String, Int> {
        val safeCursor = newCursorIndex.coerceIn(0, newRaw.length)
        var effectiveRaw = newRaw
        var effectiveCursor = safeCursor

        // Otomatik eklenen boşluğun hemen ardından Backspace yapıldığında önceki rakamı sil
        if (newRaw.length == previousFormatted.length - 1 &&
            safeCursor in 1 until previousFormatted.length &&
            previousFormatted[safeCursor] == ' ' &&
            newRaw.take(safeCursor) == previousFormatted.take(safeCursor) &&
            newRaw.drop(safeCursor) == previousFormatted.drop(safeCursor + 1)
        ) {
            effectiveRaw = newRaw.removeRange(safeCursor - 1, safeCursor)
            effectiveCursor = (safeCursor - 1).coerceAtLeast(0)
        }

        val formatted = formatPhoneInputLive(effectiveRaw)
        if (formatted.isEmpty()) return "" to 0

        val prevDigitsCount = extractAsciiDigits(previousFormatted).length
        val newDigitsCount = extractAsciiDigits(effectiveRaw).length
        val isPasteOrBulkTransform =
            effectiveRaw.contains('\n') ||
                effectiveRaw.contains('\r') ||
                newDigitsCount - prevDigitsCount > 1 ||
                effectiveRaw.length - previousFormatted.length > 2 ||
                effectiveCursor >= effectiveRaw.length

        if (isPasteOrBulkTransform) {
            return formatted to formatted.length
        }

        val prefixBeforeCursor = effectiveRaw.take(effectiveCursor)
        val digitsBeforeCursor = extractAsciiDigits(prefixBeforeCursor).length
        val hasLeadingPlusBefore = prefixBeforeCursor.trimStart().startsWith("+")

        if (digitsBeforeCursor == 0) {
            return formatted to if (hasLeadingPlusBefore && formatted.startsWith("+")) 1 else 0
        }

        var seenDigits = 0
        for (idx in formatted.indices) {
            if (formatted[idx] in '0'..'9') {
                seenDigits++
                if (seenDigits == digitsBeforeCursor) {
                    return formatted to (idx + 1)
                }
            }
        }
        return formatted to formatted.length
    }

    /**
     * Bir öğrencinin kayıtlı tüm geçerli veli telefonlarını tekilleştirerek döner.
     * Hem bağlı veli hesaplarındaki `phone` hem de henüz uygulama bağlamamış öğrenciler için
     * öğretmen tarafından girilen `parentPhone` alanını kapsar.
     */
    fun resolveParentContacts(student: Student): List<ParentWhatsAppContact> {
        val result = mutableListOf<ParentWhatsAppContact>()
        val seenDigits = HashSet<String>()

        student.allLinkedParents.forEach { parent ->
            val digits = normalizePhoneToWhatsAppDigits(parent.phone)
            if (digits != null && seenDigits.add(digits)) {
                val rel = parent.relationship.trim().ifBlank { "Veli" }
                val cleanName = parent.name.trim().ifBlank { "${student.fullName} Velisi" }
                val label = if (rel.equals("Veli", ignoreCase = true)) {
                    cleanName
                } else {
                    "$cleanName ($rel)"
                }
                result.add(
                    ParentWhatsAppContact(
                        label = label,
                        name = cleanName,
                        relationship = rel,
                        email = parent.email.takeIf { it.isNotBlank() },
                        rawPhone = parent.phone,
                        e164Digits = digits,
                        displayPhone = formatPhoneForDisplay(digits)
                    )
                )
            }
        }

        val fallbackDigits = normalizePhoneToWhatsAppDigits(student.parentPhone)
        if (fallbackDigits != null && seenDigits.add(fallbackDigits)) {
            val cleanName = student.parentName?.trim()?.takeIf { it.isNotBlank() }
                ?: "${student.fullName} Velisi"
            result.add(
                ParentWhatsAppContact(
                    label = cleanName,
                    name = cleanName,
                    relationship = "Veli",
                    email = student.parentEmail?.takeIf { it.isNotBlank() },
                    rawPhone = student.parentPhone.orEmpty(),
                    e164Digits = fallbackDigits,
                    displayPhone = formatPhoneForDisplay(fallbackDigits)
                )
            )
        }

        return result
    }

    /**
     * Saf JVM uyumlu e-posta doğrulayıcı (yer tutucu `veli@biriz.app` hariç tutulur).
     */
    fun isValidEmail(raw: String?): Boolean {
        val clean = raw?.trim().orEmpty()
        if (clean.length < 5 || clean.contains(" ")) return false
        if (clean.equals(PLACEHOLDER_PARENT_EMAIL, ignoreCase = true)) return false
        val atIdx = clean.indexOf('@')
        if (atIdx <= 0 || atIdx != clean.lastIndexOf('@')) return false
        val domain = clean.substring(atIdx + 1)
        val dotIdx = domain.lastIndexOf('.')
        return dotIdx > 0 && dotIdx < domain.length - 1
    }

    /**
     * Bir öğrencinin sisteme bağlı tüm geçerli veli e-posta adreslerini (Anne/Baba/Veli)
     * tekilleştirerek döner (0 Firestore okuması).
     */
    fun resolveParentEmailContacts(student: Student): List<ParentEmailContact> {
        val result = mutableListOf<ParentEmailContact>()
        val seenEmails = HashSet<String>()

        student.allLinkedParents.forEach { parent ->
            val email = parent.email.trim()
            if (isValidEmail(email) && seenEmails.add(email.lowercase())) {
                val rel = parent.relationship.trim().ifBlank { "Veli" }
                val cleanName = parent.name.trim().ifBlank { "${student.fullName} Velisi" }
                val label = if (rel.equals("Veli", ignoreCase = true)) {
                    cleanName
                } else {
                    "$cleanName ($rel)"
                }
                result.add(
                    ParentEmailContact(
                        label = label,
                        name = cleanName,
                        relationship = rel,
                        email = email
                    )
                )
            }
        }

        val topEmail = student.parentEmail?.trim().orEmpty()
        if (isValidEmail(topEmail) && seenEmails.add(topEmail.lowercase())) {
            val cleanName = student.parentName?.trim()?.takeIf { it.isNotBlank() }
                ?: "${student.fullName} Velisi"
            result.add(
                ParentEmailContact(
                    label = cleanName,
                    name = cleanName,
                    relationship = "Veli",
                    email = topEmail
                )
            )
        }

        return result
    }

    /**
     * Cihazda kurulu Gmail paket adını döner.
     */
    fun findInstalledGmailPackage(context: Context): String? {
        return if (context.packageManager.getLaunchIntentForPackage(GMAIL_PACKAGE) != null) {
            GMAIL_PACKAGE
        } else {
            null
        }
    }

    /**
     * Belirli veli e-posta adres(ler)ine alıcı, konu, metin ve isteğe bağlı PDF eki
     * otomatik doldurulmuş olarak Gmail oluşturma ekranını açar (0 Firestore kotası, 0 izin).
     */
    fun sendEmailWithOptionalPdf(
        context: Context,
        recipientEmails: List<String>,
        subject: String,
        body: String,
        pdfUri: Uri? = null,
        chooserTitle: String = "Gmail ile PDF Gönder"
    ): Boolean {
        val validEmails = recipientEmails
            .map { it.trim() }
            .filter { isValidEmail(it) }
            .distinctBy { it.lowercase() }
        if (validEmails.isEmpty()) return false

        val installedGmail = findInstalledGmailPackage(context)
        val mimeType = if (pdfUri != null) "application/pdf" else "message/rfc822"

        if (installedGmail != null) {
            try {
                if (pdfUri != null) {
                    context.grantUriPermission(
                        installedGmail,
                        pdfUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val gmailIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType
                    setPackage(installedGmail)
                    putExtra(Intent.EXTRA_EMAIL, validEmails.toTypedArray())
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, body)
                    if (pdfUri != null) {
                        putExtra(Intent.EXTRA_STREAM, pdfUri)
                        clipData = ClipData.newRawUri("biriz_pdf", pdfUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(gmailIntent)
                return true
            } catch (e: Exception) {
                Log.w(TAG, "Direct Gmail launch failed: ${e.message}")
            }
        }

        // Gmail kurulu değilse standart e-posta / paylaşım seçicisine güvenli geçiş
        return try {
            val fallbackIntent = if (pdfUri != null) {
                Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_EMAIL, validEmails.toTypedArray())
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, body)
                    putExtra(Intent.EXTRA_STREAM, pdfUri)
                    clipData = ClipData.newRawUri("biriz_pdf", pdfUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            } else {
                Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
                    putExtra(Intent.EXTRA_EMAIL, validEmails.toTypedArray())
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, body)
                }
            }
            val chooser = Intent.createChooser(fallbackIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Email chooser launch failed: ${e.message}")
            false
        }
    }

    /**
     * Cihazda kurulu WhatsApp veya WhatsApp Business paket adını döner.
     */
    fun findInstalledWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        if (pm.getLaunchIntentForPackage(WHATSAPP_PACKAGE) != null) {
            return WHATSAPP_PACKAGE
        }
        if (pm.getLaunchIntentForPackage(WHATSAPP_BUSINESS_PACKAGE) != null) {
            return WHATSAPP_BUSINESS_PACKAGE
        }
        return null
    }

    /**
     * Belirli bir veli telefon numarasına doğrudan WhatsApp metin sohbeti açar (`wa.me` resmi bağlantısı).
     */
    fun sendTextToWhatsApp(
        context: Context,
        phone: String,
        message: String = ""
    ): Boolean {
        val digits = normalizePhoneToWhatsAppDigits(phone) ?: return false
        val uri = if (message.isNotBlank()) {
            Uri.parse("https://wa.me/$digits?text=${Uri.encode(message)}")
        } else {
            Uri.parse("https://wa.me/$digits")
        }

        val installedPkg = findInstalledWhatsAppPackage(context)
        if (installedPkg != null) {
            try {
                val targetedIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                    setPackage(installedPkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(targetedIntent)
                return true
            } catch (e: Exception) {
                Log.w(TAG, "WhatsApp targeted text launch failed for $installedPkg: ${e.message}")
            }
        }

        return try {
            val fallbackIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(fallbackIntent)
            true
        } catch (e: Exception) {
            Log.e(TAG, "WhatsApp text launch failed: ${e.message}")
            false
        }
    }

    /**
     * Belirli bir veli telefon numarasına doğrudan PDF dosyasını WhatsApp'ta açarak paylaşır.
     * WhatsApp kurulu değilse veya doğrudan hedefleme engellenirse Android paylaşım penceresine düşer.
     */
    fun sendPdfToWhatsApp(
        context: Context,
        phone: String?,
        pdfUri: Uri,
        caption: String = "",
        chooserTitle: String = "PDF Raporu WhatsApp ile Gönder"
    ): Boolean {
        val digits = normalizePhoneToWhatsAppDigits(phone)
        val installedPkg = findInstalledWhatsAppPackage(context)

        if (installedPkg != null) {
            try {
                context.grantUriPermission(
                    installedPkg,
                    pdfUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                val waIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    setPackage(installedPkg)
                    putExtra(Intent.EXTRA_STREAM, pdfUri)
                    if (caption.isNotBlank()) {
                        putExtra(Intent.EXTRA_TEXT, caption)
                    }
                    if (digits != null) {
                        putExtra("jid", "$digits@s.whatsapp.net")
                    }
                    clipData = ClipData.newRawUri("biriz_pdf", pdfUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(waIntent)
                return true
            } catch (e: Exception) {
                Log.w(TAG, "WhatsApp targeted PDF launch failed for $installedPkg: ${e.message}")
            }
        }

        // Güvenli sistem paylaşım fallback'i
        return try {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, pdfUri)
                if (caption.isNotBlank()) {
                    putExtra(Intent.EXTRA_TEXT, caption)
                }
                clipData = ClipData.newRawUri("biriz_pdf", pdfUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Log.e(TAG, "PDF share chooser launch failed: ${e.message}")
            false
        }
    }

    /**
     * Optik sınav öğrenci değerlendirmesi için veliye doğrudan WhatsApp'tan iletilebilecek
     * sade, okunaklı Türkçe özet metin üretir (0 Firestore kotası).
     */
    fun buildOpticalStudentSummaryText(
        classRoom: ClassRoom,
        report: OpticalClassEvaluationReport,
        evaluation: OpticalStudentEvaluation
    ): String {
        val scoreStr = OpticalExamAnalyticsEngine.formatDecimalTr(evaluation.score100, 1)
        val netStr = OpticalExamAnalyticsEngine.formatDecimalTr(evaluation.totalNet, 2)
        val classAvgStr = OpticalExamAnalyticsEngine.formatDecimalTr(report.avgScore100, 1)
        val examTitle = report.exam.title.ifBlank { "Optik Değerlendirme" }

        return buildString {
            appendLine("Sayın Velimiz,")
            appendLine()
            appendLine("📋 *${examTitle}* sonuç özeti:")
            appendLine("👤 Öğrenci: *${evaluation.result.studentName}* (No: ${evaluation.result.studentNumber.ifBlank { "-" }})")
            appendLine("🏫 Sınıf: ${classRoom.gradeLevel}/${classRoom.section}")
            appendLine()
            appendLine("🎯 Puan: *$scoreStr / 100*")
            appendLine("✅ Doğru: ${evaluation.totalCorrect}  •  ❌ Yanlış: ${evaluation.totalWrong}  •  ⬜ Boş: ${evaluation.totalBlank}")
            appendLine("📊 Net: $netStr  •  Sınıf Ort.: $classAvgStr")
            if (evaluation.classRank > 0 && report.participantCount > 0) {
                appendLine("🏅 Sınıf Sıralaması: ${evaluation.classRank} / ${report.participantCount}")
            }
            if (evaluation.subjectScores.isNotEmpty()) {
                appendLine()
                appendLine("📚 *Ders Bazlı Performans:*")
                evaluation.subjectScores.forEach { subj ->
                    val subjPct = subj.scorePercent.toInt()
                    appendLine("• ${subj.subjectName}: ${subj.correct}D ${subj.wrong}Y ${subj.blank}B (%$subjPct)")
                }
            }
            appendLine()
            append("İyi çalışmalar dileriz.")
        }
    }

    /**
     * Toplu bireysel WhatsApp mesaj şablonundaki yer tutucuları öğrenci/veli bilgisiyle doldurur.
     */
    fun applyMessageTemplate(
        template: String,
        student: Student,
        parentName: String,
        classRoom: ClassRoom
    ): String {
        val safeParent = parentName.trim().ifBlank { "Sayın Velimiz" }
        return template
            .replace("{ogrenci}", student.fullName, ignoreCase = true)
            .replace("{veli}", safeParent, ignoreCase = true)
            .replace("{sinif}", "${classRoom.gradeLevel}/${classRoom.section}", ignoreCase = true)
            .replace("{numara}", student.studentNumber, ignoreCase = true)
    }

    /**
     * Veli katılım kodu davet metnini üretir.
     */
    fun buildStudentInviteWhatsAppText(classRoom: ClassRoom, student: Student): String {
        return buildString {
            appendLine("Sayın Velimiz,")
            appendLine()
            appendLine("BİRİZ İlkokul Dijital Sınıf ve Veli Yönetim Sistemi üzerinden öğrencimiz ${student.fullName} (${classRoom.gradeLevel}/${classRoom.section} Sınıfı - ${classRoom.schoolName}) için veli katılım kodunuz:")
            appendLine()
            appendLine("🔑 Veli Katılım Kodu: ${student.parentInviteCode}")
            appendLine()
            appendLine("BİRİZ uygulamasını indirip bu kod ile giriş yaparak öğrencimizin ders programı, oturma planı ve sınıf duyurularını anlık takip edebilirsiniz.")
            append("📲 Uygulama İndirme Linki: https://github.com/CHNZL/biriz/releases/latest/download/Biriz.apk")
        }
    }
}
