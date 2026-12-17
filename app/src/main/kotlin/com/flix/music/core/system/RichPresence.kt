package com.flix.music.core.system

import com.flix.music.core.common.Log
import com.flix.music.core.model.Track
import com.flix.music.core.model.largeArtworkUrl
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import com.flix.music.core.player.PlaybackStatus
import com.flix.music.core.player.PlayerState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs
import kotlin.time.Duration

/** What the profile shows while Flix plays: the song, its artists, its cover and its progress. */
data class PresenceActivity(
    val track: Track,
    val position: Duration,
    val duration: Duration?,
    /** When [position] was read, so a delayed update still lands on the right second. */
    val at: Long = System.currentTimeMillis(),
)

/**
 * The "now listening" card on the user's profile (Rich Presence), like Spotify's. It talks
 * to the chat app running on this PC through its local pipe, so nothing leaves the machine
 * from here. Everything runs on one background thread, and quick changes are merged (the chat app ignores more than a few updates in a row, which would leave a stale card); if the chat app is closed or the
 * pipe breaks, updates are dropped quietly and the connection is retried on the next one.
 * Does nothing when [clientId] is blank or outside Windows.
 */
class RichPresence(private val clientId: String = CLIENT_ID) {

    private val worker = Executors.newSingleThreadScheduledExecutor { task -> Thread(task, "flix-rich-presence").apply { isDaemon = true } }
    private var pipe: RandomAccessFile? = null
    private var nonce = 0
    private var wanted: PresenceActivity? = null
    private var pending: ScheduledFuture<*>? = null
    private var lastSent = 0L

    val isAvailable: Boolean = clientId.isNotBlank() && System.getProperty("os.name").startsWith("Windows")

    /** Shows [activity]; `null` clears the card. */
    fun update(activity: PresenceActivity?) {
        if (!isAvailable) return
        worker.execute {
            wanted = activity
            if (pending?.isDone == false) return@execute
            val wait = (lastSent + MIN_INTERVAL_MILLIS - System.currentTimeMillis()).coerceAtLeast(0)
            pending = worker.schedule({ flush() }, wait, TimeUnit.MILLISECONDS)
        }
    }

    private fun flush() {
        lastSent = System.currentTimeMillis()
        runCatching { send(wanted) }.onFailure { error ->
            Log.w(TAG, "Rich presence update failed: ${error.message}")
            close()
        }
    }

    fun close() {
        runCatching { pipe?.close() }
        pipe = null
    }

    /** Clears the card and releases the connection; call when Flix quits. */
    fun shutdown() {
        if (!isAvailable) return
        worker.execute { pending?.cancel(false); runCatching { send(null) }; close() }
        worker.shutdown()
        worker.awaitTermination(SHUTDOWN_WAIT_SECONDS, TimeUnit.SECONDS)
    }

    private fun send(activity: PresenceActivity?) {
        val connection = pipe ?: connect() ?: return
        write(connection, OP_FRAME, setActivityJson(activity))
        read(connection)
    }

    private fun connect(): RandomAccessFile? {
        for (index in 0 until PIPE_COUNT) {
            val file = File("""\\.\pipe\discord-ipc-$index""")
            val connection = runCatching { RandomAccessFile(file, "rw") }.getOrNull() ?: continue
            runCatching {
                write(connection, OP_HANDSHAKE, """{"v":1,"client_id":"${clientId.escaped()}"}""")
                read(connection)
            }.onSuccess {
                pipe = connection
                return connection
            }
            runCatching { connection.close() }
        }
        return null
    }

    private fun setActivityJson(activity: PresenceActivity?): String {
        val body = activity?.let(::activityJson) ?: "null"
        return """{"cmd":"SET_ACTIVITY","args":{"pid":${ProcessHandle.current().pid()},"activity":$body},"nonce":"${nonce++}"}"""
    }

    private fun activityJson(activity: PresenceActivity): String {
        val track = activity.track
        val start = activity.at - activity.position.inWholeMilliseconds
        val end = activity.duration?.let { total -> start + total.inWholeMilliseconds }
        val timestamps = ""","timestamps":{"start":$start${end?.let { ""","end":$it""" } ?: ""}}"""
        val cover = track.largeArtworkUrl ?: track.artworkUrl
        val assets = buildString {
            append(""","assets":{"large_image":"${(cover ?: FALLBACK_IMAGE).escaped()}"""")
            track.album?.name?.let { append(""","large_text":"${it.limited().escaped()}"""") }
            append("}")
        }
        return """{"type":2,"details":"${track.title.limited().escaped()}","state":"${track.artistNames.limited().escaped()}"$assets$timestamps}"""
    }

    private fun write(connection: RandomAccessFile, opcode: Int, json: String) {
        val payload = json.toByteArray(Charsets.UTF_8)
        val frame = ByteBuffer.allocate(HEADER_BYTES + payload.size).order(ByteOrder.LITTLE_ENDIAN)
        frame.putInt(opcode).putInt(payload.size).put(payload)
        connection.write(frame.array())
    }

    private fun read(connection: RandomAccessFile) {
        val header = ByteArray(HEADER_BYTES)
        connection.readFully(header)
        val length = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN).getInt(4)
        require(length in 0..MAX_FRAME_BYTES) { "Unexpected frame size $length" }
        connection.readFully(ByteArray(length))
    }

    private fun String.limited(): String = if (length <= MAX_TEXT) this else take(MAX_TEXT - 1) + "…"

    private fun String.escaped(): String = buildString {
        for (char in this@escaped) {
            when {
                char == '"' -> append("\\\"")
                char == '\\' -> append("\\\\")
                char < ' ' -> append("\\u%04x".format(char.code))
                else -> append(char)
            }
        }
    }

    companion object {
        /** The application id from the developer portal; blank turns the feature off. */
        const val CLIENT_ID = "1582973442125209622"
        private const val TAG = "RichPresence"
        private const val FALLBACK_IMAGE = "flix"
        private const val MIN_INTERVAL_MILLIS = 4_000L
        private const val OP_HANDSHAKE = 0
        private const val OP_FRAME = 1
        private const val HEADER_BYTES = 8
        private const val MAX_FRAME_BYTES = 64 * 1024
        private const val PIPE_COUNT = 10
        private const val MAX_TEXT = 128
        private const val SHUTDOWN_WAIT_SECONDS = 2L
    }
}

/**
 * Keeps the profile card in step with the player while [enabled] is on: a change of song,
 * resume or a seek updates it; the ticking position alone does not. Paused clears it.
 */
suspend fun RichPresence.follow(state: Flow<PlayerState>, enabled: Flow<Boolean>) {
    var shown: PresenceActivity? = null
    var shownStart = 0L
    combine(state, enabled.distinctUntilChanged()) { player, on -> player to on }.collect { (player, on) ->
        val track = player.current
        val playing = player.status == PlaybackStatus.Playing || player.status == PlaybackStatus.Buffering
        if (!on || track == null || !playing) {
            if (shown != null) update(null)
            shown = null
            return@collect
        }
        val start = System.currentTimeMillis() - player.position.inWholeMilliseconds
        val previous = shown
        if (previous == null || previous.track.id != track.id || abs(start - shownStart) > SEEK_THRESHOLD_MILLIS) {
            shown = PresenceActivity(track, player.position, player.duration)
            shownStart = start
            update(shown)
        }
    }
}

private const val SEEK_THRESHOLD_MILLIS = 3_000L
