/// Where the app opens: the signed-in uid and the homes that still have it as a member
/// (none: pairing).
public struct StartupResult: Equatable, Sendable {
    public let uid: String
    public let homes: HomeList

    public init(uid: String, homes: HomeList) {
        self.uid = uid
        self.homes = homes
    }
}

/// Signs in, then checks every stored home (Android `StartupFlow`, for several homes): a home
/// whose membership is gone (denied or missing) is forgotten; a home that cannot be checked
/// now (offline, any other failure) is kept, and its listeners report the connection. The
/// kept homes are saved back when some were forgotten. Sign-in failures are thrown.
public struct StartupFlow: Sendable {
    private let auth: any FamilyAuth
    private let repository: any PairingRepository
    private let store: any HomeStore

    public init(auth: any FamilyAuth, repository: any PairingRepository, store: any HomeStore) {
        self.auth = auth
        self.repository = repository
        self.store = store
    }

    public func resolve() async throws -> StartupResult {
        let uid = try await auth.currentOrAnonymousUid()
        let stored = store.load(uid: uid)
        guard !stored.isEmpty else { return StartupResult(uid: uid, homes: stored) }
        let gone = await withTaskGroup(of: String?.self) { group in
            for home in stored.homes {
                group.addTask { [repository] in
                    let membership = try? await repository.membership(householdId: home.householdId, uid: uid)
                    return membership == .notMember ? home.householdId : nil
                }
            }
            var gone: Set<String> = []
            for await id in group {
                if let id { gone.insert(id) }
            }
            return gone
        }
        guard !gone.isEmpty else { return StartupResult(uid: uid, homes: stored) }
        let kept = stored.keeping(Set(stored.homes.map(\.householdId)).subtracting(gone))
        store.save(uid: uid, homes: kept)
        return StartupResult(uid: uid, homes: kept)
    }
}
