package com.example.employee.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.employee.data.Api
import com.example.employee.data.AttendanceRecord
import com.example.employee.data.User
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(api: Api, user: User, showMessage: (String) -> Unit, modifier: Modifier = Modifier) {
    // Ok(null) = 404 = not checked in yet.
    var today by remember { mutableStateOf<Load<AttendanceRecord?>>(Load.Loading) }
    var refreshing by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var confirmCheckOut by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        val result = load { api.todayAttendance() }
        // Keep what's on screen if a refresh fails; just tell the user.
        if (result is Load.Failed && today is Load.Ok) showMessage(result.message) else today = result
    }

    fun act(action: suspend () -> Unit) {
        busy = true
        scope.launch {
            attempt(action)?.let(showMessage)
            refresh() // always refresh today's record after check-in / check-out
            busy = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { scope.launch { refreshing = true; refresh(); refreshing = false } },
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Column {
                    Text(greeting(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(user.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            when (val state = today) {
                is Load.Ok -> item {
                    TodayCard(
                        record = state.data,
                        busy = busy,
                        onCheckIn = { act { api.checkIn() } },
                        onCheckOut = { confirmCheckOut = true },
                    )
                }
                else -> item { FullScreenState(state, onRetry = { scope.launch { today = Load.Loading; refresh() } }) }
            }
        }
    }

    if (confirmCheckOut) {
        AlertDialog(
            onDismissRequest = { confirmCheckOut = false },
            title = { Text("Check out?") },
            text = { Text("This ends your attendance for today.") },
            confirmButton = {
                TextButton(onClick = { confirmCheckOut = false; act { api.checkOut() } }) { Text("Check out") }
            },
            dismissButton = { TextButton(onClick = { confirmCheckOut = false }) { Text("Not now") } },
        )
    }
}

@Composable
private fun TodayCard(record: AttendanceRecord?, busy: Boolean, onCheckIn: () -> Unit, onCheckOut: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val checkIn = record?.checkInTime
            val checkOut = record?.checkOutTime
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Today", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                when {
                    record == null -> Pill("Not checked in", Color(0xFFEEEEF0), Color(0xFF555555))
                    checkOut == null -> Pill("Working", Color(0xFFE6F4EA), Color(0xFF1E7E34))
                    else -> Pill("Done for today", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.primary)
                }
            }

            when {
                // Not checked in yet (404)
                record == null -> {
                    Text("You haven't checked in yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ActionButton("Check In", busy, onCheckIn)
                }
                // Checked in, still working: live timer + Check Out
                checkOut == null -> {
                    checkIn?.let { LiveTimer(it) }
                    InfoRow("Checked in at", checkIn?.toLocalTimeText() ?: "–")
                    ActionButton("Check Out", busy, onCheckOut, destructive = true)
                }
                // Done for today
                else -> {
                    InfoRow("Check in", checkIn?.toLocalTimeText() ?: "–")
                    HorizontalDivider()
                    InfoRow("Check out", checkOut.toLocalTimeText())
                    HorizontalDivider()
                    InfoRow("Total hours", record.totalHours?.let { String.format(Locale.getDefault(), "%.2f h", it) } ?: "–")
                }
            }
        }
    }
}

@Composable
private fun LiveTimer(since: Instant) {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(since) {
        while (true) {
            now = Instant.now()
            delay(1_000)
        }
    }
    val elapsed = Duration.between(since, now).coerceAtLeast(Duration.ZERO)
    Column {
        Text("Time worked", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            String.format(Locale.US, "%02d:%02d:%02d", elapsed.toHours(), elapsed.toMinutesPart(), elapsed.toSecondsPart()),
            style = MaterialTheme.typography.displaySmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ActionButton(text: String, busy: Boolean, onClick: () -> Unit, destructive: Boolean = false) {
    Button(
        onClick = onClick,
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        colors = if (destructive) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error) else ButtonDefaults.buttonColors(),
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
        else Text(text)
    }
}

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Good morning,"
    in 12..16 -> "Good afternoon,"
    else -> "Good evening,"
}
