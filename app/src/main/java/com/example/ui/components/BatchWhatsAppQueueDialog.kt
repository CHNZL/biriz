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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
    TEXT
}

data class BatchWhatsAppQueueItem(
    val id: String,
    val studentId: String,
    val studentNumber: String,
    val studentName: String,
    val subtitle: String = "",
    val contacts: List<DirectWhatsAppHelper.ParentWhatsAppContact>,
    val defaultTextMessage: String,
    val pdfCaption: String = "",
    val studentRef: Student? = null
)

/**
 * Sıralı Bireysel WhatsApp Gönderim Kuyruğu (0 Firestore Kotası).
 *
 * Öğretmen her öğrenci için tek dokunuşla velinin WhatsApp sohbetine özel PDF veya metin
 * gönderir; WhatsApp'tan geri döndüğünde sıradaki öğrenci otomatik hazır bekler.
 */
@Composable
fun BatchWhatsAppQueueDialog(
    title: String,
    subtitle: String,
    classRoom: ClassRoom,
    items: List<BatchWhatsAppQueueItem>,
    isDarkTheme: Boolean,
    pdfActionLabel: String = "PDF Gönder",
    textActionLabel: String = "Özet Metin",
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
    val surfaceBg = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White
    val cardBg = if (isDarkTheme) Color(0xFF0F1B2D) else Color(0xFFF8FAFC)
    val borderCol = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val mutedText = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted

    var sendMode by remember(supportsPdf, onGeneratePdfUri) {
        mutableStateOf(
            if (supportsPdf && onGeneratePdfUri != null) BatchWhatsAppSendMode.PDF else BatchWhatsAppSendMode.TEXT
        )
    }
    var customTemplate by remember(initialCustomTemplate) { mutableStateOf(initialCustomTemplate) }
    var showTemplateEditor by remember { mutableStateOf(false) }

    var sentItemIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var selectedContactIndexByItem by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var isGeneratingPdf by remember { mutableStateOf(false) }

    // Eksik numaralı öğrenci için kuyruk içi hızlı numara kaydetme
    var inlinePhoneInput by remember { mutableStateOf("") }
    var inlinePhoneError by remember { mutableStateOf<String?>(null) }

    // İlk açılışta numarası kayıtlı ilk öğrenciye konumlan
    LaunchedEffect(items.size) {
        if (items.isNotEmpty() && currentIndex !in items.indices) {
            currentIndex = items.indexOfFirst { it.contacts.isNotEmpty() }.takeIf { it >= 0 } ?: 0
        }
    }

    val safeIndex = currentIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val currentItem = items.getOrNull(safeIndex)

    LaunchedEffect(currentItem?.id) {
        inlinePhoneInput = ""
        inlinePhoneError = null
    }

    val totalCount = items.size
    val withPhoneCount = remember(items) { items.count { it.contacts.isNotEmpty() } }
    val missingPhoneCount = (totalCount - withPhoneCount).coerceAtLeast(0)
    val sentCount = remember(sentItemIds, items) { items.count { it.id in sentItemIds } }
    val progressFraction = if (totalCount > 0) sentCount.toFloat() / totalCount.toFloat() else 0f

    fun advanceToNextPending(afterIdx: Int, updatedSent: Set<String>) {
        if (items.isEmpty()) return
        // Önce mevcut indexten sonra gönderilmemiş & telefonlu öğrenciyi ara
        val nextWithPhone = ((afterIdx + 1) until items.size).firstOrNull { idx ->
            items[idx].id !in updatedSent && items[idx].contacts.isNotEmpty()
        } ?: (0 until afterIdx).firstOrNull { idx ->
            items[idx].id !in updatedSent && items[idx].contacts.isNotEmpty()
        } ?: ((afterIdx + 1) until items.size).firstOrNull { idx ->
            items[idx].id !in updatedSent
        }
        if (nextWithPhone != null) {
            currentIndex = nextWithPhone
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
                                colors = if (isDarkTheme) {
                                    listOf(Color(0xFF064E3B), Color(0xFF0F766E))
                                } else {
                                    listOf(Color(0xFF047857), Color(0xFF0D9488))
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
                                        imageVector = Icons.AutoMirrored.Filled.Send,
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

                // --- İLERLEME & MOD SEÇİMİ ---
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
                            color = emeraldLight
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = emeraldLight.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "📞 $withPhoneCount Kayıtlı",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFF6EE7B7) else emerald,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                            if (missingPhoneCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = BirizAmber.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "⚠ $missingPhoneCount Eksik",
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
                        color = emeraldLight,
                        trackColor = borderCol.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )

                    if (supportsPdf && onGeneratePdfUri != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val isPdfSelected = sendMode == BatchWhatsAppSendMode.PDF
                            Surface(
                                onClick = { sendMode = BatchWhatsAppSendMode.PDF },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isPdfSelected) emerald.copy(alpha = if (isDarkTheme) 0.28f else 0.14f) else cardBg,
                                border = BorderStroke(1.2.dp, if (isPdfSelected) emerald else borderCol),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_wa_mode_pdf")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = null,
                                        tint = if (isPdfSelected) emeraldLight else secondaryText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = pdfActionLabel,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isPdfSelected) (if (isDarkTheme) Color(0xFF6EE7B7) else emerald) else primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            val isTextSelected = sendMode == BatchWhatsAppSendMode.TEXT
                            Surface(
                                onClick = { sendMode = BatchWhatsAppSendMode.TEXT },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isTextSelected) emerald.copy(alpha = if (isDarkTheme) 0.28f else 0.14f) else cardBg,
                                border = BorderStroke(1.2.dp, if (isTextSelected) emerald else borderCol),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_wa_mode_text")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        tint = if (isTextSelected) emeraldLight else secondaryText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = textActionLabel,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isTextSelected) (if (isDarkTheme) Color(0xFF6EE7B7) else emerald) else primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Özel Mesaj Şablonu Düzenleyici (Sınıf Listesi Toplu Mesaj modunda)
                    if (allowCustomMessageTemplate && sendMode == BatchWhatsAppSendMode.TEXT) {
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
                                        text = "Kişiselleştirilmiş Mesaj Şablonu",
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
                    val activeContactIdx = (selectedContactIndexByItem[currentItem.id] ?: 0)
                        .coerceIn(0, (currentItem.contacts.size - 1).coerceAtLeast(0))
                    val activeContact = currentItem.contacts.getOrNull(activeContactIdx)
                    val isCurrentSent = currentItem.id in sentItemIds

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDarkTheme) Color(0xFF0D2320) else Color(0xFFECFDF5),
                        border = BorderStroke(
                            1.4.dp,
                            if (activeContact != null) emeraldLight.copy(alpha = 0.65f) else BirizAmber.copy(alpha = 0.7f)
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
                                    color = emerald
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

                            if (currentItem.contacts.isNotEmpty()) {
                                // Birden fazla veli numarası varsa seçim çipleri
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
                                                    "WhatsApp PDF Gönder"
                                                } else {
                                                    "WhatsApp Mesaj Gönder"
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
                                        Text(
                                            text = "Atla",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = primaryText
                                        )
                                    }
                                }
                            } else {
                                // Numara eksik: kuyruk içinden anında ekle veya atla
                                Text(
                                    text = "Bu öğrenci için kayıtlı veli telefonu yok. Aşağıdan hemen ekleyebilir veya sonraki öğrenciye geçebilirsiniz.",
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
                                            onValueChange = {
                                                inlinePhoneInput = it
                                                inlinePhoneError = null
                                            },
                                            placeholder = { Text("05XX XXX XX XX", fontSize = 12.sp) },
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
                                                val clean = inlinePhoneInput.trim()
                                                if (!DirectWhatsAppHelper.isValidPhone(clean)) {
                                                    inlinePhoneError = "Geçersiz numara"
                                                    Toast.makeText(context, "Geçerli 10-11 haneli telefon girin.", Toast.LENGTH_SHORT).show()
                                                    return@Button
                                                }
                                                onSaveParentPhone(currentItem.studentId, null, clean, "Veli")
                                                inlinePhoneInput = ""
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
                        }
                    }

                    if (sendMode == BatchWhatsAppSendMode.PDF) {
                        Text(
                            text = "Not: PDF gönderiminde WhatsApp sürümüne göre kişi seçici açılabilir; doğrudan sohbet için 'Özet Metin' sekmesini de kullanabilirsiniz.",
                            fontSize = 10.5.sp,
                            lineHeight = 14.sp,
                            color = mutedText,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                    }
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
                        val hasPhone = item.contacts.isNotEmpty()
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = when {
                                isSelected -> emerald.copy(alpha = if (isDarkTheme) 0.22f else 0.11f)
                                isSent -> if (isDarkTheme) Color(0xFF0C1C18) else Color(0xFFF0FDF4)
                                else -> cardBg
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.4.dp else 1.dp,
                                color = when {
                                    isSelected -> emeraldLight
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
                                                    hasPhone -> emerald.copy(alpha = 0.16f)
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
                                                color = if (hasPhone) emeraldLight else BirizAmber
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
                                            text = if (hasPhone) {
                                                item.contacts.joinToString(" • ") { it.displayPhone }
                                            } else {
                                                "Telefon numarası eksik"
                                            },
                                            fontSize = 11.sp,
                                            color = if (hasPhone) secondaryText else BirizAmber,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when {
                                        isSent -> emeraldLight.copy(alpha = 0.18f)
                                        isSelected -> emerald
                                        hasPhone -> borderCol.copy(alpha = 0.45f)
                                        else -> BirizAmber.copy(alpha = 0.18f)
                                    }
                                ) {
                                    Text(
                                        text = when {
                                            isSent -> "Gönderildi"
                                            isSelected -> "Seçili"
                                            hasPhone -> "Hazır"
                                            else -> "Eksik"
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = when {
                                            isSelected && !isSent -> Color.White
                                            isSent -> if (isDarkTheme) Color(0xFF6EE7B7) else emerald
                                            hasPhone -> secondaryText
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
