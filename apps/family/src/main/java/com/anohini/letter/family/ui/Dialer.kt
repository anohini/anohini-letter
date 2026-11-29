package com.anohini.letter.family.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log

private const val TAG = "FamilyDialer"

/**
 * "Call Mom" with her number: the phone's own dialer with the number filled in
 * (ACTION_DIAL: the family places the call themselves; no CALL_PHONE permission). Nothing is
 * logged about the number. False when the phone has no dialer.
 */
fun openDialer(context: Context, telUri: String): Boolean =
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse(telUri)))
        true
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "This phone cannot place calls", e)
        false
    }
