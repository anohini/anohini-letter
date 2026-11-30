import KioskCore
import SwiftUI

/// The kiosk as it runs (port of Android's `KioskHome`): Ano's room (`RoomView`, played by
/// `RoomController`) under the felt clock and menu (`KioskRoomScreen`), on the pipeline
/// (`KioskModel`); or, when the menu asks for them, the family's photos under the same felt
/// UI. The theme follows what the room shows (`RoomController.shownPhase`), so it turns
/// with the picture at night and in the morning. The room plays only while it is on screen
/// and the app is active.
struct KioskLiveScreen: View {
    let model: KioskModel
    let room: RoomController

    /// Ano's room by default; the family's photos on request from the menu. Not persisted.
    @State private var background = HomeBackground.room
    /// Debug builds: a `-roomScript` run on the room (`RoomDebugLaunch`).
    @State private var script: RoomDebugScript?
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        KioskRoomScreen(
            state: screenState,
            actions: actions,
            poses: room.menuPoses,
            infoMaxBottom: roomInfoMaxBottom,
            background: background,
            largePhoto: largePhoto,
            people: PeopleMenu.live(model)
        ) {
            switch background {
            case .room: RoomView(controller: room)
            case .photos: PhotoBackdrop(photos: model.photos ?? [])
            }
        }
        // Real time, or (debug, "Clock: 7:05") the room's clock set to 7:05 and running on.
        .environment(\.roomClock, model.roomClock)
        .onAppear {
            model.start()
            room.start()
            startDebugScript()
        }
        .onChange(of: scenePhase == .active && background == .room, initial: true) { _, roomShown in
            room.setActive(roomShown)
        }
    }

    private func startDebugScript() {
        guard script == nil, let text = RoomDebugLaunch.scriptText else { return }
        let model = model
        let started = RoomDebugScript(text, controller: room, pipelineActions: [
            "caption": { model.captionNow() },
            "write": { model.writeLetterNow() },
            "send": { model.sendLetterNow() },
            "clock": { model.toggleDebugClock() }
        ])
        script = started
        started.start()
    }

    private var screenState: RoomScreenState {
        RoomScreenState(
            household: model.householdState,
            night: room.shownPhase == .night,
            latest: model.caption.lastCaption,
            earlierNote: model.earlierNote,
            wallWords: room.wallWords,
            // Only Ano's room has the wall frame to tap.
            hungPhoto: background == .room ? room.hungPhoto : nil,
            debugStatus: debugStatus
        )
    }

    /// The hung photo decoded whole for the large view (the room's wall pictures).
    private var largePhoto: LargePhotoDecoder {
        let room = room
        return { id, width, height in await room.decodeLargeWallPhoto(id: id, width: width, height: height) }
    }

    private var debugStatus: String? {
        #if DEBUG
            "\(model.debugStatus) | \(room.debugSummary)"
        #else
            nil
        #endif
    }

    private var actions: KioskActions {
        let model = model
        let room = room
        let shown = $background
        let common = (
            pair: { model.showPairingCode() } as TapAction,
            done: { model.dismissPairingCode() } as TapAction,
            show: { shown.wrappedValue = $0 } as TapChoice<HomeBackground>
        )
        #if DEBUG
            return KioskActions(
                onPairAnotherPhone: common.pair,
                onPairingDone: common.done,
                onDebugCapture: { model.captionNow() },
                onShowBackground: common.show,
                onDebugFamilyMessage: { model.setShowsSampleFamilyMessage(true) },
                onDebugNight: { room.nightNow() },
                onDebugMorning: { room.morningNow() },
                onDebugWriteLetter: { model.writeLetterNow() },
                onDebugSendLetter: { model.sendLetterNow() },
                onDebugWallPhoto: { room.changeWallPhotoNow() },
                onDebugPostLetter: { room.postLetterNow() },
                onDebugNihi: { room.nihiComesNow() },
                onDebugToggleRealWallPhotos: { room.toggleRealWallPhotos() },
                debugRealWallPhotos: room.wallUsesRealPhotos,
                onDebugToggleClock: { model.toggleDebugClock() },
                debugClockSet: model.roomClock.isSet
            )
        #else
            return KioskActions(
                onPairAnotherPhone: common.pair,
                onPairingDone: common.done,
                onDebugCapture: nil,
                onShowBackground: common.show
            )
        #endif
    }
}

/// The clock and its card stay above the wall frame (8 pt over its top), on the room's
/// geometry for a screen of `size` (safe area included); the photos keep the same layout.
func roomInfoMaxBottom(_ size: CGSize) -> CGFloat {
    CGFloat(roomVideoFrame(containerWidth: Double(size.width), containerHeight: Double(size.height)).infoMaxBottom)
}

/// The family's photos behind the felt UI: the ground (ivory, or Deep Indigo at night) and
/// the slideshow over it (`PhotoFrameLayer`, dimmed at night).
private struct PhotoBackdrop: View {
    let photos: [HomePhoto]

    @Environment(\.brand) private var brand

    var body: some View {
        ZStack {
            Color(brand.ground)
            PhotoFrameLayer(photos: photos)
        }
    }
}
