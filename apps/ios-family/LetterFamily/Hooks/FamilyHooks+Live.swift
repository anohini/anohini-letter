import FamilyCore

extension FamilyHooks {
    /// The hooks of the real app (not the debug demo): Ano's pictures, the picture character
    /// and the weekly digest (`AnoExtras`, one object for all three hooks). `services.encoder`
    /// resizes the one photo for the character (1280 px, JPEG, no EXIF), `services.auth`
    /// gives the uid for `createdBy`.
    static func live(services: FamilyServices) -> FamilyHooks {
        let extras = AnoExtras(pictureServices: .live(services), digestServices: .live(services))
        return FamilyHooks(pictures: extras, foldCards: extras, lifecycle: extras)
    }
}
