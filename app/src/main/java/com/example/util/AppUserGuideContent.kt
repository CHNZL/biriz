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
    const val LAST_UPDATED_DATE = "29 Aralık 2026"

    val appVersionLabel: String
        get() = "v${BuildConfig.VERSION_NAME}"

    const val WELCOME_INTRO =
        "BİRİZ; ilkokul sınıf öğretmenleri, veliler ve öğrenciler arasında güvenli, hızlı ve düzenli bir dijital köprü kuran kapsamlı sınıf yönetimi uygulamasıdır. " +
            "Bütüncül modern Stüdyo arayüzü altında sınıf listesi, oturma planı, yıldızlar sınıfı, sürpriz hediye ve doğum günü kutlamaları, kitaplık okuma takibi, günlük testler, turnuvalar, öğretmenlere özel Asistan (Optik Sınav, Genel Gelişim, Zümre & Veli Toplantısı, Sosyal Kulüp, Okul Gezisi ve Hazır Dilekçe), Veli Sınavlarım karne ekranı, duyuru-anket, güvenli mesajlaşma ile doğrudan WhatsApp & Gmail PDF veli gönderimi tek çatı altında sunulur."

    val LATEST_HIGHLIGHTS: List<String> = listOf(
        "Doğrudan & Sıralı WhatsApp ve Gmail PDF Gönderimi (Sıfır Kota): Öğretmenler, Optik Sınav analiz karnelerini, öğrenci Gelişim Karnelerini veya kişiselleştirilmiş bilgilendirme mesajlarını rehber izni gerekmeden tek tek ya da sıralı kuyruk üzerinden velinin WhatsApp'ına veya kayıtlı Gmail adreslerine (anne-baba birlikte) PDF ekli taslak olarak açıp son kontrol sonrası gönderebilir.",
        "KVKK Korumalı Veli İletişim Numarası (Kullanıcı Başına 1 Numara): Veliler profil menüsündeki 'İletişim Numaram' alanından kendi iletişim numaralarını isteğe bağlı kaydedebilir; öğretmenler de öğrenci kartından ekleyebilir. Kaydedilen numara salt okunur 'Kaydedildi' kartında (ör. Anne • 0506 123 45 67) yanında Düzenle ve Sil tuşlarıyla net biçimde görünür ve yalnızca yetkili sınıf öğretmenine açıktır.",
        "Kesintisiz Akıllı Tahta Oylama Koruması: Tahtada sınıf oylaması sürerken tarayıcı yanlışlıkla kapatılsa veya elektrik kesilse bile öğretmen telefonundan bağlantıyı kesmediği sürece kullanılan tüm oylar kaldığı yerden geri yüklenir; farklı tarayıcı/bilgisayardan da '🔑 Kodu Gir' ile oturuma dönülebilir.",
        "Çoklu Sınav Arşivi, Genel Gelişim Grafikleri, Zengin Bireysel PDF Karne & Akıllı Otomatik Optik Okuma: Öğretmen ve veli ekranlarında çoklu sınav karşılaştırma grafikleri, puan halkalı sınıf karşılaştırması ve soru bazlı detay analizi (doğru/yanlış/boş, anonim sınıf başarı %, zorluk derecesi ve kişisel tekrar rehberi) sunan bireysel sınav sonuç PDF'i, tek dokunuşla Gelişim Karnesi PDF'i ve yüksek doğrulukta otomatik optik okuma eklendi.",
        "Öğrenci Bazlı Adil Duyuru Okunma Sayacı & Bütüncül Stüdyo: Aynı öğrencinin birden fazla velisi duyuruyu okuduğunda sayaç şişmez; A4/A5 optik formlar, resmi belge stüdyosu, gizli doğum günü (100 ⭐) ve arkadaş hediyeleşmesi Açık/Koyu tema uyumuyla çalışır."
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
                    heading = "Sınıf Listesi, Veli İletişim Numarası ve Toplu Sıralı Gönderim",
                    description = "Öğrencileri okul numarası ve ad-soyad bilgileriyle tek tek veya Excel (.xlsx) dosyasıyla toplu olarak ekleyebilirsiniz. Öğrenci detay kartından veli telefon numarasını kaydedebilir, Gelişim Karnesi PDF'ini tek dokunuşla WhatsApp veya Gmail üzerinden gönderebilir, Paylaş menüsünden 'Toplu Veli Gönderimi (WhatsApp & Gmail)' ile tüm sınıfa sırayla PDF veya kişiselleştirilmiş mesaj iletebilirsiniz."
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
                "Yeni eğitim yılı başında öğrenci listesini Excel şablonuyla içe aktarmak sınıf kurulumunu çok hızlandırır.",
                "Veli telefon numarası henüz kayıtlı olmasa bile sıralı gönderim ekranı kayıtlı veli Gmail adreslerini otomatik tanır ve PDF ekli e-posta taslağı açar."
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
                    heading = "Akıllı Tahta Yansıtma ve Kesintisiz Canlı Sınıf Oylaması",
                    description = "Üst çubuktaki Akıllı Tahta simgesiyle sınıf tahtasından ders araçlarına, ekran paylaşımına ve canlı sınıf oylamasına erişebilirsiniz. Oylama sırasında tarayıcı kapansa veya elektrik kesilse bile öğretmen telefonundan bağlantıyı kesmediği ya da oylamayı kapatmadığı sürece kullanılan tüm oylar otomatik geri yüklenir; farklı bir tarayıcıdan da bekleme ekranındaki '🔑 Kodu Gir' tuşuyla aynı oturuma dönülebilir. Öğretmen bağlantıyı kestiğinde tüm oylama verileri oturum belleğinden tamamen silinir."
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
                    description = "Öğrenciler ve veliler, Kitaplık bölümünden okudukları kitapları 'Bitti' olarak işaretleyip bitirme tarihini girebilir (yalnızca okumaya başlama tarihi ile bugün dahil arasındaki günler seçilebilir; ileri tarihli giriş engellenir), yeni başladıkları kitapları ekleyebilir (başlama tarihi bugünden en fazla 1 ay önce olabilir; ileri tarih seçilemez) veya öğretmen onayına talep gönderebilir."
                ),
                GuideFeatureItem(
                    heading = "Tekrar Okuma ve İlk Okuma Yıldız Kuralı",
                    description = "Öğrenciler sevdikleri bir kitabı diledikleri kadar tekrar ödünç alıp okuyabilirler. Ödünç verme, iade alma ve veli talep ekranlarında öğrencinin kitabı daha önce okuduğu açıkça belirtilir; Kitap Kurdu yıldız ödülü her kitapta yalnızca ilk okumada verilir, 2. ve sonraki okumalarda okuma kaydı işlenir ancak yıldız eklenmez (0 ⭐)."
                ),
                GuideFeatureItem(
                    heading = "Okuma Karnesi ve PDF / Excel Raporları",
                    description = "En çok kitap okuyanlar, en çok sayfa okuyanlar, günlük ortalama okuma sayfası ve öğrenci bazlı okuma karneleri tek tıkla PDF veya Excel olarak oluşturulabilir."
                ),
                GuideFeatureItem(
                    heading = "Geciken Kitap Bildirimi (Yalnızca Öğretmen Kontrolünde)",
                    description = "Gecikmiş kitap hatırlatmaları ne veliye ne öğretmene otomatik olarak gönderilmez; böylece sessiz günlerde sunucu kotası tüketilmez. Öğretmen Kitaplık ekranındaki 'Bildirim Gönder' tuşuna basıp gün eşiğini (7/14/21 gün) seçerek yalnızca kitabı geciken öğrencilerin bağlı velilerine sıfır Firestore kotasıyla nazik hatırlatma gönderebilir."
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
                    heading = "Duyurular ve Öğrenci Bazlı Adil Okunma Raporu",
                    description = "Tüm sınıfa veya yalnızca seçili öğrencilerin velilerine duyuru gönderebilirsiniz. Bir öğrencinin birden fazla velisi (anne ve baba) duyuruyu okusa bile sınıf okunma sayacında her öğrenci 1 kez sayılır; 'Tüm veliler okudu' bildirimi yalnızca sınıftaki her öğrencinin en az bir velisi okuduğunda gönderilir. Üst Rapor butonundan okuyan ve henüz okumayan velileri anında görebilirsiniz."
                ),
                GuideFeatureItem(
                    heading = "Duyuru Düzenleme, WhatsApp & Gmail Sıralı Gönderim",
                    description = "Bir duyuru düzenlendiğinde velilerin güncel metni kaçırmaması için okunma bilgisi otomatik sıfırlanır. Bireysel öğrenci bilgilendirmelerinde ise öğretmenler 'WA PDF / Gmail PDF / WA Metin' modlarıyla her öğrencinin velisine rehber izni gerekmeden, önce kendi ekranında önizleyip onaylayarak sırayla paylaşım yapabilir."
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
                "Önemli duyurulardan sonra üstteki Rapor ekranından henüz okumayan öğrencilerin velilerini hızlıca tespit edebilirsiniz.",
                "Doğrudan WhatsApp veya Gmail gönderimlerinde hiçbir ileti otomatik gitmez; ilgili uygulamada taslak olarak açılır, son kontrolü yapıp Gönder'e siz basarsınız."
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
                    heading = "Cevap Anahtarı & Akıllı Otomatik Kamera/Galeri OMR",
                    description = "Her kitapçık türü (A/B/C/D) için cevap anahtarını elle, toplu yapıştırarak veya optik okutarak tanımlayın. Dört köşe işaretçisi, perspektif düzeltme ve QR öğrenci kimliğiyle yüksek doğruluk sağlandığında tuşa basmadan otomatik okuma yapılabilir; yakınlaştırma destekli optik form önizlemesinde çift/belirsiz işaretlemeler anında kontrol edilir."
                ),
                GuideFeatureItem(
                    heading = "Çoklu Sınav Arşivi, Genel Gelişim Grafikleri & Tekrar Köprüsü",
                    description = "Hem öğretmen hem veli ekranlarında birden fazla sınavın karşılaştırmalı Genel Gelişim grafikleri izlenir, tek dokunuşla Gelişim Karnesi PDF'i alınır. Öğretmen sınıfın en çok zorlandığı soruları tek tıkla tekrar duyurusu veya Günün Sorusu olarak paylaşabilir."
                ),
                GuideFeatureItem(
                    heading = "Zengin Bireysel Sınav Sonuç PDF'i (Soru Analizi & Çalışma Rehberi)",
                    description = "Hem öğretmen hem veli tarafından indirilebilen bireysel sınav sonuç belgesi PDF'i; puan halkası, sınıf ortalaması/ortanca/en yüksek-en düşük kıyası, puan dağılım dilimi ('Öğrencimiz Burada'), ders bazlı görsel çubuklar, kişisel çalışma rehberi (sınıfça kolay yapılıp kaçırılan sorular ve tekrar numaraları) ile tüm soruların Doğru/Öğrenci cevabı, anonim Sınıf % ve Zorluk derecesi tablosunu eksiksiz sunar."
                ),
                GuideFeatureItem(
                    heading = "Önizle & Yayınla + Veliye Doğrudan WhatsApp / Gmail PDF Gönderimi",
                    description = "Öğretmen 'Yayınla' tuşuna bastığında önce seçtiği tek öğrencinin veli ekranını canlı önizleyebilir veya sessiz test yayınıyla doğrulayabilir; hazır olduğunda tüm sınıfa yayınlar. Dilerse ekstra bulut kotası harcamadan 'Veliye Sıralı Gönder (WhatsApp & Gmail)' veya tekil öğrenci karnesi içindeki WhatsApp/Gmail butonlarıyla her öğrencinin soru analizli kişisel sınav PDF'ini doğrudan velisinin WhatsApp'ına ya da kayıtlı Gmail adreslerine (anne-baba birlikte) önizlemeli olarak gönderebilir."
                ),
                GuideFeatureItem(
                    heading = "Zümre Toplantısı, Veli Toplantısı, Sosyal Kulüp, Okul Gezisi & Hazır Dilekçe",
                    description = "Asistan menüsündeki diğer sekmelerden dönemlik zümre ve veli toplantı tutanaklarını (hazır gündem maddeleri ve imza çizelgesiyle), sosyal kulüp plan ve üye listelerini, okul gezisi veli izin/katılım belgelerini ve sık kullanılan resmi okul dilekçelerini saniyeler içinde doldurup resmi PDF olarak üretebilirsiniz."
                )
            ),
            tips = listOf(
                "Optik kağıdı iyi aydınlatılmış, düz bir zeminde ve dört köşedeki siyah hizalama kareleri kadraj içinde kalacak şekilde tutmak akıllı otomatik okumayı hızlandırır.",
                "Sınav sonuçlarını velilere WhatsApp veya Gmail PDF kuyruğundan sırayla iletmek hem sıfır bulut kotası tüketir hem de velinin PDF karneye anında ulaşmasını sağlar."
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
                    heading = "İsteğe Bağlı Veli İletişim Numarası (Kullanıcı Başına 1 Numara)",
                    description = "Veliler profil menüsündeki 'İletişim Numaram' bölümünden yalnızca 1 adet telefon numarası (ör. Anne • 0506 381 41 41) ekleyebilir; yazarken veya Google Kişiler/rehberden yapıştırırken numara görünmez karakterlerden temizlenip otomatik olarak 0506 381 41 41 biçimine getirilir. Kayıtlı numara ister veli ister öğretmen tarafından girilmiş olsun, düzenleme kutusu yerine belirgin bir 'Kaydedildi' kartında yanında Düzenle ve Sil tuşlarıyla görüntülenir; yalnızca çocuğunuzun yetkili sınıf öğretmeni tarafından görülür, diğer velilerle veya Akıllı Tahta ile asla paylaşılmaz."
                ),
                GuideFeatureItem(
                    heading = "Sürüm Bilgisi ve Uygulama İçi Güncelleme",
                    description = "Profil menüsündeki Sürüm Bilgisi bölümünden kurulu sürümünüzü görebilir ve yeni güncellemeleri tek tıkla denetleyip kurabilirsiniz."
                ),
                GuideFeatureItem(
                    heading = "Güncel Kılavuz, KVKK, Kullanım Şartları ve PDF İndirme",
                    description = "Uygulamaya eklenen her yeni özellikle birlikte bu kılavuz, KVKK Aydınlatma Metni ve Kullanım Şartları da güncellenir. İstediğiniz zaman profil başlığındaki renkli kılavuz simgesine dokunarak okuyabilir, paylaşabilir veya PDF olarak indirebilirsiniz; ayrıca profilinizden KVKK ve sözleşme metinlerine her an erişebilirsiniz."
                )
            ),
            tips = listOf(
                "Profil menüsündeki Çıkış bölümünde hem 'Uygulamadan Çıkış' (oturum açık kalır) hem de 'Hesabı Kapat Çık' seçenekleri bulunur."
            )
        )
    )
}
