package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class UserProgressRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("使用者尚未透過 Google 登入。")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val docRef = db.collection("users").document(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.GET, docRef.path, userId)
                }
        )
    }

    fun observeStationStamps(userId: String): Flow<List<StationStamp>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/station_stamps"
        emitAll(
            db.collection("users").document(userId).collection("station_stamps")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StationStamp::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.LIST, path, userId)
                }
        )
    }

    fun observeTrainDex(userId: String): Flow<List<TrainDexEntry>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/train_dex"
        emitAll(
            db.collection("users").document(userId).collection("train_dex")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TrainDexEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.LIST, path, userId)
                }
        )
    }

    fun observeQuizRuns(userId: String): Flow<List<QuizRunRecord>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/quiz_runs"
        emitAll(
            db.collection("users").document(userId).collection("quiz_runs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        QuizRunRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    rethrowOrLog(error, OperationType.LIST, path, userId)
                }
        )
    }

    suspend fun ensureUserProfile(defaultDisplayName: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = defaultDisplayName.trim().ifBlank { "九州鐵道旅人" }.take(60)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "totalScore" to 0L,
                    "quizzesCompleted" to 0L,
                    "bestStreak" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(newName: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val safeName = newName.trim()
            require(safeName.length in 1..60) { "暱稱長度需介於 1 至 60 字之間" }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun unlockStationStamp(
        stationId: String,
        stationNameJa: String,
        stationNameZh: String,
        prefecture: String,
        fromQuiz: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/station_stamps/$stationId"
        return try {
            val uid = requireUserId()
            require(stationId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) { "Invalid stationId" }
            val docRef = db.collection("users").document(uid)
                .collection("station_stamps").document(stationId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "stationId" to stationId,
                    "stationNameJa" to stationNameJa.take(60),
                    "stationNameZh" to stationNameZh.take(60),
                    "prefecture" to prefecture,
                    "unlockedVia" to if (fromQuiz) "QUIZ" else "EXPLORE",
                    "quizCorrectCount" to if (fromQuiz) 1L else 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else if (fromQuiz) {
                val prevCount = existing.getLong("quizCorrectCount") ?: 0L
                docRef.update(
                    mapOf(
                        "unlockedVia" to "QUIZ",
                        "quizCorrectCount" to (prevCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveTrainDexEntry(
        trainKeyRaw: String,
        trainModel: String,
        series: String,
        operatorName: String,
        routeName: String,
        confidence: Int,
        summary: String,
        hints: String?,
        thumbnailBase64: String?
    ): Result<Unit> {
        val safeKey = trainKeyRaw
            .lowercase()
            .replace(Regex("[^a-z0-9_\\-]"), "_")
            .trim('_')
            .ifBlank { "train_${System.currentTimeMillis()}" }
            .take(80)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/train_dex/$safeKey"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
                .collection("train_dex").document(safeKey)
            docPath = docRef.path
            val existing = docRef.get().await()
            val clampedConf = confidence.coerceIn(0, 100).toLong()
            val safeThumb = thumbnailBase64?.takeIf { it.length <= 200_000 }
            val safeHints = hints?.trim()?.takeIf { it.isNotBlank() }?.take(300)

            if (!existing.exists()) {
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "trainKey" to safeKey,
                    "trainModel" to trainModel.trim().ifBlank { "未知鐵道列車" }.take(80),
                    "series" to series.trim().take(60),
                    "operatorName" to operatorName.trim().ifBlank { "九州鐵道" }.take(60),
                    "routeName" to routeName.trim().take(120),
                    "bestConfidence" to clampedConf,
                    "recognitionCount" to 1L,
                    "summary" to summary.trim().take(1000),
                    "lastHints" to safeHints,
                    "thumbnailBase64" to safeThumb,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            } else {
                val prevBest = existing.getLong("bestConfidence") ?: 0L
                val prevCount = existing.getLong("recognitionCount") ?: 1L
                val updates = mutableMapOf<String, Any>(
                    "trainModel" to trainModel.trim().ifBlank { "未知鐵道列車" }.take(80),
                    "series" to series.trim().take(60),
                    "operatorName" to operatorName.trim().ifBlank { "九州鐵道" }.take(60),
                    "routeName" to routeName.trim().take(120),
                    "bestConfidence" to maxOf(prevBest, clampedConf),
                    "recognitionCount" to (prevCount + 1L),
                    "summary" to summary.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeHints != null) updates["lastHints"] = safeHints
                if (safeThumb != null) updates["thumbnailBase64"] = safeThumb
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordQuizRun(
        difficulty: String,
        score: Int,
        correctCount: Int,
        totalQuestions: Int,
        maxStreak: Int
    ): Result<Unit> {
        val runId = "run_${UUID.randomUUID().toString().take(16)}"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/quiz_runs/$runId"
        return try {
            val uid = requireUserId()
            val safeDiff = if (difficulty in listOf("BEGINNER", "INTERMEDIATE", "MASTER")) difficulty else "BEGINNER"
            val safeTotal = totalQuestions.coerceIn(1, 50)
            val safeCorrect = correctCount.coerceIn(0, safeTotal)
            val safeStreak = maxStreak.coerceIn(0, safeTotal)
            val safeScore = score.coerceAtLeast(0).toLong()

            val runRef = db.collection("users").document(uid)
                .collection("quiz_runs").document(runId)
            docPath = runRef.path
            runRef.set(
                mapOf(
                    "userId" to uid,
                    "difficulty" to safeDiff,
                    "score" to safeScore,
                    "correctCount" to safeCorrect.toLong(),
                    "totalQuestions" to safeTotal.toLong(),
                    "maxStreak" to safeStreak.toLong(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val profileRef = db.collection("users").document(uid)
            val snap = profileRef.get().await()
            if (snap.exists()) {
                val prevScore = snap.getLong("totalScore") ?: 0L
                val prevRuns = snap.getLong("quizzesCompleted") ?: 0L
                val prevBestStreak = snap.getLong("bestStreak") ?: 0L
                profileRef.update(
                    mapOf(
                        "totalScore" to (prevScore + safeScore),
                        "quizzesCompleted" to (prevRuns + 1L),
                        "bestStreak" to maxOf(prevBestStreak, safeStreak.toLong()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    private fun rethrowOrLog(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }
}
