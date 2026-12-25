# Geliştirme planı

Faz 3–9, proje sahibinin 25 Aralık 2026 tarihli isteğiyle ara onay beklenmeden geliştirildi. Fiziksel cihaz testi en sona bırakıldı.
Güncel durum: [PROGRESS.md](PROGRESS.md)

| Faz | Kapsam | Başarı kriteri |
| --- | --- | --- |
| 1 | KMP kurulumu, mimari, temel ekranlar, modeller, belgeler | Android uygulaması derlenir, temel ekranlar açılır |
| 2 | Kamera izni, CameraX, flaş, RGB çıkarma, canlı ham PPG, 60 sn ölçüm | Fiziksel Android cihazda gerçek kamera zaman serisi |
| 3 | İvmeölçer, jiroskop, hareket göstergesi, eş zamanlı kayıt | PPG ve IMU aynı oturumda kaydedilir |
| 4 | Senkronizasyon, filtre, tepe tespiti, BPM | Bilinen frekanslı sentetik sinyalde beklenen BPM |
| 5 | Pencereleme, SQI, hareketli pencere reddi, NLMS | Sabit ve hareketli ölçüm ayrışır, füzyon etkisi ölçülür |
| 6 | PPI, RMSSD, SDNN, kişisel referans | Yetersiz veride PRV üretilmez, referans karşılaştırması çalışır |
| 7 | Sonuç, geçmiş, grafik, veritabanı, CSV, silme | Kayıtlar uygulama kapanınca korunur |
| 8 | A–E karşılaştırması, performans, iOS | Referans cihazla hata ve kapsama oranı raporlanır |
| 9 | Deneysel stres analizi | Yalnızca yeterli etiketli veri varsa |

## Faz 2 için ayrıntılı sıra

1. `sensor` içinde kamera için ortak arayüz ve ölçüm durum geçişlerinin testleri.
2. Kamera izni akışı: verildi, reddedildi, kalıcı reddedildi.
3. CameraX `ImageAnalysis` ile düşük çözünürlüklü kare akışı ve flaş kontrolü.
4. `YUV_420_888` karesinin merkez bölgesinden RGB ortalaması. Dönüşüm bilinen renklerle test edilir.
5. Parmak teması ve doygunluk kontrolü.
6. Zaman damgalarından gerçek FPS hesabı.
7. Canlı ham PPG grafiği (Compose Canvas) ve 60 saniyelik geri sayım.
8. İptal, hata ve arka plana geçişte kamera ile flaşın kapanması.
9. Fiziksel cihaz testi. Emülatörde gerçek PPG elde edilemez.

## Ertelenen kararlar

- **Pozlama ve beyaz dengesi kilidi:** Kodlandı; sinyali iyileştirip iyileştirmediği fiziksel cihazda karşılaştırılacak.
- **Eşikler:** Parmak, hareket ve SQI eşikleri ilk gerçek kayıtlardan sonra gözden geçirilecek.
