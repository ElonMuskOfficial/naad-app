package com.sahaj.naad

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.sahaj.naad.ui.NaadApp
import com.sahaj.naad.ui.theme.NaadTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NaadTheme {
                NaadApp()
            }
        }
    }
}
