package com.nazare.assistant

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import com.nazare.assistant.common.AtpLogTags
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(AtpLogTags.SCREEN, "enter: MainActivity")
        enableEdgeToEdge()
        setContent {
            NazareTheme {
                AppNavigation()
            }
        }
    }
}
