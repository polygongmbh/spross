package net.spross.kern.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Recordings that speak the card's ARTICLE — which one answers, and which card may hear it. */
class CatalogArticleAudioTest {
    private val catalog = AudioFixture.catalog()

    private fun path(form: String, article: String? = null): String? =
        catalog.pronunciation("de", form, article).recordingPath

    /**
     * The article the CARD shows picks the file; a bare ask or an article the recording
     * does not say gets the bare recording, so the learner hears no wrong gender claim.
     */
    @Test
    fun theArticleRecordingAnswersOnlyTheCardThatShowsItsArticle() {
        assertEquals("audio/de/articles/waiter.mp3", path("Kellner", "der"))
        assertEquals("audio/de/waiter.mp3", path("Kellner"))
        assertEquals("audio/de/waiter.mp3", path("Kellner", "die"))
        assertEquals(4.2, catalog.pronunciation("de", "Kellner", "der").gain)
    }

    /** Coverage is partial, so a card with an article and no article recording still plays bare. */
    @Test
    fun aWordWithNoArticleRecordingStillPlaysItsBareOne() {
        assertEquals("audio/de/door.mp3", path("Tür", "die"))
        assertNull(path("Kellnerin", "die"))
    }

    /** A file that says "die Maus" is still a recording OF "Maus", so it answers a bare ask nothing else does. */
    @Test
    fun anArticleRecordingAnswersABareAskWhenNothingElseDoes() {
        assertEquals("audio/de/articles/mouse.mp3", path("Maus"))
    }

    /** The credits screen names every bundled file, the article recordings included. */
    @Test
    fun theArticleRecordingIsCredited() {
        val nina = catalog.audioCredits().filter { it.author == "Nina" }.flatMap { it.files }.map { it.label }
        assertEquals(setOf("der Kellner", "die Maus"), nina.toSet())
    }
}
