# MobilePPGIMU

**Mobil PPG ve IMU Füzyonu ile Çevrimdışı (On-Device) Stres ve Kardiyovasküler Analiz**

Telefonun kamerası, flaşı ve hareket sensörleriyle, ek donanım ve internet olmadan nabız analizi yapmayı hedefleyen
akademik bir araştırma uygulaması.

> Bu uygulama akademik bir prototiptir, tıbbi teşhis amacı taşımaz.

## Mevcut durum

**Faz 2: kamera ve ham PPG.** Uygulama kameradan 60 saniyelik ham sinyal kaydeder ve çizer. Nabız hesaplamaz ve
fiziksel cihazda henüz doğrulanmadı.
Ayrıntı: [docs/PROGRESS.md](docs/PROGRESS.md)

| Özellik | Durum |
| --- | --- |
| Ana ekran, hazırlık, canlı ölçüm, geçmiş, kişisel referans, hakkında | Var |
| Kamera izni, flaş, parmak algılama, canlı ham PPG grafiği | Var, fiziksel cihaz testi bekliyor |
| IMU, BPM, SQI, füzyon, PRV | Planlandı (Faz 3–6) |
| Sonuç ekranı, kalıcı kayıt, CSV | Planlandı (Faz 7) |
| Deneysel stres analizi | Yalnızca yeterli veri olursa (Faz 9) |

## Teknolojiler

Kotlin Multiplatform, Compose Multiplatform (Material 3), Coroutines ve StateFlow, Gradle Kotlin DSL.
Sürümler: [gradle/libs.versions.toml](gradle/libs.versions.toml)

## Kurulum ve Android'de çalıştırma (Windows)

Gerekenler: Android Studio (içindeki JDK 21 kullanılır) ve Android SDK 36.

Repository'yi klonladıktan sonra klasörü Android Studio'da bir kez açın; SDK yolunu içeren `local.properties` dosyası
kendiliğinden oluşur. `JAVA_HOME` değişkeni Android Studio'nun `jbr` klasörünü göstermelidir.

```powershell
.\gradlew.bat :shared:testAndroidHostTest      # birim testleri
.\gradlew.bat :androidApp:assembleDebug        # APK derle
.\gradlew.bat :androidApp:installDebug         # bağlı telefona veya emülatöre kur
```

Fiziksel telefon için Geliştirici seçeneklerinden **USB hata ayıklama** açılmalıdır.

## iOS

iOS derlemesi macOS ve Xcode gerektirir ve henüz yapılmadı. Bkz. [iosApp/README.md](iosApp/README.md)

## Mimari

Clean Architecture ve MVVM. Ortak kod `shared`, Android kabuğu `androidApp`, Swift giriş kodu `iosApp` içindedir.
Bkz. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)

## Sınırlılıklar

- Ölçüm doğruluğu henüz hiçbir referans cihazla değerlendirilmedi.
- Eşikler ve parametreler deneysel başlangıç değerleridir.
- Kayıtlar şimdilik bellekte tutulur ve uygulama kapanınca silinir.

## Belgeler

[Genel bakış](docs/PROJECT_OVERVIEW.md) ·
[Mimari](docs/ARCHITECTURE.md) ·
[Algoritmalar](docs/ALGORITHMS.md) ·
[Plan](docs/DEVELOPMENT_PLAN.md) ·
[Test planı](docs/TEST_PLAN.md) ·
[Deney protokolü](docs/EXPERIMENT_PROTOCOL.md) ·
[Kaynaklar](docs/REFERENCES.md) ·
[İlerleme](docs/PROGRESS.md)
