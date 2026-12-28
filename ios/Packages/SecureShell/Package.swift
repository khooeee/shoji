// swift-tools-version: 6.2
import PackageDescription

let package = Package(
    name: "SecureShell",
    platforms: [.iOS(.v26), .macOS(.v26)],
    products: [.library(name: "SecureShell", targets: ["SecureShell"])],
    dependencies: [
        .package(url: "https://github.com/apple/swift-nio.git", exact: "2.106.1"),
        .package(url: "https://github.com/apple/swift-nio-ssh.git", exact: "0.15.5"),
        .package(url: "https://github.com/apple/swift-nio-transport-services.git", exact: "1.28.1"),
    ],
    targets: [
        .target(
            name: "SecureShell",
            dependencies: [
                .product(name: "NIOCore", package: "swift-nio"),
                .product(name: "NIOSSH", package: "swift-nio-ssh"),
                .product(name: "NIOTransportServices", package: "swift-nio-transport-services"),
            ],
            swiftSettings: [
                .enableUpcomingFeature("ExistentialAny"),
                .enableUpcomingFeature("NonisolatedNonsendingByDefault"),
                .treatAllWarnings(as: .error),
            ]
        )
    ],
    swiftLanguageModes: [.v6]
)
