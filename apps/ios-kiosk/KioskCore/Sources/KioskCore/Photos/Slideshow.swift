/// Each photo stays this long before crossfading to the next.
public let slideIntervalMillis: Int64 = 30_000

/// The photo after `currentId`, wrapping around; the newest when `currentId` is unknown.
public func nextPhotoId(_ ids: [String], after currentId: String?) -> String? {
    guard let first = ids.first else { return nil }
    guard let currentId, let index = ids.firstIndex(of: currentId) else { return first }
    return ids[(index + 1) % ids.count]
}

/// Which photo to show after the list changed: a newly arrived photo (a new newest entry)
/// right away; otherwise the current one stays, or the newest if it was removed.
public func photoAfterListChange(previousIds: [String], newIds: [String], currentId: String?) -> String? {
    guard let newest = newIds.first else { return nil }
    if !previousIds.contains(newest) { return newest }
    if let currentId, newIds.contains(currentId) { return currentId }
    return newest
}
