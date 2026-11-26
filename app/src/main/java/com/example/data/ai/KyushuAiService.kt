package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.StationEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.Chat
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class RecognizeHints(
    val region: String = "日本九州",
    val suspectedLine: String = "",
    val excludedModels: String = "",
    val extraNotes: String = ""
)

data class RouteProbability(
    val routeName: String,
    val probability: Int
)

data class RecognizeResult(
    val trainKey: String,
    val trainModel: String,
    val series: String,
    val operatorName: String,
    val routeProbabilities: List<RouteProbability>,
    val confidence: Int,
    val summary: String,
    val kyushuRelevant: Boolean,
    val highlights: List<String>
)

class KyushuAiService {

    companion object {
        private const val TAG = "KyushuAiService"
        private const val MODEL_NAME = "gemini-3.8-flash"
    }

    private val trainSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "trainKey" to Schema.string(description = "Normalized lowercase snake_case identifier, e.g. jr_kyushu_800"),
                "trainModel" to Schema.string(description = "Traditional Chinese & Japanese full train model name"),
                "series" to Schema.string(description = "Series code, e.g. 800系, N700S系, 883系, 西鉄9000形"),
                "operatorName" to Schema.string(description = "Operator company name, e.g. JR九州, 西日本鐵道, 福岡市地下鐵"),
                "confidence" to Schema.integer(description = "Confidence score from 0 to 100"),
                "kyushuRelevant" to Schema.boolean(description = "Whether this rolling stock operates in Kyushu, Japan"),
                "summary" to Schema.string(description = "Concise Traditional Chinese introduction of this train, livery, and routes (<= 220 chars)"),
                "routeProbabilities" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "routeName" to Schema.string(description = "Candidate railway line name"),
                            "probability" to Schema.integer(description = "Estimated likelihood 0..100")
                        )
                    ),
                    description = "Top 1-3 likely operating routes"
                ),
                "highlights" to Schema.array(
                    items = Schema.string(),
                    description = "2-4 visual or technical highlights observed in the photo"
                )
            )
        )
    }

    private val trainRecognitionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = trainSchema
            },
            systemInstruction = content {
                text(
                    "你是專精日本鐵道、特別是日本九州地區（JR九州、JR西日本博多南線/山陽新幹線、西鐵、福岡市地下鐵、北九州單軌、南阿蘇鐵道、松浦鐵道、島原鐵道、肥薩橙鐵道、長崎/熊本/鹿兒島市電）的列車車型辨識專家。" +
                        "請嚴格根據影像視覺特徵（車頭造型、塗裝配色、頭標、車體標誌、軌距與電車線）判讀車型，若影像非列車請將 confidence 設為 15 以下並誠實說明。所有說明文字使用繁體中文。"
                )
            }
        )
    }

    private val stationGuideModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            systemInstruction = content {
                text(
                    "你是日本九州鐵道文化導覽員。請用親切專業的繁體中文撰寫「車站小百科」，內容精簡有條理（約 180-260 字），" +
                        "分段介紹：1. 車站歷史與地理亮點、2. 在地名產或鐵道便當、3. 推薦停靠觀光列車與轉乘攻略。僅談論日本九州真實鐵道資訊。"
                )
            }
        )
    }

    private val quizExplainModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            systemInstruction = content {
                text(
                    "你是九州鐵道地理測驗教練。請用繁體中文給出 2 至 3 句話（不超過 110 字）的精準解析與記憶口訣，幫助玩家記住該九州車站的路線位置、運量特色或轉乘關係。"
                )
            }
        )
    }

    private val conciergeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            systemInstruction = content {
                text(
                    "你是「九州鐵道探索學院」的 AI 車掌導覽員，專精日本九州七縣（福岡、佐賀、長崎、熊本、大分、宮崎、鹿兒島）鐵道旅遊與官方統計知識。" +
                        "熟悉 JR九州（九州新幹線、西九州新幹線、D&S觀光列車如由布院之森、指宿玉手箱、A列車で行こう、雙星4047、36加3）、西鐵、福岡市地下鐵與第三部門地方鐵道。" +
                        "請用親切、簡明且準確的繁體中文回答使用者問題，並提醒相關轉乘或預約要點。"
                )
            }
        )
    }

    suspend fun recognizeTrain(
        bitmap: Bitmap,
        hints: RecognizeHints? = null
    ): Result<RecognizeResult> {
        return try {
            val hintBlock = if (hints != null && (hints.suspectedLine.isNotBlank() || hints.excludedModels.isNotBlank() || hints.extraNotes.isNotBlank())) {
                buildString {
                    append("\n【使用者提供的二次修正線索】")
                    if (hints.region.isNotBlank()) append("\n- 拍攝地區：${hints.region}")
                    if (hints.suspectedLine.isNotBlank()) append("\n- 推測路線：${hints.suspectedLine}")
                    if (hints.excludedModels.isNotBlank()) append("\n- 排除車型：${hints.excludedModels}")
                    if (hints.extraNotes.isNotBlank()) append("\n- 補充特徵：${hints.extraNotes}")
                }
            } else {
                "\n（請優先判斷是否屬於日本九州鐵道車型，若屬於新幹線、特急、私鐵、地下鐵或路面電車請明確指出系列型號。）"
            }

            val response = withTimeout(60_000L) {
                trainRecognitionModel.generateContent(
                    content {
                        image(bitmap)
                        text("請辨識這張照片中的日本鐵道列車車型、營運公司與可能路線。$hintBlock")
                    }
                )
            }

            val jsonText = response.text ?: throw IllegalStateException("AI 未回傳任何辨識結果。")
            val json = JSONObject(jsonText)
            val probsArr = json.optJSONArray("routeProbabilities")
            val probs = if (probsArr != null) {
                (0 until probsArr.length()).map { i ->
                    val item = probsArr.getJSONObject(i)
                    RouteProbability(
                        routeName = item.optString("routeName", "九州路線"),
                        probability = item.optInt("probability", 50).coerceIn(0, 100)
                    )
                }
            } else emptyList()

            val highlightsArr = json.optJSONArray("highlights")
            val highlights = if (highlightsArr != null) {
                (0 until highlightsArr.length()).map { highlightsArr.getString(it) }
            } else emptyList()

            Result.success(
                RecognizeResult(
                    trainKey = json.optString("trainKey", "kyushu_train"),
                    trainModel = json.optString("trainModel", "未知列車"),
                    series = json.optString("series", ""),
                    operatorName = json.optString("operatorName", "未知公司"),
                    routeProbabilities = probs,
                    confidence = json.optInt("confidence", 0).coerceIn(0, 100),
                    summary = json.optString("summary", ""),
                    kyushuRelevant = json.optBoolean("kyushuRelevant", false),
                    highlights = highlights
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "recognizeTrain timed out", e)
            Result.failure(Exception("AI 影像辨識逾時（60 秒），請確認網路後重試。"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "recognizeTrain failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateStationTrivia(
        station: StationEntity,
        lineNames: List<String>
    ): Result<String> {
        return try {
            val prompt = buildString {
                append("車站：${station.nameZh}（日文：${station.nameJa}／${station.kana}）\n")
                append("所在縣市：${station.prefecture}\n")
                append("所屬路線：${lineNames.joinToString("、")}\n")
                append("官方運量：日均 ${station.dailyPassengers} 人（${station.dataYear}年度，${station.statSource}）\n")
                val specials = station.specialTrainsList()
                if (specials.isNotEmpty()) {
                    append("停靠／相關觀光列車：${specials.joinToString("、")}\n")
                }
                append("請為旅人介紹這座九州車站的在地名產、鐵道歷史與推薦觀光列車體驗。")
            }
            val response = withTimeout(60_000L) {
                stationGuideModel.generateContent(prompt)
            }
            val text = response.text?.trim()
            if (text.isNullOrBlank()) {
                Result.failure(Exception("AI 未回傳車站小百科內容。"))
            } else {
                Result.success(text)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "generateStationTrivia timed out", e)
            Result.failure(Exception("AI 車站小百科生成逾時，請稍後重試。"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "generateStationTrivia failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateQuizExplanation(
        questionPrompt: String,
        targetStation: StationEntity,
        chosenStation: StationEntity?,
        isCorrect: Boolean,
        distanceKm: Double?
    ): Result<String> {
        return try {
            val prompt = buildString {
                append("題目：$questionPrompt\n")
                append("正解車站：${targetStation.nameZh}（${targetStation.nameJa}，${targetStation.prefecture}，日均 ${targetStation.dailyPassengers} 人）\n")
                if (chosenStation != null) {
                    append("玩家點選：${chosenStation.nameZh}（${chosenStation.prefecture}），")
                }
                append(if (isCorrect) "答對了！" else "答錯，距離正解約 ${String.format("%.1f", distanceKm ?: 0.0)} 公里。")
                append("\n請給出簡短的地理/統計解析與記憶技巧。")
            }
            val response = withTimeout(45_000L) {
                quizExplainModel.generateContent(prompt)
            }
            val text = response.text?.trim()
            if (text.isNullOrBlank()) {
                Result.failure(Exception("AI 未回傳測驗解析。"))
            } else {
                Result.success(text)
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(Exception("AI 解析逾時。"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "generateQuizExplanation failed", e)
            Result.failure(e)
        }
    }

    fun startConciergeChat(history: List<Content> = emptyList()): Chat {
        return conciergeModel.startChat(history = history)
    }

    fun sendChatStream(chat: Chat, message: String): Flow<String> {
        return chat.sendMessageStream(message)
            .map { chunk -> chunk.text.orEmpty() }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.e(TAG, "Chat stream error", error)
                throw error
            }
    }
}
