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

B ve C, tek sensörün etkisini olduğu gibi göstermek için füzyon kötüleştirse bile geri dönmez. D geri döner ama hiçbir
pencereyi reddetmez.

## Uygulamada nasıl yapılır?

1. Referans cihazı tak, Ana ekran → **Yöntem Karşılaştırması** → **Yeni Deney Kaydı**.
2. Ölçüm bitince beş sonuç görünür. Senaryoyu seç, referans nabzı ve cihazı yaz, **Deneyi Kaydet**.
3. Aynı ekrandaki özet MAE, RMSE, MAPE ve geçerli sonuç sayısını gösterir. CSV ile dışa aktarılır.
4. Kaydı sonradan yeniden incelemek için **Ham Kaydı CSV Olarak Dışa Aktar** kullanılır; ham kayıt uygulamada saklanmaz.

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

## Stres analizi için gerekenler

Faz 9, veri olmadığı için geliştirilmedi. Bir model denemeden önce şunlar gerekir:

- Aynı kişiden hem dinlenme hem kontrollü stres (ör. zihinsel aritmetik) kayıtları ve her kayıt için etiket.
- Etiketin nasıl konduğu (görev koşulu veya geçerliliği bilinen bir anket) önceden yazılmalı.
- Eğitim ve test kişilere göre ayrılmalı; aynı kişinin kayıtları iki tarafta bulunmamalı.
- Sonuç F1, kesinlik ve duyarlılıkla, kişi sayısı belirtilerek ve basit bir taban yöntemle birlikte raporlanmalı.

O zamana kadar uygulama yalnızca kişisel referanstan sapmayı gösterir, stres demez.

## Başlamadan önce

- Gönüllülerden veri toplamadan önce üniversitenin etik kurul gerekliliği danışmanla netleştirilmeli.
- Gönüllülere ölçüm, flaşın ısınması ve istedikleri an bırakabilecekleri açıklanmalı.
- Kayıtlar repository'ye eklenmemeli.
