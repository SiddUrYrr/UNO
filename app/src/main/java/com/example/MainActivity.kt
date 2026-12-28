package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.repository.SessionStore
import com.example.ui.navigation.UnoNavHost
import com.example.ui.theme.UnoMobileTheme
import com.example.viewmodel.UnoSessionViewModel

class MainActivity : ComponentActivity() {
    private val sessionStore by lazy { SessionStore.create(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            UnoMobileTheme {
                val sessionViewModel: UnoSessionViewModel = viewModel(
                    factory = UnoSessionViewModel.factory(sessionStore),
                )
                UnoNavHost(
                    modifier = Modifier.fillMaxSize(),
                    sessionViewModel = sessionViewModel,
                )
            }
        }
    }
}
