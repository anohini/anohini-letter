import CoreGraphics
import Foundation
import KioskCore
import os
import CoreML
import Vision

/// The change check without on-device AI (docs/ios-port-plan.md, owner 2026-11-29): Apple's
/// Vision framework compares the frame with the frame of the last sent caption, on the
/// phone. Only that frame's feature print and its people and posture counts are kept, in
/// memory; never a picture. Every comparison is logged for calibrating the threshold.
final class VisionSceneGate: SceneChangeGate, @unchecked Sendable {
    typealias Frame = CGImage

    /// What is kept of one analyzed frame. `@unchecked Sendable`: a Vision observation is
    /// not changed after the request made it.
    private struct Sample: @unchecked Sendable {
        let print: VNFeaturePrintObservation?
        let signature: SceneSignature
    }

    private struct Memory: Sendable {
        var lastCompared: Sample?
        var lastSent: Sample?
    }

    private let threshold: Float
    private let memory = OSAllocatedUnfairLock(initialState: Memory())

    init(threshold: Float = defaultSceneDistanceThreshold) {
        self.threshold = threshold
    }

    func compare(_ frame: CGImage) async -> SceneComparison {
        let sample = await Task.detached(priority: .utility) { Self.analyze(frame) }.value
        let sent = memory.withLock { memory -> Sample? in
            memory.lastCompared = sample
            return memory.lastSent
        }
        let comparison = Self.comparison(sample, against: sent, threshold: threshold)
        KioskLog.caption.info("Scene check: \(comparison.detail) -> \(comparison.outcome.rawValue) (\(Self.describe(sample)))")
        return comparison
    }

    /// Debug calibration: compares `frame` with the last sent frame without remembering it
    /// (so it never changes what a caption commits).
    func measure(_ frame: CGImage) async -> SceneComparison {
        let sample = await Task.detached(priority: .utility) { Self.analyze(frame) }.value
        let sent = memory.withLock { $0.lastSent }
        let comparison = Self.comparison(sample, against: sent, threshold: threshold)
        KioskLog.caption.info("Scene watch: \(comparison.detail) -> \(comparison.outcome.rawValue) (\(Self.describe(sample)))")
        return comparison
    }

    func commitLastCompared() {
        memory.withLock { memory in
            if let compared = memory.lastCompared { memory.lastSent = compared }
        }
    }

    private static func comparison(_ sample: Sample?, against sent: Sample?, threshold: Float) -> SceneComparison {
        guard let sample else { return .unavailable("Vision could not read the frame") }
        guard let sent else { return .firstFrame }
        let distance = distanceBetween(sample.print, sent.print)
        return compareScenes(previous: sent.signature, current: sample.signature, distance: distance, threshold: threshold)
    }

    private static func distanceBetween(_ current: VNFeaturePrintObservation?, _ previous: VNFeaturePrintObservation?) -> Float? {
        guard let current, let previous else { return nil }
        var distance: Float = 0
        do {
            try current.computeDistance(&distance, to: previous)
            return distance
        } catch {
            return nil
        }
    }

    /// Runs each request on its own, so one that fails (e.g. body pose in the simulator)
    /// still leaves the others; nil only when none of them worked.
    private static func analyze(_ frame: CGImage) -> Sample? {
        let handler = VNImageRequestHandler(cgImage: frame, orientation: .up)
        let print = perform(VNGenerateImageFeaturePrintRequest(), on: handler)?.first
        let rectangles = perform(VNDetectHumanRectanglesRequest(), on: handler)
        let poses = perform(VNDetectHumanBodyPoseRequest(), on: handler)
        guard print != nil || rectangles != nil || poses != nil else { return nil }
        let bodies = poses ?? []
        let people = max(rectangles?.count ?? 0, bodies.count)
        let postures = bodies.map { posture(of: $0, width: Double(frame.width), height: Double(frame.height)) }
        return Sample(print: print, signature: SceneSignature(peopleCount: people, postures: postures))
    }

    /// The request's results, or nil (logged) when it failed.
    private static func perform<Request: VNImageBasedRequest>(_ request: Request, on handler: VNImageRequestHandler) -> [Request.Observation]? where Request: VNObservationsProviding {
        #if targetEnvironment(simulator)
            // The simulator has no Neural Engine context for these models ("Failed to create
            // espresso context"): run them on the CPU there.
            useCPU(request)
        #endif
        do {
            try handler.perform([request])
            return request.observations
        } catch {
            KioskLog.caption.warning("Vision \(type(of: request)) failed: \(describeError(error))")
            return nil
        }
    }

    private static func useCPU(_ request: VNRequest) {
        guard let stages = try? request.supportedComputeStageDevices else { return }
        for (stage, devices) in stages {
            if let cpu = devices.first(where: { if case .cpu = $0 { true } else { false } }) {
                request.setComputeDevice(cpu, for: stage)
            }
        }
    }

    /// Joint centres in pixels (so both axes have the same scale), then `classifyPosture`.
    private static func posture(of body: VNHumanBodyPoseObservation, width: Double, height: Double) -> Posture? {
        guard let points = try? body.recognizedPoints(.all) else { return nil }
        func centre(_ left: VNHumanBodyPoseObservation.JointName, _ right: VNHumanBodyPoseObservation.JointName) -> JointPoint? {
            let found = [left, right].compactMap { points[$0] }.filter { $0.confidence > 0.3 }
            guard !found.isEmpty else { return nil }
            let count = Double(found.count)
            return JointPoint(
                x: found.map { Double($0.location.x) * width }.reduce(0, +) / count,
                y: found.map { Double($0.location.y) * height }.reduce(0, +) / count
            )
        }
        return classifyPosture(
            shoulders: centre(.leftShoulder, .rightShoulder),
            hips: centre(.leftHip, .rightHip),
            knees: centre(.leftKnee, .rightKnee)
        )
    }

    private static func describe(_ sample: Sample?) -> String {
        guard let sample else { return "no sample" }
        let postures = sample.signature.postures.map { $0?.rawValue ?? "?" }.joined(separator: ",")
        return "people \(sample.signature.peopleCount), postures [\(postures)], print \(sample.print == nil ? "none" : "ok")"
    }
}

/// The typed results of a Vision request.
protocol VNObservationsProviding {
    associatedtype Observation
    var observations: [Observation] { get }
}

extension VNGenerateImageFeaturePrintRequest: VNObservationsProviding {
    var observations: [VNFeaturePrintObservation] { results ?? [] }
}

extension VNDetectHumanRectanglesRequest: VNObservationsProviding {
    var observations: [VNHumanObservation] { results ?? [] }
}

extension VNDetectHumanBodyPoseRequest: VNObservationsProviding {
    var observations: [VNHumanBodyPoseObservation] { results ?? [] }
}
