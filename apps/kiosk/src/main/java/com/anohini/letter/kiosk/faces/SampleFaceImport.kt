package com.anohini.letter.kiosk.faces

import android.util.Log
import java.io.File

private const val TAG = "SampleFaceImport"

/** Debug builds only: the owner pushes sample photos here with adb (e.g. hide.jpg). */
fun sampleFaceFiles(directory: File): List<File> =
    directory.listFiles()
        ?.filter { it.isFile && it.extension.lowercase() in setOf("jpg", "jpeg") }
        ?.sortedBy { it.name }
        .orEmpty()

/**
 * Imports every sample photo in [directory] as a registered face named after the file
 * ("hide.jpg" -> "Hide"). Decoded photos are recycled; the source files are left as they are.
 */
suspend fun importSampleFaces(directory: File, registry: FaceRegistry): ImportSummary {
    val files = sampleFaceFiles(directory)
    val imported = files.count { file -> importOne(file, registry) }
    return ImportSummary(found = files.size, imported = imported)
}

private suspend fun importOne(file: File, registry: FaceRegistry): Boolean {
    val name = sampleFaceName(file.name)
    if (name == null) {
        Log.w(TAG, "Skipping ${file.name}: the file name is not a valid name")
        return false
    }
    val photo = decodeSamplePhoto(file.readBytes())
    if (photo == null) {
        Log.w(TAG, "Skipping ${file.name}: not a decodable image")
        return false
    }
    val outcome = try {
        registry.importSample(name, photo)
    } finally {
        photo.recycle()
    }
    Log.i(TAG, "${file.name}: ${outcome.message}")
    return outcome is RegistrationOutcome.Saved
}
