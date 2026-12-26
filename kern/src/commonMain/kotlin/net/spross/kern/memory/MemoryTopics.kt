package net.spross.kern.memory

import net.spross.kern.box.BoxState
import net.spross.kern.catalog.Catalog
import net.spross.kern.catalog.countryDrillContent
import net.spross.kern.catalog.dateDrillContent
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.Language
import net.spross.kern.trainer.CountryDrill
import net.spross.kern.trainer.DateDrill
import net.spross.kern.trainer.Drill
import net.spross.kern.trainer.DrillLadders
import net.spross.kern.trainer.DrillUnlocks
import net.spross.kern.trainer.Numbers
import net.spross.kern.trainer.NumbersExercise
import net.spross.kern.trainer.NumbersMode
import net.spross.kern.trainer.NumbersReading
import net.spross.kern.trainer.NumbersTask
import net.spross.kern.trainer.OppositesAvailability
import net.spross.kern.trainer.OppositesRunState
import net.spross.kern.trainer.clockSprosse
import net.spross.kern.trainer.numbersReadingEmoji

/** A word set out of a drill's content rather than the box, in the order the picker lists them; it widens with the level reached in [drill]. */
enum class MemoryTopic(val emoji: String, val drill: Drill) {
    /** A country's name in both languages, its flag the picture. */
    Countries(Drill.Countries.emoji, Drill.Countries),

    /** What a country's people are called, under its flag, and the languages, which have none. */
    Peoples("🗣️", Drill.Countries),

    /** A number's reading, its digits standing in for the picture. */
    Numbers(Drill.Numbers.emoji, Drill.Numbers),

    /** A time's reading, `15:30` standing in for the picture. */
    Clock(numbersReadingEmoji(NumbersReading.Clock), Drill.Numbers),

    /** The weekdays and the months, all of them from the start, without pictures. */
    Calendar(Drill.Dates.emoji, Drill.Dates),

    /** A word and its opposite, both in the learned language. */
    Opposites(Drill.Opposites.emoji, Drill.Opposites),
}

/** One pair of a topic: [learned] beside [other], its translation or its opposite. */
internal data class TopicPair(
    val id: String,
    /** The lowest Sprosse of the topic's ladder that holds this pair. */
    val level: Int,
    val learned: MemoryFace,
    val other: MemoryFace,
    /** Whether [learned]'s picture stands for its partner too, so a picture board can pair the two. */
    val pictured: Boolean = learned.emoji != null,
    /** Whether the owner has met both words; a drill's own content counts as met. */
    val met: Boolean = true,
)

/** What each [MemoryTopic] holds in two languages, and how far the owner's ladders in [store] have opened it. */
internal class MemoryTopics(
    private val catalog: Catalog?,
    private val box: BoxState,
    private val store: DrillLadders.Store?,
) {
    /** The Sprosse [topic] stands at for a board in these languages, 1 before the first run. */
    fun level(topic: MemoryTopic, learned: Language, translation: Language, store: DrillLadders.Store? = this.store): Int {
        store ?: return 1
        val reached = when (topic) {
            MemoryTopic.Countries, MemoryTopic.Peoples -> store.reached(CountryDrill.storageKey(translation, learned))
            MemoryTopic.Numbers -> store.reached(NumbersMode.progressKey(NumbersExercise.Counting, learned))
            MemoryTopic.Clock -> store.reached(NumbersMode.progressKey(NumbersExercise.Clock, learned))
            MemoryTopic.Calendar -> 1
            // The opposites ladder files what it cleared, so the first Sprosse cleared is the second one reached.
            MemoryTopic.Opposites ->
                if (OppositesAvailability.ADJECTIVES in store.cleared(OppositesRunState.storageKey(learned))) OppositesAvailability.VERBS else 1
        }
        return maxOf(1, reached)
    }

    /** Every pair of [topic], those of the lower Sprossen first; [cards] are the box's words in the two languages, by id. */
    fun pairs(topic: MemoryTopic, learned: Language, translation: Language, cards: Map<String, Card>): List<TopicPair> = when (topic) {
        MemoryTopic.Countries -> countries(learned, translation)
        MemoryTopic.Peoples -> peoples(learned, translation)
        MemoryTopic.Numbers -> readings(learned, translation) { numbers() }
        MemoryTopic.Clock -> readings(learned, translation) { times() }
        MemoryTopic.Calendar -> calendar(learned, translation)
        MemoryTopic.Opposites -> opposites(cards)
    }.sortedBy { it.level }

    /** [level] in the owner's own two languages. */
    fun ownLevel(topic: MemoryTopic, store: DrillLadders.Store?): Int =
        level(topic, box.joinStamp.target, box.joinStamp.source, store)

    /** How many pairs of [topic] a board in the owner's languages deals from with its ladder at [level], the fill of a short one included. */
    fun open(topic: MemoryTopic, cards: Map<String, Card>, level: Int): Int {
        val playable = pairs(topic, box.joinStamp.target, box.joinStamp.source, cards)
            .filter { pair -> listOf(pair.learned, pair.other).all { it.text.orEmpty().length <= MemoryPool.MAX_FACE_CHARS } }
        return playable.count { it.level <= level }.coerceAtLeast(minOf(playable.size, MemorySize.DEFAULT.pairs))
    }

    /**
     * The next Sprosse of [topic]'s drill that has pairs of its own, or null where none above does.
     * It opens 0 where a short board already borrowed them.
     */
    fun practice(topic: MemoryTopic, cards: Map<String, Card>): NextStep.Practice? {
        val standing = ownLevel(topic, store)
        if (topic == MemoryTopic.Calendar) return calendarPractice()
        if (topic == MemoryTopic.Clock) {
            val counting = ownLevel(MemoryTopic.Numbers, store)
            val price = DrillUnlocks.requirements(NumbersExercise.Clock)[NumbersExercise.Counting] ?: 1
            if (counting < price) return NextStep.Practice(topic.drill, price, 0)
        }
        val next = pairs(topic, box.joinStamp.target, box.joinStamp.source, cards).firstOrNull { it.level > standing }?.level ?: return null
        return NextStep.Practice(topic.drill, next, open(topic, cards, next) - open(topic, cards, standing))
    }

    /** The calendar is whole from the start, so its drill's own next Sprosse is the step. */
    private fun calendarPractice(): NextStep.Practice? {
        val (source, target) = box.joinStamp.source to box.joinStamp.target
        val content = catalog?.dateDrillContent(source, target) ?: return null
        val next = (store?.reached(DateDrill.storageKey(source, target)) ?: 0) + 1
        return NextStep.Practice(Drill.Dates, next, 0).takeIf { next <= DateDrill.maxSprosse(content, reverse = false) }
    }

    private fun countries(learned: Language, translation: Language): List<TopicPair> =
        catalog?.countryDrillContent(translation, learned)?.countries.orEmpty().map {
            pair("country-${it.slug}", tierLevel(it.tier), it.target.text to learned, it.source.text to translation, it.flag)
        }

    private fun peoples(learned: Language, translation: Language): List<TopicPair> {
        val content = catalog?.countryDrillContent(translation, learned) ?: return emptyList()
        return content.countries.map {
            val names = it.target.nationality.text to it.source.nationality.text
            pair("people-${it.slug}", tierLevel(it.tier), names.first to learned, names.second to translation, it.flag)
        } + content.languages.map {
            pair("language-${it.code}", tierLevel(it.tier), it.target.name to learned, it.source.name to translation, null)
        }
    }

    /** The first Sprosse of the atlas that reaches [tier]. */
    private fun tierLevel(tier: Int): Int =
        (1..CountryDrill.MAX_SPROSSE).firstOrNull { CountryDrill.tierCeiling(it) >= tier } ?: CountryDrill.MAX_SPROSSE

    private fun calendar(learned: Language, translation: Language): List<TopicPair> {
        val content = catalog?.dateDrillContent(translation, learned) ?: return emptyList()
        return (content.weekdays.map { "weekday-${it.index}" to it } + content.months.map { "month-${it.index}" to it })
            .map { (id, name) -> pair(id, 1, name.target.text to learned, name.source.text to translation, null) }
    }

    private class Asked(val id: String, val level: Int, val read: (Language) -> Pair<String, String>)

    private fun readings(learned: Language, translation: Language, asked: () -> List<Asked>): List<TopicPair> {
        if (!Numbers.supports(learned) || !Numbers.supports(translation)) return emptyList()
        return asked().map {
            val (digits, reading) = it.read(learned)
            pair(it.id, it.level, reading to learned, it.read(translation).second to translation, digits)
        }
    }

    /** 0–20, then to 99, then the round numbers of each length the Counting ladder adds. */
    private fun numbers(): List<Asked> {
        val round = (3..LONGEST_NUMBER).flatMap { digits ->
            val unit = (1 until digits).fold(1L) { n, _ -> n * 10 }
            (1L..9L).map { it * unit to digits }
        }
        return ((0L..99L).map { it to if (it <= 20) 1 else 2 } + round).map { (n, level) ->
            Asked("number-$n", level) { language -> Numbers.number(n, language).let { it.promptDisplay to it.display } }
        }
    }

    /** Every hour of the day with the minutes the Clock ladder has opened. */
    private fun times(): List<Asked> {
        val opened = mutableSetOf<Int>()
        return (1..Numbers.maxSprosse(NumbersReading.Clock)).flatMap { level ->
            clockSprosse(level).filter { opened.add(it) }.flatMap { minute ->
                (0..23).map { hour ->
                    Asked("time-$hour-$minute", level) { language -> Numbers.clock(hour, minute, language).let { it.prompt to carded(it) } }
                }
            }
        }
    }

    /** A time's reading as a card holds it: its display, or the longest accepted part of it that fits, which leaves out the part of the day ("son las tres"). */
    private fun carded(time: NumbersTask): String =
        (listOf(time.display) + time.accepted.filter { it in time.display }.sortedByDescending { it.length })
            .firstOrNull { it.length <= MemoryPool.MAX_FACE_CHARS } ?: time.display

    private fun opposites(cards: Map<String, Card>): List<TopicPair> = catalog?.oppositePairs.orEmpty().mapNotNull { (first, second) ->
        val a = cards[first] ?: return@mapNotNull null
        val b = cards[second] ?: return@mapNotNull null
        TopicPair(
            id = "opposite-$first-$second",
            level = if (a.kind == CardKind.Adjective) OppositesAvailability.ADJECTIVES else OppositesAvailability.VERBS,
            learned = MemoryFace(a.target.text, a.target.lang, a.emoji),
            other = MemoryFace(b.target.text, b.target.lang, b.emoji),
            pictured = false,
            met = first in box.scheduling && second in box.scheduling,
        )
    }

    private fun pair(id: String, level: Int, learned: Pair<String, Language>, other: Pair<String, Language>, picture: String?) =
        TopicPair(id, level, MemoryFace(learned.first, learned.second, picture), MemoryFace(other.first, other.second, picture))

    private companion object {
        /** The digits of a million, the longest number a board shows. */
        const val LONGEST_NUMBER: Int = 7
    }
}
