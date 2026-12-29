import UIKit

@main
final class AppDelegate: UIResponder, UIApplicationDelegate {
    override func buildMenu(with builder: any UIMenuBuilder) {
        super.buildMenu(with: builder)
        if builder.system == .main { builder.insertSibling(.sessionCommands, afterMenu: .view) }
    }
}
