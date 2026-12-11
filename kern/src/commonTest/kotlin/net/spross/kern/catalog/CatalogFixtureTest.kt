package net.spross.kern.catalog

import net.spross.kern.model.Card
import net.spross.kern.model.FormTag
import net.spross.kern.model.TaggedForm
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Join and parse over the synthetic [Fixture]; audio lives in [CatalogAudioParseTest]. */
class CatalogFixtureTest {
    private val catalog = Fixture.catalog()

    private fun List<Card>.byId(id: String): Card =
        firstOrNull { it.id == id } ?: throw AssertionError("card $id not joined: ${map { it.id }}")

    // -- join --------------------------------------------------------------------------

    @Test
    fun aFormsAuthoredArticleIsSetApartAtJoin() {
        assertEquals(TaggedForm(FormTag.PLURAL, "Mäuse", article = "die"), catalog.join("uk", "de").byId("mouse").target.forms.single())
    }

    /** de realizes `cook` and sw answers it; uk realizes it on neither side. */
    @Test
    fun aConceptEitherSideDoesNotRealizeJoinsNoCard() {
        catalog.join("de", "sw").byId("cook")
        assertTrue(catalog.join("de", "uk").none { it.id == "cook" })
        assertTrue(catalog.join("uk", "sw").none { it.id == "cook" })
    }

    /** Skipped concepts keep their place: a card's seed index is the catalog's, whatever its pair skips. */
    @Test
    fun aConceptsSeedIndexIsTheSameInASparsePairAsInAFullOne() {
        assertEquals(catalog.join("de", "sw").byId("door").seedIndex, catalog.join("uk", "sw").byId("door").seedIndex)
    }

    /**
     * A note written FOR this reader wins, the one written in the card's language catches
     * every other reader, and a third language's note reaches nobody.
     */
    @Test
    fun aNoteReachesItsReaderThenFallsToTheCardsLanguage() {
        assertEquals("Nur im Fixture.", catalog.join("de", "uk").byId("the-mouse-sprints").target.note)
        assertEquals("Лише у фікстурі.", catalog.join("en", "uk").byId("the-mouse-sprints").target.note)
        assertNull(catalog.join("en", "uk").byId("mouse").target.note)
    }

    @Test
    fun componentsFilteredToTargetRealized() {
        // uk realizes mouse but not cook: the joined twin keeps only the mouse component.
        assertEquals(listOf("mouse"), catalog.join("de", "uk").byId("the-mouse-sprints").components)
    }

    // -- language markers --------------------------------------------------------------

    /** BOTH sides name the TARGET, each out of its own table. */
    @Test
    fun bothSidesResolveTheMarkerAgainstTheirOwnNameForTheTarget() {
        val card = catalog.join("de", "sw").byId("im-learning")
        assertEquals("Ich lerne Suaheli.", card.source.text)
        assertEquals("Ninajifunza Kiswahili.", card.target.text)
    }

    /** Each marker picks its own form, and an unauthored one falls back to the name. */
    @Test
    fun aMarkerPicksItsFormAndFallsBackToTheName() {
        assertEquals("Я трохи розмовляю українською.", catalog.join("de", "uk").byId("i-speak-a-little").target.text)
        // uk names суахілі without a speak form: the citation form stands in.
        assertEquals("Я трохи розмовляю суахілі.", catalog.join("uk", "sw").byId("i-speak-a-little").source.text)
    }

    /** No table entry for the target, no sentence: the same honest-out as a missing word. */
    @Test
    fun aSideThatCannotNameTheTargetDropsTheConcept() {
        // en authors no table at all.
        assertTrue(catalog.join("de", "en").none { it.id == "im-learning" })
        assertTrue(catalog.join("en", "sw").none { it.id == "im-learning" })
    }

    // -- drill frames ------------------------------------------------------------------

    @Test
    fun swappingThePairSwapsTheTemplates() {
        val forward = catalog.phraseTemplates("de", "sw").first { it.id == "bus-arrives-at" }
        val reverse = catalog.phraseTemplates("sw", "de").first { it.id == "bus-arrives-at" }
        assertEquals(forward.sourceTemplate, reverse.targetTemplate)
        assertEquals(forward.targetTemplate, reverse.sourceTemplate)
    }

    /** count/masculineNumeral/notes belong to the ANSWER realization, never to the pair. */
    @Test
    fun answerSideCarriesAgreementAndNote() {
        val forward = catalog.phraseTemplates("de", "uk").first { it.id == "i-have-n-keys" }
        assertEquals("ключі", forward.countForms?.form(3))
        assertTrue(forward.masculineNumeral)
        assertEquals("Zahlwort-Kongruenz.", forward.note)
        // Swapped, the uk agreement follows uk into the PROMPT slot, where the frame still renders it.
        val swapped = catalog.phraseTemplates("uk", "de").first { it.id == "i-have-n-keys" }
        assertNull(swapped.countForms)
        assertEquals("ключі", swapped.sourceCountForms?.form(3))
        assertFalse(swapped.masculineNumeral)
        assertNull(swapped.note)
    }

    /** Only the ANSWER side needs generated number words — a pack-less language still prompts. */
    @Test
    fun targetWithoutATrainerPackHasNoFrames() {
        assertTrue(catalog.phraseTemplates("de", "pt").isEmpty())
        assertTrue(catalog.phraseTemplates("pt", "sw").isNotEmpty())
    }

    /** A frame resolves its marker as a realization does; a side that cannot name the target loses it. */
    @Test
    fun frameMarkersResolvePerSideAndDropWhereTheTableCannotName() {
        val deUk = catalog.phraseTemplates("de", "uk").first { it.id == "im-learning-since" }
        assertEquals("Ich lerne seit {slot} Ukrainisch.", deUk.sourceTemplate)
        assertEquals("Я вчу українську з {slot}.", deUk.targetTemplate)
        assertTrue(catalog.phraseTemplates("pt", "sw").none { it.id == "im-learning-since" })
    }

    /** Picked by the reader, with an English fallback, unlike a card's note. */
    @Test
    fun numberNotesFollowTheReaderAndFallBackToEnglish() {
        assertEquals(listOf("Sechs, sieben und neun sind entlehnt."), catalog.numberNotes("sw", "de"))
        assertEquals(listOf("The numeral sets the form."), catalog.numberNotes("uk", "de"))
        assertTrue(catalog.numberNotes("de", "de").isEmpty())
    }

    // -- fingerprint -------------------------------------------------------------------

    /** A content edit restamps a running box; frames ride the RAW source and leave it alone. */
    @Test
    fun theFingerprintFollowsContentButNotFrames() {
        fun edited(path: String, old: String, new: String) =
            Catalog.load(MapCatalogSource(Fixture.files + (path to Fixture.files.getValue(path).replace(old, new)))).fingerprint
        assertEquals(Fixture.catalog().fingerprint, catalog.fingerprint)
        assertTrue(edited("areas/gamma/sw.json", "mlango", "mlango2") != catalog.fingerprint)
        assertEquals(catalog.fingerprint, edited("phrases/sw.json", "Basi", "Gari"))
    }

    // -- malformed files ---------------------------------------------------------------

    /** Each edit breaks one parse rule; the load fails naming the problem. */
    @Test
    fun aMalformedCatalogFailsTheParseNamingTheProblem() {
        val cases = listOf(
            Triple("areas/alpha/uk.json", "\"pl\": \"миші\"" to "\"plural\": \"миші\"", "unknown form tag"),
            Triple("areas/gamma/sw.json", "\"subtitle\"" to "\"subtitel\"", "subtitel"),
            Triple("language-names/sw.json", "\"uk\":" to "\"xx\":", "undeclared language \"xx\""),
            Triple("language-names/de.json", "\"in\": \"auf Suaheli\", " to "", "missing \"in\""),
            Triple("areas/gamma/de.json", "{language}." to "{language-of}.", "unknown language marker"),
            Triple("phrases/uk.json", "\"bus-arrives-at\"" to "\"no-such-frame\"", "phrases/uk.json"),
        )
        for ((path, edit, fragment) in cases) {
            val error = assertFailsWith<CatalogFormatException>(path) {
                Catalog.load(MapCatalogSource(Fixture.files + (path to Fixture.files.getValue(path).replace(edit.first, edit.second))))
            }
            assertTrue(fragment in error.message.orEmpty(), "$path: ${error.message}")
        }
    }
}
