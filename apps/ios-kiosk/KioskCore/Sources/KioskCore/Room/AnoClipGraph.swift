/// A 10 s clip at 24 fps (the posting, Nihi's walk-in, collecting and leaving, and the night).
private let tenSecondFrames = 241

/// Posting the letter: she folds it, posts it into the mailbox and returns to the desk (10 s).
public let postLetterClipName = "ano_r04_post_to_d"

/// The night (docs repo `D-night-to-r17b`, 10 s; Android's `NIGHT_CLIP_NAME`): from the
/// chin-on-hand pose in the night light she raises her chin, touches the lamp shade, the lamp
/// goes out, she gives a sleepy smile and leaves to the right; it ends on the empty dark room
/// with the chair as by day.
private let nightClipName = "ano_dnight_to_r17"

private func clip(_ from: AnoPose, _ to: AnoPose, _ frameUse: FrameUse = .none) -> AnoClip {
    AnoClip(from: from, to: to, name: "ano_\(from.resourceId)_to_\(to.resourceId)", frameUse: frameUse)
}

/// A clip played only inside a plan (never on a route), named after its keyframes.
private func planClip(_ from: AnoPose, _ to: AnoPose, frameCount: Int = clipFrameCount) -> AnoClip {
    AnoClip(from: from, to: to, name: "ano_\(from.resourceId)_to_\(to.resourceId)", frameCount: frameCount, planOnly: true)
}

private func hold(_ pose: AnoPose, _ frameUse: FrameUse = .none) -> AnoClip {
    AnoClip(from: pose, to: pose, name: pose == .idle ? "ano_idle" : "ano_\(pose.resourceId)_hold", frameUse: frameUse)
}

/// A clip that starts from r19 (D with the frame on the wall), named after it.
private func fromFrameOnWall(_ to: AnoPose, _ frameUse: FrameUse) -> AnoClip {
    AnoClip(from: .idle, to: to, name: "ano_r19_to_\(to.resourceId)", frameUse: frameUse)
}

/// A clip that ends on r19 (D with the frame on the wall), named after it.
private func toFrameOnWall(_ from: AnoPose, _ frameUse: FrameUse) -> AnoClip {
    AnoClip(from: from, to: .idle, name: "ano_\(from.resourceId)_to_r19", frameUse: frameUse)
}

/// The motion-2 clips (Kling 4.0, 9:16, 5 s; the posting, three of Nihi's and the night 10 s), as on
/// Android (`AnoClipGraph`). The app plays the ones that are bundled (`onlyAvailable`); a
/// pose whose clips are not there is simply unreachable.
public let anoClipGraph = ClipGraph(
    [
        hold(.idle),
        // A kept note ends with r04-to-D (she puts the pen down); a sent one with the posting
        // (letterDone, a motion: writing, then r04-post-to-D, which no route uses).
        clip(.idle, .writeLetter), hold(.writeLetter), clip(.writeLetter, .idle),
        AnoClip(from: .writeLetter, to: .idle, name: postLetterClipName, frameCount: tenSecondFrames, planOnly: true),
        clip(.idle, .stretch), clip(.stretch, .idle),
        clip(.idle, .nap), hold(.nap), clip(.nap, .idle),
        clip(.idle, .away), hold(.away), clip(.away, .idle),
        clip(.idle, .tea), hold(.tea), clip(.tea, .idle),
        clip(.idle, .waterPlant), hold(.waterPlant), clip(.waterPlant, .idle),
        // Night (reached only by a cut, from the day rest: only the light changes): she touches
        // the lamp, it goes out, and she leaves. The night pose's only way out.
        AnoClip(from: .dNight, to: .nightEmpty, name: nightClipName, frameCount: tenSecondFrames),
        // The wall frame: she walks out (no frame in the video; usable any time) ...
        clip(.idle, .awayChairLeft),
        // ... carries a frame in and hangs it, takes it down and carries it out (plans only) ...
        clip(.awayChairLeft, .hang, .carry),
        toFrameOnWall(.hang, .carry),
        fromFrameOnWall(.hang, .carry),
        clip(.hang, .awayChairLeft, .carry),
        // ... and looks at the photo (only with a photo hung).
        fromFrameOnWall(.lookAtPhoto, .hung),
        hold(.lookAtPhoto, .hung),
        toFrameOnWall(.lookAtPhoto, .hung),
        // Nihi, the postal cat, collects the posted letters (one plan: NihiVisitClips).
        planClip(.idle, .nihiAtMailbox, frameCount: tenSecondFrames),
        planClip(.nihiAtMailbox, .nihiStowed, frameCount: tenSecondFrames),
        planClip(.nihiStowed, .nihiGone, frameCount: tenSecondFrames),
        planClip(.nihiGone, .idle),
    ],
    motions: [.letterDone: [postLetterClipName]]
)

/// Night: the room cuts to its first frame (she rests chin on hand in the night light); it then takes her out.
public let nightClip: AnoClip = anoClipGraph.clip(named: nightClipName)!

/// Morning: the room cuts to the empty day room; this clip brings her in.
public let morningClip: AnoClip = anoClipGraph.clip(named: "ano_r09_to_d")!
