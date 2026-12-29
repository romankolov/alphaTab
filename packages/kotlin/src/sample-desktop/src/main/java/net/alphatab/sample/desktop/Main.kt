package net.alphatab.sample.desktop

import alphaTab.AlphaTabSource
import alphaTab.compose.AlphaTab
import alphaTab.compose.rememberAlphaTabComposeState
import alphaTab.synth.PlayerState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

/** The name of the demo score, a resource of the app. */
private const val DEMO_SCORE = "pachelbel-canon-ensemble.gp"

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "alphaTab desktop sample") {
        MaterialTheme {
            Surface(Modifier.fillMaxSize()) {
                SampleScreen()
            }
        }
    }
}

@Composable
private fun SampleScreen() {
    // the engine lives as long as the window: the state is destroyed when the window closes
    val state = rememberAlphaTabComposeState()
    var source by remember { mutableStateOf<AlphaTabSource?>(AlphaTabSource.asset(DEMO_SCORE)) }
    val playerState by state.playerState.collectAsState()
    val isReady by state.isReadyForPlayback.collectAsState()
    val position by state.position.collectAsState()
    val error by state.error.collectAsState()
    var isLooping by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = isReady, onClick = { state.playPause() }) {
                Text(if (playerState == PlayerState.Playing) "Pause" else "Play")
            }
            Button(enabled = isReady, onClick = { state.stop() }) { Text("Stop") }
            FilterChip(
                selected = isLooping,
                onClick = {
                    isLooping = !isLooping
                    state.api.isLooping = isLooping
                },
                label = { Text("Loop") }
            )
            Button(onClick = { state.updateSettings { display.scale = (display.scale - 0.1).coerceAtLeast(0.5) } }) {
                Text("Zoom out")
            }
            Button(onClick = { state.updateSettings { display.scale = (display.scale + 0.1).coerceAtMost(2.0) } }) {
                Text("Zoom in")
            }
            Text(
                error?.message ?: "${formatTime(position.currentTime)} / ${formatTime(position.endTime)}",
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        AlphaTab(
            state = state,
            modifier = Modifier.fillMaxSize(),
            source = source
        )
    }
}

/** Formats milliseconds as `m:ss`. */
private fun formatTime(millis: Double): String {
    val totalSeconds = (millis / 1000).toInt().coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
