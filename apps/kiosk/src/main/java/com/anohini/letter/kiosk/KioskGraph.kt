package com.anohini.letter.kiosk

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.anohini.letter.kiosk.caption.CaptionEngineConfig
import com.anohini.letter.kiosk.caption.FirebaseCaptionEngine
import com.anohini.letter.kiosk.caption.FirebaseTextModel
import com.anohini.letter.kiosk.household.FirebaseKioskAuth
import com.anohini.letter.kiosk.household.FirestoreCaptionUploader
import com.anohini.letter.kiosk.household.FirestoreHouseholdRepository
import com.anohini.letter.kiosk.household.FirestoreNoticeWriter
import com.anohini.letter.kiosk.household.FirestorePhotoSource
import com.anohini.letter.kiosk.household.HouseholdSession
import com.anohini.letter.kiosk.household.PrefsHouseholdIdStore
import com.anohini.letter.kiosk.motion.MotionActivity
import com.anohini.letter.kiosk.notice.LateWakeUpConfig
import com.anohini.letter.kiosk.notice.LateWakeUpMonitor
import com.anohini.letter.kiosk.notice.LateWakeUpRule
import com.anohini.letter.kiosk.pipeline.CaptionChangeCheck
import com.anohini.letter.kiosk.pipeline.CaptureGate
import com.anohini.letter.kiosk.pipeline.InferenceThrottle
import com.anohini.letter.kiosk.pipeline.SendPolicy
import com.anohini.letter.kiosk.pipeline.TierCooldown

private const val TAG = "KioskGraph"

/** Composition root: wires the production (Firebase) implementations into the view model. */
fun createKioskViewModel(context: Context): KioskViewModel {
    val appContext = context.applicationContext
    // Captioning and the change check share one config, so they share one processing route.
    val captionConfig = CaptionEngineConfig(privacyFirst = false)
    // One cooldown for both: an on-device (AICore) failure applies to captioning and the change check.
    val tierCooldown = TierCooldown(clock = SystemClock::elapsedRealtime)
    val sendPolicy = SendPolicy(
        minSendIntervalMillis = BuildConfig.MIN_SEND_INTERVAL_MILLIS,
        heartbeatIntervalMillis = BuildConfig.HEARTBEAT_INTERVAL_MILLIS,
        clock = SystemClock::elapsedRealtime
    )
    val motionActivity = MotionActivity()
    return KioskViewModel(
        engine = FirebaseCaptionEngine(captionConfig, tierCooldown),
        gate = CaptureGate(
            InferenceThrottle(BuildConfig.CAPTION_INTERVAL_MILLIS, SystemClock::elapsedRealtime),
            sendPolicy
        ),
        sendPolicy = sendPolicy,
        changeCheck = CaptionChangeCheck(
            model = FirebaseTextModel(captionConfig, tierCooldown),
            onFailure = { Log.w(TAG, "Change check failed; sending the caption", it) }
        ),
        motionActivity = motionActivity,
        household = HouseholdSession(
            auth = FirebaseKioskAuth(),
            repository = FirestoreHouseholdRepository(
                onDeleteFailed = { Log.w(TAG, "Pairing code delete failed", it) }
            ),
            store = PrefsHouseholdIdStore(appContext),
            onFailure = { message, error -> Log.w(TAG, message, error) }
        ),
        uploader = FirestoreCaptionUploader(),
        photoSource = FirestorePhotoSource(),
        lateWakeUp = LateWakeUpMonitor(
            rule = LateWakeUpRule(LateWakeUpConfig()),
            motion = motionActivity::snapshot,
            writer = FirestoreNoticeWriter(),
            onFailure = { Log.w(TAG, "Late wake-up notice write failed", it) }
        )
    )
}
