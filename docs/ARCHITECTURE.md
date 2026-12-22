# Mimari

## Modüller

| Modül | Görevi |
| --- | --- |
| `shared` | Ortak veri modelleri, arayüz ve ileride sinyal işleme. Kodun büyük bölümü burada |
| `androidApp` | Android uygulamasının kabuğu: `MainActivity`, manifest, simge |
| `iosApp` | Swift giriş kodu. Xcode projesi macOS'ta oluşturulacak |

## Katmanlar

```text
presentation  ──►  domain  ◄──  data
(ekran, ViewModel) (model,      (repository
                    arayüzler)   uygulamaları)
        ▲                          ▲
        └────── AppContainer ──────┘
```

`domain` hiçbir katmanı tanımaz. Örneğin geçmiş ekranı `MeasurementRepository` arayüzünü kullanır; verinin
bellekte mi veritabanında mı olduğunu bilmez. Faz 7'de `InMemoryMeasurementRepository` yerine veritabanı
uygulaması gelince yalnızca `AppContainer` değişecek.

MVVM akışı: Repository `Flow` yayımlar → ViewModel bunu `StateFlow` durumuna çevirir → ekran durumu çizer.
Kullanıcı işlemleri ters yönde, fonksiyon çağrısı olarak gider.

## Klasörler (`shared/src/commonMain/kotlin/com/mobileppgimu`)

| Klasör | İçerik | Faz |
| --- | --- | --- |
| `domain/model`, `domain/repository` | Veri modelleri ve sözleşmeler | 1 |
| `data/repository` | Repository uygulamaları | 1, 7 |
| `presentation/*` | Ekranlar ve ViewModel'ler | 1 ve sonrası |
| `sensor` | Kamera ve IMU için ortak arayüzler (`PpgCamera` hazır) | 2–3 |
| `signal/*` | `MeasurementSession` ve kare işleme (hazır); filtre, senkronizasyon, füzyon, tepe tespiti | 2, 4–6 |

Boş klasörler önceden oluşturulmadı; her biri ilk koduyla birlikte eklenecek.

## Platforma özel kod

`PpgCamera` arayüzü kareleri `Flow` olarak verir. Android bunu `CameraXPpgCamera` ile gerçekler; iOS (AVFoundation) Faz 8'de
yazılacak. Ölçüm kodu verinin nereden geldiğini bilmez, bu yüzden testlerde sahte kamera kullanılabilir. IMU da
Faz 3'te aynı düzende eklenecek.

Ölçümün akışı: `CameraXPpgCamera` (kare → RGB) → `MeasurementSession` (durum makinesi) → `MeasurementViewModel` → ekran.

Kamera akışı "soğuktur": dinlenmeye başlanınca kamera ve flaş açılır, dinleme herhangi bir nedenle bitince kapanır.
Tamamlanma, iptal, hata ve arka plana geçiş için ayrı ayrı kapatma kodu yazmak gerekmez.

## Tasarım kararları

- **Elle dependency injection:** Proje küçük olduğu için `AppContainer` yeterli; ek kütüphane yok.
- **`null` ve 0 ayrımı:** Hesaplanamayan ölçüm `null` olur. 0 BPM gerçek bir sonuç gibi görünürdü.
- **`isValid` türetilir:** `invalidReason == null` koşulundan hesaplanır, böylece iki alan çelişemez.
- **Tip güvenli geçiş:** Ekran adresleri metin değil `@Serializable` nesnelerdir.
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
| compileSdk / minSdk | 36 / 26 | SDK 36 kurulu; Android 8.0 ve sonrası destekleniyor |

Bunlar bilerek en yeni sürümler değildir. Daha yeni AGP sürümleri Android Studio'nun da güncellenmesini gerektirir.

Kaynaklar: [Android Studio ve AGP uyumluluğu](https://developer.android.com/studio/releases),
[Kotlin Multiplatform uyumluluk kılavuzu](https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html),
[Android KMP kütüphane eklentisi](https://developer.android.com/kotlin/multiplatform/plugin).
