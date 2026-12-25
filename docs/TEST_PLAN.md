# Test planı

Sentetik sinyal testleri yalnızca kodun matematiğini doğrular; **insan ölçümlerinin doğruluğunu kanıtlamaz.**

## Birim testleri

Komut: `.\gradlew.bat :shared:testAndroidHostTest`

| Konu | Faz | Durum |
| --- | --- | --- |
| Vektör büyüklüğü, yapılandırma, kalite sınıfı, ölçüm durumları | 1 | Yazıldı |
| Veritabanı (kayıt, silme, dosyayı yeniden açma), CSV, liste ViewModel'i | 7 | Yazıldı |
| YUV → RGB, parmak algılama, örnekleme hızı, grafik ölçekleme | 2 | Yazıldı |
| Ölçüm durum geçişleri; iptal, hata ve zaman aşımında kameranın kapanması (sahte kamera) | 2 | Yazıldı |
| Hareket sınıflandırması, eksik jiroskop, saat eşleme | 3 | Yazıldı |
| Senkronizasyon, filtre, tepe tespiti, BPM | 4 | Yazıldı |
| SQI, adaptif filtre, geri dönüş kuralı, 144 hareketli kayıt | 5 | Yazıldı |
| RMSSD, SDNN, kişisel referans | 6 | Yazıldı |
| MAE, RMSE, MAPE, A–E karşılaştırması | 8 | Yazıldı |

Sentetik sinyaller: 1 Hz = 60, 1,2 Hz = 72, 1,5 Hz = 90 ve 2 Hz = 120 BPM. Bunlara kontrollü gürültü,
hareket artefaktı, eksik örnek ve düzensiz zaman damgası eklenir.

## Arayüz testleri (emülatör veya telefon)

Komut: `.\gradlew.bat :androidApp:connectedDebugAndroidTest` (test sonunda uygulamayı ve kayıtlarını cihazdan siler)

`MeasurementFlowTest`, sahte kamera ve sensörle ölçüm → sonuç → kaydetme → geçmiş → silme, referans oluşturma ve sıfırlama,
yöntem karşılaştırması ve gürültülü sinyalin reddi akışlarını dener.

## Fonksiyonel testler (cihazda, elle)

| Senaryo | Faz |
| --- | --- |
| Temel ekranlar açılır, geri dönüş çalışır, internet kapalıyken çalışır | 1 |
| Kamera izni verilir / reddedilir | 2 |
| Flaş açılır, ölçüm bitince ve iptalde kapanır | 2 |
| Parmak kaldırılınca uyarı, geri sayımın doğruluğu | 2 |
| Uygulama arka plana alınınca kamera ve sensörlerin durması | 2–3 |
| Hareket uyarısı, jiroskopsuz cihaz | 3 |
| Düşük kaliteli ölçümün reddedilmesi | 5 |
| Referans oluşturma ve sıfırlama | 6 |
| Kaydetme, listeleme, silme, CSV | 7 |

## Performans testleri

Kare işleme süresi, bellek, kare kaybı, analiz süresi, ısınma ve art arda ölçümlerde kaynakların bırakılması.
Faz 2'den itibaren fiziksel cihazda ölçülecek ve gerçek değerlerle raporlanacak.
