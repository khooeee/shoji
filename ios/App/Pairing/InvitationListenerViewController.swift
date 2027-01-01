import UIKit

/// Listens through the microphone until it hears the pairing sound of a waiting machine.
final class InvitationListenerViewController: UIViewController {
    private let onHear: (ScannedInvitation) -> Void
    private let listener = SoundListener()
    private let levelBar = UIProgressView(progressViewStyle: .bar)
    private var isDone = false

    init(onHear: @escaping (ScannedInvitation) -> Void) {
        self.onHear = onHear
        super.init(nibName: nil, bundle: nil)
        title = "Pair by Sound"
        navigationItem.subtitle = "Press Space in npm start"
    }

    @available(*, unavailable)
    required init?(coder: NSCoder) { fatalError("Not used") }

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = .systemGroupedBackground

        let icon = UIImageView(
            image: UIImage(
                systemName: "waveform",
                withConfiguration: UIImage.SymbolConfiguration(pointSize: 44, weight: .regular)
            )
        )
        icon.tintColor = .tintColor

        let heading = UILabel()
        heading.text = "Listening for pairing sound"
        heading.font = .preferredFont(forTextStyle: .headline)
        heading.adjustsFontForContentSizeCategory = true
        heading.textAlignment = .center
        heading.numberOfLines = 0

        levelBar.progress = 0
        levelBar.trackTintColor = .systemFill
        levelBar.layer.cornerRadius = 2
        levelBar.clipsToBounds = true

        let cardStack = UIStackView(arrangedSubviews: [icon, heading, levelBar])
        cardStack.axis = .vertical
        cardStack.alignment = .center
        cardStack.spacing = 16
        cardStack.translatesAutoresizingMaskIntoConstraints = false

        let card = UIView()
        card.backgroundColor = .secondarySystemGroupedBackground
        card.layer.cornerRadius = 16
        card.translatesAutoresizingMaskIntoConstraints = false
        card.addSubview(cardStack)

        let help = UILabel()
        help.text = "On your Linux machine, run npm start in shoji/pair, then press Space to play the pairing sound."
        help.font = .preferredFont(forTextStyle: .footnote)
        help.adjustsFontForContentSizeCategory = true
        help.textColor = .secondaryLabel
        help.numberOfLines = 0
        help.translatesAutoresizingMaskIntoConstraints = false

        view.addSubview(card)
        view.addSubview(help)

        let margins = view.layoutMarginsGuide
        NSLayoutConstraint.activate([
            card.topAnchor.constraint(equalTo: view.safeAreaLayoutGuide.topAnchor, constant: 24),
            card.leadingAnchor.constraint(equalTo: margins.leadingAnchor),
            card.trailingAnchor.constraint(equalTo: margins.trailingAnchor),

            cardStack.topAnchor.constraint(equalTo: card.topAnchor, constant: 32),
            cardStack.bottomAnchor.constraint(equalTo: card.bottomAnchor, constant: -32),
            cardStack.leadingAnchor.constraint(equalTo: card.leadingAnchor, constant: 24),
            cardStack.trailingAnchor.constraint(equalTo: card.trailingAnchor, constant: -24),
            levelBar.widthAnchor.constraint(equalTo: cardStack.widthAnchor),
            levelBar.heightAnchor.constraint(equalToConstant: 4),

            help.topAnchor.constraint(equalTo: card.bottomAnchor, constant: 10),
            help.leadingAnchor.constraint(equalTo: card.leadingAnchor, constant: 16),
            help.trailingAnchor.constraint(equalTo: card.trailingAnchor, constant: -16),
        ])
    }

    override func viewDidAppear(_ animated: Bool) {
        super.viewDidAppear(animated)
        guard !isDone else { return }
        do {
            try listener.start(
                onLevel: { [weak self] level in
                    self?.levelBar.setProgress(level, animated: true)
                },
                onHeard: { [weak self] invitation in
                    guard let self, !self.isDone else { return }
                    self.isDone = true
                    self.listener.stop()
                    UINotificationFeedbackGenerator().notificationOccurred(.success)
                    self.onHear(invitation)
                }
            )
        } catch {
            show(error, title: "Couldn’t Use the Microphone")
        }
    }

    override func viewWillDisappear(_ animated: Bool) {
        super.viewWillDisappear(animated)
        listener.stop()
    }
}
