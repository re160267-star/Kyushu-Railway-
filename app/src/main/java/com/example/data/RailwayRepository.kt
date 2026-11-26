package com.example.data

import com.example.data.local.AiTriviaCacheEntity
import com.example.data.local.CompanyEntity
import com.example.data.local.KyushuDataImporter
import com.example.data.local.KyushuRailDao
import com.example.data.local.LineEntity
import com.example.data.local.LineStationEntity
import com.example.data.local.OfficialImportSummary
import com.example.data.local.RouteSegmentEntity
import com.example.data.local.StationEntity
import com.example.data.local.TrainCatalogEntity
import kotlinx.coroutines.flow.Flow

class RailwayRepository(
    private val dao: KyushuRailDao,
    private val importer: KyushuDataImporter
) {
    val companies: Flow<List<CompanyEntity>> = dao.observeCompanies()
    val lines: Flow<List<LineEntity>> = dao.observeLines()
    val stations: Flow<List<StationEntity>> = dao.observeStations()
    val lineStations: Flow<List<LineStationEntity>> = dao.observeLineStations()
    val routeSegments: Flow<List<RouteSegmentEntity>> = dao.observeRouteSegments()
    val trainCatalog: Flow<List<TrainCatalogEntity>> = dao.observeTrainCatalog()

    suspend fun ensureOfficialDatasetImported(forceReimport: Boolean = false): OfficialImportSummary {
        return importer.ensureOfficialDataImported(forceReimport)
    }

    suspend fun getCachedTrivia(stationId: String): String? {
        return dao.getCachedTrivia(stationId)?.guideMarkdown
    }

    suspend fun saveCachedTrivia(stationId: String, guideText: String) {
        dao.saveCachedTrivia(
            AiTriviaCacheEntity(
                stationId = stationId,
                guideMarkdown = guideText,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }
}
