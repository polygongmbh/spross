package net.spross.kern.trainer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * French pack: the vigesimal seventies and eighties, the `et` that stops at 71,
 * the plural -s a following numeral takes off `vingts`/`cents`, the regional decades,
 * years with the hundred-counting and `mil` spellings beside them, and the clock.
 */
class NumbersFrenchTests {

    private fun display(n: Long) = Numbers.number(n, "fr").display
    private fun accepted(n: Long) = Numbers.number(n, "fr").accepted

    @Test
    fun cardinalsJoinTeensTensHundredsAndThousands() {
        assertEquals("seize", display(16))
        assertEquals("dix-sept", display(17))
        assertEquals("vingt et un", display(21))
        assertEquals("vingt-deux", display(22))
        assertEquals("trois cent quarante-sept", display(347))
        assertEquals("vingt et un mille", display(21_000))
        assertEquals("un million", display(1_000_000))
    }

    /** 70/80/90 are counted on twenty, and `et` reaches 71 and stops. */
    @Test
    fun theVigesimalDecadesReadAsStandardFrenchWritesThem() {
        assertEquals("soixante et onze", display(71))
        assertEquals("quatre-vingt-un", display(81))
        assertEquals("quatre-vingt-onze", display(91))
    }

    /** A following NUMERAL takes the plural mark off; a following scale noun leaves it. */
    @Test
    fun theAgreementOfVingtsAndCentsFollowsWhatComesAfterThem() {
        assertEquals("quatre-vingts", display(80))
        assertEquals("deux cents", display(200))
        assertEquals("deux cent un", display(201))
        assertEquals("quatre-vingt mille", display(80_000))
        assertEquals("deux cents millions", display(200_000_000))
    }

    @Test
    fun theSpellingsAndTheRegionalDecadesAreAccepted() {
        assertTrue("vingt-et-un" in accepted(21))
        assertTrue("septante" in accepted(70))
        assertTrue("nonante-neuf" in accepted(99))
        assertTrue("mille-neuf-cent-soixante-dix-huit" in accepted(1978))
    }

    @Test
    fun yearsTakeTheDateAndHundredCountingSpellings() {
        val y1978 = Numbers.year(1978, "fr")
        assertEquals("mille neuf cent soixante-dix-huit", y1978.display)
        assertTrue("mil neuf cent soixante-dix-huit" in y1978.accepted)
        assertTrue("dix-neuf cent soixante-dix-huit" in y1978.accepted)
        // Past the thousand nobody counts hundreds, and "mil" is a date spelling only.
        assertTrue(Numbers.year(2005, "fr").accepted.none { "cent" in it || it.startsWith("mil ") })
    }

    @Test
    fun theClockReadsBareAndAgreesWithItsHour() {
        assertEquals("une heure", Numbers.clock(13, 0, "fr").display)
        assertEquals("deux heures et quart", Numbers.clock(14, 15, "fr").display)
        assertEquals("deux heures et demie", Numbers.clock(14, 30, "fr").display)
        assertEquals("trois heures moins vingt", Numbers.clock(14, 40, "fr").display)
        // Off the five-minute grid the minute is read out, never counted back.
        assertEquals("deux heures trente-sept", Numbers.clock(14, 37, "fr").display)
        // The minute is feminine, so a count ending in one agrees with it.
        assertEquals("deux heures vingt et une", Numbers.clock(14, 21, "fr").display)
        assertTrue("deux heures quarante-cinq" in Numbers.clock(14, 45, "fr").accepted)
    }

    /** The part of the day belongs to the hour the reading NAMES, and is optional. */
    @Test
    fun theDayPartFollowsTheNamedHour() {
        assertTrue("deux heures du matin" in Numbers.clock(2, 0, "fr").accepted)
        // 19:45 names eight in the evening, while the clock still says seven.
        assertTrue("huit heures moins le quart du soir" in Numbers.clock(19, 45, "fr").accepted)
        assertTrue("huit heures moins le quart" in Numbers.clock(19, 45, "fr").accepted)
    }

    /** Timetables, news and announcements run 0–23 and name no part of the day. */
    @Test
    fun theTimetableRegisterIsAcceptedAndGlossed() {
        assertEquals("aussi : quatorze heures trente", Numbers.clock(14, 30, "fr").gloss)
        assertTrue("il est quatorze heures trente" in Numbers.clock(14, 30, "fr").accepted)
        // Below thirteen the two registers coincide, so the reveal has nothing to add.
        assertEquals(null, Numbers.clock(3, 5, "fr").gloss)
    }

    /** midi and minuit take no "heures", and being masculine they take "et demi". */
    @Test
    fun noonAndMidnightAreNamedAndTakeTheMasculineHalf() {
        assertEquals("minuit", Numbers.clock(0, 0, "fr").display)
        assertEquals("midi et demi", Numbers.clock(12, 30, "fr").display)
        assertEquals("midi moins le quart", Numbers.clock(11, 45, "fr").display)
    }
}
