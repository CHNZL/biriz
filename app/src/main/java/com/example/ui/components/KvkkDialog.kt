package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.screens.CommDesignTokens
import com.example.ui.screens.CommGradientActionButton
import com.example.ui.screens.CommGradientDialogHeader
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.ui.theme.BirizTurquoiseSoft

/**
 * BİRİZ Güncellenmiş 6698 Sayılı KVKK Aydınlatma ve Açık Rıza Metni Penceresi
 */
@Composable
fun KvkkDialog(
    onDismissRequest: () -> Unit,
    onAcceptAndClose: () -> Unit = onDismissRequest,
    isDarkTheme: Boolean = false,
    isReadOnly: Boolean = false
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .padding(vertical = 20.dp)
                .testTag("kvkk_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            shadowElevation = 18.dp,
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "KVKK Aydınlatma Metni",
                    subtitle = "6698 Sayılı Kanun • Veri Güvencesi",
                    icon = Icons.Default.Shield,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismissRequest
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {

                // Bilgi Rozeti
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isDarkTheme) Color(0x2828B8C2) else Color(0xFFEFF6FF),
                    border = BorderStroke(
                        1.dp,
                        if (isDarkTheme) BirizTurquoise.copy(alpha = 0.35f) else Color(0xFFBFDBFE)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Hem Öğretmen hem de Veli rolüyle devam edebilmek için bu aydınlatma metninin onaylanması zorunludur.",
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDarkTheme) Color(0xFFE2E8F0) else BirizNavyPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Kaydırılabilir Hukuki Metin Alanı
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 370.dp)
                        .background(
                            if (isDarkTheme) Color(0xFF0F1A30) else Color(0xFFF8FAFC),
                            RoundedCornerShape(16.dp)
                        )
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Column {
                        KvkkSectionTitle("1. Veri Sorumlusu, Amaç ve Kapsam", isDarkTheme)
                        KvkkBodyText(
                            "BİRİZ İlkokul Dijital Sınıf ve Veli Asistanı platformu olarak; 6698 sayılı Kişisel Verilerin Korunması Kanunu ('KVKK') ve Milli Eğitim Bakanlığı veri mahremiyeti ilkeleri doğrultusunda, sınıf öğretmenleri ile öğrenci velileri arasındaki eğitsel iletişimi ve sınıf yönetimi süreçlerini güvenli, şeffaf ve reklamsız bir ortamda yürütmekteyiz.",
                            isDarkTheme
                        )

                        KvkkSectionTitle("2. Bağımsız Öğrenci Hesabı Bulunmaması (Çocuk Güvenliği)", isDarkTheme)
                        KvkkBodyText(
                            "BİRİZ platformunda ilkokul çağındaki çocukların dijital güvenliğini korumak amacıyla kesinlikle 'Öğrenci' adında bağımsız bir kullanıcı hesabı açılmaz ve öğrenciler doğrudan sisteme giriş yapmaz. Öğrencilere ait eğitsel gelişim verileri yalnızca yetkili sınıf öğretmeni ve tekil katılım koduyla doğrulanmış kendi velisi tarafından görüntülenebilir.",
                            isDarkTheme
                        )

                        KvkkSectionTitle("3. Rol Bazlı İşlenen Kişisel Veriler", isDarkTheme)
                        KvkkBodyText(
                            "• Öğretmen Rolü Kapsamında: Ad-soyad, Google kimlik doğrulama e-postası, görev yapılan il/ilçe/okul ve şube bilgisi, haftalık ders programı, akıllı oturma planı, çalışma grupları, sınıf kitaplığı, eğitsel turnuvalar, sınıf duyuruları/anketleri ve anlık bildirim tercihleri.\n" +
                            "• Veli Rolü Kapsamında: Ad-soyad, Google kimlik doğrulama e-postası, yakınlık derecesi, isteğe bağlı iletişim numarası, öğretmenin ürettiği 8 haneli tekil Veli Katılım Kodu ile yapılan öğrenci eşleşmesi, öğretmen-veli birebir mesajlaşmaları, duyuru okundu/anket yanıtları ve bildirim tercihleri.\n" +
                            "• Öğrenci Eğitsel Takip Verileri: Okul numarası, ad-soyad, cinsiyet, sıra ve çalışma grubu yerleşimi, kazanılan davranış/gelişim yıldızları, okunan kitap kayıtları ve sınıf içi turnuva eşleşmeleri.",
                            isDarkTheme
                        )

                        KvkkSectionTitle("4. Tek Şube – Tek Öğretmen ve Veli İzolasyonu Güvencesi", isDarkTheme)
                        KvkkBodyText(
                            "Her ilkokul şubesi (Örn: Sivas Merkez Süleyman Sami Kepenek İlkokulu 4/D) aynı anda yalnızca tek bir yetkili sınıf öğretmenine tahsis edilir. Veliler ise yalnızca kendilerine özel üretilen 8 haneli Veli Katılım Kodu veya karekod ile kendi çocuklarının eğitim bilgilerine erişebilir; diğer öğrencilerin özel mesajlarını veya kişisel verilerini göremezler.",
                            isDarkTheme
                        )

                        KvkkSectionTitle("5. Akıllı Tahta ve Bulut Senkronizasyon Güvenliği", isDarkTheme)
                        KvkkBodyText(
                            "Sınıf içi Akıllı Tahta ('cihanogretmen.com/tahta') bağlantılarında yalnızca öğretmenin başlattığı tek kullanımlık oturum kodu üzerinden eğitsel modüller (oturma planı, gruplar, yıldızlar, kitaplık, turnuva, zamanlayıcı ve eğitim ekranı) yansıtılır. Veli özel mesajlaşmaları veya kişisel iletişim bilgileri hiçbir koşulda Akıllı Tahta ekranına aktarılmaz.",
                            isDarkTheme
                        )

                        KvkkSectionTitle("6. Veri Saklama, 'Unutulma Hakkı' ve Kalıcı Hesap Silme", isDarkTheme)
                        KvkkBodyText(
                            "Kişisel verileriniz hiçbir zaman reklam, profilleme veya ticari pazarlama amacıyla üçüncü taraflarla paylaşılmaz. Öğretmen ve veli kullanıcılarımız uygulama içerisinden diledikleri anda 'Rolümü Sil' veya 'Hesabımı Kalıcı Olarak Sil' özelliğini kullanarak hem kimlik doğrulama (Authentication) hesaplarını hem de bulut veritabanındaki ('users', 'classrooms' ve tüm alt koleksiyonlar) verilerini geri döndürülemez biçimde anında silebilirler.",
                            isDarkTheme
                        )

                        KvkkSectionTitle("7. KVKK Madde 11 Kapsamındaki Haklarınız", isDarkTheme)
                        KvkkBodyText(
                            "Kullanıcılarımız KVKK'nın 11. maddesi uyarınca; kişisel verilerinin işlenip işlenmediğini öğrenme, işlenme amacına uygun kullanılıp kullanılmadığını denetleme, eksik veya yanlış işlenmiş verilerin düzeltilmesini isteme ve verilerin kalıcı olarak silinmesini/yok edilmesini talep etme haklarına sahiptir.",
                            isDarkTheme
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Butonlar
                if (isReadOnly) {
                    CommGradientActionButton(
                        text = "Anladım ve Kapat",
                        icon = Icons.Default.CheckCircle,
                        gradient = CommDesignTokens.heroGradient(isDarkTheme),
                        onClick = onDismissRequest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kvkk_close_readonly_button")
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismissRequest,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isDarkTheme) Color(0xFF334E68) else Color(0xFFCBD5E1)
                            )
                        ) {
                            Text(
                                "Vazgeç",
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color.White else BirizNavyPrimary
                            )
                        }
                        CommGradientActionButton(
                            text = "Okudum & Onayla",
                            icon = Icons.Default.CheckCircle,
                            gradient = CommDesignTokens.heroGradient(isDarkTheme),
                            onClick = onAcceptAndClose,
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("kvkk_accept_button")
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun KvkkSectionTitle(title: String, isDark: Boolean = false) {
    Text(
        text = title,
        fontWeight = FontWeight.Bold,
        fontSize = 13.5.sp,
        color = if (isDark) BirizTurquoise else BirizNavyPrimary,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
    )
}

@Composable
private fun KvkkBodyText(text: String, isDark: Boolean = false) {
    Text(
        text = text,
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
        color = if (isDark) Color(0xFFE2E8F0) else BirizTextSecondary,
        modifier = Modifier.padding(bottom = 6.dp)
    )
}
