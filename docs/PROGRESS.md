# İlerleme

Son güncelleme: 22 Aralık 2026

| Faz | Durum |
| --- | --- |
| 1 – Kurulum ve mimari | Geliştirme tamamlandı, proje sahibinin onayı bekleniyor |
| 2 – Kamera ve PPG | Başlanmadı |
| 3 – IMU | Başlanmadı |
| 4 – Sinyal işleme ve BPM | Başlanmadı |
| 5 – Kalite ve füzyon | Başlanmadı |
| 6 – PRV ve kişisel referans | Başlanmadı |
| 7 – Sonuç ekranları ve veritabanı | Başlanmadı |
| 8 – Deneysel değerlendirme ve iOS | Başlanmadı |
| 9 – Deneysel stres analizi | Başlanmadı |

## Faz 1

**Tamamlanan**

- [x] Repository incelemesi: başlangıçta yalnızca tek satırlık README vardı.
- [x] KMP, Compose Multiplatform ve Gradle yapılandırması.
- [x] Ana ekran, hazırlık, canlı ölçüm iskeleti, geçmiş, kişisel referans ve hakkında ekranları; ekranlar arası geçiş.
- [x] Temel modeller: sensör örnekleri, `MeasurementConfig`, `MeasurementState`, `MeasurementResult`, `BaselineProfile`.
- [x] Ölçüm repository arayüzü ve geçici bellek içi uygulaması.
- [x] README, AGENTS.md ve `docs/` belgeleri.

**Doğrulama**

| Kontrol | Sonuç |
| --- | --- |
| `:androidApp:assembleDebug` | Başarılı |
| `:shared:testAndroidHostTest` | 10 test, 0 hata |
| `:androidApp:lintDebug` | Başarılı |
| Pixel 8a emülatörü (Android 16) | Altı ekran açıldı; Geri butonu, sistem geri tuşu ve iptal çalıştı |
| `:shared:compileKotlinIosArm64` | Ortak Kotlin kodu iOS için derlendi (uygulama değil) |

**Doğrulanmayan**

- Fiziksel Android telefonda çalıştırma.
- iOS uygulaması: Xcode projesi yok, Swift kodu derlenmedi.
- Koyu tema ve ekran döndürme.

**Sonraki fazlara bırakılan**

- Analiz ve sonuç ekranları gerçek veri gerektirdiği için Faz 2 ve 7'de eklenecek.
- `SynchronizedSample`, `SignalQualityResult`, `FusionResult`, `PeakDetectionResult`, `PrvResult` gibi modeller,
  onları üreten algoritmalarla birlikte tanımlanacak.
