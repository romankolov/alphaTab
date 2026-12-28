package net.alphatab.sample.desktop

import alphaTab.AlphaTabSource
import alphaTab.compose.AlphaTab
import alphaTab.compose.AlphaTabComposeState
import alphaTab.compose.rememberAlphaTabComposeState
import alphaTab.synth.PlayerState
import alphaTab.url
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.FileDialog
import java.awt.Frame

/** The demo app of the alphaTab Compose control on the desktop: open a score, scroll, seek, select, play. */
fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "alphaTab Compose Desktop",
        state = rememberWindowState(width = 1100.dp, height = 800.dp)
    ) {
        MaterialTheme {
            SampleScreen()
        }
    }
}

@Composable
private fun SampleScreen() {
    val state = rememberAlphaTabComposeState()
    var source by remember {
        mutableStateOf<AlphaTabSource?>(AlphaTabSource.asset("samples/pachelbel-canon-ensemble.gp"))
    }
    Column(Modifier.fillMaxSize()) {
        Toolbar(state, onOpen = { file -> source = AlphaTabSource.url(file) })
        AlphaTab(
            state,
            modifier = Modifier.fillMaxWidth().padding(8.dp).weight(1f),
            source = source
        )
    }
}

@Composable
private fun Toolbar(state: AlphaTabComposeState, onOpen: (java.io.File) -> Unit) {
    val playerState by state.playerState.collectAsState()
    val error by state.error.collectAsState()
    Row(
        Modifier.fillMaxWidth().padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(onClick = {
            openFileDialog()?.let(onOpen)
        }) {
            Text("Open...")
        }
        Button(onClick = state::playPause) {
            Text(if (playerState == PlayerState.Playing) "Pause" else "Play")
        }
        Button(onClick = state::stop) {
            Text("Stop")
        }
        error?.let { Text(it.message ?: it.toString()) }
    }
}

private fun openFileDialog(): java.io.File? {
    val dialog = FileDialog(null as Frame?, "Open a score", FileDialog.LOAD)
    dialog.isVisible = true
    val name = dialog.file ?: return null
    return java.io.File(dialog.directory, name)
}
