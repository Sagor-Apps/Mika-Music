package dev.sagor.mika.data.repository

import dev.sagor.mika.data.db.RadioStationDao
import dev.sagor.mika.data.db.toFavoriteEntity
import dev.sagor.mika.data.db.toModel
import dev.sagor.mika.data.radio.RadioBrowserApi
import dev.sagor.mika.model.RadioSearchMode
import dev.sagor.mika.model.RadioStation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RadioRepository(
    private val dao: RadioStationDao,
    private val api: RadioBrowserApi = RadioBrowserApi()
) {
    val favoritesFlow: Flow<List<RadioStation>> =
        dao.observeFavorites().map { list -> list.map { it.toModel() } }

    val favoriteIdsFlow: Flow<Set<String>> =
        dao.observeFavoriteIds().map { it.toSet() }

    suspend fun toggleFavorite(station: RadioStation): Boolean {
        val currentlyFav = dao.isFavorite(station.stationUuid)
        return if (currentlyFav) {
            dao.deleteById(station.stationUuid)
            false
        } else {
            dao.upsert(station.toFavoriteEntity())
            true
        }
    }

    suspend fun fetchTopStations(forceRefresh: Boolean = false): Result<List<RadioStation>> =
        api.fetchTopStations(forceRefresh = forceRefresh)

    suspend fun fetchByCountryCode(
        countryCode: String,
        forceRefresh: Boolean = false
    ): Result<List<RadioStation>> =
        api.fetchByCountryCode(countryCode, forceRefresh = forceRefresh)

    suspend fun fetchByCountry(
        country: String,
        forceRefresh: Boolean = false
    ): Result<List<RadioStation>> =
        api.fetchByCountry(country, forceRefresh = forceRefresh)

    suspend fun fetchByTag(
        tag: String,
        forceRefresh: Boolean = false
    ): Result<List<RadioStation>> =
        api.fetchByTag(tag, forceRefresh = forceRefresh)

    suspend fun searchStations(query: String, mode: RadioSearchMode): Result<List<RadioStation>> =
        api.searchStations(query, mode)

    suspend fun refreshFavoriteByUuid(stationUuid: String): Result<RadioStation?> {
        val res = api.fetchStationByUuid(stationUuid, forceRefresh = true)
        val fresh = res.getOrNull()
        if (fresh != null && dao.isFavorite(stationUuid.trim())) {
            dao.upsert(fresh.toFavoriteEntity())
        }
        return res
    }

    suspend fun resolveFavoriteStreamUrl(stationUuid: String): Result<String?> {
        val cleanUuid = stationUuid.trim()
        if (cleanUuid.isEmpty()) return Result.success(null)
        val res = api.resolveStationClickUrl(cleanUuid)
        val freshUrl = res.getOrNull()
        if (!freshUrl.isNullOrBlank()) {
            val existing = dao.getById(cleanUuid)
            if (existing != null && existing.streamUrl != freshUrl) {
                dao.upsert(existing.copy(streamUrl = freshUrl))
            }
        }
        return res
    }

    suspend fun removeFavoriteById(stationUuid: String) {
        val cleanUuid = stationUuid.trim()
        if (cleanUuid.isNotEmpty()) {
            dao.deleteById(cleanUuid)
        }
    }
}
