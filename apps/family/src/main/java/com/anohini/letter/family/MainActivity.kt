package com.anohini.letter.family

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.anohini.letter.designsystem.AnohiniTheme
import com.anohini.letter.designsystem.ProvideFeltTextures
import com.anohini.letter.family.digest.DigestFlow
import com.anohini.letter.family.digest.FirestoreDigestRepository
import com.anohini.letter.family.digest.GeminiDigestWriter
import com.anohini.letter.family.household.FirebaseFamilyAuth
import com.anohini.letter.family.household.FirestorePairingRepository
import com.anohini.letter.family.household.PrefsFamilyHouseholdStore
import com.anohini.letter.family.letters.FirestoreLetterFeed
import com.anohini.letter.family.notices.FirestoreNoticeFeed
import com.anohini.letter.family.photos.AndroidPhotoEncoder
import com.anohini.letter.family.photos.FirestorePhotoRepository
import com.anohini.letter.family.photos.PhotoSender
import com.anohini.letter.family.photos.PrefsSenderNameStore
import com.anohini.letter.family.session.PairingFlow
import com.anohini.letter.family.session.StartupFlow
import com.anohini.letter.family.timeline.FirestoreCaptionFeed
import com.anohini.letter.family.ui.PairingScreen
import com.anohini.letter.family.ui.StartingScreen
import com.anohini.letter.family.ui.StartupFailedScreen
import com.anohini.letter.family.ui.TimelineCallbacks
import com.anohini.letter.family.ui.TodayScreen

private const val TAG = "FamilyMainActivity"

/**
 * Family app.
 *
 * Pairs with the home terminal using its 6-digit code (anonymous sign-in), then opens on
 * TODAY (docs/experience.md section 8): Ano's daily letter as the hero (swipe for earlier
 * days), this morning's wake-up time, up to three of today's notes, the frame with "Send"
 * (words and photos back to the home frame), and one "All notes" fold with the rest of
 * today's notes and the weekly digest (written in the cloud from caption text). A notice
 * from the last 24 hours sits on top. Every letter and note carries its route (gold on the
 * home terminal, silver in the cloud). Everything is cut from the kiosk room's felt
 * (shared/designsystem), with as few words as possible and no headings.
 *
 * TODO(hackathon): FCM notices, MediaStore incremental scan, ML Kit face/label
 * pre-filter for photo auto-selection.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: FamilyViewModel by viewModels {
        viewModelFactory {
            initializer {
                val auth = FirebaseFamilyAuth()
                val repository = FirestorePairingRepository()
                val store = PrefsFamilyHouseholdStore(applicationContext)
                val photos = FirestorePhotoRepository(auth)
                FamilyViewModel(
                    startup = StartupFlow(auth, repository, store),
                    pairing = PairingFlow(auth, repository, store),
                    feed = FirestoreCaptionFeed(),
                    services = TimelineServices(
                        notices = FirestoreNoticeFeed(),
                        letters = FirestoreLetterFeed(),
                        photos = photos,
                        photoSender = PhotoSender(AndroidPhotoEncoder(applicationContext), photos),
                        digest = DigestFlow(FirestoreDigestRepository(auth), GeminiDigestWriter()),
                        senderName = PrefsSenderNameStore(applicationContext)
                    ),
                    onFailure = { message, error -> Log.w(TAG, message, error) }
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // Always the day (ivory) theme. The felt textures are decoded once for every screen.
            AnohiniTheme {
                ProvideFeltTextures {
                    FamilyRoute(viewModel)
                }
            }
        }
    }
}

@Composable
private fun FamilyRoute(viewModel: FamilyViewModel) {
    val state by viewModel.state.collectAsState()
    when (val current = state) {
        FamilyUiState.Starting -> StartingScreen()
        is FamilyUiState.StartupFailed -> StartupFailedScreen(current.message, onRetry = viewModel::retryStartup)
        is FamilyUiState.Pairing -> PairingScreen(
            state = current,
            onCodeChanged = viewModel::onCodeChanged,
            onPair = viewModel::onPairClicked
        )
        is FamilyUiState.Timeline -> TodayScreen(
            state = current,
            callbacks = TimelineCallbacks(
                onPhotoMessageChanged = viewModel::onPhotoMessageChanged,
                onPhotoNameChanged = viewModel::onPhotoNameChanged,
                onPhotosPicked = viewModel::onPhotosPicked,
                onDeletePhoto = viewModel::onDeletePhoto,
                onWriteDigest = viewModel::onWriteDigest,
                onRetryDigest = viewModel::onRetryDigest
            )
        )
    }
}
