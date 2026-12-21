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
    ANY_LISTEN("Listen History", RuleFieldType.DATE),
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
    ENDS_WITH("Ends With", "Ends With"),
    REGEX("Regex", "Matches Regex")
}

@Serializable
enum class DateRelativeUnit(val displayName: String, val approxDays: Long) {
    DAYS("Days", 1L),
    WEEKS("Weeks", 7L),
    MONTHS("Months", 30L),
    YEARS("Years", 365L)
}

@Serializable
enum class LimitSelectionMode(val label: String, val description: String) {
    TOP_BY_SORT("Top by sort", "Keep tracks from the top of the sorted list"),
    RANDOM("Random selection", "Pick random tracks from matching results"),
    NEWEST_ADDED("Newest added", "Keep most recently added matching tracks"),
    OLDEST_ADDED("Oldest added", "Keep oldest added matching tracks"),
    MOST_PLAYED("Most played", "Keep highest play-count matching tracks")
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
enum class SmartSortOption(
    val displayName: String,
    val shortName: String,
    val defaultAscending: Boolean = false
) {
    DATE_ADDED_DESC("Date Added (Newest)", "Date Added", false),
    DATE_ADDED_ASC("Date Added (Oldest)", "Date Added ↑", true),
    DATE_MODIFIED_DESC("Date Modified", "Modified", false),
    MOST_PLAYED("Most Played", "Most Played", false),
    RECENTLY_PLAYED("Recently Played", "Rec. Played", false),
    TITLE_ASC("Title (A–Z)", "Title", true),
    ARTIST_ASC("Artist (A–Z)", "Artist", true),
    ALBUM_ASC("Album (A–Z)", "Album", true),
    DURATION_DESC("Duration (Longest)", "Duration", false),
    DURATION_ASC("Duration (Shortest)", "Duration ↑", true),
    YEAR_DESC("Year (Newest)", "Year", false),
    RATING_DESC("Highest Rated", "Rating", false),
    PLAYED_PERCENT_DESC("Played Percentage", "Played %", false),
    RANDOM("Random", "Random", false)
}

@Immutable
@Serializable
data class Rule(
    val id: String = newSmartId(),
    val field: RuleField,
    val operator: RuleOperator,
    val value: RuleValue,
    val isNegated: Boolean = false,
    val isEnabled: Boolean = true
) {
    fun hasIncompleteValue(): Boolean {
        if (!isEnabled) return false
        return when (field.type) {
            RuleFieldType.TEXT -> {
                val txt = (value as? RuleValue.TextValue)?.text?.trim().orEmpty()
                if (txt.isEmpty()) true
                else if (operator == RuleOperator.REGEX) runCatching { Regex(txt) }.isFailure
                else false
            }
            RuleFieldType.NUMBER -> {
                val nv = value as? RuleValue.NumberValue ?: return true
                nv.number.isNaN() || (operator == RuleOperator.NUM_BETWEEN && nv.secondaryNumber.isNaN())
            }
            RuleFieldType.DATE -> when (operator) {
                RuleOperator.WITHIN_LAST -> ((value as? RuleValue.RelativeDateValue)?.amount ?: 0) <= 0
                RuleOperator.BEFORE, RuleOperator.AFTER -> ((value as? RuleValue.DateValue)?.epochMs ?: 0L) <= 0L
                RuleOperator.DATE_BETWEEN -> {
                    val dr = value as? RuleValue.DateRangeValue ?: return true
                    dr.startEpochMs <= 0L || dr.endEpochMs <= 0L
                }
                else -> false
            }
            RuleFieldType.CONDITION -> false
        }
    }
}

@Immutable
@Serializable
data class RuleGroup(
    val id: String = newSmartId(),
    val matchType: MatchType = MatchType.ALL,
    val rules: List<Rule> = emptyList(),
    val childGroups: List<RuleGroup> = emptyList()
) {
    fun totalRuleCount(): Int = rules.size + childGroups.sumOf { it.totalRuleCount() }

    fun allRulesRecursive(): List<Rule> = rules + childGroups.flatMap { it.allRulesRecursive() }

    fun isEmpty(): Boolean = rules.isEmpty() && childGroups.all { it.isEmpty() }
}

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
    val lastPlayedAt: Long = 0L,
    val updatedAt: Long = createdAt,
    val sortAscending: Boolean? = null,
    val secondarySortBy: SmartSortOption? = null,
    val secondarySortAscending: Boolean? = null,
    val shuffleResult: Boolean = false,
    val maxDurationMinutes: Int? = null,
    val limitSelectionMode: LimitSelectionMode = LimitSelectionMode.TOP_BY_SORT,
    val isAutoUpdate: Boolean = true,
    val cachedSongIds: List<Long> = emptyList(),
    val includeFolders: List<String> = emptyList(),
    val excludeFolders: List<String> = emptyList(),
    val includeAlbums: List<String> = emptyList(),
    val includeArtists: List<String> = emptyList(),
    val iconKey: String = "magic",
    val accentArgb: Long = 0L,
    val description: String = ""
) {
    fun effectivePrimaryAscending(): Boolean = sortAscending ?: sortBy.defaultAscending

    fun effectiveSecondaryAscending(): Boolean =
        secondarySortAscending ?: (secondarySortBy?.defaultAscending ?: true)

    fun totalRuleCount(): Int = groups.sumOf { it.totalRuleCount() }

    fun allRulesRecursive(): List<Rule> = groups.flatMap { it.allRulesRecursive() }

    fun hasActiveRegexRule(): Boolean = allRulesRecursive().any {
        it.isEnabled && it.operator == RuleOperator.REGEX && !it.hasIncompleteValue()
    }

    fun hasSameRulesAs(other: SmartPlaylist): Boolean {
        return canonicalSignature() == other.canonicalSignature()
    }

    private fun canonicalSignature(): String = buildString {
        append(groupMatchType.name).append('|')
        append(limit ?: -1).append('|')
        append(maxDurationMinutes ?: -1).append('|')
        append(limitSelectionMode.name).append('|')
        append(sortBy.name).append(':').append(effectivePrimaryAscending()).append('|')
        append(secondarySortBy?.name ?: "").append(':').append(effectiveSecondaryAscending()).append('|')
        append(shuffleResult).append('|')
        append(includeFolders.map { it.trim().lowercase(Locale.ROOT) }.sorted().joinToString(",")).append('|')
        append(excludeFolders.map { it.trim().lowercase(Locale.ROOT) }.sorted().joinToString(",")).append('|')
        append(includeAlbums.map { it.trim().lowercase(Locale.ROOT) }.sorted().joinToString(",")).append('|')
        append(includeArtists.map { it.trim().lowercase(Locale.ROOT) }.sorted().joinToString(",")).append('|')
        append(canonicalGroupsSignature(groups))
    }

    private fun canonicalGroupsSignature(list: List<RuleGroup>): String {
        return list.mapNotNull { g ->
            val enabledRules = g.rules.filter { it.isEnabled }.map { r ->
                "${r.isNegated}:${r.field.name}:${r.operator.name}:${canonicalValueSignature(r.value)}"
            }.sorted()
            val nested = canonicalGroupsSignature(g.childGroups)
            if (enabledRules.isEmpty() && nested.isEmpty()) null
            else "${g.matchType.name}[${enabledRules.joinToString(";")}]($nested)"
        }.let { parts ->
            if (groupMatchType == MatchType.ANY) parts.sorted() else parts
        }.joinToString("+")
    }

    private fun canonicalValueSignature(value: RuleValue): String = when (value) {
        is RuleValue.RelativeDateValue -> "rel:${value.amount}:${value.unit.name}"
        is RuleValue.DateValue -> "date:${value.epochMs}"
        is RuleValue.DateRangeValue -> "range:${value.startEpochMs}:${value.endEpochMs}"
        RuleValue.EmptyDatePresenceValue -> "empty"
        is RuleValue.NumberValue -> "num:${value.number}:${value.secondaryNumber}:${value.startDateEpochMs}:${value.endDateEpochMs}"
        is RuleValue.BooleanValue -> "bool:${value.flag}"
        is RuleValue.TextValue -> "txt:${value.text.trim().lowercase(Locale.ROOT)}"
    }
}

@Immutable
data class SmartPlaylistWithSongs(
    val smartPlaylist: SmartPlaylist,
    val songs: List<Song> = emptyList(),
    val matchingCount: Int = songs.size
) {
    val totalDurationMs: Long get() = songs.sumOf { it.durationMs }
}

@Immutable
data class SmartPlaylistPreview(
    val matchingCount: Int = 0,
    val totalDurationMs: Long = 0L,
    val previewSongs: List<Song> = emptyList()
)

data class SmartPlaylistTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val build: () -> SmartPlaylist
)

val smartPlaylistTemplates: List<SmartPlaylistTemplate> = listOf(
    SmartPlaylistTemplate(
        id = "recent_unlistened",
        title = "Recent Unlistened",
        subtitle = "Added in last 14 days with 0 plays"
    ) {
        SmartPlaylist(
            name = "Recent Unlistened",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(field = RuleField.ANY_LISTEN, operator = RuleOperator.MISSING, value = RuleValue.EmptyDatePresenceValue),
                        Rule(field = RuleField.DATE_ADDED, operator = RuleOperator.WITHIN_LAST, value = RuleValue.RelativeDateValue(14, DateRelativeUnit.DAYS))
                    )
                )
            ),
            sortBy = SmartSortOption.DATE_ADDED_DESC,
            iconKey = "clock"
        )
    },
    SmartPlaylistTemplate(
        id = "most_played_month",
        title = "Most Played This Month",
        subtitle = "Top played tracks from the last 30 days"
    ) {
        val now = System.currentTimeMillis()
        SmartPlaylist(
            name = "Most Played This Month",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(
                            field = RuleField.TOTAL_LISTENS_BETWEEN_DATES,
                            operator = RuleOperator.GREATER_OR_EQUAL,
                            value = RuleValue.NumberValue(
                                number = 2.0,
                                startDateEpochMs = now - 30L * 86_400_000L,
                                endDateEpochMs = now
                            )
                        )
                    )
                )
            ),
            limit = 50,
            sortBy = SmartSortOption.MOST_PLAYED,
            iconKey = "chart"
        )
    },
    SmartPlaylistTemplate(
        id = "never_played",
        title = "Never Played",
        subtitle = "Fresh library tracks waiting to be heard"
    ) {
        SmartPlaylist(
            name = "Never Played",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(field = RuleField.ANY_LISTEN, operator = RuleOperator.MISSING, value = RuleValue.EmptyDatePresenceValue)
                    )
                )
            ),
            sortBy = SmartSortOption.DATE_ADDED_DESC,
            iconKey = "sparkle"
        )
    },
    SmartPlaylistTemplate(
        id = "long_tracks",
        title = "Long Tracks (5m+)",
        subtitle = "Extended mixes & long-form sessions"
    ) {
        SmartPlaylist(
            name = "Long Tracks",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(field = RuleField.DURATION, operator = RuleOperator.GREATER_OR_EQUAL, value = RuleValue.NumberValue(number = 300.0))
                    )
                )
            ),
            sortBy = SmartSortOption.DURATION_DESC,
            iconKey = "disc"
        )
    },
    SmartPlaylistTemplate(
        id = "fav_not_recent",
        title = "Forgotten Favorites",
        subtitle = "Loved tracks you haven't played recently"
    ) {
        val thirtyDaysAgo = System.currentTimeMillis() - 30L * 86_400_000L
        SmartPlaylist(
            name = "Forgotten Favorites",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(field = RuleField.FAVOURITE, operator = RuleOperator.IS, value = RuleValue.BooleanValue(true)),
                        Rule(field = RuleField.LAST_LISTEN, operator = RuleOperator.BEFORE, value = RuleValue.DateValue(thirtyDaysAgo))
                    )
                )
            ),
            sortBy = SmartSortOption.RATING_DESC,
            iconKey = "heart"
        )
    },
    SmartPlaylistTemplate(
        id = "lossless_hi_res",
        title = "Lossless Audio",
        subtitle = "FLAC, WAV & lossless quality tracks"
    ) {
        SmartPlaylist(
            name = "Lossless Audio",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(field = RuleField.LOSSLESS, operator = RuleOperator.IS, value = RuleValue.BooleanValue(true))
                    )
                )
            ),
            sortBy = SmartSortOption.TITLE_ASC,
            iconKey = "music"
        )
    },
    SmartPlaylistTemplate(
        id = "high_rated_4plus",
        title = "Top Rated (4★+)",
        subtitle = "Tracks rated 4 stars or higher"
    ) {
        SmartPlaylist(
            name = "Top Rated",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(field = RuleField.RATING, operator = RuleOperator.GREATER_OR_EQUAL, value = RuleValue.NumberValue(number = 4.0))
                    )
                )
            ),
            sortBy = SmartSortOption.RATING_DESC,
            iconKey = "sparkle"
        )
    },
    SmartPlaylistTemplate(
        id = "recently_added_month",
        title = "Fresh Additions",
        subtitle = "Added to your library in the last 30 days"
    ) {
        SmartPlaylist(
            name = "Fresh Additions",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(field = RuleField.DATE_ADDED, operator = RuleOperator.WITHIN_LAST, value = RuleValue.RelativeDateValue(30, DateRelativeUnit.DAYS))
                    )
                )
            ),
            sortBy = SmartSortOption.DATE_ADDED_DESC,
            iconKey = "clock"
        )
    },
    SmartPlaylistTemplate(
        id = "heavy_rotation_top25",
        title = "Heavy Rotation",
        subtitle = "Your top 25 most played tracks"
    ) {
        SmartPlaylist(
            name = "Heavy Rotation",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(field = RuleField.TOTAL_LISTENS, operator = RuleOperator.GREATER_OR_EQUAL, value = RuleValue.NumberValue(number = 3.0))
                    )
                )
            ),
            limit = 25,
            sortBy = SmartSortOption.MOST_PLAYED,
            iconKey = "chart"
        )
    },
    SmartPlaylistTemplate(
        id = "recently_played_week",
        title = "Played This Week",
        subtitle = "Tracks you listened to in the last 7 days"
    ) {
        SmartPlaylist(
            name = "Played This Week",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(field = RuleField.LAST_LISTEN, operator = RuleOperator.WITHIN_LAST, value = RuleValue.RelativeDateValue(7, DateRelativeUnit.DAYS))
                    )
                )
            ),
            sortBy = SmartSortOption.RECENTLY_PLAYED,
            iconKey = "clock"
        )
    },
    SmartPlaylistTemplate(
        id = "quick_commute_mix",
        title = "Quick Hits (< 3m)",
        subtitle = "Short, punchy tracks under 3 minutes"
    ) {
        SmartPlaylist(
            name = "Quick Hits",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(field = RuleField.DURATION, operator = RuleOperator.LESS_THAN, value = RuleValue.NumberValue(number = 180.0))
                    )
                )
            ),
            limit = 40,
            sortBy = SmartSortOption.RANDOM,
            iconKey = "shuffle"
        )
    },
    SmartPlaylistTemplate(
        id = "high_bitrate_studio",
        title = "Studio Quality (320k+)",
        subtitle = "High bitrate tracks for crisp listening"
    ) {
        SmartPlaylist(
            name = "Studio Quality",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(field = RuleField.BITRATE, operator = RuleOperator.GREATER_OR_EQUAL, value = RuleValue.NumberValue(number = 320.0))
                    )
                )
            ),
            sortBy = SmartSortOption.TITLE_ASC,
            iconKey = "disc"
        )
    },
    SmartPlaylistTemplate(
        id = "has_lyrics",
        title = "Sing Along (Has Lyrics)",
        subtitle = "Tracks with saved or embedded lyrics"
    ) {
        SmartPlaylist(
            name = "Sing Along",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(field = RuleField.LYRICS, operator = RuleOperator.CONTAINS, value = RuleValue.TextValue("a"))
                    )
                )
            ),
            sortBy = SmartSortOption.MOST_PLAYED,
            iconKey = "music"
        )
    },
    SmartPlaylistTemplate(
        id = "late_night_chill",
        title = "Chill & Night Mood",
        subtitle = "Relaxing tracks tagged Chill or Night"
    ) {
        SmartPlaylist(
            name = "Chill & Night",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    matchType = MatchType.ANY,
                    rules = listOf(
                        Rule(field = RuleField.MOODS, operator = RuleOperator.CONTAINS, value = RuleValue.TextValue("Chill")),
                        Rule(field = RuleField.MOODS, operator = RuleOperator.CONTAINS, value = RuleValue.TextValue("Night")),
                        Rule(field = RuleField.MOODS, operator = RuleOperator.CONTAINS, value = RuleValue.TextValue("Calm"))
                    )
                )
            ),
            sortBy = SmartSortOption.RANDOM,
            iconKey = "magic"
        )
    },
    SmartPlaylistTemplate(
        id = "forgotten_classics",
        title = "Forgotten Classics",
        subtitle = "Played 5+ times, untouched for 60 days"
    ) {
        val sixtyDaysAgo = System.currentTimeMillis() - 60L * 86_400_000L
        SmartPlaylist(
            name = "Forgotten Classics",
            groupMatchType = MatchType.ALL,
            groups = listOf(
                RuleGroup(
                    matchType = MatchType.ALL,
                    rules = listOf(
                        Rule(field = RuleField.TOTAL_LISTENS, operator = RuleOperator.GREATER_OR_EQUAL, value = RuleValue.NumberValue(number = 5.0)),
                        Rule(field = RuleField.LAST_LISTEN, operator = RuleOperator.BEFORE, value = RuleValue.DateValue(sixtyDaysAgo))
                    )
                )
            ),
            sortBy = SmartSortOption.MOST_PLAYED,
            iconKey = "heart"
        )
    }
)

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
        RuleOperator.ENDS_WITH,
        RuleOperator.REGEX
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
    val body = when (val v = rule.value) {
        is RuleValue.RelativeDateValue -> {
            val unitWord = if (v.amount == 1) v.unit.displayName.removeSuffix("s") else v.unit.displayName
            "${op.shortSymbol} ${v.amount} $unitWord"
        }
        is RuleValue.DateValue -> "${op.displayName} ${formatShortDate(v.epochMs)}"
        is RuleValue.DateRangeValue -> "${formatShortDate(v.startEpochMs)} – ${formatShortDate(v.endEpochMs)}"
        RuleValue.EmptyDatePresenceValue -> when (op) {
            RuleOperator.MISSING -> "Never recorded"
            RuleOperator.PRESENT -> "Has been recorded"
            else -> op.displayName
        }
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
    return if (rule.isNegated) "NOT ($body)" else body
}

internal fun formatRuleNumber(value: Double): String {
    val asLong = value.toLong()
    return if (value == asLong.toDouble()) asLong.toString() else String.format(Locale.US, "%.1f", value)
}

internal fun formatShortDate(epochMs: Long): String {
    if (epochMs <= 0L) return "—"
    return SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(epochMs))
}
