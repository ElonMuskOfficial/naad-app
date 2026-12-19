package com.naad.music.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import com.naad.music.data.SourceResult
import com.naad.music.data.jiosaavn.JioSaavnClient
import com.naad.music.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Nonstop playback, the way JioSaavn does it: when the queue is about to run out, a radio station seeded with the
 * queue's songs (`webradio.createEntityStation`, `entity_type=queue`) adds its next 20 songs (`webradio.getSong`), and
 * again each time those run low. JioSaavn picks the songs; this only decides when to ask.
 *
 * Lives in the playback service, so it works with the screen off. It asks only when autoplay is switched on (Up next),
 * only while the user is listening
 * (play requested), not with repeat on (the queue loops), and not with shuffle on (added songs land at random places in
 * the shuffle order, so the end of the queue never gets further away).
 *
 * The station belongs to the songs the user chose ([radioSeeds]): replacing the queue, or adding to it, gives a new
 * station on the next refill. Nothing about the station is saved; after a restart a new one is made.
 */
internal class AutoplayRadio(
    private val player: Player,
    private val scope: CoroutineScope,
    private val source: JioSaavnClient,
    /** The user's switch in Up next; off means nothing is added (songs already added stay). */
    private val enabled: () -> Boolean = { true },
) : Player.Listener {
    private var stationId: String? = null
    private var stationSeeds: List<String> = emptyList()
    private var firstFetch = true
    private var job: Job? = null

    /** Seeds whose station had nothing new to add; not asked again until the user's songs change. */
    private var exhaustedSeeds: List<String>? = null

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

    /** Also called when the switch is turned on, so a queue that is already near its end gets its songs. */
    fun refillIfNeeded() {
        if (!enabled()) return
        if (job?.isActive == true) return
        if (player.mediaItemCount == 0 || !player.playWhenReady) return
        if (player.repeatMode != Player.REPEAT_MODE_OFF || player.shuffleModeEnabled) return
        if (songsLeft() > REFILL_WHEN_LEFT) return
        val seeds = radioSeeds(queueItems())
        if (seeds.isEmpty() || seeds == exhaustedSeeds) return
        job = scope.launch { refill(seeds) }
    }

    /** Songs still to play after the current one. */
    private fun songsLeft(): Int {
        val order = playOrder(player.currentTimeline, player.shuffleModeEnabled)
        val at = order.indexOf(player.currentMediaItemIndex)
        return if (at < 0) 0 else order.size - 1 - at
    }

    private fun queueItems(): List<MediaItem> = List(player.mediaItemCount) { player.getMediaItemAt(it) }

    /**
     * A failed call just ends this attempt; the next song change or queue edit tries again, so a network drop costs
     * one call per song, not a retry loop.
     */
    private suspend fun refill(seeds: List<String>) {
        val station = stationId.takeIf { seeds == stationSeeds } ?: when (val created = source.queueStation(seeds)) {
            is SourceResult.Success -> created.value.also {
                stationId = it
                stationSeeds = seeds
                firstFetch = true
            }
            is SourceResult.Failure -> return
        }
        val tracks = when (val result = source.radioTracks(station, first = firstFetch)) {
            is SourceResult.Success -> result.value
            is SourceResult.Failure -> {
                stationId = null // the server may have dropped the station: make a new one next time
                return
            }
        }
        firstFetch = false

        // The user may have changed the queue while the call ran; those songs would belong to another station.
        val items = queueItems()
        if (radioSeeds(items) != seeds) return
        val fresh = newRadioTracks(tracks, items.map { it.mediaId })
        if (fresh.isEmpty()) {
            exhaustedSeeds = seeds
            return
        }
        val ended = player.playbackState == Player.STATE_ENDED
        val firstNew = player.mediaItemCount
        player.addMediaItems(fresh.map { QueueBuilder.mediaItem(it, autoplay = true) })
        // The queue ran out before the songs arrived: carry on with the first of them.
        if (ended) player.seekToDefaultPosition(firstNew)
    }

    /**
     * The user liked (the heart) or removed a song this station added: tell the station, if it is still the current
     * one. Fire and forget.
     */
    fun feedback(trackId: String, like: Boolean) {
        val station = stationId ?: return
        scope.launch { source.radioFeedback(station, trackId, like) }
    }

    companion object {
        /** Ask for more when the current song is the last or the one before it. */
        const val REFILL_WHEN_LEFT = 1
    }
}

/** At most this many songs seed a station; their ids go in the URL. */
internal const val MAX_RADIO_SEEDS = 20

/**
 * The songs a station is made from: the ones the user queued (not the radio's own), the last [max] of them, each
 * once. If only radio songs are left (the user removed theirs), those seed it instead.
 */
internal fun radioSeeds(items: List<MediaItem>, max: Int = MAX_RADIO_SEEDS): List<String> =
    radioSeedIds(items.map { it.mediaId to QueueBuilder.isAutoplay(it) }, max)

/** [radioSeeds] on plain (id, added by the radio) pairs, so it can be tested without Media3. */
internal fun radioSeedIds(items: List<Pair<String, Boolean>>, max: Int = MAX_RADIO_SEEDS): List<String> {
    val chosen = items.filterNot { it.second }.ifEmpty { items }
    return chosen.map { it.first }.distinct().takeLast(max)
}

/** The station's songs that are not in the queue already, each once, in the station's order. */
internal fun newRadioTracks(tracks: List<Track>, queuedIds: List<String>): List<Track> {
    val seen = queuedIds.toHashSet()
    return tracks.filter { seen.add(it.id) }
}
