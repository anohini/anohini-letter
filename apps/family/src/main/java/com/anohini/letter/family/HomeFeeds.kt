package com.anohini.letter.family

import com.anohini.letter.family.digest.DigestCardState
import com.anohini.letter.family.digest.toLoadedCard
import com.anohini.letter.family.digest.toWrittenCard
import com.anohini.letter.family.household.HomeList
import com.anohini.letter.family.household.RemoteErrorKind
import com.anohini.letter.family.household.toRemoteFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Keeps every home live: its notes, letters, notices and Ano's pictures from the start
 * (Home needs them), the photos sent to its frame and its weekly digest once its detail
 * asks for them. A broken listener is reported and re-attached after
 * [FamilyServices.feedRetryDelayMillis]; only the note listener shows its error. Every
 * update goes through [state]. iOS: `HomeFeed.swift`.
 */
internal class HomeFeeds(
    private val services: FamilyServices,
    private val scope: CoroutineScope,
    private val state: ReadyState,
    private val states: Flow<FamilyUiState>,
    private val pictures: PictureActions,
    private val onFailure: (String, Throwable) -> Unit
) {
    private var listeners: Map<String, Job> = emptyMap()
    private var photoListeners: Map<String, Job> = emptyMap()
    private var digestsAsked: Set<String> = emptySet()

    /** Listeners start for new homes and stop for removed ones. */
    fun sync(homes: HomeList) {
        val wanted = homes.homes.map { it.householdId }.toSet()
        (listeners.keys - wanted).forEach(::stop)
        val added = homes.homes.map { it.householdId }.filterNot { it in listeners }
        listeners = listeners.filterKeys { it in wanted } + added.associateWith(::start)
    }

    /** Every photo sent to this home's frame (the frame on its detail, the photos screen). */
    fun startPhotos(householdId: String) {
        if (householdId !in listeners || householdId in photoListeners) return
        photoListeners = photoListeners + (householdId to scope.launch {
            observeWithRetry("Photo", { services.photos.photos(householdId) },
                onValue = { photos -> state.updateFeed(householdId) { it.withPhotos(photos) } })
        })
    }

    /** This week's digest of the home, read once (its detail opened). */
    fun loadDigestOnce(householdId: String) {
        if (householdId !in listeners || householdId in digestsAsked) return
        digestsAsked = digestsAsked + householdId
        scope.launch { loadDigest(householdId) }
    }

    fun retryDigest(householdId: String) {
        if (state.current?.feeds?.get(householdId)?.digest !is DigestCardState.LoadFailed) return
        scope.launch { loadDigest(householdId) }
    }

    /** "Sum up this week": written in the cloud from the week's caption text. */
    fun writeDigest(householdId: String) {
        if (state.current?.feeds?.get(householdId)?.digest !is DigestCardState.CanWrite) return
        state.updateFeed(householdId) { it.copy(digest = DigestCardState.Writing) }
        scope.launch {
            val card = services.digest.write(householdId).toWrittenCard()
            state.updateFeed(householdId) { it.copy(digest = card) }
        }
    }

    private suspend fun loadDigest(householdId: String) {
        state.updateFeed(householdId) { it.copy(digest = DigestCardState.Loading) }
        val card = services.digest.load(householdId).toLoadedCard()
        state.updateFeed(householdId) { it.copy(digest = card) }
    }

    private fun start(householdId: String): Job = scope.launch {
        launch {
            observeWithRetry("Caption", { services.captions.captions(householdId) },
                onValue = { captions -> state.updateFeed(householdId) { it.withCaptions(captions) } },
                onError = { kind -> state.updateFeed(householdId) { it.withCaptionError(kind) } })
        }
        launch {
            observeWithRetry("Letter", { services.letters.letters(householdId) },
                onValue = { letters -> state.updateFeed(householdId) { it.withLetters(letters) } },
                onError = { state.updateFeed(householdId) { it.lettersUnavailable() } })
        }
        launch {
            observeWithRetry("Notice", { services.notices.notices(householdId) },
                onValue = { notices -> state.updateFeed(householdId) { it.withNotices(notices) } })
        }
        launch { pictures.observe(householdId, states) }
    }

    private fun stop(householdId: String) {
        listeners[householdId]?.cancel()
        photoListeners[householdId]?.cancel()
        photoListeners = photoListeners - householdId
        digestsAsked = digestsAsked - householdId
    }

    /** Listens until cancelled; a failed listener is reported and re-attached. */
    private suspend fun <T> observeWithRetry(
        name: String,
        source: () -> Flow<T>,
        onValue: (T) -> Unit,
        onError: (RemoteErrorKind) -> Unit = {}
    ) {
        while (true) {
            try {
                source().collect { onValue(it) }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onFailure("$name listener failed", e)
                onError(e.toRemoteFailure().kind)
                delay(services.feedRetryDelayMillis)
            }
        }
    }
}
