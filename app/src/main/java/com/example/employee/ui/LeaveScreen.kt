package com.example.employee.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.employee.data.Api
import com.example.employee.data.LeaveBalance
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaveScreen(api: Api, onApply: () -> Unit, showMessage: (String) -> Unit, modifier: Modifier = Modifier) {
    var balances by remember { mutableStateOf<Load<List<LeaveBalance>>>(Load.Loading) }
    var refreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun refresh() {
        val result = load { api.balances() }
        if (result is Load.Failed && balances is Load.Ok) showMessage(result.message) else balances = result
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Leave", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    (balances as? Load.Ok)?.data?.firstOrNull()?.let {
                        Text("${it.leaveYear}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            when (val state = balances) {
                is Load.Ok -> {
                    item {
                        Button(
                            onClick = onApply,
                            enabled = state.data.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Text("  Apply leave")
                        }
                    }
                    if (state.data.isEmpty()) {
                        item { EmptyMessage("No leave types are set up for you yet. Please contact your admin.") }
                    }
                    items(state.data, key = { it.id }) { BalanceCard(it) }
                }
                else -> item { FullScreenState(state, onRetry = { scope.launch { balances = Load.Loading; refresh() } }) }
            }
        }
    }
}

@Composable
private fun BalanceCard(b: LeaveBalance) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(b.leaveType.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (b.leaveType.isPaid) Pill("Paid", Color(0xFFE6F4EA), Color(0xFF1E7E34))
                else Pill("Unpaid", Color(0xFFEEEEF0), Color(0xFF555555))
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(b.available.trimmed(), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                Text(
                    if (b.available == 1.0) "  day available" else "  days available",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Stat("Allocated", b.allocated)
                Stat("Used", b.used)
                Stat("Pending", b.pending)
                if (b.carryForward != 0.0) Stat("Carried", b.carryForward)
                if (b.manualAdjustment != 0.0) Stat("Adjusted", b.manualAdjustment)
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: Double) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.trimmed(), fontWeight = FontWeight.SemiBold)
    }
}
