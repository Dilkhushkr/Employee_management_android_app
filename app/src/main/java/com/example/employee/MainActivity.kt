package com.example.employee

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.employee.data.Api
import com.example.employee.data.ApiClient
import com.example.employee.data.SessionStore
import com.example.employee.ui.EmployeeTheme
import com.example.employee.ui.LoginScreen
import com.example.employee.ui.MainShell

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val session = SessionStore(applicationContext)
        setContent {
            EmployeeTheme { EmployeeApp(session) }
        }
    }
}

@Composable
private fun EmployeeApp(session: SessionStore) {
    var user by remember { mutableStateOf(if (session.token != null) session.user else null) }
    var loginNotice by remember { mutableStateOf<String?>(null) }

    val api = remember {
        Api(ApiClient(BuildConfig.API_BASE_URL, session) {
            // Any 401 on a protected call: clear the token and go back to Login.
            session.clear()
            user = null
            loginNotice = "Your session has ended. Please log in again."
        })
    }

    val current = user
    if (current == null) {
        LoginScreen(api = api, notice = loginNotice) { token, loggedIn ->
            session.save(token, loggedIn)
            loginNotice = null
            user = loggedIn
        }
    } else {
        MainShell(api = api, user = current, onLogout = {
            session.clear()
            user = null
        })
    }
}
