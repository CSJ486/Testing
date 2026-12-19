package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DateUtils
import com.example.data.KanbanColumn
import com.example.data.KanbanRepository
import com.example.data.KanbanTask
import com.example.data.TaskPriority
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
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

enum class DueFilter(val label: String) {
  ALL("All Dates"),
  OVERDUE("Overdue"),
  TODAY("Due Today"),
  UPCOMING("Upcoming"),
}

enum class NavDirection {
  LEFT,
  RIGHT,
  UP,
  DOWN,
}

data class BoardFilterState(
  val searchQuery: String = "",
  val priorityFilter: TaskPriority? = null,
  val dueFilter: DueFilter = DueFilter.ALL,
) {
  val isActive: Boolean
    get() = searchQuery.isNotBlank() || priorityFilter != null || dueFilter != DueFilter.ALL
}

data class BoardUiModel(
  val tasksState: UiState<List<KanbanTask>> = UiState.Loading,
  val columns: Map<KanbanColumn, List<KanbanTask>> = KanbanColumn.entries.associateWith { emptyList() },
  val totalTaskCount: Int = 0,
  val filteredTaskCount: Int = 0,
  val filters: BoardFilterState = BoardFilterState(),
  val focusedColumn: KanbanColumn = KanbanColumn.TODAY,
  val focusedTaskId: String? = null,
  val isMutating: Boolean = false,
)

class KanbanBoardViewModel(
  private val repository: KanbanRepository,
  private val currentUserId: String,
) : ViewModel() {

  private val _filters = MutableStateFlow(BoardFilterState())
  val filters: StateFlow<BoardFilterState> = _filters.asStateFlow()

  private val _focusedColumn = MutableStateFlow(KanbanColumn.TODAY)
  private val _focusedTaskId = MutableStateFlow<String?>(null)
  private val _isMutating = MutableStateFlow(false)

  private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val messages = _messages.asSharedFlow()

  private val tasksStateFlow: StateFlow<UiState<List<KanbanTask>>> =
    repository
      .observeTasks(currentUserId)
      .map<List<KanbanTask>, UiState<List<KanbanTask>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing tasks", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync tasks"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val boardState: StateFlow<BoardUiModel> =
    combine(
        tasksStateFlow,
        _filters,
        _focusedColumn,
        _focusedTaskId,
        _isMutating,
      ) { tasksState, filterState, focusedCol, focusedId, mutating ->
        val allTasks = (tasksState as? UiState.Success)?.data.orEmpty()
        val filtered = applyFilters(allTasks, filterState)
        val grouped =
          KanbanColumn.entries.associateWith { col ->
            filtered
              .filter { it.kanbanColumn == col }
              .sortedWith(compareBy<KanbanTask> { it.sortOrder }.thenBy { it.createdAt?.seconds ?: 0L })
          }
        val validFocusedId =
          if (focusedId != null && filtered.any { it.id == focusedId }) focusedId else null

        BoardUiModel(
          tasksState = tasksState,
          columns = grouped,
          totalTaskCount = allTasks.size,
          filteredTaskCount = filtered.size,
          filters = filterState,
          focusedColumn = focusedCol,
          focusedTaskId = validFocusedId,
          isMutating = mutating,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = BoardUiModel(),
      )

  fun onSearchQueryChange(query: String) {
    _filters.value = _filters.value.copy(searchQuery = query)
  }

  fun onPriorityFilterChange(priority: TaskPriority?) {
    _filters.value =
      _filters.value.copy(
        priorityFilter = if (_filters.value.priorityFilter == priority) null else priority
      )
  }

  fun onDueFilterChange(dueFilter: DueFilter) {
    _filters.value =
      _filters.value.copy(
        dueFilter = if (_filters.value.dueFilter == dueFilter) DueFilter.ALL else dueFilter
      )
  }

  fun clearFilters() {
    _filters.value = BoardFilterState()
  }

  fun focusColumn(column: KanbanColumn) {
    _focusedColumn.value = column
    val tasksInCol = boardState.value.columns[column].orEmpty()
    if (_focusedTaskId.value == null || tasksInCol.none { it.id == _focusedTaskId.value }) {
      _focusedTaskId.value = tasksInCol.firstOrNull()?.id
    }
  }

  fun focusTask(task: KanbanTask) {
    _focusedColumn.value = task.kanbanColumn
    _focusedTaskId.value = task.id
  }

  fun clearTaskFocus() {
    _focusedTaskId.value = null
  }

  fun navigateFocus(direction: NavDirection) {
    val state = boardState.value
    val cols = KanbanColumn.entries
    val currentCol = state.focusedColumn
    val currentTasks = state.columns[currentCol].orEmpty()
    val currentIndex = currentTasks.indexOfFirst { it.id == state.focusedTaskId }

    when (direction) {
      NavDirection.UP -> {
        if (currentTasks.isEmpty()) return
        val nextIdx = if (currentIndex <= 0) 0 else currentIndex - 1
        _focusedTaskId.value = currentTasks[nextIdx].id
      }
      NavDirection.DOWN -> {
        if (currentTasks.isEmpty()) return
        val nextIdx =
          if (currentIndex < 0) 0 else (currentIndex + 1).coerceAtMost(currentTasks.lastIndex)
        _focusedTaskId.value = currentTasks[nextIdx].id
      }
      NavDirection.LEFT -> {
        val colIdx = cols.indexOf(currentCol)
        val targetCol = cols[(colIdx - 1).coerceAtLeast(0)]
        _focusedColumn.value = targetCol
        val targetTasks = state.columns[targetCol].orEmpty()
        _focusedTaskId.value =
          if (targetTasks.isEmpty()) null
          else targetTasks[currentIndex.coerceIn(0, targetTasks.lastIndex)].id
      }
      NavDirection.RIGHT -> {
        val colIdx = cols.indexOf(currentCol)
        val targetCol = cols[(colIdx + 1).coerceAtMost(cols.lastIndex)]
        _focusedColumn.value = targetCol
        val targetTasks = state.columns[targetCol].orEmpty()
        _focusedTaskId.value =
          if (targetTasks.isEmpty()) null
          else targetTasks[currentIndex.coerceIn(0, targetTasks.lastIndex)].id
      }
    }
  }

  fun moveFocusedTaskByColumnOffset(delta: Int) {
    val state = boardState.value
    val task = findFocusedTask(state) ?: return
    val cols = KanbanColumn.entries
    val currentIdx = cols.indexOf(task.kanbanColumn)
    val targetIdx = (currentIdx + delta).coerceIn(0, cols.lastIndex)
    if (targetIdx == currentIdx) return
    val targetColumn = cols[targetIdx]
    moveTaskToColumn(task, targetColumn, targetIndexInColumn = null)
    _focusedColumn.value = targetColumn
  }

  fun moveFocusedTaskWithinColumn(delta: Int) {
    val state = boardState.value
    val task = findFocusedTask(state) ?: return
    val colTasks = state.columns[task.kanbanColumn].orEmpty()
    val currentIdx = colTasks.indexOfFirst { it.id == task.id }
    if (currentIdx < 0) return
    val targetIdx = (currentIdx + delta).coerceIn(0, colTasks.lastIndex)
    if (targetIdx == currentIdx) return
    moveTaskToColumn(task, task.kanbanColumn, targetIndexInColumn = targetIdx)
  }

  fun moveTaskToColumn(
    task: KanbanTask,
    targetColumn: KanbanColumn,
    targetIndexInColumn: Int? = null,
  ) {
    val currentColTasks =
      boardState.value.columns[targetColumn].orEmpty().filter { it.id != task.id }
    val newSortOrder = computeSortOrder(currentColTasks, targetIndexInColumn)
    if (task.kanbanColumn == targetColumn && task.sortOrder == newSortOrder) return

    _focusedColumn.value = targetColumn
    _focusedTaskId.value = task.id

    viewModelScope.launch {
      _isMutating.value = true
      val result = repository.moveTask(currentUserId, task.id, targetColumn, newSortOrder)
      _isMutating.value = false
      result.onFailure {
        _messages.tryEmit(it.localizedMessage ?: "Couldn't move task")
      }
    }
  }

  fun createTask(
    title: String,
    description: String = "",
    column: KanbanColumn = _focusedColumn.value,
    priority: TaskPriority = TaskPriority.MEDIUM,
    dueDateEpochDay: Long = -1L,
    labels: List<String> = emptyList(),
  ) {
    val cleanTitle = title.trim()
    if (cleanTitle.isEmpty()) {
      _messages.tryEmit("Enter a task title first")
      return
    }
    val existingInCol = boardState.value.columns[column].orEmpty()
    val nextSortOrder = (existingInCol.maxOfOrNull { it.sortOrder } ?: 0L) + ORDER_STEP

    viewModelScope.launch {
      _isMutating.value = true
      val result =
        repository.createTask(
          userId = currentUserId,
          title = cleanTitle,
          description = description,
          column = column,
          priority = priority,
          sortOrder = nextSortOrder,
          dueDateEpochDay = dueDateEpochDay,
          labels = labels,
        )
      _isMutating.value = false
      result
        .onSuccess { newId ->
          _focusedColumn.value = column
          _focusedTaskId.value = newId
        }
        .onFailure {
          _messages.tryEmit(it.localizedMessage ?: "Couldn't create task")
        }
    }
  }

  fun updateTask(
    task: KanbanTask,
    title: String,
    description: String,
    column: KanbanColumn,
    priority: TaskPriority,
    dueDateEpochDay: Long,
    labels: List<String>,
  ) {
    val cleanTitle = title.trim()
    if (cleanTitle.isEmpty()) {
      _messages.tryEmit("Task title cannot be blank")
      return
    }
    val sortOrder =
      if (task.kanbanColumn == column) {
        task.sortOrder
      } else {
        val existingInCol = boardState.value.columns[column].orEmpty()
        (existingInCol.maxOfOrNull { it.sortOrder } ?: 0L) + ORDER_STEP
      }

    viewModelScope.launch {
      _isMutating.value = true
      val result =
        repository.updateTask(
          userId = currentUserId,
          taskId = task.id,
          title = cleanTitle,
          description = description,
          column = column,
          priority = priority,
          sortOrder = sortOrder,
          dueDateEpochDay = dueDateEpochDay,
          labels = labels,
        )
      _isMutating.value = false
      result
        .onSuccess {
          _focusedColumn.value = column
          _focusedTaskId.value = task.id
        }
        .onFailure {
          _messages.tryEmit(it.localizedMessage ?: "Couldn't update task")
        }
    }
  }

  fun deleteTask(task: KanbanTask) {
    viewModelScope.launch {
      _isMutating.value = true
      val result = repository.deleteTask(currentUserId, task.id)
      _isMutating.value = false
      result
        .onSuccess {
          if (_focusedTaskId.value == task.id) {
            _focusedTaskId.value = null
          }
          _messages.tryEmit("Deleted \"${task.title}\"")
        }
        .onFailure {
          _messages.tryEmit(it.localizedMessage ?: "Couldn't delete task")
        }
    }
  }

  fun loadStarterBoard() {
    val today = DateUtils.todayEpochDay()
    viewModelScope.launch {
      _isMutating.value = true
      val starterItems =
        listOf(
          StarterSeed(
            title = "Audit API latency & error budgets",
            description = "Review p95 endpoint response times before sprint kickoff.",
            column = KanbanColumn.BACKLOG,
            priority = TaskPriority.MEDIUM,
            sortOrder = 1000L,
            dueDateEpochDay = today + 4,
            labels = listOf("Backend", "Perf"),
          ),
          StarterSeed(
            title = "Finalize Q4 release checklist",
            description = "Verify release notes, Play Store screenshots, and rollout gates.",
            column = KanbanColumn.TODAY,
            priority = TaskPriority.URGENT,
            sortOrder = 1000L,
            dueDateEpochDay = today,
            labels = listOf("Release"),
          ),
          StarterSeed(
            title = "Review keyboard shortcut spec",
            description = "Confirm N for quick add, / for search, and Shift+Arrows to move cards.",
            column = KanbanColumn.TODAY,
            priority = TaskPriority.HIGH,
            sortOrder = 2000L,
            dueDateEpochDay = today + 1,
            labels = listOf("UX", "Keyboard"),
          ),
          StarterSeed(
            title = "Polish drag-and-drop column transitions",
            description = "Ensure spring physics and edge auto-scroll feel crisp on handhelds.",
            column = KanbanColumn.IN_PROGRESS,
            priority = TaskPriority.HIGH,
            sortOrder = 1000L,
            dueDateEpochDay = today,
            labels = listOf("Compose"),
          ),
          StarterSeed(
            title = "Provision cloud sync & security rules",
            description = "User-isolated Firestore task sync with Google Sign-In.",
            column = KanbanColumn.DONE,
            priority = TaskPriority.LOW,
            sortOrder = 1000L,
            dueDateEpochDay = today - 1,
            labels = listOf("Infra"),
          ),
        )

      for (seed in starterItems) {
        repository.createTask(
          userId = currentUserId,
          title = seed.title,
          description = seed.description,
          column = seed.column,
          priority = seed.priority,
          sortOrder = seed.sortOrder,
          dueDateEpochDay = seed.dueDateEpochDay,
          labels = seed.labels,
        )
      }
      _isMutating.value = false
    }
  }

  private fun findFocusedTask(state: BoardUiModel): KanbanTask? {
    val id = state.focusedTaskId ?: return null
    return state.columns.values.flatten().firstOrNull { it.id == id }
  }

  private fun computeSortOrder(
    targetListWithoutTask: List<KanbanTask>,
    targetIndex: Int?,
  ): Long {
    if (targetListWithoutTask.isEmpty()) return ORDER_STEP
    val idx =
      if (targetIndex == null || targetIndex >= targetListWithoutTask.size) {
        targetListWithoutTask.size
      } else {
        targetIndex.coerceAtLeast(0)
      }

    return when (idx) {
      0 -> {
        val firstOrder = targetListWithoutTask.first().sortOrder
        if (firstOrder > 2L) firstOrder / 2L else 0L
      }
      targetListWithoutTask.size -> {
        targetListWithoutTask.last().sortOrder + ORDER_STEP
      }
      else -> {
        val prev = targetListWithoutTask[idx - 1].sortOrder
        val next = targetListWithoutTask[idx].sortOrder
        if (next - prev > 1L) (prev + next) / 2L else next
      }
    }.coerceIn(0L, 1_000_000_000_000L)
  }

  private fun applyFilters(tasks: List<KanbanTask>, filterState: BoardFilterState): List<KanbanTask> {
    val query = filterState.searchQuery.trim().lowercase()
    val today = DateUtils.todayEpochDay()

    return tasks.filter { task ->
      val matchesQuery =
        query.isEmpty() ||
          task.title.lowercase().contains(query) ||
          task.description.lowercase().contains(query) ||
          task.taskPriority.label.lowercase().contains(query) ||
          task.labels.any { it.lowercase().contains(query) }

      val matchesPriority =
        filterState.priorityFilter == null || task.taskPriority == filterState.priorityFilter

      val matchesDue =
        when (filterState.dueFilter) {
          DueFilter.ALL -> true
          DueFilter.OVERDUE -> task.dueDateEpochDay in 0 until today
          DueFilter.TODAY -> task.dueDateEpochDay == today
          DueFilter.UPCOMING -> task.dueDateEpochDay > today
        }

      matchesQuery && matchesPriority && matchesDue
    }
  }

  private data class StarterSeed(
    val title: String,
    val description: String,
    val column: KanbanColumn,
    val priority: TaskPriority,
    val sortOrder: Long,
    val dueDateEpochDay: Long,
    val labels: List<String>,
  )

  private companion object {
    const val TAG = "KanbanBoardVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
    const val ORDER_STEP = 1000L
  }
}
