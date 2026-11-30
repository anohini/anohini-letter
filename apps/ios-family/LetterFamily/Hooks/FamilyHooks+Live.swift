import FamilyCore

extension FamilyHooks {
    /// The hooks of the real app (not the debug demo): Ano's pictures, the home's people and
    /// their portraits, and the weekly digest (`AnoExtras`, one object for all three hooks).
    /// `services.auth` gives the uid for `addedBy` and `createdBy`.
    static func live(services: FamilyServices) -> FamilyHooks {
        let extras = AnoExtras(pictureServices: .live(services), digestServices: .live(services))
        return FamilyHooks(extras: extras, lifecycle: extras)
    }
}
