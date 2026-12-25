# iOS uygulaması

**Durum:** Kamera (AVFoundation), hareket sensörleri (Core Motion), izin ve dosya paylaşma kodları
`shared/src/iosMain` içinde yazıldı ve Kotlin tarafı Windows'ta derlendi. Uygulamanın kendisi, Swift kodu ve
`project.yml` **macOS'ta henüz derlenmedi, iPhone'da hiç çalıştırılmadı.**

macOS'ta derlemek için:

1. Xcode, JDK 17+ ve [XcodeGen](https://github.com/yonaskolb/XcodeGen) kurulur (`brew install xcodegen`).
2. Bu klasörde `xcodegen generate` çalıştırılır; `iosApp.xcodeproj` oluşur.
3. Proje Xcode'da açılır, imzalama için bir geliştirici hesabı seçilir ve iPhone'a kurulur.
   Simülatörde kamera ve flaş yoktur.

İlk denemede kontrol edilecekler: kamera karelerinin gelmesi, flaşın açılıp her durumda kapanması, renk aralığı,
zaman damgalarının Core Motion ile eşlenmesi ve CSV paylaşımı.