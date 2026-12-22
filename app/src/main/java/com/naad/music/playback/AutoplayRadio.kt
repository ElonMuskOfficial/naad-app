package com.naad.music.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.naad.music.data.SourceResult
import com.naad.music.data.jiosaavn.JioSaavnClient
import com.naad.music.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Nonstop playback, the way JioSaavn does it: when the queue is about to run out, a radio station adds its next 20
 * songs (`webradio.getSong`), and again each time those run low. JioSaavn picks the songs; this only decides when to
 * ask and from which station ([radioPlan]):
 * - a queue that started as a station (a Home radio station) keeps playing from that same station, whatever the user
 *   adds to it;
 * - any other queue gets a station seeded with the songs the user chose ([JioSaavnClient.queueStation]), when the
 *   Autoplay switch is on.
 *
 * Lives in the playback service, so it works with the screen off. It asks only while the user is listening (play
 * requested) and not with repeat on (the queue loops). With shuffle on, the end of the queue is the last song in play
 * order, and the radio's songs go after that one.
 *
 * Every added song carries the id of the station that picked it ([QueueBuilder.stationId]), so likes and removals
 * reach the right station.
 */
internal class AutoplayRadio(
    private val player: Player,
    private val scope: CoroutineScope,
    private val source: JioSaavnClient,
    /** The user's switch in Up next; off means no queue station (a Home station still plays on). */
    private val enabled: () -> Boolean = { true },
    /** The "Explicit content" setting: on leaves explicit songs out of every batch (see `ExplicitFilter`). */
    private val skipExplicit: () -> Boolean = { false },
) : Player.Listener {
    /** The queue station in use and the seeds it was made from ([RadioPlan.key]). */
    private var queueStationId: String? = null
    private var queueStationKey: String? = null
    private var firstFetch = true
    private var job: Job? = null
    private var jobKey: String? = null
    private var retryJob: Job? = null
    private var retryDelayMs = FIRST_RETRY_MS

    /** A plan whose station had nothing new to add after [MAX_EMPTY_BATCHES] tries; reset when the plan changes. */
    private var exhaustedKey: String? = null

    override fun onEvents(player: Player, events: Player.Events) {
        if (events.containsAny(
                Player.EVENT_TIMELINE_CHANGED,
                Player.EVENT_MEDIA_ITEM_TRANSITION,
                Player.EVENT_PLAY_WHEN_READY_CHANGED,
                Player.EVENT_PLAYBACK_STATE_CHANGED,
                Player.EVENT_REPEAT_MODE_CHANGED,
                Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
            )
        ) {
            refillIfNeeded()
        }
    }

    /**
     * Called on player events, and when the switch is turned on ([switchedOn]: a queue the station had run dry for gets
     * another try, and one that is already near its end gets its songs at once).
     */
    fun refillIfNeeded(switchedOn: Boolean = false) {
        if (switchedOn) exhaustedKey = null
        val plan = currentPlan()
        // A call still running for another queue, or for a queue that can't take songs any more, is cancelled.
        if (job?.isActive == true) {
            if (plan != null && plan.key == jobKey) return
            job?.cancel()
        }
        if (plan == null || plan.key == exhaustedKey) return
        if (songsLeft() > REFILL_WHEN_LEFT) return
        retryJob?.cancel()
        jobKey = plan.key
        var reached = false
        job = scope.launch { reached = refill(plan) }.also { started ->
            started.invokeOnCompletion { cause ->
                if (job === started) {
                    job = null
                    jobKey = null
                }
                // The queue may have changed while the call ran, or still be near its end: look again. Not after a
                // failed call: [retryLater] (or the next song change) asks again, so a dead network isn't hammered.
                if (cause == null && reached) refillIfNeeded()
            }
        }
    }

    /** The station to ask, or null when nothing should be added now. */
    private fun currentPlan(): RadioPlan? {
        if (player.mediaItemCount == 0 || !player.playWhenReady) return null
        if (player.repeatMode != Player.REPEAT_MODE_OFF) return null
        val items = queueItems()
        return radioPlan(items.map { QueueEntry(it.mediaId, QueueBuilder.isAutoplay(it), QueueBuilder.stationId(it)) }, enabled())
    }

    /** Songs still to play after the current one. */
    private fun songsLeft(): Int {
        val order = playOrder()
        val at = order.indexOf(player.currentMediaItemIndex)
        return if (at < 0) 0 else order.size - 1 - at
    }

    private fun playOrder(): List<Int> = playOrder(player.currentTimeline, player.shuffleModeEnabled)

    private fun queueItems(): List<MediaItem> = List(player.mediaItemCount) { player.getMediaItemAt(it) }

    /** Returns false if a call failed (and a later retry is arranged), true otherwise. */
    private suspend fun refill(plan: RadioPlan): Boolean {
        val station = when (plan) {
            is RadioPlan.Station -> plan.stationId
            is RadioPlan.Queue -> queueStationId.takeIf { plan.key == queueStationKey } ?: when (val created = source.queueStation(plan.seeds)) {
                is SourceResult.Success -> created.value.also {
                    queueStationId = it
                    queueStationKey = plan.key
                    firstFetch = true
                }
                is SourceResult.Failure -> return retryLater()
            }
        }
        // A batch can be all songs that are queued already (a new station from the same seeds often starts that way):
        // ask the same station again before deciding it has run dry.
        var fresh = emptyList<Track>()
        for (attempt in 1..MAX_EMPTY_BATCHES) {
            val first = plan is RadioPlan.Queue && firstFetch
            val tracks = when (val result = source.radioTracks(station, first = first)) {
                is SourceResult.Success -> result.value
                is SourceResult.Failure -> {
                    if (plan is RadioPlan.Queue) queueStationId = null // the server may have dropped it: make a new one
                    return retryLater()
                }
            }
            if (plan is RadioPlan.Queue) firstFetch = false
            fresh = newRadioTracks(tracks, queueItems().map { it.mediaId }, skipExplicit())
            if (fresh.isNotEmpty()) break
        }
        retryDelayMs = FIRST_RETRY_MS

        // The user may have changed the queue while the call ran; those songs would belong to another station.
        if (currentPlan()?.key != plan.key) return true
        if (fresh.isEmpty()) {
            exhaustedKey = plan.key
            return true
        }
        val stalled = player.playbackState == Player.STATE_ENDED ||
            (player.playbackState == Player.STATE_IDLE && player.playerError != null)
        val end = playOrder().last() + 1
        player.addMediaItems(end, fresh.map { QueueBuilder.mediaItem(it, autoplay = true, stationId = station) })
        // The queue ran out (or its last song couldn't play) before the songs arrived: carry on with the next one.
        // That is a song the user added after the queue ended, if any, else the first new radio song.
        if (stalled && player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
        }
        trimPlayedRadioSongs()
        return true
    }

    /**
     * A call failed. If the queue has already run out, nothing else will ask again (no more song changes), so try again
     * later, waiting longer each time; otherwise the next song change asks again.
     */
    private fun retryLater(): Boolean {
        if (songsLeft() > 0) return false
        val wait = retryDelayMs
        retryDelayMs = (retryDelayMs * 2).coerceAtMost(MAX_RETRY_MS)
        retryJob?.cancel()
        retryJob = scope.launch {
            delay(wait)
            refillIfNeeded()
        }
        return false
    }

    /** The switch was turned off: the songs it added that haven't played yet go. A Home station's queue is its songs. */
    fun removeUpcoming() {
        val autoplay = queueItems().map(QueueBuilder::isAutoplay)
        if (autoplay.firstOrNull() != false) return
        val upcoming = upcomingIndices(playOrder(), player.currentMediaItemIndex, autoplay.size)
        for (index in upcoming.filter { autoplay[it] }.sortedDescending()) player.removeMediaItem(index)
    }

    /** Hours of radio would otherwise grow the queue (and the saved queue file) without end. */
    private fun trimPlayedRadioSongs() {
        val items = queueItems()
        val drop = playedRadioSongsToDrop(items.map { QueueBuilder.isAutoplay(it) }, playOrder(), player.currentMediaItemIndex)
        for (index in drop.sortedDescending()) player.removeMediaItem(index)
    }

    /**
     * The user liked (the heart) or removed [trackId]: tell the station that added it. Songs the user chose themselves
     * have no station. Fire and forget.
     */
    fun feedback(trackId: String, like: Boolean) {
        val station = queueItems().firstOrNull { it.mediaId == trackId && QueueBuilder.isAutoplay(it) }
            ?.let(QueueBuilder::stationId) ?: return
        scope.launch { source.radioFeedback(station, trackId, like) }
    }

    companion object {
        /** Ask for more when the current song is the last or the one before it. */
        const val REFILL_WHEN_LEFT = 1

        /** Batches of only already-queued songs accepted from one station before it counts as run dry. */
        const val MAX_EMPTY_BATCHES = 3

        const val FIRST_RETRY_MS = 5_000L
        const val MAX_RETRY_MS = 60_000L
    }
}

/** At most this many songs seed a station; their ids go in the URL. */
internal const val MAX_RADIO_SEEDS = 20

/** Played radio songs kept behind the current song; older ones are removed. */
internal const val KEEP_PLAYED_RADIO_SONGS = 50

/** One queue row as the radio sees it. */
internal data class QueueEntry(val id: String, val autoplay: Boolean, val stationId: String? = null)

/** Where the next songs come from. [key] identifies the station, so a change of plan can be detected. */
internal sealed interface RadioPlan {
    val key: String

    /** Keep playing from a station the queue already came from (a Home radio station). */
    data class Station(val stationId: String) : RadioPlan {
        override val key get() = "station:$stationId"
    }

    /** A station seeded with the user's songs. The key ignores order, so reordering keeps the same station. */
    data class Queue(val seeds: List<String>) : RadioPlan {
        override val key get() = "queue:" + seeds.sorted().joinToString(",")
    }
}

/**
 * The station to ask for more songs. A queue that begins with a station's song *is* that station's: it plays on from it,
 * whatever the switch says and whatever songs the user added since. Otherwise, with the switch on,
 * a station seeded with the user's songs ([radioSeedIds]).
 */
internal fun radioPlan(entries: List<QueueEntry>, enabled: Boolean): RadioPlan? {
    if (entries.isEmpty()) return null
    if (entries.first().autoplay) {
        entries.lastOrNull { it.stationId != null }?.stationId?.let { return RadioPlan.Station(it) }
    }
    if (!enabled) return null
    val seeds = radioSeedIds(entries.map { it.id to it.autoplay })
    return if (seeds.isEmpty()) null else RadioPlan.Queue(seeds)
}

/**
 * The songs a station is made from, out of (id, added by the radio) pairs: the ones the user queued (not the radio's
 * own), the last [max] of them, each once. If only radio songs are left (the user removed theirs), those seed it instead.
 */
internal fun radioSeedIds(items: List<Pair<String, Boolean>>, max: Int = MAX_RADIO_SEEDS): List<String> {
    val chosen = items.filterNot { it.second }.ifEmpty { items }
    return chosen.map { it.first }.distinct().takeLast(max)
}

/**
 * The station's songs that are not in the queue already, each once, in the station's order; without the explicit ones
 * when [skipExplicit] is on.
 */
internal fun newRadioTracks(tracks: List<Track>, queuedIds: List<String>, skipExplicit: Boolean = false): List<Track> {
    val seen = queuedIds.toHashSet()
    return tracks.filter { !(skipExplicit && it.explicit) && seen.add(it.id) }
}

/**
 * Radio songs played more than [keep] songs before the current one, by their place in the play [order]; the user's own songs are never removed, nor is the first
 * song, which tells what the queue started as ([radioPlan]).
 */
internal fun playedRadioSongsToDrop(
    autoplay: List<Boolean>,
    order: List<Int>,
    currentIndex: Int,
    keep: Int = KEEP_PLAYED_RADIO_SONGS,
): List<Int> = order.take((order.indexOf(currentIndex) - keep).coerceAtLeast(0)).filter { it != 0 && autoplay[it] }
