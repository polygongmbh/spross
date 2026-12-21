package net.spross.kern.session

import net.spross.kern.catalog.Fixture
import net.spross.kern.model.Card
import net.spross.kern.model.CardKind
import net.spross.kern.model.PresentationRole
import net.spross.kern.model.TurnAnswer
import net.spross.kern.model.PromptForm
import net.spross.kern.model.Realization
import net.spross.kern.model.turnPrompt

/**
 * Cards and one machine the turn suites answer against: sw answers, a card with a synonym on
 * both sides, and the two merges the catalog documents.
 */
internal object TurnFixture {
    const val T0 = 1_700_000_000_000L

    private val catalog = Fixture.catalog()
    val normalizer = AnswerNormalizer(catalog.languages.getValue("sw"))

    /** The SOURCE language's normalizer — what a card asked by ear grades its meaning with. */
    val meaningNormalizer = AnswerNormalizer(catalog.languages.getValue("de"))

    fun card(
        id: String,
        source: String,
        target: String,
        kind: CardKind,
        seedIndex: Int = 0,
        teaches: List<String> = emptyList(),
        accepts: List<String> = emptyList(),
        sourceTeaches: List<String> = emptyList(),
    ): Card = Card(
        id = id, kind = kind, area = "test", emoji = null, seedIndex = seedIndex,
        components = emptyList(),
        source = Realization(lang = "de", text = source, teaches = sourceTeaches),
        target = Realization(lang = "sw", text = target, teaches = teaches, accepts = accepts),
    )

    /** Four letters: exactly at the typo budget's floor, so one slip is forgiven. */
    val knife = card("knife", "Messer", "kisu", CardKind.Noun, seedIndex = 0)
    val language = card("language", "Sprache", "lugha", CardKind.Noun, seedIndex = 3)

    /**
     * The variant repeats the spoken form: a card that also lists the word it plays.
     * Its SOURCE side carries a synonym too, which is what a card asked by ear grades against.
     */
    val car = card(
        "car", "Auto", "gari", CardKind.Noun, seedIndex = 4,
        teaches = listOf("motokaa"), accepts = listOf("Gari"),
        sourceTeaches = listOf("Wagen"),
    )

    /** The merge the catalog documents: one Swahili verb printed by two German concepts. */
    val leave = card("leave", "verlassen", "kuacha", CardKind.Verb, seedIndex = 5)
    val quit = card("quit", "aufhören", "kuacha", CardKind.Verb, seedIndex = 6)

    /** The mirror merge: one German prompt shown by two concepts with a Swahili word each. */
    val go = card("go", "gehen", "kwenda", CardKind.Verb, seedIndex = 7)
    val walk = card("walk", "gehen", "kutembea", CardKind.Verb, seedIndex = 8)

    private val cards = listOf(knife, language, car, leave, quit, go, walk)

    private val machine = TurnMachine(CatalogAnswerGrader(normalizer, cards), normalizer, meaningNormalizer)

    /** Every fixture card met once: what a choice turn draws its wrong options from. */
    val pool = ChoicePool(cards, reviewCounts = emptyMap(), fresh = emptySet(), citationPrefixes = emptyMap())

    fun produce(
        card: Card,
        firstExposure: Boolean = false,
        arrived: Boolean = false,
        answer: TurnAnswer = TurnAnswer.Typed,
    ): TurnState = machine.begin(
        card, PresentationRole.Produce,
        turnPrompt(card, PresentationRole.Produce, reviewCount = 0, arrived = arrived),
        firstExposure, arrived, T0, pool, answer,
    )

    /** A hear turn: only an arrived word is ever asked by ear. */
    fun hear(card: Card, answer: TurnAnswer = TurnAnswer.Typed, cannotListen: Boolean = false): TurnState = machine.begin(
        card, PresentationRole.Hear,
        turnPrompt(card, PresentationRole.Hear, reviewCount = 0, arrived = true),
        firstExposure = false, arrived = true, nowEpochMillis = T0, pool = pool, answer = answer, cannotListen = cannotListen,
    )

    fun recognize(
        card: Card,
        firstExposure: Boolean = false,
        arrived: Boolean = false,
    ): TurnState = machine.begin(
        card, PresentationRole.Recognize, PromptForm(card.target.text, null),
        firstExposure, arrived, T0, pool,
    )

    /** When an untimed step lands: well past every Easy window, so a test books the plain rating unless it times its answer. */
    const val LATER: Long = T0 + 60_000

    fun step(state: TurnState, intent: TurnIntent, nowMillis: Long = LATER): TurnReduction =
        machine.reduce(state, intent, nowMillis)

    /** The answer missed — a wrong pick on tiles, a blank submit in a field: the card opens. */
    fun opened(state: TurnState): TurnState {
        val choices = state.choices ?: return state(state, TurnIntent.Submit(""))
        return pick(state, choices.options.first { it != choices.answer }, afterMs = 3_000).state
    }

    /** A choice turn with its options up since [T0], then [option] picked [afterMs] later. */
    fun pick(state: TurnState, option: String, afterMs: Long): TurnReduction =
        step(state(state, TurnIntent.ShowOptions, T0), TurnIntent.Choose(option), T0 + afterMs)

    /** [step] where only the next state matters. */
    fun state(state: TurnState, intent: TurnIntent, nowMillis: Long = LATER): TurnState =
        step(state, intent, nowMillis).state
}
