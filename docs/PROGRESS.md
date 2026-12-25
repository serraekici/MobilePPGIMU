# İlerleme

Son güncelleme: 25 Aralık 2026

| Faz | Kod | Doğrulama |
| --- | --- | --- |
| 1 – Kurulum ve mimari | Tamam | Emülatör |
| 2 – Kamera ve PPG | Tamam | **Fiziksel cihaz bekliyor** |
| 3 – IMU | Tamam | Birim testi, emülatör; **fiziksel cihaz bekliyor** |
| 4 – Sinyal işleme ve BPM | Tamam | Sentetik sinyal |
| 5 – Kalite ve füzyon | Tamam | Sentetik sinyal |
| 6 – PRV ve kişisel referans | Tamam | Sentetik sinyal, emülatör |
| 7 – Sonuç ekranları ve veritabanı | Tamam | Birim testi, emülatör |
| 8 – A–E karşılaştırması | Tamam | Sentetik sinyal; **gerçek deney yapılmadı** |
| 8 – iOS | Yazıldı | Yalnızca Kotlin derlendi; **uygulama derlenmedi** |
| 9 – Deneysel stres analizi | **Geliştirilmedi** | Etiketli veri yok |

## Son doğrulama

| Kontrol | Sonuç |
| --- | --- |
| `:shared:testAndroidHostTest` | 73 test: 72 geçti, 1 atlandı (veri klasörü isteyen değerlendirme) |
| Gerçek kayıtlarla değerlendirme (BUT PPG v2, 30 kişi, 1926 parmak kaydı) | F1 0,62; kapsama %31; MAE 8,1 BPM. Bkz. [RESULTS.md](RESULTS.md) |
| `:androidApp:assembleDebug`, `:androidApp:lintDebug`, `:shared:compileKotlinIosArm64` | Başarılı |
| `MeasurementFlowTest`, Pixel 8a emülatörü (Android 16) | 4 test, 0 hata (sentetik kamera ve sensör) |
| Aynı emülatörde kamera ve sensör kullanımı | Ölçümde açılıyor; iptalde ve arka plana geçince kapanıyor |

Testler iki gerçek hatayı ortaya çıkardı ve ikisi de düzeltildi: saf gürültüden BPM üretilmesi ve kusursuz sinyalde SQI
ortalamasının yuvarlama yüzünden 100'ü aşıp uygulamayı kapatması.

## Fiziksel cihazda yapılacaklar

- [ ] Gerçek parmaktan PPG görünmesi, flaşın açılıp her durumda kapanması, ısınma.
- [ ] Parmak, hareket ve SQI eşiklerinin gerçek kayıtlarla gözden geçirilmesi.
- [ ] Gerçek kare hızı, sensör hızı ve kamera–sensör saatlerinin eşlenmesi.
- [ ] Referans cihazla A–E deneyleri (bkz. [deney protokolü](EXPERIMENT_PROTOCOL.md)).
- [ ] CSV dosyasının kaydedilmesi, koyu tema, ekran döndürme, jiroskopsuz veya flaşsız cihaz.
## Faz 2

**Tamamlanan**

- [x] Kamera izni: verilmedi, reddedildi, engellendi (ayarlara yönlendirme).
- [x] CameraX kare akışı, flaş kontrolü, pozlama kilidi, YUV → RGB dönüşümü.
- [x] Parmak algılama, 3 saniyelik kararlılık süresi, 60 saniyelik kayıt, temas kaybında baştan başlama.
- [x] Canlı ham PPG grafiği ve kayıt özeti (örnek sayısı, gerçek kare hızı, en uzun boşluk, temas oranı).
- [x] Flaşı veya arka kamerası olmayan cihaz için açıklama.

**Doğrulama**

| Kontrol | Sonuç |
| --- | --- |
| Birim testleri | 27 test, 0 hata (sentetik veri ve sahte kamera) |
| `:androidApp:assembleDebug`, `:shared:compileKotlinIosArm64` | Başarılı |
| Emülatör: izin reddi ve engellenmesi | Çalıştı |
| Emülatör: kamera iptalde, arka planda ve 30 saniyelik zaman aşımında kapanıyor | Kamera servis kaydından doğrulandı |

**Doğrulanmayan (fiziksel cihaz gerekir)**

- [ ] Başarı kriteri: gerçek parmaktan PPG zaman serisi.
- [ ] Parmak algılama eşikleri, flaşın gerçekten açılıp kapanması, pozlama kilidinin etkisi.
- [ ] Gerçek kare hızı, ısınma ve 60 saniyelik ölçümün cihazda tamamlanması.
- [ ] Flaşsız cihaz ekranı.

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

- Analiz ve sonuç ekranları BPM hesabı gerektirdiği için Faz 4 ve 7'de eklenecek.
- `SynchronizedSample`, `SignalQualityResult`, `FusionResult`, `PeakDetectionResult`, `PrvResult` gibi modeller,
  onları üreten algoritmalarla birlikte tanımlanacak.
