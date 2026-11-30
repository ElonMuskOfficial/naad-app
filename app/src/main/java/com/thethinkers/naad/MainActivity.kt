package com.thethinkers.naad

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.thethinkers.naad.ui.NaadApp
import com.thethinkers.naad.ui.theme.NaadTheme

class MainActivity : ComponentActivity() {
    private val container get() = (application as NaadApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is dark only, so the system bars get light icons on transparent bars whatever the phone's own
        // theme is (the default would pick dark icons when the phone is in light mode).
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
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
