package com.boratreino

import android.os.Bundle
import androidx.activity.compose.setContent
import android.graphics.Color
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.boratreino.core.ui.theme.BoraTreinoTheme
import com.boratreino.ui.root.RootScreen
import dagger.hilt.android.AndroidEntryPoint

/** An AppCompat activity so the language picked in Settings applies straight away. */
@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always dark (Monolito), so the bars always get light icons, even when the phone is in light mode.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            BoraTreinoTheme {
                RootScreen()
            }
        }
    }
}
