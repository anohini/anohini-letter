import Testing
@testable import KioskCore

@Suite("Caption route plans")
struct CaptionRouteTests {
    private let seesImages = OnDeviceSupport(hasFoundationModels: true, isModelAvailable: true, acceptsImages: true)
    private let textOnly = OnDeviceSupport(hasFoundationModels: true, isModelAvailable: true, acceptsImages: false)
    private let notReady = OnDeviceSupport(hasFoundationModels: true, isModelAvailable: false, acceptsImages: true)

    @Test("iOS 18 to 26 always use Gemini directly")
    func oldSystems() {
        #expect(captionModelPlan(.unsupported) == [.geminiDirect])
        #expect(textModelPlan(.unsupported) == [.geminiDirect])
        // Model flags never matter without Foundation Models.
        let odd = OnDeviceSupport(hasFoundationModels: false, isModelAvailable: true, acceptsImages: true)
        #expect(captionModelPlan(odd) == [.geminiDirect])
        #expect(textModelPlan(odd) == [.geminiDirect])
    }

    @Test("an image goes on device first when the model can see it, then to the cloud")
    func captionOnDevice() {
        #expect(captionModelPlan(seesImages) == [.appleOnDevice, .geminiThroughFoundationModels])
    }

    @Test("an image goes to the cloud when the on-device model cannot see or is not ready")
    func captionInCloud() {
        #expect(captionModelPlan(textOnly) == [.geminiThroughFoundationModels])
        #expect(captionModelPlan(notReady) == [.geminiThroughFoundationModels])
    }

    @Test("text only needs the on-device model to be ready")
    func textPlans() {
        #expect(textModelPlan(textOnly) == [.appleOnDevice, .geminiThroughFoundationModels])
        #expect(textModelPlan(seesImages) == [.appleOnDevice, .geminiThroughFoundationModels])
        #expect(textModelPlan(notReady) == [.geminiThroughFoundationModels])
    }

    @Test("on-device image calls cool down separately from text calls")
    func tierNames() {
        #expect(ModelChoice.appleOnDevice.tierName(withImage: true) == "apple-on-device-image")
        #expect(ModelChoice.appleOnDevice.tierName(withImage: false) == "apple-on-device")
        #expect(ModelChoice.geminiThroughFoundationModels.tierName(withImage: true) == "gemini-foundation-models")
        #expect(ModelChoice.geminiDirect.tierName(withImage: false) == "gemini-direct")
    }

    @Test("only the Apple on-device model is disclosed as on device")
    func sources() {
        #expect(ModelChoice.appleOnDevice.source == .onDevice)
        #expect(ModelChoice.geminiThroughFoundationModels.source == .inCloud)
        #expect(ModelChoice.geminiDirect.source == .inCloud)
    }
}
