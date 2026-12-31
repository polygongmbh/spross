package net.spross.kern.model

/**
 * A Swahili noun class as its singular and plural prefix, the pair a learner meets on the card.
 * [label] is the rules sheet's own notation (`catalog/rules/sw.json`), so the card's line finds its row there.
 */
enum class NounClass(val label: String) {
    M_WA("M-/WA-"),
    M_MI("M-/MI-"),
    KI_VI("KI-/VI-"),
    JI_MA("JI-/MA-"),
    N("N-"),
    U("U-"),
    PA("PA-"),
    ;

    companion object {
        /** `grammar.class` as the catalog spells it, null where it names no class. */
        fun of(name: String): NounClass? = entries.firstOrNull { it.name == name }
    }
}

/**
 * The class of the noun [card] teaches: `grammar.class` where the catalog states it, else what its
 * singular and plural settle between them; null for every other word and where neither says.
 *
 * It is the class the noun AGREES in, so a person or an animal is M-/WA- whatever its prefix —
 * a plural in `ma-` or `vi-` cannot show that, which is why such a noun states its class.
 */
fun nounClass(card: Card): NounClass? {
    val noun = card.target
    if (card.kind != CardKind.Noun || noun.lang != "sw") return null
    noun.grammar["class"]?.let { return NounClass.of(it) }
    val plural = noun.forms.firstOrNull { it.tag == FormTag.PLURAL } ?: return null
    return nounClass(noun.text, plural.text)
}

/**
 * The noun class worth printing beside the plural: null when the card's own
 * singular/plural pair already derives the same class ([nounClass(String, String)]),
 * save `U-` nouns with a `ma-` plural (`ugonjwa` → `magonjwa`) that would read like `JI-/MA-`.
 * Shows whenever there is no plural form (`= Pl. · Klasse N-`) or agreement overrides
 * the prefix (`Pl. marafiki · Klasse M-/WA-`).
 */
fun shownNounClass(card: Card): NounClass? {
    val actual = nounClass(card) ?: return null
    val plural = card.target.forms.firstOrNull { it.tag == FormTag.PLURAL }?.text ?: return actual
    val derived = nounClass(card.target.text, plural)
    if (derived != actual) return actual
    if (actual == NounClass.U && plural.startsWith("ma")) return actual
    return null
}

/** The class a pair settles, read off its first words; null where singular and plural do not tell. */
internal fun nounClass(singular: String, plural: String): NounClass? {
    val (one, link) = singular.split(" ").let { it.first() to it.getOrNull(1) }
    val (many, manyLink) = plural.split(" ").let { it.first() to it.getOrNull(1) }
    return when {
        // An unchanged noun shows its class in the linking word alone: saa ya kengele → saa za kengele.
        one == many -> NounClass.N.takeIf { link == "ya" && manyLink == "za" }
        one.startsWith("m") && many.startsWith("mi") -> NounClass.M_MI
        one.startsWith("m") && many.startsWith("w") -> NounClass.M_WA
        (one.startsWith("ki") || one.startsWith("ch")) && many.startsWith("v") -> NounClass.KI_VI
        many == "ma$one" -> NounClass.JI_MA
        // u- goes for good before the plural's own prefix: ugonjwa → magonjwa, ufunguo → funguo.
        one.startsWith("u") || (one.startsWith("w") && many.startsWith("ny")) -> NounClass.U
        many.startsWith("ma") || many.startsWith("me") -> NounClass.JI_MA
        else -> null
    }
}
