package com.example.ui.components

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ClassRoom
import com.example.data.model.Student
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkSurfaceGlass
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.util.DirectWhatsAppHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BatchWhatsAppSendMode {
    PDF,
    GMAIL_PDF,
    TEXT
}

data class BatchWhatsAppQueueItem(
    val id: String,
    val studentId: String,
    val studentNumber: String,
    val studentName: String,
    val subtitle: String = "",
    val contacts: List<DirectWhatsAppHelper.ParentWhatsAppContact>,
    val emailContacts: List<DirectWhatsAppHelper.ParentEmailContact> = emptyList(),
    val emailSubject: String = "",
    val defaultTextMessage: String,
    val pdfCaption: String = "",
    val studentRef: Student? = null
)

/**
 * Sıralı Bireysel Veli Gönderim Kuyruğu (WhatsApp & Gmail • 0 Firestore Kotası).
 *
 * - WhatsApp PDF / Özet Metin: Kayıtlı veli telefonuna doğrudan WhatsApp açar.
 * - Gmail PDF: Bağlı veli Gmail adreslerine alıcı, konu, özet ve analiz PDF'i otomatik
 *   doldurulmuş olarak Gmail ekranını açar (telefon numarası toplamak gerekmez).
 * - Hiçbir şey otomatik gönderilmez; her öğrenci için son onayı öğretmen verir.
 */
@Composable
fun BatchWhatsAppQueueDialog(
    title: String,
    subtitle: String,
    classRoom: ClassRoom,
    items: List<BatchWhatsAppQueueItem>,
    isDarkTheme: Boolean,
    pdfActionLabel: String = "WA PDF",
    gmailActionLabel: String = "Gmail PDF",
    textActionLabel: String = "WA Metin",
    supportsPdf: Boolean = true,
    allowCustomMessageTemplate: Boolean = false,
    initialCustomTemplate: String = "Sayın {veli}, {ogrenci} ({sinif}) hakkında bilgilendirme yapmak istedim.",
    onGeneratePdfUri: (suspend (BatchWhatsAppQueueItem) -> Uri)? = null,
    onSaveParentPhone: ((studentId: String, parentEmail: String?, rawPhone: String, relationship: String?) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val emerald = Color(0xFF059669)
    val emeraldLight = Color(0xFF10B981)
    val gmailAccent = if (isDarkTheme) Color(0xFFF87171) else Color(0xFFDC2626)
    val gmailButtonBg = Color(0xFFDC2626)
    val surfaceBg = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White
    val cardBg = if (isDarkTheme) Color(0xFF0F1B2D) else Color(0xFFF8FAFC)
    val borderCol = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val mutedText = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted

    val hasAnyPhone = remember(items) { items.any { it.contacts.isNotEmpty() } }
    val hasAnyEmail = remember(items) { items.any { it.emailContacts.isNotEmpty() } }

    var sendMode by remember(supportsPdf, onGeneratePdfUri) {
        val initial = when {
            supportsPdf && onGeneratePdfUri != null && !hasAnyPhone && hasAnyEmail -> BatchWhatsAppSendMode.GMAIL_PDF
            supportsPdf && onGeneratePdfUri != null -> BatchWhatsAppSendMode.PDF
            else -> BatchWhatsAppSendMode.TEXT
        }
        mutableStateOf(initial)
    }
    var customTemplate by remember(initialCustomTemplate) { mutableStateOf(initialCustomTemplate) }
    var showTemplateEditor by remember { mutableStateOf(false) }

    var sentItemIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var selectedContactIndexByItem by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var isGeneratingPdf by remember { mutableStateOf(false) }

    // Eksik numaralı öğrenci için kuyruk içi hızlı numara kaydetme
    var inlinePhoneInput by remember { mutableStateOf(TextFieldValue("")) }
    var inlinePhoneError by remember { mutableStateOf<String?>(null) }

    fun itemHasActiveChannel(item: BatchWhatsAppQueueItem, mode: BatchWhatsAppSendMode = sendMode): Boolean {
        return when (mode) {
            BatchWhatsAppSendMode.GMAIL_PDF -> item.emailContacts.isNotEmpty()
            BatchWhatsAppSendMode.PDF, BatchWhatsAppSendMode.TEXT -> item.contacts.isNotEmpty()
        }
    }

    // İlk açılışta veya mod değişiminde uygun ilk öğrenciye konumlan
    LaunchedEffect(items.size, sendMode) {
        if (items.isNotEmpty()) {
            val cur = items.getOrNull(currentIndex)
            if (cur == null || !itemHasActiveChannel(cur, sendMode)) {
                val firstReady = items.indexOfFirst { it.id !in sentItemIds && itemHasActiveChannel(it, sendMode) }
                    .takeIf { it >= 0 }
                    ?: items.indexOfFirst { itemHasActiveChannel(it, sendMode) }.takeIf { it >= 0 }
                    ?: 0
                currentIndex = firstReady
            }
        }
    }

    val safeIndex = currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val currentItem = items.getOrNull(safeIndex)

    LaunchedEffect(currentItem?.id) {
        inlinePhoneInput = TextFieldValue("")
        inlinePhoneError = null
    }

    val isGmailMode = sendMode == BatchWhatsAppSendMode.GMAIL_PDF
    val activeAccent = if (isGmailMode) gmailAccent else emeraldLight
    val activePrimaryBtnColor = if (isGmailMode) gmailButtonBg else emerald

    val totalCount = items.size
    val readyCount = remember(items, sendMode) { items.count { itemHasActiveChannel(it, sendMode) } }
    val missingCount = (totalCount - readyCount).coerceAtLeast(0)
    val sentCount = remember(sentItemIds, items) { items.count { it.id in sentItemIds } }
    val progressFraction = if (totalCount > 0) sentCount.toFloat() / totalCount.toFloat() else 0f

    fun advanceToNextPending(afterIdx: Int, updatedSent: Set<String>) {
        if (items.isEmpty()) return
        val nextReady = ((afterIdx + 1) until items.size).firstOrNull { idx ->
            items[idx].id !in updatedSent && itemHasActiveChannel(items[idx], sendMode)
        } ?: (0 until afterIdx).firstOrNull { idx ->
            items[idx].id !in updatedSent && itemHasActiveChannel(items[idx], sendMode)
        } ?: ((afterIdx + 1) until items.size).firstOrNull { idx ->
            items[idx].id !in updatedSent
        }
        if (nextReady != null) {
            currentIndex = nextReady
        }
    }

    fun launchGmailPdfForItem(item: BatchWhatsAppQueueItem) {
        if (isGeneratingPdf || item.emailContacts.isEmpty()) return
        val recipientEmails = item.emailContacts.map { it.email }
        val firstParentName = item.emailContacts.firstOrNull()?.name ?: "Sayın Velimiz"
        val subject = item.emailSubject.ifBlank {
            "${item.studentName} — ${classRoom.gradeLevel}/${classRoom.section} Bilgilendirme"
        }
        val bodyText = if (allowCustomMessageTemplate && item.studentRef != null) {
            DirectWhatsAppHelper.applyMessageTemplate(
                template = customTemplate,
                student = item.studentRef,
                parentName = firstParentName,
                classRoom = classRoom
            )
        } else {
            item.defaultTextMessage
        }

        if (onGeneratePdfUri != null) {
            isGeneratingPdf = true
            scope.launch {
                val uriResult = withContext(Dispatchers.IO) {
                    runCatching { onGeneratePdfUri(item) }
                }
                isGeneratingPdf = false
                uriResult.onSuccess { pdfUri ->
                    val launched = DirectWhatsAppHelper.sendEmailWithOptionalPdf(
                        context = context,
                        recipientEmails = recipientEmails,
                        subject = subject,
                        body = bodyText,
                        pdfUri = pdfUri
                    )
                    if (launched) {
                        val nextSent = sentItemIds + item.id
                        sentItemIds = nextSent
                        advanceToNextPending(safeIndex, nextSent)
                    } else {
                        Toast.makeText(context, "Gmail uygulaması açılamadı.", Toast.LENGTH_SHORT).show()
                    }
                }.onFailure { err ->
                    Toast.makeText(
                        context,
                        "PDF hazırlanamadı: ${err.localizedMessage ?: "Hata"}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        } else {
            val launched = DirectWhatsAppHelper.sendEmailWithOptionalPdf(
                context = context,
                recipientEmails = recipientEmails,
                subject = subject,
                body = bodyText,
                pdfUri = null
            )
            if (launched) {
                val nextSent = sentItemIds + item.id
                sentItemIds = nextSent
                advanceToNextPending(safeIndex, nextSent)
            } else {
                Toast.makeText(context, "Gmail uygulaması açılamadı.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 18.dp,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 14.dp)
                .testTag("batch_whatsapp_queue_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // --- HEADER ---
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = if (isGmailMode) {
                                    if (isDarkTheme) listOf(Color(0xFF7F1D1D), Color(0xFF991B1B))
                                    else listOf(Color(0xFFB91C1C), Color(0xFFDC2626))
                                } else {
                                    if (isDarkTheme) listOf(Color(0xFF064E3B), Color(0xFF0F766E))
                                    else listOf(Color(0xFF047857), Color(0xFF0D9488))
                                }
                            )
                        )
                        .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isGmailMode) Icons.Default.Email else Icons.AutoMirrored.Filled.Send,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = subtitle,
                                    fontSize = 11.5.sp,
                                    color = Color.White.copy(alpha = 0.84f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("batch_wa_close_icon")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Kapat",
                                tint = Color.White
                            )
                        }
                    }
                }

                // --- İLERLEME & KANAL SEÇİMİ ---
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Gönderilen: $sentCount / $totalCount",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = activeAccent
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = activeAccent.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = if (isGmailMode) "📧 $readyCount Gmail" else "📞 $readyCount Tel",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = activeAccent,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            if (missingCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = BirizAmber.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "⚠ $missingCount Eksik",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFB45309),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progressFraction },
                        color = activeAccent,
                        trackColor = borderCol.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )

                    if (supportsPdf && onGeneratePdfUri != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val isWaPdf = sendMode == BatchWhatsAppSendMode.PDF
                            Surface(
                                onClick = { sendMode = BatchWhatsAppSendMode.PDF },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isWaPdf) emerald.copy(alpha = if (isDarkTheme) 0.28f else 0.14f) else cardBg,
                                border = BorderStroke(1.2.dp, if (isWaPdf) emerald else borderCol),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_wa_mode_pdf")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = null,
                                        tint = if (isWaPdf) emeraldLight else secondaryText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = pdfActionLabel,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isWaPdf) (if (isDarkTheme) Color(0xFF6EE7B7) else emerald) else primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            val isGmailPdf = sendMode == BatchWhatsAppSendMode.GMAIL_PDF
                            Surface(
                                onClick = { sendMode = BatchWhatsAppSendMode.GMAIL_PDF },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isGmailPdf) gmailButtonBg.copy(alpha = if (isDarkTheme) 0.28f else 0.12f) else cardBg,
                                border = BorderStroke(1.2.dp, if (isGmailPdf) gmailAccent else borderCol),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_wa_mode_gmail_pdf")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Email,
                                        contentDescription = null,
                                        tint = if (isGmailPdf) gmailAccent else secondaryText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = gmailActionLabel,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isGmailPdf) gmailAccent else primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            val isWaText = sendMode == BatchWhatsAppSendMode.TEXT
                            Surface(
                                onClick = { sendMode = BatchWhatsAppSendMode.TEXT },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isWaText) emerald.copy(alpha = if (isDarkTheme) 0.28f else 0.14f) else cardBg,
                                border = BorderStroke(1.2.dp, if (isWaText) emerald else borderCol),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_wa_mode_text")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        tint = if (isWaText) emeraldLight else secondaryText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = textActionLabel,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isWaText) (if (isDarkTheme) Color(0xFF6EE7B7) else emerald) else primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Özel Mesaj Şablonu Düzenleyici (Sınıf Listesi Toplu Mesaj / Gmail modunda)
                    if (allowCustomMessageTemplate && (sendMode == BatchWhatsAppSendMode.TEXT || sendMode == BatchWhatsAppSendMode.GMAIL_PDF)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Kişiselleştirilmiş Mesaj Metni",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryText
                                    )
                                    TextButton(
                                        onClick = { showTemplateEditor = !showTemplateEditor },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (showTemplateEditor) "Gizle" else "Düzenle", fontSize = 11.5.sp)
                                    }
                                }
                                if (showTemplateEditor) {
                                    OutlinedTextField(
                                        value = customTemplate,
                                        onValueChange = { customTemplate = it },
                                        label = { Text("Mesaj ({veli}, {ogrenci}, {sinif})", fontSize = 11.5.sp) },
                                        minLines = 2,
                                        maxLines = 4,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("batch_wa_template_input")
                                    )
                                } else {
                                    Text(
                                        text = customTemplate,
                                        fontSize = 11.5.sp,
                                        color = secondaryText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // --- SIRADAKİ ÖĞRENCİ ODAK KARTI ---
                if (currentItem != null) {
                    val isCurrentSent = currentItem.id in sentItemIds
                    val hasReadyTarget = itemHasActiveChannel(currentItem, sendMode)

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isGmailMode) {
                            if (isDarkTheme) Color(0xFF231317) else Color(0xFFFEF2F2)
                        } else {
                            if (isDarkTheme) Color(0xFF0D2320) else Color(0xFFECFDF5)
                        },
                        border = BorderStroke(
                            1.4.dp,
                            if (hasReadyTarget) activeAccent.copy(alpha = 0.65f) else BirizAmber.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = activePrimaryBtnColor
                                ) {
                                    Text(
                                        text = "Sıradaki ${safeIndex + 1} / $totalCount",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                if (isCurrentSent) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = emeraldLight.copy(alpha = 0.18f)
                                    ) {
                                        Text(
                                            text = "✓ Gönderildi",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkTheme) Color(0xFF6EE7B7) else emerald,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${currentItem.studentNumber.takeIf { it.isNotBlank() }?.let { "#$it " } ?: ""}${currentItem.studentName}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    color = primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (currentItem.subtitle.isNotBlank()) {
                                    Text(
                                        text = currentItem.subtitle,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = secondaryText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (isGmailMode) {
                                // --- GMAIL PDF MODU ---
                                if (currentItem.emailContacts.isNotEmpty()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Email,
                                            contentDescription = null,
                                            tint = gmailAccent,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = currentItem.emailContacts.joinToString(", ") { it.email },
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = gmailAccent,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { launchGmailPdfForItem(currentItem) },
                                            enabled = !isGeneratingPdf,
                                            shape = RoundedCornerShape(13.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = gmailButtonBg,
                                                contentColor = Color.White
                                            ),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .weight(1.4f)
                                                .heightIn(min = 50.dp)
                                                .testTag("batch_wa_send_current_button")
                                        ) {
                                            if (isGeneratingPdf) {
                                                CircularProgressIndicator(
                                                    color = Color.White,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("PDF Hazırlanıyor...", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Email,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (currentItem.emailContacts.size > 1) {
                                                        "Gmail PDF (${currentItem.emailContacts.size} Veli)"
                                                    } else {
                                                        "Gmail'de PDF Aç"
                                                    },
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                if (items.size > 1) {
                                                    currentIndex = (safeIndex + 1) % items.size
                                                }
                                            },
                                            shape = RoundedCornerShape(13.dp),
                                            border = BorderStroke(1.dp, borderCol),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .weight(0.65f)
                                                .heightIn(min = 50.dp)
                                                .testTag("batch_wa_skip_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.SkipNext,
                                                contentDescription = "Sonraki",
                                                tint = primaryText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Atla", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = primaryText)
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Bu öğrencinin henüz uygulamaya bağlı veli Gmail adresi yok. WhatsApp sekmesine geçebilir veya sonraki öğrenciye atlayabilirsiniz.",
                                        fontSize = 11.5.sp,
                                        color = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFF92400E)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            if (items.size > 1) {
                                                currentIndex = (safeIndex + 1) % items.size
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("Sonraki Öğrenciye Geç", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                // --- WHATSAPP PDF / METİN MODU ---
                                val activeContactIdx = (selectedContactIndexByItem[currentItem.id] ?: 0)
                                    .coerceIn(0, (currentItem.contacts.size - 1).coerceAtLeast(0))
                                val activeContact = currentItem.contacts.getOrNull(activeContactIdx)

                                if (currentItem.contacts.isNotEmpty()) {
                                    if (currentItem.contacts.size > 1) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            currentItem.contacts.forEachIndexed { cIdx, contact ->
                                                val isSelected = cIdx == activeContactIdx
                                                Surface(
                                                    onClick = {
                                                        selectedContactIndexByItem =
                                                            selectedContactIndexByItem + (currentItem.id to cIdx)
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (isSelected) emerald.copy(alpha = 0.2f) else surfaceBg,
                                                    border = BorderStroke(1.dp, if (isSelected) emerald else borderCol),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.Center
                                                    ) {
                                                        Text(
                                                            text = contact.label,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = primaryText,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = contact.displayPhone,
                                                            fontSize = 10.sp,
                                                            fontFamily = FontFamily.Monospace,
                                                            color = emeraldLight
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    } else if (activeContact != null) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Phone,
                                                contentDescription = null,
                                                tint = emeraldLight,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = "${activeContact.label} • ${activeContact.displayPhone}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                val contact = activeContact ?: return@Button
                                                if (sendMode == BatchWhatsAppSendMode.PDF && onGeneratePdfUri != null) {
                                                    if (isGeneratingPdf) return@Button
                                                    isGeneratingPdf = true
                                                    scope.launch {
                                                        val uriResult = withContext(Dispatchers.IO) {
                                                            runCatching { onGeneratePdfUri(currentItem) }
                                                        }
                                                        isGeneratingPdf = false
                                                        uriResult.onSuccess { pdfUri ->
                                                            val launched = DirectWhatsAppHelper.sendPdfToWhatsApp(
                                                                context = context,
                                                                phone = contact.rawPhone,
                                                                pdfUri = pdfUri,
                                                                caption = currentItem.pdfCaption
                                                            )
                                                            if (launched) {
                                                                val nextSent = sentItemIds + currentItem.id
                                                                sentItemIds = nextSent
                                                                advanceToNextPending(safeIndex, nextSent)
                                                            } else {
                                                                Toast.makeText(context, "WhatsApp açılamadı.", Toast.LENGTH_SHORT).show()
                                                            }
                                                        }.onFailure { err ->
                                                            Toast.makeText(
                                                                context,
                                                                "PDF hazırlanamadı: ${err.localizedMessage ?: "Hata"}",
                                                                Toast.LENGTH_LONG
                                                            ).show()
                                                        }
                                                    }
                                                } else {
                                                    val msg = if (allowCustomMessageTemplate && currentItem.studentRef != null) {
                                                        DirectWhatsAppHelper.applyMessageTemplate(
                                                            template = customTemplate,
                                                            student = currentItem.studentRef,
                                                            parentName = contact.name,
                                                            classRoom = classRoom
                                                        )
                                                    } else {
                                                        currentItem.defaultTextMessage
                                                    }
                                                    val launched = DirectWhatsAppHelper.sendTextToWhatsApp(
                                                        context = context,
                                                        phone = contact.rawPhone,
                                                        message = msg
                                                    )
                                                    if (launched) {
                                                        val nextSent = sentItemIds + currentItem.id
                                                        sentItemIds = nextSent
                                                        advanceToNextPending(safeIndex, nextSent)
                                                    } else {
                                                        Toast.makeText(context, "WhatsApp açılamadı.", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            enabled = !isGeneratingPdf,
                                            shape = RoundedCornerShape(13.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = emerald,
                                                contentColor = Color.White
                                            ),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .weight(1.4f)
                                                .heightIn(min = 50.dp)
                                                .testTag("batch_wa_send_current_button")
                                        ) {
                                            if (isGeneratingPdf) {
                                                CircularProgressIndicator(
                                                    color = Color.White,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("PDF Hazırlanıyor...", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                                            } else {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (sendMode == BatchWhatsAppSendMode.PDF) {
                                                        "WhatsApp PDF Aç"
                                                    } else {
                                                        "WhatsApp Mesaj Aç"
                                                    },
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                if (items.size > 1) {
                                                    currentIndex = (safeIndex + 1) % items.size
                                                }
                                            },
                                            shape = RoundedCornerShape(13.dp),
                                            border = BorderStroke(1.dp, borderCol),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .weight(0.65f)
                                                .heightIn(min = 50.dp)
                                                .testTag("batch_wa_skip_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.SkipNext,
                                                contentDescription = "Sonraki",
                                                tint = primaryText,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Atla", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = primaryText)
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Bu öğrenci için kayıtlı veli telefonu yok. Numara ekleyebilir veya kayıtlı Gmail'i varsa doğrudan Gmail'den gönderebilirsiniz.",
                                        fontSize = 11.5.sp,
                                        color = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFF92400E)
                                    )
                                    if (onSaveParentPhone != null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = inlinePhoneInput,
                                                onValueChange = { incoming ->
                                                    val (formatted, cursor) = DirectWhatsAppHelper.formatPhoneInputWithCursor(
                                                        previousFormatted = inlinePhoneInput.text,
                                                        newRaw = incoming.text,
                                                        newCursorIndex = incoming.selection.end
                                                    )
                                                    inlinePhoneInput = TextFieldValue(
                                                        text = formatted,
                                                        selection = TextRange(cursor.coerceIn(0, formatted.length))
                                                    )
                                                    inlinePhoneError = null
                                                },
                                                placeholder = { Text("0506 381 41 41", fontSize = 12.sp) },
                                                singleLine = true,
                                                isError = inlinePhoneError != null,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedBorderColor = emerald,
                                                    focusedLabelColor = emerald
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("batch_wa_inline_phone_input")
                                            )
                                            Button(
                                                onClick = {
                                                    val clean = DirectWhatsAppHelper.formatPhoneInputLive(inlinePhoneInput.text)
                                                    if (!DirectWhatsAppHelper.isValidPhone(clean)) {
                                                        inlinePhoneError = "Geçersiz numara"
                                                        Toast.makeText(context, "Geçerli bir telefon numarası girin (ör. 0506 381 41 41).", Toast.LENGTH_SHORT).show()
                                                        return@Button
                                                    }
                                                    onSaveParentPhone(currentItem.studentId, null, clean, "Veli")
                                                    inlinePhoneInput = TextFieldValue("")
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = emerald),
                                                modifier = Modifier
                                                    .heightIn(min = 50.dp)
                                                    .testTag("batch_wa_inline_phone_save")
                                            ) {
                                                Text("Kaydet", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (currentItem.emailContacts.isNotEmpty()) {
                                            Button(
                                                onClick = { launchGmailPdfForItem(currentItem) },
                                                enabled = !isGeneratingPdf,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = gmailButtonBg, contentColor = Color.White),
                                                modifier = Modifier
                                                    .weight(1.2f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("batch_wa_fallback_gmail_button")
                                            ) {
                                                Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Gmail PDF Aç", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                if (items.size > 1) {
                                                    currentIndex = (safeIndex + 1) % items.size
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text("Sonraki", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val hintText = when (sendMode) {
                        BatchWhatsAppSendMode.GMAIL_PDF ->
                            "Gmail ekranı alıcı adresi, konu, özet ve analiz PDF'i ekli olarak açılır; siz gönder tuşuna basıp dönünce sıradaki öğrenci hazır bekler."
                        BatchWhatsAppSendMode.PDF ->
                            "WhatsApp bazı sürümlerde PDF için kişi seçici açabilir; kesin otomatik alıcı için 'Gmail PDF' veya 'WA Metin' sekmesini kullanabilirsiniz."
                        BatchWhatsAppSendMode.TEXT ->
                            "WhatsApp sohbeti mesaj yazılmış halde açılır; son onayı verip gönderdikten sonra geri dönmeniz yeterlidir."
                    }
                    Text(
                        text = hintText,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        color = mutedText,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }

                HorizontalDivider(color = borderCol.copy(alpha = 0.6f))

                // --- KUYRUK LİSTESİ ---
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(items, key = { _, item -> item.id }) { idx, item ->
                        val isSelected = idx == safeIndex
                        val isSent = item.id in sentItemIds
                        val hasChannel = itemHasActiveChannel(item, sendMode)
                        val rowContactText = if (isGmailMode) {
                            if (item.emailContacts.isNotEmpty()) {
                                item.emailContacts.joinToString(", ") { it.email }
                            } else {
                                "Bağlı Gmail adresi yok"
                            }
                        } else {
                            if (item.contacts.isNotEmpty()) {
                                item.contacts.joinToString(" • ") { it.displayPhone }
                            } else if (item.emailContacts.isNotEmpty()) {
                                "Tel yok (Gmail mevcut: ${item.emailContacts.first().email})"
                            } else {
                                "Telefon numarası eksik"
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = when {
                                isSelected -> activePrimaryBtnColor.copy(alpha = if (isDarkTheme) 0.22f else 0.11f)
                                isSent -> if (isDarkTheme) Color(0xFF0C1C18) else Color(0xFFF0FDF4)
                                else -> cardBg
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.4.dp else 1.dp,
                                color = when {
                                    isSelected -> activeAccent
                                    isSent -> emeraldLight.copy(alpha = 0.35f)
                                    else -> borderCol
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable { currentIndex = idx }
                                .testTag("batch_wa_queue_row_${item.studentId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isSent -> emeraldLight
                                                    hasChannel -> activePrimaryBtnColor.copy(alpha = 0.16f)
                                                    else -> BirizAmber.copy(alpha = 0.18f)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSent) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "Gönderildi",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        } else {
                                            Text(
                                                text = "${idx + 1}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (hasChannel) activeAccent else BirizAmber
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.studentName,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = rowContactText,
                                            fontSize = 11.sp,
                                            color = if (hasChannel) secondaryText else BirizAmber,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when {
                                        isSent -> emeraldLight.copy(alpha = 0.18f)
                                        isSelected -> activePrimaryBtnColor
                                        hasChannel -> borderCol.copy(alpha = 0.45f)
                                        else -> BirizAmber.copy(alpha = 0.18f)
                                    }
                                ) {
                                    Text(
                                        text = when {
                                            isSent -> "Gönderildi"
                                            isSelected -> "Seçili"
                                            hasChannel -> "Hazır"
                                            else -> "Eksik"
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = when {
                                            isSelected && !isSent -> Color.White
                                            isSent -> if (isDarkTheme) Color(0xFF6EE7B7) else emerald
                                            hasChannel -> secondaryText
                                            else -> if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFF92400E)
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // --- ALT BAR ---
                HorizontalDivider(color = borderCol.copy(alpha = 0.6f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("batch_wa_done_button")
                    ) {
                        Text(
                            text = if (sentCount == totalCount && totalCount > 0) {
                                "Tamamlandı — Kapat"
                            } else {
                                "Kuyruğu Kapat"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
