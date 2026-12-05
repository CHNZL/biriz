package com.example.util

import com.example.BuildConfig

/**
 * BİRİZ — Tanıtım ve Kullanım Kılavuzu için tek merkezli (Single Source of Truth) içerik deposu.
 *
 * Uygulamaya yeni özellikler eklendikçe veya mevcut ekranlar düzenlendikçe yalnızca bu dosyadaki
 * [LAST_UPDATED_DATE], [LATEST_HIGHLIGHTS] ve [sections] bölümlerinin güncellenmesi yeterlidir.
 * Hem uygulama içi kılavuz penceresi hem de indirilebilir PDF kılavuz bu kaynaktan otomatik beslenir.
 */
object AppUserGuideContent {

    const val GUIDE_TITLE = "Tanıtım ve Kullanım Kılavuzu"
    const val BRAND_TITLE = "BİRİZ"
    const val GUIDE_SUBTITLE = "İlkokul Dijital Sınıf ve Veli Yönetim Sistemi"

    /**
     * Kılavuzun son güncellenme tarihi. İlk sayfada ve PDF kapağında görünür.
     */
    const val LAST_UPDATED_DATE = "5 Aralık 2026"

    val appVersionLabel: String
        get() = "v${BuildConfig.VERSION_NAME}"

    const val WELCOME_INTRO =
        "BİRİZ; ilkokul sınıf öğretmenleri, veliler ve öğrenciler arasında güvenli, hızlı ve düzenli bir dijital köprü kuran kapsamlı sınıf yönetimi uygulamasıdır. " +
            "Sınıf listesi, oturma planı, yıldızlar sınıfı, kitaplık okuma takibi, günlük testler, turnuvalar, duyuru-anket ve güvenli mesajlaşma araçlarının tamamı tek çatı altında sunulur."

    val LATEST_HIGHLIGHTS: List<String> = listOf(
        "Günün Soruları için başlangıç ve bitiş tarihi aralığı eklendi: Öğrenciler belirlenen tarihler arasında çözdüklerinde yıldız kazanır; öğretmenler mevcut ve kısmen cevaplanmış etkinliklerin bitiş tarihini 'Süreyi Uzat' butonuyla mevcut cevap ve yıldızları koruyarak anında uzatabilir.",
        "Sınıf Kitaplığında öğrenciler sevdikleri kitapları diledikleri kadar tekrar okuyabilir; ancak Kitap Kurdu yıldız ödülü her kitapta yalnızca ilk okumada verilir ve daha önce okunan kitaplar açıkça işaretlenir.",
        "Günün Soruları veli ekranında aktif yıldızlı görevler en üstte altın vurgulu kartlarla öne çıkar; süresi dolan görevler ise yıldızsız telafi olarak çözülüp başarı grafiğine işlenir.",
        "Günün Soruları ekranına Çoktan Seçmeli, Doğru/Yanlış ve Kısa Cevap türlerini destekleyen Excel (.xlsx) şablon indirme ve toplu soru yükleme eklendi.",
        "Günün Soruları ekranında kamera veya galeriden fotoğraf seçerek soru ve şıkları doğrudan cihaz üzerinden hızlıca metne aktarma eklendi."
    )

    data class GuideFeatureItem(
        val heading: String,
        val description: String
    )

    data class GuideSection(
        val id: String,
        val order: Int,
        val shortLabel: String,
        val emoji: String,
        val title: String,
        val audienceBadge: String,
        val accentColorHex: Long,
        val summary: String,
        val items: List<GuideFeatureItem>,
        val tips: List<String> = emptyList()
    )

    val sections: List<GuideSection> = listOf(
        GuideSection(
            id = "getting_started",
            order = 1,
            shortLabel = "Başlangıç",
            emoji = "🚀",
            title = "Giriş, Rol Seçimi ve Kurulum",
            audienceBadge = "Herkes",
            accentColorHex = 0xFF0EA5E9,
            summary = "BİRİZ'e Google hesabınızla saniyeler içinde güvenli giriş yapabilir, öğretmen ya da veli olarak hemen başlayabilirsiniz.",
            items = listOf(
                GuideFeatureItem(
                    heading = "Google ile Tek Tık Güvenli Giriş",
                    description = "Ayrı şifre ezberlemeye gerek olmadan Google hesabınızla oturum açılır. Tüm veriler bulutta güvenle saklanır ve cihaz değiştirseniz bile kaybolmaz."
                ),
                GuideFeatureItem(
                    heading = "KVKK ve Kullanım Şartları Güvencesi",
                    description = "İlk girişte KVKK Aydınlatma Metni ve Kullanım Şartları onaylanarak öğrenci ve veli gizliliği koruma altına alınır."
                ),
                GuideFeatureItem(
                    heading = "Öğretmen Sınıf Kurulum Sihirbazı",
                    description = "Öğretmen rolü seçildiğinde okul, sınıf seviyesi ve şube bilgileri girilerek sınıf oluşturulur; velilerle paylaşılacak özel Sınıf Kodu ve QR kod otomatik üretilir."
                ),
                GuideFeatureItem(
                    heading = "Veli Olarak Öğrenciye Bağlanma",
                    description = "Veliler, öğretmenin paylaştığı Sınıf Kodu veya QR Kod ile öğrencilerini seçerek sınıfa katılır. Birden fazla çocuğu olan veliler profil menüsünden tüm öğrencilerini ekleyip aralarında geçiş yapabilir."
                )
            ),
            tips = listOf(
                "Henüz üye olmayan ziyaretçiler de giriş ekranındaki kılavuz simgesinden tüm özellikleri inceleyebilir ve PDF kılavuzu indirebilir."
            )
        ),
        GuideSection(
            id = "classroom_management",
            order = 2,
            shortLabel = "Sınıf",
            emoji = "🏫",
            title = "Sınıf Yönetimi: Liste, Oturma Planı ve Gruplar",
            audienceBadge = "Öğretmen",
            accentColorHex = 0xFF14B8A6,
            summary = "Sınıf içi organizasyonu dakikalardan saniyelere indiren dijital yönetim araçları.",
            items = listOf(
                GuideFeatureItem(
                    heading = "Sınıf Listesi ve Veli Eşleştirme",
                    description = "Öğrencileri okul numarası ve ad-soyad bilgileriyle tek tek veya Excel (.xlsx) dosyasıyla toplu olarak ekleyebilirsiniz. Hangi öğrencinin hangi veli hesabıyla eşleştiğini anlık görebilir, liste çıktısını PDF veya Excel olarak paylaşabilirsiniz."
                ),
                GuideFeatureItem(
                    heading = "Görsel Oturma Planı",
                    description = "Sınıf sıra düzeninize uygun yerleşim haritası oluşturabilir; öğrencileri manuel yerleştirebilir ya da planlı/rastgele oturma kurallarıyla yeni düzen kurabilirsiniz. Hazırlanan planı tek tıkla PDF olarak indirebilirsiniz."
                ),
                GuideFeatureItem(
                    heading = "Çalışma Grubu Oluşturucu",
                    description = "Proje, deney ve sınıf içi grup etkinlikleri için öğrenci sayısına veya grup adedine göre dengeli çalışma grupları kurabilir, sonuçları PDF veya Excel olarak kaydedebilirsiniz."
                )
            ),
            tips = listOf(
                "Yeni eğitim yılı başında öğrenci listesini Excel şablonuyla içe aktarmak sınıf kurulumunu çok hızlandırır."
            )
        ),
        GuideSection(
            id = "lesson_tools",
            order = 3,
            shortLabel = "Ders",
            emoji = "✨",
            title = "Ders Araçları, Program ve Günlük Test",
            audienceBadge = "Öğretmen & Veli",
            accentColorHex = 0xFF6366F1,
            summary = "Ders işleyişini kolaylaştıran, öğrencilerin ilgisini artıran etkileşimli ders ve takip modülleri.",
            items = listOf(
                GuideFeatureItem(
                    heading = "Haftalık Ders Programı ve Günlük Saat Ayarları",
                    description = "Haftalık ders saatleri, teneffüs ve öğle arası süreleri hem öğretmen hem de veli ekranında düzenli şekilde görüntülenir. Öğretmen, belirli günlere özel ders veya teneffüs saati (ör. Cuma öğle arası düzenlemesi) tanımlayabilir; programı PDF veya Excel olarak paylaşabilir."
                ),
                GuideFeatureItem(
                    heading = "Şanslı Öğrenci Seçici",
                    description = "Derste söz hakkı vermek, görev dağıtmak veya etkinlik seçimi yapmak için adil ve eğlenceli rastgele öğrenci seçme aracı sunar."
                ),
                GuideFeatureItem(
                    heading = "Sınıf İçi Zamanlayıcı",
                    description = "Okuma, sınav veya grup etkinliği sürelerini görsel geri sayım sayacı ile kolayca yönetebilirsiniz."
                ),
                GuideFeatureItem(
                    heading = "Günlük Test (Mini Sınav), Tarih Aralığı, Excel'den Yükleme ve Fotoğraftan Tarama",
                    description = "Öğretmenler konu pekiştirme sorularını elle yazabilir, hazır Excel (.xlsx) şablonunu indirip Çoktan Seçmeli, Doğru/Yanlış ve Kısa Cevap türlerinde topluca yükleyebilir veya test sayfasının fotoğrafını seçerek hızlıca metne aktarabilir. Her etkinlik için başlangıç ve bitiş (son yıldız) tarihi belirlenebilir; mevcut ve kısmen cevaplanmış etkinliklerin bitiş süresi kart üzerindeki 'Süreyi Uzat' butonuyla öğrenci cevap ve yıldızları korunarak anında güncellenebilir. Veliler aktif yıldızlı görevleri en üstte altın vurgulu kartlarla görür; süresi dolan görevler de yıldız ödülü olmadan telafi amaçlı çözülerek öğrencinin ders başarı istatistiklerine işlenir."
                ),
                GuideFeatureItem(
                    heading = "Akıllı Tahta Yansıtma",
                    description = "Üst çubuktaki Akıllı Tahta simgesiyle sınıf tahtasından ders araçlarına ve ekranlara hızlı erişim sağlayabilirsiniz."
                )
            ),
            tips = listOf(
                "Veliler, Ders Programı ekranından ertesi günün derslerini kontrol ederek çanta hazırlığını kolayca takip edebilir."
            )
        ),
        GuideSection(
            id = "stars_classroom",
            order = 4,
            shortLabel = "Yıldızlar",
            emoji = "⭐",
            title = "Yıldızlar Sınıfı (Davranış ve Ödül Takibi)",
            audienceBadge = "Öğretmen & Veli",
            accentColorHex = 0xFFF59E0B,
            summary = "Olumlu sınıf davranışlarını teşvik eden, öğrenci motivasyonunu yüksek tutan yıldız ve ödül sistemi.",
            items = listOf(
                GuideFeatureItem(
                    heading = "Kategorili Yıldız Puanlama",
                    description = "Ödev sorumluluğu, derse katılım, yardımseverlik, düzen ve kitap okuma gibi kategorilerde tek dokunuşla yıldız verilebilir veya düzeltme yapılabilir."
                ),
                GuideFeatureItem(
                    heading = "Anlık Veli Takibi",
                    description = "Veliler, çocuklarının kazandığı yıldızları, toplam puanını ve gelişim geçmişini kendi panellerinden şeffaf biçimde izler."
                ),
                GuideFeatureItem(
                    heading = "Ödül ve Motivasyon",
                    description = "Belirlenen yıldız hedeflerine ulaşan öğrenciler için sınıf içi ödül ve takdir süreçleri düzenli şekilde takip edilir."
                )
            ),
            tips = listOf(
                "Gün sonunda toplu yıldız değerlendirmesi yapmak velilerin akşam bildirimlerle çocuklarını tebrik etmesini kolaylaştırır."
            )
        ),
        GuideSection(
            id = "library",
            order = 5,
            shortLabel = "Kitaplık",
            emoji = "📚",
            title = "Sınıf Kitaplığı ve Okuma Takibi",
            audienceBadge = "Öğretmen & Veli",
            accentColorHex = 0xFF10B981,
            summary = "Sınıf kütüphanesini düzenli yönetin, öğrencilerin okuma alışkanlığını istatistikler ve karnelerle destekleyin.",
            items = listOf(
                GuideFeatureItem(
                    heading = "Kitap Envanteri ve Ödünç İşlemleri",
                    description = "Sınıf kitaplığındaki tüm kitaplar sayfa sayısı ve yazar bilgisiyle kaydedilir; kimin hangi kitabı ne zaman aldığı ve iade ettiği anlık izlenir."
                ),
                GuideFeatureItem(
                    heading = "Veli ve Öğrenci Kitap İşaretleme",
                    description = "Öğrenciler ve veliler, Kitaplık bölümünden okudukları kitapları 'Bitti' olarak işaretleyip bitirme tarihini girebilir, yeni başladıkları kitapları ekleyebilir veya öğretmen onayına talep gönderebilir."
                ),
                GuideFeatureItem(
                    heading = "Tekrar Okuma ve İlk Okuma Yıldız Kuralı",
                    description = "Öğrenciler sevdikleri bir kitabı diledikleri kadar tekrar ödünç alıp okuyabilirler. Ödünç verme, iade alma ve veli talep ekranlarında öğrencinin kitabı daha önce okuduğu açıkça belirtilir; Kitap Kurdu yıldız ödülü her kitapta yalnızca ilk okumada verilir, 2. ve sonraki okumalarda okuma kaydı işlenir ancak yıldız eklenmez (0 ⭐)."
                ),
                GuideFeatureItem(
                    heading = "Okuma Karnesi ve PDF / Excel Raporları",
                    description = "En çok kitap okuyanlar, en çok sayfa okuyanlar, günlük ortalama okuma sayfası ve öğrenci bazlı okuma karneleri tek tıkla PDF veya Excel olarak oluşturulabilir."
                )
            ),
            tips = listOf(
                "Kitap bitiş tarihlerini düzenli girmek aylık ve dönemlik okuma raporlarının tam doğru çıkmasını sağlar.",
                "Aynı kitabı tekrar okuyan öğrenciler okuma alışkanlığını pekiştirmeye devam ederken, ilk okuma yıldız kuralı sayesinde sınıf içi yıldız dengesi adil biçimde korunur."
            )
        ),
        GuideSection(
            id = "tournaments",
            order = 6,
            shortLabel = "Turnuva",
            emoji = "🏆",
            title = "Sınıf Turnuva Merkezi",
            audienceBadge = "Öğretmen & Veli",
            accentColorHex = 0xFFEA580C,
            summary = "Satranç, mangala, bilgi yarışması ve sınıf etkinlikleri için profesyonel turnuva ve fikstür yönetimi.",
            items = listOf(
                GuideFeatureItem(
                    heading = "4 Farklı Turnuva Formatı",
                    description = "Eleme, Lig, Grup ve Grup + Eleme seçenekleriyle sınıf mevcuduna uygun turnuvayı saniyeler içinde oluşturabilirsiniz."
                ),
                GuideFeatureItem(
                    heading = "Canlı Skor, Puan Durumu ve Eleme Ağacı",
                    description = "Girilen maç skorları puan tablosunu ve üst tur eşleşmelerini otomatik günceller. Veliler turnuva ilerleyişini canlı izleyebilir."
                ),
                GuideFeatureItem(
                    heading = "Resmi Turnuva PDF Raporu",
                    description = "Güncel fikstür, puan durumu, eleme ağacı şeması ve podyum sonuçları tek tıkla yazdırılabilir PDF olarak dışa aktarılır."
                )
            ),
            tips = listOf(
                "Turnuva sonunda PDF raporu indirip sınıf panosuna asarak öğrencilerin heyecanını ikiye katlayabilirsiniz."
            )
        ),
        GuideSection(
            id = "communication",
            order = 7,
            shortLabel = "İletişim",
            emoji = "💬",
            title = "İletişim: Duyurular, Anketler ve Mesajlaşma",
            audienceBadge = "Öğretmen & Veli",
            accentColorHex = 0xFF2563EB,
            summary = "Sınıf içi tüm iletişimi dağınıklıktan kurtaran, okundu takibine ve sessiz saat korumasına sahip haberleşme merkezi.",
            items = listOf(
                GuideFeatureItem(
                    heading = "Duyurular ve Okunma Raporu",
                    description = "Tüm sınıfa veya yalnızca seçili öğrencilerin velilerine duyuru gönderebilirsiniz. Duyuru detayındaki üst Rapor butonundan kimlerin ne zaman okuduğunu en yeni okuyandan eskiye doğru sıralı biçimde görebilirsiniz."
                ),
                GuideFeatureItem(
                    heading = "Duyuru Düzenleme ve WhatsApp Paylaşımı",
                    description = "Bir duyuru düzenlendiğinde velilerin güncel metni kaçırmaması için okunma bilgisi otomatik sıfırlanır. Her duyuru tek dokunuşla WhatsApp üzerinden de paylaşılabilir."
                ),
                GuideFeatureItem(
                    heading = "Tek Oy Kurallı Veli Anketleri",
                    description = "Duyurulara anket ekleyerek gezi, toplantı veya etkinlik kararlarını hızlıca oylayabilirsiniz. Her öğrenci velisi tek oy kullanır ve sonuçlar yüzdelik grafiklerle anlık görünür."
                ),
                GuideFeatureItem(
                    heading = "Güvenli Bireysel Sohbet ve Sessiz Saatler",
                    description = "Öğretmen ve veli arasında alıntılama ve fotoğraf/belge paylaşımı destekli bireysel sohbet bulunur. Sessiz Saatler özelliğiyle mesai dışı gönderimler zamanlanabilir veya bildirimler ertelenebilir."
                )
            ),
            tips = listOf(
                "Önemli duyurulardan sonra üstteki Rapor ekranından henüz okumayan velileri hızlıca tespit edebilirsiniz."
            )
        ),
        GuideSection(
            id = "settings_and_updates",
            order = 8,
            shortLabel = "Ayarlar",
            emoji = "⚙️",
            title = "Profil, Tema, Bildirimler ve Güncellemeler",
            audienceBadge = "Herkes",
            accentColorHex = 0xFF7C3AED,
            summary = "Uygulamayı kendi konforunuza göre kişiselleştirin, bildirimleri yönetin ve her zaman en güncel sürümde kalın.",
            items = listOf(
                GuideFeatureItem(
                    heading = "Açık / Koyu Tema ve Yazı Boyutu",
                    description = "Profil menüsünden tek tıkla Açık veya Koyu tema arasında geçiş yapabilir, ilgili ekranlardaki A- / A+ tuşlarıyla metin boyutunu göz konforunuza göre ayarlayabilirsiniz."
                ),
                GuideFeatureItem(
                    heading = "Kategori Bazlı Bildirim Tercihleri",
                    description = "Duyuru, mesaj, kitaplık, yıldızlar ve turnuva gibi bildirim kategorilerini ayrı ayrı açıp kapatabilir, kendinize özel Sessiz Saatler aralığı belirleyebilirsiniz."
                ),
                GuideFeatureItem(
                    heading = "Sürüm Bilgisi ve Uygulama İçi Güncelleme",
                    description = "Profil menüsündeki Sürüm Bilgisi bölümünden kurulu sürümünüzü görebilir ve yeni güncellemeleri tek tıkla denetleyip kurabilirsiniz."
                ),
                GuideFeatureItem(
                    heading = "Güncel Kılavuz ve PDF İndirme",
                    description = "Uygulamaya eklenen her yeni özellikle birlikte bu kılavuz da güncellenir. İstediğiniz zaman profil başlığındaki renkli kılavuz simgesine dokunarak okuyabilir veya PDF olarak indirebilirsiniz."
                )
            ),
            tips = listOf(
                "Profil menüsündeki Çıkış bölümünde hem 'Uygulamadan Çıkış' (oturum açık kalır) hem de 'Hesabı Kapat Çık' seçenekleri bulunur."
            )
        )
    )
}
