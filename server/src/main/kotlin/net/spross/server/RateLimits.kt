package net.spross.server

import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Token buckets kept in memory only: a client address or a bucket's key is never written down,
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
    /** Mailed codes per address mailed to: 3, then one every 5 minutes — a mailbox nobody floods. */
    val codesPerEmail: RateLimit = RateLimit(3, 5.minutes),
    /** Mailed codes per client address: 10, then one every 6 minutes. */
    val codesPerAddress: RateLimit = RateLimit(10, 6.minutes),
    /** Link codes redeemed per client address: 10, then one a minute — 40 bits are not guessed at that pace. */
    val redeemsPerAddress: RateLimit = RateLimit(10, 1.minutes),
    /** Link codes minted per account: 10, then one a minute. */
    val linksPerAccount: RateLimit = RateLimit(10, 1.minutes),
    /** Writes per account: a burst of 30, then one a minute. */
    val writesPerAccount: RateLimit = RateLimit(30, 1.minutes),
    /** Above this, first documents are refused (507) and existing ones still sync. */
    val capacityBytes: Long = 2L * 1024 * 1024 * 1024,
    /** An account no device has come from for this long is deleted, its document with it. */
    val retention: Duration = (180 * 24).hours,
) {
    fun prune() {
        listOf(perAddress, codesPerEmail, codesPerAddress, redeemsPerAddress, linksPerAccount, writesPerAccount)
            .forEach { it.prune() }
    }
}
