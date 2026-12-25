# Geliştirme kuralları

Bu dosya, repository üzerinde çalışan yapay zekâ araçları için kalıcı proje bağlamıdır.
Yeni bir oturumda önce bu dosyayı, sonra `docs/PROGRESS.md` dosyasını oku.

## Proje

Telefon kamerası ve flaşıyla temaslı PPG, ivmeölçer ve jiroskopla hareket verisi toplayıp bunları
cihaz üzerinde (çevrimdışı) analiz eden akademik bir prototip. **Tıbbi teşhis uygulaması değildir.**
Proje sahibi kodu ve algoritmaları öğrenmek de istiyor: açıklamaları Türkçe ve öğretici yaz.

## Çalışma biçimi

- Fazları sırayla geliştir (`docs/DEVELOPMENT_PLAN.md`). Proje sahibi 25 Aralık 2026'da kalan
  fazların ara onay beklenmeden bitirilmesini istedi; fiziksel cihaz testi en sonda. Test edilmeyeni öyle işaretle.
- Proje sahibi bu repository'ye commit ve push izni verdi (22 Aralık 2026). Geri dönmek kolay olsun diye küçük ve
  anlamlı commit'ler at. Her fazı kendi dalında geliştir (ör. `faz-1-altyapi`); `main` dalına onayla birleştir.
- Çalışan kodu gereksiz yere silme veya yeniden yapılandırma. Kritik mimari değişiklikten önce gerekçesini açıkla.
- Başarısız testi başarılı gösterme. Doğrulanmamış şeyi doğrulanmış gibi yazma.
- Her faz sonunda `docs/PROGRESS.md` dosyasını, algoritma değişince `docs/ALGORITHMS.md` dosyasını güncelle.

## Mimari

- `androidApp/`: ince Android kabuğu (Activity, manifest). `shared/`: ortak kod ve arayüz. `iosApp/`: Swift giriş kodu.
- Clean Architecture ve MVVM. `domain` hiçbir katmana, `presentation` ise `data` katmanına bağlı olamaz;
  bağımlılıkları `AppContainer` birleştirir.
- Platformdan bağımsız kod `commonMain` içinde durur. Kamera ve sensör erişimi `androidMain` / `iosMain` içinde,
  ortak bir arayüzün arkasında olur.
- Sinyal işleme `signal/` altında, UI ve platformdan bağımsız, test edilebilir sınıflarda yazılır.
- Kullanıcı metinleri `shared/src/commonMain/composeResources/values/strings.xml` içinde tutulur.
- Ölçüm parametreleri yalnızca `MeasurementConfig` içinde tanımlanır.

## Sinyal ve veri kuralları

- Senkronizasyonda monotonik zaman damgası (ns) kullan, takvim saatini kullanma. Zaman tabanlarının aynı olduğunu doğrula.
- Gerçek örnekleme hızını zaman damgalarından hesapla. Büyük boşlukları interpolasyonla doldurma.
- YUV görüntüde Y kanalı kırmızı kanal değildir; RGB'ye dönüştür.
- İvme (m/s²) ile açısal hızı (rad/s) normalize etmeden toplama.
- Hesaplanamayan değer `null` olur, asla 0 olmaz. Geçersiz sonucun nedeni (`InvalidReason`) bulunur.
- Düşük kalitede BPM veya PRV gösterme. PRV'yi HRV diye adlandırma.
- Füzyon sonrası kalite düşerse füzyonsuz sinyale geri dön.
- SQI, eşikler ve ağırlıklar deneyseldir; klinik güvenilirlik gibi sunma. Stres teşhisi verme.
- Sentetik veriyi açıkça işaretle ve insan ölçümü doğrulaması gibi gösterme.
- Erişilemeyen makalenin ayrıntısını uydurma. Her algoritmanın kökenini belirt: literatürden, esinlenme veya tasarım tercihi.

## Gizlilik ve güvenlik

- İnternet, konum, mikrofon veya kişi izni ekleme. Sunucu, Firebase veya ücretli API kullanma.
- Ham kamera görüntüsünü saklama. Kamera, flaş ve sensörleri iptal, hata ve arka plan dahil her durumda kapat.
- Gizli anahtar, kişisel bilgi veya gerçek ölçüm kaydını repository'ye ekleme.

## Komutlar (Windows PowerShell)

```powershell
.\gradlew.bat :androidApp:assembleDebug        # APK derle
.\gradlew.bat :shared:testAndroidHostTest      # birim testleri
.\gradlew.bat :androidApp:installDebug         # bağlı cihaza kur
.\gradlew.bat :androidApp:connectedDebugAndroidTest  # arayüz testleri; uygulamayı ve kayıtlarını siler
```

Sürümler `gradle/libs.versions.toml` içindedir ve birbirine bağlıdır; uyumluluğu kontrol etmeden yükseltme.
iOS uygulaması yalnızca macOS üzerinde derlenebilir.
