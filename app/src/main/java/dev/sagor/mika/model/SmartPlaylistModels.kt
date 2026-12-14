package dev.sagor.mika.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Serializable
enum class MatchType(val label: String, val connectorLabel: String) {
    ALL("All", "and"),
    ANY("Any", "or")
}

enum class RuleFieldType(val label: String) {
    DATE("Date"),
    NUMBER("Number"),
    CONDITION("Condition"),
    TEXT("Text")
}

@Serializable
enum class RuleField(
    val displayName: String,
    val type: RuleFieldType,
    val unitHint: String = ""
) {
    // Date
    DATE_ADDED("Date Added", RuleFieldType.DATE),
    DATE_MODIFIED("Date Modified", RuleFieldType.DATE),
    YEAR("Year", RuleFieldType.DATE),
    ANY_LISTEN("Any Listen / All Listens", RuleFieldType.DATE),
    FIRST_LISTEN("First Listen", RuleFieldType.DATE),
    LAST_LISTEN("Last Listen", RuleFieldType.DATE),
    FAVOURITED_DATE("Favourited Date", RuleFieldType.DATE),

    // Number
    TOTAL_LISTENS("Total Listens", RuleFieldType.NUMBER),
    TOTAL_LISTENS_BETWEEN_DATES("Total Listens (Between Dates)", RuleFieldType.NUMBER),
    LISTENS_PER_MONTH("Listens per Month", RuleFieldType.NUMBER),
    RATING("Rating", RuleFieldType.NUMBER, "0-5"),
    LAST_PLAYED_POSITION("Last Played Position", RuleFieldType.NUMBER, "sec"),
    PLAYED_PERCENTAGE("Played Percentage", RuleFieldType.NUMBER, "%"),
    DURATION("Duration", RuleFieldType.NUMBER, "sec"),
    SIZE("Size", RuleFieldType.NUMBER, "MB"),
    BITRATE("Bitrate", RuleFieldType.NUMBER, "kbps"),
    SAMPLE_RATE("Sample Rate", RuleFieldType.NUMBER, "Hz"),
    BIT_DEPTH("Bit Depth", RuleFieldType.NUMBER, "bit"),
    TRACK_NUMBER("Track Number", RuleFieldType.NUMBER),
    TRACK_TOTAL("Track Total", RuleFieldType.NUMBER),
    DISC_NUMBER("Disc Number", RuleFieldType.NUMBER),
    DISC_TOTAL("Disc Total", RuleFieldType.NUMBER),
    PLAYLISTS_COUNT("Playlists Count", RuleFieldType.NUMBER),

    // Condition (Boolean)
    LOSSLESS("Lossless", RuleFieldType.CONDITION),
    FAVOURITE("Favourite", RuleFieldType.CONDITION),
    SINGLE("Single", RuleFieldType.CONDITION),
    EXPLICIT("Explicit", RuleFieldType.CONDITION),

    // Text
    TITLE("Title", RuleFieldType.TEXT),
    ALBUM("Album", RuleFieldType.TEXT),
    ARTIST("Artist", RuleFieldType.TEXT),
    ALBUM_ARTIST("Album Artist", RuleFieldType.TEXT),
    COMPOSER("Composer", RuleFieldType.TEXT),
    GENRE("Genre", RuleFieldType.TEXT),
    STYLE("Style", RuleFieldType.TEXT),
    COMMENT("Comment", RuleFieldType.TEXT),
    LANGUAGE("Language", RuleFieldType.TEXT),
    FORMAT("Format", RuleFieldType.TEXT),
    LYRICS("Lyrics", RuleFieldType.TEXT),
    MOODS("Moods", RuleFieldType.TEXT),
    FILE_NAME("File Name", RuleFieldType.TEXT),
    FILENAME_WITHOUT_EXTENSION("Filename without extension", RuleFieldType.TEXT),
    FILE_FULL_PATH("File Full Path", RuleFieldType.TEXT),
    FOLDER_NAME("Folder Name", RuleFieldType.TEXT),
    FOLDER_PATH("Folder Path", RuleFieldType.TEXT),
    EXTENSION("Extension", RuleFieldType.TEXT)
}

@Serializable
enum class RuleOperator(val displayName: String, val shortSymbol: String) {
    // Date
    WITHIN_LAST("Within Last", "is Within Last:"),
    BEFORE("Before", "Before"),
    AFTER("After", "After"),
    DATE_BETWEEN("Between", "Between"),
    MISSING("Missing", "Missing"),
    PRESENT("Present", "Present"),

    // Number
    EQUALS_NUM("=", "="),
    NOT_EQUALS_NUM("≠", "≠"),
    GREATER_THAN(">", ">"),
    LESS_THAN("<", "<"),
    GREATER_OR_EQUAL("≥", "≥"),
    LESS_OR_EQUAL("≤", "≤"),
    NUM_BETWEEN("Between", "Between"),

    // Condition (Boolean)
    IS("Is", "Is"),
    IS_NOT("Is Not", "Is Not"),

    // Text
    CONTAINS("Contains", "Contains"),
    DOES_NOT_CONTAIN("Does Not Contain", "Does Not Contain"),
    EQUALS_TEXT("Equals", "Equals"),
    STARTS_WITH("Starts With", "Starts With"),
    ENDS_WITH("Ends With", "Ends With")
}

@Serializable
enum class DateRelativeUnit(val displayName: String, val approxDays: Long) {
    DAYS("Days", 1L),
    MONTHS("Months", 30L),
    YEARS("Years", 365L)
}

@Serializable
sealed interface RuleValue {
    @Serializable
    data class RelativeDateValue(
        val amount: Int = 10,
        val unit: DateRelativeUnit = DateRelativeUnit.DAYS
    ) : RuleValue

    @Serializable
    data class DateValue(
        val epochMs: Long = System.currentTimeMillis()
    ) : RuleValue

    @Serializable
    data class DateRangeValue(
        val startEpochMs: Long = System.currentTimeMillis() - 30L * 86_400_000L,
        val endEpochMs: Long = System.currentTimeMillis()
    ) : RuleValue

    @Serializable
    data object EmptyDatePresenceValue : RuleValue

    @Serializable
    data class NumberValue(
        val number: Double = 1.0,
        val secondaryNumber: Double = 5.0,
        val startDateEpochMs: Long? = null,
        val endDateEpochMs: Long? = null
    ) : RuleValue

    @Serializable
    data class BooleanValue(
        val flag: Boolean = true
    ) : RuleValue

    @Serializable
    data class TextValue(
        val text: String = ""
    ) : RuleValue
}

@Serializable
enum class SmartSortOption(val displayName: String, val shortName: String) {
    DATE_ADDED_DESC("Date Added (Newest)", "Date Added"),
    DATE_ADDED_ASC("Date Added (Oldest)", "Date Added ↑"),
    DATE_MODIFIED_DESC("Date Modified", "Modified"),
    MOST_PLAYED("Most Played", "Most Played"),
    RECENTLY_PLAYED("Recently Played", "Rec. Played"),
    TITLE_ASC("Title (A–Z)", "Title"),
    ARTIST_ASC("Artist (A–Z)", "Artist"),
    ALBUM_ASC("Album (A–Z)", "Album"),
    DURATION_DESC("Duration (Longest)", "Duration"),
    DURATION_ASC("Duration (Shortest)", "Duration ↑"),
    YEAR_DESC("Year (Newest)", "Year"),
    RATING_DESC("Highest Rated", "Rating"),
    PLAYED_PERCENT_DESC("Played Percentage", "Played %"),
    RANDOM("Random", "Random")
}

@Immutable
@Serializable
data class Rule(
    val id: String = newSmartId(),
    val field: RuleField,
    val operator: RuleOperator,
    val value: RuleValue
)

@Immutable
@Serializable
data class RuleGroup(
    val id: String = newSmartId(),
    val matchType: MatchType = MatchType.ALL,
    val rules: List<Rule> = emptyList()
)

@Immutable
@Serializable
data class SmartPlaylist(
    val id: String = newSmartId(),
    val name: String,
    val groupMatchType: MatchType = MatchType.ALL,
    val groups: List<RuleGroup> = emptyList(),
    val limit: Int? = null,
    val sortBy: SmartSortOption = SmartSortOption.DATE_ADDED_DESC,
    val createdAt: Long = System.currentTimeMillis(),
    val lastPlayedAt: Long = 0L
)

@Immutable
data class SmartPlaylistWithSongs(
    val smartPlaylist: SmartPlaylist,
    val songs: List<Song> = emptyList(),
    val matchingCount: Int = songs.size
) {
    val totalDurationMs: Long get() = songs.sumOf { it.durationMs }
}

fun newSmartId(): String = UUID.randomUUID().toString()

fun operatorsForField(field: RuleField): List<RuleOperator> = when (field.type) {
    RuleFieldType.DATE -> buildList {
        add(RuleOperator.WITHIN_LAST)
        add(RuleOperator.BEFORE)
        add(RuleOperator.AFTER)
        add(RuleOperator.DATE_BETWEEN)
        if (field == RuleField.ANY_LISTEN ||
            field == RuleField.FIRST_LISTEN ||
            field == RuleField.LAST_LISTEN ||
            field == RuleField.FAVOURITED_DATE
        ) {
            add(RuleOperator.MISSING)
            add(RuleOperator.PRESENT)
        }
    }
    RuleFieldType.NUMBER -> listOf(
        RuleOperator.EQUALS_NUM,
        RuleOperator.NOT_EQUALS_NUM,
        RuleOperator.GREATER_THAN,
        RuleOperator.LESS_THAN,
        RuleOperator.GREATER_OR_EQUAL,
        RuleOperator.LESS_OR_EQUAL,
        RuleOperator.NUM_BETWEEN
    )
    RuleFieldType.CONDITION -> listOf(
        RuleOperator.IS,
        RuleOperator.IS_NOT
    )
    RuleFieldType.TEXT -> listOf(
        RuleOperator.CONTAINS,
        RuleOperator.DOES_NOT_CONTAIN,
        RuleOperator.EQUALS_TEXT,
        RuleOperator.STARTS_WITH,
        RuleOperator.ENDS_WITH
    )
}

fun defaultOperatorForField(field: RuleField): RuleOperator = when (field) {
    RuleField.ANY_LISTEN -> RuleOperator.MISSING
    else -> operatorsForField(field).first()
}

fun defaultValueFor(field: RuleField, operator: RuleOperator): RuleValue {
    val now = System.currentTimeMillis()
    val thirtyDaysAgo = now - 30L * 86_400_000L
    return when (field.type) {
        RuleFieldType.DATE -> when (operator) {
            RuleOperator.WITHIN_LAST -> RuleValue.RelativeDateValue(amount = 10, unit = DateRelativeUnit.DAYS)
            RuleOperator.DATE_BETWEEN -> RuleValue.DateRangeValue(startEpochMs = thirtyDaysAgo, endEpochMs = now)
            RuleOperator.MISSING, RuleOperator.PRESENT -> RuleValue.EmptyDatePresenceValue
            else -> RuleValue.DateValue(epochMs = thirtyDaysAgo)
        }
        RuleFieldType.NUMBER -> {
            val defaultNum = when (field) {
                RuleField.RATING -> 4.0
                RuleField.DURATION -> 180.0
                RuleField.BITRATE -> 320.0
                RuleField.SAMPLE_RATE -> 44100.0
                RuleField.BIT_DEPTH -> 16.0
                RuleField.PLAYED_PERCENTAGE -> 50.0
                RuleField.SIZE -> 5.0
                else -> 1.0
            }
            val secondary = when (field) {
                RuleField.RATING -> 5.0
                RuleField.DURATION -> 300.0
                RuleField.BITRATE -> 1411.0
                RuleField.PLAYED_PERCENTAGE -> 100.0
                else -> defaultNum + 5.0
            }
            if (field == RuleField.TOTAL_LISTENS_BETWEEN_DATES) {
                RuleValue.NumberValue(
                    number = defaultNum,
                    secondaryNumber = secondary,
                    startDateEpochMs = thirtyDaysAgo,
                    endDateEpochMs = now
                )
            } else {
                RuleValue.NumberValue(number = defaultNum, secondaryNumber = secondary)
            }
        }
        RuleFieldType.CONDITION -> RuleValue.BooleanValue(flag = true)
        RuleFieldType.TEXT -> RuleValue.TextValue(text = "")
    }
}

fun coerceRuleValueFor(
    field: RuleField,
    operator: RuleOperator,
    existing: RuleValue
): RuleValue {
    val fallback = defaultValueFor(field, operator)
    return when (field.type) {
        RuleFieldType.DATE -> when (operator) {
            RuleOperator.WITHIN_LAST -> existing as? RuleValue.RelativeDateValue ?: fallback
            RuleOperator.DATE_BETWEEN -> existing as? RuleValue.DateRangeValue ?: fallback
            RuleOperator.MISSING, RuleOperator.PRESENT -> RuleValue.EmptyDatePresenceValue
            else -> existing as? RuleValue.DateValue ?: fallback
        }
        RuleFieldType.NUMBER -> {
            val prev = existing as? RuleValue.NumberValue
            if (field == RuleField.TOTAL_LISTENS_BETWEEN_DATES) {
                val now = System.currentTimeMillis()
                RuleValue.NumberValue(
                    number = prev?.number ?: 1.0,
                    secondaryNumber = prev?.secondaryNumber ?: 10.0,
                    startDateEpochMs = prev?.startDateEpochMs ?: (now - 30L * 86_400_000L),
                    endDateEpochMs = prev?.endDateEpochMs ?: now
                )
            } else {
                prev ?: fallback
            }
        }
        RuleFieldType.CONDITION -> existing as? RuleValue.BooleanValue ?: fallback
        RuleFieldType.TEXT -> existing as? RuleValue.TextValue ?: fallback
    }
}

fun formatSmartRuleSummary(rule: Rule): String {
    val op = rule.operator
    val field = rule.field
    val unitSuffix = if (field.unitHint.isNotBlank()) " ${field.unitHint}" else ""
    return when (val v = rule.value) {
        is RuleValue.RelativeDateValue -> {
            val unitWord = if (v.amount == 1) v.unit.displayName.removeSuffix("s") else v.unit.displayName
            "${op.shortSymbol} ${v.amount} $unitWord"
        }
        is RuleValue.DateValue -> "${op.displayName} ${formatShortDate(v.epochMs)}"
        is RuleValue.DateRangeValue -> "${formatShortDate(v.startEpochMs)} – ${formatShortDate(v.endEpochMs)}"
        RuleValue.EmptyDatePresenceValue -> op.displayName
        is RuleValue.NumberValue -> {
            val numStr = formatRuleNumber(v.number)
            val base = if (op == RuleOperator.NUM_BETWEEN) {
                "${formatRuleNumber(v.number)} – ${formatRuleNumber(v.secondaryNumber)}$unitSuffix"
            } else {
                "${op.shortSymbol} $numStr$unitSuffix"
            }
            if (field == RuleField.TOTAL_LISTENS_BETWEEN_DATES && v.startDateEpochMs != null && v.endDateEpochMs != null) {
                "$base (${formatShortDate(v.startDateEpochMs)} – ${formatShortDate(v.endDateEpochMs)})"
            } else {
                base
            }
        }
        is RuleValue.BooleanValue -> {
            val boolText = if (v.flag) "True" else "False"
            "${op.displayName} $boolText"
        }
        is RuleValue.TextValue -> {
            val txt = v.text.trim()
            if (txt.isEmpty()) "${op.displayName} \"\"" else "${op.displayName} \"$txt\""
        }
    }
}

internal fun formatRuleNumber(value: Double): String {
    val asLong = value.toLong()
    return if (value == asLong.toDouble()) asLong.toString() else String.format(Locale.US, "%.1f", value)
}

internal fun formatShortDate(epochMs: Long): String {
    if (epochMs <= 0L) return "—"
    return SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(epochMs))
}
