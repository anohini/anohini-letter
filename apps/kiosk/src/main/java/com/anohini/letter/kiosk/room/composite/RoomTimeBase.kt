package com.anohini.letter.kiosk.room.composite

/**
 * Maps a GL effect's video frames to the room's clips (GL thread). The player's frame
 * times do not reliably restart at zero when it seeks, so time zero is the first frame
 * after the effect was flushed for a new sequence: every seek flushes the effects, and
 * the playlist publishes the new sequence before it seeks.
 *
 * The sequence is captured when the effect is built and at each flush (not when a frame
 * is drawn), so a frame of the old sequence still in the pipeline can never become time
 * zero of the new one. Until the flush comes, a newer sequence is ignored and frames map
 * with the old one; updates of the same sequence (a clip queued, played ones dropped)
 * apply at once. A flush within the same sequence (the player re-buffering when a queued
 * clip is replaced) keeps the origin: times go on.
 */
class RoomTimeBase(initial: RoomFeed) {
    private var armed: RoomFeed? = initial
    private var feed: RoomFeed = initial
    private var originUs = 0L

    /** The effect was flushed; [latest] is the room's latest published feed. */
    fun onFlush(latest: RoomFeed) {
        if (armed != null || latest.anchorId != feed.anchorId) armed = latest
    }

    /** The room frame of the video frame at [presentationTimeUs]; [latest] is the room's latest published feed. */
    fun frameAt(presentationTimeUs: Long, latest: RoomFeed): RoomFrame? {
        val starting = armed
        if (starting != null) {
            feed = starting
            originUs = presentationTimeUs
            armed = null
        }
        if (latest.anchorId == feed.anchorId) feed = latest
        return feed.at(presentationTimeUs - originUs)
    }
}
