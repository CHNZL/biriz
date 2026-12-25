package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import java.util.UUID

/**
 * Cevap anahtarını WhatsApp/mesaj, PDF (paylaş/indir) veya Biriz Duyuruları üzerinden
 * paylaşmayı sağlayan çok kanallı paylaşım penceresi.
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
    val borderColor = OpticalDesignTokens.cardBorder(isDarkTheme)
    val navy = OpticalDesignTokens.Navy
    val turquoise = OpticalDesignTokens.Turquoise
    val emerald = OpticalDesignTokens.Emerald
    val rose = OpticalDesignTokens.Rose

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

    var isExportingPdf by remember { mutableStateOf(false) }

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
            shape = RoundedCornerShape(22.dp),
            color = surfaceColor,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("optical_answer_key_share_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Başlık
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background((if (isDarkTheme) turquoise else navy).copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = if (isDarkTheme) turquoise else navy,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cevap Anahtarını Paylaş",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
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

                // Birden fazla kitapçık doluysa kapsam seçimi
                if (filledBooklets.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val singleSelected = !includeAllFilled
                        Surface(
                            onClick = { includeAllFilled = false },
                            shape = RoundedCornerShape(10.dp),
                            color = if (singleSelected) {
                                if (isDarkTheme) turquoise else navy
                            } else OpticalDesignTokens.subtleFill(isDarkTheme),
                            border = BorderStroke(1.dp, if (singleSelected) Color.Transparent else borderColor),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                Text(
                                    text = "Sadece $activeBooklet Kitapçığı",
                                    color = if (singleSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            onClick = { includeAllFilled = true },
                            shape = RoundedCornerShape(10.dp),
                            color = if (!singleSelected) {
                                if (isDarkTheme) turquoise else navy
                            } else OpticalDesignTokens.subtleFill(isDarkTheme),
                            border = BorderStroke(1.dp, if (!singleSelected) Color.Transparent else borderColor),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                Text(
                                    text = "Tümü (${filledBooklets.joinToString("-")})",
                                    color = if (!singleSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Kısa Metin Önizlemesi
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = OpticalDesignTokens.subtleFill(isDarkTheme),
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = plainAnnouncementText,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 128.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    )
                }

                // 1. WhatsApp / Mesaj & Kopyala
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = emerald.copy(alpha = if (isDarkTheme) 0.14f else 0.07f),
                    border = BorderStroke(1.dp, emerald.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "WhatsApp / Mesaj Uygulamaları",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            color = emerald
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    OpticalSheetPdfGenerator.openShareTextIntent(
                                        context = context,
                                        subject = OpticalAnswerKeyShareHelper.buildAnnouncementTitle(exam),
                                        text = whatsappText,
                                        chooserTitle = "WhatsApp veya Mesaj ile Paylaş"
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = emerald),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .heightIn(min = 48.dp)
                                    .testTag("optical_share_key_whatsapp_button")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("WhatsApp / Paylaş", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Cevap Anahtarı", whatsappText))
                                    Toast.makeText(context, "Cevap anahtarı panoya kopyalandı!", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .heightIn(min = 48.dp)
                                    .testTag("optical_copy_key_text_button")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Kopyala", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                }

                // 2. PDF Olarak Paylaş / İndir
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = rose.copy(alpha = if (isDarkTheme) 0.14f else 0.06f),
                    border = BorderStroke(1.dp, rose.copy(alpha = 0.32f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "PDF Belgesi (Yazdır veya Dosya Gönder)",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.5.sp,
                            color = rose
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { triggerPdf(shareOnly = true) },
                                enabled = !isExportingPdf,
                                colors = ButtonDefaults.buttonColors(containerColor = rose),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("optical_share_key_pdf_button")
                            ) {
                                if (isExportingPdf) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, color = Color.White, modifier = Modifier.size(16.dp))
                                } else {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("PDF Paylaş", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = { triggerPdf(shareOnly = false) },
                                enabled = !isExportingPdf,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("optical_download_key_pdf_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("PDF İndir", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                }

                // 3. Biriz Duyurularında Yayınla
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = (if (isDarkTheme) turquoise else navy).copy(alpha = if (isDarkTheme) 0.16f else 0.07f),
                    border = BorderStroke(1.dp, (if (isDarkTheme) turquoise else navy).copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Biriz Sınıf Duyuruları",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp,
                                color = if (isDarkTheme) turquoise else navy
                            )
                            Text(
                                text = "Tüm sınıf velilerinin duyurular akışında hemen paylaşılır.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                val allParentNames = AnnouncementIdentityHelper.formatExpectedRecipientsForAnnouncement(
                                    targetType = AnnouncementTargetType.ALL_CLASS,
                                    targetStudentIds = emptyList(),
                                    allStudents = students
                                )
                                val now = System.currentTimeMillis()
                                val ann = Announcement(
                                    id = UUID.randomUUID().toString(),
                                    classId = classRoom.id,
                                    title = OpticalAnswerKeyShareHelper.buildAnnouncementTitle(exam),
                                    content = plainAnnouncementText,
                                    targetType = AnnouncementTargetType.ALL_CLASS,
                                    targetStudentIds = emptyList(),
                                    targetStudentNames = emptyList(),
                                    poll = null,
                                    createdAt = now,
                                    updatedAt = now,
                                    isEdited = false,
                                    deliveredToParentNames = allParentNames,
                                    readReceipts = emptyMap()
                                )
                                onPublishAnnouncement(ann)
                                Toast.makeText(
                                    context,
                                    "Cevap anahtarı Biriz Duyurularında yayınlandı!",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDarkTheme) turquoise else navy
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("optical_publish_key_announcement_button")
                        ) {
                            Icon(Icons.Default.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Biriz Duyurularında Yayınla", fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp)
                        }
                    }
                }
            }
        }
    }
}
