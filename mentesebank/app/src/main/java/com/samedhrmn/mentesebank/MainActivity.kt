package com.samedhrmn.mentesebank

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.samedhrmn.mentesebank.ui.MentesebankNavigation
import com.samedhrmn.mentesebank.ui.theme.MentesebankTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // The app is light only, so the system bars keep dark icons even when the phone is in dark mode.
        val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        super.onCreate(savedInstanceState)
        val container = (application as MentesebankApp).container
        setContent {
            MentesebankTheme {
                MentesebankNavigation(container)
            }
        }
    }
}
