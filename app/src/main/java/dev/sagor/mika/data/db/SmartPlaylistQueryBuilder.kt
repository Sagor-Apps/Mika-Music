package dev.sagor.mika.data.db

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import dev.sagor.mika.model.DateRelativeUnit
import dev.sagor.mika.model.LimitSelectionMode
import dev.sagor.mika.model.MatchType
import dev.sagor.mika.model.Rule
import dev.sagor.mika.model.RuleField
import dev.sagor.mika.model.RuleGroup
import dev.sagor.mika.model.RuleOperator
import dev.sagor.mika.model.RuleValue
import dev.sagor.mika.model.SmartPlaylist
import dev.sagor.mika.model.SmartSortOption
import dev.sagor.mika.model.Song
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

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

    fun needsKotlinPostProcessing(playlist: SmartPlaylist): Boolean {
        return playlist.maxDurationMinutes != null ||
            playlist.limitSelectionMode != LimitSelectionMode.TOP_BY_SORT ||
            playlist.shuffleResult
    }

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
            append(fullOrderByClause(playlist))
            val limit = playlist.limit
            if (limit != null && limit > 0 && !needsKotlinPostProcessing(playlist)) {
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
            if (limit != null && limit > 0 && !needsKotlinPostProcessing(playlist)) {
                append("SELECT MIN(COUNT(*), ?) ")
            } else {
                append("SELECT COUNT(*) ")
            }
            append(BASE_JOINS)
            append(" WHERE ")
            append(whereAndArgs.sql)
        }
        val finalArgs = if (limit != null && limit > 0 && !needsKotlinPostProcessing(playlist)) {
            listOf<Any>(limit) + args
        } else {
            args
        }
        return SimpleSQLiteQuery(sql, finalArgs.toTypedArray())
    }

    private fun buildWhereClause(playlist: SmartPlaylist, nowMs: Long): SqlFragment {
        val args = mutableListOf<Any>()
        val scopeClauses = mutableListOf<String>()

        if (playlist.includeFolders.isNotEmpty()) {
            val cleaned = playlist.includeFolders.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.distinct()
            if (cleaned.isNotEmpty()) {
                val placeholders = cleaned.joinToString(",") { "?" }
                scopeClauses.add("(LOWER(s.folderPath) IN ($placeholders) OR LOWER(s.folderName) IN ($placeholders))")
                args.addAll(cleaned)
                args.addAll(cleaned)
            }
        }
        if (playlist.excludeFolders.isNotEmpty()) {
            val cleaned = playlist.excludeFolders.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.distinct()
            if (cleaned.isNotEmpty()) {
                val placeholders = cleaned.joinToString(",") { "?" }
                scopeClauses.add("(LOWER(s.folderPath) NOT IN ($placeholders) AND LOWER(s.folderName) NOT IN ($placeholders))")
                args.addAll(cleaned)
                args.addAll(cleaned)
            }
        }
        if (playlist.includeAlbums.isNotEmpty()) {
            val cleaned = playlist.includeAlbums.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.distinct()
            if (cleaned.isNotEmpty()) {
                val placeholders = cleaned.joinToString(",") { "?" }
                scopeClauses.add("LOWER(COALESCE(ovr.album, s.album)) IN ($placeholders)")
                args.addAll(cleaned)
            }
        }
        if (playlist.includeArtists.isNotEmpty()) {
            val cleaned = playlist.includeArtists.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.distinct()
            if (cleaned.isNotEmpty()) {
                val placeholders = cleaned.joinToString(",") { "?" }
                scopeClauses.add("LOWER(COALESCE(ovr.artist, s.artist)) IN ($placeholders)")
                args.addAll(cleaned)
            }
        }

        val groupSqls = mutableListOf<String>()
        for (group in playlist.groups) {
            val frag = buildGroupFragment(group, nowMs)
            if (frag != null) {
                groupSqls.add(frag.sql)
                args.addAll(frag.args)
            }
        }

        val sql = buildString {
            append(BASE_WHERE)
            scopeClauses.forEach { clause ->
                append(" AND ")
                append(clause)
            }
            if (groupSqls.isNotEmpty()) {
                val topConnector = if (playlist.groupMatchType == MatchType.ALL) " AND " else " OR "
                append(" AND (")
                append(groupSqls.joinToString(topConnector))
                append(")")
            }
        }
        return SqlFragment(sql, args)
    }

    private fun buildGroupFragment(group: RuleGroup, nowMs: Long): SqlFragment? {
        val parts = mutableListOf<String>()
        val args = mutableListOf<Any>()

        for (rule in group.rules) {
            if (!rule.isEnabled || rule.hasIncompleteValue()) continue
            val frag = buildRuleFragment(rule, nowMs) ?: continue
            val wrappedSql = if (rule.isNegated) "NOT (${frag.sql})" else frag.sql
            parts.add(wrappedSql)
            args.addAll(frag.args)
        }

        for (child in group.childGroups) {
            val childFrag = buildGroupFragment(child, nowMs) ?: continue
            parts.add(childFrag.sql)
            args.addAll(childFrag.args)
        }

        if (parts.isEmpty()) return null
        val connector = if (group.matchType == MatchType.ALL) " AND " else " OR "
        return SqlFragment("(${parts.joinToString(connector)})", args)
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
            RuleOperator.REGEX -> null // Evaluated via Kotlin engine when REGEX rule is active
            else -> null
        }
    }

    private fun escapeLike(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")

    fun computeRelativeCutoffMs(nowMs: Long, rel: RuleValue.RelativeDateValue): Long {
        val amount = rel.amount.coerceAtLeast(0)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        when (rel.unit) {
            DateRelativeUnit.DAYS -> cal.add(Calendar.DAY_OF_YEAR, -amount)
            DateRelativeUnit.WEEKS -> cal.add(Calendar.WEEK_OF_YEAR, -amount)
            DateRelativeUnit.MONTHS -> cal.add(Calendar.MONTH, -amount)
            DateRelativeUnit.YEARS -> cal.add(Calendar.YEAR, -amount)
        }
        return cal.timeInMillis
    }

    private fun yearFromEpochMs(epochMs: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
        return cal.get(Calendar.YEAR)
    }

    private fun fullOrderByClause(playlist: SmartPlaylist): String {
        val primary = orderByClause(playlist.sortBy, playlist.effectivePrimaryAscending())
        val secondary = playlist.secondarySortBy
        return if (secondary != null &&
            playlist.sortBy != SmartSortOption.RANDOM &&
            secondary != SmartSortOption.RANDOM
        ) {
            "$primary, ${orderByClause(secondary, playlist.effectiveSecondaryAscending())}"
        } else {
            primary
        }
    }

    private fun orderByClause(sortBy: SmartSortOption, ascending: Boolean): String {
        val dir = if (ascending) "ASC" else "DESC"
        return when (sortBy) {
            SmartSortOption.DATE_ADDED_DESC,
            SmartSortOption.DATE_ADDED_ASC -> "s.dateAddedSec $dir, s.id $dir"
            SmartSortOption.DATE_MODIFIED_DESC -> "s.dateModifiedSec $dir, s.id $dir"
            SmartSortOption.MOST_PLAYED -> "MAX(s.playCount, COALESCE(st.totalListens, 0)) $dir, s.lastPlayedAt DESC"
            SmartSortOption.RECENTLY_PLAYED -> "MAX(s.lastPlayedAt, COALESCE(st.lastPlayedAt, 0)) $dir, s.id $dir"
            SmartSortOption.TITLE_ASC -> "COALESCE(ovr.title, s.title) COLLATE NOCASE $dir"
            SmartSortOption.ARTIST_ASC -> "COALESCE(ovr.artist, s.artist) COLLATE NOCASE $dir, s.album COLLATE NOCASE ASC, s.trackNumber ASC"
            SmartSortOption.ALBUM_ASC -> "COALESCE(ovr.album, s.album) COLLATE NOCASE $dir, s.trackNumber ASC"
            SmartSortOption.DURATION_DESC,
            SmartSortOption.DURATION_ASC -> "s.durationMs $dir, s.title COLLATE NOCASE ASC"
            SmartSortOption.YEAR_DESC -> "s.year $dir, COALESCE(ovr.album, s.album) COLLATE NOCASE ASC, s.trackNumber ASC"
            SmartSortOption.RATING_DESC -> "s.rating $dir, MAX(s.playCount, COALESCE(st.totalListens, 0)) DESC"
            SmartSortOption.PLAYED_PERCENT_DESC ->
                "CASE WHEN COALESCE(st.playedPercentage, 0.0) > 0.0 THEN st.playedPercentage " +
                    "WHEN s.durationMs > 0 AND s.lastPlaybackPositionMs > 0 " +
                    "THEN MIN(100.0, (s.lastPlaybackPositionMs * 100.0) / s.durationMs) ELSE 0.0 END $dir, s.lastPlayedAt DESC"
            SmartSortOption.RANDOM -> "RANDOM()"
        }
    }

    // ───────────────────────────────────────────────────────────────────────────
    // Kotlin Evaluation Engine (REGEX, Multi-level Sort, Selection Modes, Caps)
    // ───────────────────────────────────────────────────────────────────────────

    data class EvaluationContext(
        val statsBySongId: Map<Long, SongStatsEntity> = emptyMap(),
        val playlistCountBySongId: Map<Long, Int> = emptyMap(),
        val playHistoryBySongId: Map<Long, List<Long>> = emptyMap(),
        val nowMs: Long = System.currentTimeMillis()
    )

    fun evaluateSongs(
        allSongs: List<Song>,
        playlist: SmartPlaylist,
        evalContext: EvaluationContext
    ): List<Song> {
        val incFolders = playlist.includeFolders.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.toSet()
        val excFolders = playlist.excludeFolders.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.toSet()
        val incAlbums = playlist.includeAlbums.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.toSet()
        val incArtists = playlist.includeArtists.map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }.toSet()

        val filtered = allSongs.filter { song ->
            if (song.isTrashed || song.isHidden) return@filter false
            val fPath = song.folderPath.trim().lowercase(Locale.ROOT)
            val fName = song.folderName.trim().lowercase(Locale.ROOT)
            if (incFolders.isNotEmpty() && fPath !in incFolders && fName !in incFolders) return@filter false
            if (excFolders.isNotEmpty() && (fPath in excFolders || fName in excFolders)) return@filter false
            if (incAlbums.isNotEmpty() && song.album.trim().lowercase(Locale.ROOT) !in incAlbums) return@filter false
            if (incArtists.isNotEmpty() && song.artist.trim().lowercase(Locale.ROOT) !in incArtists) return@filter false

            val nonEmptyGroupResults = playlist.groups.mapNotNull { g ->
                evalGroup(song, g, evalContext)
            }
            if (nonEmptyGroupResults.isEmpty()) true
            else if (playlist.groupMatchType == MatchType.ALL) nonEmptyGroupResults.all { it }
            else nonEmptyGroupResults.any { it }
        }

        val sorted = sortSongsInMemory(filtered, playlist, evalContext)
        return applyLimitsAndShuffle(sorted, playlist, evalContext)
    }

    fun applyLimitsAndShuffle(
        sortedMatchedSongs: List<Song>,
        playlist: SmartPlaylist,
        evalContext: EvaluationContext = EvaluationContext()
    ): List<Song> {
        if (sortedMatchedSongs.isEmpty()) return emptyList()
        val selectionPool = when (playlist.limitSelectionMode) {
            LimitSelectionMode.TOP_BY_SORT -> sortedMatchedSongs
            LimitSelectionMode.RANDOM -> sortedMatchedSongs.shuffled(Random(playlist.id.hashCode().toLong() xor playlist.updatedAt))
            LimitSelectionMode.NEWEST_ADDED -> sortedMatchedSongs.sortedByDescending { it.dateAddedSec }
            LimitSelectionMode.OLDEST_ADDED -> sortedMatchedSongs.sortedBy { it.dateAddedSec }
            LimitSelectionMode.MOST_PLAYED -> sortedMatchedSongs.sortedWith(
                compareByDescending<Song> {
                    maxOf(it.playCount, evalContext.statsBySongId[it.id]?.totalListens ?: 0)
                }.thenByDescending { it.lastPlayedAt }
            )
        }

        val trackLimited = playlist.limit?.takeIf { it > 0 }?.let { maxCount ->
            selectionPool.take(maxCount)
        } ?: selectionPool

        val durationLimited = playlist.maxDurationMinutes?.takeIf { it > 0 }?.let { maxMin ->
            val maxMs = maxMin * 60_000L
            var accMs = 0L
            buildList {
                for (song in trackLimited) {
                    val d = song.durationMs.coerceAtLeast(0L)
                    if (isNotEmpty() && accMs + d > maxMs) continue
                    if (isEmpty() && d > maxMs && trackLimited.size > 1) {
                        add(song)
                        accMs += d
                        break
                    }
                    add(song)
                    accMs += d
                    if (accMs >= maxMs) break
                }
            }
        } ?: trackLimited

        val restoredOrder = if (playlist.limitSelectionMode == LimitSelectionMode.TOP_BY_SORT) {
            durationLimited
        } else {
            val allowedIds = durationLimited.map { it.id }.toSet()
            sortedMatchedSongs.filter { it.id in allowedIds }
        }

        return if (playlist.shuffleResult && playlist.sortBy != SmartSortOption.RANDOM) {
            restoredOrder.shuffled(Random(playlist.updatedAt xor playlist.id.hashCode().toLong()))
        } else {
            restoredOrder
        }
    }

    private fun sortSongsInMemory(
        songs: List<Song>,
        playlist: SmartPlaylist,
        evalContext: EvaluationContext
    ): List<Song> {
        if (playlist.sortBy == SmartSortOption.RANDOM) {
            return songs.shuffled(Random(System.currentTimeMillis()))
        }
        val primaryCmp = songComparatorFor(playlist.sortBy, playlist.effectivePrimaryAscending(), evalContext)
        val secondary = playlist.secondarySortBy
        val combinedCmp = if (secondary != null && secondary != SmartSortOption.RANDOM) {
            primaryCmp.then(songComparatorFor(secondary, playlist.effectiveSecondaryAscending(), evalContext))
        } else {
            primaryCmp
        }
        return songs.sortedWith(combinedCmp)
    }

    private fun songComparatorFor(
        sortBy: SmartSortOption,
        ascending: Boolean,
        evalContext: EvaluationContext
    ): Comparator<Song> {
        val base: Comparator<Song> = when (sortBy) {
            SmartSortOption.DATE_ADDED_DESC,
            SmartSortOption.DATE_ADDED_ASC -> compareBy<Song> { it.dateAddedSec }.thenBy { it.id }
            SmartSortOption.DATE_MODIFIED_DESC -> compareBy<Song> { it.dateModifiedSec }.thenBy { it.id }
            SmartSortOption.MOST_PLAYED -> compareBy<Song> {
                maxOf(it.playCount, evalContext.statsBySongId[it.id]?.totalListens ?: 0)
            }.thenBy { it.lastPlayedAt }
            SmartSortOption.RECENTLY_PLAYED -> compareBy<Song> {
                maxOf(it.lastPlayedAt, evalContext.statsBySongId[it.id]?.lastPlayedAt ?: 0L)
            }.thenBy { it.id }
            SmartSortOption.TITLE_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SmartSortOption.ARTIST_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.artist }
            SmartSortOption.ALBUM_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.album }
            SmartSortOption.DURATION_DESC,
            SmartSortOption.DURATION_ASC -> compareBy<Song> { it.durationMs }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SmartSortOption.YEAR_DESC -> compareBy<Song> { it.year }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
            SmartSortOption.RATING_DESC -> compareBy<Song> { it.rating }.thenBy {
                maxOf(it.playCount, evalContext.statsBySongId[it.id]?.totalListens ?: 0)
            }
            SmartSortOption.PLAYED_PERCENT_DESC -> compareBy { playedPercentOf(it, evalContext.statsBySongId[it.id]) }
            SmartSortOption.RANDOM -> compareBy { it.id }
        }
        return if (ascending) base else base.reversed()
    }

    private fun evalGroup(song: Song, group: RuleGroup, ctx: EvaluationContext): Boolean? {
        val outcomes = mutableListOf<Boolean>()
        for (rule in group.rules) {
            if (!rule.isEnabled || rule.hasIncompleteValue()) continue
            val raw = evalRule(song, rule, ctx)
            outcomes.add(if (rule.isNegated) !raw else raw)
        }
        for (child in group.childGroups) {
            evalGroup(song, child, ctx)?.let { outcomes.add(it) }
        }
        if (outcomes.isEmpty()) return null
        return if (group.matchType == MatchType.ALL) outcomes.all { it } else outcomes.any { it }
    }

    private fun evalRule(song: Song, rule: Rule, ctx: EvaluationContext): Boolean {
        val st = ctx.statsBySongId[song.id]
        val nowMs = ctx.nowMs
        return when (rule.field) {
            RuleField.DATE_ADDED -> evalEpochSecDate(song.dateAddedSec, rule.operator, rule.value, nowMs)
            RuleField.DATE_MODIFIED -> evalEpochSecDate(song.dateModifiedSec, rule.operator, rule.value, nowMs)
            RuleField.YEAR -> evalYear(song.year, rule.operator, rule.value, nowMs)
            RuleField.ANY_LISTEN -> evalAnyListen(song, st, ctx.playHistoryBySongId[song.id].orEmpty(), rule.operator, rule.value, nowMs)
            RuleField.FIRST_LISTEN -> {
                val ts = (st?.firstPlayedAt?.takeIf { it > 0L }) ?: song.lastPlayedAt
                evalEpochMsEvent(ts, rule.operator, rule.value, nowMs)
            }
            RuleField.LAST_LISTEN -> {
                val ts = maxOf(song.lastPlayedAt, st?.lastPlayedAt ?: 0L)
                evalEpochMsEvent(ts, rule.operator, rule.value, nowMs)
            }
            RuleField.FAVOURITED_DATE -> {
                val ts = st?.favouritedAt?.takeIf { it > 0L }
                    ?: if (song.isFavorite) song.dateAddedSec * 1000L else 0L
                when (rule.operator) {
                    RuleOperator.MISSING -> !song.isFavorite && (st?.favouritedAt ?: 0L) == 0L
                    RuleOperator.PRESENT -> song.isFavorite || (st?.favouritedAt ?: 0L) > 0L
                    else -> song.isFavorite && evalEpochMsEvent(ts, rule.operator, rule.value, nowMs)
                }
            }
            RuleField.TOTAL_LISTENS -> evalNumber(
                maxOf(song.playCount, st?.totalListens ?: 0).toDouble(),
                rule.operator,
                rule.value
            )
            RuleField.TOTAL_LISTENS_BETWEEN_DATES -> {
                val nv = rule.value as? RuleValue.NumberValue ?: return false
                val startMs = nv.startDateEpochMs ?: (nowMs - 30L * 86_400_000L)
                val endMs = nv.endDateEpochMs ?: nowMs
                val low = minOf(startMs, endMs)
                val high = maxOf(startMs, endMs)
                val count = ctx.playHistoryBySongId[song.id].orEmpty().count { it in low..high }
                evalNumber(count.toDouble(), rule.operator, nv)
            }
            RuleField.LISTENS_PER_MONTH -> {
                val listens = maxOf(song.playCount, st?.totalListens ?: 0).toDouble()
                val months = maxOf(1.0, (nowMs - song.dateAddedSec * 1000.0) / 2_592_000_000.0)
                evalNumber(listens / months, rule.operator, rule.value)
            }
            RuleField.RATING -> evalNumber(song.rating.toDouble(), rule.operator, rule.value)
            RuleField.LAST_PLAYED_POSITION -> evalNumber(song.lastPlaybackPositionMs / 1000.0, rule.operator, rule.value)
            RuleField.PLAYED_PERCENTAGE -> evalNumber(playedPercentOf(song, st), rule.operator, rule.value)
            RuleField.DURATION -> evalNumber(song.durationMs / 1000.0, rule.operator, rule.value)
            RuleField.SIZE -> evalNumber(song.sizeBytes / 1_048_576.0, rule.operator, rule.value)
            RuleField.BITRATE -> {
                val kbps = if (song.bitrate > 10_000) song.bitrate / 1000.0 else song.bitrate.toDouble()
                evalNumber(kbps, rule.operator, rule.value)
            }
            RuleField.SAMPLE_RATE -> evalNumber((st?.sampleRate ?: 0).toDouble(), rule.operator, rule.value)
            RuleField.BIT_DEPTH -> evalNumber((st?.bitDepth ?: 0).toDouble(), rule.operator, rule.value)
            RuleField.TRACK_NUMBER -> evalNumber(song.trackNumber.toDouble(), rule.operator, rule.value)
            RuleField.TRACK_TOTAL -> evalNumber((st?.trackTotal ?: 0).toDouble(), rule.operator, rule.value)
            RuleField.DISC_NUMBER -> evalNumber((st?.discNumber ?: 0).toDouble(), rule.operator, rule.value)
            RuleField.DISC_TOTAL -> evalNumber((st?.discTotal ?: 0).toDouble(), rule.operator, rule.value)
            RuleField.PLAYLISTS_COUNT -> evalNumber((ctx.playlistCountBySongId[song.id] ?: 0).toDouble(), rule.operator, rule.value)
            RuleField.LOSSLESS -> {
                val isLossless = (st?.isLossless == true) ||
                    song.mimeType.contains("flac", true) ||
                    song.mimeType.contains("alac", true) ||
                    song.mimeType.contains("wav", true) ||
                    song.filePath.endsWith(".flac", true) ||
                    song.filePath.endsWith(".wav", true) ||
                    song.filePath.endsWith(".aiff", true) ||
                    (st?.fileExtension?.lowercase(Locale.ROOT) in setOf("flac", "alac", "wav", "aiff", "ape", "dsd", "dsf"))
                evalBool(isLossless, rule.operator, rule.value)
            }
            RuleField.FAVOURITE -> evalBool(song.isFavorite, rule.operator, rule.value)
            RuleField.SINGLE -> evalBool((st?.isSingle == true) || (st?.trackTotal == 1), rule.operator, rule.value)
            RuleField.EXPLICIT -> evalBool(st?.isExplicit == true, rule.operator, rule.value)
            RuleField.TITLE -> evalText(song.title, rule.operator, rule.value)
            RuleField.ALBUM -> evalText(song.album, rule.operator, rule.value)
            RuleField.ARTIST -> evalText(song.artist, rule.operator, rule.value)
            RuleField.ALBUM_ARTIST -> evalText(song.albumArtist, rule.operator, rule.value)
            RuleField.COMPOSER -> evalText(st?.composer.orEmpty(), rule.operator, rule.value)
            RuleField.GENRE -> evalText(song.genre, rule.operator, rule.value)
            RuleField.STYLE -> evalText(st?.style.orEmpty(), rule.operator, rule.value)
            RuleField.COMMENT -> evalText(st?.comment.orEmpty(), rule.operator, rule.value)
            RuleField.LANGUAGE -> evalText(st?.language.orEmpty(), rule.operator, rule.value)
            RuleField.FORMAT -> evalText(st?.format?.takeIf { it.isNotBlank() } ?: song.mimeType, rule.operator, rule.value)
            RuleField.LYRICS -> evalText(st?.lyricsText.orEmpty(), rule.operator, rule.value)
            RuleField.MOODS -> evalText(st?.moodsText?.takeIf { it.isNotBlank() } ?: song.mood, rule.operator, rule.value)
            RuleField.FILE_NAME -> evalText(st?.fileName?.takeIf { it.isNotBlank() } ?: song.filePath, rule.operator, rule.value)
            RuleField.FILENAME_WITHOUT_EXTENSION -> evalText(st?.fileNameNoExt.orEmpty(), rule.operator, rule.value)
            RuleField.FILE_FULL_PATH -> evalText(song.filePath, rule.operator, rule.value)
            RuleField.FOLDER_NAME -> evalText(song.folderName, rule.operator, rule.value)
            RuleField.FOLDER_PATH -> evalText(song.folderPath, rule.operator, rule.value)
            RuleField.EXTENSION -> evalText(st?.fileExtension.orEmpty(), rule.operator, rule.value)
        }
    }

    private fun playedPercentOf(song: Song, st: SongStatsEntity?): Double {
        val sp = st?.playedPercentage ?: 0.0
        return when {
            sp > 0.0 -> sp
            song.durationMs > 0L && song.lastPlaybackPositionMs > 0L ->
                minOf(100.0, (song.lastPlaybackPositionMs * 100.0) / song.durationMs.toDouble())
            else -> 0.0
        }
    }

    private fun evalEpochSecDate(sec: Long, op: RuleOperator, value: RuleValue, nowMs: Long): Boolean = when (op) {
        RuleOperator.WITHIN_LAST -> {
            val rel = value as? RuleValue.RelativeDateValue ?: return false
            sec >= computeRelativeCutoffMs(nowMs, rel) / 1000L
        }
        RuleOperator.BEFORE -> {
            val dv = value as? RuleValue.DateValue ?: return false
            sec < dv.epochMs / 1000L
        }
        RuleOperator.AFTER -> {
            val dv = value as? RuleValue.DateValue ?: return false
            sec > dv.epochMs / 1000L
        }
        RuleOperator.DATE_BETWEEN -> {
            val dr = value as? RuleValue.DateRangeValue ?: return false
            val low = minOf(dr.startEpochMs, dr.endEpochMs) / 1000L
            val high = maxOf(dr.startEpochMs, dr.endEpochMs) / 1000L
            sec in low..high
        }
        RuleOperator.MISSING -> sec <= 0L
        RuleOperator.PRESENT -> sec > 0L
        else -> false
    }

    private fun evalEpochMsEvent(ms: Long, op: RuleOperator, value: RuleValue, nowMs: Long): Boolean = when (op) {
        RuleOperator.MISSING -> ms <= 0L
        RuleOperator.PRESENT -> ms > 0L
        RuleOperator.WITHIN_LAST -> {
            val rel = value as? RuleValue.RelativeDateValue ?: return false
            ms >= computeRelativeCutoffMs(nowMs, rel)
        }
        RuleOperator.BEFORE -> {
            val dv = value as? RuleValue.DateValue ?: return false
            ms > 0L && ms < dv.epochMs
        }
        RuleOperator.AFTER -> {
            val dv = value as? RuleValue.DateValue ?: return false
            ms > dv.epochMs
        }
        RuleOperator.DATE_BETWEEN -> {
            val dr = value as? RuleValue.DateRangeValue ?: return false
            val low = minOf(dr.startEpochMs, dr.endEpochMs)
            val high = maxOf(dr.startEpochMs, dr.endEpochMs)
            ms in low..high
        }
        else -> false
    }

    private fun evalYear(year: Int, op: RuleOperator, value: RuleValue, nowMs: Long): Boolean {
        val currentYear = yearFromEpochMs(nowMs)
        return when (op) {
            RuleOperator.WITHIN_LAST -> {
                val rel = value as? RuleValue.RelativeDateValue ?: return false
                val cutoffYear = yearFromEpochMs(computeRelativeCutoffMs(nowMs, rel))
                year > 0 && year in cutoffYear..currentYear
            }
            RuleOperator.BEFORE -> {
                val dv = value as? RuleValue.DateValue ?: return false
                year > 0 && year < yearFromEpochMs(dv.epochMs)
            }
            RuleOperator.AFTER -> {
                val dv = value as? RuleValue.DateValue ?: return false
                year > yearFromEpochMs(dv.epochMs)
            }
            RuleOperator.DATE_BETWEEN -> {
                val dr = value as? RuleValue.DateRangeValue ?: return false
                val y1 = yearFromEpochMs(minOf(dr.startEpochMs, dr.endEpochMs))
                val y2 = yearFromEpochMs(maxOf(dr.startEpochMs, dr.endEpochMs))
                year in y1..y2
            }
            RuleOperator.MISSING -> year <= 0
            RuleOperator.PRESENT -> year > 0
            else -> false
        }
    }

    private fun evalAnyListen(
        song: Song,
        st: SongStatsEntity?,
        history: List<Long>,
        op: RuleOperator,
        value: RuleValue,
        nowMs: Long
    ): Boolean {
        val lastMs = maxOf(song.lastPlayedAt, st?.lastPlayedAt ?: 0L)
        val hasAny = song.playCount > 0 || song.lastPlayedAt > 0L || (st?.totalListens ?: 0) > 0 || history.isNotEmpty()
        return when (op) {
            RuleOperator.MISSING -> !hasAny
            RuleOperator.PRESENT -> hasAny
            RuleOperator.WITHIN_LAST -> {
                val rel = value as? RuleValue.RelativeDateValue ?: return false
                val cutoff = computeRelativeCutoffMs(nowMs, rel)
                history.any { it >= cutoff } || lastMs >= cutoff
            }
            RuleOperator.BEFORE -> {
                val dv = value as? RuleValue.DateValue ?: return false
                history.any { it < dv.epochMs } || (lastMs > 0L && lastMs < dv.epochMs)
            }
            RuleOperator.AFTER -> {
                val dv = value as? RuleValue.DateValue ?: return false
                history.any { it > dv.epochMs } || lastMs > dv.epochMs
            }
            RuleOperator.DATE_BETWEEN -> {
                val dr = value as? RuleValue.DateRangeValue ?: return false
                val low = minOf(dr.startEpochMs, dr.endEpochMs)
                val high = maxOf(dr.startEpochMs, dr.endEpochMs)
                history.any { it in low..high } || (lastMs in low..high)
            }
            else -> false
        }
    }

    private fun evalNumber(num: Double, op: RuleOperator, value: RuleValue): Boolean {
        val nv = value as? RuleValue.NumberValue ?: return false
        val n1 = nv.number
        val n2 = nv.secondaryNumber
        return when (op) {
            RuleOperator.EQUALS_NUM -> num == n1
            RuleOperator.NOT_EQUALS_NUM -> num != n1
            RuleOperator.GREATER_THAN -> num > n1
            RuleOperator.LESS_THAN -> num < n1
            RuleOperator.GREATER_OR_EQUAL -> num >= n1
            RuleOperator.LESS_OR_EQUAL -> num <= n1
            RuleOperator.NUM_BETWEEN -> num in minOf(n1, n2)..maxOf(n1, n2)
            else -> false
        }
    }

    private fun evalBool(actual: Boolean, op: RuleOperator, value: RuleValue): Boolean {
        val flag = (value as? RuleValue.BooleanValue)?.flag ?: true
        val wantTrue = when (op) {
            RuleOperator.IS -> flag
            RuleOperator.IS_NOT -> !flag
            else -> return false
        }
        return actual == wantTrue
    }

    private fun evalText(candidate: String, op: RuleOperator, value: RuleValue): Boolean {
        val raw = (value as? RuleValue.TextValue)?.text?.trim().orEmpty()
        return when (op) {
            RuleOperator.CONTAINS -> candidate.contains(raw, ignoreCase = true)
            RuleOperator.DOES_NOT_CONTAIN -> !candidate.contains(raw, ignoreCase = true)
            RuleOperator.EQUALS_TEXT -> candidate.trim().equals(raw, ignoreCase = true)
            RuleOperator.STARTS_WITH -> candidate.startsWith(raw, ignoreCase = true)
            RuleOperator.ENDS_WITH -> candidate.endsWith(raw, ignoreCase = true)
            RuleOperator.REGEX -> runCatching {
                Regex(raw, setOf(RegexOption.IGNORE_CASE)).containsMatchIn(candidate)
            }.getOrDefault(false)
            else -> false
        }
    }
}
