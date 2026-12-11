package net.spross.kern.trainer

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The rules a phrase slot renders by — fraction shape, variant frames and the frame × slot expansion —
 * and the sweeps that hold every real frame to them.
 */
class PhraseSlotTests {

    /**
     * The one rule the slot draw adds over the Forms ladder's: no halves. German and Spanish
     * read 1/2 adjectivally ("ein halb", "medio"), so it would have to agree with the noun
     * beside it — and the only agreement device runs the other way round.
     */
    @Test
    fun aFractionSlotNeverDrawsAHalf() {
        val rng = Random(20260807)
        val pattern = Regex("""(\d+)/(\d+)""")
        for (template in RealFrames.all.filter { it.slotKind == NumbersReading.Fraction }) {
            for (sprosse in 1..Numbers.maxSprosse(NumbersReading.Fraction)) {
                repeat(80) {
                    val task = PhraseSlots.sample(template, sprosse, rng)
                    val (n, d) = pattern.find(task.prompt)!!.destructured
                    val where = "${template.target} L$sprosse: $n/$d"
                    assertTrue(d.toInt() >= 3, where)
                }
            }
        }
    }

    /** A variant frame is graded, never displayed — one sentence per frame × slot rendering. */
    @Test
    fun syntheticVariantFramesCrossEverySlotRendering() {
        val synthetic = PhraseTemplate(
            id = "test-variants", source = "de", target = "sw",
            sourceTemplate = "Sag {slot}.",
            targetTemplate = "Sema {slot}.",
            slotKind = NumbersReading.Clock,
            acceptedFrames = listOf("Tafadhali sema {slot}."),
        )
        val task = PhraseSlots.instantiate(synthetic, hour = 8, minute = 0)
        assertTrue("Tafadhali sema saa mbili." in task.accepted, task.accepted.toString())
        assertTrue("Tafadhali sema 08:00." in task.accepted, task.accepted.toString())
    }

    /**
     * Structural sweep over every joined pair, at every clock position and value the drill
     * reaches: the sentence the reveal teaches is one of the sentences it grades.
     */
    @Test
    fun everyRealFrameGradesTheSentenceItTeaches() {
        for (template in RealFrames.all) {
            val tasks = when (template.slotKind) {
                NumbersReading.Clock ->
                    listOf(0, 6, 9, 13, 14, 20, 23).flatMap { h ->
                        listOf(0, 15, 20, 30, 35, 45, 55).map { m ->
                            PhraseSlots.instantiate(template, hour = h, minute = m)
                        }
                    }
                NumbersReading.Fraction ->
                    listOf(1L to 3L, 1L to 4L, 2L to 3L, 3L to 4L, 5L to 12L)
                        .map { (n, d) -> PhraseSlots.instantiate(template, n, d) }
                NumbersReading.Phone -> listOf(PhraseSlots.instantiate(template, RealFrames.phone(template.target)))
                else ->
                    listOf(1L, 2L, 5L, 11L, 21L, 22L, 25L, 100L, 347L, 1000L, 1978L, 2026L)
                        .map { PhraseSlots.instantiate(template, value = it) }
            }
            for (task in tasks) {
                val where = "${template.source}→${template.target} ${template.id}"
                assertTrue(task.display in task.accepted, "$where: ${task.display}")
            }
        }
    }

    /**
     * No marker ever reaches the learner. Agreement is authored per realization, so the
     * language supplying the PROMPT fills its own `{count}` — uk authors it on three frames,
     * which would surface literally wherever Ukrainian is the source (uk→en, uk→sw).
     */
    @Test
    fun noMarkerSurvivesIntoAnythingTheLearnerSees() {
        val rng = Random(20260802)
        for (template in RealFrames.all) {
            // 21 and 13 straddle the Slavic agreement split (one / many).
            val tasks = listOf(21L, 13L).map { RealFrames.instantiate(template, it, hour = 21) } +
                listOf(PhraseSlots.sample(template, rng))

            for (task in tasks) {
                for (surface in listOf(task.prompt, task.display) + task.accepted) {
                    for (marker in listOf(PhraseTemplate.SLOT_MARKER, PhraseTemplate.COUNT_MARKER)) {
                        assertTrue(
                            marker !in surface,
                            "${template.source}→${template.target} ${template.id}: „$marker“ reached the learner in „$surface“",
                        )
                    }
                }
            }
        }
    }
}
