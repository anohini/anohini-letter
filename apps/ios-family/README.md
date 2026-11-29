# Letter for iOS (family app)

The iOS counterpart of the Android family app (`apps/family`): SwiftUI, Firebase (Auth,
Firestore, App Check, AI Logic), the same Firestore paths, fields and rules, so it pairs
with either kiosk. Cut from the kiosk room's felt (Zen Maru Gothic, felt textures, route
patches), no headings, few words.

| Path | What |
| --- | --- |
| `LetterFamily.xcodeproj` | App target `LetterFamily` (bundle id `com.anohini.letter.family`, display name "Letter"), synchronized folders |
| `LetterFamily/` | App sources: Firebase adapters, the model, the felt UI, hook points for Ano's pictures and the digest |
| `FamilyCore/` | Pure logic ported from Android (and the multi-home logic), with Swift Testing tests |
| `Config/Family.xcconfig` | Shared target settings; includes the git-ignored `Local.xcconfig` |
| `scripts/sync-android-assets.sh` | Copies the felt face, textures and route patches from `shared/designsystem` |

Requirements: Xcode 27.2 (Swift 6.4), deployment target iOS 18.0, iPhone only, portrait.
firebase-ios-sdk is pinned to exactly 13.2.0 (module `FirebaseAILogic`).

## Local setup

1. `GoogleService-Info.plist` (Firebase console, iOS app `com.anohini.letter.family`) goes
   in this folder: `apps/ios-family/GoogleService-Info.plist`. It is git-ignored.
2. `scripts/sync-android-assets.sh` (after a fresh checkout and whenever the Android felt
   material changes): fills the git-ignored `LetterFamily/Resources/Android/`.
3. For device builds: `cp Local.xcconfig.example Local.xcconfig` and set
   `DEVELOPMENT_TEAM`. Simulator builds work without it.

## Test the pure logic

```
cd FamilyCore && swift test --disable-xctest
```

## Build and run

Simulator:

```
xcodebuild build -project LetterFamily.xcodeproj -scheme LetterFamily -configuration Debug \
  -destination 'platform=iOS Simulator,name=iPhone 18 Pro,OS=27.2' -derivedDataPath DerivedData
xcrun simctl install booted DerivedData/Build/Products/Debug-iphonesimulator/LetterFamily.app
xcrun simctl launch --console-pty booted com.anohini.letter.family
```

Device:

```
xcodebuild build -project LetterFamily.xcodeproj -scheme LetterFamily -configuration Debug \
  -destination 'generic/platform=iOS' -derivedDataPath DerivedData -allowProvisioningUpdates
xcrun devicectl device install app --device <UDID> DerivedData/Build/Products/Debug-iphoneos/LetterFamily.app
xcrun devicectl device process launch --device <UDID> --console --terminate-existing com.anohini.letter.family
```

Debug-only launch arguments (after `--` with `devicectl`), without Firebase:

| Argument | Shows |
| --- | --- |
| `-demoHomes` | Two made-up homes: the overview |
| `-demoOneHome` | One made-up home's TODAY |
| `-demoPairing` | The first pairing screen |

A long-press on "Ano's first letter comes tomorrow morning." shows a sample letter (debug
builds only, never written anywhere), as on Android.

## Several homes

The phone's one anonymous uid joins each home terminal with its pairing code; the homes
and the label typed for each ("Mom") are kept in the keychain with the uid, never in
Firestore. One home opens on its TODAY; two or more open on the overview (one felt letter
card per home), and a card opens that home's TODAY. "Send" on a home's TODAY sends to that
home; on the overview it offers home chips (none chosen at first). "Add a home" ends the
overview (or sits in the fold while there is one home); Rename and Remove are in each
home's fold. Removing forgets the home on this phone only.

## App Check

Debug builds use the App Check debug provider. The token in use is printed once per
launch as `AppCheckDebugToken: <token>`; register it in the Firebase console under
App Check > Apps > Manage debug tokens for the iOS family app. The token is kept in the
keychain, so a reinstall reuses it. To force a token, set `FIRAAppCheckDebugToken` in the
launch environment. Release builds use App Attest (DeviceCheck where unsupported).

## Ano's pictures and the weekly digest

Built in parallel against the hooks in `LetterFamily/Hooks/FamilyHooks.swift`
(`LetterPictureSlot`, `FoldCardsSlot`, `HomesLifecycle`), wired in
`FamilyHooks+Live.swift`.
