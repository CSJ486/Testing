package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class KanbanRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(
    context: Context
  ) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  private fun tasksCollection(uid: String) =
    db.collection("users").document(uid).collection("tasks")

  fun observeTasks(userId: String): Flow<List<KanbanTask>> = flow {
    if (userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed; refusing cross-user observation." }
    val path = "users/$uid/tasks"
    emitAll(
      tasksCollection(uid)
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(KanbanTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedWith(compareBy<KanbanTask> { it.sortOrder }.thenBy { it.createdAt?.seconds ?: 0L })
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun createTask(
    userId: String,
    title: String,
    description: String,
    column: KanbanColumn,
    priority: TaskPriority,
    sortOrder: Long,
    dueDateEpochDay: Long,
    labels: List<String>,
  ): Result<String> {
    var docPath = "users/$userId/tasks"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      val cleanTitle = title.trim()
      require(cleanTitle.isNotEmpty() && cleanTitle.length <= 160) {
        "Task title must be 1 to 160 characters."
      }
      val cleanDescription = description.trim().take(1000)
      val cleanLabels =
        labels.map { it.trim().take(24) }.filter { it.isNotEmpty() }.distinct().take(5)
      val safeSortOrder = sortOrder.coerceIn(0L, 1_000_000_000_000L)
      val safeDueDay = if (dueDateEpochDay < 0L) -1L else dueDateEpochDay.coerceAtMost(100_000L)

      val docRef = tasksCollection(uid).document()
      docPath = docRef.path
      val payload =
        mapOf(
          "userId" to uid,
          "title" to cleanTitle,
          "description" to cleanDescription,
          "column" to column.name,
          "priority" to priority.name,
          "sortOrder" to safeSortOrder,
          "dueDateEpochDay" to safeDueDay,
          "labels" to cleanLabels,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun moveTask(
    userId: String,
    taskId: String,
    targetColumn: KanbanColumn,
    newSortOrder: Long,
  ): Result<Unit> {
    var docPath = "users/$userId/tasks/$taskId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(taskId.isNotBlank()) { "Task ID must not be blank." }
      val safeSortOrder = newSortOrder.coerceIn(0L, 1_000_000_000_000L)
      val docRef = tasksCollection(uid).document(taskId)
      docPath = docRef.path
      docRef
        .update(
          mapOf(
            "column" to targetColumn.name,
            "sortOrder" to safeSortOrder,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateTask(
    userId: String,
    taskId: String,
    title: String,
    description: String,
    column: KanbanColumn,
    priority: TaskPriority,
    sortOrder: Long,
    dueDateEpochDay: Long,
    labels: List<String>,
  ): Result<Unit> {
    var docPath = "users/$userId/tasks/$taskId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      require(taskId.isNotBlank()) { "Task ID must not be blank." }
      val cleanTitle = title.trim()
      require(cleanTitle.isNotEmpty() && cleanTitle.length <= 160) {
        "Task title must be 1 to 160 characters."
      }
      val cleanDescription = description.trim().take(1000)
      val cleanLabels =
        labels.map { it.trim().take(24) }.filter { it.isNotEmpty() }.distinct().take(5)
      val safeSortOrder = sortOrder.coerceIn(0L, 1_000_000_000_000L)
      val safeDueDay = if (dueDateEpochDay < 0L) -1L else dueDateEpochDay.coerceAtMost(100_000L)

      val docRef = tasksCollection(uid).document(taskId)
      docPath = docRef.path
      docRef
        .update(
          mapOf(
            "title" to cleanTitle,
            "description" to cleanDescription,
            "column" to column.name,
            "priority" to priority.name,
            "sortOrder" to safeSortOrder,
            "dueDateEpochDay" to safeDueDay,
            "labels" to cleanLabels,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
    var docPath = "users/$userId/tasks/$taskId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
      require(taskId.isNotBlank()) { "Task ID must not be blank." }
      val docRef = tasksCollection(uid).document(taskId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }
}
