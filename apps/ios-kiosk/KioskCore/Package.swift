// swift-tools-version: 6.0
import PackageDescription

// Pure kiosk logic: no Firebase, no UIKit. Tested on the Mac with `swift test`.
let package = Package(
    name: "KioskCore",
    platforms: [.iOS(.v18), .macOS(.v14)],
    products: [
        .library(name: "KioskCore", targets: ["KioskCore"])
    ],
    targets: [
        .target(name: "KioskCore"),
        .testTarget(name: "KioskCoreTests", dependencies: ["KioskCore"])
    ]
)
