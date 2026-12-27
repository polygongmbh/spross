package net.spross.kern.model

/** Language code from `catalog/languages.json` — an open set, deliberately not an enum. */
typealias Language = String

/** Per-language metadata from `catalog/languages.json`. */
data class LanguageInfo(
    val code: Language,
    /** The language's own name for itself ("Deutsch", "Українська") — pickers use this. */
    val name: String,
    /** English exonym ("German", "Ukrainian"). */
    val englishName: String,
    /** Exactly one emoji flag sequence (sw uses 🇹🇿). */
    val flag: String,
    /**
     * Infinitive citation prefixes (en `"to "`, sw `"ku"`/`"kw"`).
     * A leading occurrence of any entry is optional when grading verb input.
     * Entries preserve authored whitespace (`"to "` keeps its trailing space).
     */
    val optionalVerbPrefixes: List<String> = emptyList(),
    /**
     * Leading particles a citation form carries that are not the word itself (de `"sich "`,
     * fr `"se "`/`"s'"`). Grading leaves them alone; only a recording may leave one out.
     */
    val detachableParticles: List<String> = emptyList(),
    /** The language's articles; ONE leading listed article is optional when grading. */
    val articles: List<String> = emptyList(),
    /**
     * Established lossless ASCII spellings of single letters (de `ä`→`ae`, `ö`→`oe`, `ü`→`ue`),
     * keyed by the lowercase single-character letter. Grading folds them on both sides like
     * `ß`→`ss`, so the digraph spelling is exact rather than a slip — a language that lists
     * none (every one but German today) folds nothing.
     */
    val diacriticDigraphs: Map<String, String> = emptyMap(),
    /** The write-out field's request, said in this language ("Einmal auf Deutsch abschreiben"). */
    val writeOut: String? = null,
    /** What a word typed in the other language is told, said in this one ("Auf Deutsch, bitte"). */
    val reminder: String? = null,
)
