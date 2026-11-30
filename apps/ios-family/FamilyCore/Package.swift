// swift-tools-version: 6.0
import PackageDescription

// Pure family-app logic: no Firebase, no UIKit, no SwiftUI. ImageIO (the photo encoder) is
// available on the Mac too, so everything here is tested with `swift test --disable-xctest`.
// The one resource is the portraits' style reference drawing, read through `Bundle.module`;
// Xcode copies the package's resource bundle into LetterFamily.app.
let package = Package(
    name: "FamilyCore",
    platforms: [.iOS(.v18), .macOS(.v15)],
    products: [
        .library(name: "FamilyCore", targets: ["FamilyCore"])
    ],
    targets: [
        .target(
            name: "FamilyCore",
            resources: [.copy("Resources/portrait_style_reference.jpg")]
        ),
        .testTarget(name: "FamilyCoreTests", dependencies: ["FamilyCore"])
    ]
)
