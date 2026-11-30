package com.anohini.letter.family

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.anohini.letter.designsystem.AnohiniTheme
import com.anohini.letter.family.ui.ProvideFamilyFelt
import com.anohini.letter.family.ui.ReadyScreens
import com.anohini.letter.family.ui.StartingScreen
import com.anohini.letter.family.ui.StartupFailedScreen

private const val TAG = "FamilyMainActivity"

/**
 * Family app (owner, 2026-11-29: every home at a glance). Pairs with one or more home
 * terminals using their 6-digit codes (one anonymous uid; the homes, their names and phone
 * numbers stay on this phone), then opens on Home: today's date, one felt card per home
 * (today's letter as Ano's picture or its first lines, or the envelope before it comes; a
 * notice on top with "Call"), and the gold "Send". A card opens the home's day: the letter on
 * paper with earlier days behind it, "Call", today's moments, the photo on her frame (every
 * photo sent to her behind "12 >") and the weekly digest. Every letter and note carries its
 * route (gold on the home terminal, silver in the cloud). Cut from the kiosk room's felt,
 * with as few words as possible.
 *
 * Debug builds: `--es demo homes|one|states|waiting|pairing` (and `--es demoScreen
 * detail|photos|sheet|call|send|people|addperson|person|add`) show made-up homes without Firebase.
 *
 * TODO(hackathon): FCM notices.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: FamilyViewModel by viewModels {
        viewModelFactory {
            initializer {
                val demo = demoSetup(applicationContext, intent)
                FamilyViewModel(
                    services = demo?.services ?: liveServices(applicationContext),
                    preset = demo?.preset,
                    onFailure = { message, error -> Log.w(TAG, message, error) }
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // The felt reaches under the bars; their icons stay dark on the ivory.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        setContent {
            // Always the day (ivory) theme. The felt textures are decoded once for every screen.
            AnohiniTheme {
                ProvideFamilyFelt {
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
        is FamilyUiState.Ready -> ReadyScreens(current, viewModel)
    }
}
