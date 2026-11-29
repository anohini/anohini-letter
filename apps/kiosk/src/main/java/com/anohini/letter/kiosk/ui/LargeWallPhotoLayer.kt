package com.anohini.letter.kiosk.ui

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.brand
import com.anohini.letter.kiosk.room.RoomVideoFrame
import com.anohini.letter.kiosk.room.frame.HungWallPhoto
import com.anohini.letter.kiosk.room.frame.LARGE_PHOTO_TIMEOUT_MILLIS
import com.anohini.letter.kiosk.room.frame.LargePhotoViewer
import com.anohini.letter.kiosk.room.frame.wallFrameArea
import kotlinx.coroutines.delay

/** TalkBack: the wall frame while a photo hangs (owner, 2026-11-29). */
internal const val WALL_FRAME_PHOTO_LABEL = "Photo from the family, tap to see it large"

/** TalkBack: the photo shown large, and its close button. */
internal const val LARGE_PHOTO_LABEL = "Photo from the family, shown large"
internal const val LARGE_PHOTO_CLOSE_LABEL = "Close the photo"

private const val LARGE_PHOTO_FADE_MILLIS = 300

/** At night the photo shown large is veiled like the room's photos (only its own pixels, not the backdrop again). */
private val NIGHT_PHOTO_VEIL = ColorFilter.tint(AnohiniColors.DeepIndigo.copy(alpha = NIGHT_PHOTO_DIM_ALPHA), BlendMode.SrcAtop)

/** Decodes a wall photo whole for a screen of `widthPx` x `heightPx`; null if it cannot be. */
typealias LargeWallPhotoDecoder = suspend (photoId: String, widthPx: Int, heightPx: Int) -> Bitmap?

/**
 * What Ano's room needs to show the wall photo large: the photo that hangs now ([hung];
 * null: none, so the frame takes no tap) and how to decode a photo whole ([decode]).
 */
class LargeWallPhoto(val hung: HungWallPhoto?, val decode: LargeWallPhotoDecoder)

/** The large view's state in the room ([LargePhotoViewer]), on the monotonic clock [now]. */
@Stable
internal class LargePhotoState(private val now: () -> Long) {
    var viewer by mutableStateOf(LargePhotoViewer())
        private set

    fun open(hungPhotoId: String?) {
        viewer = viewer.open(hungPhotoId, now())
    }

    fun pressed() {
        viewer = viewer.pressed(now())
    }

    fun released() {
        viewer = viewer.released(now())
    }

    fun close() {
        viewer = viewer.closed()
    }

    fun follow(hungPhotoId: String?) {
        viewer = viewer.following(hungPhotoId)
    }

    fun expire() {
        viewer = viewer.at(now())
    }

    fun millisUntil(atMillis: Long): Long = (atMillis - now()).coerceAtLeast(0L)
}

/**
 * The large view's state for the room: it follows the wall (closed once [hungPhotoId] is no
 * longer the photo it shows) and closes by itself [LARGE_PHOTO_TIMEOUT_MILLIS] after the
 * last touch (never while a finger is on it).
 */
@Composable
internal fun rememberLargePhotoState(hungPhotoId: String?): LargePhotoState {
    val state = remember { LargePhotoState(SystemClock::uptimeMillis) }
    LaunchedEffect(hungPhotoId) { state.follow(hungPhotoId) }
    val closesAt = state.viewer.closesAtMillis
    LaunchedEffect(closesAt) {
        if (closesAt != null) {
            delay(state.millisUntil(closesAt))
            state.expire()
        }
    }
    return state
}

/**
 * The wall frame's area ([wallFrameArea] of the room's [video], in dp) while a photo hangs:
 * a tap there shows the photo large. It takes the tap, so debug builds do not caption on it
 * and the menu stays shut. TalkBack: [WALL_FRAME_PHOTO_LABEL]. Put it in the room's
 * container above the video and under the menu layer.
 */
@Composable
internal fun WallFrameTapArea(video: RoomVideoFrame, onOpen: () -> Unit) {
    val area = wallFrameArea(video)
    Box(
        modifier = Modifier
            .offset(x = area.left.dp, y = area.top.dp)
            .size(width = area.width.dp, height = area.height.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onOpen)
            .semantics { contentDescription = WALL_FRAME_PHOTO_LABEL }
    )
}

/**
 * The wall photo shown large over the whole room while [state] is open on [hung] (the room
 * plays on underneath); it fades in and out. Its close button and Back close it. Put it last
 * in the room's container, over the clock and the menu button.
 */
@Composable
internal fun LargeWallPhotoOverlay(state: LargePhotoState, hung: HungWallPhoto?, decode: LargeWallPhotoDecoder) {
    val shown = hung?.takeIf { it.id == state.viewer.photoId }
    BackHandler(enabled = shown != null) { state.close() }
    Crossfade(targetState = shown, animationSpec = tween(LARGE_PHOTO_FADE_MILLIS), label = "largeWallPhoto") { photo ->
        photo?.let { LargeWallPhotoLayer(it, decode, onPress = state::pressed, onRelease = state::released, onClose = state::close) }
    }
}

/**
 * The photo whole, fitted to the screen (inside the system bars and cutout) over a blurred
 * copy of itself ([PhotoBackdrop], as on the photo-frame screen), with the family's words
 * under it on the room's felt card ([RoomWordsCard]) when it has words. Two fingers or a
 * double tap zoom the photo within its own area ([ZoomablePhoto]); the words card stays as
 * it is, never covered. The round felt close button sits at the top right, over the photo
 * ([FeltCloseButton]: [LARGE_PHOTO_CLOSE_LABEL]); a single tap on the photo does not close it.
 * At night the photo and its backdrop are veiled like the room's photos (the card and the
 * button dim themselves). Any touch holds the timeout until it is lifted. The view takes
 * every touch, so nothing in the room under it reacts. Family photos are shown, never
 * described.
 */
@Composable
private fun LargeWallPhotoLayer(
    photo: HungWallPhoto,
    decode: LargeWallPhotoDecoder,
    onPress: () -> Unit,
    onRelease: () -> Unit,
    onClose: () -> Unit
) {
    val press by rememberUpdatedState(onPress)
    val release by rememberUpdatedState(onRelease)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(AnohiniColors.DeepIndigo)
            .whileTouched(onPress = { press() }, onRelease = { release() })
            .keepingTouches()
            .semantics { contentDescription = LARGE_PHOTO_LABEL }
    ) {
        val image = rememberLargePhoto(photo.id, constraints.maxWidth, constraints.maxHeight, decode)
        val night = MaterialTheme.brand.isNight
        image?.let { PhotoBackdrop(it) }
        if (night) NightDim()
        Column(
            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                image?.let {
                    ZoomablePhoto(bitmap = it, colorFilter = if (night) NIGHT_PHOTO_VEIL else null, modifier = Modifier.fillMaxSize())
                }
            }
            photo.words?.let { words ->
                RoomWordsCard(
                    message = words,
                    modifier = Modifier.padding(ROOM_OUTER_PADDING).widthIn(max = ROOM_CARD_MAX_WIDTH).fillMaxWidth()
                )
            }
        }
        // Where the room's menu button is, inside the status bar and cutout.
        FeltCloseButton(
            onClick = onClose,
            description = LARGE_PHOTO_CLOSE_LABEL,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(topContentInsets())
                .padding(ROOM_OUTER_PADDING)
        )
    }
}

/**
 * Watches (never takes) every touch on it: [onPress] when the first finger goes down,
 * [onRelease] once the last is lifted, the touch is cancelled, or the view goes away.
 */
private fun Modifier.whileTouched(onPress: () -> Unit, onRelease: () -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onPress()
            try {
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                } while (event.changes.any { it.pressed })
            } finally {
                onRelease()
            }
        }
    }

/**
 * Takes every touch that what is inside (the zoom, the close button) leaves, after them, so
 * the room under the view never gets it (in debug builds a tap there would caption).
 */
private fun Modifier.keepingTouches(): Modifier =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent().changes.forEach { it.consume() }
            }
        }
    }

/** [id] decoded whole for a screen of [widthPx] x [heightPx], off the main thread; null while decoding or if it cannot be. */
@Composable
private fun rememberLargePhoto(id: String, widthPx: Int, heightPx: Int, decode: LargeWallPhotoDecoder): ImageBitmap? {
    val latestDecode by rememberUpdatedState(decode)
    val image by produceState<ImageBitmap?>(initialValue = null, id, widthPx, heightPx) {
        value = latestDecode(id, widthPx, heightPx)?.asImageBitmap()
    }
    return image
}
