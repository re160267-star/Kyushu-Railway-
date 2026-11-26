package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.MediaUtils
import com.example.data.KyushuQuizBank
import com.example.data.KyushuQuizQuestion
import com.example.data.QuizDifficulty
import com.example.data.RailwayRepository
import com.example.data.ai.KyushuAiService
import com.example.data.ai.RecognizeHints
import com.example.data.ai.RecognizeResult
import com.example.data.local.CompanyEntity
import com.example.data.local.KyushuGeoUtils
import com.example.data.local.LineEntity
import com.example.data.local.LineStationEntity
import com.example.data.local.LodLevel
import com.example.data.local.OfficialImportSummary
import com.example.data.local.RouteSegmentEntity
import com.example.data.local.StationEntity
import com.example.data.local.TrainCatalogEntity
import com.example.data.remote.QuizRunRecord
import com.example.data.remote.StationStamp
import com.example.data.remote.TrainDexEntry
import com.example.data.remote.UserProfile
import com.example.data.remote.UserProgressRepository
import com.google.firebase.ai.Chat
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

data class RailwayDatasetState(
    val companies: List<CompanyEntity> = emptyList(),
    val lines: List<LineEntity> = emptyList(),
    val stations: List<StationEntity> = emptyList(),
    val lineStations: List<LineStationEntity> = emptyList(),
    val routeSegments: List<RouteSegmentEntity> = emptyList(),
    val trainCatalog: List<TrainCatalogEntity> = emptyList(),
    val importSummary: OfficialImportSummary? = null
)

data class QuizSessionState(
    val difficulty: QuizDifficulty = QuizDifficulty.BEGINNER,
    val questions: List<KyushuQuizQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val score: Int = 0,
    val streak: Int = 0,
    val maxStreak: Int = 0,
    val correctCount: Int = 0,
    val questionStartMillis: Long = 0L,
    val lastChosenStation: StationEntity? = null,
    val lastTargetStation: StationEntity? = null,
    val lastDistanceKm: Double? = null,
    val lastWasCorrect: Boolean? = null,
    val aiExplanationState: AiTaskState<String> = AiTaskState.Idle,
    val finished: Boolean = false
)

data class ChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val streaming: Boolean = false
)

class KyushuViewModel(
    private val currentUserId: String,
    private val defaultDisplayName: String,
    private val railwayRepository: RailwayRepository,
    private val userProgressRepository: UserProgressRepository,
    private val aiService: KyushuAiService = KyushuAiService()
) : ViewModel() {

    companion object {
        private const val TAG = "KyushuViewModel"
        private const val STOP_TIMEOUT = 5000L
    }

    private val _importSummary = MutableStateFlow<OfficialImportSummary?>(null)
    val importStatusMessage = MutableStateFlow<String?>(null)

    val dataset: StateFlow<RailwayDatasetState> = combine(
        railwayRepository.companies,
        railwayRepository.lines,
        railwayRepository.stations,
        railwayRepository.lineStations,
        railwayRepository.routeSegments
    ) { companies, lines, stations, lineStations, segments ->
        RailwayDatasetState(
            companies = companies,
            lines = lines,
            stations = stations,
            lineStations = lineStations,
            routeSegments = segments
        )
    }.combine(railwayRepository.trainCatalog) { base, trains ->
        base.copy(trainCatalog = trains)
    }.combine(_importSummary) { base, summary ->
        base.copy(importSummary = summary)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), RailwayDatasetState())

    val userProfile: StateFlow<UiState<UserProfile?>> = userProgressRepository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError(error, "無法讀取個人檔案")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val stationStamps: StateFlow<UiState<List<StationStamp>>> = userProgressRepository.observeStationStamps(currentUserId)
        .map<List<StationStamp>, UiState<List<StationStamp>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError(error, "無法讀取車站集章")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val trainDex: StateFlow<UiState<List<TrainDexEntry>>> = userProgressRepository.observeTrainDex(currentUserId)
        .map<List<TrainDexEntry>, UiState<List<TrainDexEntry>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError(error, "無法讀取列車圖鑑")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val quizRuns: StateFlow<UiState<List<QuizRunRecord>>> = userProgressRepository.observeQuizRuns(currentUserId)
        .map<List<QuizRunRecord>, UiState<List<QuizRunRecord>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError(error, "無法讀取測驗紀錄")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    // Map filter & LOD controls
    private val _selectedOperatorCategory = MutableStateFlow("ALL") // ALL, JR, PRIVATE, SUBWAY, LOCAL, TRAM_MONO
    val selectedOperatorCategory: StateFlow<String> = _selectedOperatorCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedDifficultyFilter = MutableStateFlow<LodLevel?>(null) // null = auto zoom LOD
    val selectedDifficultyFilter: StateFlow<LodLevel?> = _selectedDifficultyFilter.asStateFlow()

    // Station Knowledge Card & AI Trivia
    private val _selectedStation = MutableStateFlow<StationEntity?>(null)
    val selectedStation: StateFlow<StationEntity?> = _selectedStation.asStateFlow()

    private val _stationTriviaState = MutableStateFlow<AiTaskState<String>>(AiTaskState.Idle)
    val stationTriviaState: StateFlow<AiTaskState<String>> = _stationTriviaState.asStateFlow()

    private val _selectedLine = MutableStateFlow<LineEntity?>(null)
    val selectedLine: StateFlow<LineEntity?> = _selectedLine.asStateFlow()

    // Quiz State
    private val _quizState = MutableStateFlow(QuizSessionState())
    val quizState: StateFlow<QuizSessionState> = _quizState.asStateFlow()

    // AI Train Scanner State
    private val _capturedBitmap = MutableStateFlow<Bitmap?>(null)
    val capturedBitmap: StateFlow<Bitmap?> = _capturedBitmap.asStateFlow()

    private val _recognizeState = MutableStateFlow<AiTaskState<RecognizeResult>>(AiTaskState.Idle)
    val recognizeState: StateFlow<AiTaskState<RecognizeResult>> = _recognizeState.asStateFlow()

    private val _lastUsedHints = MutableStateFlow<RecognizeHints?>(null)
    val lastUsedHints: StateFlow<RecognizeHints?> = _lastUsedHints.asStateFlow()

    // AI Concierge Chat State
    private val _chatMessages = MutableStateFlow(
        listOf(
            ChatMessage(
                id = "welcome",
                fromUser = false,
                text = "您好！我是「九州鐵道探索學院」AI 車掌。\n想規劃九州新幹線與觀光列車（由布院之森、指宿玉手箱、A列車）行程，或查詢福岡地下鐵、西鐵轉乘方式嗎？隨時問我！"
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()
    private val _chatSending = MutableStateFlow(false)
    val chatSending: StateFlow<Boolean> = _chatSending.asStateFlow()
    private var activeChat: Chat? = null

    private val _actionFeedback = MutableStateFlow<String?>(null)
    val actionFeedback: StateFlow<String?> = _actionFeedback.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                val summary = railwayRepository.ensureOfficialDatasetImported()
                _importSummary.value = summary
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Official dataset import failed", e)
                importStatusMessage.value = "官方資料匯入失敗：${e.localizedMessage}"
            }
            userProgressRepository.ensureUserProfile(defaultDisplayName)
        }
    }

    fun reimportOfficialDataset() {
        viewModelScope.launch {
            try {
                val summary = railwayRepository.ensureOfficialDatasetImported(forceReimport = true)
                _importSummary.value = summary
                _actionFeedback.value = "已重新匯入並記憶官方資料（${summary.stationsCount} 座九州車站）"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _actionFeedback.value = "重新匯入失敗：${e.localizedMessage}"
            }
        }
    }

    fun clearFeedback() {
        _actionFeedback.value = null
    }

    fun setOperatorCategory(category: String) {
        _selectedOperatorCategory.value = category
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setDifficultyFilter(level: LodLevel?) {
        _selectedDifficultyFilter.value = level
    }

    fun selectStation(station: StationEntity?) {
        _selectedStation.value = station
        if (station == null) {
            _stationTriviaState.value = AiTaskState.Idle
            return
        }
        viewModelScope.launch {
            val cached = railwayRepository.getCachedTrivia(station.id)
            if (!cached.isNullOrBlank()) {
                _stationTriviaState.value = AiTaskState.Success(cached)
            } else {
                _stationTriviaState.value = AiTaskState.Idle
            }
        }
    }

    fun selectLine(line: LineEntity?) {
        _selectedLine.value = line
    }

    fun loadStationAiTrivia(station: StationEntity, lineNames: List<String>, forceRefresh: Boolean = false) {
        viewModelScope.launch {
            if (!forceRefresh) {
                val cached = railwayRepository.getCachedTrivia(station.id)
                if (!cached.isNullOrBlank()) {
                    _stationTriviaState.value = AiTaskState.Success(cached)
                    return@launch
                }
            }
            _stationTriviaState.value = AiTaskState.Loading
            val res = aiService.generateStationTrivia(station, lineNames)
            res.onSuccess { text ->
                railwayRepository.saveCachedTrivia(station.id, text)
                _stationTriviaState.value = AiTaskState.Success(text)
            }.onFailure { err ->
                _stationTriviaState.value = AiTaskState.Error(err.localizedMessage ?: "AI 導覽生成失敗")
            }
        }
    }

    fun unlockExploreStamp(station: StationEntity) {
        viewModelScope.launch {
            val res = userProgressRepository.unlockStationStamp(
                stationId = station.id,
                stationNameJa = station.nameJa,
                stationNameZh = station.nameZh,
                prefecture = station.prefecture,
                fromQuiz = false
            )
            res.onSuccess {
                _actionFeedback.value = "已點亮「${station.nameZh}」車站電子紀念章！"
            }.onFailure { err ->
                _actionFeedback.value = "集章同步失敗：${err.localizedMessage}"
            }
        }
    }

    // --- Quiz Mode (Gameplay 2) ---
    fun startQuiz(difficulty: QuizDifficulty) {
        val bank = KyushuQuizBank.questions.filter { it.difficulty == difficulty }.shuffled().take(5)
        _quizState.value = QuizSessionState(
            difficulty = difficulty,
            questions = bank,
            currentIndex = 0,
            questionStartMillis = System.currentTimeMillis(),
            finished = bank.isEmpty()
        )
    }

    fun submitQuizAnswer(chosenStation: StationEntity) {
        val state = _quizState.value
        val question = state.questions.getOrNull(state.currentIndex) ?: return
        if (state.lastWasCorrect != null) return // already answered this question

        val target = dataset.value.stations.firstOrNull { it.id == question.targetStationId } ?: return
        val distKm = KyushuGeoUtils.haversineKm(
            chosenStation.lat, chosenStation.lon,
            target.lat, target.lon
        )
        val isCorrect = chosenStation.id == target.id || distKm <= 2.5
        val elapsedSec = ((System.currentTimeMillis() - state.questionStartMillis) / 1000L).coerceAtLeast(1L)
        val speedBonus = if (isCorrect) ((25L - elapsedSec).coerceIn(0L, 20L) * 5).toInt() else 0
        val newStreak = if (isCorrect) state.streak + 1 else 0
        val earned = if (isCorrect) 100 + speedBonus + (newStreak - 1) * 20 else 0

        _quizState.value = state.copy(
            score = state.score + earned,
            streak = newStreak,
            maxStreak = maxOf(state.maxStreak, newStreak),
            correctCount = state.correctCount + if (isCorrect) 1 else 0,
            lastChosenStation = chosenStation,
            lastTargetStation = target,
            lastDistanceKm = distKm,
            lastWasCorrect = isCorrect,
            aiExplanationState = AiTaskState.Loading
        )

        if (isCorrect) {
            viewModelScope.launch {
                userProgressRepository.unlockStationStamp(
                    stationId = target.id,
                    stationNameJa = target.nameJa,
                    stationNameZh = target.nameZh,
                    prefecture = target.prefecture,
                    fromQuiz = true
                )
            }
        }

        viewModelScope.launch {
            val aiRes = aiService.generateQuizExplanation(
                questionPrompt = question.prompt,
                targetStation = target,
                chosenStation = chosenStation,
                isCorrect = isCorrect,
                distanceKm = distKm
            )
            val explanation = aiRes.getOrElse { question.fallbackTip }
            _quizState.value = _quizState.value.copy(
                aiExplanationState = AiTaskState.Success(explanation)
            )
        }
    }

    fun nextQuizQuestion() {
        val state = _quizState.value
        val nextIdx = state.currentIndex + 1
        if (nextIdx >= state.questions.size) {
            _quizState.value = state.copy(finished = true)
            viewModelScope.launch {
                userProgressRepository.recordQuizRun(
                    difficulty = state.difficulty.code,
                    score = state.score,
                    correctCount = state.correctCount,
                    totalQuestions = state.questions.size.coerceAtLeast(1),
                    maxStreak = state.maxStreak
                )
            }
        } else {
            _quizState.value = state.copy(
                currentIndex = nextIdx,
                questionStartMillis = System.currentTimeMillis(),
                lastChosenStation = null,
                lastTargetStation = null,
                lastDistanceKm = null,
                lastWasCorrect = null,
                aiExplanationState = AiTaskState.Idle
            )
        }
    }

    // --- AI Train Scanner & Hints Re-analysis ---
    fun analyzeTrainBitmap(bitmap: Bitmap, hints: RecognizeHints? = null) {
        _capturedBitmap.value = bitmap
        _lastUsedHints.value = hints
        _recognizeState.value = AiTaskState.Loading

        viewModelScope.launch {
            val result = aiService.recognizeTrain(bitmap, hints)
            result.onSuccess { res ->
                _recognizeState.value = AiTaskState.Success(res)
                if (res.confidence >= 40) {
                    val thumbB64 = MediaUtils.bitmapToThumbnailBase64(bitmap)
                    val primaryRoute = res.routeProbabilities.firstOrNull()?.routeName ?: ""
                    val hintStr = hints?.let {
                        listOfNotNull(
                            it.suspectedLine.takeIf { s -> s.isNotBlank() },
                            it.excludedModels.takeIf { s -> s.isNotBlank() }?.let { ex -> "排除:$ex" },
                            it.extraNotes.takeIf { s -> s.isNotBlank() }
                        ).joinToString(" / ")
                    }
                    userProgressRepository.saveTrainDexEntry(
                        trainKeyRaw = res.trainKey,
                        trainModel = res.trainModel,
                        series = res.series,
                        operatorName = res.operatorName,
                        routeName = primaryRoute,
                        confidence = res.confidence,
                        summary = res.summary,
                        hints = hintStr,
                        thumbnailBase64 = thumbB64
                    )
                }
            }.onFailure { err ->
                _recognizeState.value = AiTaskState.Error(err.localizedMessage ?: "列車影像辨識失敗")
            }
        }
    }

    fun manualSaveScanToDex(res: RecognizeResult) {
        val bmp = _capturedBitmap.value ?: return
        viewModelScope.launch {
            val thumbB64 = MediaUtils.bitmapToThumbnailBase64(bmp)
            val primaryRoute = res.routeProbabilities.firstOrNull()?.routeName ?: ""
            userProgressRepository.saveTrainDexEntry(
                trainKeyRaw = res.trainKey,
                trainModel = res.trainModel,
                series = res.series,
                operatorName = res.operatorName,
                routeName = primaryRoute,
                confidence = res.confidence,
                summary = res.summary,
                hints = _lastUsedHints.value?.extraNotes,
                thumbnailBase64 = thumbB64
            ).onSuccess {
                _actionFeedback.value = "已收藏「${res.trainModel}」至雲端列車圖鑑！"
            }.onFailure { err ->
                _actionFeedback.value = "收藏失敗：${err.localizedMessage}"
            }
        }
    }

    // --- Profile Display Name Update ---
    fun updateDisplayName(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty() || trimmed.length > 60) {
            _actionFeedback.value = "暱稱需介於 1 至 60 字之間"
            return
        }
        viewModelScope.launch {
            userProgressRepository.updateDisplayName(trimmed)
                .onSuccess { _actionFeedback.value = "已更新車掌暱稱" }
                .onFailure { _actionFeedback.value = "更新失敗：${it.localizedMessage}" }
        }
    }

    // --- AI Concierge Multi-Turn Streaming Chat ---
    fun sendChatMessage(userText: String) {
        val trimmed = userText.trim()
        if (trimmed.isBlank() || _chatSending.value) return

        val chat = activeChat ?: aiService.startConciergeChat().also { activeChat = it }
        val userMsgId = "u_${System.currentTimeMillis()}"
        val botMsgId = "b_${System.currentTimeMillis() + 1}"

        _chatMessages.value = _chatMessages.value +
            ChatMessage(userMsgId, fromUser = true, text = trimmed) +
            ChatMessage(botMsgId, fromUser = false, text = "", streaming = true)
        _chatSending.value = true

        viewModelScope.launch {
            val sb = StringBuilder()
            try {
                aiService.sendChatStream(chat, trimmed).collect { chunk ->
                    sb.append(chunk)
                    val currentText = sb.toString()
                    _chatMessages.value = _chatMessages.value.map { msg ->
                        if (msg.id == botMsgId) msg.copy(text = currentText) else msg
                    }
                }
                val finalText = sb.toString().ifBlank { "抱歉，我暫時無法回覆這個問題，請再試一次。" }
                _chatMessages.value = _chatMessages.value.map { msg ->
                    if (msg.id == botMsgId) msg.copy(text = finalText, streaming = false) else msg
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat error", e)
                _chatMessages.value = _chatMessages.value.map { msg ->
                    if (msg.id == botMsgId) {
                        msg.copy(
                            text = "連線失敗：${e.localizedMessage ?: "請確認網路或稍後重試。"}",
                            streaming = false
                        )
                    } else msg
                }
            } finally {
                _chatSending.value = false
            }
        }
    }

    private fun unwrapFirestoreError(error: Throwable, fallbackMsg: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallbackMsg, rootError)
        return UiState.Error(rootError.localizedMessage ?: fallbackMsg)
    }
}
