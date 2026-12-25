# Algoritmalar

> **Durum:** Bütün bölümler kodlandı ve sentetik verilerle test edildi. Uygulamayla gerçek parmaktan ölçüm
> alınmadı; BPM ve SQI herkese açık gerçek kayıtlarla değerlendirildi ([sonuçlar](RESULTS.md)).
> Bütün eşikler `MeasurementConfig` içindedir ve deneyseldir.

"Köken" satırı üç değerden birini alır: **standart yöntem**, **literatürden esinlenme**, **tasarım tercihi**.
Makalelerin tam metinleri incelenmedi; bu yüzden hiçbir algoritma "makaledeki yöntem" olarak sunulmaz.

## 0. Kameradan ham PPG örneği (Faz 2, kodlandı)

**YUV → RGB dönüşümü** (`YuvRoiAverager`)

```text
R = Y + 1.402 (V − 128)
G = Y − 0.344136 (U − 128) − 0.714136 (V − 128)
B = Y + 1.772 (U − 128)
```

- **Amaç:** Her kareyi, merkez bölgesinin (ROI) ortalama kırmızı, yeşil ve mavi değerine indirmek.
- **Girdi / çıktı:** YUV_420_888 karesi / 0–255 arası üç ortalama ve doymuş piksel oranı.
- **Parametreler:** ROI her kenarın 0,5'i; bir rengi 250 ve üzeri olan piksel doymuş sayılır.
- **Köken:** Dönüşüm standart (tam aralıklı BT.601); ROI ve doygunluk sınırı tasarım tercihi.
- **Sınırlılık:** Tam aralık varsayılır. Farklı renk aralığı kullanan cihazda değerler kayar.

**Parmak algılama** (`FingerDetector`)

- **Kural:** `R < 40` ve `R + G + B < 120` ise ışık yetersiz; `R / (R + G + B) < 0,5` ise parmak yok; piksellerin yarısından fazlası
  doymuşsa çok parlak; diğer durumda temas iyi.
- **Köken:** Tasarım tercihi. Dokunun yeşil ve maviyi kırmızıdan çok soğurmasına dayanır.
- **Sınırlılık:** Eşikler gerçek cihazda ayarlanmadı. Kırmızı bir yüzey parmak sanılabilir.

**Gerçek örnekleme hızı** (`computeSamplingStats`)

- **Formül:** `hız = (N − 1) / (t_son − t_ilk)`; ayrıca ardışık kareler arasındaki en uzun boşluk.
- **Köken:** Standart yöntem.

**Pozlama kilidi:** Kararlılık süresinin ikinci yarısında otomatik pozlama ve beyaz dengesi, destekleyen cihazda
sabitlenir. Tasarım tercihidir; sinyale etkisi fiziksel cihazda ölçülecek.

## 1. Hareket büyüklüğü ve seviyesi (Faz 3)

**Yer çekimini çıkarma** (`removeGravity`)

```text
α = Δt / (τ + Δt),  τ = 0,5 s
yerÇekimi += α (ölçülen − yerÇekimi)
doğrusal   = ölçülen − yerÇekimi
```

- **Amaç:** Hareketsiz ivmeölçerin gösterdiği yaklaşık 9,81 m/s² değerini hareketten ayırmak.
- **Köken:** Standart yöntem (birinci dereceden alçak geçiren süzgeç); τ tasarım tercihi.

**Sınıflandırma** (`MotionAnalyzer`): Her sensörün RMS değeri kendi eşiğiyle karşılaştırılır, sensörlerden biri yeterlidir.

| Seviye | İvme (m/s²) | Açısal hız (rad/s) |
| --- | --- | --- |
| Orta | ≥ 0,25 | ≥ 0,15 |
| Yüksek | ≥ 1,2 | ≥ 1,0 |

- **Köken:** Tasarım tercihi. İki birim toplanmaz; şiddet, `max(ivme/1,2 ; açısal hız/1,0)` biçiminde birimsizdir.
- **Sınırlılık:** Telefon dururken parmağın kendi hareketi IMU'da görünmez. Kaydın genel seviyesi bütün sürenin
  RMS değeridir, kısa bir sarsıntı burada kaybolabilir; pencere seviyeleri bunu ayrıca yakalar.

## 2. Zaman senkronizasyonu (Faz 3–4)

**Saat doğrulama** (`CameraClockAligner`): Android'de kamera, sensörlerden farklı bir saat kullanabilir. İlk karenin yaşı iki
saate göre hesaplanır; kareyi 0–1 saniye yaşında gösteren saat doğru kabul edilir. Hiçbiri uymazsa füzyon yapılmaz.
Köken: tasarım tercihi.

**Yeniden örnekleme** (`resample`): `v(t) = v0 + (v1 − v0) × (t − t0) / (t1 − t0)`

- Kare hızı, zaman damgaları arasındaki **medyan** süreden bulunur. PPG ve IMU aynı eşit aralıklı eksene taşınır.
- 250 ms'den uzun boşluk doldurulmaz; sinyal orada bölünür. 5 saniyeden kısa parça kullanılmaz.
- **Köken:** Standart yöntem; sınırlar tasarım tercihi.

## 3. Ön işleme ve bant geçiren süzgeç (Faz 4)

- **Adımlar:** Parmaksız kareleri at → böl → eşit aralığa taşı → ortalamayı çıkar → süz.
- **Süzgeç** (`BandPassFilter`): 0,7 Hz yüksek geçiren ve 4,0 Hz alçak geçiren iki Butterworth biquad. İleri ve geri
  uygulanır; bu, tepelerin zamanda kaymasını engeller.
- **Kanal:** Kırmızı ve yeşilden otokorelasyonu yüksek olan. Kırmızı doyabilir, yeşil çok karanlık kalabilir.
- **Polarite:** Kan artınca ışık azalır, bu yüzden sinyal ters çevrilir. Türevin çarpıklığı tersini gösterirse düzeltilir.
- **Köken:** Süzgeç standart; sınır frekansları, kanal ve polarite kuralı tasarım tercihi.
- **Sınırlılık:** 42 BPM'in altındaki nabız süzgeçle zayıflar. Aynı banttaki hareketi süzgeç ayıramaz.

## 4. Ritim, tepe, PPI ve BPM (Faz 4)

- **Ritim** (`RhythmEstimator`): Hann penceresi ve Goertzel ile en güçlü frekans; otokorelasyonla doğrulama. Yarı frekansta
  da güç varsa ve benzerlik belirgin artıyorsa ikinci harmoniğe aldanıldığı anlaşılır ve yarı frekans seçilir.
- **Tepe** (`PeakDetector`): Yerel RMS'in 0,3 katını aşan yerel en büyükler; yüksekten başlanır, beklenen aralığın 0,6
  katından yakın olanlar elenir. Tepe zamanı parabolle iki kare arasına hassaslaştırılır.
- **PPI** (`beatIntervals`): `PPI[i] = t[i+1] − t[i]`. 250–1500 ms dışında olan veya komşularının medyanından %25'ten
  fazla sapan aralık reddedilir.
- **BPM:** `60000 / ortalama(geçerli PPI)`. Spektrumun verdiği BPM ile %10'dan fazla ayrışırsa sonuç gösterilmez.
- **Köken:** Standart yöntemler; eşikler tasarım tercihi.
- **Sınırlılık:** Düzensiz ritimde (ör. aritmi) gerçek atımlar "hatalı" sayılabilir. Uygulama aritmi değerlendirmez.

## 5. Sinyal kalite indeksi (Faz 5)

```text
SQI = 100 × min( Σ(w_k s_k) / Σw_k ,  1,2 × ritimPuanı )
ritimPuanı = (0,30 × periyodiklik + 0,25 × tepe tutarlılığı) / 0,55
```

| Bileşen | Ağırlık | Hesap (0–1) |
| --- | --- | --- |
| Periyodiklik | 0,30 | `(otokorelasyon − 0,3) / 0,5` |
| Tepe tutarlılığı | 0,25 | `(geçerli aralık oranı − 0,5) / 0,5` |
| Optik | 0,15 | İyi temaslı ve doymamış karelerin oranı |
| Hareket | 0,15 | `1 − hareket şiddeti`; sensör yoksa ağırlığı dağıtılır |
| Veri bütünlüğü | 0,15 | Gelen kare / beklenen kare |

- **Üst sınır neden var?** İlk sürümde saf gürültü 62 puan alıp BPM üretti, çünkü hareketsizlik ve temas puanı ritmin
  yokluğunu örtüyordu. Sınır eklenince 100 farklı gürültü kaydının hiçbiri sonuç vermedi.
- **Hareketle çakışma:** Ritim, hareketin kendi frekansında veya iki katındaysa ritim puanları düşürülür.
- **Köken:** Tasarım tercihi. SQI istatistiksel güven aralığı veya klinik doğruluk değildir.

## 6. Uyarlanır PPG–IMU füzyonu (Faz 5)

Kayıt yaklaşık 10 saniyelik pencerelere ayrılır.

| Pencere | İşlem (E yöntemi) |
| --- | --- |
| Düşük hareket | Yalnızca standart süzgeç |
| Orta hareket | İvmeölçer, jiroskop veya ikisiyle NLMS denenir; SQI'si en yüksek olan seçilir |
| Yüksek hareket | Pencere reddedilir |

```text
y = wᵀx,   e = d − y,   w ← w + μ e x / (ε + ‖x‖²)
```

- `d` süzülmüş PPG, `x` aynı bantla süzülmüş hareket eksenlerinin ±2 örneklik penceresi, `e` temizlenmiş PPG'dir.
- **Parametreler:** μ = 0,03; ε = 1; kayıt üzerinden 3 geçiş.
- **Geri dönüş:** SQI en az 2 puan artmazsa füzyonsuz sinyal kullanılır. B ve C yöntemleri bunu bilerek uygulamaz.
- **Sonuç koşulu (E):** Pencere SQI ≥ 60, en az 30 saniye kabul edilmiş sinyal, en az 15 geçerli aralık, spektrumla uyum.
- **Köken:** NLMS standarttır. Harekete göre referans seçme fikri Lee vd. (2022) çalışmasından **esinlenmedir**,
  o yöntemin uygulaması değildir.
- **Sınırlılık:** NLMS yalnızca doğrusal ilişkiyi siler. Nabız hareketle aynı frekanstaysa ikisi ayrılamaz.

### Sentetik deneme

Birim testlerinde 144 yapay hareketli kayıt vardır (yarısında doğrusal olmayan bozulma). "Yeni" koşullar, kurallar
belirlendikten sonra eklendi. **Bunlar insan ölçümü değildir ve başarı skoru olarak sunulmamalıdır.**

| Yöntem | Ayar koşulları: MAE / sonuç oranı | Yeni koşullar: MAE / sonuç oranı |
| --- | --- | --- |
| A | 36,7 / 72 kayıtta 72 | 33,1 / 72 kayıtta 72 |
| B | 14,2 / 72 kayıtta 72 | 23,7 / 72 kayıtta 72 |
| C | 14,4 / 72 kayıtta 72 | 24,2 / 72 kayıtta 72 |
| D | 5,1 / 72 kayıtta 72 | 11,3 / 72 kayıtta 72 |
| E | 0,2 / 72 kayıtta 51 | 0,4 / 72 kayıtta 45 |

E'nin düşük hatası, zor kayıtları reddetmesiyle birlikte okunmalıdır.

## 7. PRV (Faz 6)

```text
RMSSD = sqrt( ortalama( (PPI[i+1] − PPI[i])² ) )
SDNN  = sqrt( Σ (PPI[i] − ortalamaPPI)² / (N − 1) )
```

- RMSSD farkı yalnızca **gerçekten art arda gelen** iki geçerli aralıkta alınır.
- **Koşullar:** En az 30 geçerli aralık, SQI ≥ 70, en az 25 kare/sn. Sağlanmazsa değer `null` olur.
- **Köken:** Formüller standart; koşullar tasarım tercihi.
- **Sınırlılık:** 60 saniyelik PRV, 5 dakikalık HRV ile eşdeğer değildir.

## 8. Kişisel referans (Faz 6)

- **Hesap:** En az 3 geçerli dinlenme ölçümünün medyanı. RMSSD ve SDNN için yeterlilik ayrı aranır.
- **Karşılaştırma:** BPM farkı ±5, RMSSD ve SDNN farkı ±%20 içindeyse "benzer".
- **Köken:** Tasarım tercihi. Sapma tek başına stres kanıtı değildir.

## 9. Stres analizi (Faz 9): geliştirilmedi

Etiketli stres verisi olmadığı için model eğitilmedi ve uygulamada stres skoru yok. Gerekenler
[deney protokolünde](EXPERIMENT_PROTOCOL.md#stres-analizi-için-gerekenler) yazılıdır.