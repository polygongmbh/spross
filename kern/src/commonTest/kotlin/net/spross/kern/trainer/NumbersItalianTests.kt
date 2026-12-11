package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Italian pack: the elisions at the tens and at cento, the accent on a compound tre,
 * everything below a million welded into one word, and the clock's copula agreeing
 * with the hour a reading names.
 */
class NumbersItalianTests {

    private fun display(n: Long) = Numbers.number(n, "it").display
    private fun accepted(n: Long) = Numbers.number(n, "it").accepted

    @Test
    fun cardinalsJoinTeensTensHundredsAndThousands() {
        assertEquals("sedici", display(16))
        assertEquals("ventidue", display(22))
        assertEquals("trecentoquarantasette", display(347))
        assertEquals("millenovecentosettantotto", display(1978))
        assertEquals("novecentonovantanovemilanovecentonovantanove", display(999_999))
        assertEquals("due milioni", display(2_000_000))
    }

    /** The ten gives its vowel up to uno and otto, and cento gives its own to any o. */
    @Test
    fun theSeamsElideExactlyWhereItalianElides() {
        assertEquals("ventotto", display(28))
        assertEquals("centottanta", display(180))
        // Before u nothing elides, and the thousands keep their vowel against everything.
        assertEquals("centoundici", display(111))
        assertEquals("duemilaotto", display(2008))
    }

    /** A compound ending in tre carries the stress, and therefore the accent. */
    @Test
    fun aCompoundEndingInTreTakesTheAcuteAccent() {
        assertEquals("tredici", display(13))
        assertEquals("ventitré", display(23))
    }

    @Test
    fun theRecordedAlternateSpellingsAreAccepted() {
        // The hiatus spelling of the cento/otto seam grades beside the contracted one.
        assertTrue("centootto" in accepted(108))
        // Where a scale word leaves a tail, the e speakers put before it grades too.
        assertTrue("un milione e cinquecento" in accepted(1_000_500))
    }

    @Test
    fun clockAgreesWithTheNamedHour() {
        assertEquals("sono le due e mezza di pomeriggio", Numbers.clock(14, 30, "it").display)
        assertEquals("è l'una e un quarto di pomeriggio", Numbers.clock(13, 15, "it").display)
        // The copula follows the hour the reading names, not the clock's hour.
        assertEquals("è l'una meno un quarto di pomeriggio", Numbers.clock(12, 45, "it").display)
        assertEquals("sono le tre meno venticinque di pomeriggio", Numbers.clock(14, 35, "it").display)
        assertEquals("sono le due e diciassette di pomeriggio", Numbers.clock(14, 17, "it").display)
        assertTrue("sono le due e quarantacinque" in Numbers.clock(14, 45, "it").accepted)
    }

    /** The part of the day belongs to the hour the reading NAMES, and is optional. */
    @Test
    fun theDayPartFollowsTheNamedHourAndStaysOptional() {
        assertEquals("sono le cinque di mattina", Numbers.clock(5, 0, "it").display)
        // 19:45 reads as eight o'clock, and eight is di sera.
        assertEquals("sono le otto meno un quarto di sera", Numbers.clock(19, 45, "it").display)
        // Twelve takes no part of the day: mezzogiorno and mezzanotte are its words.
        assertEquals("sono le dodici meno un quarto", Numbers.clock(11, 45, "it").display)
        assertTrue("sono le cinque meno un quarto" in Numbers.clock(16, 45, "it").accepted)
    }

    /** "mancano venti minuti alle tre" — what is still missing before the coming hour. */
    @Test
    fun theMissingMinutesReadingIsAccepted() {
        assertTrue("mancano venti minuti alle tre" in Numbers.clock(14, 40, "it").accepted)
        // The verb agrees with what is missing, so one of anything takes manca.
        assertTrue("manca un quarto all'una" in Numbers.clock(12, 45, "it").accepted)
    }

    /** Timetables, news and announcements run 13–23 and name no part of the day. */
    @Test
    fun theTimetableRegisterIsAccepted() {
        assertTrue("sono le quattordici e trenta" in Numbers.clock(14, 30, "it").accepted)
        assertEquals("anche: sono le ventitré", Numbers.clock(23, 0, "it").gloss)
        // Below thirteen it would only repeat the 12-hour reading, so the reveal goes bare.
        assertNull(Numbers.clock(11, 0, "it").gloss)
    }

    /** A minute is counted with its noun, never with a bare "uno". */
    @Test
    fun oneMinuteIsCountedWithTheNoun() {
        assertEquals("sono le due e un minuto di pomeriggio", Numbers.clock(14, 1, "it").display)
        assertTrue("sono le due e ventun minuti" in Numbers.clock(14, 21, "it").accepted)
    }

    @Test
    fun middayAndMidnightAreNamed() {
        assertEquals("è mezzanotte", Numbers.clock(0, 0, "it").display)
        assertEquals("è mezzogiorno", Numbers.clock(12, 0, "it").display)
        assertTrue("sono le dodici" in Numbers.clock(12, 0, "it").accepted)
    }
}
