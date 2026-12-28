package com.khooeee.shoji

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.khooeee.shoji.ui.ShojiApp
import com.khooeee.shoji.ui.theme.ShojiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ShojiTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ShojiApp()
                }
            }
        }
    }
}
