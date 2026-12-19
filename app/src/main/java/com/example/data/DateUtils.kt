package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object DateUtils {
  fun todayEpochDay(): Long {
    val localCal = Calendar.getInstance()
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    utcCal.clear()
    utcCal.set(
      localCal.get(Calendar.YEAR),
      localCal.get(Calendar.MONTH),
      localCal.get(Calendar.DAY_OF_MONTH),
      0,
      0,
      0,
    )
    return TimeUnit.MILLISECONDS.toDays(utcCal.timeInMillis)
  }

  fun epochDayToUtcMillis(epochDay: Long): Long {
    return TimeUnit.DAYS.toMillis(epochDay)
  }

  fun utcMillisToEpochDay(utcMillis: Long): Long {
    return TimeUnit.MILLISECONDS.toDays(utcMillis)
  }

  fun formatDueDate(epochDay: Long): DueDateDisplay? {
    if (epochDay < 0L) return null
    val today = todayEpochDay()
    val diff = epochDay - today
    val date = Date(epochDayToUtcMillis(epochDay))
    val formatter = SimpleDateFormat("MMM d", Locale.getDefault()).apply {
      timeZone = TimeZone.getTimeZone("UTC")
    }
    val formatted = formatter.format(date)
    return when {
      diff < 0L -> DueDateDisplay("Overdue · $formatted", DueUrgency.OVERDUE)
      diff == 0L -> DueDateDisplay("Today", DueUrgency.TODAY)
      diff == 1L -> DueDateDisplay("Tomorrow", DueUrgency.SOON)
      diff <= 3L -> DueDateDisplay(formatted, DueUrgency.SOON)
      else -> DueDateDisplay(formatted, DueUrgency.NORMAL)
    }
  }
}

enum class DueUrgency {
  OVERDUE,
  TODAY,
  SOON,
  NORMAL,
}

data class DueDateDisplay(
  val label: String,
  val urgency: DueUrgency,
)
