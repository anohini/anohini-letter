package com.anohini.letter.kiosk.ui

import android.os.SystemClock
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.brand
import com.anohini.letter.kiosk.room.AnoDirector
import com.anohini.letter.kiosk.room.AnoPlaylist
import com.anohini.letter.kiosk.room.NIGHT_CLIP
import com.anohini.letter.kiosk.room.PLAYBACK_CHECK_MILLIS
import com.anohini.letter.kiosk.room.ROOM_FADE_MILLIS
import com.anohini.letter.kiosk.room.RoomFade
import com.anohini.letter.kiosk.room.RoomScenes
import com.anohini.letter.kiosk.room.RoomScenesState
import com.anohini.letter.kiosk.room.RoomVideoSetup
import com.anohini.letter.kiosk.room.composite.PhotoCompositeEffect
import com.anohini.letter.kiosk.room.composite.WallFrameEffect
import com.anohini.letter.kiosk.room.RoomVideoFrame
import com.anohini.letter.kiosk.room.rawClipItems
import com.anohini.letter.kiosk.room.roomVideoFrame
import com.anohini.letter.kiosk.room.roomWall
import com.anohini.letter.kiosk.room.runRestTimer
import kotlinx.coroutines.delay

/**
 * Ano's room: silent clips played by [AnoPlaylist]. She mostly rests, still, on a pose
 * keyframe; the rest timer ([runRestTimer]) plays a short hold now and then, and
 * transitions between poses run back to back without a gap.
 * The video fits the width and sits at the bottom ([roomVideoFrame]); the space above
 * is the room's wall color, and a gradient from that color over the top of the video
 * hides the seam, so it reads as one continuous wall; the night room has its own dark
 * wall ([roomWall]). Should the night have no clips of its own, the day clips are dimmed
 * at night like the photos. [fade] fades the whole room through dark, so a cut is never
 * seen (the wall photo restored or taken down). Night and morning cut without it: the
 * [TextureView] keeps the last frame until the new clip's first frame is drawn. The wall,
 * the seam and the dim follow the theme's night, which is what the room shows
 * ([com.anohini.letter.kiosk.room.RoomNight.shownPhase]): it turns once the player has
 * drawn the first frame of the night's or the morning's cut ([AnoPlaylist] reports it in
 * [RoomVideoSetup.shownCut]), so the wall, the clock and the picture change together.
 *
 * The player lives while this is on screen: it pauses when the activity stops, resumes
 * when it starts, and is released when the room is replaced by the photos. Nothing plays
 * while the activity is stopped: a motion asked for meanwhile (Nihi's visit, a frame
 * change) waits on its first frame and plays once the room is back on screen. Its surface
 * ([RoomVideoSurface]) stays through a stop, so the frame on screen is still there when
 * the activity starts again. After a rotation it starts again from the director's state
 * (a rest shows the pose keyframe), and so does a new player (with a new surface) that
 * replaces one found stuck while the activity is started ([AnoPlaylist.stuck]: failed,
 * or standing still mid-clip), instead of leaving the room frozen.
 */
@Composable
fun AnoRoomVideo(director: AnoDirector, setup: RoomVideoSetup?, modifier: Modifier = Modifier, fade: RoomFade? = null) {
    val hasNightClips = remember(director) { director.graph.clipNamed(NIGHT_CLIP.name) != null }
    val wall = roomWall(night = MaterialTheme.brand.isNight, hasNightClips = hasNightClips)
    BoxWithConstraints(modifier = modifier.background(wall.color)) {
        val frame = roomVideoFrame(maxWidth.value, maxHeight.value)
        // The wall shows alone for the moment the effects take to load.
        val scenes = setup?.scenes?.collectAsState()?.value
        if (setup != null && scenes != null && scenes !is RoomScenesState.Loading) {
            // A stuck player is replaced: a new key, a new player and surface.
            var generation by remember { mutableIntStateOf(0) }
            key(generation) {
                RoomPlayer(
                    director = director,
                    setup = setup,
                    scenes = (scenes as? RoomScenesState.Ready)?.scenes,
                    frame = frame,
                    onStuck = { generation++ }
                )
            }
        }
        SeamGradient(frame = frame, wall = wall.color)
        if (wall.dimmed) NightDim()
        fade?.let { FadeThroughDark(it) }
    }
}

/** The fade through dark over the whole room (wall and video). */
@Composable
private fun FadeThroughDark(fade: RoomFade) {
    val dark by fade.dark.collectAsState()
    val alpha by animateFloatAsState(
        targetValue = if (dark) 1f else 0f,
        animationSpec = tween(ROOM_FADE_MILLIS.toInt()),
        label = "roomFade"
    )
    if (alpha > 0f) Box(modifier = Modifier.fillMaxSize().background(AnohiniColors.DeepIndigo.copy(alpha = alpha)))
}

@OptIn(UnstableApi::class)
@Composable
private fun RoomPlayer(director: AnoDirector, setup: RoomVideoSetup, scenes: RoomScenes?, frame: RoomVideoFrame, onStuck: () -> Unit) {
    val context = LocalContext.current
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            // The family photo in the wall frame: composited where the frame moves in the
            // video, drawn over the clips without it. Set before the playlist prepares.
            scenes?.let { setVideoEffects(listOf(PhotoCompositeEffect(it.composite), WallFrameEffect(it.wall))) }
        }
    }
    val playlist = remember(player) {
        AnoPlaylist(player, director, setup.stage, rawClipItems(context.packageName, setup.resolve), setup.shownCut)
    }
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
    // While the activity is started, a player that failed or stands still mid-clip is replaced.
    val stuck by rememberUpdatedState(onStuck)
    LaunchedEffect(playlist, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (!playlist.stuck(SystemClock.elapsedRealtime())) delay(PLAYBACK_CHECK_MILLIS)
            stuck()
        }
    }
    RoomVideoSurface(player = player, frame = frame)
}

/**
 * The video, drawn into a [TextureView] at [frame] (already the clip's shape; the
 * effects fit the video to the view's surface, a plain clip is scaled to the view).
 *
 * Not PlayerView's SurfaceView: its picture is a layer of its own that the system hides
 * (or destroys) while the activity is stopped (home, screen off), and on the device it
 * came back black: the paused rest frame was gone, and even a new clip stayed unseen
 * until a cut. A TextureView's surface lives as long as the view is attached and keeps
 * its last frame through a stop, so the player's output never changes while the room
 * is on screen. It draws nothing before the first frame: the wall shows, never a black box.
 */
@Composable
private fun RoomVideoSurface(player: Player, frame: RoomVideoFrame) {
    AndroidView(
        factory = { viewContext ->
            TextureView(viewContext).apply {
                // Taps belong to the screen (debug tap-to-caption), not to the video.
                isClickable = false
                isFocusable = false
                player.setVideoTextureView(this)
            }
        },
        onRelease = { player.clearVideoTextureView(it) },
        modifier = Modifier
            .offset(x = frame.left.dp, y = frame.top.dp)
            .size(width = frame.width.dp, height = frame.height.dp)
    )
}

/** Wall color fading into the top of the video, over the slight shadow under the cropped trim. */
@Composable
private fun SeamGradient(frame: RoomVideoFrame, wall: Color) {
    Box(
        modifier = Modifier
            .offset(x = frame.left.dp, y = frame.top.dp)
            .size(width = frame.width.dp, height = frame.seamHeight.dp)
            .background(Brush.verticalGradient(listOf(wall, Color.Transparent)))
    )
}
