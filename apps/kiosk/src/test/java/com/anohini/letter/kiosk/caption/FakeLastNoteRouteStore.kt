package com.anohini.letter.kiosk.caption

/** An in-memory [LastNoteRouteStore]: [saved] is what a restart would read; [writes] every save, in order. */
internal class FakeLastNoteRouteStore(var saved: WrittenNoteRoute? = null) : LastNoteRouteStore {
    val writes = mutableListOf<WrittenNoteRoute>()

    override fun load(): WrittenNoteRoute? = saved

    override fun save(route: WrittenNoteRoute) {
        saved = route
        writes += route
    }
}
