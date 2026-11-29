import FamilyCore
import SwiftUI

/// One home's TODAY (docs/experience.md section 8; Android `TodayScreen`), under its tab, one
/// scroll on the felt, no headings: notices from any home (labelled when there are several),
/// this morning's wake-up time, Ano's letter (swipe for earlier days), up to three of today's
/// moments, the frame with "Send", and one "All notes" fold with the rest of today's notes and
/// F2's weekly digest (the home's own settings and picture character are in its sheet, from
/// its tab). "Send" opens the sending screen and the frame's photo opens large, both over
/// TODAY (which stays where it was).
struct TodayScreen: View {
    let model: FamilyModel
    let home: Home

    @State private var sending = false
    @State private var viewingPhotoId: String?

    var body: some View {
        let feed = model.feed(for: home.householdId)
        let viewing = photoToView(feed?.state.photos ?? [], photoId: viewingPhotoId)
        ZStack {
            PaperBackground {
                TodayList(
                    model: model, home: home,
                    onOpenSend: { sending = true },
                    onOpenPhoto: { viewingPhotoId = $0.id }
                )
            }
            .accessibilityHidden(sending || viewing != nil)
            if sending {
                SendScreen(model: model, initialTargets: .single(home), onBack: { sending = false })
                    .transition(.move(edge: .trailing))
            }
            if let viewing {
                PhotoViewerScreen(photo: viewing, onClose: { viewingPhotoId = nil })
                    .transition(.opacity)
            }
        }
        .animation(.easeInOut(duration: 0.25), value: sending)
        .animation(.easeInOut(duration: 0.2), value: viewingPhotoId)
        .onAppear { feed?.startPhotos() }
    }
}

private struct TodayList: View {
    let model: FamilyModel
    let home: Home
    let onOpenSend: () -> Void
    let onOpenPhoto: (SentPhoto) -> Void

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

    /// Only notes and the weekly digest (the picture character is in the home's sheet).
    @ViewBuilder
    private func fold(rest: [CaptionEntry], context: HomeContext?) -> some View {
        let digest = context.flatMap(model.hooks.foldCards.digestCard(for:))
        ForEach(foldParts(hasDigest: digest != nil), id: \.self) { part in
            switch part {
            case .notes: ForEach(rest) { MomentChip(entry: $0) }
            case .digest: digest
            }
        }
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
