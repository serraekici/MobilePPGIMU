# MobilePPGIMU

**Mobil PPG ve IMU Füzyonu ile Çevrimdışı (On-Device) Stres ve Kardiyovasküler Analiz**

Telefonun kamerası, flaşı ve hareket sensörleriyle, ek donanım ve internet olmadan nabız analizi yapmayı hedefleyen
akademik bir araştırma uygulaması.

> Bu uygulama akademik bir prototiptir, tıbbi teşhis amacı taşımaz.

## Mevcut durum

Uygulamanın Android sürümü baştan sona kodlandı ve emülatörde **yapay sinyalle** test edildi. **Uygulamayla gerçek
parmaktan ölçüm henüz alınmadı.** Analiz kodu herkese açık gerçek kayıtlarla değerlendirildi: parmakta 30 kişi, 1926 kayıt için
kalite F1 0,62; kayıtların %31'inde nabız gösterildi ve bunlarda MAE 8,1 BPM ([docs/RESULTS.md](docs/RESULTS.md)).
Ayrıntı: [docs/PROGRESS.md](docs/PROGRESS.md)

| Özellik | Durum |
| --- | --- |
| Kamera, flaş, parmak algılama, ivmeölçer, jiroskop | Var, fiziksel cihaz testi bekliyor |
| BPM, PPI, sinyal kalitesi (SQI), hareket düzeltme, PRV | Var, sentetik sinyalle test edildi |
| Sonuç, geçmiş, eğilim grafikleri, kişisel referans, CSV, silme | Var |
| Beş yöntemin (A–E) aynı kayıtta karşılaştırılması | Var, gerçek deney yapılmadı |
| iOS | Kotlin kodu derlendi; uygulama derlenmedi ve çalıştırılmadı |
| Stres analizi | Geliştirilmedi, etiketli veri yok |

![Sentetik sinyalle ekran görüntüleri](docs/images/ekranlar-sentetik.png)

*Ekranlardaki değerler yapay sinyalden gelir, insan ölçümü değildir.*
## Teknolojiler

Kotlin Multiplatform, Compose Multiplatform (Material 3), CameraX, SQLDelight, Coroutines ve StateFlow, Gradle Kotlin DSL.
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

iOS uygulaması macOS ve Xcode gerektirir ve henüz derlenmedi. Bkz. [iosApp/README.md](iosApp/README.md)

## Mimari

Clean Architecture ve MVVM. Ortak kod `shared`, Android kabuğu `androidApp`, Swift giriş kodu `iosApp` içindedir.
Bkz. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)

## Sınırlılıklar

- Uygulamanın kendi ölçümleri henüz referans cihazla karşılaştırılmadı; füzyonun gerçek etkisi bilinmiyor.
- Eşikler ve parametreler deneysel başlangıç değerleridir.
- 60 saniyelik PRV, 5 dakikalık HRV ölçümünün yerini tutmaz. Uygulama stres veya hastalık teşhisi koymaz.

## Belgeler

[Genel bakış](docs/PROJECT_OVERVIEW.md) ·
[Mimari](docs/ARCHITECTURE.md) ·
[Algoritmalar](docs/ALGORITHMS.md) ·
[Plan](docs/DEVELOPMENT_PLAN.md) ·
[Test planı](docs/TEST_PLAN.md) ·
[Sonuçlar](docs/RESULTS.md) ·
[Deney protokolü](docs/EXPERIMENT_PROTOCOL.md) ·
[Kaynaklar](docs/REFERENCES.md) ·
[İlerleme](docs/PROGRESS.md)
