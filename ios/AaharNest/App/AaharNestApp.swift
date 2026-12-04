import SwiftUI

@main
struct AaharNestApp: App {
    @StateObject private var store = StoreViewModel()

    var body: some Scene {
        WindowGroup {
            Group {
                switch store.rootScreen {
                case .splash:
                    SplashView()
                case .auth:
                    AuthView(store: store)
                case .main:
                    MainTabView(store: store)
                }
            }
            .task {
                await store.startAppLifecycle()
            }
        }
    }
}
