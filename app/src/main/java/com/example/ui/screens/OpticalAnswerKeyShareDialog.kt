package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.Announcement
import com.example.data.model.AnnouncementTargetType
import com.example.data.model.ClassRoom
import com.example.data.model.OpticalAnswerKeyShareHelper
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.Student
import com.example.util.AnnouncementIdentityHelper
import com.example.util.OpticalReportPdfGenerator
import com.example.util.OpticalSheetPdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

/**
 * Cevap anahtarını WhatsApp/mesaj, PDF (paylaş/indir) veya Biriz Duyuruları (tüm sınıf veya
 * kişiye/belli kişilere özel) üzerinden sade ve profesyonel bir arayüzle paylaşan pencere.
 */
@Composable
fun OpticalAnswerKeyShareDialog(
    classRoom: ClassRoom,
    exam: OpticalExamDefinition,
    students: List<Student>,
    activeBooklet: String,
    isDarkTheme: Boolean,
    onPublishAnnouncement: (Announcement) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val surfaceColor = OpticalDesignTokens.cardSurface(isDarkTheme)
    val subtleSurface = OpticalDesignTokens.subtleFill(isDarkTheme)
    val borderColor = OpticalDesignTokens.cardBorder(isDarkTheme)
    val primaryAccent = if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
    val primaryContentColor = if (isDarkTheme) OpticalDesignTokens.NavyDeep else Color.White

    val filledBooklets = remember(exam) {
        OpticalAnswerKeyShareHelper.filledBooklets(exam)
    }
    var includeAllFilled by remember(exam.id, activeBooklet) {
        mutableStateOf(filledBooklets.size > 1)
    }
    val targetBooklets = remember(exam, activeBooklet, includeAllFilled) {
        OpticalAnswerKeyShareHelper.resolveTargetBooklets(
            exam = exam,
            activeBooklet = activeBooklet,
            includeAllFilled = includeAllFilled
        )
    }
    val classLabel = remember(classRoom.gradeLevel, classRoom.section) {
        "${classRoom.gradeLevel}/${classRoom.section}"
    }

    val whatsappText = remember(exam, classLabel, targetBooklets) {
        OpticalAnswerKeyShareHelper.buildShareText(
            exam = exam,
            classRoomName = classLabel,
            booklets = targetBooklets,
            whatsappMarkdown = true
        )
    }
    val plainAnnouncementText = remember(exam, classLabel, targetBooklets) {
        OpticalAnswerKeyShareHelper.buildShareText(
            exam = exam,
            classRoomName = classLabel,
            booklets = targetBooklets,
            whatsappMarkdown = false
        )
    }

    var showTextPreview by remember { mutableStateOf(false) }
    var isExportingPdf by remember { mutableStateOf(false) }

    // Biriz Duyuru Hedef Seçimi: Tüm Sınıf veya Kişiye / Belli Kişilere Özel
    var announcementTargetType by remember { mutableStateOf(AnnouncementTargetType.ALL_CLASS) }
    var selectedStudentIds by remember(exam.id) { mutableStateOf(emptySet<String>()) }
    var studentSearchQuery by remember { mutableStateOf("") }

    val filteredStudents = remember(students, studentSearchQuery) {
        val q = studentSearchQuery.trim().lowercase(Locale("tr", "TR"))
        if (q.isEmpty()) students
        else students.filter { st ->
            st.fullName.lowercase(Locale("tr", "TR")).contains(q) ||
                st.studentNumber.lowercase(Locale.US).contains(q)
        }
    }

    fun triggerPdf(shareOnly: Boolean) {
        if (isExportingPdf) return
        isExportingPdf = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    OpticalReportPdfGenerator.exportAnswerKeyPdf(
                        context = context,
                        classRoom = classRoom,
                        exam = exam,
                        targetBooklets = targetBooklets,
                        forShareOnly = shareOnly
                    )
                }.getOrNull()
            }
            isExportingPdf = false
            if (res == null) {
                Toast.makeText(context, "Cevap anahtarı PDF'i oluşturulamadı.", Toast.LENGTH_SHORT).show()
            } else if (shareOnly || !res.savedToDownloads) {
                OpticalSheetPdfGenerator.openSharePdfIntent(
                    context = context,
                    uri = res.uri,
                    chooserTitle = "Cevap Anahtarı PDF'ini Paylaş"
                )
            } else {
                Toast.makeText(
                    context,
                    "İndirilenler/BIRIZ klasörüne kaydedildi: ${res.fileName}",
                    Toast.LENGTH_LONG
                ).show()
                OpticalSheetPdfGenerator.openViewPdfIntent(context, res.uri)
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = surfaceColor,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("optical_answer_key_share_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Sade Üst Başlık
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(primaryAccent.copy(alpha = 0.11f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cevap Anahtarını Paylaş",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${exam.title} • ${targetBooklets.joinToString(", ")} Kitapçığı",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat")
                    }
                }

                // Kitapçık Seçimi (birden fazla kitapçık doluysa) + Önizleme Aç/Kapa
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (filledBooklets.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = subtleSurface,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier.padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                val singleSelected = !includeAllFilled
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { includeAllFilled = false }
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (singleSelected) primaryAccent else Color.Transparent,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(30.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                            Text(
                                                text = "Sadece $activeBooklet",
                                                color = if (singleSelected) primaryContentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 11.sp,
                                                fontWeight = if (singleSelected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { includeAllFilled = true }
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (!singleSelected) primaryAccent else Color.Transparent,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(30.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                            Text(
                                                text = "Tümü (${filledBooklets.joinToString("-")})",
                                                color = if (!singleSelected) primaryContentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 11.sp,
                                                fontWeight = if (!singleSelected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    TextButton(
                        onClick = { showTextPreview = !showTextPreview },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (showTextPreview) "Önizlemeyi Gizle" else "Önizle",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryAccent
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = if (showTextPreview) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = primaryAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = showTextPreview) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = subtleSurface,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = plainAnnouncementText,
                            fontSize = 11.sp,
                            lineHeight = 15.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 140.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(10.dp)
                        )
                    }
                }

                // 1. Hızlı Dış Paylaşım (WhatsApp / Mesaj & PDF) — tek sakin liste kartı
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = surfaceColor,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Satır A: WhatsApp / Mesaj & Kopyala
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 58.dp)
                                .clickable {
                                    OpticalSheetPdfGenerator.openShareTextIntent(
                                        context = context,
                                        subject = OpticalAnswerKeyShareHelper.buildAnnouncementTitle(exam),
                                        text = whatsappText,
                                        chooserTitle = "WhatsApp veya Mesaj ile Paylaş"
                                    )
                                }
                                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                                .testTag("optical_share_key_whatsapp_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(primaryAccent.copy(alpha = 0.09f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = null,
                                    tint = primaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "WhatsApp / Mesaj ile Gönder",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Düzenli soru-cevap listesi paylaş",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Cevap Anahtarı", whatsappText))
                                    Toast.makeText(context, "Cevap anahtarı panoya kopyalandı!", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.testTag("optical_copy_key_text_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Metni Kopyala",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = borderColor.copy(alpha = 0.65f))

                        // Satır B: PDF Paylaş & İndir
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 58.dp)
                                .clickable(enabled = !isExportingPdf) { triggerPdf(shareOnly = true) }
                                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                                .testTag("optical_share_key_pdf_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(primaryAccent.copy(alpha = 0.09f)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isExportingPdf) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = primaryAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = null,
                                        tint = primaryAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PDF Olarak Paylaş",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Yazdırılabilir A4 cevap anahtarı belgesi",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { triggerPdf(shareOnly = false) },
                                enabled = !isExportingPdf,
                                modifier = Modifier.testTag("optical_download_key_pdf_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = "PDF İndir",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // 2. Biriz Duyurusu — Tüm Sınıf veya Kişiye / Belli Kişilere Özel
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = surfaceColor,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(primaryAccent.copy(alpha = 0.09f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Campaign,
                                    contentDescription = null,
                                    tint = primaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Biriz Duyurularında Paylaş",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Tüm sınıfa veya seçtiğiniz öğrencilere gönderin",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Hedef Kitle Anahtarı (Tüm Sınıf | Kişiye / Gruba Özel)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = subtleSurface,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                val isAll = announcementTargetType == AnnouncementTargetType.ALL_CLASS
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { announcementTargetType = AnnouncementTargetType.ALL_CLASS }
                                        .testTag("optical_share_target_all_button")
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (isAll) primaryAccent else Color.Transparent,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                            Text(
                                                text = "Tüm Sınıf",
                                                color = if (isAll) primaryContentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isAll) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { announcementTargetType = AnnouncementTargetType.SPECIFIC_STUDENTS }
                                        .testTag("optical_share_target_specific_button")
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (!isAll) primaryAccent else Color.Transparent,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                            val label = if (selectedStudentIds.isNotEmpty()) {
                                                "Kişiye Özel (${selectedStudentIds.size})"
                                            } else {
                                                "Kişiye / Gruba Özel"
                                            }
                                            Text(
                                                text = label,
                                                color = if (!isAll) primaryContentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (!isAll) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Kişiye / Belli Kişilere Özel Öğrenci Seçim Listesi
                        AnimatedVisibility(visible = announcementTargetType == AnnouncementTargetType.SPECIFIC_STUDENTS) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = studentSearchQuery,
                                        onValueChange = { studentSearchQuery = it },
                                        placeholder = { Text("Öğrenci ara (ad veya no)...", fontSize = 11.5.sp) },
                                        leadingIcon = {
                                            Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("optical_share_student_search_input")
                                    )
                                    TextButton(
                                        onClick = {
                                            selectedStudentIds = if (selectedStudentIds.size == students.size && students.isNotEmpty()) {
                                                emptySet()
                                            } else {
                                                students.map { it.id }.toSet()
                                            }
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = if (selectedStudentIds.size == students.size && students.isNotEmpty()) "Temizle" else "Tümü",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = primaryAccent
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = subtleSurface,
                                    border = BorderStroke(1.dp, borderColor),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (filteredStudents.isEmpty()) {
                                        Text(
                                            text = if (students.isEmpty()) {
                                                "Sınıfta henüz kayıtlı öğrenci bulunmuyor."
                                            } else {
                                                "Aramanızla eşleşen öğrenci bulunamadı."
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    } else {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 168.dp)
                                                .verticalScroll(rememberScrollState())
                                        ) {
                                            filteredStudents.forEachIndexed { idx, st ->
                                                val isChecked = st.id in selectedStudentIds
                                                if (idx > 0) {
                                                    HorizontalDivider(color = borderColor.copy(alpha = 0.45f))
                                                }
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 48.dp)
                                                        .clickable {
                                                            selectedStudentIds = if (isChecked) {
                                                                selectedStudentIds - st.id
                                                            } else {
                                                                selectedStudentIds + st.id
                                                            }
                                                        }
                                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                                        .testTag("optical_share_student_row_${st.id}"),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Checkbox(
                                                        checked = isChecked,
                                                        onCheckedChange = null
                                                    )
                                                    Text(
                                                        text = if (st.studentNumber.isNotBlank()) {
                                                            "${st.studentNumber} • ${st.fullName}"
                                                        } else {
                                                            st.fullName
                                                        },
                                                        fontSize = 12.5.sp,
                                                        fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Normal,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val canPublish = announcementTargetType == AnnouncementTargetType.ALL_CLASS ||
                            selectedStudentIds.isNotEmpty()
                        val publishLabel = when {
                            announcementTargetType == AnnouncementTargetType.ALL_CLASS ->
                                "Tüm Sınıfa Duyuru Yayınla"
                            selectedStudentIds.isEmpty() ->
                                "Gönderilecek Öğrenci Seçiniz"
                            selectedStudentIds.size == 1 ->
                                "Seçili 1 Kişiye Özel Yayınla"
                            else ->
                                "Seçili ${selectedStudentIds.size} Kişiye Yayınla"
                        }

                        Button(
                            onClick = {
                                val targetIds = if (announcementTargetType == AnnouncementTargetType.SPECIFIC_STUDENTS) {
                                    selectedStudentIds.toList()
                                } else {
                                    emptyList()
                                }
                                val targetNames = if (announcementTargetType == AnnouncementTargetType.SPECIFIC_STUDENTS) {
                                    OpticalAnswerKeyShareHelper.buildTargetStudentDisplayNames(students, selectedStudentIds)
                                } else {
                                    emptyList()
                                }
                                val allParentNames = AnnouncementIdentityHelper.formatExpectedRecipientsForAnnouncement(
                                    targetType = announcementTargetType,
                                    targetStudentIds = targetIds,
                                    allStudents = students
                                )
                                val now = System.currentTimeMillis()
                                val ann = Announcement(
                                    id = UUID.randomUUID().toString(),
                                    classId = classRoom.id,
                                    title = OpticalAnswerKeyShareHelper.buildAnnouncementTitle(exam),
                                    content = plainAnnouncementText,
                                    targetType = announcementTargetType,
                                    targetStudentIds = targetIds,
                                    targetStudentNames = targetNames,
                                    poll = null,
                                    createdAt = now,
                                    updatedAt = now,
                                    isEdited = false,
                                    deliveredToParentNames = allParentNames,
                                    readReceipts = emptyMap()
                                )
                                onPublishAnnouncement(ann)
                                val successMsg = if (announcementTargetType == AnnouncementTargetType.ALL_CLASS) {
                                    "Cevap anahtarı Biriz Duyurularında yayınlandı!"
                                } else {
                                    "Cevap anahtarı seçilen ${selectedStudentIds.size} öğrenciye özel yayınlandı!"
                                }
                                Toast.makeText(context, successMsg, Toast.LENGTH_SHORT).show()
                                onDismiss()
                            },
                            enabled = canPublish,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryAccent,
                                contentColor = primaryContentColor
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("optical_publish_key_announcement_button")
                        ) {
                            Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(publishLabel, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }
    }
}
