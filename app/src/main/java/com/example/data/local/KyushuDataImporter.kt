package com.example.data.local

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class OfficialImportSummary(
    val companiesCount: Int,
    val linesCount: Int,
    val stationsCount: Int,
    val segmentsCount: Int,
    val trainsCount: Int,
    val lastImportedAtMillis: Long = System.currentTimeMillis()
)

class KyushuDataImporter(
    private val context: Context,
    private val dao: KyushuRailDao
) {
    suspend fun ensureOfficialDataImported(forceReimport: Boolean = false): OfficialImportSummary =
        withContext(Dispatchers.IO) {
            val existingStations = dao.countStations()
            if (!forceReimport && existingStations > 0) {
                return@withContext OfficialImportSummary(
                    companiesCount = dao.countCompanies(),
                    linesCount = dao.countLines(),
                    stationsCount = existingStations,
                    segmentsCount = dao.countSegments(),
                    trainsCount = 12
                )
            }

            val jsonText = context.assets.open("kyushu_railway.json")
                .bufferedReader()
                .use { it.readText() }
            val root = JSONObject(jsonText)

            val companiesArr = root.getJSONArray("companies")
            val companies = (0 until companiesArr.length()).map { i ->
                val obj = companiesArr.getJSONObject(i)
                CompanyEntity(
                    id = obj.getString("id"),
                    nameJa = obj.getString("nameJa"),
                    nameZh = obj.getString("nameZh"),
                    category = obj.getString("category"),
                    colorHex = obj.getString("colorHex")
                )
            }

            val stationsArr = root.getJSONArray("stations")
            val stationMap = LinkedHashMap<String, StationEntity>()
            val stations = (0 until stationsArr.length()).map { i ->
                val obj = stationsArr.getJSONObject(i)
                val lat = obj.getDouble("lat")
                val lon = obj.getDouble("lon")
                // Strictly enforce Kyushu bounding box (lat 31.0..34.0, lon 129.4..132.1)
                require(lat in 31.0..34.0 && lon in 129.4..132.1) {
                    "Station ${obj.getString("id")} outside Kyushu bounding box!"
                }
                val specialArr = obj.getJSONArray("specialTrains")
                val specials = (0 until specialArr.length()).joinToString("|") { specialArr.getString(it) }
                StationEntity(
                    id = obj.getString("id"),
                    nameJa = obj.getString("nameJa"),
                    nameZh = obj.getString("nameZh"),
                    kana = obj.getString("kana"),
                    romaji = obj.getString("romaji"),
                    lat = lat,
                    lon = lon,
                    prefecture = obj.getString("prefecture"),
                    primaryCompanyId = obj.getString("primaryCompanyId"),
                    dailyPassengers = obj.getInt("dailyPassengers"),
                    metricType = obj.getString("metricType"),
                    dataYear = obj.getInt("dataYear"),
                    statSource = obj.getString("statSource"),
                    lodLevel = obj.getString("lodLevel"),
                    major = obj.getBoolean("major"),
                    specialTrainsJson = specials,
                    triviaSummary = obj.getString("triviaSummary")
                ).also { stationMap[it.id] = it }
            }

            val linesArr = root.getJSONArray("lines")
            val lines = mutableListOf<LineEntity>()
            val lineStations = mutableListOf<LineStationEntity>()
            val routeSegments = mutableListOf<RouteSegmentEntity>()

            for (i in 0 until linesArr.length()) {
                val obj = linesArr.getJSONObject(i)
                val lineId = obj.getString("id")
                val stationIdsArr = obj.getJSONArray("stationIds")
                val orderedIds = (0 until stationIdsArr.length()).map { stationIdsArr.getString(it) }
                lines.add(
                    LineEntity(
                        id = lineId,
                        companyId = obj.getString("companyId"),
                        nameJa = obj.getString("nameJa"),
                        nameZh = obj.getString("nameZh"),
                        type = obj.getString("type"),
                        minZoom = obj.getString("minZoom"),
                        colorHex = obj.getString("colorHex"),
                        stationCount = orderedIds.size
                    )
                )
                orderedIds.forEachIndexed { seq, stationId ->
                    if (stationMap.containsKey(stationId)) {
                        lineStations.add(LineStationEntity(lineId = lineId, stationId = stationId, seq = seq))
                    }
                }
                for (seq in 0 until orderedIds.size - 1) {
                    val fromStation = stationMap[orderedIds[seq]]
                    val toStation = stationMap[orderedIds[seq + 1]]
                    if (fromStation != null && toStation != null) {
                        routeSegments.add(
                            RouteSegmentEntity(
                                lineId = lineId,
                                seq = seq,
                                fromStationId = fromStation.id,
                                toStationId = toStation.id,
                                fromLat = fromStation.lat,
                                fromLon = fromStation.lon,
                                toLat = toStation.lat,
                                toLon = toStation.lon
                            )
                        )
                    }
                }
            }

            val trainsArr = root.getJSONArray("trainCatalog")
            val trains = (0 until trainsArr.length()).map { i ->
                val obj = trainsArr.getJSONObject(i)
                TrainCatalogEntity(
                    id = obj.getString("id"),
                    nameJa = obj.getString("nameJa"),
                    nameZh = obj.getString("nameZh"),
                    series = obj.getString("series"),
                    operatorName = obj.getString("operatorName"),
                    lines = obj.getString("lines"),
                    maxSpeedKmh = obj.getInt("maxSpeedKmh"),
                    gauge = obj.getString("gauge"),
                    designer = obj.getString("designer"),
                    debutYear = obj.getInt("debutYear"),
                    description = obj.getString("description")
                )
            }

            dao.importOfficialDataset(
                companies = companies,
                lines = lines,
                stations = stations,
                lineStations = lineStations,
                routeSegments = routeSegments,
                trains = trains
            )

            Log.i(
                "KyushuDataImporter",
                "Imported official Kyushu dataset: ${companies.size} companies, ${lines.size} lines, ${stations.size} stations, ${routeSegments.size} segments."
            )

            OfficialImportSummary(
                companiesCount = companies.size,
                linesCount = lines.size,
                stationsCount = stations.size,
                segmentsCount = routeSegments.size,
                trainsCount = trains.size
            )
        }
}
