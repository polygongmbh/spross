package net.spross.kern.store

import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import net.spross.kern.box.BoxPlacement
import net.spross.kern.box.OwnWord
import net.spross.kern.box.OwnWords
import net.spross.kern.box.ReportedIssue
import net.spross.kern.box.fsrsParameters
import net.spross.kern.box.origin
import net.spross.kern.box.replayed
import net.spross.kern.fsrs.FsrsScheduler
import net.spross.kern.model.BoxConfig
import net.spross.kern.model.CardKind
import net.spross.kern.model.CardScheduling
import net.spross.kern.model.CardSeed
import net.spross.kern.model.Language
import net.spross.kern.model.MemoryState
import net.spross.kern.model.Rating
import net.spross.kern.model.ReviewLogEntry

/** The store's schema — the same number on a language's file and on an export. */
internal const val STORE_SCHEMA_VERSION: Int = 2

/**
 * One language's stored box (`box-<target>.json` in the App Group), and the
 * envelope an export wraps every language in.
 *
 * A card is `[dueEpochSeconds, [[answerEpochSeconds, rating], …]]` and nothing else: memory,
 * phase and step are replayed from that log on the way in — from the seed a placement gave it ([placed]) where it has one —
 * so the file carries only what a replay cannot give back. `due` is stored for that reason:
 * a retention or ladder change then moves future answers rather than reshuffling every pending date.
 * Timestamps are epoch seconds, which no timezone touches.
 */
@Serializable
internal data class StoredBoxDto(
    /**
     * The known language this box was last studied under, so a document that travels re-opens the pair
     * its progress was made in; absent in a file written before it, where the device's own setting stands.
     */
    val source: String? = null,
    /** cardId → `[due, [[date, rating], …]]`, all seconds. */
    val cards: Map<String, JsonArray> = emptyMap(),
    /**
     * cardId → `[placedAt, stability, difficulty]`: the memory a placement seeded the card with, which its log starts from.
     * A placed card nobody has answered yet is only here, its due following from the seed;
     * kept apart from [cards] so an app older than placement reads past it rather than refusing the file.
     */
    val placed: Map<String, JsonArray> = emptyMap(),
    /** Out of rotation. A word suspended before it was ever answered is only an id here. */
    val suspended: List<String> = emptyList(),
    @SerialName("enqueued") val queued: List<String> = emptyList(),
    val ownWords: List<StoredOwnWordDto> = emptyList(),
    val reportedIssues: List<StoredReportDto> = emptyList(),
    val lastExportAt: Long? = null,
    /** Day key → drill answers that day. */
    val drillDays: Map<String, Int> = emptyMap(),
    /** cardId → when its suspension last changed, seconds. */
    val suspensionChangedAt: Map<String, Long> = emptyMap(),
    /** cardId → when its answers were last dropped, seconds. */
    val forgottenAt: Map<String, Long> = emptyMap(),
    /** Own word id → when it was taken out, seconds. */
    val ownWordsRemovedAt: Map<String, Long> = emptyMap(),
    /** cardId → when it was last queued or unqueued, seconds. */
    val queueChangedAt: Map<String, Long> = emptyMap(),
    /** cardId → when its report was last dismissed or cleared, seconds. */
    val reportsDismissedAt: Map<String, Long> = emptyMap(),
    /** When the box was last reset, seconds. */
    val resetAt: Long? = null,
    /** The placement the box was given; absent where it never was. */
    val placement: StoredPlacementDto? = null,
)

/** Every language in one document — what an export is, and nothing else. */
@Serializable
internal data class StoreDocument(
    val schemaVersion: Int,
    val boxes: Map<String, StoredBoxDto> = emptyMap(),
)

/** `{through, at}`: the last area a placement seeded (absent for none) and when, seconds. */
@Serializable
internal data class StoredPlacementDto(
    val through: String? = null,
    val at: Long,
)

@Serializable
internal data class StoredOwnWordDto(
    val id: String,
    val kind: String,
    val emoji: String? = null,
    /** language → the word in it, exactly as the catalog keys a concept's realizations. */
    val texts: Map<String, String> = emptyMap(),
    val comment: String? = null,
    val addedAt: Long? = null,
)

@Serializable
internal data class StoredReportDto(
    val cardId: String,
    val comment: String? = null,
    val learnerInput: String? = null,
    val reportedAt: Long,
)

// Encoding

/**
 * One language's file: the box's own fields with [STORE_SCHEMA_VERSION] beside them, rather
 * than a version nested under a wrapper nothing else would carry.
 */
internal fun encodeBoxFile(box: StoredBox): String {
    val payload = StoreJson.json
        .encodeToJsonElement(StoredBoxDto.serializer(), storedBoxDto(box)).asMap()
    return StoreJson.encodeSorted(
        JsonElement.serializer(),
        JsonObject(payload + ("schemaVersion" to JsonPrimitive(STORE_SCHEMA_VERSION))),
    )
}

internal fun encodeStore(boxes: StoredBoxes): String = StoreJson.encodeSorted(
    StoreDocument.serializer(),
    StoreDocument(
        schemaVersion = STORE_SCHEMA_VERSION,
        boxes = boxes.boxes.mapValues { (_, box) -> storedBoxDto(box) },
    ),
)

private fun storedBoxDto(box: StoredBox): StoredBoxDto = StoredBoxDto(
    source = box.source,
    // why: a schedule with no answers is a husk carrying nothing but its suspension —
    // it says all it has to say in `suspended`.
    cards = box.scheduling.values.filter { it.log.isNotEmpty() }
        .associate { it.cardId to cardEntry(it) },
    placed = box.scheduling.values.mapNotNull { sched -> sched.seed?.let { sched.cardId to seedEntry(it) } }.toMap(),
    suspended = box.scheduling.values.filter { it.suspended }.map { it.cardId }.sorted(),
    queued = box.queued,
    ownWords = box.ownWords.map { storedOwnWordDto(it) },
    reportedIssues = box.reportedIssues.values.sortedBy { it.cardId }.map {
        StoredReportDto(it.cardId, it.comment, it.learnerInput, it.reportedAt.epochSeconds)
    },
    lastExportAt = box.lastExportAt?.epochSeconds,
    drillDays = box.drillDays,
    suspensionChangedAt = box.suspensionChangedAt.mapValues { it.value.epochSeconds },
    forgottenAt = box.forgottenAt.mapValues { it.value.epochSeconds },
    ownWordsRemovedAt = box.ownWordsRemovedAt.mapValues { it.value.epochSeconds },
    queueChangedAt = box.queueChangedAt.mapValues { it.value.epochSeconds },
    reportsDismissedAt = box.reportsDismissedAt.mapValues { it.value.epochSeconds },
    resetAt = box.resetAt?.epochSeconds,
    placement = box.placement?.let { StoredPlacementDto(it.throughArea, it.at.epochSeconds) },
)

private fun cardEntry(sched: CardScheduling): JsonArray = JsonArray(
    listOf(
        JsonPrimitive(sched.due?.epochSeconds ?: 0L),
        JsonArray(
            sched.log.map { JsonArray(listOf(JsonPrimitive(it.date.epochSeconds), JsonPrimitive(it.rating.value))) },
        ),
    ),
)

private fun seedEntry(seed: CardSeed): JsonArray = JsonArray(
    listOf(
        JsonPrimitive(seed.at.epochSeconds),
        JsonPrimitive(seed.memory.stability),
        JsonPrimitive(seed.memory.difficulty),
    ),
)

private fun storedOwnWordDto(word: OwnWord): StoredOwnWordDto = StoredOwnWordDto(
    id = word.id,
    kind = storedKindName(word.kind),
    emoji = word.emoji,
    texts = word.texts,
    comment = word.comment,
    addedAt = word.addedAt.takeIf { it != Instant.DISTANT_PAST }?.epochSeconds,
)

// Decoding

/** A document this build cannot make sense of. One bad box refuses the whole file. */
internal fun storeFail(message: String): Nothing = throw StoreFormatException(message)

private val targetCode = Regex("[a-z]{2,3}")

/** One language's file, version checked. */
internal fun decodeBoxFile(json: String): StoredBox {
    val obj = parseObject(json, "store")
    val version = (obj["schemaVersion"] as? JsonPrimitive)?.intOrNull
    if (version != STORE_SCHEMA_VERSION) {
        storeFail("unsupported schemaVersion $version (expected $STORE_SCHEMA_VERSION)")
    }
    return dto(obj, "store").toStored("store")
}

/** An export: every language it carries, each one checked. */
internal fun decodeStore(json: String): StoredBoxes {
    val obj = parseObject(json, "export")
    val version = (obj["schemaVersion"] as? JsonPrimitive)?.intOrNull
    if (version != STORE_SCHEMA_VERSION) {
        storeFail("unsupported schemaVersion $version (expected $STORE_SCHEMA_VERSION)")
    }
    val boxes = obj["boxes"] as? JsonObject ?: storeFail("export carries no boxes")
    return StoredBoxes(
        boxes.entries.associate { (target, element) ->
            if (!targetCode.matches(target)) storeFail("invalid target \"$target\"")
            val box = element as? JsonObject ?: storeFail("box $target is not a JSON object")
            target to dto(box, target).toStored(target)
        },
    )
}

private fun parseObject(json: String, where: String): JsonObject = try {
    StoreJson.json.parseToJsonElement(json) as? JsonObject
        ?: storeFail("$where is not a JSON object")
} catch (e: IllegalArgumentException) {
    storeFail("$where is not JSON: ${e.message}")
}

private fun dto(obj: JsonObject, where: String): StoredBoxDto = try {
    StoreJson.json.decodeFromJsonElement(StoredBoxDto.serializer(), obj)
} catch (e: IllegalArgumentException) {
    storeFail("$where: ${e.message}")
}

private fun JsonElement.asMap(): Map<String, JsonElement> =
    (this as? JsonObject)?.toMap() ?: emptyMap()

private fun StoredBoxDto.toStored(target: Language): StoredBox {
    val scheduler = FsrsScheduler(BoxConfig.product().fsrsParameters())
    val suspendedIds = suspended.toSet()
    val seeds = placed.entries.associate { (cardId, entry) -> cardId to entry.toSeed("$target, card \"$cardId\"") }
    val answered = cards.entries.associate { (cardId, entry) ->
        cardId to entry.toScheduling(cardId, target, cardId in suspendedIds, scheduler, seeds[cardId])
    }
    val unanswered = seeds.filterKeys { it !in cards }.mapValues { (id, seed) ->
        try {
            origin(id, seed).copy(suspended = id in suspendedIds)
        } catch (e: IllegalArgumentException) {
            storeFail("$target: placed id \"$id\" is not a card id (${e.message})")
        }
    }
    // A suspension with no answers or placement behind it: the husk the box holds it as.
    val husks = suspendedIds.filter { it !in cards && it !in seeds }.associateWith { id ->
        try {
            CardScheduling(cardId = id, suspended = true)
        } catch (e: IllegalArgumentException) {
            storeFail("$target: suspended id \"$id\" is not a card id (${e.message})")
        }
    }
    return StoredBox(
        source = source,
        scheduling = answered + unanswered + husks,
        queued = queued,
        ownWords = ownWords.map { it.toDomain(target) },
        reportedIssues = reportedIssues.associate { it.cardId to it.toDomain(target) },
        lastExportAt = lastExportAt?.let { Instant.fromEpochSeconds(it) },
        drillDays = drillDays,
        suspensionChangedAt = suspensionChangedAt.mapValues { Instant.fromEpochSeconds(it.value) },
        forgottenAt = forgottenAt.mapValues { Instant.fromEpochSeconds(it.value) },
        ownWordsRemovedAt = ownWordsRemovedAt.mapValues { Instant.fromEpochSeconds(it.value) },
        queueChangedAt = queueChangedAt.mapValues { Instant.fromEpochSeconds(it.value) },
        reportsDismissedAt = reportsDismissedAt.mapValues { Instant.fromEpochSeconds(it.value) },
        resetAt = resetAt?.let { Instant.fromEpochSeconds(it) },
        placement = placement?.let { BoxPlacement(it.through, Instant.fromEpochSeconds(it.at)) },
    )
}

private fun JsonArray.toScheduling(
    cardId: String,
    target: String,
    suspended: Boolean,
    scheduler: FsrsScheduler,
    seed: CardSeed?,
): CardScheduling {
    val where = "$target, card \"$cardId\""
    if (size != 2) storeFail("$where: expected [due, log], got $size entries")
    val due = Instant.fromEpochSeconds(seconds(this[0], where))
    val entries = (this[1] as? JsonArray ?: storeFail("$where: the log is not an array"))
        .map { it.toLogEntry(where) }
    if (entries.isEmpty()) storeFail("$where: a stored card carries at least one answer")
    return try {
        replayed(cardId, due, entries, suspended, scheduler, seed)
    } catch (e: IllegalArgumentException) {
        storeFail("$where: ${e.message}")
    }
}

private fun JsonArray.toSeed(where: String): CardSeed {
    if (size != 3) storeFail("$where: expected [placedAt, stability, difficulty], got $size entries")
    val stability = days(this[1], where)
    if (stability <= 0.0) storeFail("$where: a placed stability is positive, got $stability")
    return CardSeed(
        at = Instant.fromEpochSeconds(seconds(this[0], where)),
        memory = MemoryState(stability = stability, difficulty = days(this[2], where)),
    )
}

private fun days(element: JsonElement, where: String): Double =
    (element as? JsonPrimitive)?.content?.toDoubleOrNull()?.takeIf { it.isFinite() }
        ?: storeFail("$where: \"$element\" is not a number")

private fun JsonElement.toLogEntry(where: String): ReviewLogEntry {
    val pair = this as? JsonArray ?: storeFail("$where: a log entry is not an array")
    if (pair.size != 2) storeFail("$where: expected [date, rating], got ${pair.size} entries")
    val rating = seconds(pair[1], where).toInt()
    return ReviewLogEntry(
        date = Instant.fromEpochSeconds(seconds(pair[0], where)),
        rating = Rating.entries.firstOrNull { it.value == rating }
            ?: storeFail("$where: unknown rating $rating"),
    )
}

private fun seconds(element: JsonElement, where: String): Long =
    (element as? JsonPrimitive)?.content?.toLongOrNull()
        ?: storeFail("$where: \"$element\" is not a whole number")

private fun StoredOwnWordDto.toDomain(target: String): OwnWord {
    if (!OwnWords.owns(id)) {
        storeFail("$target: own word \"$id\" does not carry the ${OwnWords.ID_PREFIX} prefix")
    }
    // why: a bare remark is the one entry that legitimately has no text — it was never
    // meant to become a card. Anything with neither text nor comment says nothing at all.
    if (texts.isEmpty() && comment.isNullOrBlank()) {
        storeFail("$target: own word \"$id\" carries neither a text nor a comment")
    }
    return OwnWord(
        id = id,
        kind = storedKind(kind, id, target),
        emoji = emoji,
        texts = texts,
        comment = comment,
        addedAt = addedAt?.let { Instant.fromEpochSeconds(it) } ?: Instant.DISTANT_PAST,
    )
}

private fun StoredReportDto.toDomain(target: String): ReportedIssue {
    if (cardId.isEmpty()) storeFail("$target: a reported issue carries no card id")
    return ReportedIssue(
        cardId = cardId,
        comment = comment,
        learnerInput = learnerInput,
        reportedAt = Instant.fromEpochSeconds(reportedAt),
    )
}

internal fun storedKindName(kind: CardKind): String = when (kind) {
    CardKind.Noun -> "noun"
    CardKind.Verb -> "verb"
    CardKind.Adjective -> "adjective"
    CardKind.Phrase -> "phrase"
    CardKind.Idiom -> "idiom"
}

private fun storedKind(name: String, id: String, target: String): CardKind = when (name) {
    "noun" -> CardKind.Noun
    "verb" -> CardKind.Verb
    "adjective" -> CardKind.Adjective
    "phrase" -> CardKind.Phrase
    "idiom" -> CardKind.Idiom
    else -> storeFail("$target: own word \"$id\" has unknown kind \"$name\"")
}
