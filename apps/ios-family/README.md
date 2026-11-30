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
pretends; pairing does nothing; nothing is written anywhere):

| Argument | Shows |
| --- | --- |
| `-demoHomes` | Home with Mom and Dad, both with today's letter and Ano's picture |
| `-demoOneHome` | Home with Mom alone |
| `-demoStates` | Every card state: Dad's notice on top with his letter's first lines, Mom's picture, Grandma not up yet |
| `-demoWaiting` | Early: Mom not up yet, Dad's picture |
| `-demoPairing` | The first run's pairing screen, filled in |
| `-demoScreen <name>` | With one of the above, opens `detail` (the first home's day), `photos` (every photo sent to the first home; taking photos off only drops them from memory), `sheet` (its settings), `call` (Call without a number: the second home's settings at the number field), `send` (a photo and words ready), `addPerson` (its settings with Add a person over them), `person` (its settings with Teruko's card over them), or `add` (pairing another home) |

On a detail without any letter yet, a long-press on the envelope shows a sample letter
(debug builds only, never written anywhere), as on Android.

## Home and a home's day

The phone's one anonymous uid joins each home terminal with its pairing code; the homes
and the name typed for each ("Mom") are kept in the keychain with the uid, never in
Firestore. The app opens on Home (owner, 2026-11-29, "UI/UX is what wins"): today's date,
"+" (add a home), and one compact felt card per home, two to a screen: today's letter as
Ano's picture (with its small ON CLOUD patch), or its first lines on paper when there is no
picture, or an envelope and "Ano's letter comes when Mom is up." before it arrives; under
it the name patch, the sun tag with her wake-up time and the letter's route patch. A card
is stitched gold when the letter was written on the home terminal, silver in the cloud. A
notice lies on top of its card as a red strip with "Call Dad", and that card comes first;
otherwise the family's order. "Today's letter" is the newest letter sent (or with her
morning) today.

A card opens the home's day: back, the name patch, the sun tag and "..." (settings); the
letter on paper with its postmark, Ano's picture (tap: large), "Ano" and the route patch;
earlier days with "< Nov 27" (or a swipe) and page dots; "Call Mom"; today's three newest
moments with "N more notes" for the rest; the photo on her frame now (tap: large, with
"Take it off the frame") and "12 >", every photo sent to her; and the weekly digest.

Each home's settings (a felt sheet from "..."): the name patch and Rename, "People at Mom's
home" (see People and portraits), "Mom's number for Call", and "Remove this home from this
phone" (asks first; forgets the home and its number on this phone only).

## People and portraits

A home's people are one list shared by its terminal and every family phone
(`households/{id}/people/{personId}`: the name, the face photo given with the person's OK,
who added them; at most four, names unique whatever their case). Each has a portrait, Ano's
illustrated character of them, drawn in the cloud from that photo
(`households/{id}/portraits/{personId}`, the same ID, 1:1).

In a home's settings, "People at Mom's home" lists them (the round portrait, or the photo
until there is one; "Added on the home terminal", "Added by you" or "Added by family"), with
the gold "+ Add a person" (hidden at four) and "Up to 4 people.". Add a person (a sheet over
the settings): the name, "Take a photo" (the camera) or "Choose a photo" (the system picker),
the consent line, and "Send and draw Ken". The photo is turned upright, stripped of its
metadata and resized to 768 px right away, held in memory only, and sent only with that
button; the person is written first, then their portrait is drawn. The person card follows
(also from a tap on a person): the photo and Ano's picture side by side, "Remove Ken" (red,
asks first; removes the person and the portrait in one batch) and "Draw again" (the stored
photo goes to the cloud once more), and "Done". No route patch on this card.

Each day's picture shows the people its letter's scene names (`scene.people`, 0 to 3), drawn
from their portraits, sent as images in the scene's order (anyone without a portrait is
left out); a scene naming nobody is drawn without people. Names never go to the image model.

## Call

A home's phone number is typed when pairing (optional, under the name) or in its settings,
and kept in the keychain on this phone only (`KeychainStorage.phones`, one key per home),
never in Firestore. "Call Mom" opens the phone's own call prompt (`tel:`); without a number
it opens her settings with the number field focused.

## Adding a home

The first run and "+" go through pairing (the six code boxes, "Who lives there?" with Mom /
Dad / Grandma / Grandpa, the phone number, "Pair with Mom's home"), then Home.

## Sending a photo

"Send" (the gold button on Home) opens the sending screen: the homes as felt tiles in two
columns (with one home it is chosen already; with two or more none is), "Choose a photo"
(one image) shows it in a felt frame with "Change" and a cross; then a few words (80
characters, only with a photo) and the sender's name; the line saying whose frame it goes
up on; and the gold "Send to Mom" / "Send to Mom and Dad" / "Send to 3 homes", the only
thing that uploads, enabled once a photo and a home are chosen. The photo is resized right
after it is picked (1280 px, JPEG, no metadata) and held in memory only until it is sent,
cleared, or the screen is left; it is never written to disk. After the send, Home shows a
short confirmation ("Sent to Mom.", "Sent to 2 home frames."); a home that was missed keeps
the photo here, with only that home chosen, to try again.

## Photos sent to a home

"12 >" beside the photo on her frame now opens every photo sent to that home
(`households/{id}/photos`, all of them, newest first, live; the newest is the one on the
frame, as on the kiosk and the detail): back, the name patch, the count and "Choose"; the
photos three to a row in thin indigo felt frames (decoded small off the main thread, kept in
a bounded cache by home and photo), the newest with a gold "On the frame" tag. A tap shows a
photo large (its words, who sent it and when, "Take it off the frame"); a long-press, or
"Choose", starts choosing: check circles, "3 chosen" with "Choose all" / "Choose none", and
the red felt "Take 3 photos off Mom's frame" with "They are deleted for everyone in the
family." It asks first, then deletes them in batched writes (at most 500 per batch; any
family member may delete a photo). Afterwards choosing ends; photos that could not be taken
off stay chosen with "2 of 3 taken off. Try again for the rest.", and a write left to the
offline queue says they will be taken off when the connection is back. Without photos: "No
photos on Mom's frame yet." and "Send", which opens Send with that home chosen.

The photo listener reads every photo of the home (each carries its JPEG bytes, up to 700 KB;
there is no Cloud Storage on the Spark plan), from the moment a detail opens.

## App Check

Debug builds use the App Check debug provider. The token in use is printed once per
launch as `AppCheckDebugToken: <token>`; register it in the Firebase console under
App Check > Apps > Manage debug tokens for the iOS family app. The token is kept in the
keychain, so a reinstall reuses it. To force a token, set `FIRAAppCheckDebugToken` in the
launch environment. Release builds use App Attest (DeviceCheck where unsupported).

## Ano's pictures and the weekly digest

Built against the hooks in `LetterFamily/Hooks/FamilyHooks.swift` (`HomeExtrasSlot`, which
gives each home's `PictureSource` (its pictures and its people) and `DigestSource`, and
`HomesLifecycle`), wired in
`FamilyHooks+Live.swift`; the screens draw them in their own felt. The debug demo plugs in
`DemoExtras` with drawings from the approved mockups.
