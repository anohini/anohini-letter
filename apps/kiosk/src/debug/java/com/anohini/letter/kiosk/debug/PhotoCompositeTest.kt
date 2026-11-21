package com.anohini.letter.kiosk.debug

import android.content.ContentResolver
import android.content.Context
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.anohini.letter.kiosk.R
import com.anohini.letter.kiosk.room.ROOM_WALL_COLOR
import com.anohini.letter.kiosk.room.RoomVideoFrame
import com.anohini.letter.kiosk.room.composite.ClipTimeline
import com.anohini.letter.kiosk.room.composite.PhotoCompositeEffect
import com.anohini.letter.kiosk.room.composite.PhotoCompositeScene
import com.anohini.letter.kiosk.room.composite.PhotoQuadTable
import com.anohini.letter.kiosk.room.composite.RoomFeed
import com.anohini.letter.kiosk.room.composite.RoomFrame
import com.anohini.letter.kiosk.room.composite.RoomFrames
import com.anohini.letter.kiosk.room.composite.TimelineClip
import com.anohini.letter.kiosk.room.composite.parsePhotoQuads
import com.anohini.letter.kiosk.room.roomVideoFrame
import com.anohini.letter.kiosk.ui.WallPhotoOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val TAG = "PhotoCompositeTest"
private const val QUADS_ASSET = "ano_photo_quads.csv"

/** Shown at the end: the static wall overlay on a still frame, to check it lands on the grey. */
private const val STILL_CHECK_MILLIS = 4_000L
private const val STILL_CLIP_INDEX = 1
private const val STILL_CLIP = "ano_r16a_hold"

/** The r16 photo-show clips, in play order: landscape lift, hold, lower; then portrait. */
private val TEST_CLIPS = listOf(
    "ano_d_to_r16a" to R.raw.ano_d_to_r16a,
    "ano_r16a_hold" to R.raw.ano_r16a_hold,
    "ano_r16a_to_d" to R.raw.ano_r16a_to_d,
    "ano_d_to_r16b" to R.raw.ano_d_to_r16b,
    "ano_r16b_hold" to R.raw.ano_r16b_hold,
    "ano_r16b_to_d" to R.raw.ano_r16b_to_d
)

private val PRINT_ASPECTS = mapOf(
    "ano_d_to_r16a" to 4f / 3f, "ano_r16a_hold" to 4f / 3f, "ano_r16a_to_d" to 4f / 3f,
    "ano_d_to_r16b" to 3f / 4f, "ano_r16b_hold" to 3f / 4f, "ano_r16b_to_d" to 3f / 4f
)

/**
 * Debug only: plays the r16 clips once, gapless, with a test pattern composited into the
 * print ([PhotoCompositeEffect]), then shows the static [WallPhotoOverlay] on a still of
 * the hold clip for a few seconds, then closes. A tap closes it at any time. Never uses
 * a family photo.
 */
@Composable
internal fun PhotoCompositeTest(onDone: () -> Unit) {
    val context = LocalContext.current
    val table by produceState<PhotoQuadTable?>(null) { value = loadQuads(context) }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ROOM_WALL_COLOR)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDone)
    ) {
        val frame = roomVideoFrame(maxWidth.value, maxHeight.value)
        table?.let { TestPlayer(it, frame, onDone) }
        Text("Photo composite test - tap to close", modifier = Modifier.padding(24.dp))
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TestPlayer(table: PhotoQuadTable, frame: RoomVideoFrame, onDone: () -> Unit) {
    val context = LocalContext.current
    val pattern = remember { testPattern() }
    val scene = remember(table) {
        val timeline = ClipTimeline(TEST_CLIPS.map { (name, _) -> TimelineClip(name, table.frameCount(name)) })
        val feed = object : RoomFeed {
            override val anchorId = 0
            override fun at(elapsedUs: Long) = timeline.frameAt(elapsedUs)?.let { RoomFrame(it.clip, it.index, pattern, null, false) }
        }
        val frames = RoomFrames { feed }
        PhotoCompositeScene(table, frames, PRINT_ASPECTS)
    }
    var stillCheck by remember { mutableStateOf(false) }
    val player = remember(scene) { testPlayer(context, scene) { stillCheck = true } }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(stillCheck) {
        if (!stillCheck) return@LaunchedEffect
        scene.enabled = false
        player.playWhenReady = false
        player.seekTo(STILL_CLIP_INDEX, 0L)
        delay(STILL_CHECK_MILLIS)
        onDone()
    }
    AndroidView(
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setShutterBackgroundColor(AndroidColor.TRANSPARENT)
                isClickable = false
                this.player = player
            }
        },
        onRelease = { it.player = null },
        modifier = Modifier.offset(x = frame.left.dp, y = frame.top.dp).size(width = frame.width.dp, height = frame.height.dp)
    )
    val still = table.frame(STILL_CLIP, 0)
    if (stillCheck && still != null) {
        WallPhotoOverlay(photo = remember { pattern.asImageBitmap() }, quad = still.quad, frame = frame, modifier = Modifier.fillMaxSize())
    }
}

@OptIn(UnstableApi::class)
private fun testPlayer(context: Context, scene: PhotoCompositeScene, onEnded: () -> Unit): ExoPlayer =
    ExoPlayer.Builder(context).build().apply {
        volume = 0f
        setVideoEffects(listOf(PhotoCompositeEffect(scene)))
        setMediaItems(TEST_CLIPS.map { (name, resource) -> mediaItem(context.packageName, name, resource) })
        addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) onEnded()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                Log.d(TAG, "Player at ${mediaItem?.mediaId}")
            }
        })
        playWhenReady = true
        prepare()
    }

private fun mediaItem(packageName: String, name: String, resource: Int): MediaItem {
    val uri = Uri.Builder()
        .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
        .authority(packageName)
        .appendPath(resource.toString())
        .build()
    return MediaItem.Builder().setUri(uri).setMediaId(name).build()
}

private suspend fun loadQuads(context: Context): PhotoQuadTable? = withContext(Dispatchers.IO) {
    try {
        parsePhotoQuads(context.assets.open(QUADS_ASSET).bufferedReader().use { it.readText() })
    } catch (e: Exception) {
        Log.w(TAG, "Photo quads could not be loaded", e)
        null
    }
}
