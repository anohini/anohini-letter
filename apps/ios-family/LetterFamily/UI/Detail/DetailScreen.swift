import FamilyCore
import SwiftUI

let backLabel = "Back"

/// A home's day (tap its card on Home) on the felt. A fixed header: back, the home's name
/// patch, the sun tag and "..." (its settings). Under it, one scroll: a notice if there is one; Ano's letter on paper
/// with earlier days behind it; "Call Mom"; today's newest moments ("N more notes" for the
/// rest); the photo on her frame now (a tap shows it large; "12 >" every photo sent to her);
/// and the weekly digest.
struct DetailScreen: View {
    let model: FamilyModel
    let home: Home

    @State private var viewingPhoto: SentPhoto?
    @State private var sampleShown = false

    var body: some View {
        let feed = model.feed(for: home.householdId)
        let state = feed?.state ?? HomeFeedState()
        let now = currentTimeMillis()
        let zone = TimeZone.current
        let pictures = model.pictures(for: home)
        let letters = shownLetters(state.letters, sample: sampleShown ? debugSample(now: now, zone: zone) : nil)
        let pages = letterShelf(letters: letters, lettersLoaded: state.lettersLoaded, nowMillis: now, timeZone: zone)
        let upAt = morningUpAt(letters, nowMillis: now, timeZone: zone).map { wakeUpLabel($0, timeZone: zone) }
        // The name patch takes the thread of today's letter, as on the home's card.
        let thread = todaysLetter(letters, nowMillis: now, timeZone: zone)?.source ?? .onDevice
        let notes = todayNotes(state.captions, nowMillis: now, timeZone: zone)
        let listing = PhotoListing(state.photos)
        ZStack {
            FeltFill(felt: .ivory).ignoresSafeArea()
            VStack(spacing: 0) {
                // The header stays put; only what is under it scrolls.
                DetailHeader(
                    home: home, upAt: upAt, thread: thread,
                    onBack: model.closeDetail,
                    onSettings: { model.openSettings(home.householdId) }
                )
                .padding(.horizontal, 16)
                .padding(.top, 4)
                ScrollView {
                    VStack(alignment: .leading, spacing: 18) {
                        if let notice = recentNotices(state.notices, nowMillis: now).first {
                            NoticeStrip(homeLabel: home.label, notice: notice, nowMillis: now) { model.call(home.householdId) }
                                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                                .shade(.patch)
                        }
                        LetterPager(
                            pages: pages, homeLabel: home.label,
                            picture: { letter in pictures?.state.pictureFor(day: letter.day) },
                            onLongPress: sampleToggle(hasLetters: !state.letters.isEmpty)
                        )
                        .id(home.householdId)
                        CallPill(label: callLabel(home.label)) { model.call(home.householdId) }
                        if !notes.moments.isEmpty || state.errorMessage != nil {
                            TodayMoments(notes: notes, errorMessage: state.errorMessage)
                        }
                        if let photo = listing.framePhoto {
                            FrameNow(
                                photo: photo, count: listing.count, homeLabel: home.label,
                                onOpen: { viewingPhoto = photo },
                                onOpenAll: { model.openPhotos(home.householdId) }
                            )
                        }
                        if let digest = model.digest(for: home) {
                            DigestCard(source: digest)
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.top, 18)
                    .padding(.bottom, 40)
                }
            }
        }
        .onAppear { feed?.startPhotos() }
        .fullScreenCover(item: $viewingPhoto) { photo in
            FramePhotoViewer(model: model, home: home, photo: photo) { viewingPhoto = nil }
        }
    }

    /// Debug builds only: a long-press shows the sample letter while Firestore has none.
    private func sampleToggle(hasLetters: Bool) -> (() -> Void)? {
        #if DEBUG
            hasLetters ? nil : { sampleShown.toggle() }
        #else
            nil
        #endif
    }

    private func debugSample(now: Int64, zone: TimeZone) -> DailyLetter? {
        #if DEBUG
            sampleLetter(nowMillis: now, timeZone: zone)
        #else
            nil
        #endif
    }
}

/// Back, the home's name patch, the sun tag (once today's letter came with her morning),
/// and "..." for the home's settings.
private struct DetailHeader: View {
    let home: Home
    let upAt: String?
    let thread: CaptionSource
    let onBack: () -> Void
    let onSettings: () -> Void

    var body: some View {
        HStack(spacing: 8) {
            PlainIconButton(systemImage: "chevron.left", label: backLabel, action: onBack)
            NamePatch(label: home.label, thread: thread, size: .detail)
                .accessibilityAddTraits(.isHeader)
            if let upAt {
                SunTag(time: upAt, large: true)
            }
            Spacer(minLength: 0)
            PlainIconButton(systemImage: "ellipsis", label: homeSettingsLabel(home.label), color: Palette.inkMuted, action: onSettings)
        }
    }
}
