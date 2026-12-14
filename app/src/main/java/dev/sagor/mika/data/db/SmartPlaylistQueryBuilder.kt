package dev.sagor.mika.data.db

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import dev.sagor.mika.model.DateRelativeUnit
import dev.sagor.mika.model.MatchType
import dev.sagor.mika.model.Rule
import dev.sagor.mika.model.RuleField
import dev.sagor.mika.model.RuleOperator
import dev.sagor.mika.model.RuleValue
import dev.sagor.mika.model.SmartPlaylist
import dev.sagor.mika.model.SmartSortOption
import java.util.Calendar
import java.util.Locale

object SmartPlaylistQueryBuilder {

    private data class SqlFragment(
        val sql: String,
        val args: List<Any> = emptyList()
    )

    private const val BASE_JOINS =
        "FROM songs s " +
            "LEFT JOIN song_stats st ON st.songId = s.id " +
            "LEFT JOIN track_tag_overrides ovr ON ovr.songId = s.id"

    private const val BASE_WHERE = "s.isTrashed = 0 AND s.isHidden = 0"

    fun buildSongsQuery(
        playlist: SmartPlaylist,
        nowMs: Long = System.currentTimeMillis()
    ): SupportSQLiteQuery {
        val whereAndArgs = buildWhereClause(playlist, nowMs)
        val args = whereAndArgs.args.toMutableList()
        val sql = buildString {
            append("SELECT s.* ")
            append(BASE_JOINS)
            append(" WHERE ")
            append(whereAndArgs.sql)
            append(" ORDER BY ")
            append(orderByClause(playlist.sortBy))
            val limit = playlist.limit
            if (limit != null && limit > 0) {
                append(" LIMIT ?")
                args.add(limit)
            }
        }
        return SimpleSQLiteQuery(sql, args.toTypedArray())
    }

    fun buildCountQuery(
        playlist: SmartPlaylist,
        nowMs: Long = System.currentTimeMillis()
    ): SupportSQLiteQuery {
        val whereAndArgs = buildWhereClause(playlist, nowMs)
        val args = whereAndArgs.args.toMutableList()
        val limit = playlist.limit
        val sql = buildString {
            if (limit != null && limit > 0) {
                append("SELECT MIN(COUNT(*), ?) ")
            } else {
                append("SELECT COUNT(*) ")
            }
            append(BASE_JOINS)
            append(" WHERE ")
            append(whereAndArgs.sql)
        }
        val finalArgs = if (limit != null && limit > 0) {
            listOf<Any>(limit) + args
        } else {
            args
        }
        return SimpleSQLiteQuery(sql, finalArgs.toTypedArray())
    }

    private fun buildWhereClause(playlist: SmartPlaylist, nowMs: Long): SqlFragment {
        val args = mutableListOf<Any>()
        val groupSqls = mutableListOf<String>()

        for (group in playlist.groups) {
            if (group.rules.isEmpty()) continue
            val ruleSqls = mutableListOf<String>()
            for (rule in group.rules) {
                val frag = buildRuleFragment(rule, nowMs)
                if (frag != null) {
                    ruleSqls.add(frag.sql)
                    args.addAll(frag.args)
                }
            }
            if (ruleSqls.isNotEmpty()) {
                val connector = if (group.matchType == MatchType.ALL) " AND " else " OR "
                groupSqls.add("(${ruleSqls.joinToString(connector)})")
            }
        }

        val combinedRulesSql = if (groupSqls.isEmpty()) {
            BASE_WHERE
        } else {
            val topConnector = if (playlist.groupMatchType == MatchType.ALL) " AND " else " OR "
            "$BASE_WHERE AND (${groupSqls.joinToString(topConnector)})"
        }
        return SqlFragment(combinedRulesSql, args)
    }

    private fun buildRuleFragment(rule: Rule, nowMs: Long): SqlFragment? {
        return when (rule.field) {
            // Date fields
            RuleField.DATE_ADDED -> buildEpochSecondsDateRule("s.dateAddedSec", rule.operator, rule.value, nowMs)
            RuleField.DATE_MODIFIED -> buildEpochSecondsDateRule("s.dateModifiedSec", rule.operator, rule.value, nowMs)
            RuleField.YEAR -> buildYearDateRule(rule.operator, rule.value, nowMs)
            RuleField.ANY_LISTEN -> buildAnyListenRule(rule.operator, rule.value, nowMs)
            RuleField.FIRST_LISTEN -> buildNullableEpochMsEventRule(
                expr = "COALESCE(NULLIF(st.firstPlayedAt, 0), s.lastPlayedAt)",
                operator = rule.operator,
                value = rule.value,
                nowMs = nowMs
            )
            RuleField.LAST_LISTEN -> buildNullableEpochMsEventRule(
                expr = "MAX(s.lastPlayedAt, COALESCE(st.lastPlayedAt, 0))",
                operator = rule.operator,
                value = rule.value,
                nowMs = nowMs
            )
            RuleField.FAVOURITED_DATE -> buildFavouritedDateRule(rule.operator, rule.value, nowMs)

            // Number fields
            RuleField.TOTAL_LISTENS -> buildNumberRule(
                expr = "MAX(s.playCount, COALESCE(st.totalListens, 0))",
                operator = rule.operator,
                value = rule.value
            )
            RuleField.TOTAL_LISTENS_BETWEEN_DATES -> buildListensBetweenDatesRule(rule.operator, rule.value, nowMs)
            RuleField.LISTENS_PER_MONTH -> {
                val expr = "(CAST(MAX(s.playCount, COALESCE(st.totalListens, 0)) AS REAL) / " +
                    "MAX(1.0, ((? - (s.dateAddedSec * 1000.0)) / 2592000000.0)))"
                val inner = buildNumberRule(expr, rule.operator, rule.value) ?: return null
                SqlFragment(inner.sql, listOf<Any>(nowMs.toDouble()) + inner.args)
            }
            RuleField.RATING -> buildNumberRule("s.rating", rule.operator, rule.value)
            RuleField.LAST_PLAYED_POSITION -> buildNumberRule("(s.lastPlaybackPositionMs / 1000.0)", rule.operator, rule.value)
            RuleField.PLAYED_PERCENTAGE -> buildNumberRule(
                expr = "CASE WHEN COALESCE(st.playedPercentage, 0.0) > 0.0 THEN st.playedPercentage " +
                    "WHEN s.durationMs > 0 AND s.lastPlaybackPositionMs > 0 " +
                    "THEN MIN(100.0, (s.lastPlaybackPositionMs * 100.0) / s.durationMs) " +
                    "ELSE 0.0 END",
                operator = rule.operator,
                value = rule.value
            )
            RuleField.DURATION -> buildNumberRule("(s.durationMs / 1000.0)", rule.operator, rule.value)
            RuleField.SIZE -> buildNumberRule("(s.sizeBytes / 1048576.0)", rule.operator, rule.value)
            RuleField.BITRATE -> buildNumberRule(
                expr = "CASE WHEN s.bitrate > 10000 THEN s.bitrate / 1000.0 ELSE CAST(s.bitrate AS REAL) END",
                operator = rule.operator,
                value = rule.value
            )
            RuleField.SAMPLE_RATE -> buildNumberRule("COALESCE(st.sampleRate, 0)", rule.operator, rule.value)
            RuleField.BIT_DEPTH -> buildNumberRule("COALESCE(st.bitDepth, 0)", rule.operator, rule.value)
            RuleField.TRACK_NUMBER -> buildNumberRule("COALESCE(ovr.trackNumber, s.trackNumber)", rule.operator, rule.value)
            RuleField.TRACK_TOTAL -> buildNumberRule("COALESCE(st.trackTotal, 0)", rule.operator, rule.value)
            RuleField.DISC_NUMBER -> buildNumberRule("COALESCE(st.discNumber, 0)", rule.operator, rule.value)
            RuleField.DISC_TOTAL -> buildNumberRule("COALESCE(st.discTotal, 0)", rule.operator, rule.value)
            RuleField.PLAYLISTS_COUNT -> buildNumberRule(
                expr = "(SELECT COUNT(DISTINCT ps.playlistId) FROM playlist_songs ps WHERE ps.songId = s.id)",
                operator = rule.operator,
                value = rule.value
            )

            // Condition (Boolean) fields
            RuleField.LOSSLESS -> buildBooleanRule(
                boolExpr = "(COALESCE(st.isLossless, 0) = 1 OR LOWER(s.mimeType) LIKE '%flac%' OR " +
                    "LOWER(s.mimeType) LIKE '%alac%' OR LOWER(s.mimeType) LIKE '%wav%' OR " +
                    "LOWER(s.filePath) LIKE '%.flac' OR LOWER(s.filePath) LIKE '%.wav' OR " +
                    "LOWER(s.filePath) LIKE '%.aiff' OR LOWER(COALESCE(st.fileExtension, '')) IN ('flac', 'alac', 'wav', 'aiff', 'ape', 'dsd', 'dsf'))",
                operator = rule.operator,
                value = rule.value
            )
            RuleField.FAVOURITE -> buildBooleanRule("s.isFavorite = 1", rule.operator, rule.value)
            RuleField.SINGLE -> buildBooleanRule(
                boolExpr = "(COALESCE(st.isSingle, 0) = 1 OR COALESCE(st.trackTotal, 0) = 1)",
                operator = rule.operator,
                value = rule.value
            )
            RuleField.EXPLICIT -> buildBooleanRule("COALESCE(st.isExplicit, 0) = 1", rule.operator, rule.value)

            // Text fields
            RuleField.TITLE -> buildTextRule("COALESCE(ovr.title, s.title)", rule.operator, rule.value)
            RuleField.ALBUM -> buildTextRule("COALESCE(ovr.album, s.album)", rule.operator, rule.value)
            RuleField.ARTIST -> buildTextRule("COALESCE(ovr.artist, s.artist)", rule.operator, rule.value)
            RuleField.ALBUM_ARTIST -> buildTextRule("s.albumArtist", rule.operator, rule.value)
            RuleField.COMPOSER -> buildTextRule("COALESCE(st.composer, '')", rule.operator, rule.value)
            RuleField.GENRE -> buildTextRule("COALESCE(ovr.genre, s.genre)", rule.operator, rule.value)
            RuleField.STYLE -> buildTextRule("COALESCE(st.style, '')", rule.operator, rule.value)
            RuleField.COMMENT -> buildTextRule("COALESCE(st.comment, '')", rule.operator, rule.value)
            RuleField.LANGUAGE -> buildTextRule("COALESCE(st.language, '')", rule.operator, rule.value)
            RuleField.FORMAT -> buildTextRule("COALESCE(NULLIF(st.format, ''), s.mimeType)", rule.operator, rule.value)
            RuleField.LYRICS -> buildFtsOrTextRule(
                ftsColumn = "lyricsText",
                textExpr = "COALESCE(st.lyricsText, '')",
                operator = rule.operator,
                value = rule.value
            )
            RuleField.MOODS -> buildFtsOrTextRule(
                ftsColumn = "moodsText",
                textExpr = "COALESCE(NULLIF(st.moodsText, ''), s.mood)",
                operator = rule.operator,
                value = rule.value
            )
            RuleField.FILE_NAME -> buildTextRule(
                expr = "COALESCE(NULLIF(st.fileName, ''), s.filePath)",
                operator = rule.operator,
                value = rule.value
            )
            RuleField.FILENAME_WITHOUT_EXTENSION -> buildTextRule(
                expr = "COALESCE(st.fileNameNoExt, '')",
                operator = rule.operator,
                value = rule.value
            )
            RuleField.FILE_FULL_PATH -> buildTextRule("s.filePath", rule.operator, rule.value)
            RuleField.FOLDER_NAME -> buildTextRule("s.folderName", rule.operator, rule.value)
            RuleField.FOLDER_PATH -> buildTextRule("s.folderPath", rule.operator, rule.value)
            RuleField.EXTENSION -> buildTextRule("COALESCE(st.fileExtension, '')", rule.operator, rule.value)
        }
    }

    private fun buildEpochSecondsDateRule(
        columnExpr: String,
        operator: RuleOperator,
        value: RuleValue,
        nowMs: Long
    ): SqlFragment? {
        return when (operator) {
            RuleOperator.WITHIN_LAST -> {
                val rel = value as? RuleValue.RelativeDateValue ?: return null
                val cutoffSec = computeRelativeCutoffMs(nowMs, rel) / 1000L
                SqlFragment("$columnExpr >= ?", listOf(cutoffSec))
            }
            RuleOperator.BEFORE -> {
                val dv = value as? RuleValue.DateValue ?: return null
                SqlFragment("$columnExpr < ?", listOf(dv.epochMs / 1000L))
            }
            RuleOperator.AFTER -> {
                val dv = value as? RuleValue.DateValue ?: return null
                SqlFragment("$columnExpr > ?", listOf(dv.epochMs / 1000L))
            }
            RuleOperator.DATE_BETWEEN -> {
                val dr = value as? RuleValue.DateRangeValue ?: return null
                val low = minOf(dr.startEpochMs, dr.endEpochMs) / 1000L
                val high = maxOf(dr.startEpochMs, dr.endEpochMs) / 1000L
                SqlFragment("($columnExpr BETWEEN ? AND ?)", listOf(low, high))
            }
            RuleOperator.MISSING -> SqlFragment("$columnExpr <= 0")
            RuleOperator.PRESENT -> SqlFragment("$columnExpr > 0")
            else -> null
        }
    }

    private fun buildYearDateRule(
        operator: RuleOperator,
        value: RuleValue,
        nowMs: Long
    ): SqlFragment? {
        val currentYear = yearFromEpochMs(nowMs)
        return when (operator) {
            RuleOperator.WITHIN_LAST -> {
                val rel = value as? RuleValue.RelativeDateValue ?: return null
                val cutoffYear = yearFromEpochMs(computeRelativeCutoffMs(nowMs, rel))
                SqlFragment("(s.year > 0 AND s.year >= ? AND s.year <= ?)", listOf(cutoffYear, currentYear))
            }
            RuleOperator.BEFORE -> {
                val dv = value as? RuleValue.DateValue ?: return null
                SqlFragment("(s.year > 0 AND s.year < ?)", listOf(yearFromEpochMs(dv.epochMs)))
            }
            RuleOperator.AFTER -> {
                val dv = value as? RuleValue.DateValue ?: return null
                SqlFragment("s.year > ?", listOf(yearFromEpochMs(dv.epochMs)))
            }
            RuleOperator.DATE_BETWEEN -> {
                val dr = value as? RuleValue.DateRangeValue ?: return null
                val y1 = yearFromEpochMs(minOf(dr.startEpochMs, dr.endEpochMs))
                val y2 = yearFromEpochMs(maxOf(dr.startEpochMs, dr.endEpochMs))
                SqlFragment("(s.year BETWEEN ? AND ?)", listOf(y1, y2))
            }
            RuleOperator.MISSING -> SqlFragment("s.year <= 0")
            RuleOperator.PRESENT -> SqlFragment("s.year > 0")
            else -> null
        }
    }

    private fun buildAnyListenRule(
        operator: RuleOperator,
        value: RuleValue,
        nowMs: Long
    ): SqlFragment? {
        val lastExpr = "MAX(s.lastPlayedAt, COALESCE(st.lastPlayedAt, 0))"
        return when (operator) {
            RuleOperator.MISSING -> SqlFragment(
                "(s.playCount = 0 AND s.lastPlayedAt = 0 AND COALESCE(st.totalListens, 0) = 0 AND " +
                    "NOT EXISTS (SELECT 1 FROM play_history ph WHERE ph.songId = s.id))"
            )
            RuleOperator.PRESENT -> SqlFragment(
                "(s.playCount > 0 OR s.lastPlayedAt > 0 OR COALESCE(st.totalListens, 0) > 0 OR " +
                    "EXISTS (SELECT 1 FROM play_history ph WHERE ph.songId = s.id))"
            )
            RuleOperator.WITHIN_LAST -> {
                val rel = value as? RuleValue.RelativeDateValue ?: return null
                val cutoff = computeRelativeCutoffMs(nowMs, rel)
                SqlFragment(
                    "(EXISTS (SELECT 1 FROM play_history ph WHERE ph.songId = s.id AND ph.playedAt >= ?) OR " +
                        "($lastExpr >= ?))",
                    listOf(cutoff, cutoff)
                )
            }
            RuleOperator.BEFORE -> {
                val dv = value as? RuleValue.DateValue ?: return null
                SqlFragment(
                    "(EXISTS (SELECT 1 FROM play_history ph WHERE ph.songId = s.id AND ph.playedAt < ?) OR " +
                        "($lastExpr > 0 AND $lastExpr < ?))",
                    listOf(dv.epochMs, dv.epochMs)
                )
            }
            RuleOperator.AFTER -> {
                val dv = value as? RuleValue.DateValue ?: return null
                SqlFragment(
                    "(EXISTS (SELECT 1 FROM play_history ph WHERE ph.songId = s.id AND ph.playedAt > ?) OR " +
                        "$lastExpr > ?)",
                    listOf(dv.epochMs, dv.epochMs)
                )
            }
            RuleOperator.DATE_BETWEEN -> {
                val dr = value as? RuleValue.DateRangeValue ?: return null
                val low = minOf(dr.startEpochMs, dr.endEpochMs)
                val high = maxOf(dr.startEpochMs, dr.endEpochMs)
                SqlFragment(
                    "(EXISTS (SELECT 1 FROM play_history ph WHERE ph.songId = s.id AND ph.playedAt BETWEEN ? AND ?) OR " +
                        "($lastExpr BETWEEN ? AND ?))",
                    listOf(low, high, low, high)
                )
            }
            else -> null
        }
    }

    private fun buildNullableEpochMsEventRule(
        expr: String,
        operator: RuleOperator,
        value: RuleValue,
        nowMs: Long
    ): SqlFragment? {
        return when (operator) {
            RuleOperator.MISSING -> SqlFragment("($expr <= 0)")
            RuleOperator.PRESENT -> SqlFragment("($expr > 0)")
            RuleOperator.WITHIN_LAST -> {
                val rel = value as? RuleValue.RelativeDateValue ?: return null
                val cutoff = computeRelativeCutoffMs(nowMs, rel)
                SqlFragment("($expr >= ?)", listOf(cutoff))
            }
            RuleOperator.BEFORE -> {
                val dv = value as? RuleValue.DateValue ?: return null
                SqlFragment("($expr > 0 AND $expr < ?)", listOf(dv.epochMs))
            }
            RuleOperator.AFTER -> {
                val dv = value as? RuleValue.DateValue ?: return null
                SqlFragment("($expr > ?)", listOf(dv.epochMs))
            }
            RuleOperator.DATE_BETWEEN -> {
                val dr = value as? RuleValue.DateRangeValue ?: return null
                val low = minOf(dr.startEpochMs, dr.endEpochMs)
                val high = maxOf(dr.startEpochMs, dr.endEpochMs)
                SqlFragment("($expr BETWEEN ? AND ?)", listOf(low, high))
            }
            else -> null
        }
    }

    private fun buildFavouritedDateRule(
        operator: RuleOperator,
        value: RuleValue,
        nowMs: Long
    ): SqlFragment? {
        val tsExpr = "COALESCE(NULLIF(st.favouritedAt, 0), CASE WHEN s.isFavorite = 1 THEN (s.dateAddedSec * 1000) ELSE 0 END)"
        return when (operator) {
            RuleOperator.MISSING -> SqlFragment("(s.isFavorite = 0 AND COALESCE(st.favouritedAt, 0) = 0)")
            RuleOperator.PRESENT -> SqlFragment("(s.isFavorite = 1 OR COALESCE(st.favouritedAt, 0) > 0)")
            RuleOperator.WITHIN_LAST -> {
                val rel = value as? RuleValue.RelativeDateValue ?: return null
                val cutoff = computeRelativeCutoffMs(nowMs, rel)
                SqlFragment("(s.isFavorite = 1 AND $tsExpr >= ?)", listOf(cutoff))
            }
            RuleOperator.BEFORE -> {
                val dv = value as? RuleValue.DateValue ?: return null
                SqlFragment("(s.isFavorite = 1 AND $tsExpr > 0 AND $tsExpr < ?)", listOf(dv.epochMs))
            }
            RuleOperator.AFTER -> {
                val dv = value as? RuleValue.DateValue ?: return null
                SqlFragment("(s.isFavorite = 1 AND $tsExpr > ?)", listOf(dv.epochMs))
            }
            RuleOperator.DATE_BETWEEN -> {
                val dr = value as? RuleValue.DateRangeValue ?: return null
                val low = minOf(dr.startEpochMs, dr.endEpochMs)
                val high = maxOf(dr.startEpochMs, dr.endEpochMs)
                SqlFragment("(s.isFavorite = 1 AND $tsExpr BETWEEN ? AND ?)", listOf(low, high))
            }
            else -> null
        }
    }

    private fun buildListensBetweenDatesRule(
        operator: RuleOperator,
        value: RuleValue,
        nowMs: Long
    ): SqlFragment? {
        val nv = value as? RuleValue.NumberValue ?: return null
        val startMs = nv.startDateEpochMs ?: (nowMs - 30L * 86_400_000L)
        val endMs = nv.endDateEpochMs ?: nowMs
        val lowDate = minOf(startMs, endMs)
        val highDate = maxOf(startMs, endMs)
        val countExpr = "(SELECT COUNT(*) FROM play_history ph WHERE ph.songId = s.id AND ph.playedAt BETWEEN ? AND ?)"
        val inner = buildNumberRule(countExpr, operator, nv) ?: return null
        return SqlFragment(inner.sql, listOf<Any>(lowDate, highDate) + inner.args)
    }

    private fun buildNumberRule(
        expr: String,
        operator: RuleOperator,
        value: RuleValue
    ): SqlFragment? {
        val nv = value as? RuleValue.NumberValue ?: return null
        val n1 = nv.number
        val n2 = nv.secondaryNumber
        return when (operator) {
            RuleOperator.EQUALS_NUM -> SqlFragment("($expr = ?)", listOf(n1))
            RuleOperator.NOT_EQUALS_NUM -> SqlFragment("($expr != ?)", listOf(n1))
            RuleOperator.GREATER_THAN -> SqlFragment("($expr > ?)", listOf(n1))
            RuleOperator.LESS_THAN -> SqlFragment("($expr < ?)", listOf(n1))
            RuleOperator.GREATER_OR_EQUAL -> SqlFragment("($expr >= ?)", listOf(n1))
            RuleOperator.LESS_OR_EQUAL -> SqlFragment("($expr <= ?)", listOf(n1))
            RuleOperator.NUM_BETWEEN -> {
                val low = minOf(n1, n2)
                val high = maxOf(n1, n2)
                SqlFragment("($expr BETWEEN ? AND ?)", listOf(low, high))
            }
            else -> null
        }
    }

    private fun buildBooleanRule(
        boolExpr: String,
        operator: RuleOperator,
        value: RuleValue
    ): SqlFragment? {
        val flag = (value as? RuleValue.BooleanValue)?.flag ?: true
        val wantTrue = when (operator) {
            RuleOperator.IS -> flag
            RuleOperator.IS_NOT -> !flag
            else -> return null
        }
        return if (wantTrue) {
            SqlFragment(boolExpr)
        } else {
            SqlFragment("NOT ($boolExpr)")
        }
    }

    private fun buildFtsOrTextRule(
        ftsColumn: String,
        textExpr: String,
        operator: RuleOperator,
        value: RuleValue
    ): SqlFragment? {
        val raw = (value as? RuleValue.TextValue)?.text?.trim().orEmpty()
        if (operator == RuleOperator.CONTAINS || operator == RuleOperator.DOES_NOT_CONTAIN) {
            val tokens = raw.split(Regex("""[^\p{L}\p{N}]+""")).filter { it.isNotBlank() }
            if (tokens.isEmpty()) {
                return if (operator == RuleOperator.CONTAINS) {
                    if (raw.isEmpty()) SqlFragment("1=1") else buildTextRule(textExpr, operator, value)
                } else {
                    if (raw.isEmpty()) SqlFragment("0=1") else buildTextRule(textExpr, operator, value)
                }
            }
            val matchQuery = tokens.joinToString(" ") { token ->
                "$ftsColumn:${token.lowercase(Locale.ROOT)}*"
            }
            return if (operator == RuleOperator.CONTAINS) {
                SqlFragment(
                    "(s.id IN (SELECT rowid FROM song_text_fts WHERE song_text_fts MATCH ?))",
                    listOf(matchQuery)
                )
            } else {
                SqlFragment(
                    "(s.id NOT IN (SELECT rowid FROM song_text_fts WHERE song_text_fts MATCH ?))",
                    listOf(matchQuery)
                )
            }
        }
        return buildTextRule(textExpr, operator, value)
    }

    private fun buildTextRule(
        expr: String,
        operator: RuleOperator,
        value: RuleValue
    ): SqlFragment? {
        val raw = (value as? RuleValue.TextValue)?.text?.trim().orEmpty()
        val lower = raw.lowercase(Locale.ROOT)
        val escaped = escapeLike(lower)
        return when (operator) {
            RuleOperator.CONTAINS -> SqlFragment("LOWER($expr) LIKE ? ESCAPE '\\'", listOf("%$escaped%"))
            RuleOperator.DOES_NOT_CONTAIN -> SqlFragment("LOWER($expr) NOT LIKE ? ESCAPE '\\'", listOf("%$escaped%"))
            RuleOperator.EQUALS_TEXT -> SqlFragment("LOWER(TRIM($expr)) = ?", listOf(lower))
            RuleOperator.STARTS_WITH -> SqlFragment("LOWER($expr) LIKE ? ESCAPE '\\'", listOf("$escaped%"))
            RuleOperator.ENDS_WITH -> SqlFragment("LOWER($expr) LIKE ? ESCAPE '\\'", listOf("%$escaped"))
            else -> null
        }
    }

    private fun escapeLike(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")

    private fun computeRelativeCutoffMs(nowMs: Long, rel: RuleValue.RelativeDateValue): Long {
        val amount = rel.amount.coerceAtLeast(0)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        when (rel.unit) {
            DateRelativeUnit.DAYS -> cal.add(Calendar.DAY_OF_YEAR, -amount)
            DateRelativeUnit.MONTHS -> cal.add(Calendar.MONTH, -amount)
            DateRelativeUnit.YEARS -> cal.add(Calendar.YEAR, -amount)
        }
        return cal.timeInMillis
    }

    private fun yearFromEpochMs(epochMs: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        return cal.get(Calendar.YEAR)
    }

    private fun orderByClause(sortBy: SmartSortOption): String = when (sortBy) {
        SmartSortOption.DATE_ADDED_DESC -> "s.dateAddedSec DESC, s.id DESC"
        SmartSortOption.DATE_ADDED_ASC -> "s.dateAddedSec ASC, s.id ASC"
        SmartSortOption.DATE_MODIFIED_DESC -> "s.dateModifiedSec DESC, s.id DESC"
        SmartSortOption.MOST_PLAYED -> "MAX(s.playCount, COALESCE(st.totalListens, 0)) DESC, s.lastPlayedAt DESC"
        SmartSortOption.RECENTLY_PLAYED -> "MAX(s.lastPlayedAt, COALESCE(st.lastPlayedAt, 0)) DESC, s.id DESC"
        SmartSortOption.TITLE_ASC -> "COALESCE(ovr.title, s.title) COLLATE NOCASE ASC"
        SmartSortOption.ARTIST_ASC -> "COALESCE(ovr.artist, s.artist) COLLATE NOCASE ASC, s.album COLLATE NOCASE ASC, s.trackNumber ASC"
        SmartSortOption.ALBUM_ASC -> "COALESCE(ovr.album, s.album) COLLATE NOCASE ASC, s.trackNumber ASC"
        SmartSortOption.DURATION_DESC -> "s.durationMs DESC, s.title COLLATE NOCASE ASC"
        SmartSortOption.DURATION_ASC -> "s.durationMs ASC, s.title COLLATE NOCASE ASC"
        SmartSortOption.YEAR_DESC -> "s.year DESC, COALESCE(ovr.album, s.album) COLLATE NOCASE ASC, s.trackNumber ASC"
        SmartSortOption.RATING_DESC -> "s.rating DESC, MAX(s.playCount, COALESCE(st.totalListens, 0)) DESC"
        SmartSortOption.PLAYED_PERCENT_DESC ->
            "CASE WHEN COALESCE(st.playedPercentage, 0.0) > 0.0 THEN st.playedPercentage " +
                "WHEN s.durationMs > 0 AND s.lastPlaybackPositionMs > 0 " +
                "THEN MIN(100.0, (s.lastPlaybackPositionMs * 100.0) / s.durationMs) ELSE 0.0 END DESC, s.lastPlayedAt DESC"
        SmartSortOption.RANDOM -> "RANDOM()"
    }
}
