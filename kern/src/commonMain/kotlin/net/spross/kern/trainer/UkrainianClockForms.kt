package net.spross.kern.trainer

/**
 * The word tables [UkrainianClock] reads its hours and minutes out of.
 *
 * Hour ordinals are feminine, agreeing with година, and each construction takes its
 * own case: `друга година` (nominative), `на другу` (accusative), `по другій` /
 * `о другій` (locative), `до другої` / `пів другої` (genitive). Minutes count хвилина, also
 * feminine — the numeral agrees with it and the noun takes the Slavic count form.
 */
internal object UkrainianClockForms {

    // index 1..12
    val nominative = listOf("", "пе́рша", "дру́га", "тре́тя", "четве́рта", "п'я́та", "шо́ста", "сьо́ма", "во́сьма", "дев'я́та", "деся́та", "одина́дцята", "двана́дцята")
    val accusative = listOf("", "пе́ршу", "дру́гу", "тре́тю", "четве́рту", "п'я́ту", "шо́сту", "сьо́му", "во́сьму", "дев'я́ту", "деся́ту", "одина́дцяту", "двана́дцяту")
    val locative = listOf("", "пе́ршій", "дру́гій", "тре́тій", "четве́ртій", "п'я́тій", "шо́стій", "сьо́мій", "во́сьмій", "дев'я́тій", "деся́тій", "одина́дцятій", "двана́дцятій")
    val genitive = listOf("", "пе́ршої", "дру́гої", "тре́тьої", "четве́ртої", "п'я́тої", "шо́стої", "сьо́мої", "во́сьмої", "дев'я́тої", "деся́тої", "одина́дцятої", "двана́дцятої")

    /** The official register's ordinals, index 0..23 — timetables, news, announcements. */
    val official = listOf(
        "нульова́", "пе́рша", "дру́га", "тре́тя", "четве́рта", "п'я́та", "шо́ста", "сьо́ма",
        "во́сьма", "дев'я́та", "деся́та", "одина́дцята", "двана́дцята", "трина́дцята",
        "чотирна́дцята", "п'ятна́дцята", "шістна́дцята", "сімна́дцята", "вісімна́дцята",
        "дев'ятна́дцята", "двадця́та", "два́дцять пе́рша", "два́дцять дру́га", "два́дцять тре́тя",
    )

    /** [official] in the locative «о» governs: `два́дцять пе́рша` → `два́дцять пе́ршій`. */
    val officialLocative = official.map {
        if (it.endsWith("а\u0301")) it.dropLast(2) + "і\u0301й" else it.dropLast(1) + "ій"
    }

    /** The time-when preposition on a locative hour: «о» before a consonant, «об» before a vowel. */
    fun at(locative: String): String = if (locative.first() in "аеєиіїоуюя") "об $locative" else "о $locative"

    /** 1..12 from a 24-hour hour, twelve for both noons. */
    fun index(hour: Int): Int = (hour % 12).let { if (it == 0) 12 else it }

    /**
     * The parts of the day that fit the hour the READING NAMES, canonical first.
     * Which hour that is depends on the construction: `друга година` and the digital
     * readings name their own hour, while `на третю` / `пів на третю` / `за чверть
     * третя` all name the COMING one — so 11:45 is `за чверть дванадцята дня`, not
     * `ранку`, and 17:45 is `за чверть шоста вечора`, not `дня`.
     * Boundaries overlap where speakers do; both readings are accepted there.
     */
    fun dayParts(namedHour: Int): List<String> = when (namedHour) {
        0, 1, 2 -> listOf("но́чі")
        3 -> listOf("но́чі", "ра́нку")
        in 4..11 -> listOf("ра́нку")
        in 12..16 -> listOf("дня")
        17 -> listOf("ве́чора", "дня")
        in 18..22 -> listOf("ве́чора")
        else -> listOf("ве́чора", "но́чі")
    }

    /** 1 → хвили́на/хвили́ну, 2–4 → хвили́ни, else (11–14 included) → хвили́н. */
    fun minuteNoun(n: Int, accusative: Boolean = false): String = when {
        n % 100 in 11..14 -> "хвили́н"
        n % 10 == 1 -> if (accusative) "хвили́ну" else "хвили́на"
        n % 10 in 2..4 -> "хвили́ни"
        else -> "хвили́н"
    }

    /** Feminine numeral for a minute count: `дві хвили́ни`, `двадцять одна хвилина`. */
    fun minuteNumeral(n: Int): String = UkrainianNumbers.feminine(n.toLong())

    /** The same numeral under `за`, which governs the accusative: `за одну́ хвили́ну`. */
    fun minuteNumeralAccusative(n: Int): String =
        minuteNumeral(n).let { if (it.endsWith("одна")) it.dropLast(4) + "одну́" else it }
}
