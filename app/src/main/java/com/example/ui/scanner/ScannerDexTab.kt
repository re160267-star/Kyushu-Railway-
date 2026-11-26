package com.example.ui.scanner

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsRailway
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.MediaUtils
import com.example.data.ai.RecognizeHints
import com.example.data.ai.RecognizeResult
import com.example.data.local.TrainCatalogEntity
import com.example.data.remote.TrainDexEntry
import com.example.ui.AiTaskState
import com.example.ui.KyushuViewModel
import com.example.ui.UiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScannerDexTab(
    viewModel: KyushuViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val dataset by viewModel.dataset.collectAsStateWithLifecycle()
    val capturedBitmap by viewModel.capturedBitmap.collectAsStateWithLifecycle()
    val recognizeState by viewModel.recognizeState.collectAsStateWithLifecycle()
    val dexState by viewModel.trainDex.collectAsStateWithLifecycle()

    var showCamera by remember { mutableStateOf(false) }
    var showHintsDialog by remember { mutableStateOf(false) }
    var showGuideSheet by remember { mutableStateOf(false) }
    var selectedCatalogTrain by remember { mutableStateOf<TrainCatalogEntity?>(null) }
    var selectedDexEntry by remember { mutableStateOf<TrainDexEntry?>(null) }
    var subTabIndex by remember { mutableIntStateOf(0) } // 0 = 雲端辨識圖鑑, 1 = 九州名車目錄
    var decodeError by remember { mutableStateOf<String?>(null) }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                decodeError = null
                val bitmap = MediaUtils.decodeMediaToBitmap(context, uri)
                if (bitmap != null) {
                    viewModel.analyzeTrainBitmap(bitmap)
                } else {
                    decodeError = "無法讀取選擇的照片或影片首幀，請換一張再試。"
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Guide button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AI 列車辨識 & 九州圖鑑",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "支援鏡頭實拍、相簿匯入照片與影片首幀自動擷取",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { showGuideSheet = true },
                modifier = Modifier.testTag("open_guide_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                    contentDescription = "拍攝辨識教學指南",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Action buttons: Camera + Gallery/Video Photo Picker
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { showCamera = true },
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("open_camera_button")
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("相機實拍")
            }
            OutlinedButton(
                onClick = {
                    mediaPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("pick_media_button")
            ) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("相簿／影片首幀")
            }
        }

        decodeError?.let { err ->
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = err,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Captured preview + AI analysis result
        capturedBitmap?.let { bmp ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "待辨識列車影像",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )

                    when (val state = recognizeState) {
                        is AiTaskState.Idle -> Unit
                        is AiTaskState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text("Gemini 正在分析車頭造型與塗裝特徵…")
                            }
                        }
                        is AiTaskState.Error -> {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        is AiTaskState.Success -> {
                            TrainRecognitionResultCard(
                                result = state.data,
                                onOpenHints = { showHintsDialog = true },
                                onManualSave = { viewModel.manualSaveScanToDex(state.data) }
                            )
                        }
                    }
                }
            }
        }

        // Sub-tabs: Cloud Dex vs Kyushu Catalog
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = subTabIndex == 0,
                onClick = { subTabIndex = 0 },
                label = {
                    val count = (dexState as? UiState.Success)?.data?.size ?: 0
                    Text("我的雲端圖鑑 ($count)")
                },
                modifier = Modifier.testTag("dex_tab_cloud")
            )
            FilterChip(
                selected = subTabIndex == 1,
                onClick = { subTabIndex = 1 },
                label = { Text("九州名車圖庫 (${dataset.trainCatalog.size})") },
                modifier = Modifier.testTag("dex_tab_catalog")
            )
        }

        if (subTabIndex == 0) {
            when (val state = dexState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Text(state.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "雲端圖鑑目前尚無紀錄。拍攝或上傳一張列車照片（信心值達 40% 以上將自動收錄），也可切換右側瀏覽九州名車目錄！",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        state.data.forEach { entry ->
                            CloudDexItemCard(
                                entry = entry,
                                onClick = { selectedDexEntry = entry }
                            )
                        }
                    }
                }
            }
        } else {
            dataset.trainCatalog.forEach { train ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedCatalogTrain = train }
                        .testTag("catalog_train_${train.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.DirectionsRailway,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${train.nameZh} (${train.series})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${train.operatorName} · ${train.lines}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "${train.maxSpeedKmh} km/h",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    if (showCamera) {
        CameraCaptureSheet(
            onCaptured = { bmp ->
                showCamera = false
                viewModel.analyzeTrainBitmap(bmp)
            },
            onDismiss = { showCamera = false }
        )
    }

    if (showHintsDialog) {
        HintsReanalysisDialog(
            onDismiss = { showHintsDialog = false },
            onSubmit = { hints ->
                showHintsDialog = false
                capturedBitmap?.let { bmp ->
                    viewModel.analyzeTrainBitmap(bmp, hints)
                }
            }
        )
    }

    if (showGuideSheet) {
        ModalBottomSheet(onDismissRequest = { showGuideSheet = false }) {
            RecognitionGuideContent(onClose = { showGuideSheet = false })
        }
    }

    selectedCatalogTrain?.let { train ->
        ModalBottomSheet(onDismissRequest = { selectedCatalogTrain = null }) {
            TrainCatalogDetailContent(train = train)
        }
    }

    selectedDexEntry?.let { entry ->
        ModalBottomSheet(onDismissRequest = { selectedDexEntry = null }) {
            CloudDexDetailContent(entry = entry)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrainRecognitionResultCard(
    result: RecognizeResult,
    onOpenHints: () -> Unit,
    onManualSave: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = result.trainModel,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${result.operatorName} ${if (result.series.isNotBlank()) "· ${result.series}" else ""}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Surface(
                color = if (result.confidence >= 70) Color(0xFFD3F2E5) else MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = "信心值 ${result.confidence}%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        if (result.confidence >= 40) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF1B7F5C),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "信心值達門檻，已自動累計至雲端列車圖鑑",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF1B7F5C)
                )
            }
        }

        if (result.summary.isNotBlank()) {
            Text(
                text = result.summary,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        if (result.routeProbabilities.isNotEmpty()) {
            Text(
                text = "可能行駛路線機率",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            result.routeProbabilities.forEach { rp ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(rp.routeName, style = MaterialTheme.typography.bodyMedium)
                        Text("${rp.probability}%", style = MaterialTheme.typography.labelMedium)
                    }
                    LinearProgressIndicator(
                        progress = { (rp.probability / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (result.highlights.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                result.highlights.forEach { tag ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenHints,
                modifier = Modifier
                    .weight(1f)
                    .testTag("open_hints_button")
            ) {
                Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("線索修正重辨識")
            }
            Button(
                onClick = onManualSave,
                modifier = Modifier
                    .weight(1f)
                    .testTag("save_train_dex_button")
            ) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("收藏至圖鑑")
            }
        }
    }
}

@Composable
private fun CloudDexItemCard(
    entry: TrainDexEntry,
    onClick: () -> Unit
) {
    val thumbBitmap = remember(entry.thumbnailBase64) {
        MediaUtils.decodeBase64Bitmap(entry.thumbnailBase64)
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("cloud_dex_${entry.trainKey}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (thumbBitmap != null) {
                Image(
                    bitmap = thumbBitmap.asImageBitmap(),
                    contentDescription = entry.trainModel,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.DirectionsRailway,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = entry.trainModel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${entry.operatorName} ${if (entry.routeName.isNotBlank()) "· ${entry.routeName}" else ""}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "辨識 ${entry.recognitionCount} 次 · 最高信心 ${entry.bestConfidence}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun HintsReanalysisDialog(
    onDismiss: () -> Unit,
    onSubmit: (RecognizeHints) -> Unit
) {
    var suspectedLine by remember { mutableStateOf("") }
    var excludedModels by remember { mutableStateOf("") }
    var extraNotes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("提供線索二次修正辨識")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "若新幹線（如 N700S 與 800 系）或塗裝相近的九州特急出現誤判，可補充拍攝線索讓 Gemini 重新推論。",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = suspectedLine,
                    onValueChange = { suspectedLine = it },
                    label = { Text("推測路線 / 拍攝車站（如：西九州新幹線、由布院）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("hint_line_input")
                )
                OutlinedTextField(
                    value = excludedModels,
                    onValueChange = { excludedModels = it },
                    label = { Text("確定排除的車型（如：非 885 系）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("hint_exclude_input")
                )
                OutlinedTextField(
                    value = extraNotes,
                    onValueChange = { extraNotes = it },
                    label = { Text("外觀細節補充（如：紅白色車鼻、木質車廂）") },
                    modifier = Modifier.fillMaxWidth().testTag("hint_notes_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        RecognizeHints(
                            region = "日本九州",
                            suspectedLine = suspectedLine.trim(),
                            excludedModels = excludedModels.trim(),
                            extraNotes = extraNotes.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("submit_hints_button")
            ) {
                Text("送出重辨識")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun TrainCatalogDetailContent(train: TrainCatalogEntity) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(train.nameZh, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("${train.nameJa} · ${train.series}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text("營運公司：${train.operatorName}")
        Text("代表行駛路線：${train.lines}")
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("最高營運速度：${train.maxSpeedKmh} km/h", style = MaterialTheme.typography.labelLarge)
            Text("軌距：${train.gauge}", style = MaterialTheme.typography.labelLarge)
        }
        Text("設計團隊：${train.designer}（${train.debutYear} 年登場）", style = MaterialTheme.typography.bodyMedium)
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = train.description,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}

@Composable
private fun CloudDexDetailContent(entry: TrainDexEntry) {
    val thumbBitmap = remember(entry.thumbnailBase64) {
        MediaUtils.decodeBase64Bitmap(entry.thumbnailBase64)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        thumbBitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = entry.trainModel,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
        }
        Text(entry.trainModel, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("${entry.operatorName} · ${entry.series}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text("代表路線：${entry.routeName.ifBlank { "九州鐵道路網" }}")
        Text("累計辨識次數：${entry.recognitionCount} 次 · 最高信心值：${entry.bestConfidence}%", style = MaterialTheme.typography.labelLarge)
        if (!entry.lastHints.isNullOrBlank()) {
            Text("最後修正線索：${entry.lastHints}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (entry.summary.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(entry.summary, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
            }
        }
    }
}

@Composable
private fun RecognitionGuideContent(onClose: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("拍攝與 AI 辨識教學指南", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("1. 最佳角度：於月台安全黃線內，斜 45 度同時拍到車頭造型與車身塗裝最準確。")
        Text("2. 辨識關鍵特徵：水戶岡銳治設計的九州觀光列車（由布院之森、36ぷらす3、A列車）具有金色字樣或雙色車頭，盡量避開強逆光。")
        Text("3. 影片自動取幀：從相簿選擇月台進站短片時，系統會自動擷取首幀高畫質畫面進行壓縮送審。")
        Text("4. 線索二次修正：若系統將 N700S 海鷗與 800 系燕子號混淆，點擊「線索修正重辨識」輸入拍攝車站即可精準修正。")
        Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text("了解，開始拍攝")
        }
    }
}
