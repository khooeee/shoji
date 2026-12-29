import UIKit

/// What a keyboard can do with sessions. The terminal on screen carries these out.
@objc protocol SessionCommands {
    func newSession(_ sender: Any?)
    func renameSession(_ sender: Any?)
    func showNextSession(_ sender: Any?)
    func showPreviousSession(_ sender: Any?)
}

extension UIMenu {
    /// The Session menu in the iPad's menu bar. It also makes the shortcuts work.
    static var sessionCommands: UIMenu {
        typealias Commands = any SessionCommands
        return UIMenu(title: "Session", children: [
            command("New Session", #selector(Commands.newSession), "n", [.control, .shift]),
            command("Rename Session…", #selector(Commands.renameSession), "r", [.control, .shift]),
            command("Next Session", #selector(Commands.showNextSession), "\t", .control),
            command("Previous Session", #selector(Commands.showPreviousSession), "\t", [.control, .shift]),
        ])
    }

    private static func command(
        _ title: String, _ action: Selector, _ key: String, _ modifiers: UIKeyModifierFlags
    ) -> UIKeyCommand {
        let command = UIKeyCommand(title: title, action: action, input: key, modifierFlags: modifiers)
        // Otherwise the terminal types them.
        command.wantsPriorityOverSystemBehavior = true
        return command
    }
}
