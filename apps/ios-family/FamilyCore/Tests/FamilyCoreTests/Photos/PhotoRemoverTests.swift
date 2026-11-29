import Foundation
import Testing
@testable import FamilyCore

@Suite("Taking photos off a frame")
struct PhotoRemoverTests {
    private func ids(_ count: Int) -> [String] {
        (0..<count).map { "p\($0)" }
    }

    @Test("in batches of at most 500, in order")
    func chunking() {
        #expect(photoBatchLimit == 500)
        #expect(photoBatches(ids(1201)).map(\.count) == [500, 500, 201])
        #expect(photoBatches(ids(1201)).flatMap { $0 } == ids(1201))
        #expect(photoBatches(ids(500)).map(\.count) == [500])
        #expect(photoBatches(["a", "b", "c"], limit: 2) == [["a", "b"], ["c"]])
        #expect(photoBatches([]).isEmpty)
        #expect(photoBatches(["a"], limit: 0) == [["a"]])
    }

    @Test("every batch written: all taken off, one write per batch")
    func allWritten() async {
        let repository = FakePhotoRepository()
        let result = await PhotoRemover(repository: repository, batchLimit: 2).remove(["c", "b", "a"], from: "h1")
        #expect(result == PhotoRemoveResult(removed: ["c", "b", "a"]))
        #expect(repository.deletedBatches.get() == ["h1:c,b", "h1:a"])
    }

    @Test("a refused batch does not stop the others; its photos are the ones to try again")
    func refused() async {
        let repository = FakePhotoRepository()
        repository.refusedPhotos = ["a"]
        let result = await PhotoRemover(repository: repository, batchLimit: 2).remove(["c", "b", "a"], from: "h1")
        #expect(result == PhotoRemoveResult(removed: ["c", "b"], failed: ["a"]))
        #expect(photoRemoveMessage(result) == "2 of 3 taken off. Try again for the rest.")
    }

    @Test("a batch with no answer is left to the offline queue")
    func pending() async {
        let repository = FakePhotoRepository()
        repository.hangingPhotos = ["b"]
        let result = await PhotoRemover(repository: repository, batchLimit: 2, timeoutSeconds: 0.05).remove(["c", "b", "a"], from: "h1")
        #expect(result == PhotoRemoveResult(removed: ["a"], pending: ["c", "b"]))
    }

    @Test("the same photo twice is taken off once; nothing chosen writes nothing")
    func duplicatesAndNothing() async {
        let repository = FakePhotoRepository()
        let remover = PhotoRemover(repository: repository)
        #expect(await remover.remove(["a", "a", "b"], from: "h1") == PhotoRemoveResult(removed: ["a", "b"]))
        #expect(await remover.remove([], from: "h1") == PhotoRemoveResult())
        #expect(repository.deletedBatches.get() == ["h1:a,b"])
    }
}
