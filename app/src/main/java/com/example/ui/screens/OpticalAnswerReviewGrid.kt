package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalStudentEvaluation

private val OpticalGreen = Color(0xFF16A34A)
private val OpticalGreenDark = Color(0xFF15803D)
private val OpticalRed = Color(0xFFDC2626)
private val OpticalAmber = Color(0xFFD97706)
private val OpticalBlue = Color(0xFF2563EB)
private val OpticalSlate = Color(0xFF64748B)

/**
 * Canlı Puan / Net / Yeşil Doğru / Kırmızı Yanlış / Boş özet şeridi.
 * Öğretmen herhangi bir soruyu değiştirdiği milisaniyede güncellenir.
 */
@Composable
fun OpticalLiveScoreHeader(
    eval: OpticalStudentEvaluation,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OpticalScorePill(
                label = "Puan",
                value = OpticalExamAnalyticsEngine.formatDecimalTr(eval.score100, 1),
                accent = OpticalBlue,
                modifier = Modifier.weight(1.1f)
            )
            OpticalScorePill(
                label = "Net",
                value = OpticalExamAnalyticsEngine.formatDecimalTr(eval.totalNet, 2),
                accent = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            OpticalScorePill(
                label = "Doğru",
                value = "${eval.totalCorrect}",
                accent = OpticalGreen,
                modifier = Modifier.weight(0.9f)
            )
            OpticalScorePill(
                label = "Yanlış",
                value = "${eval.totalWrong}",
                accent = OpticalRed,
                modifier = Modifier.weight(0.9f)
            )
            OpticalScorePill(
                label = "Boş",
                value = "${eval.totalBlank}",
                accent = OpticalSlate,
                modifier = Modifier.weight(0.8f)
            )
        }
    }
}

@Composable
private fun OpticalScorePill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                color = accent,
                maxLines = 1
            )
        }
    }
}

/**
 * Doğru (Yeşil) ve Yanlış (Kırmızı) renk kodlamalı ortak cevap kontrol & düzenleme ızgarası.
 * Hem tarama sonrası doğrulama ekranında hem de Analiz sekmesindeki kağıt düzenleme diyaloğunda kullanılır.
 */
@Composable
fun OpticalColorCodedAnswerEditor(
    exam: OpticalExamDefinition,
    booklet: String,
    answersBySubject: Map<String, List<String>>,
    flaggedQuestions: Map<String, Set<Int>> = emptyMap(),
    isAnswerKeyMode: Boolean = false,
    onAnswersChanged: (Map<String, List<String>>) -> Unit,
    onQuestionEdited: ((subjectId: String, questionIndex: Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isContinuousMulti = exam.isContinuousMiniExam && exam.subjects.size > 1
    var selectedSubjectIdx by remember(exam.id, isContinuousMulti) {
        mutableIntStateOf(if (isContinuousMulti) -1 else 0)
    }
    // 0 = Tümü, 1 = Yanlışlar, 2 = Boşlar, 3 = Şüpheliler
    var questionFilter by remember(exam.id) { mutableIntStateOf(0) }

    val showAllContinuous = isContinuousMulti && selectedSubjectIdx == -1
    val safeSubjIdx = selectedSubjectIdx.coerceIn(0, exam.subjects.lastIndex.coerceAtLeast(0))
    val curSubj = exam.subjects.getOrNull(safeSubjIdx) ?: return
    val activeSubjects = if (showAllContinuous) exam.subjects else listOf(curSubj)

    val keysBySubj = remember(exam, booklet, isAnswerKeyMode) {
        if (isAnswerKeyMode) emptyMap()
        else exam.subjects.associate { it.id to exam.answerKeyFor(booklet, it.id) }
    }
    val hasAnyKey = remember(keysBySubj, activeSubjects) {
        activeSubjects.any { s -> keysBySubj[s.id].orEmpty().any { it.isNotBlank() } }
    }

    // Aktif kapsam (tek ders veya tüm sıralı sorular) için filtre sayaçları
    val scopeCounts = remember(answersBySubject, keysBySubj, flaggedQuestions, activeSubjects, isAnswerKeyMode) {
        var totalCnt = 0
        var wrongCnt = 0
        var blankCnt = 0
        var flagCnt = 0
        activeSubjects.forEach { subj ->
            val sAns = answersBySubject[subj.id].orEmpty()
            val sKey = keysBySubj[subj.id].orEmpty()
            val sFlags = flaggedQuestions[subj.id].orEmpty()
            totalCnt += subj.questionCount
            for (i in 0 until subj.questionCount) {
                val given = sAns.getOrElse(i) { "" }
                val expected = sKey.getOrElse(i) { "" }
                val isDouble = given == OpticalExamAnalyticsEngine.DOUBLE_MARK_TOKEN
                if (i in sFlags || isDouble) flagCnt++
                if (given.isEmpty()) {
                    blankCnt++
                } else if (!isAnswerKeyMode && expected.isNotBlank() && given != expected) {
                    wrongCnt++
                }
            }
        }
        listOf(totalCnt, wrongCnt, blankCnt, flagCnt)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // 1. Ders Sekmeleri (Sıralı Mini Sınavda Tümü 1-N dahil)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isContinuousMulti) {
                val allFlags = flaggedQuestions.values.sumOf { it.size }
                val allWrong = if (!isAnswerKeyMode) {
                    exam.subjects.sumOf { s ->
                        val sKey = keysBySubj[s.id].orEmpty()
                        val sAns = answersBySubject[s.id].orEmpty()
                        if (sKey.any { it.isNotBlank() }) {
                            (0 until s.questionCount).count { q ->
                                val g = sAns.getOrElse(q) { "" }
                                val e = sKey.getOrElse(q) { "" }
                                g.isNotEmpty() && e.isNotBlank() && g != e
                            }
                        } else 0
                    }
                } else 0
                val allLabel = buildString {
                    append("Tümü (1-${exam.totalQuestions})")
                    if (allFlags > 0) append(" ⚠$allFlags")
                    else if (allWrong > 0) append(" (${allWrong}Y)")
                }
                Surface(
                    onClick = { selectedSubjectIdx = -1 },
                    shape = RoundedCornerShape(10.dp),
                    color = if (showAllContinuous) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("optical_editor_subject_tab_all")
                ) {
                    Text(
                        text = allLabel,
                        color = if (showAllContinuous) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                    )
                }
            }

            exam.subjects.forEachIndexed { idx, s ->
                val sel = !showAllContinuous && idx == safeSubjIdx
                val sFlags = flaggedQuestions[s.id]?.size ?: 0
                val sKey = keysBySubj[s.id].orEmpty()
                val sAns = answersBySubject[s.id].orEmpty()
                val sWrong = if (!isAnswerKeyMode && sKey.any { it.isNotBlank() }) {
                    (0 until s.questionCount).count { q ->
                        val g = sAns.getOrElse(q) { "" }
                        val e = sKey.getOrElse(q) { "" }
                        g.isNotEmpty() && e.isNotBlank() && g != e
                    }
                } else 0
                val label = buildString {
                    append(s.name)
                    if (isContinuousMulti) append(" (${exam.subjectQuestionRangeLabel(s.id)})")
                    if (sFlags > 0) append(" ⚠$sFlags")
                    else if (sWrong > 0) append(" (${sWrong}Y)")
                }
                Surface(
                    onClick = { selectedSubjectIdx = idx },
                    shape = RoundedCornerShape(10.dp),
                    color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("optical_editor_subject_tab_$idx")
                ) {
                    Text(
                        text = label,
                        color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                    )
                }
            }
        }

        // 2. Hızlı Filtre Şeridi + Renk Açıklaması (öğrenci kağıdı kontrolünde)
        if (!isAnswerKeyMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val totalCnt = scopeCounts[0]
                val wrongCnt = scopeCounts[1]
                val blankCnt = scopeCounts[2]
                val flagCnt = scopeCounts[3]
                val filterItems = buildList {
                    add(Triple(0, "Tümü ($totalCnt)", MaterialTheme.colorScheme.primary))
                    if (hasAnyKey) add(Triple(1, "Yanlış ($wrongCnt)", OpticalRed))
                    add(Triple(2, "Boş ($blankCnt)", OpticalSlate))
                    if (flagCnt > 0) add(Triple(3, "⚠ Şüpheli ($flagCnt)", OpticalAmber))
                }
                filterItems.forEach { (fIdx, fText, fColor) ->
                    val sel = questionFilter == fIdx
                    Surface(
                        onClick = { questionFilter = fIdx },
                        shape = RoundedCornerShape(20.dp),
                        color = if (sel) fColor else fColor.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, if (sel) fColor else fColor.copy(alpha = 0.35f)),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = fText,
                                color = if (sel) Color.White else fColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp
                            )
                        }
                    }
                }
            }

            if (hasAnyKey) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("● Yeşil: Doğru", color = OpticalGreenDark, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("● Kırmızı: Yanlış", color = OpticalRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("○ Yeşil Halka: Doğru Şık", color = OpticalGreenDark, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // 3. Renk Kodlu Soru Satırları
        val visibleRows = buildList {
            activeSubjects.forEach { subj ->
                val sAns = answersBySubject[subj.id].orEmpty()
                val sKey = keysBySubj[subj.id].orEmpty()
                val sFlags = flaggedQuestions[subj.id].orEmpty()
                for (i in 0 until subj.questionCount) {
                    val given = sAns.getOrElse(i) { "" }
                    val expected = sKey.getOrElse(i) { "" }
                    val isDouble = given == OpticalExamAnalyticsEngine.DOUBLE_MARK_TOKEN
                    val matches = when (questionFilter) {
                        1 -> !isAnswerKeyMode && expected.isNotBlank() && given.isNotEmpty() && given != expected
                        2 -> given.isEmpty()
                        3 -> (i in sFlags) || isDouble
                        else -> true
                    }
                    if (matches) {
                        add(Triple(subj, i, exam.displayQuestionNumber(subj.id, i)))
                    }
                }
            }
        }

        if (visibleRows.isEmpty()) {
            Surface(
                color = OpticalGreen.copy(alpha = 0.10f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Bu filtrede gösterilecek soru yok.",
                    color = OpticalGreenDark,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                var lastRenderedSubjectId: String? = null
                visibleRows.forEach { (rowSubj, i, displayQNo) ->
                    if (showAllContinuous && lastRenderedSubjectId != rowSubj.id) {
                        lastRenderedSubjectId = rowSubj.id
                        Text(
                            text = "${rowSubj.name} (${exam.subjectQuestionRangeLabel(rowSubj.id)})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp, bottom = 1.dp, start = 4.dp)
                        )
                    }
                    val rowAnswers = answersBySubject[rowSubj.id] ?: List(rowSubj.questionCount) { "" }
                    val rowKey = keysBySubj[rowSubj.id].orEmpty()
                    val rowFlags = flaggedQuestions[rowSubj.id].orEmpty()
                    val given = rowAnswers.getOrElse(i) { "" }
                    val expected = rowKey.getOrElse(i) { "" }
                    val isFlagged = i in rowFlags
                    val isDouble = given == OpticalExamAnalyticsEngine.DOUBLE_MARK_TOKEN
                    val isCorrect = !isAnswerKeyMode && expected.isNotBlank() && given == expected
                    val isWrong = !isAnswerKeyMode && expected.isNotBlank() && given.isNotEmpty() && given != expected

                    val rowBg = when {
                        isFlagged || isDouble -> OpticalAmber.copy(alpha = 0.14f)
                        isCorrect -> OpticalGreen.copy(alpha = 0.12f)
                        isWrong -> OpticalRed.copy(alpha = 0.11f)
                        else -> MaterialTheme.colorScheme.surface
                    }
                    val rowBorder = when {
                        isFlagged || isDouble -> OpticalAmber
                        isCorrect -> OpticalGreen.copy(alpha = 0.65f)
                        isWrong -> OpticalRed.copy(alpha = 0.65f)
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                    }

                    Surface(
                        color = rowBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(if (isCorrect || isWrong || isFlagged) 1.3.dp else 1.dp, rowBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.width(64.dp)) {
                                Text(
                                    text = "$displayQNo. Soru",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.5.sp,
                                    color = when {
                                        isCorrect -> OpticalGreenDark
                                        isWrong -> OpticalRed
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                if (!isAnswerKeyMode) {
                                    val badgeText = when {
                                        isDouble -> "Çift!"
                                        isCorrect -> "✓ Doğru"
                                        isWrong -> "✗ ($expected)"
                                        given.isEmpty() && expected.isNotBlank() -> "Boş ($expected)"
                                        given.isEmpty() -> "Boş"
                                        else -> ""
                                    }
                                    if (badgeText.isNotEmpty()) {
                                        Text(
                                            text = badgeText,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = when {
                                                isDouble -> OpticalAmber
                                                isCorrect -> OpticalGreenDark
                                                isWrong -> OpticalRed
                                                else -> OpticalSlate
                                            }
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                exam.choiceLetters.forEach { letter ->
                                    val isSel = given == letter
                                    val isExpectedLetter = !isAnswerKeyMode && expected == letter && expected.isNotBlank()

                                    val bubbleColor = when {
                                        isSel && isCorrect -> OpticalGreen
                                        isSel && isWrong -> OpticalRed
                                        isSel -> MaterialTheme.colorScheme.primary
                                        isExpectedLetter -> OpticalGreen.copy(alpha = 0.14f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                    val bubbleTextColor = when {
                                        isSel -> Color.White
                                        isExpectedLetter -> OpticalGreenDark
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                    val bubbleBorder = when {
                                        isExpectedLetter && !isSel -> BorderStroke(2.dp, OpticalGreen)
                                        else -> null
                                    }

                                    Surface(
                                        onClick = {
                                            val nextList = rowAnswers.toMutableList()
                                            while (nextList.size < rowSubj.questionCount) nextList.add("")
                                            nextList[i] = if (isSel) "" else letter
                                            val nextMap = answersBySubject.toMutableMap().apply {
                                                put(rowSubj.id, nextList.toList())
                                            }.toMap()
                                            onQuestionEdited?.invoke(rowSubj.id, i)
                                            onAnswersChanged(nextMap)
                                        },
                                        shape = CircleShape,
                                        color = bubbleColor,
                                        border = bubbleBorder,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .widthIn(min = 48.dp)
                                            .testTag("optical_q_${rowSubj.id}_${i}_$letter")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = letter,
                                                color = bubbleTextColor,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 13.5.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
