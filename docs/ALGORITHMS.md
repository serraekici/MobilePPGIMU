# Algoritmalar

> **Durum:** 0. bölümdeki kare işleme kodlandı ve sentetik verilerle test edildi; gerçek parmakla henüz denenmedi.
> Diğer bölümler tasarım planıdır (vektör büyüklüğü ve SQI sınıflandırması dışında).

"Köken" satırı üç değerden birini alır: **standart yöntem**, **literatürden esinlenme**, **tasarım tercihi**.
Makalelerin tam metinleri henüz incelenmedi; ilgili fazda okunup bu belge güncellenecek.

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

## 1. Hareket büyüklüğü

- **Formül:** `A = sqrt(ax² + ay² + az²)`, `G = sqrt(gx² + gy² + gz²)`
- **Amaç:** Telefonun yönünden bağımsız hareket şiddeti.
- **Girdi / çıktı:** m/s² veya rad/s cinsinden vektör / aynı birimde tek sayı.
- **Köken:** Standart yöntem. Kod: `Vector3.magnitude`.
- **Sınırlılık:** İvme büyüklüğü yer çekimini (yaklaşık 9,81 m/s²) içerir; hareket analizinden önce çıkarılmalı.
  A ve G farklı birimlerde olduğu için normalize edilmeden toplanmaz.

## 2. Zaman senkronizasyonu (Faz 4)

- **Formül:** `v(t) = v0 + (v1 − v0) × (t − t0) / (t1 − t0)`
- **Amaç:** IMU değerlerini PPG karelerinin zamanlarına taşımak (doğrusal interpolasyon).
- **Girdi / çıktı:** Sıralı iki zaman serisi / `SynchronizedSample` listesi.
- **Parametre:** Doldurulabilecek en büyük boşluk.
- **Köken:** Standart yöntem; boşluk sınırı tasarım tercihi.
- **Sınırlılık:** Kamera ve sensör saatleri aynı tabanda değilse sonuç yanlış olur, önce doğrulanmalı.

## 3. Ön işleme ve bant geçiren filtre (Faz 4)

- **Adımlar:** Geçersiz örnekleri ayır → kararlılık süresini at → DC ve eğilimi çıkar → normalize et → filtrele.
- **Normalizasyon:** `z[n] = (x[n] − ortalama) / standart sapma`
- **Parametreler:** 0,7–4,0 Hz (42–240 BPM). Katsayılar gerçek örnekleme hızından hesaplanır.
- **Amaç:** Nabız bileşenini (AC) yavaş değişen ışık seviyesinden (DC) ve gürültüden ayırmak.
- **Köken:** Standart yöntem; sınır frekansları tasarım tercihi.
- **Sınırlılık:** Hareket de aynı bantta olabilir, bu durumda filtre onu ayıramaz. Kayıt sonrası analizde
  ileri-geri filtreleme faz kaymasını azaltır, ancak canlı önizlemede kullanılamaz.

## 4. Tepe tespiti, PPI ve BPM (Faz 4)

- **Formül:** `PPI[i] = t_tepe[i+1] − t_tepe[i]`, `BPM = 60000 / PPI_ms` (ortalama veya medyan PPI)
- **Alternatif:** `BPM = baskın frekans × 60`. İki sonucun uyumu kalite ölçütü olarak denenecek.
- **Parametreler:** En kısa tepe aralığı, dinamik genlik eşiği, tepe belirginliği, polarite.
- **Köken:** Standart yöntem; eşikler tasarım tercihi.
- **Sınırlılık:** 30 FPS'te kareler arası süre yaklaşık 33 ms'dir. Bu, ortalama BPM'i az, PRV'yi daha çok etkiler.

## 5. Sinyal kalite indeksi (Faz 5)

- **Formül:** `SQI = 100 × Σ(w_k × s_k)`, `s_k ∈ [0, 1]`, `Σw_k = 1`
- **Bileşenler:** Periyodiklik, tepe tutarlılığı, optik kalite, hareket kalitesi, veri bütünlüğü.
- **Parametreler:** 10 saniyelik pencere; düşük < 60, orta 60–79, yüksek ≥ 80 (`MeasurementConfig`).
- **Köken:** Tasarım tercihi.
- **Sınırlılık:** Ağırlıklar ve eşikler deneyseldir. SQI istatistiksel güven aralığı değildir.

## 6. Adaptif PPG–IMU füzyonu (Faz 5)

| Mod | İşlem |
| --- | --- |
| Düşük hareket | Yalnızca standart filtre |
| Orta hareket | Uygun hareket referansını seç, NLMS ile azaltmayı dene |
| Yüksek hareket | Pencereyi reddet |

İlk sürüm yalnızca hareketli pencereleri dışarıda bırakacak, NLMS sonra eklenecek.

```text
y[n]   = w[n]ᵀ x[n]
e[n]   = d[n] − y[n]
w[n+1] = w[n] + μ e[n] x[n] / (ε + ‖x[n]‖²)
```

- **Girdi / çıktı:** `d` ölçülen PPG, `x` IMU referans vektörü / `e` hareket etkisi azaltılmış PPG.
- **Parametreler:** Öğrenme adımı `μ`, küçük sabit `ε`, filtre uzunluğu.
- **Köken:** NLMS standart yöntemdir. Harekete göre referans seçme fikri Lee vd. (2022) çalışmasından
  **esinlenmedir**; makaledeki yöntemin birebir uygulaması değildir.
- **Sınırlılık:** PPG ile hareketin ilişkisi doğrusal olmayabilir ve filtre gerçek nabzı da bozabilir. Bu yüzden
  SQI düşerse füzyonsuz sinyale dönülür. IMU, parmağın basıncını ve bağımsız hareketini ölçemez.

## 7. PRV (Faz 6)

```text
RMSSD = sqrt( Σ (PPI[i+1] − PPI[i])² / (N − 1) )
SDNN  = sqrt( Σ (PPI[i] − ortalamaPPI)² / (N − 1) )
```

- **Girdi / çıktı:** `N` geçerli PPI (ms) / ms cinsinden değişkenlik.
- **Köken:** Standart yöntem.
- **Sınırlılık:** Yalnızca kesintisiz aralıklarda hesaplanır, boşluk üzerinden fark alınmaz. 60 saniyelik sonuç
  kısa sürelidir ve 5 dakikalık HRV ölçümüyle eşdeğer değildir.

## 8. Kişisel referans (Faz 6)

- **Formül:** `ΔBPM = BPM − BPM_ref`, `ΔRMSSD = RMSSD − RMSSD_ref`
- **Parametre:** En az 3 geçerli dinlenme ölçümü.
- **Köken:** Tasarım tercihi.
- **Sınırlılık:** Egzersiz, kafein, uyku ve hastalık da bu değerleri değiştirir. Sapma tek başına stres kanıtı değildir.
