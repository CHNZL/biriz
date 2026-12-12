package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizSubmission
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
import com.example.util.DailyQuizAnalyticsHelper
import com.example.util.SmartBoardHelper
import kotlinx.coroutines.launch

/**
 * Günün Soruları "Sınıfla Birlikte İnceleme" (Akıllı Tahta Modu) Kumanda & Önizleme Diyaloğu.
 * Öğrenci ismi olmadan yalnızca sınıf doğruluk yüzdesi ve şık dağılımıyla soruları
 * Akıllı Tahta'ya yansıtır ve telefondan ileri/geri/cevap göster kontrolü sağlar.
 */
@Composable
fun DailyQuizSmartBoardReviewDialog(
    classId: String,
    quiz: DailyQuiz,
    submissions: List<DailyQuizSubmission>,
    totalStudents: Int,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sortHardestFirst by remember { mutableStateOf(true) }
    var activeIndex by remember { mutableIntStateOf(0) }
    var revealAnswer by remember { mutableStateOf(false) }
    var isSyncingBoard by remember { mutableStateOf(false) }
    var isCastingLive by remember { mutableStateOf(false) }

    val activeSessionCode = SmartBoardHelper.getActiveSessionCode()
    val isBoardConnected = !activeSessionCode.isNullOrBlank()

    val deck = remember(quiz, submissions, totalStudents, sortHardestFirst) {
        DailyQuizAnalyticsHelper.buildSmartBoardQuizReviewDeck(
            quiz = quiz,
            submissions = submissions,
            totalStudents = totalStudents,
            hardestFirst = sortHardestFirst
        )
    }

    val safeIndex = activeIndex.coerceIn(0, (deck.questions.size - 1).coerceAtLeast(0))
    val currentQuestion = deck.questions.getOrNull(safeIndex)

    fun syncToBoard(targetIdx: Int, targetReveal: Boolean, targetDeck: DailyQuizAnalyticsHelper.SmartBoardQuizReviewDeck) {
        if (!isBoardConnected) return
        scope.launch {
            isSyncingBoard = true
            val res = SmartBoardHelper.castQuizReviewToBoard(
                context = context,
                classId = classId,
                sessionCode = activeSessionCode,
                deck = targetDeck,
                activeIndex = targetIdx,
                revealAnswer = targetReveal
            )
            isSyncingBoard = false
            if (res.isSuccess) {
                isCastingLive = true
            } else {
                val errMsg = res.exceptionOrNull()?.message ?: "Tahtaya aktarılamadı"
                Toast.makeText(context, errMsg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(isBoardConnected, deck, safeIndex, revealAnswer) {
        if (isBoardConnected && deck.questions.isNotEmpty()) {
            syncToBoard(safeIndex, revealAnswer, deck)
        }
    }

    val surfaceBg = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White
    val borderCol = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val innerBg = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, borderCol),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp)
                .testTag("daily_quiz_smartboard_review_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Başlık ve Tahta Durumu
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = (if (isBoardConnected) BirizSuccess else BirizAmber).copy(alpha = 0.16f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (isBoardConnected) Icons.Default.CastConnected else Icons.Default.Cast,
                            contentDescription = "Akıllı Tahta İnceleme",
                            tint = if (isBoardConnected) BirizSuccess else BirizAmber,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sınıfla Birlikte İnceleme",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                        )
                        Text(
                            text = if (isBoardConnected) {
                                if (isSyncingBoard) "Tahtaya aktarılıyor..." else "🟢 Akıllı Tahtaya canlı yansıyor • KVKK korumalı"
                            } else {
                                "Tahta bağlı değil — telefondan önizleme modu"
                            },
                            fontSize = 11.sp,
                            color = if (isBoardConnected) BirizSuccess else secondaryText
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", tint = secondaryText)
                    }
                }

                // Sıralama seçimi & Sınıf özeti
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = sortHardestFirst,
                        onClick = {
                            sortHardestFirst = true
                            activeIndex = 0
                            revealAnswer = false
                        },
                        label = { Text("🔥 En Zorlar Önde", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("quiz_review_sort_hardest")
                    )
                    FilterChip(
                        selected = !sortHardestFirst,
                        onClick = {
                            sortHardestFirst = false
                            activeIndex = 0
                            revealAnswer = false
                        },
                        label = { Text("🔢 Soru Sırası", fontSize = 11.5.sp, fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("quiz_review_sort_order")
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "${deck.participantCount}/${deck.totalStudents} • %${deck.overallAccuracyPercent}",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = BirizTurquoise
                    )
                }

                // Aktif Soru Kartı (İsimsiz, Yalnızca Sınıf Yüzdesi)
                if (currentQuestion != null) {
                    val accColor = when {
                        currentQuestion.attemptCount == 0 -> secondaryText
                        currentQuestion.accuracyPercent < 55 -> BirizError
                        currentQuestion.accuracyPercent < 75 -> BirizAmber
                        else -> BirizSuccess
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = innerBg,
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.fillMaxWidth()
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
                                Text(
                                    text = "Soru #${currentQuestion.originalIndex} • ${currentQuestion.categoryName}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = BirizTurquoise
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = accColor.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = if (currentQuestion.attemptCount > 0) {
                                            "${currentQuestion.correctCount}/${currentQuestion.attemptCount} kişi • %${currentQuestion.accuracyPercent} Doğru"
                                        } else {
                                            "Henüz yanıt yok"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = accColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Text(
                                text = currentQuestion.prompt,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 20.sp,
                                color = primaryText
                            )

                            if (currentQuestion.options.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    currentQuestion.options.forEach { opt ->
                                        val highlightCorrect = revealAnswer && opt.isCorrect
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (highlightCorrect) BirizSuccess.copy(alpha = 0.14f) else surfaceBg,
                                            border = BorderStroke(
                                                width = if (highlightCorrect) 1.5.dp else 1.dp,
                                                color = if (highlightCorrect) BirizSuccess else borderCol
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "${opt.label}) ${opt.text}",
                                                        fontSize = 12.5.sp,
                                                        fontWeight = if (highlightCorrect) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                        color = if (highlightCorrect) BirizSuccess else primaryText,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (currentQuestion.attemptCount > 0) {
                                                        Text(
                                                            text = "${opt.pickCount} kişi (%${opt.pickPercent})",
                                                            fontSize = 11.5.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (highlightCorrect) BirizSuccess else secondaryText
                                                        )
                                                    }
                                                }
                                                if (currentQuestion.attemptCount > 0) {
                                                    LinearProgressIndicator(
                                                        progress = { (opt.pickPercent / 100f).coerceIn(0f, 1f) },
                                                        color = if (highlightCorrect) BirizSuccess else BirizTurquoise,
                                                        trackColor = borderCol.copy(alpha = 0.4f),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(5.dp)
                                                            .clip(RoundedCornerShape(4.dp))
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (revealAnswer) BirizSuccess.copy(alpha = 0.14f) else surfaceBg,
                                    border = BorderStroke(1.dp, if (revealAnswer) BirizSuccess else borderCol),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (revealAnswer) {
                                                "✅ Doğru Cevap: ${currentQuestion.correctTextAnswer.ifBlank { "—" }}"
                                            } else {
                                                "Kısa yanıtlı soru — Cevabı göstermek için aşağıdaki butona dokunun."
                                            },
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (revealAnswer) BirizSuccess else secondaryText
                                        )
                                        if (currentQuestion.attemptCount > 0) {
                                            Text(
                                                text = "👥 ${currentQuestion.attemptCount} yanıt • ✅ ${currentQuestion.correctCount} doğru • ❌ ${currentQuestion.wrongCount} yanlış",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = secondaryText
                                            )
                                        }
                                    }
                                }
                            }

                            if (revealAnswer && currentQuestion.explanation.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFF0EA5E9).copy(alpha = 0.12f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "💡 Çözüm Notu: ${currentQuestion.explanation}",
                                        fontSize = 12.sp,
                                        color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Kumanda Kontrolleri (Önceki / Cevabı Göster / Sonraki)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            if (safeIndex > 0) {
                                activeIndex = safeIndex - 1
                                revealAnswer = false
                            }
                        },
                        enabled = safeIndex > 0,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("quiz_review_prev_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Önceki", modifier = Modifier.size(18.dp))
                    }

                    Button(
                        onClick = { revealAnswer = !revealAnswer },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (revealAnswer) BirizNavyPrimary else BirizSuccess
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quiz_review_reveal_btn")
                    ) {
                        Icon(
                            imageVector = if (revealAnswer) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (revealAnswer) "Cevabı Gizle (${safeIndex + 1}/${deck.questions.size})" else "Doğru Cevabı Göster (${safeIndex + 1}/${deck.questions.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            if (safeIndex < deck.questions.lastIndex) {
                                activeIndex = safeIndex + 1
                                revealAnswer = false
                            }
                        },
                        enabled = safeIndex < deck.questions.lastIndex,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.testTag("quiz_review_next_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Sonraki", modifier = Modifier.size(18.dp))
                    }
                }

                // Tahtadan Kapat / Çıkış
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (isBoardConnected && isCastingLive) {
                        OutlinedButton(
                            onClick = {
                                SmartBoardHelper.stopBoardCast(context, classId, activeSessionCode)
                                isCastingLive = false
                                Toast.makeText(context, "Akıllı Tahta sınıf ekranına döndürüldü.", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("quiz_review_stop_cast_btn")
                        ) {
                            Text("Tahtadan Kapat", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BirizError)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Kapat", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
