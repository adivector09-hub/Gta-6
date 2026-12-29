package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.game.ViceAudio
import com.example.game.ViceEngine
import com.example.game.VicePreferences
import com.example.ui.ViceHorizonApp
import com.example.ui.theme.ViceHorizonTheme

class MainActivity : ComponentActivity() {
    private lateinit var audio: ViceAudio
    private lateinit var engine: ViceEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Immersive lean gaming chrome
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.statusBars())

        val prefs = VicePreferences(applicationContext)
        audio = ViceAudio()
        engine = ViceEngine(prefs, audio)

        setContent {
            ViceHorizonTheme {
                ViceHorizonApp(engine = engine)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        audio.start()
    }

    override fun onPause() {
        super.onPause()
        audio.stop()
    }
}
