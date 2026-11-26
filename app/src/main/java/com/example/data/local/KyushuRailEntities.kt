package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class LodLevel(val tierRank: Int, val labelZh: String, val descZh: String) {
    NATION(0, "初級・新幹線", "僅顯示新幹線與各縣代表大站"),
    REGION(1, "初級・JR幹線", "包含九州新幹線與主要JR幹線代表站"),
    CITY(2, "中級・私鐵地鐵", "開放西鐵、福岡地下鐵與JR支線"),
    BLOCK(3, "達人・全九州市電", "開放第三部門地方鐵道與長崎/熊本/鹿兒島市電");

    companion object {
        fun fromRaw(raw: String): LodLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CITY
    }
}

enum class MetricType(val labelZh: String) {
    BOARDING("乗車人員（僅上車）"),
    BOARDING_ALIGHTING("乗降人員（上＋下車）");

    companion object {
        fun fromRaw(raw: String): MetricType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BOARDING
    }
}

@Entity(tableName = "companies")
data class CompanyEntity(
    @PrimaryKey val id: String,
    val nameJa: String,
    val nameZh: String,
    val category: String, // JR, PRIVATE, SUBWAY, LOCAL, TRAM_MONO
    val colorHex: String
)

@Entity(
    tableName = "lines",
    foreignKeys = [
        ForeignKey(
            entity = CompanyEntity::class,
            parentColumns = ["id"],
            childColumns = ["companyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("companyId")]
)
data class LineEntity(
    @PrimaryKey val id: String,
    val companyId: String,
    val nameJa: String,
    val nameZh: String,
    val type: String, // SHINKANSEN, JR_MAIN, JR_LOCAL, PRIVATE, SUBWAY, LOCAL, TRAM_MONO
    val minZoom: String, // nation, region, city, block
    val colorHex: String,
    val stationCount: Int
)

@Entity(
    tableName = "stations",
    indices = [Index("prefecture"), Index("primaryCompanyId"), Index("lodLevel")]
)
data class StationEntity(
    @PrimaryKey val id: String,
    val nameJa: String,
    val nameZh: String,
    val kana: String,
    val romaji: String,
    val lat: Double,
    val lon: Double,
    val prefecture: String,
    val primaryCompanyId: String,
    val dailyPassengers: Int,
    val metricType: String, // BOARDING or BOARDING_ALIGHTING
    val dataYear: Int,
    val statSource: String,
    val lodLevel: String, // nation, region, city, block
    val major: Boolean,
    val specialTrainsJson: String, // pipe-separated list
    val triviaSummary: String
) {
    fun specialTrainsList(): List<String> =
        if (specialTrainsJson.isBlank()) emptyList() else specialTrainsJson.split("|")
}

@Entity(
    tableName = "line_stations",
    primaryKeys = ["lineId", "stationId"],
    foreignKeys = [
        ForeignKey(
            entity = LineEntity::class,
            parentColumns = ["id"],
            childColumns = ["lineId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = StationEntity::class,
            parentColumns = ["id"],
            childColumns = ["stationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("lineId"), Index("stationId")]
)
data class LineStationEntity(
    val lineId: String,
    val stationId: String,
    val seq: Int
)

@Entity(
    tableName = "route_segments",
    primaryKeys = ["lineId", "seq"],
    foreignKeys = [
        ForeignKey(
            entity = LineEntity::class,
            parentColumns = ["id"],
            childColumns = ["lineId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("lineId")]
)
data class RouteSegmentEntity(
    val lineId: String,
    val seq: Int,
    val fromStationId: String,
    val toStationId: String,
    val fromLat: Double,
    val fromLon: Double,
    val toLat: Double,
    val toLon: Double
)

@Entity(tableName = "train_catalog")
data class TrainCatalogEntity(
    @PrimaryKey val id: String,
    val nameJa: String,
    val nameZh: String,
    val series: String,
    val operatorName: String,
    val lines: String,
    val maxSpeedKmh: Int,
    val gauge: String,
    val designer: String,
    val debutYear: Int,
    val description: String
)

@Entity(tableName = "ai_trivia_cache")
data class AiTriviaCacheEntity(
    @PrimaryKey val stationId: String,
    val guideMarkdown: String,
    val updatedAtMillis: Long
)
