import UIKit

extension UIListContentConfiguration {
    /// A tinted action row with an optional SF Symbol.
    static func action(title: String, symbol: String?) -> UIListContentConfiguration {
        var content = cell()
        content.text = title
        content.textProperties.color = .tintColor
        content.image = symbol.flatMap(UIImage.init(systemName:))
        return content
    }
}
