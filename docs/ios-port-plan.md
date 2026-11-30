# iOS kiosk (LetterHome for iOS): port plan

Owner decisions (2026-11-28/29): an iOS kiosk with full feature parity with the
Android kiosk (`apps/kiosk`), done before the remaining hackathon work; native
SwiftUI in `apps/ios-kiosk/` (`LetterHome.xcodeproj`, local package `KioskCore`);
same Firebase project, Firestore schema and rules, so the Android family app pairs
with the iOS kiosk. Face naming is off on iOS (no on-device face matching); People and
portraits are on, as on Android (owner, 2026-11-30).

## Toolchain
- Xcode 27.2, Swift 6.4.2, iOS 27.2 simulators (also 17.2, 18.x, 26.x).
- Test phone: iPhone 12 Pro (iPhone13,3), iOS 18.7.3, no Apple Intelligence: every
  caption goes to the cloud there. Deployment target iOS 18.0.
- firebase-ios-sdk pinned exactly to **13.2.0** (module `FirebaseAILogic`).
  13.0.0 removed the interim `HybridModel`/`GenerativeModelSession`/
  `SystemLanguageModel` types; the integration is now `GeminiLanguageModel`
  (`ai.geminiLanguageModel(name:)`) used with Apple's native Foundation Models
  framework (iOS 27). 13.2.0 added image input to `GeminiLanguageModel`
  (attachments from `CGImage`, `CIImage`, `CVPixelBuffer` or a file URL).
- Apple's Foundation Models framework on iOS 27 accepts image attachments for the
  on-device model (check the capability on the device; some reports say image
  input needs newer hardware).

## Caption route (owner: pass the image to the on-device model)
- iOS 27+ and Apple's on-device model available with image input:
  `LanguageModelSession(model: SystemLanguageModel.default)` with the frame as an
  image attachment and the Android `CAPTION_PROMPT` rules -> route ON_DEVICE.
- Otherwise on iOS 27+: `LanguageModelSession(model: ai.geminiLanguageModel(name:
  "gemini-2.5-flash"))` with the same image attachment -> route IN_CLOUD.
- iOS 18-26: `ai.generativeModel(modelName: "gemini-2.5-flash")` with the image
  -> route IN_CLOUD.
- A new session per call. Keep Android's plain-text NEW/SAME change check
  (`pipeline/ChangeCheck.kt`), run the same way when the on-device model is
  available.
- The frame is never stored; it is dropped after the call.

## Change check without on-device AI (owner, 2026-11-29)
Where Apple's on-device model is not available (the iPhone 12 Pro, iOS 18-26,
iOS 27 devices without Apple Intelligence), the NEW/SAME check runs on the phone
with Apple's Vision framework instead of a cloud call, so frames go to the cloud
only when the scene really changed:
- `VNGenerateImageFeaturePrintRequest`: the distance between this frame's feature
  print and the one from the last sent caption.
- `VNDetectHumanRectanglesRequest` / `VNDetectHumanBodyPoseRequest`: the number of
  people and a coarse posture (sitting, standing, lying) compared with the last
  sent caption.
- NEW when the distance passes a threshold or the people count or posture changed;
  otherwise SAME. Only the feature print and the counts of the last sent caption
  are kept, in memory; never the picture.
- Thresholds are calibrated on the phone from logged distances (debug line and
  `os.Logger`), as the room light was on the Pixel.
- The send policy around it (10 min minimum, hourly heartbeat) stays as on
  Android.

## Daily letter and the Nov 29 Android parity (owner, 2026-11-29, for the demo video)
- Daily letter: `KioskCore/Letter/` ports Android's `letter/*` word for word (prompts,
  cleanup, scene, file formats; tests mirrored), plus `Room/DailyLetterPost.swift` and
  `RoomNight.inSequence`. Same rules and Firestore document; text only, on the change
  check's route: Apple's on-device model where available (ON_DEVICE), else Gemini 2.5
  Flash through Firebase AI Logic (IN_CLOUD). No face naming on iOS, so no names exist to
  reach the cloud. Debug: "Write the letter now" / "Send the letter now", 1 min settle, no
  19:00 or next-morning rule.
- Route patch after a restart (Android 5b3aff5): route and capture time in UserDefaults.
- Large wall photo (Android e325295): `PhotoZoom` (pure, tests mirrored), UIKit pinch, pan
  and double tap in `ZoomablePhoto`, felt × `FeltCloseButton`, timeout held while touched.
- Debug clock (Android 398539b): `Clock/DebugClock*` (pure, tests mirrored); felt clock via
  the `roomClock` environment value; the letter's `upAt` follows it.

## Inventory (Android paths under apps/kiosk/src/main/java/com/anohini/letter/kiosk/)
P = pure Kotlin, port 1:1 into `KioskCore` with Swift Testing tests; B = platform.
- Household & pairing: household/HouseholdSession, HouseholdState, HouseholdPorts,
  PairingCode, PairingCodeIssuer, FirestorePaths (P); FirebaseKioskAuth,
  Firestore*Repository/Uploader/NoticeWriter/PhotoSource, CaptionDocument,
  NoticeDocument, PrefsHouseholdIdStore (B).
- Camera & motion: motion/LumaFrame, MotionDetector, MotionActivity, FrameRequests;
  pipeline/CaptureGate, InferenceThrottle (P); motion/KioskCamera, MotionAnalyzer
  (B: AVCaptureSession).
- Captions: caption/CaptionPrompt, CaptionText; pipeline/TieredGeneration,
  TierCooldown, ChangeCheck, SendPolicy, BackgroundFailure (P); caption/HybridModel,
  FirebaseCaptionEngine, FrameScaling, CaptionSourceMapping (B).
- Notices: notice/LateWakeUpRule, LateWakeUpMonitor (P). Digest: written by the
  family app.
- Photos & wall frame: photos/*; room/frame/*; composite/Homography, PhotoQuadTable,
  PhotoPlacement, PhotoCrop, PhotoMat, QuadInFrame, WallFrameGeometry (P).
- Ano's room: room/AnoPose, ClipGraph, AnoDirector, AutoWriting, RestTimer,
  RoomNight, RoomFade, RoomSequence, RoomStage, ShownCut; room/nihi/* (P).
- Room video: room/AnoPlaylist, RoomVideoSetup (loadRoomScenes), composite/*Effect,
  *Shaders, ui/AnoRoomVideo (B: AVAssetReader frame pump + Metal). Drop the
  ExoPlayer workarounds (RoomTimeBase, ClipTimeline, QueueEdit) but keep a watchdog
  like PlaybackWatch.
- Night by room light: night/RoomLight, RoomLightLog (P); RoomLightMonitor (B).
  Recalibrate the thresholds on the iPhone.
- UI: ui/ClockGlyphs, CodeGlyphs, DatePatch, RoomCardHeights, RoomCardMessage,
  RoomMenuPages, KioskSettings, PoseMark; KioskUiState (P); FeltClock,
  ClockNightColors, RoutePatch, RoomPairingCard, EmbroideredCode, RoomWordsCard,
  Felt*, RoomMenuPanel, KioskRoomScreen, PhotoFrame, RoomType (B: SwiftUI).
- Kiosk lock: idle timer off, status bar and system overlays hidden, deferred system
  gestures; Guided Access (the person turns it on); show
  `UIAccessibility.isGuidedAccessEnabled` in the debug line.
- App Check: debug provider (fixed token through `FIRAAppCheckDebugToken`) before
  `FirebaseApp.configure()`; App Attest in release.

## Hard parts
- Clip chaining: a frame pump. One `AVAssetReader` per clip (BGRA,
  Metal-compatible) on a serial decode queue with a small ring; open the next
  clip's reader ahead when `director.state.next` changes; a `CADisplayLink` shows
  frame k at t0 + k/24. At a clip end: next queued -> advance; nothing queued -> the
  last frame stays (rest), `director.clipEnded()`. Cut: drop readers, show frame 0
  (paused if resting at start). Pause in background. Watchdog: reopen the clip if
  no frame for 5 s. Fallback: AVQueuePlayer + AVPlayerItemVideoOutput into the same
  renderer.
- Wall frame: two Metal passes ported from PhotoCompositeShaders.kt and
  WallFrameShaders.kt (same uniforms; column-major simd_float3x3 homography; no
  1-y flip; premultiplied overlays; non-sRGB formats). Reuse
  `assets/ano_wall_frame_quads.csv` and `drawable-nodpi/ano_wall_frame*.png`.
- Camera: `.vga640x480`, front wide camera, about 10 fps, 420f,
  `alwaysDiscardsLateVideoFrames`, upright frames; every 250 ms `downsampleLuma`
  on the Y plane -> RoomLightMonitor + MotionDetector; admitted frames -> a
  downscaled CGImage -> caption -> dropped.

## Assets
`scripts/sync-android-assets.sh` copies `res/raw/*.mp4`, `drawable-nodpi/*`,
`font/*.ttf` and `assets/ano_wall_frame_quads.csv` into a git-ignored
`LetterHome/Resources/Android/`; Android stays the source of truth.

## Phases
- P0: scaffold, Firebase, App Check, sync script, KioskCore + tests, caption route
  above (device: cloud; iOS 27.2 simulator: check on-device availability).
- P1 (parallel): Room (director & graph ports, frame pump, pass-through Metal
  renderer, room view); Pipeline (camera, motion, gate, send policy, tiers,
  captions, auth, household, pairing, uploader, a simulator frame source); UI
  (theme, fonts, felt, clock with the silver night thread, date, route patch,
  pairing card, menu and debug page, debug line). Integration in `KioskModel` by
  one agent only.
- P2 parity: Metal compositing, RoomStage/RoomSequence/WallFrame/WallFrameRunner/
  HungPhotoStore/PhotoMat/Nihi/RoomNight (instant cut, shown phase), photo
  listener, wall words, late wake-up notice, room light -> night, words card,
  photo-frame background, kiosk lock, app icon.
- P3: a long docked run on the phone, fixes, README, decisions.

## Cuts if late (in order)
Photo-frame background, Nihi, the carried-frame composite (keep the hung overlay),
late wake-up and restart restore, the whole wall frame. Never cut: room video and
clock, pairing, captions with the route badge, the Firebase AI Logic call, App
Check.

## Signing
A free personal team's profiles expire after 7 days; App Attest and TestFlight need
the paid program.
