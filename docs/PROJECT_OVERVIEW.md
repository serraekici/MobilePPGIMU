# Projeye genel bakış

**Mobil PPG ve IMU Füzyonu ile Çevrimdışı (On-Device) Stres ve Kardiyovasküler Analiz**
*Mobile PPG and IMU Fusion for Offline (On-Device) Stress and Cardiovascular Analysis*

## Amaç

Ek donanım olmadan, telefonun kamerası, flaşı, ivmeölçeri ve jiroskopuyla fizyolojik ölçüm yapmak;
hareket kaynaklı bozulmaları belirlemek ve uygun koşullarda azaltmak. Bütün analiz cihaz üzerinde yapılır.

## Hedeflenen çıktılar

BPM, PPG grafiği, hareket seviyesi, sinyal kalite indeksi (SQI), nabız aralıkları (PPI), PRV (RMSSD, SDNN),
kişisel referansla karşılaştırma ve ölçüm geçmişi. Deneysel stres göstergesi en son aşamadadır ve yeterli
veri bulunmazsa geliştirilmiş sayılmayacaktır.

## Araştırılan katkı

PPG ve IMU'nun ayrı ayrı veya birlikte kullanımı yeni değildir. Araştırılan şey, şu parçaların tek bir
çevrimdışı mobil sistemde birleştirilmesi ve etkisinin ölçülmesidir:

- temaslı kamera PPG'si ile eş zamanlı ivmeölçer ve jiroskop kaydı,
- pencere bazlı kalite değerlendirmesi ve düşük kaliteli ölçümün reddedilmesi,
- hareket koşuluna göre adaptif sensör referansı seçimi,
- kişisel referansla karşılaştırma,
- Android ve iOS için ortak analiz kodu.

Bu yaklaşımın iyileştirme sağlayıp sağlamadığı henüz bilinmiyor. A–E yöntemleri aynı kayıtlar üzerinde
karşılaştırılarak değerlendirilecek ([deney protokolü](EXPERIMENT_PROTOCOL.md)).

## Kapsam dışı

Tıbbi teşhis, kesin stres tespiti, bulut işleme ve başlangıç aşamasında LF/HF gibi frekans alanı metrikleri.

## Terimler

| Terim | Anlamı |
| --- | --- |
| PPG | Fotopletismografi: dokudaki kan hacmi değişiminin ışıkla izlenmesi |
| IMU | Ataletsel ölçüm birimi: ivmeölçer ve jiroskop |
| ROI | Görüntünün analiz edilen bölgesi |
| PPI | Ardışık iki nabız tepesi arasındaki süre (ms) |
| PRV | Nabız hızı değişkenliği. ECG'den elde edilen HRV ile aynı kabul edilmez |
| SQI | Deneysel sinyal kalite indeksi (0–100). Klinik güvenilirlik yüzdesi değildir |
