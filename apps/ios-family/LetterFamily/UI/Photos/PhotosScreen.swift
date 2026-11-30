import FamilyCore
import SwiftUI

let chooseLabel = "Choose"
let cancelLabel = "Cancel"

/// Every photo sent to a home (the "12 >" beside the photo on her frame now), on the felt:
/// back, the name patch, the photo count and "Choose"; the photos newest first, three to a
/// row, the newest tagged "On the frame". A tap shows a photo large (with "Take it off the
/// frame"); a long-press or "Choose" starts choosing: check circles, "N chosen" with
/// "Choose all" / "Choose none", and the red "Take N photos off Mom's frame" at the foot
/// (asks first; they are deleted for everyone). Without photos: a line and "Send".
struct PhotosScreen: View {
    let model: FamilyModel
    let home: Home

    @State private var choosing = PhotoChoosing()
    @State private var asking = false
    @State private var viewingPhoto: SentPhoto?

    var body: some View {
        let feed = model.feed(for: home.householdId)
        let state = feed?.state ?? HomeFeedState()
        let listing = PhotoListing(state.photos)
        let current = choosing.within(listing.ids)
        let now = currentTimeMillis()
        // The name patch takes the thread of today's letter, as on the detail.
        let thread = todaysLetter(state.letters, nowMillis: now, timeZone: .current)?.source ?? .onDevice
        ZStack {
            screen(state: state, listing: listing, current: current, thread: thread, now: now)
                .accessibilityHidden(asking)
            if asking {
                askDialog(count: current.chosenIds(in: listing.ids).count, ids: listing.ids)
            }
        }
        .animation(.easeInOut(duration: 0.2), value: asking)
        .animation(.easeInOut(duration: 0.2), value: current.isChoosing)
        .sensoryFeedback(.selection, trigger: current.isChoosing)
        .onAppear { feed?.startPhotos() }
        .fullScreenCover(item: $viewingPhoto) { photo in
            FramePhotoViewer(model: model, home: home, photo: photo) { viewingPhoto = nil }
        }
    }

    private func screen(state: HomeFeedState, listing: PhotoListing, current: PhotoChoosing, thread: CaptionSource, now: Int64) -> some View {
        ZStack {
            FeltFill(felt: .ivory).ignoresSafeArea()
            VStack(alignment: .leading, spacing: 14) {
                PhotosHeader(
                    home: home, thread: thread, count: listing.count,
                    isChoosing: current.isChoosing, canChoose: !listing.isEmpty, busy: current.isRemoving,
                    onBack: model.closePhotos,
                    onChoose: { choosing = choosing.choosing() },
                    onCancel: { choosing = choosing.cancelled() }
                )
                .padding(.horizontal, 16)
                if current.isChoosing {
                    ChosenLine(count: current.count, total: listing.count) {
                        choosing = current.count >= listing.count ? choosing.choosingNone() : choosing.choosingAll(listing.ids)
                    }
                    .disabled(current.isRemoving)
                    .padding(.horizontal, 20)
                } else if let message = current.message {
                    Text(message)
                        .letterFont(FeltType.quiet)
                        .foregroundStyle(Palette.ink)
                        .padding(.horizontal, 20)
                }
                content(state: state, listing: listing, current: current, now: now)
            }
            .padding(.top, 4)
        }
        .safeAreaInset(edge: .bottom) {
            if current.isChoosing {
                TakeOffBar(homeLabel: home.label, choosing: current) { asking = true }
                    .transition(.move(edge: .bottom))
            }
        }
    }

    @ViewBuilder
    private func content(state: HomeFeedState, listing: PhotoListing, current: PhotoChoosing, now: Int64) -> some View {
        if !state.photosLoaded {
            ProgressView().tint(Palette.warmGold)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else if listing.isEmpty {
            NoPhotos(homeLabel: home.label) { model.openSend(choosing: home.householdId) }
        } else {
            ScrollView {
                LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 3), spacing: 8) {
                    ForEach(listing.tiles) { tile in
                        let chosen = current.isChoosing && current.isChosen(tile.id)
                        PhotoTileView(
                            householdId: home.householdId, tile: tile, isChoosing: current.isChoosing, chosen: chosen,
                            spoken: photoSpoken(tile.photo, onFrame: tile.onFrame, chosen: chosen, nowMillis: now, timeZone: .current),
                            onTap: { tap(tile) },
                            onLongPress: { choosing = choosing.choosing(with: tile.id) }
                        )
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 2)
                .padding(.bottom, 24)
            }
            .accessibilityElement(children: .contain)
            .accessibilityLabel("Photos sent to \(home.label), newest first")
        }
    }

    private func tap(_ tile: PhotoTile) {
        if choosing.isChoosing {
            choosing = choosing.toggling(tile.id)
        } else {
            viewingPhoto = tile.photo
        }
    }

    private func askDialog(count: Int, ids: [String]) -> some View {
        FeltDialog(
            title: takeOffQuestion(count: count, homeLabel: home.label),
            actions: [
                FeltDialogAction(label: cancelLabel, action: { asking = false }),
                FeltDialogAction(label: takeOffConfirmLabel(count: count), main: true, action: { takeOff(ids: ids) })
            ],
            onDismiss: { asking = false }
        ) {
            EmptyView()
        }
    }

    /// Agreed: the chosen photos go in batched writes; afterwards choosing ends, or the ones
    /// that could not be taken off stay chosen with a calm line.
    private func takeOff(ids: [String]) {
        asking = false
        let removing = choosing.within(ids).removing(in: ids)
        guard removing.isRemoving else { return }
        choosing = removing
        Task {
            let result = await model.removePhotos(householdId: home.householdId, photoIds: removing.removingIds)
            choosing = choosing.removed(result)
            AccessibilityNotification.Announcement(photoRemoveMessage(result) ?? takenOffSpoken(count: result.total)).post()
        }
    }
}

/// Back, the home's name patch, the photo count, and "Choose" / "Cancel".
private struct PhotosHeader: View {
    let home: Home
    let thread: CaptionSource
    let count: Int
    let isChoosing: Bool
    let canChoose: Bool
    let busy: Bool
    let onBack: () -> Void
    let onChoose: () -> Void
    let onCancel: () -> Void

    var body: some View {
        HStack(spacing: 8) {
            PlainIconButton(systemImage: "chevron.left", label: backLabel, action: onBack)
                .disabled(busy)
            NamePatch(label: home.label, thread: thread, size: .card)
                .accessibilityAddTraits(.isHeader)
            HStack(spacing: 6) {
                Image(systemName: "photo")
                    .font(.system(size: 16, weight: .semibold))
                Text("\(count)").letterFont(FeltType.tag)
            }
            .foregroundStyle(Palette.ink)
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(photoCountSpoken(count))
            Spacer(minLength: 0)
            if isChoosing || canChoose {
                Button(action: isChoosing ? onCancel : onChoose) {
                    Text(isChoosing ? cancelLabel : chooseLabel)
                        .letterFont(FeltType.tag)
                        .foregroundStyle(Palette.ink)
                        .padding(.horizontal, 8)
                        .frame(minHeight: letterTouchSize)
                        .contentShape(Rectangle())
                }
                .buttonStyle(PressStyle())
                .disabled(busy)
            }
        }
    }
}

/// "3 chosen" and, at the other end, "Choose all" (or "Choose none" once all are).
private struct ChosenLine: View {
    let count: Int
    let total: Int
    let onAllOrNone: () -> Void

    var body: some View {
        HStack {
            Text(chosenCountLabel(count))
                .letterFont(FeltType.smallButton)
                .foregroundStyle(Palette.ink)
                .accessibilityAddTraits(.updatesFrequently)
            Spacer()
            Button(action: onAllOrNone) {
                Text(chooseAllOrNoneLabel(chosen: count, total: total))
                    .underline()
                    .letterFont(FeltType.smallButton)
                    .foregroundStyle(Palette.ink)
                    .padding(.horizontal, 4)
                    .frame(minHeight: letterTouchSize)
                    .contentShape(Rectangle())
            }
            .buttonStyle(PressStyle())
        }
    }
}

/// No photo on her frame: a line and the gold "Send", which opens Send with this home chosen.
private struct NoPhotos: View {
    let homeLabel: String
    let onSend: () -> Void

    var body: some View {
        VStack(spacing: 22) {
            Text(noPhotosLine(homeLabel))
                .letterFont(FeltType.waiting)
                .foregroundStyle(Palette.ink)
                .multilineTextAlignment(.center)
            GoldButton(label: sendLabel, systemImage: "envelope", action: onSend)
                .frame(maxWidth: 220)
                .accessibilityLabel(sendHint)
        }
        .padding(.horizontal, 32)
        .padding(.bottom, 80)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}
