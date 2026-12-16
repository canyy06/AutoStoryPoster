# AutoStoryPoster: Android Uygulaması

Benim için sıfırdan bir Android uygulaması yaz. Önce bu belgenin tamamını oku, sonra **Geliştirme sırası** bölümündeki aşamalarla ilerle. Her aşamanın sonunda projenin derlendiğinden emin ol (`./gradlew assembleDebug`) ve bana ne yaptığını kısaca özetle. Belirsiz bir nokta olursa en basit, en sağlam seçeneği seç ve bunu not et.

## 1. Amaç

**AutoStoryPoster**, küçük işletmelerin her gün tekrar ettiği WhatsApp durumu ve Instagram hikayesi paylaşımlarını otomatikleştiren, açık kaynak bir Android uygulaması. Proje GitHub'da herkese açık yayınlanacak, bu yüzden **hiçbir işletmeye özel isim, logo, numara veya metin koda gömülmeyecek.** İlk gerçek kullanıcısı ailemin büfesi olacak, ama uygulama herhangi bir işletmenin kullanabileceği şekilde genel olmalı.

Kullanım senaryosu: İşletme sahibi her gün aynı tanıtım videolarını elle **WhatsApp (Business) durumu** ve **Instagram hikayesi** olarak paylaşıyor. Uygulama şunları yapacak:

1. Videolar uygulamaya **bir kez** yüklenecek ve uygulamanın içinde saklanacak.
2. Bir **paylaşım planı** kurulacak: hangi videolar, saat kaçta, haftanın hangi günleri ve nereye (WhatsApp durumu, Instagram hikayesi veya ikisi).
3. Plan **değiştirilene kadar** her seçili günde belirlenen saatte otomatik çalışacak.

Hedef kullanıcılar teknolojiyle arası iyi olmayan esnaflar. **Arayüz sade, büyük butonlu ve hataya dayanıklı** olmalı.

İlk açılışta kısa bir karşılama ekranı olsun: işletme adı (isteğe bağlı, sadece uygulama içinde ve bildirimlerde görünür) ve izin kurulum sihirbazı.

Uygulama Play Store'a yüklenmeyecek. GitHub Releases üzerinden APK olarak dağıtılacak.

## 2. Teknik yığın

- Kotlin, Jetpack Compose (Material 3), tek Activity
- minSdk 26, targetSdk ve compileSdk güncel kararlı sürüm
- Room (veritabanı), DataStore (ayarlar), Kotlin Coroutines/Flow
- Hilt veya basit manuel DI (hangisi daha az karmaşıksa)
- Video küçük resimleri için Coil (video decoder ile) veya `MediaMetadataRetriever`
- Paket adı: `io.github.autostoryposter` (GitHub kullanıcı adım belli olunca `io.github.<kullanıcıadı>.autostoryposter` yapılabilir), uygulama adı: **AutoStoryPoster**
- Ağ kütüphanesi (Retrofit/OkHttp) sadece Graph API modülü için (Aşama 6)
- **Resmî olmayan WhatsApp kütüphanelerini (Baileys, whatsapp-web.js vb.) KESİNLİKLE kullanma.** WhatsApp'a yalnızca gerçek WhatsApp uygulaması üzerinden, paylaşım intent'i ve Erişilebilirlik Servisi ile erişilecek.

## 3. Ekranlar

### 3.1 Ana Sayfa
- Üstte büyük bir durum kartı: "Bir sonraki paylaşım: Yarın 10:00, 3 video, WhatsApp + Instagram"
- Bugünün sonucu: her hedef için ✅ Paylaşıldı / ⏳ Bekliyor / ⚠️ Elle paylaşım gerekiyor / ❌ Hata
- Büyük **"Şimdi Paylaş"** butonu: planı beklemeden aynı akışı hemen çalıştırır
- **"Planı Duraklat / Devam Ettir"** anahtarı
- İzin eksikse en üstte kırmızı bir uyarı kartı: "Otomatik paylaşım için 2 ayar eksik, düzeltmek için dokun" → İzinler ekranı

### 3.2 Video Kütüphanesi
- "Video Ekle" butonu: Android Photo Picker ile birden çok video seçilir
- Seçilen videolar **uygulamanın kendi depolama alanına kopyalanır** (`filesDir/videos/`). Galeride silinseler bile uygulama çalışmaya devam eder.
- Kopyalama sırasında ilerleme göstergesi
- Izgara görünümünde küçük resim, süre ve isteğe bağlı isim
- Videoyu silme ve yeniden adlandırma
- Uyarı: 60 saniyeden uzun videolarda "WhatsApp bu videoyu bölebilir veya kırpmanı isteyebilir" etiketi (engelleme yapma, sadece uyar)

### 3.3 Paylaşım Planı
Basit tutmak için tek bir aktif plan yeterli, ama veri modeli birden fazla planı destekleyecek şekilde kurulsun.
- **Saat:** saat seçici (varsayılan 10:00)
- **Günler:** "Her gün" kısayolu + Pzt, Sal, Çar, Per, Cum, Cmt, Paz seçim çipleri
- **Videolar:** kütüphaneden çoklu seçim, sürükle-bırak ile sıralama (paylaşım sırası)
- **Nerede paylaşılsın:** onay kutuları
  - WhatsApp Business durumu (`com.whatsapp.w4b`)
  - WhatsApp durumu (`com.whatsapp`), cihazda yüklü değilse gizle
  - Instagram hikayesi (`com.instagram.android`)
- Kaydet butonu → alarmlar yeniden kurulur, Ana Sayfa'daki "bir sonraki paylaşım" güncellenir

### 3.4 Geçmiş
- Her çalışmanın kaydı: tarih/saat, hedef, video sayısı, sonuç, varsa hata mesajı
- Son 60 gün tutulur, eskileri otomatik silinir

### 3.5 Ayarlar ve İzinler
- **Paylaşım modu:**
  - *Tam otomatik:* Saat gelince ekranı yak; telefon kilitli değilse paylaşımı kendin yap; kilitliyse bildirime düş.
  - *Bildirimli (varsayılan):* Saat gelince bildirim göster. Kullanıcı bildirime dokununca paylaşımı otomatik yap.
- **Instagram paylaşım yöntemi:**
  - *Telefon üzerinden* (varsayılan): paylaşım intent'i + Erişilebilirlik
  - *Instagram API* (Aşama 6, henüz bağlı değilse devre dışı görünsün ve "Bağlan" butonu olsun)
- **Facebook App ID** alanı (Instagram'ın "Hikayene ekle" intent'i için gerekli, Bölüm 5.3'e bak)
- **Test modu:** açıkken akış en son "Paylaş/Gönder" butonuna basmadan durur ve "Test tamam, son adıma gelindi" der. Geliştirme ve ilk kurulum için çok önemli.
- **İzin kontrol listesi**, her biri yeşil tik veya "Aç" butonuyla:
  1. Bildirim izni (Android 13+)
  2. Tam zamanlı alarm izni (`SCHEDULE_EXACT_ALARM`, Android 12+)
  3. Pil optimizasyonundan muafiyet (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`)
  4. Erişilebilirlik Servisi açık mı
  5. Xiaomi/Samsung için "Otomatik başlatma" ve "Arka planda uyutma" uyarısı: marka tespit edip ilgili ayar ekranını açmaya çalış, açamazsan yazılı talimat göster
  6. **Önemli:** Android 13+ cihazlarda APK ile kurulan uygulamalarda erişilebilirlik ayarı "Kısıtlanmış ayar" olarak kilitli gelir. Erişilebilirlik açılamıyorsa şu talimatı göster: *Ayarlar → Uygulamalar → AutoStoryPoster → sağ üstteki ⋮ → "Kısıtlanmış ayarlara izin ver"*, sonra erişilebilirliği tekrar aç.

## 4. Veri modeli (Room)

```
Video(id, fileName, displayName, durationMs, sizeBytes, addedAt)
Schedule(id, name, hour, minute, daysOfWeekMask, enabled, targets: Set<Target>)
ScheduleVideo(scheduleId, videoId, orderIndex)
RunLog(id, scheduleId?, startedAt, finishedAt, target, videoCount, result, message)
enum Target { WHATSAPP_BUSINESS, WHATSAPP, INSTAGRAM }
enum Result { SUCCESS, NEEDS_MANUAL, FAILED, SKIPPED_TEST }
```

## 5. Paylaşım motoru

### 5.1 Zamanlama
- `AlarmManager.setExactAndAllowWhileIdle` ile **yalnızca bir sonraki çalışmayı** kur; her çalışmadan sonra bir sonrakini hesaplayıp yeniden kur.
- `BOOT_COMPLETED`, `TIME_SET`, `TIMEZONE_CHANGED` ve `MY_PACKAGE_REPLACED` alındığında alarmları yeniden kur.
- Saat dilimi: cihazın yerel saati (Europe/Istanbul).
- Alarm tetiklenince bir **Foreground Service** başlat (bildirim kanalı: "Paylaşım"), akışı orada yürüt, bitince servisi durdur.
- Telefon kapalıyken kaçırılan çalışmayı açılışta **aynı gün içindeyse** çalıştır, değilse "Kaçırıldı" olarak geçmişe yaz.

### 5.2 Orkestrasyon
`ShareOrchestrator` sınıfı:
1. Planın hedeflerini sırayla işle (önce WhatsApp, sonra Instagram).
2. Moda göre karar ver:
   - `KeyguardManager.isKeyguardLocked` true ise → "Hikayeler hazır, paylaşmak için dokun" bildirimi göster (yüksek öncelikli, tam ekran intent kullanma). Dokunulduğunda aynı akış kullanıcının önünde çalışır.
   - Kilitli değilse ve mod *Tam otomatik* ise → ekranı yak (`PowerManager` wake lock ACQUIRE_CAUSES_WAKEUP veya Activity `setTurnScreenOn`), akışı başlat.
3. Her hedef için ilgili `Publisher` çağrılır, sonuç `RunLog`'a yazılır.
4. Bir hedef başarısız olursa diğerine devam et. Sonunda tek bir özet bildirimi göster: "WhatsApp ✅, Instagram ⚠️ elle paylaşım gerekiyor".

```kotlin
interface StoryPublisher {
    val target: Target
    suspend fun publish(videos: List<File>, testMode: Boolean): PublishResult
}
```
Uygulamalar: `WhatsAppStatusPublisher`, `InstagramIntentPublisher`, ileride `InstagramGraphApiPublisher`.

### 5.3 Paylaşım akışları
Videolar `FileProvider` ile `content://` URI'ye çevrilir, `FLAG_GRANT_READ_URI_PERMISSION` verilir.

**WhatsApp durumu**
1. `ACTION_SEND_MULTIPLE` (tek videoda `ACTION_SEND`), `type = "video/*"`, `setPackage("com.whatsapp.w4b")` (veya `com.whatsapp`).
2. WhatsApp alıcı seçme ekranını açar. Erişilebilirlik servisi **"Durumum" / "My status"** satırını bulup tıklar.
3. Gönder butonuna (genelde sağ altta, contentDescription "Gönder" / "Send") basar.
4. Video düzenleme/önizleme ekranı çıkarsa oradaki gönder butonuna da basar.
5. Durumun gönderildiğini doğrulamaya çalış (ekranın kapanması / Durum ekranına dönülmesi). Doğrulayamazsan `SUCCESS` yerine "muhtemelen başarılı" olarak logla.

**Instagram hikayesi**
1. Intent: `action = "com.instagram.share.ADD_TO_STORY"`, `setDataAndType(videoUri, "video/*")`, `putExtra("source_application", facebookAppId)`, `setPackage("com.instagram.android")`.
2. Bu intent birden fazla videoyu desteklemiyor: **her video için ayrı ayrı** çalıştır, aralarda Instagram'ın paylaşımı bitirmesini bekle.
3. Hikaye düzenleyicisi açılınca erişilebilirlik servisi **"Hikayen" / "Your story"** (veya "Paylaş" → "Hikayen") butonuna basar.
4. Facebook App ID girilmemişse veya intent çözümlenemezse yedek yol: normal `ACTION_SEND` ile Instagram'a gönder, açılan hedef seçiminde "Hikaye"yi seç. O da olmazsa `NEEDS_MANUAL` döndür.

### 5.4 Erişilebilirlik Servisi (`AutomationAccessibilityService`)
- Sadece `com.whatsapp`, `com.whatsapp.w4b`, `com.instagram.android` paketlerini dinle (`packageNames` ile kısıtla).
- **Yalnızca orkestratör bir görev başlattığında aktif ol.** Kullanıcı WhatsApp'ı normal kullanırken asla bir şeye tıklama. Bir "görev aktif" bayrağı ve en fazla 90 saniyelik zaman aşımı kullan.
- Adımları küçük bir durum makinesi olarak yaz: `WaitFor(screen) → Click(node) → WaitFor(next) ...`, her adımda zaman aşımı ve yeniden deneme.
- Butonları **view ID'ye değil**, metin ve `contentDescription` eşleşmesine göre bul. Eşleşmeler Türkçe + İngilizce bir listeden gelsin ve kolay güncellenebilsin diye tek bir `Selectors.kt` dosyasında dursun. Örnek: `["Durumum", "Durum", "My status"]`, `["Gönder", "Send"]`, `["Hikayen", "Hikayene ekle", "Your story"]`.
- Node tıklanabilir değilse tıklanabilir ebeveynine çık, o da olmazsa node'un ekran koordinatına `dispatchGesture` ile dokun.
- Seçici bulunamazsa: görevi iptal et, kullanıcıyı uygulamaya geri getir, `NEEDS_MANUAL` logla ve "WhatsApp'ın görünümü değişmiş olabilir, bugün elle paylaş" bildirimi göster.
- **Test modunda** son gönderme tıklamasını yapma.
- Hata ayıklama için Ayarlar'da gizli bir "Ekran ağacını kaydet" seçeneği olsun: açıkken her adımda erişilebilirlik ağacının metin dökümünü `filesDir/debug/`'a yazsın (seçicileri güncellemek için).

## 6. Instagram Graph API modülü (sonra bağlanacak, şimdilik iskelet)

Şimdilik sadece arayüzü ve ayar ekranını hazırla, ağ kodunu sona bırak:
- Ayarlar'da: Instagram Business hesap ID'si, uzun ömürlü erişim token'ı, "Bağlantıyı test et" butonu.
- Token `EncryptedSharedPreferences` ile saklansın, loglara asla yazılmasın.
- Akış: video → herkese açık bir URL'ye yükle (yükleyici ayrı bir `MediaHost` arayüzü olsun; ilk uygulama Firebase Storage veya Cloudflare R2 olabilir, karar vermeden önce bana sor) → `POST /{ig-user-id}/media` (`media_type=STORIES`, `video_url`) → container `status_code` FINISHED olana kadar bekle → `POST /{ig-user-id}/media_publish`.
- Bu yöntem seçiliyse Instagram tarafı ekran kilidinden bağımsız, tamamen arka planda çalışır.

## 7. Kalite ve güvenlik

- Hiçbir veri cihaz dışına gönderilmesin (Aşama 6 hariç). Analitik veya reklam SDK'sı ekleme.
- Gereksiz izin isteme. Rehber, konum, mikrofon gibi izinlere gerek yok.
- Tüm kullanıcı metinleri `strings.xml`'de olsun: varsayılan İngilizce (`values/`) + Türkçe çeviri (`values-tr/`). Cihaz dili Türkçeyse uygulama Türkçe açılır. Kod, yorumlar, commit mesajları ve README İngilizce.
- Akış ve zamanlama mantığı için birim testleri yaz (bir sonraki çalışma zamanının hesaplanması, gün maskesi, kaçırılan çalışma kuralı).
- Açık kaynak hazırlığı: MIT `LICENSE`, `.gitignore` (local.properties, keystore, `*.jks`, `secrets.properties`), hiçbir token/App ID/anahtar repoya girmesin; gizli değerler `secrets.properties` veya uygulama içi ayarlardan gelsin.
- GitHub Actions: her push'ta derleme ve birim testleri; `v*` etiketinde imzasız (veya secret'lardan imzalı) release APK'sını Releases'e yükleyen bir workflow.
- README.md (İngilizce, ekran görüntüleri için yer tutucularla): ne işe yaradığı, ekran görüntüleri, nasıl çalıştığı (intent + Accessibility, resmî olmayan WhatsApp API'si kullanılmadığı), sınırlamalar (kilitli ekran, uygulama arayüzü değişiklikleri), WhatsApp/Instagram ile bağlantısı olmadığına dair feragatname, kurulum, APK alma (`./gradlew assembleRelease`, imzalama talimatı), telefonda ilk kurulum adımları (izinler, kısıtlanmış ayar, pil optimizasyonu) ve seçicilerin nasıl güncelleneceği.

## 8. Geliştirme sırası

1. **İskelet:** Proje, git deposu, LICENSE, .gitignore, CI workflow, navigasyon, tema, boş ekranlar, Room ve DataStore kurulumu.
2. **Video kütüphanesi:** Photo Picker, kopyalama, küçük resimler, silme.
3. **Plan ekranı + zamanlama:** Plan kaydetme, AlarmManager, boot receiver, bildirim, Foreground Service. Bu aşamada paylaşım yerine sadece "Paylaşım zamanı geldi" bildirimi göster. Birim testleri.
4. **WhatsApp akışı:** FileProvider, intent, erişilebilirlik servisi, seçiciler, test modu, geçmiş kaydı.
5. **Instagram intent akışı** + yedek yol.
6. **Graph API iskeleti** (sadece arayüz ve ayarlar).
7. **Cilalama:** İzin kontrol listesi, marka bazlı pil uyarıları, Ana Sayfa durum kartı, hata bildirimleri, README.

Her aşamadan sonra bana telefonda nasıl test edeceğimi tek tek söyle.
