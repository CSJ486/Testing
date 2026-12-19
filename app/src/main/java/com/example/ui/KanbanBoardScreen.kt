package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.DateUtils
import com.example.data.KanbanColumn
import com.example.data.KanbanTask
import com.example.data.TaskPriority
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private class DragDropState {
  var draggedTask by mutableStateOf<KanbanTask?>(null)
  var pointerInRoot by mutableStateOf(Offset.Zero)
  var grabOffsetInCard by mutableStateOf(Offset.Zero)
  var draggedCardWidthPx by mutableStateOf(0f)
  var boardViewportRect by mutableStateOf<Rect?>(null)

  val columnBounds = mutableStateMapOf<KanbanColumn, Rect>()
  val cardBounds = mutableStateMapOf<String, Rect>()

  fun startDrag(task: KanbanTask, pointerRoot: Offset, cardRect: Rect?) {
    draggedTask = task
    pointerInRoot = pointerRoot
    grabOffsetInCard =
      if (cardRect != null) pointerRoot - cardRect.topLeft else Offset(40f, 30f)
    draggedCardWidthPx = cardRect?.width ?: 600f
  }

  fun updateDrag(delta: Offset) {
    pointerInRoot += delta
  }

  fun resolveTargetColumn(): KanbanColumn? {
    val pt = pointerInRoot
    val direct = columnBounds.entries.firstOrNull { it.value.contains(pt) }?.key
    if (direct != null) return direct
    // Fallback to horizontally closest column if pointer is slightly above/below column well
    return columnBounds.entries
      .minByOrNull { (_, rect) ->
        when {
          pt.x < rect.left -> rect.left - pt.x
          pt.x > rect.right -> pt.x - rect.right
          else -> 0f
        }
      }
      ?.key
  }

  fun resolveInsertIndex(columnTasks: List<KanbanTask>): Int {
    val draggedId = draggedTask?.id
    val remaining = columnTasks.filter { it.id != draggedId }
    val pointerY = pointerInRoot.y
    var insertAt = 0
    for (task in remaining) {
      val rect = cardBounds[task.id] ?: continue
      val midpointY = (rect.top + rect.bottom) / 2f
      if (pointerY > midpointY) {
        insertAt++
      }
    }
    return insertAt
  }

  fun stopDrag() {
    draggedTask = null
  }
}

private sealed interface EditorTarget {
  data class Create(val column: KanbanColumn) : EditorTarget

  data class Edit(val task: KanbanTask) : EditorTarget
}

@Composable
fun KanbanBoardScreen(
  viewModel: KanbanBoardViewModel,
  userEmail: String?,
  userDisplayName: String?,
  modifier: Modifier = Modifier,
) {
  val boardState by viewModel.boardState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val focusManager = LocalFocusManager.current
  val density = LocalDensity.current

  val searchFocusRequester = remember { FocusRequester() }
  val quickAddFocusRequester = remember { FocusRequester() }
  var isTextInputFocused by remember { mutableStateOf(false) }

  var editorTarget by remember { mutableStateOf<EditorTarget?>(null) }
  var showShortcutsDialog by remember { mutableStateOf(false) }
  var showAccountMenu by remember { mutableStateOf(false) }

  // Quick Add Bar state
  var quickTitle by remember { mutableStateOf("") }
  var quickPriority by remember { mutableStateOf(TaskPriority.MEDIUM) }
  var quickColumn by remember { mutableStateOf(KanbanColumn.TODAY) }
  var quickDueEpochDay by remember { mutableLongStateOf(-1L) }

  // Sync quickColumn default when focusedColumn changes and user hasn't typed yet
  LaunchedEffect(boardState.focusedColumn) {
    if (quickTitle.isBlank()) {
      quickColumn = boardState.focusedColumn
    }
  }

  LaunchedEffect(viewModel) {
    viewModel.messages.collect { message ->
      snackbarHostState.showSnackbar(message)
    }
  }

  BackHandler(enabled = boardState.filters.isActive || boardState.focusedTaskId != null) {
    if (boardState.filters.isActive) {
      viewModel.clearFilters()
    } else {
      viewModel.clearTaskFocus()
    }
  }

  val dragState = remember { DragDropState() }
  val horizontalScrollState = rememberScrollState()
  var rootOriginInWindow by remember { mutableStateOf(Offset.Zero) }

  // Horizontal edge auto-scroll when dragging a card on handheld screens
  LaunchedEffect(dragState.draggedTask) {
    while (dragState.draggedTask != null) {
      val viewport = dragState.boardViewportRect
      if (viewport != null && horizontalScrollState.maxValue > 0) {
        val edgeZonePx = with(density) { 56.dp.toPx() }
        val px = dragState.pointerInRoot.x
        when {
          px < viewport.left + edgeZonePx -> horizontalScrollState.scrollBy(-22f)
          px > viewport.right - edgeZonePx -> horizontalScrollState.scrollBy(22f)
        }
      }
      delay(16L)
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .onGloballyPositioned { coords -> rootOriginInWindow = coords.boundsInRoot().topLeft }
        .onPreviewKeyEvent { keyEvent ->
          if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

          if (keyEvent.key == Key.Escape) {
            if (isTextInputFocused) {
              focusManager.clearFocus()
              return@onPreviewKeyEvent true
            }
            if (boardState.filters.isActive) {
              viewModel.clearFilters()
              return@onPreviewKeyEvent true
            }
            if (boardState.focusedTaskId != null) {
              viewModel.clearTaskFocus()
              return@onPreviewKeyEvent true
            }
            return@onPreviewKeyEvent false
          }

          if (isTextInputFocused) return@onPreviewKeyEvent false

          when (keyEvent.key) {
            Key.N -> {
              quickColumn = boardState.focusedColumn
              quickAddFocusRequester.requestFocus()
              true
            }
            Key.Slash -> {
              if (keyEvent.isShiftPressed) {
                showShortcutsDialog = !showShortcutsDialog
              } else {
                searchFocusRequester.requestFocus()
              }
              true
            }
            Key.DirectionLeft,
            Key.H -> {
              if (keyEvent.isShiftPressed) viewModel.moveFocusedTaskByColumnOffset(-1)
              else viewModel.navigateFocus(NavDirection.LEFT)
              true
            }
            Key.DirectionRight,
            Key.L -> {
              if (keyEvent.isShiftPressed) viewModel.moveFocusedTaskByColumnOffset(+1)
              else viewModel.navigateFocus(NavDirection.RIGHT)
              true
            }
            Key.DirectionUp,
            Key.K -> {
              if (keyEvent.isShiftPressed) viewModel.moveFocusedTaskWithinColumn(-1)
              else viewModel.navigateFocus(NavDirection.UP)
              true
            }
            Key.DirectionDown,
            Key.J -> {
              if (keyEvent.isShiftPressed) viewModel.moveFocusedTaskWithinColumn(+1)
              else viewModel.navigateFocus(NavDirection.DOWN)
              true
            }
            Key.One,
            Key.Two,
            Key.Three,
            Key.Four -> {
              val col =
                when (keyEvent.key) {
                  Key.One -> KanbanColumn.BACKLOG
                  Key.Two -> KanbanColumn.TODAY
                  Key.Three -> KanbanColumn.IN_PROGRESS
                  else -> KanbanColumn.DONE
                }
              val focusedId = boardState.focusedTaskId
              val focusedTask =
                if (focusedId != null) {
                  boardState.columns.values.flatten().firstOrNull { it.id == focusedId }
                } else null
              if (focusedTask != null) {
                viewModel.moveTaskToColumn(focusedTask, col, null)
              } else {
                viewModel.focusColumn(col)
              }
              true
            }
            Key.Enter,
            Key.E -> {
              val focusedId = boardState.focusedTaskId
              val focusedTask =
                if (focusedId != null) {
                  boardState.columns.values.flatten().firstOrNull { it.id == focusedId }
                } else null
              if (focusedTask != null) {
                editorTarget = EditorTarget.Edit(focusedTask)
                true
              } else {
                false
              }
            }
            Key.Delete,
            Key.Backspace -> {
              val focusedId = boardState.focusedTaskId
              val focusedTask =
                if (focusedId != null) {
                  boardState.columns.values.flatten().firstOrNull { it.id == focusedId }
                } else null
              if (focusedTask != null) {
                viewModel.deleteTask(focusedTask)
                true
              } else {
                false
              }
            }
            else -> false
          }
        }
  ) {
    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      floatingActionButton = {
        FloatingActionButton(
          onClick = { editorTarget = EditorTarget.Create(boardState.focusedColumn) },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("fab_new_task"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = stringResource(R.string.new_task_title),
          )
        }
      },
    ) { innerPadding ->
      Column(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
      ) {
        BoardTopHeader(
          totalCount = boardState.totalTaskCount,
          filteredCount = boardState.filteredTaskCount,
          isFiltering = boardState.filters.isActive,
          userDisplayName = userDisplayName ?: userEmail ?: "Account",
          showAccountMenu = showAccountMenu,
          onToggleAccountMenu = { showAccountMenu = it },
          onShowShortcuts = { showShortcutsDialog = true },
          onSignOut = {
            showAccountMenu = false
            signOut(credentialManager, scope)
          },
        )

        if (boardState.isMutating) {
          LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(2.dp),
            color = MaterialTheme.colorScheme.primary,
          )
        }

        SearchAndFilterBar(
          filterState = boardState.filters,
          searchFocusRequester = searchFocusRequester,
          onSearchFocusChanged = { isTextInputFocused = it },
          onSearchQueryChange = viewModel::onSearchQueryChange,
          onPriorityFilterChange = viewModel::onPriorityFilterChange,
          onDueFilterChange = viewModel::onDueFilterChange,
          onClearFilters = viewModel::clearFilters,
        )

        QuickTaskCreationBar(
          title = quickTitle,
          onTitleChange = { if (it.length <= 160) quickTitle = it },
          selectedColumn = quickColumn,
          onCycleColumn = {
            val cols = KanbanColumn.entries
            quickColumn = cols[(cols.indexOf(quickColumn) + 1) % cols.size]
          },
          selectedPriority = quickPriority,
          onCyclePriority = {
            val prios = TaskPriority.entries
            quickPriority = prios[(prios.indexOf(quickPriority) + 1) % prios.size]
          },
          dueEpochDay = quickDueEpochDay,
          onCycleDueDate = {
            val today = DateUtils.todayEpochDay()
            quickDueEpochDay =
              when (quickDueEpochDay) {
                -1L -> today
                today -> today + 1
                else -> -1L
              }
          },
          focusRequester = quickAddFocusRequester,
          onFocusChanged = { isTextInputFocused = it },
          onSubmit = {
            if (quickTitle.trim().isNotEmpty()) {
              viewModel.createTask(
                title = quickTitle,
                column = quickColumn,
                priority = quickPriority,
                dueDateEpochDay = quickDueEpochDay,
              )
              quickTitle = ""
              quickDueEpochDay = -1L
            }
          },
        )

        when (val tasksState = boardState.tasksState) {
          is UiState.Loading -> {
            Box(
              modifier = Modifier.fillMaxSize().padding(32.dp),
              contentAlignment = Alignment.Center,
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                CircularProgressIndicator()
                Text(
                  text = stringResource(R.string.loading_board),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
          is UiState.Error -> {
            Box(
              modifier = Modifier.fillMaxSize().padding(24.dp),
              contentAlignment = Alignment.Center,
            ) {
              Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                modifier = Modifier.widthIn(max = 460.dp),
              ) {
                Column(
                  modifier = Modifier.padding(20.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp),
                  )
                  Text(
                    text = tasksState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                  )
                }
              }
            }
          }
          is UiState.Success -> {
            AnimatedVisibility(visible = boardState.totalTaskCount == 0) {
              EmptyBoardBanner(
                onLoadStarterBoard = viewModel::loadStarterBoard,
                onCreateFirst = { editorTarget = EditorTarget.Create(KanbanColumn.TODAY) },
              )
            }

            AnimatedVisibility(
              visible = boardState.totalTaskCount > 0 && boardState.filteredTaskCount == 0
            ) {
              NoSearchResultsBanner(onClearFilters = viewModel::clearFilters)
            }

            BoxWithConstraints(
              modifier =
                Modifier.weight(1f)
                  .fillMaxWidth()
                  .onGloballyPositioned { coords ->
                    dragState.boardViewportRect = coords.boundsInRoot()
                  }
            ) {
              val isWideBoard = maxWidth >= 760.dp
              val columnGap = 12.dp
              val sidePadding = 16.dp

              if (isWideBoard) {
                Row(
                  modifier =
                    Modifier.fillMaxSize()
                      .padding(horizontal = sidePadding, vertical = 10.dp),
                  horizontalArrangement = Arrangement.spacedBy(columnGap),
                ) {
                  KanbanColumn.entries.forEach { column ->
                    val tasks = boardState.columns[column].orEmpty()
                    KanbanColumnPane(
                      column = column,
                      tasks = tasks,
                      focusedTaskId = boardState.focusedTaskId,
                      isColumnFocused = boardState.focusedColumn == column,
                      dragState = dragState,
                      onFocusColumn = { viewModel.focusColumn(column) },
                      onAddToColumn = { editorTarget = EditorTarget.Create(column) },
                      onClickTask = { task ->
                        viewModel.focusTask(task)
                        editorTarget = EditorTarget.Edit(task)
                      },
                      onMoveTask = { task, targetCol, insertIdx ->
                        viewModel.moveTaskToColumn(task, targetCol, insertIdx)
                      },
                      modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                  }
                }
              } else {
                Column(modifier = Modifier.fillMaxSize()) {
                  CompactColumnTabs(
                    columns = boardState.columns,
                    focusedColumn = boardState.focusedColumn,
                    onSelectColumn = { col ->
                      viewModel.focusColumn(col)
                      val colIndex = KanbanColumn.entries.indexOf(col)
                      scope.launch {
                        val approxWidthPx = with(density) { 308.dp.toPx() }
                        horizontalScrollState.animateScrollTo((colIndex * approxWidthPx).roundToInt())
                      }
                    },
                  )
                  Row(
                    modifier =
                      Modifier.weight(1f)
                        .fillMaxWidth()
                        .horizontalScroll(horizontalScrollState)
                        .padding(horizontal = sidePadding, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(columnGap),
                  ) {
                    KanbanColumn.entries.forEach { column ->
                      val tasks = boardState.columns[column].orEmpty()
                      KanbanColumnPane(
                        column = column,
                        tasks = tasks,
                        focusedTaskId = boardState.focusedTaskId,
                        isColumnFocused = boardState.focusedColumn == column,
                        dragState = dragState,
                        onFocusColumn = { viewModel.focusColumn(column) },
                        onAddToColumn = { editorTarget = EditorTarget.Create(column) },
                        onClickTask = { task ->
                          viewModel.focusTask(task)
                          editorTarget = EditorTarget.Edit(task)
                        },
                        onMoveTask = { task, targetCol, insertIdx ->
                          viewModel.moveTaskToColumn(task, targetCol, insertIdx)
                        },
                        modifier = Modifier.width(296.dp).fillMaxHeight(),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    // Floating Drag-and-Drop Card Overlay
    val activeDragTask = dragState.draggedTask
    if (activeDragTask != null) {
      val topLeft = dragState.pointerInRoot - dragState.grabOffsetInCard - rootOriginInWindow
      val cardWidthDp = with(density) { dragState.draggedCardWidthPx.toDp() }.coerceIn(220.dp, 360.dp)
      Box(
        modifier =
          Modifier.offset { IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt()) }
            .width(cardWidthDp)
            .graphicsLayer {
              scaleX = 1.03f
              scaleY = 1.03f
              rotationZ = 1.6f
              alpha = 0.96f
            }
      ) {
        TaskCardContent(
          task = activeDragTask,
          isFocused = true,
          isDraggingSource = false,
          isFloatingDrag = true,
          onClick = {},
          onMoveLeft = null,
          onMoveRight = null,
        )
      }
    }
  }

  editorTarget?.let { target ->
    val existing = (target as? EditorTarget.Edit)?.task
    val initialCol =
      when (target) {
        is EditorTarget.Create -> target.column
        is EditorTarget.Edit -> target.task.kanbanColumn
      }
    TaskEditorDialog(
      existingTask = existing,
      initialColumn = initialCol,
      onDismiss = { editorTarget = null },
      onSave = { title, description, col, priority, dueDay, labels ->
        if (existing == null) {
          viewModel.createTask(
            title = title,
            description = description,
            column = col,
            priority = priority,
            dueDateEpochDay = dueDay,
            labels = labels,
          )
        } else {
          viewModel.updateTask(
            task = existing,
            title = title,
            description = description,
            column = col,
            priority = priority,
            dueDateEpochDay = dueDay,
            labels = labels,
          )
        }
        editorTarget = null
      },
      onDelete =
        if (existing != null) {
          {
            viewModel.deleteTask(existing)
            editorTarget = null
          }
        } else null,
    )
  }

  if (showShortcutsDialog) {
    KeyboardShortcutsDialog(onDismiss = { showShortcutsDialog = false })
  }
}

@Composable
private fun BoardTopHeader(
  totalCount: Int,
  filteredCount: Int,
  isFiltering: Boolean,
  userDisplayName: String,
  showAccountMenu: Boolean,
  onToggleAccountMenu: (Boolean) -> Unit,
  onShowShortcuts: () -> Unit,
  onSignOut: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(34.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Text(
            text = "FB",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.Bold,
          )
        }
      }
      Spacer(modifier = Modifier.width(10.dp))
      Column {
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.titleLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text =
            if (isFiltering) "$filteredCount of $totalCount tasks shown"
            else "$totalCount tasks across 4 columns",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(
        onClick = onShowShortcuts,
        modifier = Modifier.testTag("shortcuts_help_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Keyboard,
          contentDescription = stringResource(R.string.keyboard_shortcuts_title),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Box {
        val initial = userDisplayName.firstOrNull()?.uppercaseChar()?.toString() ?: "U"
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary,
          modifier =
            Modifier.size(36.dp)
              .clip(CircleShape)
              .clickable { onToggleAccountMenu(true) }
              .testTag("account_menu_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = initial,
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onPrimary,
            )
          }
        }

        DropdownMenu(
          expanded = showAccountMenu,
          onDismissRequest = { onToggleAccountMenu(false) },
        ) {
          DropdownMenuItem(
            text = {
              Column {
                Text(userDisplayName, style = MaterialTheme.typography.titleSmall)
                Text(
                  "Signed in via Google",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            },
            onClick = {},
            enabled = false,
          )
          HorizontalDivider()
          DropdownMenuItem(
            text = { Text(stringResource(R.string.sign_out_action)) },
            leadingIcon = {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Logout,
                contentDescription = null,
              )
            },
            onClick = onSignOut,
          )
        }
      }
    }
  }
}

@Composable
private fun SearchAndFilterBar(
  filterState: BoardFilterState,
  searchFocusRequester: FocusRequester,
  onSearchFocusChanged: (Boolean) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onPriorityFilterChange: (TaskPriority?) -> Unit,
  onDueFilterChange: (DueFilter) -> Unit,
  onClearFilters: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    OutlinedTextField(
      value = filterState.searchQuery,
      onValueChange = onSearchQueryChange,
      placeholder = {
        Text(
          text = stringResource(R.string.search_placeholder),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      },
      leadingIcon = {
        Icon(
          imageVector = Icons.Rounded.Search,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      },
      trailingIcon = {
        if (filterState.searchQuery.isNotEmpty()) {
          IconButton(
            onClick = { onSearchQueryChange("") },
            modifier = Modifier.testTag("clear_search_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.clear_search),
            )
          }
        } else {
          KeycapBadge(text = "/", modifier = Modifier.padding(end = 10.dp))
        }
      },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
          unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
      modifier =
        Modifier.fillMaxWidth()
          .focusRequester(searchFocusRequester)
          .onFocusChanged { onSearchFocusChanged(it.isFocused) }
          .testTag("instant_search_input"),
    )

    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      item {
        Icon(
          imageVector = Icons.Rounded.Tune,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp).padding(end = 2.dp),
        )
      }
      items(TaskPriority.entries) { priority ->
        val accent = priorityAccentColor(priority)
        val selected = filterState.priorityFilter == priority
        FilterChip(
          selected = selected,
          onClick = { onPriorityFilterChange(priority) },
          leadingIcon = {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(accent))
          },
          label = { Text(priority.label) },
        )
      }
      item {
        FilterChip(
          selected = filterState.dueFilter == DueFilter.OVERDUE,
          onClick = { onDueFilterChange(DueFilter.OVERDUE) },
          label = { Text("Overdue") },
        )
      }
      item {
        FilterChip(
          selected = filterState.dueFilter == DueFilter.TODAY,
          onClick = { onDueFilterChange(DueFilter.TODAY) },
          label = { Text("Due Today") },
        )
      }
      if (filterState.isActive) {
        item {
          TextButton(onClick = onClearFilters) { Text("Reset") }
        }
      }
    }
  }
}

@Composable
private fun QuickTaskCreationBar(
  title: String,
  onTitleChange: (String) -> Unit,
  selectedColumn: KanbanColumn,
  onCycleColumn: () -> Unit,
  selectedPriority: TaskPriority,
  onCyclePriority: () -> Unit,
  dueEpochDay: Long,
  onCycleDueDate: () -> Unit,
  focusRequester: FocusRequester,
  onFocusChanged: (Boolean) -> Unit,
  onSubmit: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)),
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = title,
          onValueChange = onTitleChange,
          placeholder = {
            Text(
              text = stringResource(R.string.quick_add_placeholder),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { onSubmit() }),
          shape = RoundedCornerShape(10.dp),
          modifier =
            Modifier.weight(1f)
              .focusRequester(focusRequester)
              .onFocusChanged { onFocusChanged(it.isFocused) }
              .testTag("quick_add_input"),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Button(
          onClick = onSubmit,
          enabled = title.trim().isNotEmpty(),
          shape = RoundedCornerShape(10.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
          modifier = Modifier.testTag("quick_add_submit_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("Add")
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val colColor = columnAccentColor(selectedColumn)
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = colColor.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, colColor.copy(alpha = 0.35f)),
          modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onCycleColumn),
        ) {
          Text(
            text = "Column: ${selectedColumn.title}",
            style = MaterialTheme.typography.labelMedium,
            color = colColor,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
          )
        }

        val prioColor = priorityAccentColor(selectedPriority)
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = priorityContainerColor(selectedPriority),
          border = BorderStroke(1.dp, prioColor.copy(alpha = 0.35f)),
          modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onCyclePriority),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Flag,
              contentDescription = null,
              tint = prioColor,
              modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = selectedPriority.label,
              style = MaterialTheme.typography.labelMedium,
              color = prioColor,
            )
          }
        }

        val dueLabel = DateUtils.formatDueDate(dueEpochDay)?.label ?: "No due date"
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onCycleDueDate),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Event,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = dueLabel,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CompactColumnTabs(
  columns: Map<KanbanColumn, List<KanbanTask>>,
  focusedColumn: KanbanColumn,
  onSelectColumn: (KanbanColumn) -> Unit,
) {
  LazyRow(
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    items(KanbanColumn.entries) { column ->
      val selected = focusedColumn == column
      val accent = columnAccentColor(column)
      val count = columns[column]?.size ?: 0
      Surface(
        shape = RoundedCornerShape(10.dp),
        color =
          if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
        border =
          BorderStroke(
            width = 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
          ),
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onSelectColumn(column) },
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(accent))
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = column.title,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun KanbanColumnPane(
  column: KanbanColumn,
  tasks: List<KanbanTask>,
  focusedTaskId: String?,
  isColumnFocused: Boolean,
  dragState: DragDropState,
  onFocusColumn: () -> Unit,
  onAddToColumn: () -> Unit,
  onClickTask: (KanbanTask) -> Unit,
  onMoveTask: (KanbanTask, KanbanColumn, Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val accent = columnAccentColor(column)
  val isDropTarget =
    dragState.draggedTask != null && dragState.resolveTargetColumn() == column
  val insertIndex =
    if (isDropTarget) dragState.resolveInsertIndex(tasks) else -1

  val containerColor by
    animateColorAsState(
      targetValue =
        when {
          isDropTarget -> accent.copy(alpha = 0.12f)
          else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
      label = "columnBg",
    )

  val borderColor by
    animateColorAsState(
      targetValue =
        when {
          isDropTarget -> accent
          isColumnFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
          else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
        },
      label = "columnBorder",
    )

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = containerColor,
    border = BorderStroke(if (isDropTarget) 2.dp else 1.dp, borderColor),
    modifier =
      modifier
        .onGloballyPositioned { coords -> dragState.columnBounds[column] = coords.boundsInRoot() }
        .clickable(onClick = onFocusColumn)
        .testTag("kanban_column_${column.name}"),
  ) {
    Column(modifier = Modifier.fillMaxSize().padding(10.dp)) {
      // Column Header
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(accent))
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = column.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
          ) {
            Text(
              text = tasks.size.toString(),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          KeycapBadge(text = column.shortcutNumber)
          IconButton(
            onClick = onAddToColumn,
            modifier = Modifier.testTag("add_to_column_${column.name}"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = "Add task to ${column.title}",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(6.dp))

      val visibleTasks = tasks.filter { it.id != dragState.draggedTask?.id }

      LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 12.dp),
      ) {
        if (visibleTasks.isEmpty() && !isDropTarget) {
          item(key = "empty_${column.name}") {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.45f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth().clickable(onClick = onAddToColumn),
            ) {
              Text(
                text = "Drop a card here or tap +",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        }

        itemsIndexed(
          items = visibleTasks,
          key = { _, task -> task.id },
        ) { index, task ->
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (isDropTarget && insertIndex == index) {
              DropInsertionLine(accent = accent)
            }

            val colIdx = KanbanColumn.entries.indexOf(column)
            val leftCol = KanbanColumn.entries.getOrNull(colIdx - 1)
            val rightCol = KanbanColumn.entries.getOrNull(colIdx + 1)

            val finishDrag = {
              val active = dragState.draggedTask
              if (active != null) {
                val targetCol = dragState.resolveTargetColumn() ?: active.kanbanColumn
                val targetTasks =
                  if (targetCol == column) tasks else emptyList()
                val resolvedIdx =
                  if (targetCol == column) dragState.resolveInsertIndex(targetTasks)
                  else dragState.resolveInsertIndex(emptyList())
                onMoveTask(active, targetCol, resolvedIdx)
              }
              dragState.stopDrag()
            }

            val handleDragModifier =
              Modifier.pointerInput(task.id) {
                detectDragGestures(
                  onDragStart = { offset ->
                    val rect = dragState.cardBounds[task.id]
                    val startRoot =
                      if (rect != null) Offset(rect.right - 24f, rect.top + offset.y)
                      else Offset.Zero
                    dragState.startDrag(task, startRoot, rect)
                  },
                  onDrag = { change, dragAmount ->
                    change.consume()
                    dragState.updateDrag(dragAmount)
                  },
                  onDragEnd = { finishDrag() },
                  onDragCancel = { dragState.stopDrag() },
                )
              }

            val cardLongPressModifier =
              Modifier.onGloballyPositioned { coords ->
                dragState.cardBounds[task.id] = coords.boundsInRoot()
              }.pointerInput(task.id) {
                detectDragGesturesAfterLongPress(
                  onDragStart = { localOffset ->
                    val rect = dragState.cardBounds[task.id]
                    val rootPt = (rect?.topLeft ?: Offset.Zero) + localOffset
                    dragState.startDrag(task, rootPt, rect)
                  },
                  onDrag = { change, dragAmount ->
                    change.consume()
                    dragState.updateDrag(dragAmount)
                  },
                  onDragEnd = { finishDrag() },
                  onDragCancel = { dragState.stopDrag() },
                )
              }

            TaskCardContent(
              task = task,
              isFocused = focusedTaskId == task.id,
              isDraggingSource = dragState.draggedTask?.id == task.id,
              isFloatingDrag = false,
              onClick = { onClickTask(task) },
              onMoveLeft =
                if (leftCol != null) {
                  { onMoveTask(task, leftCol, 0) }
                } else null,
              onMoveRight =
                if (rightCol != null) {
                  { onMoveTask(task, rightCol, 0) }
                } else null,
              dragHandleModifier = handleDragModifier,
              modifier = cardLongPressModifier,
            )
          }
        }

        if (isDropTarget && insertIndex >= visibleTasks.size) {
          item(key = "drop_tail_${column.name}") {
            DropInsertionLine(accent = accent)
          }
        }
      }
    }
  }
}

@Composable
private fun DropInsertionLine(accent: androidx.compose.ui.graphics.Color) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(accent))
    Box(modifier = Modifier.weight(1f).height(3.dp).background(accent, RoundedCornerShape(2.dp)))
  }
}

@Composable
private fun EmptyBoardBanner(
  onLoadStarterBoard: () -> Unit,
  onCreateFirst: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_kanban_hero),
        contentDescription = null,
        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "Your Kanban board is ready",
          style = MaterialTheme.typography.titleMedium,
        )
        Text(
          text = "Type above to add your first task, or load a sample sprint to explore.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(top = 4.dp),
        ) {
          OutlinedButton(
            onClick = onLoadStarterBoard,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("load_starter_board_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Sample Tasks")
          }
          Button(onClick = onCreateFirst, shape = RoundedCornerShape(10.dp)) {
            Text("New Task")
          }
        }
      }
    }
  }
}

@Composable
private fun NoSearchResultsBanner(onClearFilters: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "No tasks match your current search or filters.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.weight(1f),
      )
      TextButton(onClick = onClearFilters) { Text("Clear Filters") }
    }
  }
}
