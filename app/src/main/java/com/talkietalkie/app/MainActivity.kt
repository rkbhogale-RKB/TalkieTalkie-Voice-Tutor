package com.talkietalkie.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.talkietalkie.app.ui.TalkieAppRoot
import com.talkietalkie.app.ui.TalkieViewModel
import com.talkietalkie.app.ui.theme.TalkieTalkieTheme

class MainActivity : ComponentActivity() {

    private val viewModel: TalkieViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TalkieTalkieTheme {
                TalkieAppRoot(viewModel = viewModel)
            }
        }
    }
}
