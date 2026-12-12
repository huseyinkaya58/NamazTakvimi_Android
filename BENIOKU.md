# Namaz Takvimi – Android Uygulaması

iPhone sürümüyle aynı tasarım ve özellikler:
- Her gün ayrı bir takvim yaprağı. Yana kaydırarak ya da oklarla gün değiştirirsin. Takvim simgesinden tarih seçebilirsin, yıl ve ay seçimi de var.
- Yaprakta günün ayeti ya da hadisi ve 5 vakit için tik kutuları var.
- Hafta şeridinde beş vakti tamamlanan gün yeşil olur. Geçmişte bir vakti bile eksik kalan gün kırmızı olur (uygulamanın ilk açıldığı günden itibaren).
- "Sıradaki vakit" kartı bir sonraki namazın saatini ve kaç dakika kaldığını gösterir.
- Vakitler internet varsa Diyanet yöntemiyle indirilir, yoksa telefonda hesaplanır. Konum olarak telefonun konumu ya da listeden seçilen şehir kullanılır.
- Bildirim vakitten seçtiğin sürelerde önce (15, 30, 45 dk ve 1 saat; birden fazlası seçilebilir) ve vakit girince gelir. 3 bildirim sesi var: Tını, Kristal, Uyarı. İstersen telefonun kendi sesini de seçebilirsin. Ayarlar'daki "Telefondan ses seç" ile telefonundaki bir ses dosyasını da kullanabilirsin; dosya sadece telefonda kalır. Telefon yeniden başlatılınca bildirimler kendiliğinden yeniden kurulur.
- **Kıble bulucu:** Üst çubuktaki pusula simgesi. Telefonun konumu ve pusulasıyla (gerçek kuzey düzeltmeli) Kâbe yönünü gösterir; kıbleye dönünce ses ve titreşimle haber verir.
- **Vakit bazında bildirim:** Ayarlar'da beş vakit saatleriyle listelenir; bildirim istemediğin vakti düğmesinden kapatabilirsin.
- **Sol üstte geri sayım:** Vakte 60 dakika kala, durum çubuğunda saatin yanında kalan dakikayı gösteren kalıcı ve sessiz bir simge belirir; her dakika güncellenir, vakit girince kalkar. Ayarlar'dan kapatılabilir.
- ⚙️ Ayarlar'da bildirimleri açıp kapatabilir, Koyu ve Açık renk modu arasında geçiş yapabilirsin.
- Android 8.0 ve üstünde çalışır.

## Kurulum (Mac ya da ücretli hesap gerekmez)

### 1. GitHub'da derle
1. github.com'da sağ üstteki **+ → New repository** yolunu izle. Ad olarak `NamazTakvimiAndroid` yaz, **Public** seç → **Create repository**.
2. **uploading an existing file** bağlantısına tıkla. Zip'ten çıkan klasörün **içindeki** her şeyi (`app` klasörü, `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `BENIOKU.md`) sürükleyip bırak → **Commit changes**.
3. `.github` klasörü sürüklerken gelmezse **Add file → Create new file** yolunu izle. Dosya adı olarak `.github/workflows/android.yml` yaz, zip'teki `android.yml` dosyasının içeriğini yapıştır → **Commit changes**.
4. **Actions** sekmesinde derleme başlar ve yaklaşık 5 dakika sürer. Yeşil ✓ çıkınca işe tıkla ve en alttaki **Artifacts** bölümünden **NamazTakvimi-apk** dosyasını indir. Zip'ten **NamazTakvimi.apk** çıkar.

### 2. Telefona kur
- **Kablo ile:** Telefonu bilgisayara tak, bildirimden **Dosya aktarımı** seç. `NamazTakvimi.apk` dosyasını telefonun **İndirilenler (Download)** klasörüne kopyala.
- **Ya da** APK'yı kendine e-posta veya WhatsApp ile gönder.
- Telefonda **Dosyalarım / Files** uygulamasıyla APK'yı aç.
- "Bilinmeyen uygulamaları yükle" uyarısı çıkarsa **Ayarlar**'a dokun, o uygulamaya izin ver ve geri dön → **Yükle**.
- Google Play Koruma uyarısı çıkarsa **Yine de yükle** de. Uygulama Play Store'dan gelmediği için bu uyarı çıkıyor.
- İlk açılışta konum ve bildirim izni istenir. İkisine de **İzin ver**.

Uygulama Android'de süresiz çalışır. iPhone'daki gibi 7 gün sınırı yok.

### Güncelleme
Yeni bir APK yüklediğinde eski sürümün üstüne kurulur ve kayıtların silinmez. Uygulama her sürümde aynı imzayla imzalandığı için bu mümkün oluyor.

## Yazı tipi
İmzadaki yazı tipi **Montserrat SemiBold**. SIL Open Font License 1.1 ile lisanslıdır; uygulamaya gömülebilir. Lisans metni pakette `Montserrat-OFL.txt` dosyasındadır.
