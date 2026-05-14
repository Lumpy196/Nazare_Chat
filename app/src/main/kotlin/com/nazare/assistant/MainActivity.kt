package com.nazare.assistant

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d("ATP_SCREEN", "enter: MainActivity")
        enableEdgeToEdge()
        setContent {
            NazareTheme {
                AppNavigation()
            }
        }
    }
}
