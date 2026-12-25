package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.skyblock2d.Skyblock2DEngine
import com.example.skyblock2d.Skyblock2DScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

    private lateinit var gameEngine: Skyblock2DEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
        }

        gameEngine = Skyblock2DEngine(applicationContext)

        setContent {
            MyApplicationTheme {
                Skyblock2DScreen(engine = gameEngine)
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        gameEngine.onKeyInput(keyCode, true)
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        gameEngine.onKeyInput(keyCode, false)
        return super.onKeyUp(keyCode, event)
    }

    override fun onPause() {
        gameEngine.saveGame(silent = true)
        super.onPause()
    }

    override fun onDestroy() {
        gameEngine.release()
        super.onDestroy()
    }
}
