package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.NavidromeAppContent
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.MusicPlayerViewModel

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    // Request notification permissions for playback controls on Android 13+
    if (android.os.Build.VERSION.SDK_INT >= 33) {
      requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
    }

    setContent {
      MyApplicationTheme(darkTheme = true) { // Default to full cinematic Dark Theme
        Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
          val playerViewModel: MusicPlayerViewModel = viewModel()
          NavidromeAppContent(
            viewModel = playerViewModel,
            modifier = Modifier.padding(innerPadding)
          )
        }
      }
    }
  }
}

