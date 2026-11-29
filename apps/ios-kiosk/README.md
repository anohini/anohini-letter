# LetterHome for iOS (kiosk)

The iOS counterpart of the Android kiosk (`apps/kiosk`): SwiftUI, Firebase (Auth,
Firestore, App Check, AI Logic), same Firestore schema and rules, so the Android
family app pairs with it. Plan: `docs/ios-port-plan.md`.

| Path | What |
| --- | --- |
| `LetterHome.xcodeproj` | App target `LetterHome` (bundle id `com.anohini.letter.kiosk`), synchronized folders |
| `LetterHome/` | App sources (Firebase adapters, camera, captions, temporary screen) |
| `KioskCore/` | Pure logic ported from Android, with Swift Testing tests |
| `Config/Kiosk.xcconfig` | Shared target settings; includes the git-ignored `Local.xcconfig` |

Requirements: Xcode 27.2 (Swift 6.4), deployment target iOS 18.0.
firebase-ios-sdk is pinned to exactly 13.2.0 (module `FirebaseAILogic`).

## Local setup

1. `GoogleService-Info.plist` (Firebase console, iOS app `com.anohini.letter.kiosk`)
   goes in this folder: `apps/ios-kiosk/GoogleService-Info.plist`. It is git-ignored;
   never commit it.
2. For device builds: `cp Local.xcconfig.example Local.xcconfig` and set
   `DEVELOPMENT_TEAM` (the OU of your "Apple Development" certificate:
   `security find-identity -v -p codesigning`). Simulator builds work without it.

## Test the pure logic

```
cd KioskCore && swift test
```

## Build and run

Simulator (Debug uses a bundled sample frame instead of the camera):

```
xcodebuild build -project LetterHome.xcodeproj -scheme LetterHome -configuration Debug \
  -destination 'platform=iOS Simulator,name=iPhone 18 Pro,OS=27.2' -derivedDataPath DerivedData
xcrun simctl boot 'iPhone 18 Pro'
xcrun simctl install booted DerivedData/Build/Products/Debug-iphonesimulator/LetterHome.app
xcrun simctl launch --console-pty booted com.anohini.letter.kiosk -captionOnLaunch
```

Device:

```
xcodebuild build -project LetterHome.xcodeproj -scheme LetterHome -configuration Debug \
  -destination 'generic/platform=iOS' -derivedDataPath DerivedData -allowProvisioningUpdates
xcrun devicectl list devices
xcrun devicectl device install app --device <UDID> DerivedData/Build/Products/Debug-iphoneos/LetterHome.app
xcrun devicectl device process launch --device <UDID> --console --terminate-existing \
  com.anohini.letter.kiosk -- -captionOnLaunch
```

`devicectl` needs `--` before the app's own arguments. Debug-only launch arguments:

| Argument | Effect |
| --- | --- |
| `-captionOnLaunch` | Captions one frame as soon as the camera runs |
| `-sceneCheck` | Uses the Vision change check even where Apple's on-device model is available |
| `-probeOnDevice` | Logs one text-only and one image prompt to Apple's on-device model |
| `-probeScene` | Logs Vision feature print distances for the frame and altered copies |

The room-light calibration line is logged every 30 s (category `roomlight`), and every
Vision change check logs its distance, people count and postures (category `caption`).

## App Check

Debug builds use the App Check debug provider. The token in use is printed once per
launch as `AppCheckDebugToken: <token>`; register it in the Firebase console under
App Check > Apps > Manage debug tokens for the iOS app. The token is kept in the
keychain, so a reinstall reuses it. To force a token, set `FIRAAppCheckDebugToken`
in the launch environment (Xcode scheme, or `DEVICECTL_CHILD_FIRAAppCheckDebugToken`
for `devicectl`). Release builds use App Attest (DeviceCheck where unsupported), which
needs the paid developer program.

## Caption route

- iOS 27+ with Apple's on-device model available and able to see images: the frame
  goes to `SystemLanguageModel.default` as an image attachment (route ON_DEVICE).
- Otherwise on iOS 27+: Gemini (`gemini-2.5-flash`) through Foundation Models with
  Firebase AI Logic's `GeminiLanguageModel` (IN_CLOUD).
- iOS 18 to 26: Gemini through Firebase AI Logic's `GenerativeModel` (IN_CLOUD).

A failing on-device call falls through to the cloud and the on-device model is skipped
for 30 minutes. The frame exists only in memory for the call and is never stored.
