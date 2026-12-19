package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class KanbanColumn(
  val title: String,
  val shortcutNumber: String,
) {
  BACKLOG("Backlog", "1"),
  TODAY("Today", "2"),
  IN_PROGRESS("In Progress", "3"),
  DONE("Done", "4");

  companion object {
    fun fromString(raw: String?): KanbanColumn {
      return entries.firstOrNull { it.name == raw } ?: BACKLOG
    }
  }
}

enum class TaskPriority(
  val label: String,
  val weight: Int,
) {
  URGENT("Urgent", 4),
  HIGH("High", 3),
  MEDIUM("Medium", 2),
  LOW("Low", 1);

  companion object {
    fun fromString(raw: String?): TaskPriority {
      return entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
  }
}

@Keep
@IgnoreExtraProperties
data class KanbanTask(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val description: String = "",
  val column: String = KanbanColumn.BACKLOG.name,
  val priority: String = TaskPriority.MEDIUM.name,
  val sortOrder: Long = 0L,
  val dueDateEpochDay: Long = -1L,
  val labels: List<String> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  @get:Exclude
  val kanbanColumn: KanbanColumn
    get() = KanbanColumn.fromString(column)

  @get:Exclude
  val taskPriority: TaskPriority
    get() = TaskPriority.fromString(priority)

  @get:Exclude
  val dueDateDisplay: DueDateDisplay?
    get() = DateUtils.formatDueDate(dueDateEpochDay)
}
