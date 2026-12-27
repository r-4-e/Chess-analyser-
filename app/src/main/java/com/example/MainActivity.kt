package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.chess.MoveVerdictViewModel
import com.example.ui.MoveVerdictScreen
import com.example.ui.theme.MoveVerdictTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MoveVerdictViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            MoveVerdictTheme(darkTheme = uiState.isDarkTheme) {
                MoveVerdictScreen(
                    state = uiState,
                    viewModel = viewModel
                )
            }
        }
    }
}
