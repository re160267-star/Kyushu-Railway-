package com.example.data

import com.example.data.local.KyushuGeoUtils
import com.example.data.local.StationEntity
import com.example.data.remote.StationStamp

enum class QuizDifficulty(val code: String, val labelZh: String, val lodHint: String) {
    BEGINNER("BEGINNER", "初級・新幹線大站", "僅顯示新幹線與各縣代表大站（nation / region）"),
    INTERMEDIATE("INTERMEDIATE", "中級・私鐵地下鐵", "開放西鐵、福岡地下鐵與 JR 幹線（city）"),
    MASTER("MASTER", "達人・全九州市電", "開放全九州第三部門、秘境站與三大市電（block）")
}

data class KyushuQuizQuestion(
    val id: String,
    val difficulty: QuizDifficulty,
    val targetStationId: String,
    val prompt: String,
    val statBadge: String,
    val fallbackTip: String
)

data class KyushuTitleBadge(
    val id: String,
    val title: String,
    val description: String,
    val unlocked: Boolean,
    val progressText: String
)

object KyushuQuizBank {

    val questions: List<KyushuQuizQuestion> = listOf(
        // BEGINNER (nation / region)
        KyushuQuizQuestion(
            id = "q_beg_hakata",
            difficulty = QuizDifficulty.BEGINNER,
            targetStationId = "hakata",
            prompt = "請在九州地圖上找出 JR 九州日均乗車人員超過 12 萬人（124,992人），並同時匯聚九州新幹線、山陽新幹線與地下鐵的九州最大門戶車站！",
            statBadge = "2025年度 JR九州第1位",
            fallbackTip = "博多站位於福岡市中心東側，是連結山陽新幹線與九州新幹線的核心轉乘點。"
        ),
        KyushuQuizQuestion(
            id = "q_beg_takeo",
            difficulty = QuizDifficulty.BEGINNER,
            targetStationId = "takeo_onsen",
            prompt = "哪一座車站目前實施全日本唯一的「新幹線與在來線同月台對面轉乘（対面乗換）」，接力連接博多方向特急與西九州新幹線？",
            statBadge = "西九州新幹線接力樞紐",
            fallbackTip = "武雄溫泉站位於佐賀縣西部，是西九州新幹線「かもめ」與「リレーかもめ」的對面轉乘站。"
        ),
        KyushuQuizQuestion(
            id = "q_beg_kagoshima_chuo",
            difficulty = QuizDifficulty.BEGINNER,
            targetStationId = "kagoshima_chuo",
            prompt = "請找出日本新幹線路網的最南端終點站（舊稱西鹿兒島站），可在此轉乘觀光列車「指宿之玉手箱」！",
            statBadge = "2025年度 22,340人/日",
            fallbackTip = "鹿兒島中央站位於鹿兒島灣西岸，是九州新幹線南端終點與指宿枕崎線起點。"
        ),
        KyushuQuizQuestion(
            id = "q_beg_kumamoto",
            difficulty = QuizDifficulty.BEGINNER,
            targetStationId = "kumamoto",
            prompt = "由建築師安藤忠雄設計「武者返」白色站體，並為《A列車で行こう》與《阿蘇男孩！》重要出發站的熊本縣最大車站是哪一站？",
            statBadge = "2025年度 28,450人/日",
            fallbackTip = "熊本站位於熊本縣中部，連接九州新幹線、鹿兒島本線、豐肥本線與熊本市電。"
        ),
        KyushuQuizQuestion(
            id = "q_beg_kokura",
            difficulty = QuizDifficulty.BEGINNER,
            targetStationId = "kokura",
            prompt = "哪一座北九州大站是本州進入九州的第一個新幹線停靠站，且北九州單軌電車直接穿入車站建築大廳？",
            statBadge = "2025年度 34,820人/日",
            fallbackTip = "小倉站位於福岡縣東北端關門海峽旁，匯聚山陽新幹線、鹿兒島本線與日豐本線。"
        ),
        KyushuQuizQuestion(
            id = "q_beg_oita",
            difficulty = QuizDifficulty.BEGINNER,
            targetStationId = "oita",
            prompt = "東九州最大的鐵道樞紐，日豐本線、久大本線與豐肥本線三線在此交會的是哪一座縣廳車站？",
            statBadge = "2025年度 18,750人/日",
            fallbackTip = "大分站位於大分縣別府灣南岸，是串聯東九州南北與橫斷阿蘇路線的起終點。"
        ),
        KyushuQuizQuestion(
            id = "q_beg_nagasaki",
            difficulty = QuizDifficulty.BEGINNER,
            targetStationId = "nagasaki",
            prompt = "請找出西九州新幹線「かもめ（鷗號）」的最西端海港終點站，出站即可轉乘長崎電氣軌道！",
            statBadge = "2025年度 11,920人/日",
            fallbackTip = "長崎站位於長崎縣南西端海灣，2022年隨著西九州新幹線通車啟用全新高架海景站體。"
        ),

        // INTERMEDIATE (city: Nishitetsu, Fukuoka Subway, JR branch/special lines)
        KyushuQuizQuestion(
            id = "q_int_nishitetsu_fukuoka",
            difficulty = QuizDifficulty.INTERMEDIATE,
            targetStationId = "nishitetsu_fukuoka",
            prompt = "請在九州地圖上找出西鐵天神大牟田線日均乗降突破 12 萬人（128,754人）的起點車站！",
            statBadge = "西鐵 2025年度 128,754人(乗降)",
            fallbackTip = "西鐵福岡(天神)站位於福岡市繁華心臟地帶，注意西鐵公布的是「乗降人員（上+下）」。"
        ),
        KyushuQuizQuestion(
            id = "q_int_hakataminami",
            difficulty = QuizDifficulty.INTERMEDIATE,
            targetStationId = "hakataminami",
            prompt = "在九州境內，唯一由「JR 西日本」利用新幹線回送線改建、僅需330日圓即可搭乘新幹線列車通勤的在來線終點站是哪一站？",
            statBadge = "JR西日本 博多南線",
            fallbackTip = "博多南站位於博多站南側約8.5公里處，雖跑新幹線列車但在法規上屬於在來線（博多南線）。"
        ),
        KyushuQuizQuestion(
            id = "q_int_fukuoka_airport",
            difficulty = QuizDifficulty.INTERMEDIATE,
            targetStationId = "fukuoka_airport",
            prompt = "全日本少見地下鐵直通航廈！從博多搭地下鐵空港線僅需 2 站 5 分鐘即可抵達的機場車站是哪一站？",
            statBadge = "福岡市地下鐵空港線 28,640人",
            fallbackTip = "福岡機場站位於博多站東側不遠處，與國內線航廈地下直結。"
        ),
        KyushuQuizQuestion(
            id = "q_int_yufuin",
            difficulty = QuizDifficulty.INTERMEDIATE,
            targetStationId = "yufuin",
            prompt = "位於久大本線、擁有建築師磯崎新設計黑色挑高木造站舍，並為觀光特急「由布院之森」高人氣目的地的是哪一站？",
            statBadge = "JR九州 久大本線名站",
            fallbackTip = "由布院站位於大分縣中部由布岳山腳，從博多或大分搭乘久大本線皆可抵達。"
        ),
        KyushuQuizQuestion(
            id = "q_int_dazaifu",
            difficulty = QuizDifficulty.INTERMEDIATE,
            targetStationId = "dazaifu",
            prompt = "西鐵太宰府線的終點站，車站融合朱紅鳥居與梅花意象，觀光電車「旅人（たびと）」固定開往哪裡？",
            statBadge = "西鐵太宰府線 13,620人(乗降)",
            fallbackTip = "太宰府站位於福岡縣筑紫野・太宰府市，由西鐵二日市站轉入支線兩站即達。"
        ),
        KyushuQuizQuestion(
            id = "q_int_nishioyama",
            difficulty = QuizDifficulty.INTERMEDIATE,
            targetStationId = "nishioyama",
            prompt = "請找出「JR 日本最南端無人車站」，月台正對開聞岳並設有象徵幸福的黃色郵筒！",
            statBadge = "JR最南端の駅（指宿枕崎線）",
            fallbackTip = "西大山站位於鹿兒島縣薩摩半島最南端（指宿與枕崎之間）。"
        ),
        KyushuQuizQuestion(
            id = "q_int_aso",
            difficulty = QuizDifficulty.INTERMEDIATE,
            targetStationId = "aso",
            prompt = "深入世界級破火山口內部，站內設有「小黑（KURO）」犬站長室的豐肥本線代表站是哪一站？",
            statBadge = "JR九州 豐肥本線",
            fallbackTip = "阿蘇站位於熊本縣東北部阿蘇火山口北側，是搭乘阿蘇男孩！的核心站。"
        ),

        // MASTER (block: 3rd sector local lines, trams, hidden gems)
        KyushuQuizQuestion(
            id = "q_mas_takamori",
            difficulty = QuizDifficulty.MASTER,
            targetStationId = "takamori",
            prompt = "2023年地震復舊全線通車！以《航海王》弗蘭奇銅像與櫻花隧道聞名的「南阿蘇鐵道」東端終點站是哪一站？",
            statBadge = "南阿蘇鐵道高森線",
            fallbackTip = "高森站位於熊本縣阿蘇外輪山南側的高森町，自豐肥本線立野站東行貫穿南阿蘇。"
        ),
        KyushuQuizQuestion(
            id = "q_mas_omisaki",
            difficulty = QuizDifficulty.MASTER,
            targetStationId = "omisaki",
            prompt = "在九州島原半島東岸，以「日本離海最近的無柵欄無人車站」與滿掛黃色許願手帕著稱的島原鐵道車站是哪一站？",
            statBadge = "島原鐵道海景秘境站",
            fallbackTip = "大三東站位於長崎縣島原半島東北岸有明海濱，位於諫早與島原之間。"
        ),
        KyushuQuizQuestion(
            id = "q_mas_tabira",
            difficulty = QuizDifficulty.MASTER,
            targetStationId = "tabira_hiradoguchi",
            prompt = "請找出松浦鐵道西九州線上「日本本土普通鐵道最西端車站」（扣除沖繩單軌），鄰近平戶大橋！",
            statBadge = "松浦鐵道 日本最西端",
            fallbackTip = "田平平戶口站位於長崎縣西北端平戶瀨戶對岸，為松浦鐵道西九州線最西端突出的地點。"
        ),
        KyushuQuizQuestion(
            id = "q_mas_taniyama_tram",
            difficulty = QuizDifficulty.MASTER,
            targetStationId = "taniyama_tram",
            prompt = "請找出「日本最南端的路面電車終點停留場」，屬於鹿兒島市電1系統！",
            statBadge = "鹿兒島市電 日本最南端電停",
            fallbackTip = "鹿兒島市電谷山電停位於鹿兒島市區南側（鹿兒島中央站南下方）。"
        ),
        KyushuQuizQuestion(
            id = "q_mas_torichosuji",
            difficulty = QuizDifficulty.MASTER,
            targetStationId = "torichosuji",
            prompt = "熊本市電日均乗降最高的核心停留場（約 11,200 人），出站即可仰望熊本城天守閣的是哪一站？",
            statBadge = "熊本市電A系統",
            fallbackTip = "通町筋電停位於熊本市中心，從JR熊本站前搭市電往東即可抵達。"
        ),
        KyushuQuizQuestion(
            id = "q_mas_hitoyoshi",
            difficulty = QuizDifficulty.MASTER,
            targetStationId = "hitoyoshi_onsen",
            prompt = "擁有復古木造站舍與觀光列車「田園交響曲」，為熊本南部「球磨川鐵道」西端起點的是哪一站？",
            statBadge = "球磨川鐵道湯前線",
            fallbackTip = "人吉溫泉站位於熊本縣南部人吉盆地西側。"
        ),
        KyushuQuizQuestion(
            id = "q_mas_kikugaoka",
            difficulty = QuizDifficulty.MASTER,
            targetStationId = "kikugaoka",
            prompt = "從小倉站大樓穿出的跨座式「北九州單軌電車」，其南端終點站與車輛基地位於哪一站？",
            statBadge = "北九州單軌小倉線",
            fallbackTip = "企救丘站位於北九州市小倉南區，由小倉站一路向南行駛約19分鐘即達。"
        )
    )

    fun evaluateTitles(
        stamps: List<StationStamp>,
        allStations: List<StationEntity>
    ): List<KyushuTitleBadge> {
        val stampedIds = stamps.map { it.stationId }.toSet()
        val prefCounts = stamps.groupingBy { it.prefecture }.eachCount()

        val fukuokaCount = prefCounts["福岡縣"] ?: 0
        val sagaNagasakiCount = (prefCounts["佐賀縣"] ?: 0) + (prefCounts["長崎縣"] ?: 0)
        val kumamotoCount = prefCounts["熊本縣"] ?: 0
        val shinkansenCore = listOf("hakata", "shintos", "kurume", "kumamoto", "shin_yatsushiro", "sendai", "kagoshima_chuo")
        val shinkansenUnlocked = shinkansenCore.count { it in stampedIds }
        val prefsCovered = KyushuGeoUtils.KYUSHU_PREFECTURES.count { (prefCounts[it] ?: 0) > 0 }
        val asoSet = listOf("tateno", "aso", "takamori").count { it in stampedIds }
        val onsenSet = listOf("yufuin", "beppu").count { it in stampedIds }

        return listOf(
            KyushuTitleBadge(
                id = "fukuoka_commuter",
                title = "福岡通勤達人",
                description = "於福岡縣點亮 4 座車站（JR / 西鐵 / 地下鐵）",
                unlocked = fukuokaCount >= 4,
                progressText = "${fukuokaCount.coerceAtMost(4)} / 4 站"
            ),
            KyushuTitleBadge(
                id = "aso_traveler",
                title = "阿蘇鐵道旅人",
                description = "造訪立野、阿蘇、高森其中 2 座火山鐵道車站",
                unlocked = asoSet >= 2,
                progressText = "$asoSet / 2 站"
            ),
            KyushuTitleBadge(
                id = "shinkansen_master",
                title = "九州新幹線全制霸",
                description = "集滿九州新幹線 7 座核心代表車站",
                unlocked = shinkansenUnlocked >= 7,
                progressText = "$shinkansenUnlocked / 7 站"
            ),
            KyushuTitleBadge(
                id = "nishikyushu_relay",
                title = "西九州接力旅人",
                description = "於佐賀縣與長崎縣合計點亮 3 座車站",
                unlocked = sagaNagasakiCount >= 3,
                progressText = "${sagaNagasakiCount.coerceAtMost(3)} / 3 站"
            ),
            KyushuTitleBadge(
                id = "oita_onsen",
                title = "大分雙湯名旅",
                description = "集齊別府與由布院雙溫泉大站",
                unlocked = onsenSet >= 2,
                progressText = "$onsenSet / 2 站"
            ),
            KyushuTitleBadge(
                id = "kumamoto_explorer",
                title = "火之國熊本巡禮",
                description = "於熊本縣點亮 4 座車站（含市電/地方鐵道）",
                unlocked = kumamotoCount >= 4,
                progressText = "${kumamotoCount.coerceAtMost(4)} / 4 站"
            ),
            KyushuTitleBadge(
                id = "kyushu_7_pref",
                title = "九州七縣制霸大師",
                description = "在九州全部 7 個縣市皆點亮至少 1 座車站",
                unlocked = prefsCovered >= 7,
                progressText = "$prefsCovered / 7 縣"
            )
        )
    }
}
