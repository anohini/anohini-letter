import FamilyCore

/// The ports the family app runs on (Android `TimelineServices` and the flows). `live()` is
/// Firebase; the debug demo runs without any.
struct FamilyServices: Sendable {
    let auth: any FamilyAuth
    let pairing: any PairingRepository
    let store: any HomeStore
    let captions: any CaptionFeed
    let letters: any LetterFeed
    let notices: any NoticeFeed
    let photos: any PhotoRepository
    /// Resizes a picked photo (1280 px, JPEG, no EXIF or location); F2's character maker uses it too.
    let encoder: any PhotoEncoder
    let senderName: any SenderNameStore
    /// The tab chosen last, opened again at the next launch.
    let lastTab: any LastTabStore

    var startup: StartupFlow { StartupFlow(auth: auth, repository: pairing, store: store) }
    var pairingFlow: PairingFlow { PairingFlow(auth: auth, repository: pairing) }
    var photoSender: PhotoSender { PhotoSender(repository: photos) }

    static func live() -> FamilyServices {
        let auth = FirebaseFamilyAuth()
        return FamilyServices(
            auth: auth,
            pairing: FirestorePairingRepository(),
            store: KeyValueHomeStore(storage: KeychainStorage.homes),
            captions: FirestoreCaptionFeed(),
            letters: FirestoreLetterFeed(),
            notices: FirestoreNoticeFeed(),
            photos: FirestorePhotoRepository(auth: auth),
            encoder: ImageIOPhotoEncoder(),
            senderName: DefaultsSenderNameStore(),
            lastTab: KeyValueLastTabStore(storage: DefaultsStorage())
        )
    }
}
