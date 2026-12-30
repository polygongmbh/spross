@file:OptIn(ExperimentalJsExport::class)

package net.spross.web

import net.spross.kern.box.BoxEngine
import net.spross.kern.box.BoxState
import net.spross.kern.catalog.Catalog
import net.spross.kern.catalog.CatalogSource
import net.spross.kern.catalog.LanguageChoices
import net.spross.kern.catalog.OnboardingPage
import net.spross.kern.catalog.OnboardingTourStop
import net.spross.kern.catalog.audioCredits
import net.spross.kern.catalog.pronunciation
import net.spross.kern.model.JoinStamp
import net.spross.kern.model.article
import net.spross.kern.model.shownArticle
import net.spross.kern.session.SessionOffers
import net.spross.kern.store.BoxBackup
import net.spross.kern.store.StoredBoxes

/**
 * The browser's Spross: one catalog, the learner's boxes, and the pair in use.
 *
 * Everything the page decides goes through here and lands in kern: the onboarding's pair
 * ([LanguageChoices]), what the Box offers ([WebApp.shelves]), the day's round ([WebRound]).
 * The page only draws, words its controls, keeps [document] in browser storage and plays sound.
 *
 * [read] answers a catalog-relative path with the file's text, or null where it does not exist;
 * [document] is a [BoxBackup] document, or null on a first visit;
 * [voiceLangs] are the languages the browser has a speech voice for — the one fact kern cannot know.
 * Epoch millis cross as Double; enums cross as their lowercased names.
 */
@JsExport
class WebApp(
    read: (String) -> String?,
    document: String?,
    internal val tzId: String,
    voiceLangs: Array<String>,
) {
    internal val catalog: Catalog = Catalog.load(
        object : CatalogSource {
            override fun read(path: String): String? = read(path)
        },
    )
    internal val voices: Set<String> = voiceLangs.toSet()
    internal var stored: StoredBoxes = document?.let { BoxBackup.decode(it) } ?: StoredBoxes.EMPTY

    /** The open pair's box; null until [open]. */
    internal var box: BoxState? = null

    // MARK: - Onboarding

    /** The source the pickers open on, from the browser's own language. */
    fun defaultSource(browserLanguage: String): String = catalog.defaultSource(browserLanguage.take(2))

    /** Every language a learner can start from. */
    fun sources(): Array<WebLanguage> = catalog.coveredSources().map { language(it) }.toTypedArray()

    /** The target picker's rows for this pair under edit, the swap row included. */
    fun targets(source: String, target: String?): Array<WebLanguage> =
        LanguageChoices.targetChoices(catalog, LanguageChoices.Selection(source, target)).map { language(it) }.toTypedArray()

    /** The first target a source offers; null where it teaches none. */
    fun firstTarget(source: String): String? = catalog.availableTargets(source).firstOrNull()?.code

    /** A tap in the source picker: `[source, target]`, swapped where that is what the tap means. */
    fun pickSource(source: String, target: String?, code: String): Array<String?> =
        LanguageChoices.pickSource(catalog, LanguageChoices.Selection(source, target), code).let { arrayOf(it.source, it.target) }

    /** A tap in the target picker: `[source, target]`. */
    fun pickTarget(source: String, target: String?, code: String): Array<String?> =
        LanguageChoices.pickTarget(LanguageChoices.Selection(source, target), code).let { arrayOf(it.source, it.target) }

    /** The pages in order, each by name (`languages`, `tour`) with its glyph. */
    fun onboardingPages(): Array<String> =
        arrayOf("languages ${OnboardingPage.Languages.emoji}", "tour 🌱")

    /** The tour's stops by name with their glyphs; the page drops the ones only the phones have. */
    fun tourStops(): Array<String> =
        OnboardingTourStop.entries.map { "${it.name.lowercase()} ${it.emoji}" }.toTypedArray()

    // The page reads English (index.html), so a tile's second line does too.
    private fun language(code: String) = WebLanguage(
        code,
        LanguageChoices.tileLabel(code, catalog.languages[code]),
        LanguageChoices.tileSubtitle(catalog, code, reader = "en"),
    )

    // MARK: - The pair

    /** Joins the pair and opens its box — the one already held for [target], else a fresh one. */
    fun open(source: String, target: String) {
        box = BoxEngine.open(
            stored.boxes[target],
            catalog.join(source, target),
            JoinStamp(source, target, catalog.fingerprint),
        ).box
    }

    /** The source the stored box for [target] was last studied under; null where none is held. */
    fun storedSource(target: String): String? = stored.boxes[target]?.source

    /**
     * Everything the browser keeps: every language's box under one schema, the open one written back.
     * The same document an export writes, an import reads and a sync carries;
     * null while no box holds anything, since kern refuses a document that carries none.
     */
    fun document(): String? {
        val all = box?.let { stored.with(it) } ?: stored
        return if (BoxBackup.carried(all).isEmpty()) null else BoxBackup.encode(all)
    }

    /**
     * Merges [other] (a backup file, or what a sync read) into the boxes held, as the phones' import does,
     * and re-opens the pair on the result. Throws on a document kern cannot read.
     */
    fun merge(other: String) {
        val current = box
        stored = (current?.let { stored.with(it) } ?: stored).merging(BoxBackup.decode(other))
        current?.joinStamp?.let { open(it.source, it.target) }
    }

    /** The language a document holding several boxes was answered in last; null for an empty one. */
    fun lastStudied(): String? = stored.lastStudied()

    // MARK: - Home

    /** What today's round holds. */
    fun home(nowMillis: Double): WebHome {
        val state = box ?: return WebHome("nothing", 0, 0, 0, false, 0, 0)
        val now = nowMillis.toLong()
        val offer = SessionOffers.offer(state, now, tzId, stored.answerDaysExcept(state.joinStamp.target, tzId))
        val stats = BoxEngine.statistics(state, now, tzId, stored.answerDaysExcept(state.joinStamp.target, tzId))
        return WebHome(
            kind = offer.kind.name.lowercase(),
            reviews = offer.reviews + offer.ahead,
            newCards = offer.newCards,
            doneToday = offer.doneToday,
            canPracticeMore = SessionOffers.canPracticeMore(state, now, tzId),
            streak = stats.streak,
            active = stats.activeCount,
        )
    }

    /** Opens a round over the box; [extra] is the on-demand one after the day's. Null where it would be empty. */
    fun round(nowMillis: Double, extra: Boolean): WebRound? = box?.let { WebRound.start(this, extra, nowMillis) }

    // MARK: - The Box (WebShelves.kt)

    /** The groups and areas of the open box; [ownTitle] and [ownSubtitle] name the learner's own shelf in the page's chrome. */
    fun shelves(nowMillis: Double, ownTitle: String, ownSubtitle: String?): Array<WebShelfGroup> =
        shelfGroups(nowMillis, ownTitle, ownSubtitle)

    /** One area's words in the box's own order, each with what its row states. */
    fun shelfCards(area: String): Array<WebCardRow> = areaCards(area)

    /** The shelf's own control: queue every word it can still take in. */
    fun queueArea(area: String, nowMillis: Double) = queueShelf(area, nowMillis)

    /** The shelf's own control: take its queued words back out. */
    fun unqueueArea(area: String, nowMillis: Double) = unqueueShelf(area, nowMillis)

    /** A queued row's way back out. */
    fun unqueueCard(cardId: String, nowMillis: Double) = unqueueWord(cardId, nowMillis)

    /** "Stop asking this", and waking it again. */
    fun setSuspended(cardId: String, suspended: Boolean, nowMillis: Double) = suspendWord(cardId, suspended, nowMillis)

    // MARK: - Credits

    /**
     * Who spoke every recording this page can play, grouped as the phones' credits screens group them:
     * by language, author and license, each file linking its Commons page.
     */
    fun credits(): Array<WebCredit> = catalog.audioCredits().map { credit ->
        WebCredit(
            language = credit.language,
            author = credit.author,
            license = credit.license,
            licenseUrl = credit.licenseUrl,
            files = credit.files.map { WebCreditFile(it.label, it.pageUrl) }.toTypedArray(),
        )
    }.toTypedArray()

    // MARK: - Speaking a word

    /** How [form] in [lang] is said: a recording where the catalog holds one, else the page's voice. */
    internal fun saying(lang: String, form: String, article: String?): WebSaying {
        val p = catalog.pronunciation(lang, form, article)
        return WebSaying(p.utterance, p.lang, p.recordingPath, p.leadMs.toInt(), p.endMs.toInt(), p.gain)
    }

    /** What a Box row says when it is tapped: the target word, with its article. */
    fun sayCard(cardId: String): WebSaying? {
        val card = box?.cards?.get(cardId) ?: return null
        val target = card.target
        return saying(target.lang, target.text, shownArticle(target.article, target.text, target.text))
    }
}
