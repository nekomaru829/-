package com.example.data

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.model.TodoTask
import com.example.model.WeatherCity
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

enum class FirestoreOperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET
}

@Keep
@IgnoreExtraProperties
data class CloudUserPreferences(
    val userId: String = "",
    val cityKey: String = "tokyo",
    val cityName: String = "東京",
    val cityLat: Double = 35.6762,
    val cityLon: Double = 139.6503,
    val rssUrl: String = "https://feeds.bbci.co.uk/japanese/rss.xml",
    val stepsGoal: Long = 8000L,
    val caloriesGoalKcal: Long = 400L,
    val activeMinutesGoal: Long = 30L,
    val sleepGoalMinutes: Long = 420L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudTaskRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val dueIsoDate: String = "",
    val dueTimeLabel: String = "",
    val notes: String = "",
    val completed: Boolean = false,
    val listName: String = "タスク",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class DashboardFirestoreRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun currentUserIdOrNull(): String? = auth.currentUser?.uid?.takeIf { it.isNotBlank() }

    private fun requireUserId(): String =
        currentUserIdOrNull()
            ?: throw IllegalStateException("Firebase Google Sign-In is required before accessing Firestore.")

    private fun handleFirestoreError(
        error: Exception,
        operationType: FirestoreOperationType,
        path: String
    ) {
        val currentUser = auth.currentUser
        val payload = JSONObject().apply {
            put("error", error.message ?: error.toString())
            put("operationType", operationType.name)
            put("path", path)
            put("userId", currentUser?.uid.orEmpty())
            put("email", currentUser?.email.orEmpty())
        }
        Log.e("FirestoreError", payload.toString(), error)
    }

    suspend fun savePreferences(
        city: WeatherCity,
        rssUrl: String,
        stepsGoal: Int,
        caloriesGoalKcal: Int,
        activeMinutesGoal: Int,
        sleepGoalMinutes: Int
    ): Result<Unit> {
        val uid = currentUserIdOrNull() ?: return Result.success(Unit)
        val safeCityKey = sanitizeDocSegment(city.key).ifBlank { "tokyo" }.take(120)
        val safeCityName = city.name.trim().ifBlank { "東京" }.take(120)
        val safeRss = rssUrl.trim().ifBlank { "https://feeds.bbci.co.uk/japanese/rss.xml" }.take(500)
        val safeSteps = stepsGoal.coerceIn(100, 100_000)
        val safeCalories = caloriesGoalKcal.coerceIn(50, 10_000)
        val safeActive = activeMinutesGoal.coerceIn(5, 600)
        val safeSleep = sleepGoalMinutes.coerceIn(180, 720)
        val docRef = db.collection("users").document(uid)
        val path = docRef.path

        return try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "cityKey" to safeCityKey,
                        "cityName" to safeCityName,
                        "cityLat" to city.latitude.coerceIn(-90.0, 90.0),
                        "cityLon" to city.longitude.coerceIn(-180.0, 180.0),
                        "rssUrl" to safeRss,
                        "stepsGoal" to safeSteps,
                        "caloriesGoalKcal" to safeCalories,
                        "activeMinutesGoal" to safeActive,
                        "sleepGoalMinutes" to safeSleep,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "cityKey" to safeCityKey,
                        "cityName" to safeCityName,
                        "cityLat" to city.latitude.coerceIn(-90.0, 90.0),
                        "cityLon" to city.longitude.coerceIn(-180.0, 180.0),
                        "rssUrl" to safeRss,
                        "stepsGoal" to safeSteps,
                        "caloriesGoalKcal" to safeCalories,
                        "activeMinutesGoal" to safeActive,
                        "sleepGoalMinutes" to safeSleep,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                error = e,
                operationType = FirestoreOperationType.UPDATE,
                path = path
            )
            Result.failure(e)
        }
    }

    suspend fun fetchPreferences(): Result<CloudUserPreferences?> {
        val uid = currentUserIdOrNull() ?: return Result.success(null)
        val docRef = db.collection("users").document(uid)
        return try {
            val snap = docRef.get().await()
            val prefs = if (snap.exists()) {
                snap.toObject(CloudUserPreferences::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            Result.success(prefs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOperationType.GET, docRef.path)
            Result.failure(e)
        }
    }

    fun observeTasks(): Flow<List<CloudTaskRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/tasks"
        emitAll(
            db.collection("users").document(uid).collection("tasks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudTaskRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val loggable = firestoreError ?: (error as? Exception)
                    if (loggable != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(loggable, FirestoreOperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertTask(task: TodoTask): Result<Unit> {
        val uid = currentUserIdOrNull() ?: return Result.success(Unit)
        val docId = sanitizeDocSegment(task.id).ifBlank { "task_${System.currentTimeMillis()}" }.take(128)
        val docRef = db.collection("users").document(uid).collection("tasks").document(docId)
        val safeTitle = task.title.trim().take(200)
        if (safeTitle.isEmpty()) return Result.success(Unit)
        val safeListName = task.listName.trim().ifBlank { "タスク" }.take(80)

        return try {
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updateMap = mutableMapOf<String, Any>(
                    "title" to safeTitle,
                    "completed" to task.completed,
                    "listName" to safeListName,
                    "dueIsoDate" to task.dueIsoDate.trim().take(20),
                    "dueTimeLabel" to task.dueTimeLabel.trim().take(16),
                    "notes" to task.notes.trim().take(2000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updateMap).await()
            } else {
                val createMap = mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "dueIsoDate" to task.dueIsoDate.trim().take(20),
                    "dueTimeLabel" to task.dueTimeLabel.trim().take(16),
                    "notes" to task.notes.trim().take(2000),
                    "completed" to task.completed,
                    "listName" to safeListName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, FirestoreOperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    private fun sanitizeDocSegment(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").trim('_')
}
