package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Student
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkCardGlass
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizSurfaceVariant
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.SmartBoardHelper

private val POLL_OPTION_PALETTE = listOf(
    "#2563EB", // Mavi
    "#0D9488", // Turkuaz
    "#F59E0B", // Kehribar
    "#E11D48", // Gül Kırmızısı
    "#7C3AED", // Mor
    "#059669", // Zümrüt
    "#EA580C", // Turuncu
    "#0284C7"  // Gök Mavisi
)

private val POLL_OPTION_LETTERS = listOf("A", "B", "C", "D", "E", "F", "G", "H")

private data class PollPresetTemplate(
    val category: String,
    val chipLabel: String,
    val defaultTitle: String,
    val defaultOptions: List<String>,
    val defaultShowNames: Boolean,
    val autoOpenStudentPicker: Boolean = false
)

private val POLL_PRESETS = listOf(
    PollPresetTemplate(
        category = "FILM",
        chipLabel = "🎬 Film",
        defaultTitle = "Sınıfça Hangi Filmi İzleyelim?",
        defaultOptions = listOf("Ters Yüz 2", "Coco", "Aslan Kral"),
        defaultShowNames = true
    ),
    PollPresetTemplate(
        category = "OYUN",
        chipLabel = "🎮 Oyun",
        defaultTitle = "Bugün Hangi Oyunu Oynayalım?",
        defaultOptions = listOf("Sessiz Sinema", "Bilgi Yarışması", "Mendil Kapmaca"),
        defaultShowNames = true
    ),
    PollPresetTemplate(
        category = "BASKAN",
        chipLabel = "👑 Başkanlık",
        defaultTitle = "Sınıf Başkanı Seçimi",
        defaultOptions = listOf("", ""),
        defaultShowNames = false,
        autoOpenStudentPicker = true
    ),
    PollPresetTemplate(
        category = "OZEL",
        chipLabel = "✏️ Özel",
        defaultTitle = "",
        defaultOptions = listOf("", ""),
        defaultShowNames = false
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartBoardPollSection(
    isConnected: Boolean,
    students: List<Student>,
    activePoll: SmartBoardHelper.SmartBoardPollState?,
    votedCount: Int,
    totalCount: Int,
    isDarkTheme: Boolean,
    onStartPoll: (String, String, List<SmartBoardHelper.SmartBoardPollOption>, Boolean) -> Unit,
    onSetPhase: (String) -> Unit,
    onSetShowVoterNames: (Boolean) -> Unit,
    onResetVotes: () -> Unit,
    onClosePoll: () -> Unit
) {
    val sectionBg = if (isDarkTheme) BirizDarkCardGlass else BirizSurfaceVariant.copy(alpha = 0.72f)
    val sectionBorder = if (isDarkTheme) BirizDarkCardBorder else BirizBorder.copy(alpha = 0.65f)
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val mutedText = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted

    if (activePoll != null && isConnected) {
        LivePollRemoteCockpit(
            poll = activePoll,
            votedCount = votedCount,
            totalCount = if (totalCount > 0) totalCount else students.size,
            isDarkTheme = isDarkTheme,
            sectionBg = sectionBg,
            sectionBorder = sectionBorder,
            primaryText = primaryText,
            secondaryText = secondaryText,
            mutedText = mutedText,
            onSetPhase = onSetPhase,
            onSetShowVoterNames = onSetShowVoterNames,
            onResetVotes = onResetVotes,
            onClosePoll = onClosePoll
        )
        return
    }

    var selectedCategory by remember { mutableStateOf("FILM") }
    var pollTitle by remember { mutableStateOf("Sınıfça Hangi Filmi İzleyelim?") }
    val optionTexts = remember { mutableStateListOf("Ters Yüz 2", "Coco", "Aslan Kral") }
    var showVoterNames by remember { mutableStateOf(false) }
    var showStudentCandidatePicker by remember { mutableStateOf(false) }

    val sortedStudents = remember(students) {
        students.sortedBy { it.studentNumber.toIntOrNull() ?: Int.MAX_VALUE }
    }

    val cleanedOptions = optionTexts.map { it.trim() }.filter { it.isNotBlank() }
    val canStart = isConnected && pollTitle.trim().isNotBlank() && cleanedOptions.size >= 2

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_board_poll_composer"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!isConnected) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = BirizAmber.copy(alpha = if (isDarkTheme) 0.18f else 0.11f),
                border = BorderStroke(1.dp, BirizAmber.copy(alpha = 0.42f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "💡 Oylamayı şimdi hazırlayabilirsiniz. Tahtaya bağlandığınızda tek tıkla ekrana yansır.",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }
        }

        // 1. Hızlı Şablon Seçici
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Hızlı Şablon",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = secondaryText
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                POLL_PRESETS.forEach { preset ->
                    val isSelected = selectedCategory == preset.category
                    Surface(
                        onClick = {
                            selectedCategory = preset.category
                            pollTitle = preset.defaultTitle
                            optionTexts.clear()
                            optionTexts.addAll(preset.defaultOptions)
                            showVoterNames = preset.defaultShowNames
                            showStudentCandidatePicker = preset.autoOpenStudentPicker && sortedStudents.isNotEmpty()
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) {
                            BirizTurquoise.copy(alpha = if (isDarkTheme) 0.28f else 0.16f)
                        } else {
                            sectionBg
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) BirizTurquoise else sectionBorder
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("poll_preset_${preset.category.lowercase()}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = preset.chipLabel,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (isSelected) {
                                    if (isDarkTheme) Color(0xFF5EEAD4) else BirizNavyPrimary
                                } else {
                                    secondaryText
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 2. Oylama Başlığı
        OutlinedTextField(
            value = pollTitle,
            onValueChange = { if (it.length <= 90) pollTitle = it },
            label = { Text("Oylama Başlığı", fontSize = 12.sp) },
            placeholder = { Text("Örn: Sınıfça Hangi Filmi İzleyelim?", fontSize = 12.5.sp) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = BirizTurquoise,
                unfocusedBorderColor = sectionBorder,
                focusedLabelColor = BirizTurquoise
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("poll_title_input")
        )

        // 3. Seçenekler (2–8) + Sınıf Listesinden Aday Seçici
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = sectionBg,
            border = BorderStroke(1.dp, sectionBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Seçenekler (${optionTexts.size}/8)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryText
                    )
                    if (sortedStudents.isNotEmpty()) {
                        Surface(
                            onClick = { showStudentCandidatePicker = !showStudentCandidatePicker },
                            shape = RoundedCornerShape(9.dp),
                            color = if (showStudentCandidatePicker) {
                                BirizTurquoise.copy(alpha = if (isDarkTheme) 0.28f else 0.16f)
                            } else {
                                Color.Transparent
                            },
                            border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("poll_toggle_student_picker")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PersonAdd,
                                    contentDescription = "Öğrenciden Aday Seç",
                                    tint = BirizTurquoise,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (showStudentCandidatePicker) "Listeyi Gizle" else "Aday Seç",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BirizTurquoise
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showStudentCandidatePicker && sortedStudents.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Sınıf listesinden dokunarak aday ekleyin / çıkarın (en fazla 8):",
                            fontSize = 10.5.sp,
                            color = mutedText
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            sortedStudents.forEach { st ->
                                val existingIdx = optionTexts.indexOfFirst {
                                    it.trim().equals(st.fullName.trim(), ignoreCase = true)
                                }
                                val isPicked = existingIdx >= 0
                                Surface(
                                    onClick = {
                                        if (isPicked) {
                                            if (optionTexts.size > 2) {
                                                optionTexts.removeAt(existingIdx)
                                            } else {
                                                optionTexts[existingIdx] = ""
                                            }
                                        } else {
                                            val blankIdx = optionTexts.indexOfFirst { it.isBlank() }
                                            if (blankIdx >= 0) {
                                                optionTexts[blankIdx] = st.fullName
                                            } else if (optionTexts.size < 8) {
                                                optionTexts.add(st.fullName)
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (isPicked) {
                                        BirizSuccess.copy(alpha = if (isDarkTheme) 0.28f else 0.16f)
                                    } else {
                                        if (isDarkTheme) Color(0x18FFFFFF) else Color.White
                                    },
                                    border = BorderStroke(
                                        1.dp,
                                        if (isPicked) BirizSuccess else sectionBorder
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (isPicked) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = BirizSuccess,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                        Text(
                                            text = "${st.studentNumber}. ${st.fullName}",
                                            fontSize = 11.sp,
                                            fontWeight = if (isPicked) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isPicked) {
                                                if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                                            } else {
                                                primaryText
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                optionTexts.forEachIndexed { idx, value ->
                    val badgeColor = parseHexColorSafe(
                        POLL_OPTION_PALETTE[idx % POLL_OPTION_PALETTE.size],
                        BirizTurquoise
                    )
                    val letter = POLL_OPTION_LETTERS.getOrElse(idx) { "${idx + 1}" }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(badgeColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = letter,
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp
                            )
                        }
                        OutlinedTextField(
                            value = value,
                            onValueChange = { if (it.length <= 60) optionTexts[idx] = it },
                            placeholder = { Text("$letter seçeneğini yazın", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = badgeColor,
                                unfocusedBorderColor = sectionBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("poll_option_input_$idx")
                        )
                        if (optionTexts.size > 2) {
                            IconButton(
                                onClick = { optionTexts.removeAt(idx) },
                                modifier = Modifier.testTag("poll_option_remove_$idx")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Seçeneği Kaldır",
                                    tint = mutedText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (optionTexts.size < 8) {
                    OutlinedButton(
                        onClick = { optionTexts.add("") },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.55f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("poll_add_option_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = BirizTurquoise,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Seçenek Ekle",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = BirizTurquoise
                        )
                    }
                }
            }
        }

        // 4. Gizlilik & Sonuçta İsim Gösterme Ayarı
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = sectionBg,
            border = BorderStroke(1.dp, sectionBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (showVoterNames) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = null,
                    tint = if (showVoterNames) BirizTurquoise else BirizAmber,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sonuçlarda İsimleri Göster",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryText
                    )
                    Text(
                        text = if (showVoterNames) {
                            "Sonuç açılınca hangi öğrencinin neye oy verdiği görünür"
                        } else {
                            "Gizli oylama: Sonuçlarda sadece oy sayıları ve oranlar görünür"
                        },
                        fontSize = 10.5.sp,
                        color = secondaryText
                    )
                }
                Switch(
                    checked = showVoterNames,
                    onCheckedChange = { showVoterNames = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = BirizTurquoise
                    ),
                    modifier = Modifier.testTag("poll_show_names_switch")
                )
            }
        }

        // 5. Tahtaya Yansıt Butonu
        Button(
            onClick = {
                val builtOptions = cleanedOptions.mapIndexed { i, text ->
                    SmartBoardHelper.SmartBoardPollOption(
                        id = "opt_${i + 1}",
                        label = text,
                        colorHex = POLL_OPTION_PALETTE[i % POLL_OPTION_PALETTE.size],
                        emoji = POLL_OPTION_LETTERS.getOrElse(i) { "${i + 1}" }
                    )
                }
                onStartPoll(pollTitle.trim(), selectedCategory, builtOptions, showVoterNames)
            },
            enabled = canStart,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = BirizTurquoise,
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("poll_launch_to_board_button")
        ) {
            Icon(
                imageVector = Icons.Default.HowToVote,
                contentDescription = null,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Oylamayı Tahtaya Yansıt",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.5.sp
            )
        }

        Text(
            text = "Oylama yalnızca bu tahta oturumunda bellekte tutulur; bağlantıyı kestiğinizde otomatik silinir.",
            fontSize = 10.5.sp,
            color = mutedText,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LivePollRemoteCockpit(
    poll: SmartBoardHelper.SmartBoardPollState,
    votedCount: Int,
    totalCount: Int,
    isDarkTheme: Boolean,
    sectionBg: Color,
    sectionBorder: Color,
    primaryText: Color,
    secondaryText: Color,
    mutedText: Color,
    onSetPhase: (String) -> Unit,
    onSetShowVoterNames: (Boolean) -> Unit,
    onResetVotes: () -> Unit,
    onClosePoll: () -> Unit
) {
    val isResults = poll.phase.equals("RESULTS", ignoreCase = true)
    val safeTotal = totalCount.coerceAtLeast(1)
    val ratio = (votedCount.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("smart_board_poll_live_remote"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Canlı Durum Kartı
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isResults) {
                BirizAmber.copy(alpha = if (isDarkTheme) 0.16f else 0.10f)
            } else {
                BirizSuccess.copy(alpha = if (isDarkTheme) 0.16f else 0.09f)
            },
            border = BorderStroke(
                1.2.dp,
                if (isResults) BirizAmber.copy(alpha = 0.55f) else BirizSuccess.copy(alpha = 0.55f)
            ),
            modifier = Modifier.fillMaxWidth()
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
                        shape = RoundedCornerShape(999.dp),
                        color = if (isResults) BirizAmber else BirizSuccess
                    ) {
                        Text(
                            text = if (isResults) "🏆 SONUÇLAR EKRANDA" else "🟢 OYLAMA SÜRÜYOR",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = "$votedCount / $totalCount oy",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryText
                    )
                }

                Text(
                    text = poll.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    color = primaryText
                )

                LinearProgressIndicator(
                    progress = { ratio },
                    color = if (isResults) BirizAmber else BirizSuccess,
                    trackColor = if (isDarkTheme) Color(0x33FFFFFF) else Color(0x220F172A),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp))
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    poll.options.forEach { opt ->
                        val chipColor = parseHexColorSafe(opt.colorHex, BirizTurquoise)
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = chipColor.copy(alpha = if (isDarkTheme) 0.24f else 0.12f),
                            border = BorderStroke(0.9.dp, chipColor.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(chipColor)
                                )
                                Text(
                                    text = opt.label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Ana Kumanda Tuşu: Sonuçları Göster / Oylamaya Dön
        Button(
            onClick = { onSetPhase(if (isResults) "VOTING" else "RESULTS") },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isResults) BirizTurquoise else Color(0xFF059669),
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("poll_toggle_phase_button")
        ) {
            Icon(
                imageVector = if (isResults) Icons.Default.HowToVote else Icons.Default.EmojiEvents,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isResults) "Oylama Ekranına Geri Dön" else "Sonuçları Tahtada Göster",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp
            )
        }

        // Canlı İsim Gösterme Anahtarı
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = sectionBg,
            border = BorderStroke(1.dp, sectionBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (poll.showVoterNames) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    contentDescription = null,
                    tint = if (poll.showVoterNames) BirizTurquoise else BirizAmber,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sonuçlarda İsimleri Göster",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = primaryText
                    )
                    Text(
                        text = if (poll.showVoterNames) {
                            "Açık: Oy veren öğrencilerin isimleri listeleniyor"
                        } else {
                            "Kapalı: Öğrenci isimleri gizli tutuluyor"
                        },
                        fontSize = 10.5.sp,
                        color = secondaryText
                    )
                }
                Switch(
                    checked = poll.showVoterNames,
                    onCheckedChange = onSetShowVoterNames,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = BirizTurquoise
                    ),
                    modifier = Modifier.testTag("poll_live_show_names_switch")
                )
            }
        }

        // Alt İkili Kontrol: Oyları Sıfırla + Oylamayı Kapat
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onResetVotes,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, sectionBorder),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("poll_reset_votes_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = primaryText,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Oyları Sıfırla",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onClosePoll,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BirizError.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = BirizError.copy(alpha = if (isDarkTheme) 0.16f else 0.08f),
                    contentColor = BirizError
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("poll_close_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = BirizError,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Oylamayı Kapat",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = BirizError,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Text(
            text = "Öğrenciler akıllı tahtada kendi adlarına dokunarak gizli oy kullanabilir. Oturum kapandığında tüm oylar silinir.",
            fontSize = 10.5.sp,
            color = mutedText,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

private fun parseHexColorSafe(hex: String, fallback: Color): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}
