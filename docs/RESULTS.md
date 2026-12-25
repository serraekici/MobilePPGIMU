# Gerçek kayıtlarla sonuçlar

Uygulamanın analiz kodu, herkese açık **BUT PPG v2.0.0** veri setindeki gerçek insan kayıtlarıyla 25 Aralık 2026'da çalıştırıldı.
Kayıtlar başka araştırmacılara aittir (Xiaomi Mi 9 ve Huawei P20 Pro, 30 kare/sn). **Bu uygulamayla kendi telefonumuzda alınmış
bir ölçüm henüz yok.**

## Sonuç (parmak: 30 kişi, 1926 kayıt, her biri 10 saniye)

| Ölçüt | Değer | %95 güven aralığı |
| --- | --- | --- |
| Sinyal kalitesi: F1 | 0,62 | 0,48–0,71 |
| Kesinlik (precision) | 0,61 | 0,45–0,72 |
| Duyarlılık (recall) | 0,63 | 0,50–0,71 |
| Özgüllük | 0,81 | 0,75–0,86 |
| AUC | 0,79 | 0,72–0,83 |
| Kapsama: nabız gösterilen kayıt | %30,6 (590 kayıt) | %22–40 |
| Nabız hatası (MAE), gösterilen kayıtlar | 8,1 BPM | 5,4–12,7 |
| Nabız hatası (MAE), uzmanın da iyi dediği 375 kayıt | 2,4 BPM | 1,9–3,3 |
| Karşılaştırma: kalite elemesi olmadan MAE (1892 kayıt) | 16,3 BPM | 13,2–19,3 |
| Karşılaştırma: hepsine "iyi" diyen yöntemin F1 değeri | 0,49 | |

Kalite tablosu: TP 393, FP 252, FN 230, TN 1051. Gösterilen nabızların %66'sı referansa 5 BPM'den yakın; ortanca hata 2,3 BPM.

## Nasıl okunmalı?

- **F1:** Uygulamanın "iyi sinyal" dediği kayıtlar uzman etiketiyle karşılaştırıldı. 0,62 orta düzeydedir; hepsine "iyi" demekten
  iyidir, ama uygulamanın iyi dediği her 10 kayıttan yaklaşık 4'üne uzman kötü demiştir.
- **MAE:** Kalite elemesi hatayı 16,3'ten 8,1 BPM'e indirdi, bunun bedeli kayıtların %69'unda sonuç vermemek. 8,1 BPM tek
  başına söylenmemeli, kapsamayla birlikte verilmelidir. 2,4 BPM değeri yalnızca uzmanın da iyi dediği kayıtlar içindir ve
  uygulama bu bilgiye sahip değildir.
- **Eşikler bu veriyle ayarlanmadı.** SQI ≥ 60 sınırı sentetik sinyalle geliştirilen sürümden aynen alındı. Eşiği her kişi için
  diğer 29 kişiden seçmek de sonucu değiştirmedi (F1 0,62).

## Yöntem

- **Referans:** Nabız EKG'den, kalite etiketi (0/1) veri setinden gelir.
- **Gösterilen nabız:** SQI ≥ 60 ve atım aralıklarıyla spektrumun verdiği nabız %10 içinde uyuşuyor.
- **Güven aralığı:** Aynı kişinin kayıtları benzer olduğu için kayıtlar değil kişiler 1000 kez yeniden seçildi.
- **Düzeltme:** İlk çalıştırmada uyuşma kuralı unutulmuştu; o hâliyle 644 kayıtta MAE 8,8 BPM idi. F1 bundan etkilenmez.
- **Uygulamadan farkı:** Uygulama 60 saniye ölçer ve en az 30 saniye iyi sinyal ister. 10 saniyelik kayıtlarda bu kural
  denenemez, dolayısıyla tablo uygulamanın 60 saniyelik ölçümünün hatası değildir.

| Alt grup | Kayıt | F1 | Kapsama | MAE |
| --- | --- | --- | --- | --- |
| Parmak, hareket kodu 0 | 1354 | 0,65 | %33,5 | 6,8 |
| Parmak, diğer hareket kodları | 572 | 0,54 | %24,0 | 12,5 |
| Kulak (uygulamanın hedefi değil) | 1962 | 0,42 | – | – |

## Neyi göstermez?

- **Füzyonun (A–E) etkisini.** Veri setindeki ivme telefondan değil ayrı bir kayıt cihazından gelir, jiroskop yoktur.
  A–E karşılaştırması [deney protokolündeki](EXPERIMENT_PROTOCOL.md) kendi kayıtlarımızı bekliyor.
- PRV doğruluğunu, stresi veya klinik kullanıma uygunluğu.

## Tekrarlama

Veri repository'de bulunmaz. [PhysioNet](https://physionet.org/content/butppg/2.0.0/) sayfasından indirilip açılır:

```powershell
$env:BUTPPG_DIR = "<veri klasörü>"
.\gradlew.bat :shared:testAndroidHostTest --tests "*ButPpgEvaluation*" --rerun
```

Özet `shared/build/butppg/ozet.txt`, kayıt bazında sonuçlar `kayitlar.csv` dosyasına yazılır.
Kod: `shared/src/androidHostTest/.../evaluation/ButPpgEvaluation.kt`

**Kaynak:** Nemcova, A. vd. (2024). *Brno University of Technology Smartphone PPG Database (BUT PPG)* (version 2.0.0). PhysioNet.
[10.13026/tn53-8153](https://doi.org/10.13026/tn53-8153). Lisans: CC BY 4.0.