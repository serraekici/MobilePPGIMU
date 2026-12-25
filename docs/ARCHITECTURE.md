# Mimari

## Modüller

| Modül | Görevi |
| --- | --- |
| `shared` | Ortak veri modelleri, arayüz, veritabanı ve sinyal işleme. Kodun büyük bölümü burada |
| `androidApp` | Android uygulamasının kabuğu: `MainActivity`, manifest, simge |
| `iosApp` | Swift giriş kodu ve XcodeGen tanımı. macOS'ta henüz derlenmedi |

## Katmanlar

```text
presentation  ──►  domain  ◄──  data
(ekran, ViewModel) (model,      (repository
                    arayüzler)   uygulamaları)
        ▲                          ▲
        └────── AppContainer ──────┘
```

`domain` hiçbir katmanı tanımaz. Örneğin geçmiş ekranı `MeasurementRepository` arayüzünü kullanır; verinin
bellekte mi veritabanında mı olduğunu bilmez. Testler bu sayede sahte repository kullanır. `AppContainer` kamera,
sensör ve veritabanı sürücüsünü platformdan alır; Android'de `PpgApplication` onu süreç boyunca tek tutar.

MVVM akışı: Repository `Flow` yayımlar → ViewModel bunu `StateFlow` durumuna çevirir → ekran durumu çizer.
Kullanıcı işlemleri ters yönde, fonksiyon çağrısı olarak gider.

## Klasörler (`shared/src/commonMain/kotlin/com/mobileppgimu`)

| Klasör | İçerik | Faz |
| --- | --- | --- |
| `domain/model`, `domain/repository` | Veri modelleri ve sözleşmeler | 1 |
| `domain/export` | CSV üretimi | 7–8 |
| `data/repository`, `sqldelight/` | SQLite tabloları ve repository uygulamaları | 7–8 |
| `presentation/*` | Ekranlar ve ViewModel'ler | 1 ve sonrası |
| `sensor` | Kamera ve IMU için ortak arayüzler (`PpgCamera`, `MotionSensors`) | 2–3 |
| `signal/*` | `MeasurementSession` (kayıt), `MeasurementAnalyzer` (analiz zinciri) ve onların parçaları | 2–6, 8 |

Yapay sinyal üreteci `shared/src/syntheticData` içindedir; yalnızca testlere girer, uygulamaya girmez.

## Platforma özel kod

`PpgCamera` arayüzü kareleri `Flow` olarak verir. Android bunu `CameraXPpgCamera`, iOS
`AvFoundationPpgCamera` ile gerçekler. `MotionSensors` da aynı düzendedir. Ölçüm kodu verinin nereden geldiğini
bilmez, bu yüzden testlerde sahte kamera ve sensör kullanılır. iOS sınıfları yalnızca derlendi, çalıştırılmadı.

Ölçümün akışı: kamera (kare → RGB) ve sensörler → `MeasurementSession` (durum makinesi, ham kayıt) → kamera kapanır →
`MeasurementAnalyzer` (arka plan iş parçacığı) → `MeasurementViewModel` → sonuç ekranı → istenirse veritabanı.

Kamera akışı "soğuktur": dinlenmeye başlanınca kamera ve flaş açılır, dinleme herhangi bir nedenle bitince kapanır.
Tamamlanma, iptal, hata ve arka plana geçiş için ayrı ayrı kapatma kodu yazmak gerekmez.

## Tasarım kararları

- **Elle dependency injection:** Proje küçük olduğu için `AppContainer` yeterli; ek kütüphane yok.
- **`null` ve 0 ayrımı:** Hesaplanamayan ölçüm `null` olur. 0 BPM gerçek bir sonuç gibi görünürdü.
- **`isValid` türetilir:** `invalidReason == null` koşulundan hesaplanır, böylece iki alan çelişemez.
- **Tip güvenli geçiş:** Ekran adresleri metin değil `@Serializable` nesnelerdir.
- **Veritabanı: SQLDelight.** SQL açıkça yazılır ve ek kod üreticisi (KSP) gerekmez. Room KMP de uygun bir seçenekti.
- **Ham kayıt saklanmaz:** Yalnızca sonuç ve grafik için 10 saniyelik işlenmiş dalga yazılır.
- **Yedekleme kapalı:** Sağlık verisi bulut yedeğine gitmesin diye `allowBackup="false"`; Android 12+
  için telefondan telefona aktarım da `data_extraction_rules.xml` ile kapatılır.

## Sürüm seçimi

| Bileşen | Sürüm | Neden |
| --- | --- | --- |
| Gradle | 8.14 | Bilgisayarda zaten kurulu, AGP 8.13 ile uyumlu |
| Android Gradle Plugin | 8.13.2 | Kurulu Android Studio 2025.2.3, AGP 9.0'a kadar destekliyor |
| Kotlin | 2.3.21 | Uyumluluk tablosunda AGP 8.2.2–9.0.0 ve Gradle 9.3.0'a kadar destekli |
| Compose Multiplatform | 1.10.3 | Kotlin 2.1.20 ve sonrasıyla uyumlu |
| CameraX | 1.5.3 | compileSdk 36 ve AGP 8.13 ile derlendiği doğrulandı |
| SQLDelight | 2.3.2 | Android KMP kütüphane eklentisi ve iOS ile derlendiği doğrulandı |
| kotlinx-datetime | 0.7.1 | Yalnızca tarih gösterimi için |
| compileSdk / minSdk | 36 / 26 | SDK 36 kurulu; Android 8.0 ve sonrası destekleniyor |

Bunlar bilerek en yeni sürümler değildir. Daha yeni AGP sürümleri Android Studio'nun da güncellenmesini gerektirir.

Kaynaklar: [Android Studio ve AGP uyumluluğu](https://developer.android.com/studio/releases),
[Kotlin Multiplatform uyumluluk kılavuzu](https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html),
[Android KMP kütüphane eklentisi](https://developer.android.com/kotlin/multiplatform/plugin).
