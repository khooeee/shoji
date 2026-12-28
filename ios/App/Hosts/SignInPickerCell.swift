import UIKit

/// A form row that switches between signing in with a password and with a key.
final class SignInPickerCell: UITableViewCell {
    private let picker = UISegmentedControl()

    var method: Host.SignIn { picker.selectedSegmentIndex == 0 ? .password : .key }

    init(method: Host.SignIn, onChange: @escaping () -> Void) {
        super.init(style: .default, reuseIdentifier: nil)
        selectionStyle = .none
        picker.insertSegment(withTitle: "Password", at: 0, animated: false)
        picker.insertSegment(withTitle: "Key", at: 1, animated: false)
        picker.selectedSegmentIndex = method == .password ? 0 : 1
        picker.addAction(UIAction { _ in onChange() }, for: .valueChanged)

        picker.translatesAutoresizingMaskIntoConstraints = false
        contentView.addSubview(picker)
        let margins = contentView.layoutMarginsGuide
        NSLayoutConstraint.activate([
            picker.leadingAnchor.constraint(equalTo: margins.leadingAnchor),
            picker.trailingAnchor.constraint(equalTo: margins.trailingAnchor),
            picker.topAnchor.constraint(equalTo: margins.topAnchor),
            picker.bottomAnchor.constraint(equalTo: margins.bottomAnchor),
        ])
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }
}
