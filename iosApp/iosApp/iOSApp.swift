import Shared
import SwiftUI

// macOS üzerinde henüz derlenmedi. Bkz. iosApp/README.md
@main
struct iOSApp: App {
    var body: some Scene {
        WindowGroup {
            ComposeView().ignoresSafeArea()
        }
    }
}

/// Kotlin'deki ortak Compose arayüzünü SwiftUI içine yerleştirir.
struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
