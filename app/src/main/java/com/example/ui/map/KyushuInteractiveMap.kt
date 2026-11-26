package com.example.ui.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.CompanyEntity
import com.example.data.local.KyushuGeoUtils
import com.example.data.local.LineEntity
import com.example.data.local.LodLevel
import com.example.data.local.RouteSegmentEntity
import com.example.data.local.StationEntity
import kotlin.math.hypot

@Composable
fun KyushuInteractiveMap(
    companies: List<CompanyEntity>,
    lines: List<LineEntity>,
    stations: List<StationEntity>,
    segments: List<RouteSegmentEntity>,
    selectedCategory: String,
    forcedLod: LodLevel?,
    stampedStationIds: Set<String>,
    selectedStationId: String? = null,
    highlightTargetStationId: String? = null,
    highlightChosenStationId: String? = null,
    searchQuery: String = "",
    onStationClick: (StationEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    val shapes = remember(context) { KyushuGeoUtils.loadBoundaryShapes(context) }
    val companyMap = remember(companies) { companies.associateBy { it.id } }
    val lineMap = remember(lines) { lines.associateBy { it.id } }
    val stationMap = remember(stations) { stations.associateBy { it.id } }

    var zoom by remember { mutableFloatStateOf(1.0f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(Pair(1f, 1f)) }

    val activeLod = forcedLod ?: KyushuGeoUtils.levelForZoom(zoom)

    // Filter lines by operator category and LOD tier
    val visibleLineIds = remember(lines, companyMap, selectedCategory, activeLod) {
        lines.filter { line ->
            val comp = companyMap[line.companyId]
            val matchesCat = selectedCategory == "ALL" || comp?.category == selectedCategory
            val lineTier = LodLevel.fromRaw(line.minZoom).tierRank
            matchesCat && lineTier <= activeLod.tierRank
        }.map { it.id }.toSet()
    }

    // Filter stations by LOD, operator category, and search query
    val visibleStations = remember(stations, companyMap, selectedCategory, activeLod, searchQuery, highlightTargetStationId, highlightChosenStationId) {
        val q = searchQuery.trim().lowercase()
        stations.filter { st ->
            if (st.id == highlightTargetStationId || st.id == highlightChosenStationId) return@filter true
            val comp = companyMap[st.primaryCompanyId]
            val matchesCat = selectedCategory == "ALL" || comp?.category == selectedCategory
            if (!matchesCat) return@filter false
            if (q.isNotEmpty()) {
                return@filter st.nameZh.lowercase().contains(q) ||
                    st.nameJa.lowercase().contains(q) ||
                    st.kana.contains(q) ||
                    st.romaji.lowercase().contains(q) ||
                    st.prefecture.contains(q)
            }
            val stTier = LodLevel.fromRaw(st.lodLevel).tierRank
            stTier <= activeLod.tierRank
        }
    }

    // Project station coordinates
    val projectedStations = remember(visibleStations) {
        visibleStations.associateWith { st -> KyushuGeoUtils.project(st.lat, st.lon) }
    }

    val seaColor = Color(0xFFD8E8F4)
    val landFill = Color(0xFFFAF6EB)
    val landBorder = Color(0xFF8AA3B8)
    val prefBorderColor = Color(0xFFC9C3B4)
    val stampGold = Color(0xFFD97706)
    val labelInk = Color(0xFF1A2230)

    val prefFillColors = remember {
        mapOf(
            "福岡縣" to Color(0xFFF3EFE2),
            "佐賀縣" to Color(0xFFEDEFE2),
            "長崎縣" to Color(0xFFEAF0EC),
            "熊本縣" to Color(0xFFF4ECE4),
            "大分縣" to Color(0xFFEAEFF4),
            "宮崎縣" to Color(0xFFF1EFE0),
            "鹿兒島縣" to Color(0xFFF3EAE8)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(seaColor)
    ) {
        val touchRadiusPx = with(density) { 28.dp.toPx() }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("kyushu_interactive_map")
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        val newZoom = (zoom * zoomChange).coerceIn(0.85f, 7.5f)
                        zoom = newZoom
                        panOffset += pan
                    }
                }
                .pointerInput(visibleStations, zoom, panOffset, canvasSize) {
                    detectTapGestures { tap ->
                        val (w, h) = canvasSize
                        val tl = KyushuGeoUtils.kyushuTopLeft
                        val br = KyushuGeoUtils.kyushuBottomRight
                        val worldW = (br.x - tl.x).coerceAtLeast(1f)
                        val worldH = (br.y - tl.y).coerceAtLeast(1f)
                        val baseScale = minOf(w * 0.88f / worldW, h * 0.88f / worldH) * zoom
                        val centerWorldX = (tl.x + br.x) / 2f
                        val centerWorldY = (tl.y + br.y) / 2f

                        var bestStation: StationEntity? = null
                        var bestDist = touchRadiusPx
                        for (st in visibleStations) {
                            val wp = KyushuGeoUtils.project(st.lat, st.lon)
                            val sx = w / 2f + (wp.x - centerWorldX) * baseScale + panOffset.x
                            val sy = h / 2f + (wp.y - centerWorldY) * baseScale + panOffset.y
                            val d = hypot(tap.x - sx, tap.y - sy)
                            if (d < bestDist) {
                                bestDist = d
                                bestStation = st
                            }
                        }
                        if (bestStation != null) {
                            onStationClick(bestStation)
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            canvasSize = w to h

            val tl = KyushuGeoUtils.kyushuTopLeft
            val br = KyushuGeoUtils.kyushuBottomRight
            val worldW = (br.x - tl.x).coerceAtLeast(1f)
            val worldH = (br.y - tl.y).coerceAtLeast(1f)
            val baseScale = minOf(w * 0.88f / worldW, h * 0.88f / worldH) * zoom
            val centerWorldX = (tl.x + br.x) / 2f
            val centerWorldY = (tl.y + br.y) / 2f

            fun toScreen(wx: Float, wy: Float): Offset = Offset(
                x = w / 2f + (wx - centerWorldX) * baseScale + panOffset.x,
                y = h / 2f + (wy - centerWorldY) * baseScale + panOffset.y
            )

            // 1. Subtle coordinate grid lines (navigation chart feel)
            val gridStep = 140f
            var gx = (panOffset.x % gridStep)
            while (gx < w) {
                drawLine(
                    color = Color.White.copy(alpha = 0.25f),
                    start = Offset(gx, 0f),
                    end = Offset(gx, h),
                    strokeWidth = 1f
                )
                gx += gridStep
            }
            var gy = (panOffset.y % gridStep)
            while (gy < h) {
                drawLine(
                    color = Color.White.copy(alpha = 0.25f),
                    start = Offset(0f, gy),
                    end = Offset(w, gy),
                    strokeWidth = 1f
                )
                gy += gridStep
            }

            // 2. Kyushu outer island polygon
            if (shapes.coastline.isNotEmpty()) {
                val coastPath = Path().apply {
                    val first = toScreen(shapes.coastline.first().x, shapes.coastline.first().y)
                    moveTo(first.x, first.y)
                    for (pt in shapes.coastline.drop(1)) {
                        val s = toScreen(pt.x, pt.y)
                        lineTo(s.x, s.y)
                    }
                    close()
                }
                drawPath(path = coastPath, color = landFill)
                drawPath(
                    path = coastPath,
                    color = landBorder,
                    style = Stroke(width = 3f, join = StrokeJoin.Round)
                )
            }

            // 3. 7 Prefecture fills & borders
            for (pref in shapes.prefectures) {
                if (pref.points.isEmpty()) continue
                val prefPath = Path().apply {
                    val f = toScreen(pref.points.first().x, pref.points.first().y)
                    moveTo(f.x, f.y)
                    for (pt in pref.points.drop(1)) {
                        val s = toScreen(pt.x, pt.y)
                        lineTo(s.x, s.y)
                    }
                    close()
                }
                drawPath(
                    path = prefPath,
                    color = prefFillColors[pref.name] ?: landFill
                )
                drawPath(
                    path = prefPath,
                    color = prefBorderColor,
                    style = Stroke(width = 1.6f, join = StrokeJoin.Round)
                )
            }

            // 4. Railway route segments
            for (seg in segments) {
                if (seg.lineId !in visibleLineIds) continue
                val line = lineMap[seg.lineId] ?: continue
                val lineColor = parseHexColor(line.colorHex)
                val p1 = KyushuGeoUtils.project(seg.fromLat, seg.fromLon)
                val p2 = KyushuGeoUtils.project(seg.toLat, seg.toLon)
                val s1 = toScreen(p1.x, p1.y)
                val s2 = toScreen(p2.x, p2.y)
                val isShinkansen = line.type == "SHINKANSEN"
                val strokeW = when {
                    isShinkansen -> 6.5f
                    line.type == "JR_MAIN" -> 4.2f
                    else -> 3.2f
                }

                // White casing for clarity
                drawLine(
                    color = Color.White.copy(alpha = 0.85f),
                    start = s1,
                    end = s2,
                    strokeWidth = strokeW + 2.6f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = lineColor,
                    start = s1,
                    end = s2,
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round,
                    pathEffect = if (isShinkansen) null else null
                )
            }

            // 5. Quiz distance vector line (if target & chosen differ)
            if (highlightTargetStationId != null && highlightChosenStationId != null &&
                highlightTargetStationId != highlightChosenStationId
            ) {
                val tSt = stationMap[highlightTargetStationId]
                val cSt = stationMap[highlightChosenStationId]
                if (tSt != null && cSt != null) {
                    val tp = KyushuGeoUtils.project(tSt.lat, tSt.lon)
                    val cp = KyushuGeoUtils.project(cSt.lat, cSt.lon)
                    drawLine(
                        color = Color(0xFFC8102E),
                        start = toScreen(cp.x, cp.y),
                        end = toScreen(tp.x, tp.y),
                        strokeWidth = 4f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                    )
                }
            }

            // 6. Stations + Labels
            for ((st, wp) in projectedStations) {
                val pos = toScreen(wp.x, wp.y)
                if (pos.x < -60f || pos.x > w + 60f || pos.y < -60f || pos.y > h + 60f) continue

                val isSelected = st.id == selectedStationId
                val isTarget = st.id == highlightTargetStationId
                val isChosen = st.id == highlightChosenStationId
                val isStamped = st.id in stampedStationIds
                val compColor = parseHexColor(companyMap[st.primaryCompanyId]?.colorHex ?: "#0F4C81")

                val radius = when {
                    isTarget || isSelected -> 12.5f
                    st.major -> 9.5f
                    else -> 6.8f
                }

                if (isStamped) {
                    drawCircle(
                        color = stampGold.copy(alpha = 0.28f),
                        radius = radius + 7f,
                        center = pos
                    )
                    drawCircle(
                        color = stampGold,
                        radius = radius + 3.5f,
                        center = pos,
                        style = Stroke(width = 2.5f)
                    )
                }

                if (isTarget) {
                    drawCircle(
                        color = Color(0xFF1B7F5C).copy(alpha = 0.25f),
                        radius = radius + 12f,
                        center = pos
                    )
                }

                if (isChosen && !isTarget) {
                    drawCircle(
                        color = Color(0xFFC8102E).copy(alpha = 0.25f),
                        radius = radius + 10f,
                        center = pos
                    )
                }

                // Station dot
                drawCircle(
                    color = when {
                        isTarget -> Color(0xFF1B7F5C)
                        isChosen -> Color(0xFFC8102E)
                        else -> compColor
                    },
                    radius = radius,
                    center = pos
                )
                drawCircle(
                    color = Color.White,
                    radius = radius * 0.52f,
                    center = pos
                )

                // Label visibility based on LOD / zoom / search
                val showLabel = isSelected || isTarget || isChosen ||
                    (st.major && (activeLod != LodLevel.NATION || zoom >= 1.0f)) ||
                    zoom >= 2.2f || searchQuery.isNotBlank()

                if (showLabel) {
                    val labelLayout = textMeasurer.measure(
                        text = st.nameZh,
                        style = TextStyle(
                            fontSize = if (st.major || isSelected || isTarget) 11.5.sp else 10.sp,
                            fontWeight = if (st.major || isSelected || isTarget) FontWeight.Bold else FontWeight.Medium,
                            color = if (isTarget) Color(0xFF0A4D36) else labelInk
                        )
                    )
                    val labelX = pos.x + radius + 5f
                    val labelY = pos.y - labelLayout.size.height / 2f
                    if (labelX + labelLayout.size.width < w + 40f && labelY > -20f && labelY < h) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.82f),
                            topLeft = Offset(labelX - 3f, labelY - 1f),
                            size = androidx.compose.ui.geometry.Size(
                                labelLayout.size.width + 6f,
                                labelLayout.size.height + 2f
                            ),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                        )
                        drawText(
                            textLayoutResult = labelLayout,
                            topLeft = Offset(labelX, labelY)
                        )
                    }
                }
            }
        }

        // Top-Left LOD Indicator Pill
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            shape = RoundedCornerShape(50),
            tonalElevation = 2.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        ) {
            Text(
                text = "LOD：${activeLod.labelZh}（${visibleStations.size}站）",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        // Bottom-Right Map Zoom & Reset Controls (minimum 48.dp touch target)
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
        ) {
            FilledTonalIconButton(
                onClick = { zoom = (zoom * 1.35f).coerceAtMost(7.5f) },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("map_zoom_in")
            ) {
                Icon(Icons.Default.Add, contentDescription = "放大地圖")
            }
            FilledTonalIconButton(
                onClick = { zoom = (zoom / 1.35f).coerceAtLeast(0.85f) },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("map_zoom_out")
            ) {
                Icon(Icons.Default.Remove, contentDescription = "縮小地圖")
            }
            FilledTonalIconButton(
                onClick = {
                    zoom = 1.0f
                    panOffset = Offset.Zero
                },
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("map_reset_view")
            ) {
                Icon(Icons.Default.MyLocation, contentDescription = "重設九州視野")
            }
        }
    }
}

fun parseHexColor(hex: String): Color {
    return try {
        val clean = hex.removePrefix("#")
        val value = clean.toLong(16)
        if (clean.length == 6) Color(0xFF000000L or value) else Color(value)
    } catch (_: Exception) {
        Color(0xFF0F4C81)
    }
}
