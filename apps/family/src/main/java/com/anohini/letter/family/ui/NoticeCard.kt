package com.anohini.letter.family.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.anohini.letter.core.AnomalyNotice
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.Felt
import com.anohini.letter.designsystem.FeltPatch
import com.anohini.letter.designsystem.FeltShape
import com.anohini.letter.family.notices.noticeTimeLabel
import java.time.ZoneId

private const val TAG = "FamilyNotice"

/** The Notice red laid over the ivory felt: the texture still shows a little through it. */
private const val NOTICE_FELT_ALPHA = 0.92f

/** The notice patch's felt colour (over the ivory felt); ivory words on it meet AA (LetterFeltTest). */
val NoticeFelt: Color = AnohiniColors.Notice.copy(alpha = NOTICE_FELT_ALPHA)

private val NOTICE_CORNER = 18.dp
private val NOTICE_ELEVATION = 3.dp
private val NOTICE_PADDING_START = 20.dp
private val NOTICE_PADDING_END = 12.dp
private val NOTICE_PADDING_VERTICAL = 14.dp
private val NOTICE_GAP = 12.dp

/**
 * A notice from home (MVP: late wake-up): a small felt patch in the Notice red (reserved for
 * notices), stitched in ivory thread, with the kiosk's one line and a "Call" pill that opens
 * the phone's dialer. TalkBack hears when it was noticed too.
 */
@Composable
fun NoticePatch(notice: AnomalyNotice, nowMillis: Long, zone: ZoneId, onCall: () -> Unit, modifier: Modifier = Modifier) {
    val spoken = "Notice, ${noticeTimeLabel(notice.detectedAtMillis, nowMillis, zone)}. ${notice.message}"
    FeltPatch(
        felt = Felt.IVORY,
        shape = FeltShape(NOTICE_CORNER),
        elevation = NOTICE_ELEVATION,
        stitched = true,
        stitchColor = AnohiniColors.WarmIvory,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.matchParentSize().background(NoticeFelt))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = NOTICE_PADDING_START, end = NOTICE_PADDING_END, top = NOTICE_PADDING_VERTICAL, bottom = NOTICE_PADDING_VERTICAL),
            horizontalArrangement = Arrangement.spacedBy(NOTICE_GAP),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = notice.message,
                style = MaterialTheme.typography.bodyMedium,
                color = AnohiniColors.WarmIvory,
                modifier = Modifier.weight(1f).semantics { contentDescription = spoken }
            )
            LetterIconPill(icon = Icons.Rounded.Call, label = "Call", onClick = onCall)
        }
    }
}

/**
 * Opens the phone's dialer with no number filled in (the app keeps no phone numbers); the
 * family picks the person from their own contacts. False when the phone has no dialer.
 */
fun openDialer(context: Context): Boolean =
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL))
        true
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "No dialer on this phone", e)
        false
    }
