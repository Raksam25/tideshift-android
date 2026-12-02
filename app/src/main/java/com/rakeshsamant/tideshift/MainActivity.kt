package com.rakeshsamant.tideshift

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.rakeshsamant.tideshift.ui.GameScreen
import com.rakeshsamant.tideshift.ui.TideshiftTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TideshiftTheme {
                GameScreen()
            }
        }
    }
}
