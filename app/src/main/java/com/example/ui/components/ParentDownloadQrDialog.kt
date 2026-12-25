package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.screens.CommDesignTokens
import com.example.ui.screens.CommGradientActionButton
import com.example.ui.screens.CommGradientDialogHeader
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkSurface
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.QrCodeHelper

/**
 * Velilerin BİRİZ uygulamasını (Biriz.apk) doğrudan telefonlarına indirebilmeleri için
 * ekranda tam boyutlu Karekod (QR Code) ve indirme bağlantısı gösteren modern M3 Modal Diyaloğu.
 */
@Composable
fun ParentDownloadQrDialog(
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onPrintParentCards: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val downloadUrl = QrCodeHelper.LATEST_APK_DOWNLOAD_URL

    val qrBitmap = remember(downloadUrl) {
        QrCodeHelper.generateQrBitmap(
            content = downloadUrl,
            size = 400,
            foregroundColor = android.graphics.Color.parseColor("#13294B")
        )
    }

    val surfaceBg = if (isDarkTheme) BirizDarkSurface else Color.White
    val borderCol = if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .testTag("parent_download_qr_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Veli Uygulama İndirme",
                    subtitle = "BİRİZ Android (APK)",
                    icon = Icons.Default.QrCode2,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Karekod Gösterim Alanı
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(2.dp, if (isDarkTheme) BirizTurquoise else Color(0xFF7DD3FC)),
                        shadowElevation = 6.dp,
                        modifier = Modifier.size(216.dp)
                    ) {
                        Box(
                            modifier = Modifier.padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (qrBitmap != null) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "BİRİZ APK İndirme Karekodu",
                                    modifier = Modifier.size(188.dp)
                                )
                            } else {
                                Text("Karekod yüklenemedi", fontSize = 12.sp, color = Color.Gray)
                            }
                        }
                    }

                    // İndirme Bağlantısı Kutusu (48dp)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                val clip = ClipData.newPlainText("BİRİZ İndirme Bağlantısı", downloadUrl)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(clip)
                                Toast.makeText(context, "İndirme bağlantısı kopyalandı! 📋", Toast.LENGTH_SHORT).show()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Doğrudan Bağlantı",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                )
                                Text(
                                    text = downloadUrl,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Kopyala",
                                tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    // Eylem Butonları (48dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(
                                        Intent.EXTRA_TEXT,
                                        "BİRİZ Okul ve Sınıf İletişim Uygulamasını indirmek için aşağıdaki bağlantıya tıklayabilirsiniz:\n$downloadUrl"
                                    )
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "BİRİZ İndirme Linkini Paylaş"))
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.2.dp, if (isDarkTheme) BirizTurquoise else BirizNavyPrimary),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = null,
                                tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Paylaş",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                            )
                        }

                        if (onPrintParentCards != null) {
                            CommGradientActionButton(
                                text = "Kupon Yazdır",
                                icon = Icons.Default.FileDownload,
                                gradient = CommDesignTokens.heroGradient(isDarkTheme),
                                onClick = {
                                    onDismiss()
                                    onPrintParentCards()
                                },
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                    }
                }
            }
        }
    }
}
