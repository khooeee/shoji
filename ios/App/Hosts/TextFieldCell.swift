import UIKit

/// A form row with a label and a text field.
final class TextFieldCell: UITableViewCell {
    let field = UITextField()

    init(label text: String, placeholder: String, value: String = "", onChange: @escaping () -> Void) {
        super.init(style: .default, reuseIdentifier: nil)
        selectionStyle = .none

        let label = UILabel()
        label.text = text
        label.font = .preferredFont(forTextStyle: .body)
        label.adjustsFontForContentSizeCategory = true
        label.setContentHuggingPriority(.required, for: .horizontal)
        label.setContentCompressionResistancePriority(.required, for: .horizontal)

        field.placeholder = placeholder
        field.text = value
        field.accessibilityLabel = text
        field.font = .preferredFont(forTextStyle: .body)
        field.adjustsFontForContentSizeCategory = true
        field.textAlignment = .right
        field.clearButtonMode = .whileEditing
        field.autocapitalizationType = .none
        field.autocorrectionType = .no
        field.smartDashesType = .no
        field.smartQuotesType = .no
        field.addAction(UIAction { _ in onChange() }, for: .editingChanged)

        let stack = UIStackView(arrangedSubviews: [label, field])
        stack.spacing = 16
        stack.translatesAutoresizingMaskIntoConstraints = false
        contentView.addSubview(stack)
        let margins = contentView.layoutMarginsGuide
        NSLayoutConstraint.activate([
            stack.leadingAnchor.constraint(equalTo: margins.leadingAnchor),
            stack.trailingAnchor.constraint(equalTo: margins.trailingAnchor),
            stack.topAnchor.constraint(equalTo: margins.topAnchor),
            stack.bottomAnchor.constraint(equalTo: margins.bottomAnchor),
            stack.heightAnchor.constraint(greaterThanOrEqualToConstant: 28),
        ])
    }

    /// Adds a button at the end of the row with a menu of ready-made texts for the field.
    func suggest(_ texts: [String], label: String) {
        var look = UIButton.Configuration.plain()
        look.image = UIImage(systemName: "chevron.down")
        look.preferredSymbolConfigurationForImage = UIImage.SymbolConfiguration(textStyle: .footnote, scale: .medium)
        look.contentInsets = .zero
        let button = UIButton(configuration: look)
        button.frame = CGRect(x: 0, y: 0, width: 32, height: 44)
        button.contentHorizontalAlignment = .trailing
        button.accessibilityLabel = label
        button.showsMenuAsPrimaryAction = true
        button.menu = UIMenu(children: texts.map { text in
            UIAction(title: text) { [field] _ in
                field.text = text
                field.sendActions(for: .editingChanged)
            }
        })
        accessoryView = button

        // The button leaves less room for the text on an iPhone.
        field.adjustsFontSizeToFitWidth = true
        field.minimumFontSize = 12
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }
}
