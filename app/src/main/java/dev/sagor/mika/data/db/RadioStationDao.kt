package dev.sagor.mika.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RadioStationDao {
    @Query("SELECT * FROM favorite_radio_stations ORDER BY savedAtMs DESC")
    fun observeFavorites(): Flow<List<FavoriteRadioStationEntity>>

    @Query("SELECT stationUuid FROM favorite_radio_stations")
    fun observeFavoriteIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FavoriteRadioStationEntity)

    @Query("DELETE FROM favorite_radio_stations WHERE stationUuid = :stationUuid")
    suspend fun deleteById(stationUuid: String)

    @Query("SELECT * FROM favorite_radio_stations WHERE stationUuid = :stationUuid LIMIT 1")
    suspend fun getById(stationUuid: String): FavoriteRadioStationEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_radio_stations WHERE stationUuid = :stationUuid)")
    suspend fun isFavorite(stationUuid: String): Boolean
}
