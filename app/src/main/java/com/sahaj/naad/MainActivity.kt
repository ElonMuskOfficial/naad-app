package com.sahaj.naad

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.sahaj.naad.ui.NaadApp
import com.sahaj.naad.ui.theme.NaadTheme

class MainActivity : ComponentActivity() {
    private val container get() = (application as NaadApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NaadTheme {
                NaadApp(container)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        container.playerConnection.connect()
    }

    /** Playback lives in the service, so releasing the controller here doesn't stop the music. */
    override fun onStop() {
        container.playerConnection.disconnect()
        super.onStop()
    }
}
