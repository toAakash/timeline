package io.github.toaakash.timeline

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.toaakash.timeline.ui.HomeScreen
import io.github.toaakash.timeline.ui.TimelineTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            TimelineTheme {
                HomeScreen()
            }
        }
    }
}
