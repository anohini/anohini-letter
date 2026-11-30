// swift-tools-version: 6.0
import PackageDescription

// Pure kiosk logic: no Firebase, no UIKit. Tested on the Mac with `swift test`.
// The one resource is the portraits' style reference drawing, read through `Bundle.module`;
// Xcode copies the package's resource bundle into LetterHome.app.
let package = Package(
    name: "KioskCore",
    platforms: [.iOS(.v18), .macOS(.v14)],
    products: [
        .library(name: "KioskCore", targets: ["KioskCore"])
    ],
    targets: [
        .target(
            name: "KioskCore",
            resources: [.copy("Resources/portrait_style_reference.jpg")]
        ),
        .testTarget(name: "KioskCoreTests", dependencies: ["KioskCore"])
    ]
)
