package com.anohini.letter.kiosk.ui

import android.graphics.Color as AndroidColor
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.anohini.letter.designsystem.brand
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPlaylist
import com.anohini.letter.kiosk.room.ROOM_WALL_COLOR
import com.anohini.letter.kiosk.room.RoomVideoFrame
import com.anohini.letter.kiosk.room.roomVideoFrame
import com.anohini.letter.kiosk.room.runRestTimer

/**
 * Ano's room: silent clips played by [AnoPlaylist]. She mostly rests, still, on a pose
 * keyframe; the rest timer ([runRestTimer]) plays a short hold now and then, and
 * transitions between poses run back to back without a gap.
 * The video fits the width and sits at the bottom ([roomVideoFrame]); the space above
 * is the room's wall color, and a gradient from that color over the top of the video
 * hides the seam, so it reads as one continuous wall. Dimmed at night like the photos.
 *
 * The player lives while this is on screen: it pauses when the activity stops, resumes
 * when it starts, and is released when the room is replaced by the photos. After a
 * rotation it starts again from the director's state (a rest shows the pose keyframe).
 */
@Composable
fun AnoRoomVideo(director: AnoDirector, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier = modifier.background(ROOM_WALL_COLOR)) {
        val frame = roomVideoFrame(maxWidth.value, maxHeight.value)
        RoomPlayer(director = director, frame = frame)
        SeamGradient(frame = frame)
        if (MaterialTheme.brand.isNight) NightDim()
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun RoomPlayer(director: AnoDirector, frame: RoomVideoFrame) {
    val context = LocalContext.current
    val player = remember { ExoPlayer.Builder(context).build() }
    val playlist = remember(player) { AnoPlaylist(player, director, context.packageName) }
    // Declared before the lifecycle effect, so it is disposed after it: pause, then release.
    DisposableEffect(playlist) {
        playlist.start()
        onDispose {
            playlist.stop()
            player.release()
        }
    }
    // A request changes the queued clip while the current one keeps playing.
    LaunchedEffect(playlist) { director.state.collect { playlist.sync() } }
    LifecycleStartEffect(playlist) {
        playlist.resume()
        onStopOrDispose { playlist.pause() }
    }
    // Now and then a little motion while she rests; paused while the activity is stopped.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(director, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { director.runRestTimer() }
    }
    AndroidView(
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                useController = false
                // The view is already sized to the clip's shape ([roomVideoFrame]).
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                // The wall shows until the first frame; never a black box.
                setShutterBackgroundColor(AndroidColor.TRANSPARENT)
                setKeepContentOnPlayerReset(true)
                // Taps belong to the screen (debug tap-to-caption), not to the video.
                isClickable = false
                isFocusable = false
                this.player = player
            }
        },
        onRelease = { it.player = null },
        modifier = Modifier
            .offset(x = frame.left.dp, y = frame.top.dp)
            .size(width = frame.width.dp, height = frame.height.dp)
    )
}

/** Wall color fading into the top of the video, over the slight shadow under the cropped trim. */
@Composable
private fun SeamGradient(frame: RoomVideoFrame) {
    Box(
        modifier = Modifier
            .offset(x = frame.left.dp, y = frame.top.dp)
            .size(width = frame.width.dp, height = frame.seamHeight.dp)
            .background(Brush.verticalGradient(listOf(ROOM_WALL_COLOR, Color.Transparent)))
    )
}
