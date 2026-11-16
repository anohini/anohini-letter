package com.anohini.letter.verify

import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.firebase.Firebase
import com.google.firebase.ai.InferenceMode
import com.google.firebase.ai.OnDeviceConfig
import com.google.firebase.ai.OnDeviceModelOption
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.content
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Minimal verification app for Anohini Letter.
 *
 * Pick a photo and run an on-device caption via Firebase AI Logic hybrid
 * inference. Both buttons use ONLY_ON_DEVICE so a cloud fallback can never
 * masquerade as on-device processing:
 *  - PREVIEW: latest preview on-device model (Nano 4 family where AICore provides it)
 *  - STABLE: latest stable on-device model (Nano 3 / Nano 2 family)
 *
 * Pass criteria:
 *  1. A caption is returned and inferenceSource reads ON_DEVICE.
 *  2. The same result is returned in airplane mode (fully on-device).
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { VerifyScreen() } }
    }
}

private const val CLOUD_MODEL = "gemini-2.5-flash" // required to build the model; unused under ONLY_ON_DEVICE
private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

private const val PROMPT =
    "Describe this indoor scene in one short sentence for a family care timeline. " +
        "Do not assert: phrase it as what the person seems to be doing. " +
        "Do not guess names or ages."

@OptIn(PublicPreviewAPI::class)
@Composable
private fun VerifyScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var status by remember { mutableStateOf("Pick a photo to start.") }
    var running by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> imageUri = uri }

    fun runCaption(option: OnDeviceModelOption, label: String) {
        val uri = imageUri ?: run { status = "Pick a photo first."; return }
        scope.launch {
            running = true
            status = "Running $label on-device..."
            try {
                val bitmap = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it)
                } ?: error("Could not read the image.")

                val startedAt = System.nanoTime()

                val model = Firebase.ai(backend = GenerativeBackend.googleAI())
                    .generativeModel(
                        modelName = CLOUD_MODEL,
                        onDeviceConfig = OnDeviceConfig(
                            mode = InferenceMode.ONLY_ON_DEVICE,
                            modelOption = option
                        )
                    )
                val response = model.generateContent(
                    content {
                        image(bitmap)
                        text(PROMPT)
                    }
                )
                val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000
                status = buildString {
                    append("[").append(label).append("]\n")
                    append("at ").append(LocalTime.now().format(TIME_FORMAT))
                    append(" | ").append(elapsedMs).append(" ms\n")
                    append("inferenceSource: ").append(response.inferenceSource).append("\n")
                    append(response.text ?: "(no text)")
                }
            } catch (e: Exception) {
                status = "[$label] FAILED: ${e.javaClass.simpleName}: ${e.message}"
            } finally {
                running = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Caption Verification", style = MaterialTheme.typography.headlineSmall)
        Button(
            onClick = {
                picker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        ) { Text("Pick a photo") }
        Text(if (imageUri != null) "Photo: selected" else "Photo: none")
        Button(
            enabled = !running,
            onClick = { runCaption(OnDeviceModelOption.PREVIEW, "PREVIEW") }
        ) { Text("Caption on-device (PREVIEW)") }
        Button(
            enabled = !running,
            onClick = { runCaption(OnDeviceModelOption.STABLE, "STABLE") }
        ) { Text("Caption on-device (STABLE)") }
        Text(status)
    }
}
