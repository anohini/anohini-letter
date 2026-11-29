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

Debug-only launch arguments (after `--` with `devicectl`), without Firebase ("Send" only
pretends; nothing is written anywhere):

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
Firestore. Once paired, a row of felt tabs sits at the top: "All" (the overview, one felt
letter card per home; only with two or more homes), one tab per home (its TODAY), then "+"
(add a home: pairing and its name). The shown tab is raised felt with the gold stitch; a
tap switches (no swipe between homes). The app opens on the tab chosen last (kept in
UserDefaults), else on "All" with two or more homes, else on the only home. A card on
"All" opens that home's tab.

Each home has its own felt sheet, from a long-press on its tab or the felt dots at the end
of the tab row (VoiceOver: "Home settings, Mom"): its name, Rename, the picture character
(make, change or remove it, with its consent step), and Remove this home (asks first;
forgets the home on this phone only). The "All notes" fold on TODAY keeps only the rest of
today's notes and the weekly digest.

## Sending a photo

"Send" (on a home's TODAY: that home; on "All": home chips, none chosen at first) opens the
sending screen, in steps: "Choose a photo" (one image) shows it on the felt paper with
"Change" and a cross; a few words (80 characters) and the sender's name; then "Send", the
only thing that uploads, enabled once a photo and a home are chosen. The photo is resized
right after it is picked (1280 px, JPEG, no metadata) and held in memory only until it is
sent, cleared, or the screen is left; it is never written to disk. After the send the form
starts over with a short confirmation ("Sent to Mom.", "Sent to 2 home frames."); a home
that was missed keeps the photo, with only that home chosen, to try again.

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
