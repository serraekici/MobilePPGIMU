# iOS uygulaması

Bu klasörde yalnızca Swift giriş kodu var. **Xcode projesi (`.xcodeproj`) henüz yok** ve
buradaki kod derlenmedi; Windows üzerinde iOS uygulaması derlenemez.

macOS'a geçildiğinde (Faz 8):

1. Xcode'da `iosApp` adlı bir SwiftUI projesi oluşturulur ve `iOSApp.swift` eklenir.
2. Derleme adımlarına `./gradlew :shared:embedAndSignAppleFrameworkForXcode` eklenir.
3. `Info.plist` dosyasına kamera (`NSCameraUsageDescription`) ve gerekirse hareket
   (`NSMotionUsageDescription`) açıklamaları ile Compose'un istediği
   `CADisableMinimumFrameDurationOnPhone = YES` anahtarı yazılır.
4. AVFoundation ve Core Motion kodları `shared/src/iosMain` içinde geliştirilir.
