package com.example.data.local

import android.content.Context
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class WorldPoint(val x: Float, val y: Float)

data class PrefecturePolygon(
    val name: String,
    val points: List<WorldPoint>
)

data class KyushuBoundaryShapes(
    val coastline: List<WorldPoint>,
    val prefectures: List<PrefecturePolygon>
)

object KyushuGeoUtils {
    private const val WORLD = 4096.0

    // Exact Web Mercator projection from RailScope Japan RailwayMap.tsx
    fun project(lat: Double, lon: Double): WorldPoint {
        val x = ((lon + 180.0) / 360.0) * WORLD
        val s = sin(lat * PI / 180.0)
        val y = (0.5 - ln((1.0 + s) / (1.0 - s)) / (4.0 * PI)) * WORLD
        return WorldPoint(x.toFloat(), y.toFloat())
    }

    // Kyushu bounding box in World coordinates (lat 31.0..34.08, lon 129.4..132.1)
    val kyushuTopLeft: WorldPoint by lazy { project(34.05, 129.40) }
    val kyushuBottomRight: WorldPoint by lazy { project(31.02, 132.10) }

    fun levelForZoom(zoom: Float): LodLevel = when {
        zoom < 1.35f -> LodLevel.NATION
        zoom < 2.2f -> LodLevel.REGION
        zoom < 3.6f -> LodLevel.CITY
        else -> LodLevel.BLOCK
    }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }

    fun loadBoundaryShapes(context: Context): KyushuBoundaryShapes {
        val jsonText = context.assets.open("kyushu_railway.json").bufferedReader().use { it.readText() }
        val root = JSONObject(jsonText)
        val coastArr = root.getJSONArray("kyushuCoastline")
        val coastPoints = (0 until coastArr.length()).map { i ->
            val pair = coastArr.getJSONArray(i)
            project(pair.getDouble(0), pair.getDouble(1))
        }
        val prefArr = root.getJSONArray("prefectureBorders")
        val prefectures = (0 until prefArr.length()).map { i ->
            val obj = prefArr.getJSONObject(i)
            val ptsArr = obj.getJSONArray("points")
            val pts = (0 until ptsArr.length()).map { j ->
                val p = ptsArr.getJSONArray(j)
                project(p.getDouble(0), p.getDouble(1))
            }
            PrefecturePolygon(name = obj.getString("name"), points = pts)
        }
        return KyushuBoundaryShapes(coastline = coastPoints, prefectures = prefectures)
    }

    val KYUSHU_PREFECTURES = listOf(
        "福岡縣", "佐賀縣", "長崎縣", "熊本縣", "大分縣", "宮崎縣", "鹿兒島縣"
    )
}
