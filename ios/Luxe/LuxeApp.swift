import SwiftUI

/// Luxe for iPhone: the web app (web/, built into the app by `npm run ios`) in a web view, with the parts a browser page
/// cannot do well done here. What the page may ask for is listed in web/src/shell.ts.
@main
struct LuxeApp: App {
    var body: some Scene {
        WindowGroup { WebScreen().ignoresSafeArea().background(Color("Ground")) }
    }
}

private struct WebScreen: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> WebController { WebController() }
    func updateUIViewController(_ controller: WebController, context: Context) {}
}
