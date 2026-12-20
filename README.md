# DialIn — Ortak Kahve & Espresso Takip Uygulaması

DialIn; ortak bir kahve barını paylaşan ekipler, ev arkadaşları veya baristalar için tasarlanmış, karanlık temalı ve gerçek zamanlı **Firebase Firestore** senkronizasyonlu bir Android (Kotlin / Jetpack Compose) uygulamasıdır.

## Öne Çıkan Özellikler

- **Ortak Ev & Davet Kodu**: Google ile giriş yaptıktan sonra 6 haneli davet kodu veya `dialin://join?code=...` bağlantısı ile ortak kahve barına katılım.
- **İstasyon & Bakım Takibi**: Espresso veya filtre ekipmanları, öğütme birimleri (Click, Adım, Numara, Mikron) ve shot sayacıyla bakım uyarıları.
- **Çekirdek Kavanozları & Köken Bilgisi**: Kavrum tarihi, degassing süresi, otomatik gramaj düşümü, bölge/varyete/işleme/rakım alanları ve nitelikli tat profilleri.
- **Hassas Dial-In Kaydı & Sweet Spot**: Noktadan sonra 2 basamak manuel/stepper giriş desteği, oran/süre/tat bazlı Türkçe öneri motoru ve Sweet Spot sabitleme.
- **Otomatik GitHub Releases & Uygulama İçi Güncelleme**: `main` dalına her push sonrasında GitHub Actions üzerinden APK sürümü yayınlanır ve uygulama içinden kontrol edilip indirilebilir.

---

## Güvenlik & Gizlenen Dosyalar

Bu depo **Public (açık kaynak)** paylaşıma uygun olacak şekilde yapılandırılmıştır. Aşağıdaki hassas proje dosyaları `.gitignore` ile engellenmiştir ve repoda yer almaz:

| Gizlenen Dosya | Örnek Şablon | Açıklama |
| --- | --- | --- |
| `app/google-services.json` | `app/google-services.json.example` | Firebase istemci kimlikleri, API anahtarı ve OAuth yapılandırması |
| `app/src/main/res/values/firebase_applet_config.xml` | `app/firebase_applet_config.xml.example` | Özel Firestore veritabanı kimliği (`firestore_database_id`) |
| `firebase.json` | `firebase.json.example` | Firebase CLI ve Firestore veritabanı eşlemesi |
| `debug.keystore`, `debug.keystore.base64`, `*.jks`, `*.keystore` | — | Android APK/AAB imzalama anahtarları |
| `.env` | `.env.example` | Ortam gizli anahtarları |

> [!TIP]
> **Google Cloud Console Güvenlik Önerisi:** Firebase projenizdeki Android API anahtarını Google Cloud Console üzerinden yalnızca `com.aistudio.dialin.kfrtvq` paket adı ve uygulamanızın SHA-1 parmak izi ile sınırlandırmanız önerilir.

---

## Yerel Kurulum (Android Studio / Gradle)

1. Depoyu klonlayın:
   ```bash
   git clone https://github.com/ridvankuntug/DialIn.git
   cd DialIn
   ```
2. Kendi Firebase Console projenizde `com.aistudio.dialin.kfrtvq` paket adıyla bir Android uygulaması oluşturun, Google Sign-In'i etkinleştirin ve SHA-1 imzanızı ekleyin.
3. Örnek şablonları kopyalayıp kendi proje bilgilerinizle doldurun:
   ```bash
   cp app/google-services.json.example app/google-services.json
   cp app/firebase_applet_config.xml.example app/src/main/res/values/firebase_applet_config.xml
   cp firebase.json.example firebase.json
   ```
4. İsterseniz (örneğin projeyi fork'ladığınızda) `app/build.gradle.kts` içindeki `ridvankuntug/DialIn` adresini kendi `kullanici/repo` adresinizle güncelleyin:
   ```kotlin
   // Varsayılan repo adresi; GitHub Actions otomatik olarak çalışılan repoyu yazar.
   "ridvankuntug/DialIn"
   ```
   Alternatif olarak komut satırından da geçebilirsiniz:
   ```bash
   ./gradlew :app:assembleDebug -PGITHUB_UPDATE_REPO="kullanici/repo"
   ```

---

## GitHub Actions CI/CD & Otomatik APK Release Kurulumu

Depo içerisindeki `.github/workflows/android-release.yml` iş akışı:
- **`pull_request`** işlemlerinde birim testleri ve derlemeyi doğrular.
- **`main` dalına her push** (veya manuel **Actions -> Run workflow**) işleminde testleri çalıştırır, gerçek repo adresini uygulama içine yazar, APK derler ve otomatik olarak yeni bir **GitHub Release** oluşturup `.apk` dosyasını ekler.

GitHub deponuzda **Settings -> Secrets and variables -> Actions -> New repository secret** altından aşağıdaki secret'ları tanımlayın:

| GitHub Secret Adı | Zorunlu mu? | Nasıl Oluşturulur / İçeriği |
| --- | --- | --- |
| `GOOGLE_SERVICES_JSON_B64` *(veya `GOOGLE_SERVICES_JSON`)* | **Evet** (`main` release için) | `base64 -w 0 app/google-services.json` çıktısı (veya dosyanın ham JSON içeriği) |
| `FIREBASE_APPLET_CONFIG_XML` *(veya `FIREBASE_APPLET_CONFIG_XML_B64`)* | **Evet** (`main` release için) | `app/src/main/res/values/firebase_applet_config.xml` içeriği (veya Base64'ü) |
| `DEBUG_KEYSTORE_B64` | Opsiyonel | `base64 -w 0 debug.keystore` (tanımlı değilse CI geçici debug keystore üretir) |
| `RELEASE_KEYSTORE_B64` | Opsiyonel | Upload/dağıtım keystore dosyanızın (`alias: upload`) Base64 çıktısı |
| `STORE_PASSWORD` | Opsiyonel | Release keystore şifresi |
| `KEY_PASSWORD` | Opsiyonel | Release key alias (`upload`) şifresi |

> [!NOTE]
> `RELEASE_KEYSTORE_B64`, `STORE_PASSWORD` ve `KEY_PASSWORD` tanımlıysa iş akışı imzalı **Release APK** üretir; tanımlı değilse kesintisiz çalışmaya devam etmek için otomatik olarak **Debug APK** üretip Release'e ekler.

---

## Uygulama İçi Güncelleme & Google Play Politikası Notu

DialIn, Google Play dışından (**GitHub Releases**) doğrudan APK dağıtımı yapabilmeniz için uygulama içi sürüm denetimi, ilerleme göstergeli APK indirme ve `FileProvider` tabanlı kurulum akışı içerir (`REQUEST_INSTALL_PACKAGES`).

> [!IMPORTANT]
> **Google Play Dağıtımı İçin Önemli Not:** `REQUEST_INSTALL_PACKAGES` izni, Google Play Store / Creator Programı politikaları kapsamında kısıtlıdır. Uygulamayı ileride **Google Play Store** üzerinden yayınlarken `app/src/main/AndroidManifest.xml` dosyasındaki `REQUEST_INSTALL_PACKAGES` iznini ve doğrudan APK yükleme akışını Play derlemesinden kaldırmalısınız.

---

## Firestore Güvenlik Kuralları Testi

Kuralları yerel Node ortamında doğrulamak için:
```bash
npm test
```
Android birim ve Robolectric testlerini çalıştırmak için:
```bash
./gradlew :app:testDebugUnitTest
```
