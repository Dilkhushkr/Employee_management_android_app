package com.example.employee.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.employee.data.Api
import com.example.employee.data.LeaveRequest
import com.example.employee.data.LeaveStatus
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyLeavesScreen(api: Api, showMessage: (String) -> Unit, modifier: Modifier = Modifier) {
    var status by rememberSaveable { mutableStateOf(LeaveStatus.PENDING) }
    var requests by remember { mutableStateOf<Load<List<LeaveRequest>>>(Load.Loading) }
    var refreshing by remember { mutableStateOf(false) }
    var toCancel by remember { mutableStateOf<LeaveRequest?>(null) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        val result = load { api.myLeaveRequests(status) }
        if (result is Load.Failed && requests is Load.Ok) showMessage(result.message) else requests = result
    }
    LaunchedEffect(status) {
        requests = Load.Loading
        refresh()
    }

    Column(modifier.fillMaxSize()) {
        Text(
            "My leaves",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
        )
        PrimaryTabRow(selectedTabIndex = status.ordinal, containerColor = MaterialTheme.colorScheme.background) {
            LeaveStatus.entries.forEach { s ->
                Tab(
                    selected = status == s,
                    onClick = { status = s },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    text = { Text(s.name.lowercase().replaceFirstChar { it.uppercase() }, maxLines = 1, overflow = TextOverflow.Visible) },
                )
            }
        }
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = { scope.launch { refreshing = true; refresh(); refreshing = false } },
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (val state = requests) {
                    is Load.Ok -> {
                        if (state.data.isEmpty()) {
                            item { EmptyMessage("No ${status.name.lowercase()} requests.", Modifier.fillParentMaxSize()) }
                        }
                        items(state.data, key = { it.id }) { r ->
                            RequestCard(r, onCancel = { toCancel = r })
                        }
                    }
                    else -> item { FullScreenState(state, onRetry = { scope.launch { requests = Load.Loading; refresh() } }) }
                }
            }
        }
    }

    toCancel?.let { r ->
        var reason by remember(r.id) { mutableStateOf("") }
        var busy by remember(r.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!busy) toCancel = null },
            title = { Text("Cancel this leave?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${r.leaveTypeName}, ${dateRangeText(r.startDate, r.endDate)} (${daysText(r.totalDays)})")
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    busy = true
                    scope.launch {
                        val failure = attempt { api.cancelLeave(r.id, reason) }
                        toCancel = null
                        showMessage(failure ?: "Leave cancelled")
                        refresh() // the cancel response has a bare leaveTypeId, so reload the list
                    }
                }) { Text("Cancel leave") }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { toCancel = null }) { Text("Keep") } },
        )
    }
}

@Composable
private fun RequestCard(r: LeaveRequest, onCancel: () -> Unit) {
    // Cancel only for PENDING, or APPROVED leave that hasn't started yet.
    val canCancel = r.status == LeaveStatus.PENDING ||
        (r.status == LeaveStatus.APPROVED && r.startDate.isAfter(LocalDate.now()))

    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(r.leaveTypeName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                StatusBadge(r.status)
            }
            Text("${dateRangeText(r.startDate, r.endDate)}  ·  ${daysText(r.totalDays)}", fontWeight = FontWeight.Medium)
            if (r.reason.isNotBlank()) {
                Text(r.reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (r.status == LeaveStatus.REJECTED && !r.rejectionReason.isNullOrBlank()) {
                Text("Rejected: ${r.rejectionReason}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            if (canCancel) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancel) { Text("Cancel", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}
