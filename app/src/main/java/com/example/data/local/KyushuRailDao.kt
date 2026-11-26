package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface KyushuRailDao {

    @Query("SELECT * FROM companies ORDER BY nameZh ASC")
    fun observeCompanies(): Flow<List<CompanyEntity>>

    @Query("SELECT * FROM lines ORDER BY minZoom ASC, nameZh ASC")
    fun observeLines(): Flow<List<LineEntity>>

    @Query("SELECT * FROM stations ORDER BY dailyPassengers DESC")
    fun observeStations(): Flow<List<StationEntity>>

    @Query("SELECT * FROM line_stations ORDER BY lineId ASC, seq ASC")
    fun observeLineStations(): Flow<List<LineStationEntity>>

    @Query("SELECT * FROM route_segments ORDER BY lineId ASC, seq ASC")
    fun observeRouteSegments(): Flow<List<RouteSegmentEntity>>

    @Query("SELECT * FROM train_catalog ORDER BY debutYear DESC")
    fun observeTrainCatalog(): Flow<List<TrainCatalogEntity>>

    @Query("SELECT * FROM ai_trivia_cache WHERE stationId = :stationId LIMIT 1")
    suspend fun getCachedTrivia(stationId: String): AiTriviaCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCachedTrivia(entry: AiTriviaCacheEntity)

    @Query("SELECT COUNT(*) FROM stations")
    suspend fun countStations(): Int

    @Query("SELECT COUNT(*) FROM lines")
    suspend fun countLines(): Int

    @Query("SELECT COUNT(*) FROM companies")
    suspend fun countCompanies(): Int

    @Query("SELECT COUNT(*) FROM route_segments")
    suspend fun countSegments(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompanies(items: List<CompanyEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLines(items: List<LineEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStations(items: List<StationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLineStations(items: List<LineStationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRouteSegments(items: List<RouteSegmentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrainCatalog(items: List<TrainCatalogEntity>)

    @Transaction
    suspend fun importOfficialDataset(
        companies: List<CompanyEntity>,
        lines: List<LineEntity>,
        stations: List<StationEntity>,
        lineStations: List<LineStationEntity>,
        routeSegments: List<RouteSegmentEntity>,
        trains: List<TrainCatalogEntity>
    ) {
        insertCompanies(companies)
        insertStations(stations)
        insertLines(lines)
        insertLineStations(lineStations)
        insertRouteSegments(routeSegments)
        insertTrainCatalog(trains)
    }
}
