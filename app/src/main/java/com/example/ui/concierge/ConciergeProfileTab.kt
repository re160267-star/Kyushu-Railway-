package com.example.ui.concierge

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.signOutUser
import com.example.ui.ChatMessage
import com.example.ui.KyushuViewModel
import com.example.ui.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ConciergeProfileTab(
    viewModel: KyushuViewModel,
    userEmail: String?,
    modifier: Modifier = Modifier
) {
    var sectionIndex by remember { mutableIntStateOf(0) } // 0 = AI車掌, 1 = 個人檔案與資料來源合規

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = sectionIndex == 0,
                onClick = { sectionIndex = 0 },
                leadingIcon = { Icon(Icons.Default.SmartToy, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = { Text("AI 車掌導覽") },
                modifier = Modifier.testTag("tab_section_ai_chat")
            )
            FilterChip(
                selected = sectionIndex == 1,
                onClick = { sectionIndex = 1 },
                leadingIcon = { Icon(Icons.Default.Policy, contentDescription = null, modifier = Modifier.size(18.dp)) },
                label = { Text("檔案・資料庫・授權聲明") },
                modifier = Modifier.testTag("tab_section_profile_compliance")
            )
        }

        if (sectionIndex == 0) {
            AiConductorChatSection(viewModel = viewModel, modifier = Modifier.weight(1f))
        } else {
            ProfileAndComplianceSection(
                viewModel = viewModel,
                userEmail = userEmail,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiConductorChatSection(
    viewModel: KyushuViewModel,
    modifier: Modifier = Modifier
) {
    val messages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val sending by viewModel.chatSending.collectAsStateWithLifecycle()
    var inputText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val quickPrompts = remember {
        listOf(
            "博多到由布院推薦搭哪台觀光列車？",
            "西九州新幹線如何接力轉乘？",
            "福岡地下鐵七隈線延伸到哪一站？",
            "九州哪三座城市有路面電車？"
        )
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    quickPrompts.forEach { q ->
                        AssistChip(
                            onClick = { viewModel.sendChatMessage(q) },
                            enabled = !sending,
                            label = { Text(q, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                ChatBubble(msg = msg)
            }
        }

        Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("詢問九州鐵道路線、轉乘或觀光列車…") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("concierge_input")
                )
                IconButton(
                    onClick = {
                        val msg = inputText
                        inputText = ""
                        viewModel.sendChatMessage(msg)
                    },
                    enabled = inputText.isNotBlank() && !sending,
                    modifier = Modifier.testTag("concierge_send_button")
                ) {
                    if (sending) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "送出訊息",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(msg: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (msg.fromUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (msg.fromUser) 18.dp else 4.dp,
                bottomEnd = if (msg.fromUser) 4.dp else 18.dp
            ),
            tonalElevation = if (msg.fromUser) 0.dp else 2.dp,
            modifier = Modifier.widthIn(max = 310.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = msg.text.ifBlank { if (msg.streaming) "正在思考回覆…" else "" },
                    color = if (msg.fromUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
private fun ProfileAndComplianceSection(
    viewModel: KyushuViewModel,
    userEmail: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val stampsState by viewModel.stationStamps.collectAsStateWithLifecycle()
    val dexState by viewModel.trainDex.collectAsStateWithLifecycle()
    val dataset by viewModel.dataset.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    var editingName by remember(profile?.displayName) {
        mutableStateOf(profile?.displayName ?: "九州鐵道旅人")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Account & Profile Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("探索者雲端檔案", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (!userEmail.isNullOrBlank()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(Icons.Default.CloudDone, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = editingName,
                        onValueChange = { editingName = it },
                        label = { Text("車掌暱稱") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("display_name_input")
                    )
                    Button(
                        onClick = { viewModel.updateDisplayName(editingName) },
                        modifier = Modifier.testTag("save_display_name_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("儲存")
                    }
                }

                val stampCount = (stampsState as? UiState.Success)?.data?.size ?: 0
                val dexCount = (dexState as? UiState.Success)?.data?.size ?: 0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("累積總分：${profile?.totalScore ?: 0}", style = MaterialTheme.typography.labelLarge)
                    Text("集章：$stampCount 站", style = MaterialTheme.typography.labelLarge)
                    Text("雲端圖鑑：$dexCount 種", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = {
                        signOutUser(credentialManager = credentialManager, scope = scope)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("登出 Google 帳號")
                }
            }
        }

        // Room DB Official Data Import Status Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("本機 Room 官方鐵道資料庫記憶狀態", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                val summary = dataset.importSummary
                if (summary != null) {
                    val timeStr = remember(summary.lastImportedAtMillis) {
                        SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.TAIWAN).format(Date(summary.lastImportedAtMillis))
                    }
                    Text("已封存範圍：日本九州地區限定（Lat 31.0°–34.0°N, Lon 129.4°–132.1°E）", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "營運公司 ${summary.companiesCount} 家 · 路線 ${summary.linesCount} 條 · 車站 ${summary.stationsCount} 座 · 名車 ${summary.trainsCount} 款",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("最近匯入時間：$timeStr", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Text("資料載入中…", style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedButton(
                    onClick = { viewModel.reimportOfficialDataset() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reimport_official_data_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("重新匯入並驗證官方九州資料")
                }
            }
        }

        // Privacy Policy & Image Rights Usage Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("隱私權政策與影像使用授權說明", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "1. 相機與相簿零權限取用：實拍功能僅在按下拍照時截取即時畫面；相簿與影片匯入採用 Android 系統 Photo Picker，不會掃描或取得您的裝置相簿權限。\n" +
                        "2. AI 影像推論與縮圖保存：送出辨識之列車影像僅用於雲端車型判讀，系統僅將壓縮後的低解析縮圖（≤280px）與辨識統計存於您個人專屬的 Firebase Firestore 雲端空間，不會公開分享給他人。\n" +
                        "3. 拍攝安全與影像權益：於月台拍攝列車請遵守各鐵道業者安全規範，禁止使用閃光燈或跨越安全黃線；上傳他人攝影作品時請確保具合法使用權。",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        // Official CC BY 4.0 & Statistical Attribution Footer
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("官方資料來源與 CC BY 4.0 授權標示", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "出典：国土交通省「国土数値情報（鉄道データ N02・駅別乗降客数データ S12）」(CC BY 4.0) を加工して作成",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "運量統計出處：JR九州（乗車人員）、JR西日本、西日本鉄道（乗降人員）、福岡市交通局（福岡市地下鉄 乗車人員）、北九州高速鉄道、肥薩おれんじ鉄道、南阿蘇鉄道、松浦鉄道、島原鉄道、くま川鉄道、平成筑豊鉄道、長崎電気軌道、熊本市交通局、鹿児島市交通局及国土交通省九州運輸局統計要覧。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "※ 系統已嚴格區分「乗車人員（僅上車）」與「乗降人員（上下車合計）」，地圖測驗與知識卡均附年度與統計口徑標註。",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
