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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.anohini.letter.kiosk.room.AnoClip
import com.anohini.letter.kiosk.room.AnoClipGraph
import com.anohini.letter.kiosk.room.AnoClipResources
import com.anohini.letter.kiosk.room.ROOM_WALL_COLOR
import com.anohini.letter.kiosk.room.RoomScenes
import com.anohini.letter.kiosk.room.RoomStage
import com.anohini.letter.kiosk.room.RoomVideoFrame
import com.anohini.letter.kiosk.room.composite.PhotoCompositeEffect
import com.anohini.letter.kiosk.room.composite.WallFrameEffect
import com.anohini.letter.kiosk.room.frame.WallFrame
import com.anohini.letter.kiosk.room.frame.WallFrameClips
import com.anohini.letter.kiosk.room.loadRoomScenes
import com.anohini.letter.kiosk.room.roomVideoFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val TAG = "WallFrameTest"
private const val END_HOLD_MILLIS = 3_000L
private const val PICTURE_ID = "placeholder-day"

/**
 * The motion-2 hang flow, then the static overlay: she walks out (no frame), carries the
 * frame in and hangs it, sits down (the photo composited onto the moving frame), then
 * the walk-out clip again with the hung frame as the static overlay (she stands up in
 * front of it). Gapless, so the switch from the hang clip's end to the overlay is seen.
 */
private val TEST_CLIPS = listOf("ano_d_to_r09b", "ano_r09b_to_r18c", "ano_r18c_to_r19", "ano_d_to_r09b")

/**
 * Debug only: the wall-frame test with a drawn placeholder landscape (never a family
 * photo), through the room's own stage and effects. Closes a few seconds after the last
 * clip, or on a tap.
 */
@Composable
internal fun WallFrameTest(onDone: () -> Unit) {
    val context = LocalContext.current
    val setup by produceState<Pair<List<AnoClip>, RoomScenes>?>(null) { value = loadTest(context) }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ROOM_WALL_COLOR)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDone)
    ) {
        val frame = roomVideoFrame(maxWidth.value, maxHeight.value)
        setup?.let { (clips, scenes) -> TestPlayer(clips, scenes, frame, onDone) }
        Text("Wall frame test - tap to close", modifier = Modifier.padding(24.dp))
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TestPlayer(clips: List<AnoClip>, scenes: RoomScenes, frame: RoomVideoFrame, onDone: () -> Unit) {
    val context = LocalContext.current
    var ended by remember { mutableStateOf(false) }
    val player = remember(scenes) { testPlayer(context, clips, scenes) { ended = true } }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(ended) {
        if (!ended) return@LaunchedEffect
        delay(END_HOLD_MILLIS)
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
}

@OptIn(UnstableApi::class)
private fun testPlayer(context: Context, clips: List<AnoClip>, scenes: RoomScenes, onEnded: () -> Unit): ExoPlayer {
    val resources = AnoClipResources(context)
    return ExoPlayer.Builder(context).build().apply {
        volume = 0f
        setVideoEffects(listOf(PhotoCompositeEffect(scenes.composite), WallFrameEffect(scenes.wall)))
        setMediaItems(clips.mapNotNull { clip -> resources.resolve(clip.name)?.let { mediaItem(context.packageName, clip.name, it) } })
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
}

private fun mediaItem(packageName: String, name: String, resource: Int): MediaItem {
    val uri = Uri.Builder()
        .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
        .authority(packageName)
        .appendPath(resource.toString())
        .build()
    return MediaItem.Builder().setUri(uri).setMediaId(name).build()
}

/** The test's stage (the fixed sequence, the placeholder carried in) and the room's effects on it. */
private suspend fun loadTest(context: Context): Pair<List<AnoClip>, RoomScenes>? = withContext(Dispatchers.IO) {
    val clips = TEST_CLIPS.mapNotNull(AnoClipGraph::clipNamed)
    val stage = RoomStage(WallFrameClips.motion2(AnoClipGraph)).apply {
        incoming = PICTURE_ID
        photos = mapOf(PICTURE_ID to placeholderLandscape())
        anchor(clips, 0L, WallFrame())
    }
    loadRoomScenes(context, stage)?.let { clips to it }
        ?: null.also { Log.w(TAG, "Wall frame test material could not be loaded") }
}
