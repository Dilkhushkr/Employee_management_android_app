package com.example.employee.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.employee.data.Api
import com.example.employee.data.DayType
import com.example.employee.data.LeaveBalance
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private enum class PickingDate { START, END }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApplyLeaveScreen(api: Api, onBack: () -> Unit, onSubmitted: () -> Unit) {
    var balances by remember { mutableStateOf<Load<List<LeaveBalance>>>(Load.Loading) }
    var typeId by rememberSaveable { mutableStateOf<String?>(null) }
    var start by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var end by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var dayType by rememberSaveable { mutableStateOf(DayType.FULL_DAY) }
    var reason by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var submitting by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf<PickingDate?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { balances = load { api.balances() } }

    val selected = (balances as? Load.Ok)?.data?.firstOrNull { it.leaveType.id == typeId }
    val singleDay = start != null && start == end
    // Half-day only for a single day and only if the leave type allows it.
    val halfDayAllowed = singleDay && selected?.leaveType?.allowHalfDay == true
    val effectiveDayType = if (halfDayAllowed) dayType else DayType.FULL_DAY

    fun submit() {
        val type = selected
        val s = start
        val e = end
        error = when {
            type == null -> "Choose a leave type"
            s == null || e == null -> "Choose the start and end dates"
            reason.isBlank() -> "Enter a reason"
            else -> null
        }
        if (error != null || type == null || s == null || e == null) return
        submitting = true
        scope.launch {
            val failure = attempt {
                api.applyLeave(type.leaveType.id, s, e, reason.trim(), if (s == e) effectiveDayType else null)
            }
            submitting = false
            if (failure == null) onSubmitted() else error = failure // backend message as-is
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Apply leave") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).imePadding(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (val state = balances) {
                is Load.Ok -> {
                    item { SectionTitle("Leave type") }
                    items(state.data, key = { it.id }) { b ->
                        LeaveTypeOption(b, selected = b.leaveType.id == typeId) { typeId = b.leaveType.id; error = null }
                    }

                    selected?.let { b ->
                        item {
                            val hints = buildList {
                                add("Available: ${daysText(b.available)}")
                                if (b.leaveType.minimumNoticeDays > 0) add("Requires ${b.leaveType.minimumNoticeDays} days notice")
                                if (b.leaveType.maximumConsecutiveDays > 0) add("Max ${b.leaveType.maximumConsecutiveDays} days")
                            }
                            Text(
                                hints.joinToString("  ·  "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp))
                                    .padding(12.dp),
                            )
                        }
                    }

                    item { SectionTitle("Dates") }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            DateField("From", start, Modifier.weight(1f)) { picking = PickingDate.START }
                            DateField("To", end, Modifier.weight(1f), enabled = start != null) { picking = PickingDate.END }
                        }
                    }

                    if (halfDayAllowed) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DayType.entries.forEach { t ->
                                    FilterChip(
                                        selected = dayType == t,
                                        onClick = { dayType = t },
                                        label = { Text(if (t == DayType.FULL_DAY) t.label else "${t.label} (0.5)") },
                                    )
                                }
                            }
                        }
                    }

                    item { SectionTitle("Reason") }
                    item {
                        OutlinedTextField(
                            value = reason,
                            onValueChange = { reason = it; error = null },
                            placeholder = { Text("e.g. Family function") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    error?.let { msg ->
                        item {
                            Text(
                                msg,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                                    .padding(12.dp),
                            )
                        }
                    }

                    item {
                        Button(
                            onClick = ::submit,
                            enabled = !submitting,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) {
                            if (submitting) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            else Text("Submit request")
                        }
                    }
                }
                else -> item { FullScreenState(state, onRetry = { scope.launch { balances = Load.Loading; balances = load { api.balances() } } }) }
            }
        }
    }

    picking?.let { which ->
        DatePickerModal(
            initial = if (which == PickingDate.START) start else end ?: start,
            notBefore = if (which == PickingDate.END) start else null,
            onDismiss = { picking = null },
            onPick = { date ->
                error = null
                if (which == PickingDate.START) {
                    start = date
                    if (end == null || end!! < date) end = date // default to a single day
                } else {
                    end = date
                }
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun LeaveTypeOption(b: LeaveBalance, selected: Boolean, onSelect: () -> Unit) {
    // Leave types that need a document can't be used yet: there is no upload API.
    val usable = !b.leaveType.requiresDocument
    OutlinedCard(
        Modifier
            .fillMaxWidth()
            .alpha(if (usable) 1f else 0.5f)
            .selectable(selected = selected, enabled = usable, role = Role.RadioButton, onClick = onSelect),
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = selected, onClick = null, enabled = usable, modifier = Modifier.padding(horizontal = 8.dp))
            Column(Modifier.weight(1f)) {
                Text(b.leaveType.name, fontWeight = FontWeight.SemiBold)
                Text(
                    if (usable) "${daysText(b.available)} available"
                    else "Needs a supporting document — can't be applied from the app yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DateField(label: String, date: LocalDate?, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier.height(64.dp), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(date?.pretty() ?: "Select", fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerModal(initial: LocalDate?, notBefore: LocalDate?, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    // The Material date picker works in UTC milliseconds.
    fun LocalDate.toUtcMillis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    fun Long.toUtcDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial?.toUtcMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = notBefore == null || utcTimeMillis.toUtcDate() >= notBefore
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { state.selectedDateMillis?.let { onPick(it.toUtcDate()) }; onDismiss() },
                enabled = state.selectedDateMillis != null,
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        DatePicker(state = state)
    }
}
