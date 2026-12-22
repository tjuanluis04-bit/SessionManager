package com.sessionmanager.app

import android.app.Application
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.sessionmanager.app.data.AppDatabase
import com.sessionmanager.app.data.SessionRepository
import com.sessionmanager.app.notifications.ResetAlarms
import com.sessionmanager.app.ui.*

class SessionApp : Application() {
    val alarms by lazy { ResetAlarms(this) }
    val repository by lazy { SessionRepository(AppDatabase.build(this).sessionDao(), alarms) }
}

class MainActivity : ComponentActivity() {
    private val viewModel: SessionsViewModel by viewModels {
        SessionsViewModel.factory((application as SessionApp).repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        setContent { AppTheme { SessionsScreen(viewModel) } }
    }
}
