import UIKit

/// The first screen's button for Shoji's web pages. App Review requires the privacy policy to be easy to find
/// in the app.
enum AboutButton {
    static func make() -> UIBarButtonItem {
        let button = UIBarButtonItem(
            image: UIImage(systemName: "info.circle"),
            menu: UIMenu(children: [
                link("Support", "questionmark.circle", to: "https://khooeee.github.io/shoji/"),
                link("Privacy Policy", "hand.raised", to: "https://khooeee.github.io/shoji/privacy/"),
            ])
        )
        button.accessibilityLabel = "About Shoji"
        return button
    }

    private static func link(_ title: String, _ symbol: String, to address: String) -> UIAction {
        UIAction(title: title, image: UIImage(systemName: symbol)) { _ in
            guard let url = URL(string: address) else { return }
            UIApplication.shared.open(url)
        }
    }
}
