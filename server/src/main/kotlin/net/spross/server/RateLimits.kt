package net.spross.server

import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Token buckets kept in memory only: an address or a document id is never written down,
 * and a restart forgets every bucket, which costs nothing a minute of patience does not.
 */
class RateLimit(private val burst: Int, private val every: Duration, private val clock: Clock = Clock.System) {

    private class Bucket(var tokens: Double, var at: Long)

    private val buckets = ConcurrentHashMap<String, Bucket>()

    /** Whether [key] may make one more request now; a refusal spends nothing. */
    fun allow(key: String): Boolean {
        val now = clock.now().toEpochMilliseconds()
        val bucket = buckets.computeIfAbsent(key) { Bucket(burst.toDouble(), now) }
        return synchronized(bucket) {
            bucket.tokens = minOf(burst.toDouble(), bucket.tokens + (now - bucket.at) / every.inWholeMilliseconds.toDouble())
            bucket.at = now
            (bucket.tokens >= 1).also { if (it) bucket.tokens -= 1 }
        }
    }

    /** Drops every bucket that has refilled to the brim — it holds nothing a new one would not. */
    fun prune() {
        val now = clock.now().toEpochMilliseconds()
        buckets.entries.removeIf { (_, bucket) -> now - bucket.at > every.inWholeMilliseconds * burst }
    }
}

/**
 * The server's limits, each sized against what one learner's devices do:
 * a sync is two or three requests, on every foreground and every session end.
 */
class Limits(
    /** Any request, per client address: a burst of 60, then one every 5 s (720 an hour). */
    val perAddress: RateLimit = RateLimit(60, 5.seconds),
    /** Writes per document: a burst of 30, then one a minute. */
    val writesPerDocument: RateLimit = RateLimit(30, 1.minutes),
    /** New documents per client address: 10, then one every 6 minutes. */
    val createsPerAddress: RateLimit = RateLimit(10, 6.minutes),
    /** Above this, new documents are refused (507) and existing ones still sync. */
    val capacityBytes: Long = 2L * 1024 * 1024 * 1024,
    /** A document no device has read or written for this long is deleted. */
    val retention: Duration = (180 * 24).hours,
) {
    fun prune() {
        perAddress.prune()
        writesPerDocument.prune()
        createsPerAddress.prune()
    }
}
