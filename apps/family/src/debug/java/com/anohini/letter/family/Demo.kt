package com.anohini.letter.family

import android.content.Context
import android.content.Intent
import com.anohini.letter.family.demo.DEMO_CODE
import com.anohini.letter.family.demo.DemoAuth
import com.anohini.letter.family.demo.DemoDigests
import com.anohini.letter.family.demo.DemoFeeds
import com.anohini.letter.family.demo.DemoHomeStore
import com.anohini.letter.family.demo.DemoMode
import com.anohini.letter.family.demo.DemoPainter
import com.anohini.letter.family.demo.DemoPairingRepository
import com.anohini.letter.family.demo.DemoPeopleRepository
import com.anohini.letter.family.demo.DemoPhotoRepository
import com.anohini.letter.family.demo.DemoPictureRepository
import com.anohini.letter.family.demo.DemoWorld
import com.anohini.letter.family.demo.HARUTO_PHOTO
import com.anohini.letter.family.demo.MOM_CHARACTER
import com.anohini.letter.family.demo.MemorySenderName
import com.anohini.letter.family.demo.MemoryStorage
import com.anohini.letter.family.demo.sketchJpeg
import com.anohini.letter.family.digest.DigestFlow
import com.anohini.letter.family.home.PersonRequest
import com.anohini.letter.family.home.Screens
import com.anohini.letter.family.home.SettingsRequest
import com.anohini.letter.family.household.HomeList
import com.anohini.letter.family.household.KeyValuePhoneNumberStore
import com.anohini.letter.family.people.AddPersonForm
import com.anohini.letter.family.people.MAX_FACE_EDGE_PX
import com.anohini.letter.family.people.MAX_FACE_JPEG_BYTES
import com.anohini.letter.family.people.PeopleFlow
import com.anohini.letter.family.photos.AndroidPhotoEncoder
import com.anohini.letter.family.photos.EncodedPhoto
import com.anohini.letter.family.photos.PhotoPreparation
import com.anohini.letter.family.photos.SendForm
import com.anohini.letter.family.photos.SendTargets
import com.anohini.letter.family.pictures.BundledStyleReference
import com.anohini.letter.family.pictures.DailyPictureFlow
import com.anohini.letter.family.session.PairingForm
import java.time.ZoneId

private const val EXTRA_DEMO = "demo"
private const val EXTRA_SCREEN = "demoScreen"
private const val SEND_PHOTO_WIDTH = 888
private const val SEND_PHOTO_HEIGHT = 666

/**
 * Debug builds only: the screens with made-up homes, without Firebase (for looking at the
 * layout on an emulator), as iOS `-demoHomes` and friends:
 *
 * `adb shell am start -n com.anohini.letter.family/.MainActivity --es demo homes|one|states|waiting|pairing`
 * with `--es demoScreen detail|photos|sheet|call|send|people|addperson|person|add` to open a
 * screen over them (`people`: Mom's settings with her people; `addperson`: Add a person over
 * them; `person`: Teruko's card). Nothing is written anywhere: "Send", taking photos off and
 * adding or removing a person change memory only; pairing accepts only the demo code.
 */
internal fun demoSetup(context: Context, intent: Intent): DemoSetup? {
    val mode = DemoMode.of(intent.getStringExtra(EXTRA_DEMO)) ?: return null
    val now = System.currentTimeMillis()
    val zone = ZoneId.systemDefault()
    val world = DemoWorld(now, zone, mode, intent.getStringExtra(EXTRA_SCREEN))
    return DemoSetup(demoServices(context, world, now, zone), demoPreset(world))
}

private fun demoServices(context: Context, world: DemoWorld, now: Long, zone: ZoneId): FamilyServices {
    val feeds = DemoFeeds(world)
    val encoder = AndroidPhotoEncoder(context.applicationContext)
    val pictures = DemoPictureRepository(world::illustrations)
    val people = DemoPeopleRepository(world::people, world::portraits, world.kioskUid, System::currentTimeMillis)
    val faceEncoder = AndroidPhotoEncoder(context.applicationContext, maxEdge = MAX_FACE_EDGE_PX, limitBytes = MAX_FACE_JPEG_BYTES)
    val painter = DemoPainter { sketchJpeg(MOM_CHARACTER, 512) }
    val digests = DemoDigests(world.digests(), world)
    return FamilyServices(
        auth = DemoAuth(),
        pairingRepository = DemoPairingRepository(now),
        homeStore = DemoHomeStore(HomeList(world.homes)),
        phones = KeyValuePhoneNumberStore(MemoryStorage(mapOf(KeyValuePhoneNumberStore.key(world.mom.householdId) to "0268-00-0000"))),
        captions = feeds,
        notices = feeds,
        letters = feeds,
        photos = DemoPhotoRepository(world::photos, System::currentTimeMillis),
        encoder = encoder,
        digest = DigestFlow(digests, digests, clock = { now }, zone = { zone }),
        senderName = MemorySenderName("Haruto"),
        pictures = PictureServices(
            pictures,
            people,
            PeopleFlow(people, faceEncoder, painter, BundledStyleReference(context)),
            DailyPictureFlow(pictures, painter)
        )
    )
}

/** The screen the demo opens over its homes. */
private fun demoPreset(world: DemoWorld): StartPreset {
    val homes = HomeList(world.homes)
    val first = world.homes.firstOrNull()?.householdId
    val second = world.homes.drop(1).firstOrNull()?.householdId
    val screens = when (world.screen) {
        "detail" -> Screens().openingDetail(first)
        "photos" -> Screens().openingDetail(first).openingPhotos(first)
        "sheet" -> Screens().openingDetail(first).openingSettings(first?.let { SettingsRequest(it) })
        "call" -> Screens().openingSettings(second?.let { SettingsRequest(it, focusPhone = true) })
        "send" -> Screens().sending(true)
        "people", "addperson" -> Screens().openingSettings(first?.let { SettingsRequest(it) })
        "person" -> Screens().openingSettings(first?.let { SettingsRequest(it) }).openingPerson(first?.let { PersonRequest(it, world.terukoId) })
        "add" -> Screens().addingHome(true)
        else -> Screens()
    }
    val filled = PairingForm().withCode(DEMO_CODE).withLabel("Mom").withPhone("0268-00-0000")
    val pairing = filled.takeIf { world.mode == DemoMode.PAIRING || world.screen == "add" }
    return StartPreset(
        screens = screens,
        pairingForm = pairing,
        send = sendForm(homes).takeIf { world.screen == "send" },
        words = "We won on Sunday!".takeIf { world.screen == "send" },
        addPerson = first?.takeIf { world.screen == "addperson" }?.let { AddPersonForm(it, nameInput = "Ken") }
    )
}

/** Send with Haruto's photo chosen for every home. */
private fun sendForm(homes: HomeList): SendForm {
    val start = homes.homes.fold(SendForm(SendTargets.start(homes))) { form, home -> if (homes.size > 1) form.toggling(home.householdId) else form }
    val picking = start.picking()
    val photo = EncodedPhoto(sketchJpeg(HARUTO_PHOTO, SEND_PHOTO_WIDTH), SEND_PHOTO_WIDTH, SEND_PHOTO_HEIGHT)
    return picking.prepared(PhotoPreparation.Ready(photo), picking.pick, "demo-send")
}
