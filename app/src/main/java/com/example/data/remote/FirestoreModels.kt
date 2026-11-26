package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "九州鐵道旅人",
    val totalScore: Long = 0L,
    val quizzesCompleted: Long = 0L,
    val bestStreak: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StationStamp(
    @DocumentId val id: String = "",
    val userId: String = "",
    val stationId: String = "",
    val stationNameJa: String = "",
    val stationNameZh: String = "",
    val prefecture: String = "",
    val unlockedVia: String = "EXPLORE",
    val quizCorrectCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TrainDexEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val trainKey: String = "",
    val trainModel: String = "",
    val series: String = "",
    val operatorName: String = "",
    val routeName: String = "",
    val bestConfidence: Long = 0L,
    val recognitionCount: Long = 1L,
    val summary: String = "",
    val lastHints: String? = null,
    val thumbnailBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizRunRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val difficulty: String = "BEGINNER",
    val score: Long = 0L,
    val correctCount: Long = 0L,
    val totalQuestions: Long = 5L,
    val maxStreak: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)
