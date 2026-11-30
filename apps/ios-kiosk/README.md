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
3. `scripts/sync-android-assets.sh` copies Ano's clips, the felt pictures, the fonts with
   their SIL OFL licence and the wall-frame quads from the Android kiosk into the
   git-ignored `LetterHome/Resources/Android/`.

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
| `-roomScript "<action>@<s>,..."` | Room and debug actions at times since launch (see `RoomOnlyScreen.swift`), e.g. `clock@15,caption@30,write@50,send@80` |
| `-letterOnCloud` | The daily letter takes the iOS 18 route (Gemini through `GenerativeModel`, IN_CLOUD) even where Apple's on-device model is available |
| `-uiOnly <scenario>` | The felt UI on fake data, no Firebase (`UIOnlyLaunch.swift`), e.g. `largePhoto`, `nightLargePhoto`; People: `people`, `addPerson`, `addFlow`, `person`, `personDrawing`, `personFailed`, `forgetPerson`, `nightPerson` |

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

## Daily letter

Every caption written (sent or not) is kept as a note in `Application Support/letter`
(excluded from backup, never uploaded). Once the room's night has lasted 10 minutes (from
19:00; else at 23:30) Ano writes one letter from the day's notes, text only, on the change
check's route (Apple's on-device model where available, else Gemini in the cloud, which
never gets a name); the notes are then deleted. It goes to `households/{id}/letters/{day}`
on the next morning (from 04:00) or at 09:00, and Ano posts it in the room for Nihi. Debug
builds: menu "Write the letter now" / "Send the letter now", a 1-minute settle and no 19:00
or next-morning rule. Log category `letter`.

## People

Menu "People" (shown once the household exists) lists the home's people, one list shared
with the family phones (`households/{h}/people/{personId}`, live from Firestore), each with
their portrait (`portraits/{personId}`, Ano's character of them, drawn in the cloud).
"Add a person" takes a name and one shot from the front camera, seen live (the simulator
shows a stand-in); taking it is the person's consent, as the line under the buttons says.
Vision finds exactly one face on the phone, the frame is cropped to their head and
shoulders (upright, no metadata, at most 768 px and 300,000 base64 characters) and stored as
`face`; the frame itself is dropped. The portrait is drawn from that photo with
`gemini-2.5-flash-image` through Firebase AI Logic (1:1, the photo then `characterPrompt()`,
the same words as Android's; never a name). A tap on a person opens their card: the photo
and the portrait side by side, "Forget <Name>" (asks first; deletes both documents) and
"Draw again" (the stored photo goes to the cloud once more). At most 4 people; names are 1
to 20 letters, unique ignoring case (the same name replaces that person's photo). At each
household start, everyone without a portrait gets one, one at a time. The iOS terminal
has no face naming, so the letter's scene has no `people`. Log category `people` (IDs only,
never names). Logic and tests: `KioskCore/People/`.

## Room screen details

- The route patch beside the date shows the last note's route, also after a restart
  (route and capture time only, in `UserDefaults`), until a new caption replaces it.
- The wall photo shown large zooms: two fingers 1x to 4x with the pan kept inside the
  photo's edges, a double tap toggles 2.5x around the tapped point. The felt × at the top
  right closes it (VoiceOver "Close the photo"); a single tap does not. The 30 s timeout
  waits while a finger is on it and restarts when the last one lifts.
- Debug builds: "Clock: now" / "Clock: 7:05" on the Debug page sets the felt clock to 7:05
  (running on, remembered across restarts); the letter's morning time (`upAt`) follows it,
  nothing else does.
