package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizSubmission
import com.example.data.model.StarCategory
import com.example.data.model.Student
import com.example.util.DailyQuizAnalyticsHelper
import com.example.util.DailyQuizPersistenceHelper
import java.util.UUID

/**
 * Öğretmen Paneli -> Ders -> Günün Soruları Ana Ekranı.
 * 3 alt bölüm sunar:
 * 1) Sorular & Planla (Bugün, ileri tarihli planlananlar ve geçmiş paketler)
 * 2) Günlük Rapor (Çözenler / Çözmeyenler / Soru bazlı zorlanma analizi)
 * 3) Genel Başarı (Tüm sınıfın tek sayfada kategori bazlı birikimli başarı haritası)
 */
@Composable
fun TeacherDailyQuizSubScreen(
    classId: String,
    teacherName: String,
    students: List<Student>,
    isDarkTheme: Boolean
) {
    val context = LocalContext.current

    var quizzes by remember(classId) {
        mutableStateOf(DailyQuizPersistenceHelper.loadQuizzes(context, classId))
    }
    var submissions by remember(classId) {
        mutableStateOf(DailyQuizPersistenceHelper.loadSubmissions(context, classId))
    }

    // Firestore gerçek zamanlı dinleyicileri
    DisposableEffect(classId) {
        val quizReg = DailyQuizPersistenceHelper.observeFirestoreQuizzes(context, classId) { updated ->
            quizzes = updated
        }
        val subReg = DailyQuizPersistenceHelper.observeFirestoreSubmissions(context, classId) { updated ->
            submissions = updated
        }
        onDispose {
            quizReg?.remove()
            subReg?.remove()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Sorular & Planla, 1: Günlük Rapor, 2: Genel Başarı
    var editorQuiz by remember { mutableStateOf<DailyQuiz?>(null) }
    var isEditorOpen by remember { mutableStateOf(false) }
    var deleteConfirmQuiz by remember { mutableStateOf<DailyQuiz?>(null) }
    var selectedReportQuizId by remember { mutableStateOf<String?>(null) }
    var selectedStudentMastery by remember { mutableStateOf<DailyQuizAnalyticsHelper.StudentMasterySummary?>(null) }

    // Tam ekran soru düzenleyici açıksa onu göster
    if (isEditorOpen) {
        TeacherDailyQuizEditorScreen(
            classId = classId,
            teacherName = teacherName,
            initialQuiz = editorQuiz,
            isDarkTheme = isDarkTheme,
            onDismiss = {
                isEditorOpen = false
                editorQuiz = null
            },
            onSave = { savedQuiz, pendingAssets ->
                quizzes = DailyQuizPersistenceHelper.saveQuiz(context, classId, savedQuiz, pendingAssets)
                isEditorOpen = false
                editorQuiz = null
                val status = DailyQuizAnalyticsHelper.getQuizLifecycleStatus(savedQuiz.publishDateKey)
                val msg = if (status == DailyQuizAnalyticsHelper.QuizLifecycleStatus.SCHEDULED) {
                    "📅 İleri tarih (${DailyQuizAnalyticsHelper.formatDateKeyForDisplay(savedQuiz.publishDateKey)}) için planlandı!"
                } else {
                    "⭐ Günün Yıldızlı Soruları yayınlandı!"
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        )
        return
    }

    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Üst Alt-Sekme Çubuğu
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabs = listOf(
                Triple(0, "Sorular & Planla", Icons.Default.Quiz),
                Triple(1, "Günlük Rapor", Icons.Default.Assessment),
                Triple(2, "Genel Başarı", Icons.Default.Insights)
            )
            tabs.forEach { (idx, label, icon) ->
                val active = selectedTab == idx
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) Color(0xFF0EA5E9) else cardBg,
                    border = BorderStroke(1.dp, if (active) Color(0xFF0EA5E9) else borderCol),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .testTag("teacher_daily_quiz_tab_$idx")
                        .clickable { selectedTab = idx }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (active) Color.White else textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color.White else textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> TeacherQuizListSection(
                quizzes = quizzes,
                submissions = submissions,
                totalStudents = students.size,
                isDarkTheme = isDarkTheme,
                onCreateNew = {
                    editorQuiz = null
                    isEditorOpen = true
                },
                onEditQuiz = { quiz ->
                    editorQuiz = quiz
                    isEditorOpen = true
                },
                onDuplicateQuiz = { quiz ->
                    editorQuiz = quiz.copy(
                        id = "dq_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                        title = "${quiz.title} (Kopya)",
                        publishDateKey = DailyQuizAnalyticsHelper.todayDateKey(),
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis()
                    )
                    isEditorOpen = true
                },
                onOpenReport = { quiz ->
                    selectedReportQuizId = quiz.id
                    selectedTab = 1
                },
                onDeleteQuiz = { quiz ->
                    deleteConfirmQuiz = quiz
                }
            )

            1 -> TeacherDailyReportSection(
                quizzes = quizzes,
                students = students,
                submissions = submissions,
                selectedQuizId = selectedReportQuizId,
                onSelectQuizId = { selectedReportQuizId = it },
                isDarkTheme = isDarkTheme
            )

            2 -> TeacherClassMasterySection(
                quizzes = quizzes,
                students = students,
                submissions = submissions,
                isDarkTheme = isDarkTheme,
                onSelectStudent = { selectedStudentMastery = it }
            )
        }
    }

    // Silme Onayı
    val toDelete = deleteConfirmQuiz
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteConfirmQuiz = null },
            title = { Text("Soru Paketini Sil", fontWeight = FontWeight.Bold) },
            text = {
                Text("\"${toDelete.title}\" paketi silinecektir. Daha önce kazanılan öğrenci yıldızları korunur. Devam etmek istiyor musunuz?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        quizzes = DailyQuizPersistenceHelper.deleteQuiz(context, classId, toDelete.id)
                        deleteConfirmQuiz = null
                        Toast.makeText(context, "Soru paketi silindi.", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) {
                    Text("Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmQuiz = null }) { Text("Vazgeç") }
            }
        )
    }

    // Öğrenci Kişisel Birikimli Başarı Karnesi Diyaloğu
    val detailStudent = selectedStudentMastery
    if (detailStudent != null) {
        StudentMasteryDetailDialog(
            summary = detailStudent,
            isDarkTheme = isDarkTheme,
            onDismiss = { selectedStudentMastery = null }
        )
    }
}

@Composable
private fun TeacherQuizListSection(
    quizzes: List<DailyQuiz>,
    submissions: List<DailyQuizSubmission>,
    totalStudents: Int,
    isDarkTheme: Boolean,
    onCreateNew: () -> Unit,
    onEditQuiz: (DailyQuiz) -> Unit,
    onDuplicateQuiz: (DailyQuiz) -> Unit,
    onOpenReport: (DailyQuiz) -> Unit,
    onDeleteQuiz: (DailyQuiz) -> Unit
) {
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val todayKey = remember { DailyQuizAnalyticsHelper.todayDateKey() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        // Yeni Soru Paketi Oluşturma Butonu
        item {
            Button(
                onClick = onCreateNew,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("create_daily_quiz_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Yeni Günün Soruları Hazırla / Planla",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (quizzes.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.dp, borderCol)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Henüz Günün Sorusu Hazırlanmadı",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                        Text(
                            text = "Bugün veya ileri bir tarih için fotoğraf ve ses destekli sorular hazırlayın; öğrenciler çözdükçe ders kategorilerine yıldızlar otomatik işlensin.",
                            fontSize = 12.sp,
                            color = textSecondary
                        )
                    }
                }
            }
        } else {
            items(quizzes, key = { it.id }) { quiz ->
                val status = DailyQuizAnalyticsHelper.getQuizLifecycleStatus(quiz.publishDateKey, todayKey)
                val statusColor = when (status) {
                    DailyQuizAnalyticsHelper.QuizLifecycleStatus.ACTIVE_TODAY -> Color(0xFF10B981)
                    DailyQuizAnalyticsHelper.QuizLifecycleStatus.SCHEDULED -> Color(0xFF0EA5E9)
                    DailyQuizAnalyticsHelper.QuizLifecycleStatus.PAST -> Color(0xFF64748B)
                }
                val solvedCount = submissions.count { it.quizId == quiz.id }
                val hasImages = quiz.questions.any { q -> q.imageMediaId != null || q.options.any { it.imageMediaId != null } }
                val hasAudio = quiz.questions.any { q -> q.audioMediaId != null || q.options.any { it.audioMediaId != null } }
                val distinctCats = quiz.questions.map { StarCategory.findById(it.categoryId) }.distinctBy { it.id }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = statusColor.copy(alpha = 0.14f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (status == DailyQuizAnalyticsHelper.QuizLifecycleStatus.SCHEDULED) {
                                            Icons.Default.Schedule
                                        } else Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        tint = statusColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "${DailyQuizAnalyticsHelper.formatDateKeyForDisplay(quiz.publishDateKey)} • ${status.label}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor
                                    )
                                }
                            }
                            Text(
                                text = "$solvedCount / $totalStudents Çözdü",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (solvedCount > 0) Color(0xFF10B981) else textSecondary
                            )
                        }

                        Text(
                            text = quiz.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )

                        // Bilgi rozetleri: Soru sayısı, Yıldız, Bonus, Görsel, Ses
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            InfoPill("${quiz.questions.size} Soru", Color(0xFF6366F1), isDarkTheme)
                            InfoPill("Maks. ${quiz.maxEarnableStars} ⭐", Color(0xFFF59E0B), isDarkTheme)
                            if (quiz.bonusEnabled && quiz.bonusStars > 0) {
                                InfoPill("+${quiz.bonusStars} Tam Puan Bonusu", Color(0xFF10B981), isDarkTheme)
                            }
                            if (hasImages) InfoPill("Görselli", Color(0xFF0EA5E9), isDarkTheme)
                            if (hasAudio) InfoPill("Sesli", Color(0xFFEC4899), isDarkTheme)
                        }

                        // Kategori etiketleri
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            distinctCats.forEach { cat ->
                                val c = Color(cat.colorHex)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = c.copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = cat.name,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = c,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = borderCol)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = { onOpenReport(quiz) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Rapor", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onEditQuiz(quiz) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Düzenle", modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Düzenle", fontSize = 12.sp)
                            }
                            IconButton(
                                onClick = { onDuplicateQuiz(quiz) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Kopyala",
                                    tint = textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteQuiz(quiz) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Sil",
                                    tint = Color(0xFFEF4444),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TeacherDailyReportSection(
    quizzes: List<DailyQuiz>,
    students: List<Student>,
    submissions: List<DailyQuizSubmission>,
    selectedQuizId: String?,
    onSelectQuizId: (String) -> Unit,
    isDarkTheme: Boolean
) {
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    if (quizzes.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Rapor görüntülemek için önce bir Günün Sorusu paketi oluşturun.", color = textSecondary, fontSize = 13.sp)
        }
        return
    }

    val activeQuiz = quizzes.firstOrNull { it.id == selectedQuizId } ?: quizzes.first()
    val report = remember(activeQuiz, students, submissions) {
        DailyQuizAnalyticsHelper.computeDailyQuizReport(activeQuiz, students, submissions)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        // Quiz Seçici Şeridi
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quizzes.forEach { q ->
                    val selected = q.id == activeQuiz.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectQuizId(q.id) },
                        label = {
                            Text(
                                text = "${DailyQuizAnalyticsHelper.formatDateKeyForDisplay(q.publishDateKey)} • ${q.title}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 12.sp
                            )
                        }
                    )
                }
            }
        }

        // KPI Kartları
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricBox(
                    title = "Katılım",
                    value = "${report.solvedSubmissions.size}/${report.totalStudents}",
                    sub = "%${report.participationPercent}",
                    accent = Color(0xFF0EA5E9),
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    title = "Başarı Ort.",
                    value = "%${report.averageAccuracyPercent}",
                    sub = "${report.fullScoreCount} tam puan",
                    accent = Color(0xFF10B981),
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    title = "Yıldız",
                    value = "${report.totalStarsDistributed} ⭐",
                    sub = "dağıtıldı",
                    accent = Color(0xFFF59E0B),
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Soru Bazlı Zorlanma Analizi
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                border = BorderStroke(1.dp, borderCol)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Soru Bazlı Doğruluk Analizi",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary
                    )
                    report.questionStats.forEach { qs ->
                        val cat = StarCategory.findById(qs.question.categoryId)
                        val barColor = when {
                            qs.totalAnswered == 0 -> Color(0xFF94A3B8)
                            qs.accuracyPercent >= 80 -> Color(0xFF10B981)
                            qs.accuracyPercent >= 55 -> Color(0xFFF59E0B)
                            else -> Color(0xFFEF4444)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${qs.questionIndex + 1}. Soru (${cat.name})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                                Text(
                                    text = if (qs.totalAnswered == 0) "Henüz yanıt yok"
                                    else "${qs.correctCount}D / ${qs.wrongCount}Y (%${qs.accuracyPercent})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = barColor
                                )
                            }
                            if (qs.question.prompt.isNotBlank()) {
                                Text(
                                    text = qs.question.prompt,
                                    fontSize = 11.sp,
                                    color = textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            LinearProgressIndicator(
                                progress = { if (qs.totalAnswered > 0) qs.accuracyPercent / 100f else 0f },
                                color = barColor,
                                trackColor = barColor.copy(alpha = 0.15f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        }
                    }
                }
            }
        }

        // Çözen Öğrenciler
        item {
            Text(
                text = "✅ Çözen Öğrenciler (${report.solvedSubmissions.size})",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary
            )
        }
        if (report.solvedSubmissions.isEmpty()) {
            item {
                Text("Henüz çözen öğrenci yok.", fontSize = 12.sp, color = textSecondary)
            }
        } else {
            items(report.solvedSubmissions, key = { it.id }) { sub ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.dp, borderCol)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${sub.studentNumber.takeIf { it.isNotBlank() }?.let { "$it • " } ?: ""}${sub.studentName}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = "${sub.correctCount} Doğru • ${sub.wrongCount} Yanlış (%${sub.accuracyPercent})",
                                fontSize = 12.sp,
                                color = textSecondary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (sub.isLateSubmission) {
                                Color(0xFF64748B).copy(alpha = 0.14f)
                            } else {
                                Color(0xFFF59E0B).copy(alpha = 0.15f)
                            }
                        ) {
                            Text(
                                text = if (sub.isLateSubmission) "Telafi • 0 ⭐" else "+${sub.totalStarsEarned} ⭐",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (sub.isLateSubmission) textSecondary else Color(0xFFD97706),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // Henüz Çözmeyenler
        item {
            Text(
                text = "⏳ Henüz Çözmeyenler (${report.unsolvedStudents.size})",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary
            )
        }
        if (report.unsolvedStudents.isEmpty()) {
            item {
                Text("Harika! Tüm sınıf bu günün sorularını tamamladı.", fontSize = 12.sp, color = Color(0xFF10B981), fontWeight = FontWeight.SemiBold)
            }
        } else {
            items(report.unsolvedStudents, key = { it.id }) { st ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, borderCol)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${st.studentNumber.takeIf { it.isNotBlank() }?.let { "$it • " } ?: ""}${st.fullName}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = textPrimary
                        )
                        Text("Bekliyor", fontSize = 11.sp, color = textSecondary)
                    }
                }
            }
        }
    }
}

/**
 * Öğretmen Tek Sayfada Sınıf Birikimli Kategori Başarı Tablosu.
 * Kategori + Zaman + Sıralama filtreleriyle tüm sınıfın durumunu tek ekranda gösterir.
 */
@Composable
private fun TeacherClassMasterySection(
    quizzes: List<DailyQuiz>,
    students: List<Student>,
    submissions: List<DailyQuizSubmission>,
    isDarkTheme: Boolean,
    onSelectStudent: (DailyQuizAnalyticsHelper.StudentMasterySummary) -> Unit
) {
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    var selectedCategoryId by remember { mutableStateOf<String?>(null) } // null = Tümü
    var selectedPeriod by remember { mutableStateOf(DailyQuizAnalyticsHelper.MasteryPeriod.ALL) }
    var sortMode by remember { mutableStateOf(DailyQuizAnalyticsHelper.ClassMasterySortMode.SUPPORT_FIRST) }

    val availableCategories = remember(quizzes, submissions) {
        DailyQuizAnalyticsHelper.collectAvailableCategories(quizzes, submissions)
    }

    val classRows = remember(students, submissions, selectedPeriod, selectedCategoryId, sortMode) {
        DailyQuizAnalyticsHelper.computeClassMastery(
            students = students,
            allSubmissions = submissions,
            period = selectedPeriod,
            categoryFilterId = selectedCategoryId,
            sortMode = sortMode
        )
    }

    val activeRows = classRows.filter { it.totalQuestions > 0 }
    val classAvgPct = if (activeRows.isNotEmpty()) activeRows.map { it.accuracyPercent }.average().toInt() else 0
    val supportCount = activeRows.count { it.level == DailyQuizAnalyticsHelper.MasteryLevel.NEEDS_SUPPORT }
    val strongCount = activeRows.count { it.level == DailyQuizAnalyticsHelper.MasteryLevel.STRONG }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        // Kategori Filtresi (Tümü + Matematik, Türkçe, ...)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Kategori Filtresi",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = textSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null },
                        label = { Text("Tüm Kategoriler", fontSize = 12.sp) }
                    )
                    availableCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text(cat.name, fontSize = 12.sp) }
                        )
                    }
                }

                // Dönem & Sıralama Filtreleri
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DailyQuizAnalyticsHelper.MasteryPeriod.entries.forEach { period ->
                        FilterChip(
                            selected = selectedPeriod == period,
                            onClick = { selectedPeriod = period },
                            label = { Text(period.label, fontSize = 11.sp) }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DailyQuizAnalyticsHelper.ClassMasterySortMode.entries.forEach { mode ->
                        FilterChip(
                            selected = sortMode == mode,
                            onClick = { sortMode = mode },
                            label = { Text(mode.label, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }

        // Sınıf Özet Kutusu
        item {
            val activeCatLabel = selectedCategoryId?.let { StarCategory.findById(it).name } ?: "Tüm Kategoriler"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricBox(
                    title = activeCatLabel,
                    value = if (activeRows.isNotEmpty()) "%$classAvgPct" else "—",
                    sub = "sınıf ort.",
                    accent = Color(0xFF6366F1),
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    title = "Güçlü (≥%85)",
                    value = "$strongCount",
                    sub = "öğrenci",
                    accent = Color(0xFF10B981),
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    title = "Destek Gerekli",
                    value = "$supportCount",
                    sub = "öğrenci",
                    accent = Color(0xFFEF4444),
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Öğrenci Birikimli Satırları (Tıklanınca Kişisel Detay Karne Açılır)
        items(classRows, key = { it.student.id }) { row ->
            val levelColor = masteryLevelColor(row.level)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                border = BorderStroke(
                    1.dp,
                    if (row.level == DailyQuizAnalyticsHelper.MasteryLevel.NEEDS_SUPPORT) {
                        Color(0xFFEF4444).copy(alpha = 0.45f)
                    } else borderCol
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        // Detayda öğrencinin tüm kategorilerini gösterebilmek için tam özet hesapla
                        val full = DailyQuizAnalyticsHelper.computeStudentMastery(
                            student = row.student,
                            allSubmissions = submissions,
                            period = selectedPeriod
                        )
                        onSelectStudent(full)
                    }
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${row.student.studentNumber.takeIf { it.isNotBlank() }?.let { "$it • " } ?: ""}${row.student.fullName}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = if (row.totalQuestions == 0) {
                                    "Bu filtrede henüz çözülen soru yok"
                                } else {
                                    "${row.totalQuestions} Soru  •  ${row.correctCount} Doğru  •  ${row.wrongCount} Yanlış"
                                },
                                fontSize = 12.sp,
                                color = textSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (row.totalQuestions > 0) "%${row.accuracyPercent}" else "—",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = levelColor
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = levelColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = row.level.label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = levelColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (row.totalQuestions > 0) {
                        LinearProgressIndicator(
                            progress = { row.accuracyPercent / 100f },
                            color = levelColor,
                            trackColor = levelColor.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentMasteryDetailDialog(
    summary: DailyQuizAnalyticsHelper.StudentMasterySummary,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit
) {
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = summary.student.fullName,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp
                )
                Text(
                    text = "Birikimli Kategori Başarı Karnesi",
                    fontSize = 12.sp,
                    color = textSecondary
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF6366F1).copy(alpha = 0.12f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Genel Başarı", fontSize = 11.sp, color = textSecondary)
                                Text(
                                    text = "${summary.totalQuestions} Soru • ${summary.correctCount}D / ${summary.wrongCount}Y",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                            }
                            Text(
                                text = if (summary.totalQuestions > 0) "%${summary.accuracyPercent}" else "—",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = masteryLevelColor(summary.level)
                            )
                        }
                    }
                }

                if (summary.strongestCategory != null || summary.supportNeededCategory != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            summary.strongestCategory?.let { st ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF10B981).copy(alpha = 0.12f)
                                ) {
                                    Text(
                                        text = "🌟 En Güçlü Alanı: ${st.categoryName} (%${st.accuracyPercent} • ${st.correctCount}/${st.totalQuestions})",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF047857),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp)
                                    )
                                }
                            }
                            summary.supportNeededCategory?.let { sp ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFF59E0B).copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "💡 Destek Önerilen Alan: ${sp.categoryName} (%${sp.accuracyPercent} • ${sp.wrongCount} yanlış)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFB45309),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (summary.categoryStats.isEmpty()) {
                    item {
                        Text(
                            text = "Bu öğrenci henüz Günün Sorularından soru çözmemiş.",
                            fontSize = 13.sp,
                            color = textSecondary
                        )
                    }
                } else {
                    items(summary.categoryStats, key = { it.categoryId }) { stat ->
                        val cat = StarCategory.findById(stat.categoryId)
                        val cColor = masteryLevelColor(stat.level)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = cat.name,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                                Text(
                                    text = "${stat.correctCount}D / ${stat.wrongCount}Y • %${stat.accuracyPercent}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = cColor
                                )
                            }
                            LinearProgressIndicator(
                                progress = { stat.accuracyPercent / 100f },
                                color = cColor,
                                trackColor = cColor.copy(alpha = 0.15f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        }
    )
}

@Composable
private fun MetricBox(
    title: String,
    value: String,
    sub: String,
    accent: Color,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = if (isDarkTheme) 0.18f else 0.1f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFF475569),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = sub,
                fontSize = 10.sp,
                color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
            )
        }
    }
}

@Composable
private fun InfoPill(text: String, color: Color, isDarkTheme: Boolean) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = if (isDarkTheme) 0.2f else 0.11f)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

internal fun masteryLevelColor(level: DailyQuizAnalyticsHelper.MasteryLevel): Color {
    return when (level) {
        DailyQuizAnalyticsHelper.MasteryLevel.STRONG -> Color(0xFF10B981)
        DailyQuizAnalyticsHelper.MasteryLevel.DEVELOPING -> Color(0xFFF59E0B)
        DailyQuizAnalyticsHelper.MasteryLevel.NEEDS_SUPPORT -> Color(0xFFEF4444)
        DailyQuizAnalyticsHelper.MasteryLevel.NO_DATA -> Color(0xFF94A3B8)
    }
}
