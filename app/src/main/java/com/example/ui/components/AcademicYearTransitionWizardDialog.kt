package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ClassRoom
import com.example.data.model.Student
import com.example.ui.screens.CommDesignTokens
import com.example.ui.screens.CommGradientActionButton
import com.example.ui.screens.CommGradientDialogHeader
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkSurfaceGlass
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.AcademicYearTransitionHelper
import com.example.util.StudentReportCardPdfHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 3 Adımlı Yeni Eğitim Yılına Geçiş Sihirbazı (Örn. 3/A → 4/A).
 * Öğrenci listesi, bağlı veliler, kitap envanteri ve Kişisel Soru Bankası korunur;
 * önce PDF arşivleme imkânı sunulur, ardından seçilen dönem sayaçları güvenle sıfırlanır.
 */
@Composable
fun AcademicYearTransitionWizardDialog(
    classRoom: ClassRoom,
    students: List<Student>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirmTransition: (
        plan: AcademicYearTransitionHelper.TransitionPlan,
        onFinished: (Boolean, String) -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var step by remember { mutableIntStateOf(1) }
    val suggestedGrade = remember(classRoom.gradeLevel) {
        AcademicYearTransitionHelper.suggestNextGradeLevel(classRoom.gradeLevel)
    }
    var targetGrade by remember(suggestedGrade) {
        mutableStateOf(suggestedGrade.toString())
    }
    var targetSection by remember {
        mutableStateOf(AcademicYearTransitionHelper.normalizeSection(classRoom.section))
    }
    var resetStars by remember { mutableStateOf(true) }
    var resetReading by remember { mutableStateOf(true) }
    var resetQuizzes by remember { mutableStateOf(true) }
    var resetAnnouncements by remember { mutableStateOf(false) }

    var archiveExported by remember { mutableStateOf(false) }
    var isExportingPdf by remember { mutableStateOf(false) }
    var safetyConfirmed by remember { mutableStateOf(false) }
    var isExecuting by remember { mutableStateOf(false) }

    val plan = remember(
        classRoom, students, targetGrade, targetSection,
        resetStars, resetReading, resetQuizzes, resetAnnouncements
    ) {
        AcademicYearTransitionHelper.buildTransitionPlan(
            classRoom = classRoom,
            students = students,
            targetGradeLevel = AcademicYearTransitionHelper.parseGradeLevel(targetGrade, suggestedGrade),
            targetSection = targetSection,
            resetStars = resetStars,
            resetReadingHistory = resetReading,
            resetDailyQuizzes = resetQuizzes,
            resetAnnouncements = resetAnnouncements
        )
    }

    val surfaceBg = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White
    val borderCol = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val innerBg = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)

    Dialog(
        onDismissRequest = { if (!isExecuting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 520.dp)
                .testTag("academic_year_transition_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Yeni Eğitim Yılına Geçiş",
                    subtitle = "Adım $step / 3 • ${plan.currentLabel} → ${plan.targetLabel}",
                    icon = Icons.Default.School,
                    gradient = CommDesignTokens.violetGradient(isDarkTheme),
                    onDismiss = { if (!isExecuting) onDismiss() }
                )

                // 3 Adımlı İlerleme Çubuğu
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (1..3).forEach { s ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (s <= step) Color(0xFF7C3AED)
                                    else borderCol.copy(alpha = 0.6f)
                                )
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .padding(18.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                when (step) {
                    1 -> {
                        // ADIM 1: Hedef Kademe & Şube + Korunan Veriler
                        Text(
                            text = "1. Yeni Sınıf ve Şubeyi Belirleyin",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText
                        )

                        val gradeChips = listOf("1", "2", "3", "4", "5", "6", "7", "8")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            gradeChips.forEach { g ->
                                FilterChip(
                                    selected = targetGrade == g,
                                    onClick = { targetGrade = g },
                                    label = { Text("$g. Sınıf", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = targetGrade,
                                onValueChange = { raw -> targetGrade = raw.filter { it.isDigit() }.take(2) },
                                label = { Text("Yeni Sınıf (1–12)", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("transition_target_grade_input")
                            )
                            OutlinedTextField(
                                value = targetSection,
                                onValueChange = { targetSection = it.uppercase().take(4) },
                                label = { Text("Şube", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("transition_target_section_input")
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = BirizSuccess.copy(alpha = if (isDarkTheme) 0.14f else 0.08f),
                            border = BorderStroke(1.dp, BirizSuccess.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = BirizSuccess,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Otomatik Korunacak Verileriniz",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = BirizSuccess
                                    )
                                }
                                plan.preservedSummaryItems().forEach { item ->
                                    Text(
                                        text = "✓ $item",
                                        fontSize = 11.5.sp,
                                        color = primaryText
                                    )
                                }
                            }
                        }
                    }

                    2 -> {
                        // ADIM 2: Dönem Sonu Arşivi (PDF Karneler) & Sıfırlanacak Sayaçlar
                        Text(
                            text = "2. Dönem Sonu Arşivini Alın & Sayaçları Seçin",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText
                        )

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF0EA5E9).copy(alpha = if (isDarkTheme) 0.16f else 0.09f),
                            border = BorderStroke(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "📄 Önce Tüm Sınıfın PDF Karnesini Arşivleyin",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color(0xFF38BDF8) else BirizNavyPrimary
                                )
                                Text(
                                    text = "Sıfırlamadan önce tüm öğrencilerin yıldız, okuma ve Günün Soruları gelişim karnelerini tek PDF olarak Google Drive'a veya kendinize kaydedebilirsiniz.",
                                    fontSize = 11.5.sp,
                                    color = secondaryText,
                                    lineHeight = 16.sp
                                )
                                Button(
                                    onClick = {
                                        if (students.isEmpty()) {
                                            Toast.makeText(context, "Arşivlenecek öğrenci bulunamadı.", Toast.LENGTH_SHORT).show()
                                            return@Button
                                        }
                                        scope.launch {
                                            isExportingPdf = true
                                            val uri = withContext(Dispatchers.IO) {
                                                runCatching {
                                                    StudentReportCardPdfHelper.exportClassReportCardsPdf(
                                                        context = context,
                                                        classRoom = classRoom,
                                                        students = students
                                                    )
                                                }.getOrNull()
                                            }
                                            isExportingPdf = false
                                            if (uri != null) {
                                                archiveExported = true
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/pdf"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    putExtra(
                                                        Intent.EXTRA_SUBJECT,
                                                        "${plan.currentLabel} Dönem Sonu Öğrenci Gelişim Karneleri Arşivi"
                                                    )
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(
                                                    Intent.createChooser(shareIntent, "Dönem Sonu Arşivini Kaydet / Paylaş")
                                                )
                                            } else {
                                                Toast.makeText(context, "PDF arşivi oluşturulamadı.", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    enabled = !isExportingPdf,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (archiveExported) BirizSuccess else Color(0xFF0284C7)
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("transition_export_archive_pdf_button")
                                ) {
                                    if (isExportingPdf) {
                                        CircularProgressIndicator(
                                            color = Color.White,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Arşiv PDF Hazırlanıyor...", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    } else {
                                        Icon(
                                            imageVector = if (archiveExported) Icons.Default.CheckCircle else Icons.Default.PictureAsPdf,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (archiveExported) "Arşiv PDF Oluşturuldu (Tekrar İndir)" else "Tüm Sınıf Karnelerini PDF Arşivle",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = innerBg,
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Yeni Yıl İçin Sıfırlanacak Sayaçlar",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryText
                                )
                                TransitionToggleRow(
                                    title = "Yıldız Kayıtlarını Sıfırla",
                                    subtitle = "Yeni yıla tüm öğrenciler 0 yıldızla başlar",
                                    checked = resetStars,
                                    onCheckedChange = { resetStars = it },
                                    primaryText = primaryText,
                                    secondaryText = secondaryText
                                )
                                TransitionToggleRow(
                                    title = "Okuma Geçmişini Sıfırla",
                                    subtitle = "Kitap envanteri korunur, ödünç kitaplar rafa döner",
                                    checked = resetReading,
                                    onCheckedChange = { resetReading = it },
                                    primaryText = primaryText,
                                    secondaryText = secondaryText
                                )
                                TransitionToggleRow(
                                    title = "Eski Günün Sorularını Temizle",
                                    subtitle = "Kişisel Soru Bankanızdaki kayıtlı sorular korunur",
                                    checked = resetQuizzes,
                                    onCheckedChange = { resetQuizzes = it },
                                    primaryText = primaryText,
                                    secondaryText = secondaryText
                                )
                                TransitionToggleRow(
                                    title = "Eski Duyuruları Temizle (İsteğe Bağlı)",
                                    subtitle = "Önceki eğitim yılı duyurularını kaldırır",
                                    checked = resetAnnouncements,
                                    onCheckedChange = { resetAnnouncements = it },
                                    primaryText = primaryText,
                                    secondaryText = secondaryText
                                )
                            }
                        }
                    }

                    else -> {
                        // ADIM 3: Güvenli Onay & Uygulama
                        Text(
                            text = "3. Son Kontrol ve Güvenli Onay",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText
                        )

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = BirizAmber.copy(alpha = if (isDarkTheme) 0.14f else 0.10f),
                            border = BorderStroke(1.dp, BirizAmber.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = BirizAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Geçiş Özeti: ${plan.currentLabel} → ${plan.targetLabel}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                                    )
                                }
                                val resets = plan.resetSummaryItems()
                                if (resets.isEmpty()) {
                                    Text(
                                        text = "• Yalnızca sınıf adı ${plan.targetLabel} olarak güncellenecek, hiçbir geçmiş veri silinmeyecektir.",
                                        fontSize = 12.sp,
                                        color = primaryText
                                    )
                                } else {
                                    resets.forEach { line ->
                                        Text(text = "• $line", fontSize = 12.sp, color = primaryText)
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "✓ ${plan.studentCount} öğrenci ve ${plan.linkedParentCount} bağlı veli hesabı aynı kodlarla kesintisiz devam edecektir.",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BirizSuccess
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = safetyConfirmed,
                                onCheckedChange = { safetyConfirmed = it },
                                modifier = Modifier.testTag("transition_confirm_checkbox")
                            )
                            Text(
                                text = "Dönem sonu kontrolümü yaptım; ${plan.currentLabel} → ${plan.targetLabel} yeni eğitim yılına geçişi onaylıyorum.",
                                fontSize = 12.sp,
                                color = primaryText,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }

                // Adım Navigasyon Butonları (48.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (step > 1) {
                        OutlinedButton(
                            onClick = { step -= 1 },
                            enabled = !isExecuting,
                            shape = RoundedCornerShape(13.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(0.8f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Geri", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onDismiss,
                            enabled = !isExecuting,
                            shape = RoundedCornerShape(13.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(0.8f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Vazgeç", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (step < 3) {
                        CommGradientActionButton(
                            text = "Devam Et",
                            icon = null,
                            gradient = CommDesignTokens.violetGradient(isDarkTheme),
                            onClick = { step += 1 },
                            enabled = plan.isValid,
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("transition_next_step_button")
                        )
                    } else {
                        Button(
                            onClick = {
                                isExecuting = true
                                onConfirmTransition(plan) { success, msg ->
                                    isExecuting = false
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                    if (success) onDismiss()
                                }
                            },
                            enabled = safetyConfirmed && plan.isValid && !isExecuting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (plan.resetSummaryItems().isNotEmpty()) BirizError else BirizSuccess
                            ),
                            shape = RoundedCornerShape(13.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1.4f)
                                .heightIn(min = 48.dp)
                                .testTag("transition_execute_button")
                        ) {
                            if (isExecuting) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Geçiş Yapılıyor...", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Text("Yeni Yıla Geç (${plan.targetLabel})", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
                }
            }
        }
    }
}

@Composable
private fun TransitionToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    primaryText: Color,
    secondaryText: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = primaryText)
            Text(text = subtitle, fontSize = 10.5.sp, color = secondaryText)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
