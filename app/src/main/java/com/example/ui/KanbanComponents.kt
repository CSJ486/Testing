package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.DateUtils
import com.example.data.DueDateDisplay
import com.example.data.DueUrgency
import com.example.data.KanbanColumn
import com.example.data.KanbanTask
import com.example.data.TaskPriority
import com.example.ui.theme.ColumnBacklogAccent
import com.example.ui.theme.ColumnDoneAccent
import com.example.ui.theme.ColumnInProgressAccent
import com.example.ui.theme.ColumnTodayAccent
import com.example.ui.theme.PriorityHighColor
import com.example.ui.theme.PriorityHighContainerDark
import com.example.ui.theme.PriorityHighContainerLight
import com.example.ui.theme.PriorityLowColor
import com.example.ui.theme.PriorityLowContainerDark
import com.example.ui.theme.PriorityLowContainerLight
import com.example.ui.theme.PriorityMediumColor
import com.example.ui.theme.PriorityMediumContainerDark
import com.example.ui.theme.PriorityMediumContainerLight
import com.example.ui.theme.PriorityUrgentColor
import com.example.ui.theme.PriorityUrgentContainerDark
import com.example.ui.theme.PriorityUrgentContainerLight

@Composable
fun priorityAccentColor(priority: TaskPriority): Color {
  return when (priority) {
    TaskPriority.URGENT -> PriorityUrgentColor
    TaskPriority.HIGH -> PriorityHighColor
    TaskPriority.MEDIUM -> PriorityMediumColor
    TaskPriority.LOW -> PriorityLowColor
  }
}

@Composable
fun priorityContainerColor(priority: TaskPriority): Color {
  val dark = isSystemInDarkTheme()
  return when (priority) {
    TaskPriority.URGENT -> if (dark) PriorityUrgentContainerDark else PriorityUrgentContainerLight
    TaskPriority.HIGH -> if (dark) PriorityHighContainerDark else PriorityHighContainerLight
    TaskPriority.MEDIUM -> if (dark) PriorityMediumContainerDark else PriorityMediumContainerLight
    TaskPriority.LOW -> if (dark) PriorityLowContainerDark else PriorityLowContainerLight
  }
}

fun columnAccentColor(column: KanbanColumn): Color {
  return when (column) {
    KanbanColumn.BACKLOG -> ColumnBacklogAccent
    KanbanColumn.TODAY -> ColumnTodayAccent
    KanbanColumn.IN_PROGRESS -> ColumnInProgressAccent
    KanbanColumn.DONE -> ColumnDoneAccent
  }
}

@Composable
fun PriorityBadge(priority: TaskPriority, modifier: Modifier = Modifier) {
  val accent = priorityAccentColor(priority)
  val container = priorityContainerColor(priority)
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = container,
    border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
      Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(accent))
      Spacer(modifier = Modifier.width(5.dp))
      Text(
        text = priority.label,
        style = MaterialTheme.typography.labelMedium,
        color = accent,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
fun DueDateChip(due: DueDateDisplay, isDone: Boolean, modifier: Modifier = Modifier) {
  val dark = isSystemInDarkTheme()
  val (fg, bg) =
    when {
      isDone ->
        MaterialTheme.colorScheme.onSurfaceVariant to
          MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
      due.urgency == DueUrgency.OVERDUE ->
        PriorityUrgentColor to
          if (dark) PriorityUrgentContainerDark else PriorityUrgentContainerLight
      due.urgency == DueUrgency.TODAY ->
        PriorityHighColor to if (dark) PriorityHighContainerDark else PriorityHighContainerLight
      due.urgency == DueUrgency.SOON ->
        PriorityMediumColor to
          if (dark) PriorityMediumContainerDark else PriorityMediumContainerLight
      else ->
        MaterialTheme.colorScheme.onSurfaceVariant to
          MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
    }

  Surface(
    shape = RoundedCornerShape(8.dp),
    color = bg,
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Event,
        contentDescription = null,
        tint = fg,
        modifier = Modifier.size(12.dp),
      )
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = due.label,
        style = MaterialTheme.typography.labelMedium,
        color = fg,
      )
    }
  }
}

@Composable
fun KeycapBadge(text: String, modifier: Modifier = Modifier) {
  Surface(
    shape = RoundedCornerShape(6.dp),
    color = MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskCardContent(
  task: KanbanTask,
  isFocused: Boolean,
  isDraggingSource: Boolean,
  isFloatingDrag: Boolean,
  onClick: () -> Unit,
  onMoveLeft: (() -> Unit)?,
  onMoveRight: (() -> Unit)?,
  dragHandleModifier: Modifier = Modifier,
  modifier: Modifier = Modifier,
) {
  val priority = task.taskPriority
  val accent = priorityAccentColor(priority)
  val isDone = task.kanbanColumn == KanbanColumn.DONE

  val borderStroke =
    when {
      isFloatingDrag -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
      isFocused -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
      else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.75f))
    }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color =
      if (isDraggingSource) MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.35f)
      else MaterialTheme.colorScheme.surfaceContainer,
    border = borderStroke,
    tonalElevation = if (isFloatingDrag) 8.dp else if (isFocused) 3.dp else 1.dp,
    shadowElevation = if (isFloatingDrag) 14.dp else 0.dp,
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick)
        .testTag("task_card_${task.id}"),
  ) {
    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
      // Left priority color bar
      Box(
        modifier =
          Modifier.width(5.dp)
            .fillMaxHeight()
            .background(if (isDraggingSource) accent.copy(alpha = 0.35f) else accent)
      )

      Column(
        modifier = Modifier.weight(1f).padding(start = 12.dp, end = 10.dp, top = 11.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          PriorityBadge(priority = priority)

          Row(verticalAlignment = Alignment.CenterVertically) {
            if (isFocused && !isFloatingDrag) {
              KeycapBadge(text = "↵ Edit", modifier = Modifier.padding(end = 4.dp))
            }
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                dragHandleModifier
                  .minimumInteractiveComponentSize()
                  .size(28.dp)
                  .clip(RoundedCornerShape(8.dp)),
            ) {
              Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = stringResource(R.string.drag_task_handle),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        Text(
          text = task.title,
          style = MaterialTheme.typography.titleMedium,
          color =
            if (isDone) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onSurface,
          textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )

        if (task.description.isNotBlank()) {
          Text(
            text = task.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }

        val dueDisplay = task.dueDateDisplay
        if (dueDisplay != null || task.labels.isNotEmpty() || isFocused) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            if (dueDisplay != null) {
              DueDateChip(due = dueDisplay, isDone = isDone)
            }
            task.labels.forEach { label ->
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
              ) {
                Text(
                  text = "#$label",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                )
              }
            }
          }
        }

        if (!isFloatingDrag && !isDraggingSource && (onMoveLeft != null || onMoveRight != null)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (onMoveLeft != null) {
              IconButton(
                onClick = onMoveLeft,
                modifier = Modifier.testTag("move_left_${task.id}"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                  contentDescription = stringResource(R.string.move_column_left),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
            if (onMoveRight != null) {
              IconButton(
                onClick = onMoveRight,
                modifier = Modifier.testTag("move_right_${task.id}"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                  contentDescription = stringResource(R.string.move_column_right),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(16.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorDialog(
  existingTask: KanbanTask?,
  initialColumn: KanbanColumn,
  onDismiss: () -> Unit,
  onSave: (
    title: String,
    description: String,
    column: KanbanColumn,
    priority: TaskPriority,
    dueDateEpochDay: Long,
    labels: List<String>,
  ) -> Unit,
  onDelete: (() -> Unit)? = null,
) {
  var title by remember(existingTask) { mutableStateOf(existingTask?.title ?: "") }
  var description by remember(existingTask) { mutableStateOf(existingTask?.description ?: "") }
  var selectedColumn by remember(existingTask, initialColumn) {
    mutableStateOf(existingTask?.kanbanColumn ?: initialColumn)
  }
  var selectedPriority by remember(existingTask) {
    mutableStateOf(existingTask?.taskPriority ?: TaskPriority.MEDIUM)
  }
  var dueDateEpochDay by remember(existingTask) {
    mutableLongStateOf(existingTask?.dueDateEpochDay ?: -1L)
  }
  var labelsInput by remember(existingTask) {
    mutableStateOf(existingTask?.labels?.joinToString(", ") ?: "")
  }
  var showDatePicker by remember { mutableStateOf(false) }

  val titleFocusRequester = remember { FocusRequester() }
  LaunchedEffect(Unit) { titleFocusRequester.requestFocus() }

  val submitAction = {
    if (title.trim().isNotEmpty()) {
      val parsedLabels =
        labelsInput
          .split(",")
          .map { it.trim().take(24) }
          .filter { it.isNotEmpty() }
          .distinct()
          .take(5)
      onSave(title, description, selectedColumn, selectedPriority, dueDateEpochDay, parsedLabels)
    }
  }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      tonalElevation = 6.dp,
      modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.Edit,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text =
                if (existingTask == null) stringResource(R.string.new_task_title)
                else stringResource(R.string.edit_task_title),
              style = MaterialTheme.typography.titleLarge,
            )
          }
          IconButton(onClick = onDismiss) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.close_dialog),
            )
          }
        }

        OutlinedTextField(
          value = title,
          onValueChange = { if (it.length <= 160) title = it },
          label = { Text(stringResource(R.string.task_title_label)) },
          placeholder = { Text(stringResource(R.string.task_title_placeholder)) },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
          keyboardActions = KeyboardActions(onDone = { submitAction() }),
          modifier =
            Modifier.fillMaxWidth().focusRequester(titleFocusRequester).testTag("task_title_input"),
        )

        OutlinedTextField(
          value = description,
          onValueChange = { if (it.length <= 1000) description = it },
          label = { Text(stringResource(R.string.task_notes_label)) },
          placeholder = { Text(stringResource(R.string.task_notes_placeholder)) },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth().testTag("task_description_input"),
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = stringResource(R.string.column_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            KanbanColumn.entries.forEach { col ->
              val selected = selectedColumn == col
              FilterChip(
                selected = selected,
                onClick = { selectedColumn = col },
                label = { Text("${col.shortcutNumber} · ${col.title}") },
              )
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = stringResource(R.string.priority_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            TaskPriority.entries.forEach { priority ->
              val accent = priorityAccentColor(priority)
              FilterChip(
                selected = selectedPriority == priority,
                onClick = { selectedPriority = priority },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                  )
                },
                label = { Text(priority.label) },
              )
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          val today = DateUtils.todayEpochDay()
          val currentDisplay = DateUtils.formatDueDate(dueDateEpochDay)
          Text(
            text =
              if (currentDisplay != null) "Due Date · ${currentDisplay.label}"
              else stringResource(R.string.due_date_none),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            FilterChip(
              selected = dueDateEpochDay == today,
              onClick = { dueDateEpochDay = today },
              label = { Text("Today") },
            )
            FilterChip(
              selected = dueDateEpochDay == today + 1,
              onClick = { dueDateEpochDay = today + 1 },
              label = { Text("Tomorrow") },
            )
            FilterChip(
              selected = dueDateEpochDay == today + 7,
              onClick = { dueDateEpochDay = today + 7 },
              label = { Text("+7 Days") },
            )
            OutlinedButton(
              onClick = { showDatePicker = true },
              shape = RoundedCornerShape(10.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text("Pick Date")
            }
            if (dueDateEpochDay >= 0L) {
              TextButton(onClick = { dueDateEpochDay = -1L }) { Text("Clear") }
            }
          }
        }

        OutlinedTextField(
          value = labelsInput,
          onValueChange = { labelsInput = it },
          label = { Text(stringResource(R.string.labels_label)) },
          placeholder = { Text(stringResource(R.string.labels_placeholder)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("task_labels_input"),
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (existingTask != null && onDelete != null) {
            TextButton(
              onClick = onDelete,
              colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
              modifier = Modifier.testTag("delete_task_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(stringResource(R.string.delete_action))
            }
          } else {
            Spacer(modifier = Modifier.width(1.dp))
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel_action)) }
            Button(
              onClick = submitAction,
              enabled = title.trim().isNotEmpty(),
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.testTag("save_task_button"),
            ) {
              Text(
                if (existingTask == null) stringResource(R.string.create_task_action)
                else stringResource(R.string.save_task_action)
              )
            }
          }
        }
      }
    }
  }

  if (showDatePicker) {
    val initialMillis =
      if (dueDateEpochDay >= 0L) DateUtils.epochDayToUtcMillis(dueDateEpochDay)
      else DateUtils.epochDayToUtcMillis(DateUtils.todayEpochDay())
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            datePickerState.selectedDateMillis?.let { millis ->
              dueDateEpochDay = DateUtils.utcMillisToEpochDay(millis)
            }
            showDatePicker = false
          }
        ) {
          Text("OK")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
      },
    ) {
      DatePicker(state = datePickerState)
    }
  }
}

@Composable
fun KeyboardShortcutsDialog(onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Rounded.Keyboard,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = stringResource(R.string.keyboard_shortcuts_title),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        ShortcutRow("N", "Focus quick task creator")
        ShortcutRow("/", "Focus instant search")
        ShortcutRow("Esc", "Clear search or close dialog")
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        ShortcutRow("← → / H L", "Switch focus across columns")
        ShortcutRow("↑ ↓ / J K", "Move focus up/down cards")
        ShortcutRow("↵ / E", "Edit focused task")
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        ShortcutRow("⇧ + ← →", "Move focused task to left/right column")
        ShortcutRow("⇧ + ↑ ↓", "Reorder focused task within column")
        ShortcutRow("1 2 3 4", "Move focused task to Backlog/Today/In Progress/Done")
        ShortcutRow("Del / ⌫", "Delete focused task")
        ShortcutRow("?", "Toggle this shortcuts guide")
      }
    },
    confirmButton = {
      Button(onClick = onDismiss, shape = RoundedCornerShape(10.dp)) { Text("Got it") }
    },
  )
}

@Composable
private fun ShortcutRow(keys: String, description: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = description,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f).padding(end = 12.dp),
    )
    KeycapBadge(text = keys)
  }
}
