package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Swahili noun-class concord on the cardinals, one case per rule.
 *
 * Vectors from Almasi, Fallon & Wared, *Swahili Grammar for Introductory and
 * Intermediate Levels* (UPA 2014), ch. 18 "Numbers"
 * (https://hist.hse.ru/data/2019/06/14/1486229742/18.%20Numbers.pdf):
 * Table 18.1 (p. 188) gives the prefixes, p. 187 the stem rule
 * ("The number 2 is the only number that changes form before having a prefix attached")
 * and the single-digit-column rule.
 */
class SwahiliConcordTests {

    private fun kiVi(n: Long) = SwahiliConcord.cardinal(n, SwahiliConcord.NounClass.KI_VI)

    private fun jiMa(n: Long) = SwahiliConcord.cardinal(n, SwahiliConcord.NounClass.JI_MA)

    /** KI-VI takes `ki-` on one and `vi-` on the rest; JI-MA leaves one bare and takes `ma-`. */
    @Test
    fun eachClassPrefixesItsSingularAndPlural() {
        assertEquals("kimoja", kiVi(1)) // "kiti kimoja - one chair" (Table 18.1)
        assertEquals("viwili", kiVi(2)) // "viti viwili - two chairs" (Table 18.1)
        assertEquals("vinne", kiVi(4)) // the geminate survives the prefix
        assertEquals("moja", jiMa(1)) // "jicho moja - one eye" (Table 18.1)
        assertEquals("matano", jiMa(5)) // "Magari matano - five cars" (p. 187)
    }

    /** 6/7/9 are Arabic loans: no class ever touches them. */
    @Test
    fun theArabicLoansNeverAgreeWithAnything() {
        assertEquals(SwahiliNumbers.cardinal(7), kiVi(7))
    }

    /**
     * Concord applies in the single-digit column "even if part of a larger number"
     * (p. 187), the singular/plural choice following THAT digit, while a numeral
     * multiplying *mia* or *elfu* stays bare.
     */
    @Test
    fun onlyTheTrailingOnesWordAgreesInACompound() {
        // "Vitabu mia moja na kimoja" (101 books).
        assertEquals("mia moja na kimoja", kiVi(101))
        assertEquals("mia nane", jiMa(800))
    }

    /**
     * Past 9999 the sources stop agreeing on where agreement lands, so the reading is left
     * plain. A draw at a Sprosse can reach here, so it must be a quiet no-op, never a throw.
     */
    @Test
    fun readingsPastTheSourcedCeilingAreLeftPlain() {
        assertEquals(SwahiliNumbers.cardinal(10_014), kiVi(10_014))
    }

    /**
     * The `na`-less spelling stays accepted, as it is in the plain drill — but the
     * unconcorded form never is, because that is the error the frame exists to train.
     */
    @Test
    fun theAcceptedSetDropsConnectorsButNeverTheAgreement() {
        val variants = SwahiliConcord.acceptedVariants(101, SwahiliConcord.NounClass.KI_VI)
        assertTrue("mia moja kimoja" in variants)
        assertFalse(variants.any { "moja" == it.substringAfterLast(' ') })
    }

    /** The frame primitive end to end: the class reaches the rendered sentence. */
    @Test
    fun aClassMarkedFrameRendersTheConcordedNumeral() {
        val chairs = PhraseTemplate(
            id = "we-have-n-chairs", source = "de", target = "sw",
            sourceTemplate = "Wir haben {slot} Stühle.", targetTemplate = "Tuna viti {slot}.",
            slotKind = NumbersReading.Cardinal, swahiliNounClass = SwahiliConcord.NounClass.KI_VI,
        )
        assertEquals("Tuna viti vinne.", PhraseSlots.instantiate(chairs, 4).display)
        // An N-class frame carries no class and is untouched by any of this.
        val plates = chairs.copy(id = "we-have-n-plates", targetTemplate = "Tuna sahani {slot}.", swahiliNounClass = null)
        assertEquals("Tuna sahani nne.", PhraseSlots.instantiate(plates, 4).display)
    }
}
