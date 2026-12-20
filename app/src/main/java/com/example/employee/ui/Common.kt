package com.example.employee.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.employee.data.ApiException
import com.example.employee.data.LeaveStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

// ---------- Theme ----------

private val Brand = Color(0xFF6A2BD9)

private val AppColors = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEFE7FC),
    onPrimaryContainer = Color(0xFF2A0B63),
    secondaryContainer = Color(0xFFEFE7FC),
    onSecondaryContainer = Color(0xFF2A0B63),
    background = Color(0xFFF7F7FA),
    surface = Color(0xFFF7F7FA),
    surfaceContainer = Color.White,
    surfaceContainerLow = Color.White,
    error = Color(0xFFB42318),
)

@Composable
fun EmployeeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AppColors, content = content)
}

// ---------- Loading state ----------

sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ok<T>(val data: T) : Load<T>
    data class Failed(val message: String) : Load<Nothing>
}

fun Throwable.userMessage(): String =
    (this as? ApiException)?.message ?: "Unexpected response from the server."

/** Runs an API call and turns the result or error into a [Load]. */
suspend fun <T> load(block: suspend () -> T): Load<T> = try {
    Load.Ok(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Load.Failed(e.userMessage())
}

/** Runs an action; returns null on success or the message to show. */
suspend fun attempt(block: suspend () -> Unit): String? = try {
    block(); null
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    e.userMessage()
}

// ---------- Formatting (backend times are UTC; show them in the phone's time zone) ----------

private val timeFormat = DateTimeFormatter.ofPattern("hh:mm a", Locale.getDefault())
private val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())

fun Instant.toLocalTimeText(): String = atZone(ZoneId.systemDefault()).format(timeFormat)

fun LocalDate.pretty(): String = format(dayMonthYear)

fun dateRangeText(start: LocalDate, end: LocalDate): String = when {
    start == end -> start.pretty()
    start.year == end.year -> "${start.format(dayMonth)} – ${end.pretty()}"
    else -> "${start.pretty()} – ${end.pretty()}"
}

/** 9.0 -> "9", 0.5 -> "0.5" */
fun Double.trimmed(): String =
    if (this % 1.0 == 0.0) toLong().toString() else String.format(Locale.getDefault(), "%.1f", this)

fun daysText(days: Double): String = "${days.trimmed()} ${if (days == 1.0) "day" else "days"}"

// ---------- Small shared UI ----------

@Composable
fun StatusBadge(status: LeaveStatus?) {
    val (bg, fg) = when (status) {
        LeaveStatus.PENDING -> Color(0xFFFFF4E0) to Color(0xFF9A6700)
        LeaveStatus.APPROVED -> Color(0xFFE6F4EA) to Color(0xFF1E7E34)
        LeaveStatus.REJECTED -> Color(0xFFFDE8E8) to Color(0xFFB42318)
        LeaveStatus.CANCELLED, null -> Color(0xFFEEEEF0) to Color(0xFF555555)
    }
    Pill(text = status?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "Unknown", bg = bg, fg = fg)
}

@Composable
fun Pill(text: String, bg: Color, fg: Color) {
    Text(
        text = text,
        color = fg,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .background(bg, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Full-height centered loading spinner or error with Retry, for use as a LazyColumn item. */
@Composable
fun LazyItemScope.FullScreenState(state: Load<*>, onRetry: () -> Unit) {
    Box(Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
        when (state) {
            is Load.Failed -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(32.dp),
            ) {
                Text(state.message, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = onRetry) { Text("Retry") }
            }
            else -> CircularProgressIndicator()
        }
    }
}

@Composable
fun EmptyMessage(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
