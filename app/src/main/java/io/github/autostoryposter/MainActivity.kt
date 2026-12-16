package io.github.autostoryposter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import io.github.autostoryposter.ui.AppNavHost
import io.github.autostoryposter.ui.theme.AutoStoryTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settings = container.settings
        setContent {
            AutoStoryTheme {
                Surface(Modifier.fillMaxSize()) {
                    // null until DataStore has been read once, so we never flash the wrong start screen.
                    val onboardingDone by produceState<Boolean?>(null) {
                        value = settings.current().onboardingDone
                    }
                    when (val done = onboardingDone) {
                        null -> Box(Modifier.fillMaxSize())
                        else -> AppNavHost(startOnboarding = !done)
                    }
                }
            }
        }
    }
}
