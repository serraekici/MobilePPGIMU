// Gradle'ın giriş noktası: eklentilerin ve kütüphanelerin nereden indirileceğini
// ve projenin hangi modüllerden oluştuğunu tanımlar.
rootProject.name = "MobilePPGIMU"

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

include(":shared")
include(":androidApp")
