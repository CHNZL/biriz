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
    const val LAST_UPDATED_DATE = "25 Aralık 2026"

    val appVersionLabel: String
        get() = "v${BuildConfig.VERSION_NAME}"

    const val WELCOME_INTRO =
        "BİRİZ; ilkokul sınıf öğretmenleri, veliler ve öğrenciler arasında güvenli, hızlı ve düzenli bir dijital köprü kuran kapsamlı sınıf yönetimi uygulamasıdır. " +
            "Bütüncül modern Stüdyo arayüzü altında sınıf listesi, oturma planı, yıldızlar sınıfı, sürpriz hediye ve doğum günü kutlamaları, kitaplık okuma takibi, günlük testler, turnuvalar, öğretmenlere özel Asistan (Optik Sınav, Zümre & Veli Toplantısı, Sosyal Kulüp, Okul Gezisi ve Hazır Dilekçe), Veli Sınavlarım karne ekranı, duyuru-anket ve güvenli mesajlaşma tek çatı altında sunulur."

    val LATEST_HIGHLIGHTS: List<String> = listOf(
        "Uygulama %100 Bütüncül Stüdyo Tasarımına Kavuştu: Giriş, Rol Seçimi, Kurulum, Öğretmen ve Veli portalları, KVKK/Sözleşme ve tüm onay pencereleri Açık/Koyu tema uyumlu modern Okyanus-Turkuaz Stüdyo dilinde ve ergonomik dokunma hedefleriyle yenilendi.",
        "Genişletilmiş Öğretmen Asistanı & Belge Stüdyosu: Klasik bordo tam sayfa (A4) ve %50 kağıt tasarruflu 2 öğrencilik yarım sayfa (A5 Mini) optik form, yakınlaştırma destekli optik önizleme ve OMR okuyucunun yanında; Zümre Toplantısı, Veli Toplantısı, Sosyal Kulüp, Okul Gezisi ve Hazır Dilekçe modülleriyle resmi PDF çıktıları eklendi.",
        "Veli Sınavlarım & Kişisel Optik Karne Görüntüleyici: Veliler çocuklarının optik sınav sonuçlarını, ders bazlı doğru/yanlış analizlerini, yakınlaştırılabilir kişisel optik form önizlemesini ve sınav karnesi PDF'ini doğrudan kendi panellerinden inceleyip indirebilir.",
        "Sürpriz Hediyeler, Gizli Doğum Günü Planlaması & Birleşik Hediye Takibi: Öğretmenler 7 özel gün temasıyla 4 animasyonlu kutu ve gizli doğum günü (varsayılan 100 ⭐) planlar; öğrenciler kazandıkları kadar yıldızı arkadaşlarına paylaşabilir, veliler ise 🎁 Hediyelerim sekmesinden gelen/gönderilen tüm hediyeleri izler.",
        "Gelişmiş Sohbet, Günlük Test & Sınıf Araçları: Mesaj tepkileri, gönderildi/iletildi/okundu zaman çizelgesi, zamanlanmış iletim; Excel ve fotoğraftan test tarama, süre uzatma ve tekrar okuma yıldız koruması tam uyumla çalışır."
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
                    description = "İlk girişte ve rol seçimi ekranında KVKK Aydınlatma Metni ile Kullanım Şartları incelenip onaylanarak öğrenci ve veli gizliliği koruma altına alınır."
                ),
                GuideFeatureItem(
                    heading = "Öğretmen Sınıf Kurulum Sihirbazı",
                    description = "Öğretmen rolü seçildiğinde okul, sınıf seviyesi ve şube bilgileri modern kurulum sihirbazıyla girilerek sınıf oluşturulur; velilerle paylaşılacak özel Sınıf Kodu ve QR kod otomatik üretilir."
                ),
                GuideFeatureItem(
                    heading = "Veli Olarak Öğrenciye Bağlanma ve Çoklu Öğrenci",
                    description = "Veliler, öğretmenin paylaştığı Sınıf Kodu veya QR Kod ile öğrencilerini seçerek sınıfa katılır. Birden fazla çocuğu olan veliler profil menüsünden tüm öğrencilerini ekleyip tek dokunuşla aralarında geçiş yapabilir."
                )
            ),
            tips = listOf(
                "Henüz üye olmayan ziyaretçiler de giriş ekranındaki Kılavuz düğmesinden tüm özellikleri inceleyebilir ve PDF kılavuzu indirebilir."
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
                    heading = "Sınıf İçi Zamanlayıcı ve Orantılı Yıldız Ödülü",
                    description = "Okuma, sınav veya grup etkinliği sürelerini görsel geri sayım sayacı ile kolayca yönetebilirsiniz. Etkinlik tamamlandığında geçen süreye orantılı olarak tüm sınıfa tek dokunuşla yıldız ödülü verilebilir."
                ),
                GuideFeatureItem(
                    heading = "Günlük Test (Mini Sınav), Tarih Aralığı, Excel ve Fotoğraftan Tarama",
                    description = "Öğretmenler konu pekiştirme sorularını elle yazabilir, hazır Excel (.xlsx) şablonunu indirip Çoktan Seçmeli, Doğru/Yanlış ve Kısa Cevap türlerinde topluca yükleyebilir veya test sayfasının fotoğrafını çekip/seçerek metne aktarabilir. Her öğrenciye bağlı veli/cihaz sayısı kaç olursa olsun her öğrenci testi yalnızca 1 kez çözebilir. Her etkinlik için başlangıç ve bitiş tarihi belirlenebilir; mevcut etkinliklerin bitiş süresi 'Süreyi Uzat' butonuyla öğrenci cevapları korunarak güncellenir, çözmeyen velilere tek dokunuşla nazik hatırlatma gönderilebilir."
                ),
                GuideFeatureItem(
                    heading = "Akıllı Tahta Yansıtma",
                    description = "Üst çubuktaki Akıllı Tahta simgesiyle sınıf tahtasından ders araçlarına ve ekranlara hızlı erişim sağlayabilirsiniz."
                )
            ),
            tips = listOf(
                "Veliler, Ders Programı ekranından ertesi günün derslerini kontrol ederek çanta hazırlığını kolayca takip edebilir; süresi dolan günlük testleri de yıldızsız telafi amaçlı çözebilir."
            )
        ),
        GuideSection(
            id = "stars_classroom",
            order = 4,
            shortLabel = "Yıldızlar",
            emoji = "⭐",
            title = "Yıldızlar Sınıfı (Davranış, Sıralama ve Hediyelerim)",
            audienceBadge = "Öğretmen & Veli",
            accentColorHex = 0xFFF59E0B,
            summary = "Olumlu sınıf davranışlarını teşvik eden, öğrenci motivasyonunu yüksek tutan yıldız, sıralama ve hediye geçmişi sistemi.",
            items = listOf(
                GuideFeatureItem(
                    heading = "Kategorili Yıldız Puanlama",
                    description = "Ödev sorumluluğu, derse katılım, yardımseverlik, düzen ve kitap okuma gibi kategorilerde tek dokunuşla yıldız verilebilir veya düzeltme yapılabilir."
                ),
                GuideFeatureItem(
                    heading = "Anlık Veli Takibi ve KVKK Korumalı İlk 10 Sıralaması",
                    description = "Veliler, çocuklarının kazandığı yıldızları, toplam puanını, kategori dağılımını ve KVKK korumalı sınıf İlk 10 sıralamasını kendi panellerinden şeffaf biçimde izler."
                ),
                GuideFeatureItem(
                    heading = "🎁 Hediyelerim Sekmesi (Gelen & Gönderdiğim Hediyeler)",
                    description = "Veli Yıldızlar ekranında 'İlk 10 Sıralaması' sekmesinin hemen yanındaki hediye paketi simgesine dokunarak çocuğunuzun aldığı tüm sürpriz, arkadaş ve doğum günü hediyelerini (Gelen) ile arkadaşlarına yolladığı hediyeleri (Gönderdiğim) en yeniden en eskiye sıralı biçimde görebilirsiniz."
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
            id = "gift_events",
            order = 5,
            shortLabel = "Hediyeler",
            emoji = "🎁",
            title = "Sürpriz Hediyeler, Paylaşım ve Doğum Günleri",
            audienceBadge = "Öğretmen & Veli",
            accentColorHex = 0xFFEC4899,
            summary = "Özel günlerde hediye almanın sevincini ve arkadaşlarla paylaşmanın güzelliğini öğrencilere yaşatan temalı kutlama modülü.",
            items = listOf(
                GuideFeatureItem(
                    heading = "7 Özel Gün Teması ve Animasyonlu 4 Hediye Kutusu",
                    description = "Öğretmenler Yılbaşı, Milli Bayram (kırmızı-beyaz Türk bayraklı kutular), Dini Bayram (baklava, sarma, çikolata, şeker ikramları), 23 Nisan, Karne/Tatil, Okul Açılışı veya Genel Sürpriz temalarını seçebilir. Her kutunun yıldız değerini dilediği gibi ayarlayabilir; her öğrenci için kutuların sırası karıştırılarak sunulur."
                ),
                GuideFeatureItem(
                    heading = "Paylaşmak Güzeldir! (Arkadaşlara Yıldız Gönderme)",
                    description = "Öğrenci seçtiği kutudan kazandığı yıldızları kendi hanesine ekler ve ek olarak aynı miktar kadar yıldızı arkadaşlarına iyi dilek notlarıyla hediye edebilir. Her öğrenci adına bağlı farklı veli/cihazlar olsa bile kutu açma ve paylaşım bütçesi öğrenci başına tektir. Öğretmen dağıtım kuralını (ör. herkese en az 1, en çok 10 ⭐ veya serbest dağıtım) seçebilir; öğrenci hakkı bitene kadar tek seferde ya da parça parça paylaşım yapabilir."
                ),
                GuideFeatureItem(
                    heading = "Zamanlama, Geri Sayım, Birleşik Takip Merkezi ve Güvenli Önizleme",
                    description = "Etkinlik anında açılabilir veya belirli tarih-saat için planlanabilir; bitiş süresi eklendiğinde kalan paylaşım süresi öğrencilere gösterilir. Öğretmenler 'Önizle' aracıyla velilere hiç bildirim gitmeden tüm deneyimi test edebilir. '📊 Takip' sekmesi aktif ve geçmiş tüm etkinlikleri, doğum günü hediye durumlarını ve 7 günlük arkadaş doğum günü gönderimlerini tek ekranda toplar."
                ),
                GuideFeatureItem(
                    heading = "🎂 Gizli Planlamalı Öğrenci Doğum Günü Hediyeleri",
                    description = "Öğretmenler '🎂 Doğum Günü' sekmesinden her öğrencinin hediye tarihini ve yıldız miktarını (varsayılan 100 ⭐, hem genel hem öğrenci bazlı değiştirilebilir) önceden planlayabilir. Planlanan gün gelene kadar öğrenci hiçbir şey görmez; günü geldiğinde veli ana sayfasında sürpriz doğum günü kutlaması belirir ve her öğrenci hediyesini yalnızca 1 kez açar."
                ),
                GuideFeatureItem(
                    heading = "💌 Arkadaştan Doğum Günü Hediyeleşmesi (1 Hafta • En Fazla 50 ⭐)",
                    description = "Öğrencinin doğum günü geldiğinde, 1 hafta (7 gün) boyunca sınıf arkadaşlarının ana sayfasında da tebrik ve hediye gönderme kartı görünür. Arkadaşlar kendi kazanılmış yıldız bakiyelerinden en fazla 50 ⭐ olmak üzere (öğrenci başına 1 kez) iyi dilek notuyla doğum günü hediyesi gönderebilir; öğretmen dilediğinde bu özelliği '🎂 Doğum Günü' sekmesinden açıp kapatabilir."
                )
            ),
            tips = listOf(
                "Yeni bir sürpriz etkinliği başlatmadan önce 'Önizle (Test)' butonuyla kutuları ve paylaşım ekranını gerçek yıldız yazmadan güvenle deneyebilirsiniz.",
                "Doğum günü planlamasında tarihleri yıl başında veya dönem içinde tek seferde girip kaydedebilirsiniz; sistem günü gelen öğrencilere sürprizi ve 1 haftalık arkadaş hediyeleşmesini otomatik yönetir."
            )
        ),
        GuideSection(
            id = "library",
            order = 6,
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
            order = 7,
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
            order = 8,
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
                    heading = "Öğrenci Başına Tek Oy Kurallı Veli Anketleri",
                    description = "Duyurulara anket ekleyerek gezi, toplantı veya etkinlik kararlarını hızlıca oylayabilirsiniz. Bir öğrenciye birden fazla veli hesabı veya cihazı bağlı olsa bile her öğrenci adına yalnızca 1 oy kullanılabilir; birden fazla çocuğu olan veliler her öğrencisi için ayrı oy hakkına sahiptir."
                ),
                GuideFeatureItem(
                    heading = "Tepkili, Zamanlanmış & Güvenli Bireysel Sohbet",
                    description = "Öğretmen ve veli arasında alıntılama, emoji tepkileri (kimlerin tepki verdiğini görme/kaldırma), mesaj bilgi zaman çizelgesi (gönderildi/iletildi/okundu) ve fotoğraf/belge paylaşımı destekli bireysel sohbet bulunur. Sessiz Saatler özelliğiyle mesai dışı gönderimler zamanlanabilir veya bildirimler ertelenebilir."
                )
            ),
            tips = listOf(
                "Önemli duyurulardan sonra üstteki Rapor ekranından henüz okumayan velileri hızlıca tespit edebilirsiniz."
            )
        ),
        GuideSection(
            id = "teacher_assistant_optical",
            order = 9,
            shortLabel = "Asistan",
            emoji = "📋",
            title = "Asistan: Optik Sınav, Veli Karne & Belge Merkezi",
            audienceBadge = "Öğretmen & Veli",
            accentColorHex = 0xFF9F1239,
            summary = "Öğretmenler için optik sınav, toplantı tutanağı, kulüp, gezi ve dilekçe belge üreticileri; veliler için kişisel optik sınav karne ve form inceleme merkezi.",
            items = listOf(
                GuideFeatureItem(
                    heading = "Tam Sayfa (A4) & 2 Öğrencilik Mini Yarım Sayfa (A5) Optik Form",
                    description = "Sınav adı, tarih, sınıf düzeyi, 1–6 arası ders, 3/4/5 şık, A–D kitapçık ve yanlış götürme kuralını özelleştirebilirsiniz. Büyük denemeler için klasik Tam Sayfa (A4), mini sınavlar için ortadan makas kesimli 2 Öğrencilik Yarım Sayfa (A5) seçip boş veya sınıf seti PDF üretebilirsiniz."
                ),
                GuideFeatureItem(
                    heading = "Cevap Anahtarı & Yüksek Hassasiyetli Kamera/Galeri OMR",
                    description = "Her kitapçık türü (A/B/C/D) için cevap anahtarını elle, toplu yapıştırarak veya optik okutarak tanımlayın. Dört köşe işaretçisi, perspektif düzeltme ve QR öğrenci kimliğiyle kağıtlar hızla okunur; yakınlaştırma destekli optik form önizlemesinde çift/belirsiz işaretlemeler anında kontrol edilir."
                ),
                GuideFeatureItem(
                    heading = "Önizle & Yayınla, Test Öğrencisi Seçimi ve Veli Sınavlarım",
                    description = "Öğretmen 'Yayınla' tuşuna bastığında önce seçtiği tek öğrencinin veli ekranını uygulama içi canlı önizlemeyle açabilir veya yalnızca seçtiği öğrenci hesabına sessiz test yayını göndererek gerçek veli hesabından doğrulayabilir; hazır olduğunda tek tıkla tüm sınıfa yayınlar. Sınava sonradan katılan veya kağıdı eksik kalan öğrenciler okutulduğunda 'Tüm Sınıfa Güncelle' ile yeni öğrencilerin karneleri velilerine iletilir ve sınıftaki katılımcı sayısı tüm velilerde güncellenir."
                ),
                GuideFeatureItem(
                    heading = "Zümre Toplantısı, Veli Toplantısı, Sosyal Kulüp, Okul Gezisi & Hazır Dilekçe",
                    description = "Asistan menüsündeki diğer sekmelerden dönemlik zümre ve veli toplantı tutanaklarını (hazır gündem maddeleri ve imza çizelgesiyle), sosyal kulüp plan ve üye listelerini, okul gezisi veli izin/katılım belgelerini ve sık kullanılan resmi okul dilekçelerini saniyeler içinde doldurup resmi PDF olarak üretebilirsiniz."
                )
            ),
            tips = listOf(
                "Optik kağıdı iyi aydınlatılmış, düz bir zeminde ve dört köşedeki siyah hizalama kareleri kadraj içinde kalacak şekilde okutmak en yüksek doğruluğu sağlar.",
                "Sınavı tüm sınıfa açmadan önce test öğrencisi seçerek yaptığınız sessiz test yayını bildirim göndermez ve seçmedikçe diğer velilere görünmez."
            )
        ),
        GuideSection(
            id = "settings_and_updates",
            order = 10,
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
                    heading = "Kategori Bazlı Bildirim Tercihleri & Bildirim Merkezi",
                    description = "Duyuru, mesaj, kitaplık, yıldızlar, hediyeler, sınavlar ve turnuva gibi bildirim kategorilerini ayrı ayrı açıp kapatabilir, kendinize özel Sessiz Saatler aralığı belirleyebilirsiniz. Üst çubuktaki Zil simgesinden tüm bildirim geçmişinize ulaşabilirsiniz."
                ),
                GuideFeatureItem(
                    heading = "Sürüm Bilgisi ve Uygulama İçi Güncelleme",
                    description = "Profil menüsündeki Sürüm Bilgisi bölümünden kurulu sürümünüzü görebilir ve yeni güncellemeleri tek tıkla denetleyip kurabilirsiniz."
                ),
                GuideFeatureItem(
                    heading = "Güncel Kılavuz, KVKK ve PDF İndirme",
                    description = "Uygulamaya eklenen her yeni özellikle birlikte bu kılavuz da güncellenir. İstediğiniz zaman profil başlığındaki renkli kılavuz simgesine dokunarak okuyabilir, paylaşabilir veya PDF olarak indirebilirsiniz; ayrıca profilinizden KVKK Aydınlatma Metnine de her an erişebilirsiniz."
                )
            ),
            tips = listOf(
                "Profil menüsündeki Çıkış bölümünde hem 'Uygulamadan Çıkış' (oturum açık kalır) hem de 'Hesabı Kapat Çık' seçenekleri bulunur."
            )
        )
    )
}
