package com.anohini.letter.kiosk.room.frame

/** An in-memory [HungPhotoStore]: [saved] is what a restart would read; [writes] every save, in order. */
internal class FakeHungPhotoStore(var saved: String? = null) : HungPhotoStore {
    val writes = mutableListOf<String?>()

    override fun load(): String? = saved

    override fun save(photoId: String?) {
        saved = photoId
        writes += photoId
    }
}
