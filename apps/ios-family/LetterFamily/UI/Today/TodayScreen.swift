import FamilyCore
import SwiftUI

/// One home's TODAY (docs/experience.md section 8; Android `TodayScreen`), one scroll on the
/// felt, no headings: notices from any home (labelled when there are several), this
/// morning's wake-up time, Ano's letter (swipe for earlier days), up to three of today's
/// moments, the frame with "Send", and one "All notes" fold with the rest of today's notes,
/// F2's digest and character cards, and the home's own card (Rename, Remove). With several
/// homes a round Back button and the home's name sit at the top. "Send" opens the sending
/// screen and the frame's photo opens large, both over TODAY (which stays where it was).
struct TodayScreen: View {
    let model: FamilyModel
    let home: Home
    let canGoBack: Bool

    @State private var sending = false
    @State private var viewingPhotoId: String?
    @State private var dialog: HomeDialog?
    @State private var renameText = ""

    var body: some View {
        let feed = model.feed(for: home.householdId)
        let viewing = photoToView(feed?.state.photos ?? [], photoId: viewingPhotoId)
        ZStack {
            PaperBackground {
                TodayList(
                    model: model, home: home, canGoBack: canGoBack,
                    onOpenSend: { sending = true },
                    onOpenPhoto: { viewingPhotoId = $0.id },
                    onDialog: open
                )
            }
            .accessibilityHidden(sending || viewing != nil || dialog != nil)
            if sending {
                SendScreen(model: model, initialTargets: .single(home), onBack: { sending = false })
                    .transition(.move(edge: .trailing))
            }
            if let viewing {
                PhotoViewerScreen(photo: viewing, onClose: { viewingPhotoId = nil })
                    .transition(.opacity)
            }
            dialogView
        }
        .animation(.easeInOut(duration: 0.25), value: sending)
        .animation(.easeInOut(duration: 0.2), value: viewingPhotoId)
        .animation(.easeInOut(duration: 0.15), value: dialog)
        .onAppear { feed?.startPhotos() }
    }

    private func open(_ next: HomeDialog) {
        if next == .rename { renameText = home.label }
        dialog = next
    }

    @ViewBuilder
    private var dialogView: some View {
        switch dialog {
        case .rename:
            RenameHomeDialog(home: home, text: $renameText, onSave: {
                model.renameHome(home.householdId, to: renameText)
                dialog = nil
            }, onDismiss: { dialog = nil })
        case .remove:
            RemoveHomeDialog(home: home, onRemove: {
                dialog = nil
                model.removeHome(home.householdId)
            }, onDismiss: { dialog = nil })
        case nil:
            EmptyView()
        }
    }
}

private struct TodayList: View {
    let model: FamilyModel
    let home: Home
    let canGoBack: Bool
    let onOpenSend: () -> Void
    let onOpenPhoto: (SentPhoto) -> Void
    let onDialog: (HomeDialog) -> Void

    @State private var foldOpen = false
    @State private var sampleShown = false

    var body: some View {
        let state = model.feed(for: home.householdId)?.state ?? HomeFeedState()
        let context = model.context(for: home)
        // "Today" follows the latest update of anything on the screen.
        let now = currentTimeMillis()
        let zone = TimeZone.current
        let notes = todayNotes(state.captions, nowMillis: now, timeZone: zone)
        let sample = debugSample(now: now, zone: zone, hasLetters: !state.letters.isEmpty)
        let letters = shownLetters(state.letters, sample: sampleShown ? sample : nil)
        let upAt = morningUpAt(letters, nowMillis: now, timeZone: zone)
        ScrollView {
            LazyVStack(alignment: .leading, spacing: pieceSpacing) {
                if canGoBack { TodayTopBar(label: home.label, onBack: model.closeHome) }
                if let message = state.errorMessage { CalmNotice(message: message) }
                ForEach(model.notices(nowMillis: now)) { NoticePatch(notice: $0, nowMillis: now) }
                if let upAt { MorningTag(upAtLabel: wakeUpLabel(upAt, timeZone: zone)) }
                letterBlock(letters: letters, loaded: state.lettersLoaded, sample: sample, context: context)
                ForEach(notes.moments) { MomentChip(entry: $0) }
                HomeFrameRow(latest: state.latestPhoto, onOpenSend: onOpenSend, onOpenPhoto: onOpenPhoto)
                    .padding(.top, blockGap)
                NotesFoldToggle(open: foldOpen) { withAnimation(.easeInOut(duration: 0.2)) { foldOpen.toggle() } }
                    .padding(.top, blockGap)
                if foldOpen { fold(rest: notes.rest, context: context) }
            }
            .padding(.horizontal, screenPaddingHorizontal)
            .padding(.vertical, screenPaddingVertical)
        }
    }

    /// The letters, or (once read and there are none) the placeholder line; nothing while loading.
    @ViewBuilder
    private func letterBlock(letters: [DailyLetter], loaded: Bool, sample: DailyLetter?, context: HomeContext?) -> some View {
        let toggle: (() -> Void)? = sample.map { _ in { sampleShown.toggle() } }
        if !letters.isEmpty {
            LetterShelf(letters: letters, onLongPress: sampleShown ? toggle : nil) { letter in
                context.flatMap { model.hooks.pictures.letterPicture(for: letter, in: $0) }
            }
        } else if loaded {
            FirstLetterPlaceholder(onLongPress: toggle)
        }
    }

    @ViewBuilder
    private func fold(rest: [CaptionEntry], context: HomeContext?) -> some View {
        ForEach(rest) { MomentChip(entry: $0) }
        if let context {
            if let digest = model.hooks.foldCards.digestCard(for: context) { digest }
            if let character = model.hooks.foldCards.characterCard(for: context) { character }
        }
        HomeSettingsCard(
            home: home,
            isOnlyHome: model.homes.count == 1,
            onRename: { onDialog(.rename) },
            onRemove: { onDialog(.remove) },
            onAddHome: model.beginAddingHome
        )
    }

    /// Debug builds only: the sample letter, offered while Firestore has no letter.
    private func debugSample(now: Int64, zone: TimeZone, hasLetters: Bool) -> DailyLetter? {
        #if DEBUG
            hasLetters ? nil : sampleLetter(nowMillis: now, timeZone: zone)
        #else
            nil
        #endif
    }
}

/// With several homes: the round Back button and the home's name, small, at the top.
private struct TodayTopBar: View {
    let label: String
    let onBack: () -> Void

    var body: some View {
        HStack(spacing: 8) {
            LetterIconButton(systemImage: "arrow.left", label: backLabel, action: onBack)
            Text(label)
                .letterFont(LetterType.titleSmall)
                .foregroundStyle(Palette.ink)
                .lineLimit(1)
            Spacer(minLength: 0)
        }
        .padding(.leading, -4)
    }
}
