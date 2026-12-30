package net.spross.kern.trainer

import net.spross.kern.catalog.DateDrillContent
import net.spross.kern.catalog.DateEntry
import net.spross.kern.catalog.DateNames
import net.spross.kern.catalog.DatePattern

/**
 * What a dates question asks — the ladder's Sprossen, in ladder order.
 *
 * [NameChoice] is the only one that is TAPPED rather than written: the same nineteen names
 * the two Sprossen above it ask for, offered on four tiles ([DateDrillChoices]).
 */
enum class DateTaskKind {
    NameChoice,
    Weekday,
    Month,
    DayAndMonth,
    FullDate,
    FullDateWithYear,
}

/**
 * One dates question: what stands on the card, and every reading the answer language
 * accepts for it. Built whole by [DateDrill] — the bare-name Sprossen from the authored
 * calendar, the assembled Sprossen by filling the answer side's pattern with the drawn parts.
 */
data class DateDrillTask(
    val kind: DateTaskKind,
    /** The drawn identity inside [kind] — indexes and digits, never a rendering. */
    val id: String,
    /** A prompt-side name on the bare Sprossen; the date in the prompt side's digits above them. */
    override val promptText: String,
    /** Every reading that grades correct, canonical first. */
    val accepted: List<String>,
    /** The reading the reveal teaches — one of [accepted], drawn where the language says a date two ways. */
    override val display: String,
    /**
     * The tiles a [DateTaskKind.NameChoice] question is answered off, in render order and
     * including [display]; null on every written Sprosse. A tapped tile is submitted as the
     * text it carries, so nothing below grades a choice any differently ([DateDrillChoices]).
     */
    val choices: List<String>? = null,
    /**
     * The drawn date in the PROMPT side's own digits, where the question is about a date at
     * all — `3.6.`, `3.6.2026` — and null on the bare names.
     *
     * Carried rather than re-read off [promptText], which prints a weekday abbreviation in
     * front of it on the assembled Sprossen: a parse wants the date and not the card's
     * printing of it ([DateDrillParsing]), and cutting one out of the other would make a
     * rendering the source of a rule.
     */
    val dateDigits: String? = null,
    /**
     * Whether the answer is a DATE rather than a reading — a reversed numeric Sprosse, where
     * the card carries the words and the run wants them written down ([DateDrillParsing]).
     * The one thing the direction decides below kern: which keyboard the field asks for, and
     * that the placeholder names digits rather than a language.
     */
    val digits: Boolean = false,
) : PairDrillTask

/** One draw: the task and the Sprosse it was found on — a null task ends the run. */
data class DateDrillDraw(val task: DateDrillTask?, val sprosse: Int)

/** One calendar name as the reference table shows it — both sides, and the date-only forms. */
data class DateReferenceRow(
    val source: String,
    val target: String,
    /** The target side's other taught lexemes (de `Sonnabend`) — accept-only spellings stay out. */
    val teaches: List<String>,
    /** The target side's short form — weekdays only; a reversed run's prompts wear the source's. */
    val abbr: String?,
    /** What the name becomes inside a date, where that differs (uk `березня`). */
    val dateForm: String?,
) {
    /**
     * What else the learned name answers to, as one line:
     * the short form the prompt wears, the other lexemes, and the in-a-date form;
     * null where there is none.
     */
    val otherForms: String?
        get() = (listOfNotNull(abbr) + teaches + listOfNotNull(dateForm))
            .takeIf { it.isNotEmpty() }?.joinToString(REFERENCE_SEPARATOR)
}

/** What joins the forms on one reference caption line. */
internal const val REFERENCE_SEPARATOR = " · "

/** The reference table's two halves, weekdays before months. */
data class DateReferenceGroup(val kind: DateTaskKind, val rows: List<DateReferenceRow>)

/**
 * How a drawn question becomes a [DateDrillTask]: the bare names straight off the joined
 * calendar, the assembled Sprossen by filling the answer side's pattern with every reading
 * of every part — the day from [TrainerLanguagePack.dateDay], the year from
 * [TrainerLanguagePack.dateYear]. [DateDrill] owns WHAT is drawn; this object owns what it looks like.
 */
internal object DateDrillTasks {

    /** Years an assembled date may draw: both the hundred- and the thousand-counted centuries. */
    val YEARS: IntRange = 1900..2099

    /** The enumerable Sprossen' whole pools; the assembled kinds are drawn, never enumerated. */
    fun pool(content: DateDrillContent, kind: DateTaskKind, reverse: Boolean): List<DateDrillTask> =
        when (kind) {
            DateTaskKind.Weekday -> content.weekdays.map { name(kind, it, reverse) }
            DateTaskKind.Month -> content.months.map { name(kind, it, reverse) }
            else -> emptyList()
        }

    fun name(kind: DateTaskKind, entry: DateEntry, reverse: Boolean): DateDrillTask {
        val answer = entry.answer(reverse)
        return DateDrillTask(
            kind = kind,
            id = entry.index.toString(),
            promptText = entry.prompt(reverse).text,
            accepted = listOf(answer.text) + answer.teaches + answer.accepts,
            display = answer.text,
        )
    }

    fun dayMonth(content: DateDrillContent, day: Int, monthIndex: Int): DateDrillTask {
        val pattern = content.patterns.dayMonth
        val slots = listOf(
            "{day}" to Numbers.pack(content.target).dateDay(day),
            "{month}" to dateForms(content.months[monthIndex].target),
        )
        return DateDrillTask(
            kind = DateTaskKind.DayAndMonth,
            id = "$day.${monthIndex + 1}",
            promptText = numericDayMonth(content.numeric, day, monthIndex + 1),
            accepted = fill(pattern, slots),
            display = taught(pattern, day, slots),
            dateDigits = numericDayMonth(content.numeric, day, monthIndex + 1),
        )
    }

    fun fullDate(
        content: DateDrillContent,
        weekdayIndex: Int,
        day: Int,
        monthIndex: Int,
    ): DateDrillTask {
        val weekday = content.weekdays[weekdayIndex]
        val pattern = content.patterns.date
        val slots = listOf(
            "{weekday}" to dateForms(weekday.target),
            "{day}" to Numbers.pack(content.target).dateDay(day),
            "{month}" to dateForms(content.months[monthIndex].target),
        )
        return DateDrillTask(
            kind = DateTaskKind.FullDate,
            id = "$weekdayIndex:$day.${monthIndex + 1}",
            promptText = "${abbr(weekday)}, ${numericDayMonth(content.numeric, day, monthIndex + 1)}",
            accepted = fill(pattern, slots),
            display = taught(pattern, day, slots),
            dateDigits = numericDayMonth(content.numeric, day, monthIndex + 1),
        )
    }

    /**
     * [weekdayFree] reads the date without naming its weekday — what a REVERSED run wants,
     * where the answer is the date in digits and a weekday on the card would be shown and
     * then thrown away ([DateDrillParsing.datedWithoutWeekday]).
     */
    fun fullDateWithYear(
        content: DateDrillContent,
        day: Int,
        monthIndex: Int,
        year: Int,
        weekdayFree: Boolean,
    ): DateDrillTask {
        // why: once the year fixes the date the weekday is a fact — computed, never drawn,
        // so the card never states a date that does not exist.
        val weekday = content.weekdays[weekdayIndex(year, monthIndex + 1, day)]
        val pack = Numbers.pack(content.target)
        val authored = requireNotNull(content.patterns.dateWithYear) {
            "no dateWithYear pattern for ${content.target}"
        }
        val pattern = if (weekdayFree) {
            DateDrillParsing.datedWithoutWeekday(content.patterns) ?: authored
        } else {
            authored
        }
        val slots = listOf(
            // why: still filled where the composed pattern names no weekday — a slot nothing
            // mentions simply never substitutes, and the fallback pattern does mention it.
            "{weekday}" to dateForms(weekday.target),
            "{day}" to pack.dateDay(day),
            "{month}" to dateForms(content.months[monthIndex].target),
            "{year}" to pack.dateYear(year.toLong()),
        )
        val numeric = content.numeric
            .replace("{d}", day.toString())
            .replace("{m}", (monthIndex + 1).toString())
            .replace("{y}", year.toString())
        return DateDrillTask(
            kind = DateTaskKind.FullDateWithYear,
            id = "$day.${monthIndex + 1}.$year",
            promptText = "${abbr(weekday)}, $numeric",
            accepted = fill(pattern, slots),
            display = taught(pattern, day, slots),
            dateDigits = numeric,
        )
    }

    /** ISO weekday of a date, 0 = Monday — Sakamoto's method, no clock and no calendar API. */
    fun weekdayIndex(year: Int, month: Int, day: Int): Int {
        val y = if (month < 3) year - 1 else year
        val sundayFirst = (y + y / 4 - y / 100 + y / 400 + SAKAMOTO[month - 1] + day) % 7
        return (sundayFirst + 6) % 7
    }

    fun daysIn(monthIndex: Int): Int = DAYS[monthIndex]

    fun daysIn(monthIndex: Int, year: Int): Int =
        if (monthIndex == 1 && !leap(year)) 28 else DAYS[monthIndex]

    /**
     * Every form a name takes inside an assembled date. Where a [DateNames.dateForm] is
     * authored the date declines, and only that form is known to — a declined synonym
     * would be invented. Everywhere else the name stands as it is, so whatever a bare
     * answer accepts an assembled one accepts too (de `Sonnabend, der dritte März`).
     */
    private fun dateForms(name: DateNames): List<String> =
        name.dateForm?.let(::listOf) ?: (listOf(name.text) + name.teaches + name.accepts)

    /** The accepted set: each pattern form crossed with every reading of every part. */
    private fun fill(pattern: DatePattern, slots: List<Pair<String, List<String>>>): List<String> {
        val elided = pattern.elided
        if (elided == null) {
            var forms = pattern.forms
            for ((marker, options) in slots) {
                forms = forms.flatMap { form -> options.map { form.replace(marker, it) } }
            }
            return forms.distinct()
        }
        val daySlot = slots.firstOrNull { it.first == "{day}" }?.second.orEmpty()
        val otherSlots = slots.filterNot { it.first == "{day}" }
        val canonicalForms = daySlot.map { day ->
            val template = if (startsWithVowel(day)) elided else pattern.text
            template.replace("{day}", day)
        }
        val alternateForms = (pattern.teaches + pattern.accepts).flatMap { template ->
            daySlot.map { day -> template.replace("{day}", day) }
        }
        var forms = canonicalForms + alternateForms
        for ((marker, options) in otherSlots) {
            forms = forms.flatMap { form -> options.map { form.replace(marker, it) } }
        }
        return forms.distinct()
    }

    /**
     * The reading the reveal teaches. A language that genuinely says its date two ways
     * ([DatePattern.teaches]) shows both across a run rather than teaching one and merely
     * tolerating the other, and the day it asks about decides which — the drawn date is
     * already the question's identity, so the turn needs no draw of its own. Every part
     * takes its canonical reading, so the result is always one of [fill]'s.
     */
    private fun taught(pattern: DatePattern, day: Int, slots: List<Pair<String, List<String>>>): String {
        val taught = pattern.taught
        val picked = taught[(day - 1) % taught.size]
        val elided = pattern.elided
        val canonicalDay = slots.firstOrNull { it.first == "{day}" }?.second?.firstOrNull()
        val base = if (picked == pattern.text && elided != null && canonicalDay != null && startsWithVowel(canonicalDay)) {
            elided
        } else {
            picked
        }
        return slots.fold(base) { form, (marker, options) ->
            form.replace(marker, options.first())
        }
    }

    private fun startsWithVowel(word: String): Boolean =
        word.firstOrNull()?.lowercaseChar() in VOWELS

    private val VOWELS = setOf('a', 'e', 'i', 'o', 'u')

    /**
     * The numeric format with its year dropped, for the Sprossen that ask no year. The year
     * leaves with the separator that joined it on — except a "." standing before it,
     * which is the ordinal dot de/uk write after every number ("3.3."), not a joiner.
     */
    private fun numericDayMonth(numeric: String, day: Int, month: Int): String {
        val at = numeric.indexOf("{y}")
        val bare = when {
            at < 0 -> numeric
            at == 0 -> numeric.removeRange(0, minOf(numeric.length, 4))
            else -> numeric.removeRange(if (numeric[at - 1] == '.') at else at - 1, at + 3)
        }
        return bare.replace("{d}", day.toString()).replace("{m}", month.toString())
    }

    private fun abbr(weekday: DateEntry): String =
        checkNotNull(weekday.source.abbr) { "weekday without abbr on the prompt side" }

    private fun leap(year: Int): Boolean = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)

    /** Days each month can carry — February keeps its 29th, so a yearless draw reaches all 366. */
    private val DAYS = intArrayOf(31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

    private val SAKAMOTO = intArrayOf(0, 3, 2, 5, 0, 3, 5, 1, 4, 6, 2, 4)

    private fun DateEntry.prompt(reverse: Boolean) = if (reverse) target else source

    private fun DateEntry.answer(reverse: Boolean) = if (reverse) source else target
}
