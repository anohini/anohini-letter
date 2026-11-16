package com.anohini.letter.family

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.anohini.letter.designsystem.AnohiniColors
import com.anohini.letter.designsystem.AnohiniTheme
import com.anohini.letter.designsystem.CaptionRow
import com.anohini.letter.designsystem.LetterCard
import com.anohini.letter.designsystem.ProcessingSource

/**
 * Family app.
 *
 * Reads the day at home as a timeline of captions (letters from home), shows
 * anomaly notices, the weekly digest, and runs on-device photo selection:
 * first scan covers the last month of the family member's own library;
 * later scans are incremental (only media added since the last scan).
 * Selected photos are uploaded for the home photo frame - photos are the
 * family's letters back.
 *
 * TODO(hackathon): Firestore timeline, FCM notices, MediaStore incremental scan,
 * ML Kit face/label pre-filter, Storage upload, digest view.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AnohiniTheme {
                FamilyHomeScreen()
            }
        }
    }
}

@Composable
private fun FamilyHomeScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AnohiniColors.WarmIvory)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Anohini Letter",
            style = MaterialTheme.typography.headlineLarge,
            color = AnohiniColors.DeepIndigo
        )
        Text(
            text = "Today at home",
            style = MaterialTheme.typography.titleLarge,
            color = AnohiniColors.InkMuted
        )
        CaptionRow(
            timeLabel = "07:05",
            text = "Woke up and did morning exercises in the living room.",
            source = ProcessingSource.ON_DEVICE
        )
        CaptionRow(
            timeLabel = "12:10",
            text = "Having lunch at the table.",
            source = ProcessingSource.ON_DEVICE
        )
        CaptionRow(
            timeLabel = "15:40",
            text = "Watering plants on the balcony.",
            source = ProcessingSource.IN_CLOUD
        )
        LetterCard {
            Text(
                text = "Photos for home",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "12 photos selected on this phone and sent to the frame. " +
                    "Next check looks only at photos added since the last scan.",
                style = MaterialTheme.typography.bodyMedium,
                color = AnohiniColors.InkMuted
            )
        }
    }
}
