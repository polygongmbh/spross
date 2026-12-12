package net.spross.server

import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import net.spross.kern.sync.SyncInput

/**
 * The short-lived codes a sign-in runs on, kept in memory only: a restart forgets them,
 * which costs a learner one more request.
 *
 * - a **mail code**, six digits sent to an address: good for [ttl], every code still good counts,
 *   and [maxMisses] wrong guesses at an address void them all;
 * - a **link code**, eight symbols a signed-in device shows another one: good for [ttl], once.
 */
class SignInCodes(
    private val clock: Clock = Clock.System,
    private val random: SecureRandom = SecureRandom(),
    val ttl: Duration = 10.minutes,
    private val maxMisses: Int = 5,
) {
    private class Pending(val codes: MutableList<Pair<String, Long>> = mutableListOf(), var misses: Int = 0)

    private class Link(val account: String, val until: Long)

    enum class Check { Accepted, Wrong, Exhausted }

    private val pending = HashMap<String, Pending>()
    private val links = HashMap<String, Link>()

    /** A fresh code for [email]; the ones mailed before stay good until they expire. */
    @Synchronized
    fun issue(email: String): String {
        val code = (random.nextInt(1_000_000)).toString().padStart(6, '0')
        pending.getOrPut(email) { Pending() }.codes += code to now() + ttl.inWholeMilliseconds
        return code
    }

    /** Whether [code] is one mailed to [email]; an accepted code spends every code the address had. */
    @Synchronized
    fun check(email: String, code: String): Check {
        val held = pending[email] ?: return Check.Wrong
        held.codes.removeAll { it.second < now() }
        if (held.codes.any { MessageDigest.isEqual(it.first.encodeToByteArray(), code.encodeToByteArray()) }) {
            pending.remove(email)
            return Check.Accepted
        }
        held.misses++
        if (held.misses < maxMisses) return Check.Wrong
        pending.remove(email)
        return Check.Exhausted
    }

    /** A link code onto [account]. */
    @Synchronized
    fun link(account: String): String {
        val code = SyncInput.linkCodeOf(ByteArray(5).also(random::nextBytes))
        links[code] = Link(account, now() + ttl.inWholeMilliseconds)
        return code
    }

    /** The account [code] signs in to, spending it; null where it is unknown, used or expired. */
    @Synchronized
    fun redeem(code: String): String? = links.remove(code)?.takeIf { it.until >= now() }?.account

    /** Forgets every expired code. */
    @Synchronized
    fun prune() {
        pending.values.forEach { held -> held.codes.removeAll { it.second < now() } }
        pending.values.removeAll { it.codes.isEmpty() }
        links.values.removeAll { it.until < now() }
    }

    private fun now(): Long = clock.now().toEpochMilliseconds()
}
