package com.example.employee.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.employee.data.Api
import com.example.employee.data.User
import kotlinx.coroutines.launch

private enum class Tab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Filled.Home),
    Leave("Leave", Icons.Filled.DateRange),
    MyLeaves("My leaves", Icons.AutoMirrored.Filled.List),
    Profile("Profile", Icons.Filled.Person),
}

/** Bottom-tab app for a logged-in employee. "Apply leave" opens full screen on top of the tabs. */
@Composable
fun MainShell(api: Api, user: User, onLogout: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.Home) }
    var applyingLeave by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val showMessage: (String) -> Unit = { msg -> scope.launch { snackbar.showSnackbar(msg) } }

    if (applyingLeave) {
        BackHandler { applyingLeave = false }
        ApplyLeaveScreen(
            api = api,
            onBack = { applyingLeave = false },
            onSubmitted = {
                applyingLeave = false
                tab = Tab.MyLeaves // shows the new PENDING request; tabs reload when shown
                showMessage("Leave request submitted")
            },
        )
        return
    }

    BackHandler(enabled = tab != Tab.Home) { tab = Tab.Home }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (tab) {
            Tab.Home -> HomeScreen(api, user, showMessage, modifier)
            Tab.Leave -> LeaveScreen(api, onApply = { applyingLeave = true }, showMessage, modifier)
            Tab.MyLeaves -> MyLeavesScreen(api, showMessage, modifier)
            Tab.Profile -> ProfileScreen(user, onLogout, modifier)
        }
    }
}
