import KioskCore
import SwiftUI
import UIKit

/// The UI-only launch's home people: the owner boards' Hana, Ken and Yui with drawn stand-in
/// photos and portraits (no camera, no Firebase, no image model). "Take photo" adds the typed
/// name after a moment and "draws" them; "Draw again" fails once, then draws.
@MainActor
@Observable
final class FakePeople {
    private(set) var people: [Person]
    private(set) var portraits: [String: Portrait]
    private(set) var jobs: PortraitJobs
    private(set) var adding = AddPersonState.idle
    private var drawAgainFails = true
    private var failing: Set<String> = []
    private var looks: [String: FakeLook] = [:]
    private var nextId = 0

    init(drawing: Bool = true, failed: Bool = false) {
        let looks = FakeLook.all
        people = looks.enumerated().map { index, look in
            Person(id: look.id, name: look.name, face: look.photo, addedAtMillis: Int64(index), addedBy: "")
        }
        // Yui is still being drawn on the panel board.
        let drawn = looks.filter { !drawing || $0.id != "yui" }
        portraits = Dictionary(uniqueKeysWithValues: drawn.map { ($0.id, Portrait(personId: $0.id, image: $0.portrait, createdAtMillis: 0)) })
        jobs = PortraitJobs(running: drawing ? "yui" : nil, failures: failed ? ["ken": 1] : [:])
    }

    var menu: PeopleMenu {
        PeopleMenu(
            entries: personEntries(people: people, portraits: portraits, jobs: jobs),
            adding: adding,
            previewSession: nil,
            onAddOpened: { [weak self] in self?.adding = .idle },
            onTakePhoto: { [weak self] name in self?.takePhoto(name) },
            onDrawAgain: { [weak self] personId in self?.draw(personId, fails: self?.drawAgainFails ?? false) },
            onForget: { [weak self] personId in self?.forget(personId) }
        )
    }

    /// The UI-only `addFlow`: "Take photo" for `name`, as if tapped.
    func takePhotoNow(_ name: String) {
        takePhoto(name)
    }

    private func takePhoto(_ rawName: String) {
        switch addPlan(rawName: rawName, people: people) {
        case .invalidName: adding = adding.failed(.invalidName)
        case .full: adding = adding.failed(.full)
        case .add(let name): store(name: name, existing: nil)
        case .replace(let person): store(name: person.name, existing: person)
        }
    }

    private func store(name: String, existing: Person?) {
        adding = adding.started()
        Task {
            try? await Task.sleep(for: .milliseconds(800))
            nextId += 1
            let personId = existing?.id ?? "added-\(nextId)"
            let look = FakeLook.all[nextId % FakeLook.all.count]
            let person = Person(id: personId, name: name, face: look.photo, addedAtMillis: currentTimeMillis(), addedBy: "")
            people = sortedPeople(people.filter { $0.id != personId } + [person])
            adding = adding.succeeded(personId: personId)
            draw(personId, fails: false, look: look)
        }
    }

    private func draw(_ personId: String, fails: Bool, look: FakeLook? = nil) {
        guard !jobs.isDrawing(personId) else { return }
        jobs = jobs.enqueued(personId, first: true)
        if fails {
            drawAgainFails = false
            failing.insert(personId)
        }
        if let look { looks[personId] = look }
        startNextDrawing()
    }

    /// One at a time, as the real terminal draws (the boards' Yui never finishes).
    private func startNextDrawing() {
        guard let step = jobs.next() else { return }
        jobs = step.jobs
        let personId = step.personId
        let fails = failing.remove(personId) != nil
        let image = (looks[personId] ?? FakeLook.all.first { $0.id == personId } ?? FakeLook.all[0]).portrait
        Task {
            try? await Task.sleep(for: .milliseconds(2_500))
            if !fails {
                portraits = portraits.merging([personId: Portrait(personId: personId, image: image, createdAtMillis: currentTimeMillis())]) { _, new in new }
            }
            jobs = jobs.finished(personId, failedAtMillis: fails ? currentTimeMillis() : nil)
            startNextDrawing()
        }
    }

    private func forget(_ personId: String) {
        people = people.filter { $0.id != personId }
        portraits = portraits.filter { $0.key != personId }
        jobs = jobs.keeping(Set(people.map(\.id)))
    }
}

/// One stand-in person: the boards' colours for their shirt, hair and photo.
@MainActor
struct FakeLook {
    let id: String
    let name: String
    let shirt: UIColor
    let hair: UIColor
    let backdrop: UIColor
    let bun: Bool

    static let all = [
        FakeLook(id: "hana", name: "Hana", shirt: UIColor(hex: 0xB9C8E8), hair: UIColor(hex: 0xA3A3AE), backdrop: UIColor(hex: 0xCDC3BB), bun: true),
        FakeLook(id: "ken", name: "Ken", shirt: UIColor(hex: 0xE8C9A0), hair: UIColor(hex: 0x4A4A5A), backdrop: UIColor(hex: 0xC9C2B4), bun: false),
        FakeLook(id: "yui", name: "Yui", shirt: UIColor(hex: 0xF2B8C6), hair: UIColor(hex: 0x6B4E3D), backdrop: UIColor(hex: 0xC6BFC4), bun: false)
    ]

    /// A soft head-and-shoulders silhouette on a plain wall, 3:4 (the boards' "Photo").
    var photo: Data {
        let size = CGSize(width: 360, height: 480)
        let image = UIGraphicsImageRenderer(size: size, format: Self.format).image { context in
            backdrop.setFill()
            context.fill(CGRect(origin: .zero, size: size))
            let shoulders = UIBezierPath()
            shoulders.move(to: CGPoint(x: 40, y: 480))
            shoulders.addCurve(to: CGPoint(x: 320, y: 480), controlPoint1: CGPoint(x: 50, y: 330), controlPoint2: CGPoint(x: 310, y: 330))
            shoulders.close()
            shirt.withAlphaComponent(0.85).setFill()
            shoulders.fill()
            UIColor(hex: 0xD9B8A6).setFill()
            UIBezierPath(ovalIn: CGRect(x: 118, y: 120, width: 124, height: 150)).fill()
            hair.setFill()
            UIBezierPath(ovalIn: CGRect(x: 110, y: 100, width: 140, height: 70)).fill()
        }
        return image.jpegData(compressionQuality: 0.85) ?? Data()
    }

    /// The boards' portrait drawing, a stand-in for Ano's watercolour portrait: a round face with dot eyes and pink cheeks on cream paper.
    var portrait: Data {
        let size = CGSize(width: 448, height: 448)
        let scale: CGFloat = 8
        let ink = UIColor(hex: 0x3E3C52)
        let image = UIGraphicsImageRenderer(size: size, format: Self.format).image { context in
            UIColor(hex: 0xFFFDF8).setFill()
            context.fill(CGRect(origin: .zero, size: size))
            context.cgContext.scaleBy(x: scale, y: scale)
            ink.setStroke()
            let body = UIBezierPath()
            body.move(to: CGPoint(x: 10, y: 56))
            body.addCurve(to: CGPoint(x: 28, y: 36), controlPoint1: CGPoint(x: 10, y: 42), controlPoint2: CGPoint(x: 18, y: 36))
            body.addCurve(to: CGPoint(x: 46, y: 56), controlPoint1: CGPoint(x: 38, y: 36), controlPoint2: CGPoint(x: 46, y: 42))
            body.close()
            Self.paint(body, fill: shirt)
            Self.paint(UIBezierPath(ovalIn: CGRect(x: 16, y: 12, width: 24, height: 24)), fill: UIColor(hex: 0xFCE9DC))
            let fringe = UIBezierPath()
            fringe.move(to: CGPoint(x: 16, y: 23))
            fringe.addCurve(to: CGPoint(x: 40, y: 23), controlPoint1: CGPoint(x: 17, y: 12), controlPoint2: CGPoint(x: 39, y: 12))
            fringe.addCurve(to: CGPoint(x: 16, y: 23), controlPoint1: CGPoint(x: 35, y: 17), controlPoint2: CGPoint(x: 21, y: 17))
            fringe.close()
            Self.paint(fringe, fill: hair)
            if bun { Self.paint(UIBezierPath(ovalIn: CGRect(x: 24, y: 6, width: 8, height: 8)), fill: hair) }
            ink.setFill()
            UIBezierPath(ovalIn: CGRect(x: 22.9, y: 23.9, width: 2.2, height: 2.2)).fill()
            UIBezierPath(ovalIn: CGRect(x: 30.9, y: 23.9, width: 2.2, height: 2.2)).fill()
            UIColor(hex: 0xF4A6A6).setFill()
            UIBezierPath(ovalIn: CGRect(x: 18.8, y: 27.6, width: 4.4, height: 2.8)).fill()
            UIBezierPath(ovalIn: CGRect(x: 32.8, y: 27.6, width: 4.4, height: 2.8)).fill()
            let smile = UIBezierPath()
            smile.move(to: CGPoint(x: 25.5, y: 31))
            smile.addQuadCurve(to: CGPoint(x: 30.5, y: 31), controlPoint: CGPoint(x: 28, y: 33))
            smile.lineWidth = 1
            smile.stroke()
        }
        return image.jpegData(compressionQuality: 0.85) ?? Data()
    }

    private static var format: UIGraphicsImageRendererFormat {
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        format.opaque = true
        return format
    }

    private static func paint(_ path: UIBezierPath, fill: UIColor) {
        fill.setFill()
        path.fill()
        path.lineWidth = 1.1
        path.stroke()
    }
}

private extension UIColor {
    convenience init(hex: UInt32) {
        self.init(
            red: CGFloat((hex >> 16) & 0xFF) / 255,
            green: CGFloat((hex >> 8) & 0xFF) / 255,
            blue: CGFloat(hex & 0xFF) / 255,
            alpha: 1
        )
    }
}
