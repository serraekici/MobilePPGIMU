# Deney protokolü (taslak)

> Henüz hiçbir deney yapılmadı ve bu belgede sonuç yoktur.

## Karşılaştırılan yöntemler

| Yöntem | PPG | İvmeölçer | Jiroskop | Adaptif füzyon | SQI ile ret |
| --- | --- | --- | --- | --- | --- |
| A – Temel | ✓ | | | | |
| B – İvmeölçer destekli | ✓ | ✓ | | | |
| C – Jiroskop destekli | ✓ | | ✓ | | |
| D – Adaptif füzyon | ✓ | ✓ | ✓ | ✓ | |
| E – Önerilen sistem | ✓ | ✓ | ✓ | ✓ | ✓ |

Beş yöntem de **aynı ham kayıtlar** üzerinde çalıştırılır.

## Senaryolar

Sabit telefon, hafif hareket, kontrollü dönme, parmak temasının değişmesi, kısa veri kaybı, düşük sinyal kalitesi,
farklı Android cihazlar ve ileride iOS.

## Referans ölçüm

Tercih sırası: doğrulanmış ECG cihazı, göğüs bandı, uygun bir nabız ölçer. Cihazın modeli ve sınırlılıkları yazılır.
RMSSD ve SDNN doğrulaması için **atım bazlı** referans gerekir; yalnızca ortalama BPM gösteren cihaz yetmez.

## Metrikler

```text
MAE  = ortalama(|tahmin − referans|)
RMSE = sqrt(ortalama((tahmin − referans)²))
MAPE = 100 × ortalama(|tahmin − referans| / referans)
Kapsama = geçerli ölçüm sayısı / toplam ölçüm sayısı
```

Yöntem E bazı ölçümleri reddettiği için hata oranı tek başına yanıltıcıdır. **Hata her zaman kapsama oranıyla birlikte
raporlanır.** Ayrıca analiz süresi, veri kaybı ve füzyon öncesi/sonrası SQI kaydedilir.

## Kayıt edilecek bilgiler

Cihaz modeli, Android sürümü, algoritma sürümü, `MeasurementConfig` değerleri, gerçek FPS ve IMU hızı, senaryo,
referans cihaz ve anonim katılımcı kodu. Ad gibi kişisel bilgiler kaydedilmez.

## Başlamadan önce

- Gönüllülerden veri toplamadan önce üniversitenin etik kurul gerekliliği danışmanla netleştirilmeli.
- Gönüllülere ölçüm, flaşın ısınması ve istedikleri an bırakabilecekleri açıklanmalı.
- Kayıtlar repository'ye eklenmemeli.
