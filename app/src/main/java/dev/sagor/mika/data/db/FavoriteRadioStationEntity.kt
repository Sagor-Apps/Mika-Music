package dev.sagor.mika.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.sagor.mika.model.RadioStation

@Entity(tableName = "favorite_radio_stations")
data class FavoriteRadioStationEntity(
    @PrimaryKey val stationUuid: String,
    val name: String,
    val streamUrl: String,
    val country: String,
    val countryCode: String,
    val tags: String,
    val faviconUrl: String,
    val bitrate: Int,
    val codec: String,
    val homepage: String,
    val votes: Int,
    val savedAtMs: Long
)

fun FavoriteRadioStationEntity.toModel(): RadioStation = RadioStation(
    stationUuid = stationUuid,
    name = name,
    streamUrl = streamUrl,
    country = country,
    countryCode = countryCode,
    tags = tags,
    faviconUrl = faviconUrl,
    bitrate = bitrate,
    codec = codec,
    homepage = homepage,
    votes = votes
)

fun RadioStation.toFavoriteEntity(savedAtMs: Long = System.currentTimeMillis()): FavoriteRadioStationEntity =
    FavoriteRadioStationEntity(
        stationUuid = stationUuid,
        name = name,
        streamUrl = streamUrl,
        country = country,
        countryCode = countryCode,
        tags = tags,
        faviconUrl = faviconUrl,
        bitrate = bitrate,
        codec = codec,
        homepage = homepage,
        votes = votes,
        savedAtMs = savedAtMs
    )
