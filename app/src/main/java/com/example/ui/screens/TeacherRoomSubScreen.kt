package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ClassRoom
import com.example.data.model.Student
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.viewmodel.DashboardSubPage

private data class AsistanModuleSpec(
    val subPage: DashboardSubPage,
    val title: String,
    val tagline: String,
    val icon: ImageVector,
    val accentColor: Color,
    val gradientLight: List<Color>,
    val gradientDark: List<Color>,
    val capabilities: List<String>
)

@Composable
fun TeacherRoomSubScreen(
    classRoom: ClassRoom,
    students: List<Student>,
    currentSubPage: DashboardSubPage,
    isDarkTheme: Boolean,
    onSelectSubPage: (DashboardSubPage) -> Unit,
    onBackToClassList: () -> Unit
) {
    BackHandler {
        onBackToClassList()
    }

    val modules = remember {
        listOf(
            AsistanModuleSpec(
                subPage = DashboardSubPage.OGRETMEN_ODASI_ZUMRE,
                title = "Zümre Toplantısı",
                tagline = "Sınıf düzeyi kararları ve dönemlik tutanaklar",
                icon = Icons.Default.Groups,
                accentColor = Color(0xFF4F46E5),
                gradientLight = listOf(Color(0xFF1E1B4B), Color(0xFF3730A3), Color(0xFF4F46E5)),
                gradientDark = listOf(Color(0xFF151238), Color(0xFF272173), Color(0xFF3730A3)),
                capabilities = listOf("Gündem", "Kararlar", "PDF Tutanak")
            ),
            AsistanModuleSpec(
                subPage = DashboardSubPage.OGRETMEN_ODASI_VELI,
                title = "Veli Toplantısı",
                tagline = "Gündem, imza çizelgesi ve görüşme tutanağı",
                icon = Icons.Default.People,
                accentColor = Color(0xFF0D9488),
                gradientLight = listOf(Color(0xFF0F2647), Color(0xFF163D6B), Color(0xFF0E6B7D)),
                gradientDark = listOf(Color(0xFF0A192F), Color(0xFF103052), Color(0xFF0E4D64)),
                capabilities = listOf("Gündem", "İmza Çizelgesi", "Tutanak")
            ),
            AsistanModuleSpec(
                subPage = DashboardSubPage.OGRETMEN_ODASI_KULUP,
                title = "Sosyal Kulüp",
                tagline = "Öğrenci dağılımı ve yıllık çalışma planı",
                icon = Icons.Default.EmojiEvents,
                accentColor = Color(0xFFD97706),
                gradientLight = listOf(Color(0xFF78350F), Color(0xFFB45309), Color(0xFFD97706)),
                gradientDark = listOf(Color(0xFF451A03), Color(0xFF78350F), Color(0xFFB45309)),
                capabilities = listOf("Kulüp Listesi", "Yıllık Plan", "PDF")
            ),
            AsistanModuleSpec(
                subPage = DashboardSubPage.OGRETMEN_ODASI_GEZI,
                title = "Okul Gezisi",
                tagline = "Veli izin dilekçesi ve katılım listeleri",
                icon = Icons.Default.DirectionsBus,
                accentColor = Color(0xFF0284C7),
                gradientLight = listOf(Color(0xFF0C4A6E), Color(0xFF0369A1), Color(0xFF0284C7)),
                gradientDark = listOf(Color(0xFF082F49), Color(0xFF0C4A6E), Color(0xFF0369A1)),
                capabilities = listOf("İzin Belgesi", "Katılım Listesi", "PDF")
            ),
            AsistanModuleSpec(
                subPage = DashboardSubPage.OGRETMEN_ODASI_DILEKCE,
                title = "Hazır Dilekçe",
                tagline = "Resmî yazışma şablonları ve hızlı çıktı",
                icon = Icons.Default.Article,
                accentColor = Color(0xFF7C3AED),
                gradientLight = listOf(Color(0xFF3B0764), Color(0xFF6D28D9), Color(0xFF7C3AED)),
                gradientDark = listOf(Color(0xFF2E1065), Color(0xFF4C1D95), Color(0xFF6D28D9)),
                capabilities = listOf("Şablonlar", "Oto Doldur", "PDF")
            )
        )
    }

    val activeModule = modules.firstOrNull { it.subPage == currentSubPage } ?: modules.first()
    val heroColors = if (isDarkTheme) activeModule.gradientDark else activeModule.gradientLight
    val cardBg = if (isDarkTheme) Color(0xFF13223D) else Color.White
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val classBadgeLabel = "${classRoom.gradeLevel}/${classRoom.section} • ${students.size} Öğrenci"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 88.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. LUMINOUS MODÜL HERO KARTI
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("teacher_room_coming_soon_card"),
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 8.dp,
                color = Color.Transparent
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(heroColors))
                ) {
                    // Dekoratif ışık küreleri
                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = 40.dp, y = (-36).dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.09f))
                    )
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .align(Alignment.BottomStart)
                            .offset(x = (-24).dp, y = 28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.07f))
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Üst Rozet Şeridi: Sınıf Bilgisi + Yakında Durumu
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.School,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = classBadgeLabel,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0x38FBBF24),
                                border = BorderStroke(1.dp, Color(0x88FDE68A))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = Color(0xFFFDE68A),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "HAZIRLANIYOR",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.5.sp,
                                        color = Color(0xFFFDE68A)
                                    )
                                }
                            }
                        }

                        // Merkez Modül Kimliği
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.32f)),
                                modifier = Modifier.size(58.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = activeModule.icon,
                                        contentDescription = activeModule.title,
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeModule.title,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = activeModule.tagline,
                                    fontSize = 12.5.sp,
                                    color = Color.White.copy(alpha = 0.86f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Planlanan Çıktı Çipleri
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeModule.capabilities.forEach { cap ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = cap,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. AKTİF ARAÇ HIZLI GEÇİŞ KARTI: OPTİK SINAV
            val emerald = Color(0xFF10B981)
            Surface(
                onClick = onBackToClassList,
                shape = RoundedCornerShape(18.dp),
                color = cardBg,
                border = BorderStroke(1.2.dp, emerald.copy(alpha = if (isDarkTheme) 0.55f else 0.45f)),
                shadowElevation = if (isDarkTheme) 0.dp else 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 68.dp)
                    .testTag("teacher_room_back_home_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.5.dp)
                            .height(68.dp)
                            .background(emerald)
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(emerald.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.FactCheck,
                                contentDescription = "Optik Sınav",
                                tint = emerald,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Optik Sınav",
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryText
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = emerald.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "AKTİF",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = emerald,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Form, kamera okuma ve karne analizi",
                                fontSize = 11.5.sp,
                                color = secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Optik Sınava Geç",
                            tint = emerald,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // 3. ASİSTAN EVRAK MODÜLLERİ (İNTERAKTİF GEÇİŞ LİSTESİ)
            Text(
                text = "Evrak Modülleri",
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = secondaryText,
                modifier = Modifier.padding(start = 4.dp, top = 2.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                modules.forEach { module ->
                    val isCurrent = module.subPage == activeModule.subPage
                    Surface(
                        onClick = { onSelectSubPage(module.subPage) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isCurrent) {
                            module.accentColor.copy(alpha = if (isDarkTheme) 0.18f else 0.08f)
                        } else cardBg,
                        border = BorderStroke(
                            width = if (isCurrent) 1.5.dp else 1.dp,
                            color = if (isCurrent) module.accentColor.copy(alpha = 0.7f) else cardBorder
                        ),
                        shadowElevation = if (!isDarkTheme && !isCurrent) 1.dp else 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 62.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(62.dp)
                                    .background(module.accentColor)
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(module.accentColor.copy(alpha = if (isDarkTheme) 0.24f else 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = module.icon,
                                        contentDescription = null,
                                        tint = if (isDarkTheme) Color.White else module.accentColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = module.title,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = module.tagline,
                                        fontSize = 11.sp,
                                        color = secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Seçili",
                                        tint = module.accentColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isDarkTheme) Color(0x28334E68) else Color(0xFFF1F5F9)
                                    ) {
                                        Text(
                                            text = "Yakında",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = secondaryText,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
