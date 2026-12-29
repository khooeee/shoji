import UIKit

/// Asks for a new name for a session.
enum RenameSessionAlert {
    static func make(for session: ShellSession) -> UIAlertController {
        let alert = UIAlertController(title: "Rename Session", message: nil, preferredStyle: .alert)
        let rename = UIAlertAction(title: "Rename", style: .default) { [weak alert] _ in
            session.name = name(in: alert)
        }
        alert.addTextField { [weak alert] field in
            field.text = session.name
            field.clearButtonMode = .always
            field.autocapitalizationType = .words
            field.addAction(
                UIAction { _ in rename.isEnabled = !name(in: alert).isEmpty },
                for: .editingChanged
            )
        }
        alert.addAction(UIAlertAction(title: "Cancel", style: .cancel))
        alert.addAction(rename)
        alert.preferredAction = rename
        return alert
    }

    private static func name(in alert: UIAlertController?) -> String {
        (alert?.textFields?.first?.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
    }
}
