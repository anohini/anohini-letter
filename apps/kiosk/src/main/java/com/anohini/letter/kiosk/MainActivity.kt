package com.anohini.letter.kiosk

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.AnohiniTheme
import com.anohini.letter.designsystem.CaptionRow
import com.anohini.letter.designsystem.ProcessingSource

/**
 * Home terminal (kiosk).
 *
 * Idle state is a photo frame: family photos fill the screen, with the clock and
 * a one-line family message overlaid. A black screen is never shown.
 * Motion (non-AI) triggers captioning; the caption model runs on-device first
 * (Firebase AI Logic, PREFER_ON_DEVICE) and the raw frame is discarded.
 *
 * Kiosk form: Lock Task only (startLockTask). No Device Owner provisioning,
 * so the same build runs on any stock device for judging.
 *
 * TODO(hackathon): camera pipeline, motion detection, caption generation,
 * Firestore upload, photo frame slideshow from synced FramePhotos.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            AnohiniTheme(kiosk = true) {
                KioskHomeScreen()
            }
        }
        // Pin the app for unattended use. Exits with the system pinning gesture + PIN.
        startLockTask()
    }
}

@Composable
private fun KioskHomeScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AnohiniColors.DeepIndigo)
    ) {
        // Photo frame layer: family photos will render here (placeholder gradient for now).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AnohiniColors.WarmIvory)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxSize(0.0f),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = "10:24",
                        style = MaterialTheme.typography.displayLarge,
                        color = AnohiniColors.DeepIndigo
                    )
                    Text(
                        text = "Monday, November 16 - Sunny, 18C",
                        style = MaterialTheme.typography.bodyLarge,
                        color = AnohiniColors.InkMuted
                    )
                }
            }
            // Latest caption, as the home itself would show it was written.
            CaptionRow(
                timeLabel = "07:05",
                text = "Woke up and did morning exercises in the living room.",
                source = ProcessingSource.ON_DEVICE
            )
        }
    }
}
