package com.primebox.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import javafx.application.Platform
import javafx.embed.swing.JFXPanel
import javafx.scene.Scene
import javafx.scene.layout.BorderPane
import javafx.scene.media.Media
import javafx.scene.media.MediaPlayer
import javafx.scene.media.MediaView
import java.io.File

/**
 * The in-window video surface.
 *
 * JavaFX Media plays MP4 / H.264 straight from a URL or a file, so the desktop app can
 * show video itself instead of handing the file to another program. HLS (.m3u8) is not
 * supported by JavaFX — for those the player falls back to the system player.
 */
@Composable
fun PlayerPane(
    source: String,
    isFile: Boolean,
    onClose: () -> Unit,
) {
    var status by remember { mutableStateOf("Preparing...") }
    var playing by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }

    val playerRef = remember { mutableStateOf<MediaPlayer?>(null) }

    val view = remember {
        JFXPanel() // starts the JavaFX toolkit
    }

    DisposableEffect(source) {
        var player: MediaPlayer? = null
        val uri = if (isFile) File(source).toURI().toString() else source

        Platform.runLater {
            runCatching {
                val media = Media(uri)
                player = MediaPlayer(media).apply {
                    setOnReady { status = "Ready" }
                    setOnPlaying { playing = true; status = "Playing" }
                    setOnPaused { playing = false; status = "Paused" }
                    setOnStopped { playing = false; status = "Stopped" }
                    setOnEndOfMedia { playing = false; status = "Finished" }
                    setOnError {
                        status = "Cannot play this stream: ${error?.message ?: "unsupported format"}"
                    }
                    play()
                }
                playerRef.value = player
                val mediaView = MediaView(player).apply {
                    isPreserveRatio = true
                    isSmooth = true
                }
                val root = BorderPane(mediaView)
                root.style = "-fx-background-color: black;"
                mediaView.fitWidthProperty().bind(root.widthProperty())
                mediaView.fitHeightProperty().bind(root.heightProperty())
                view.scene = Scene(root, javafx.scene.paint.Color.BLACK)
            }.onFailure {
                status = "Player error: ${it.message}"
            }
        }

        onDispose {
            Platform.runLater {
                runCatching { playerRef.value?.stop(); playerRef.value?.dispose() }
                playerRef.value = null
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Now playing", color = Brand.TextPrimary, fontSize = 16.sp)
            Spacer(Modifier.width(12.dp))
            Text(status, color = Brand.TextMuted, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = onClose) { Text("Close") }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.weight(1f).fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black)
        ) {
            SwingPanel(factory = { view }, modifier = Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = {
                val p = playerRef.value ?: return@Button
                if (playing) p.pause() else p.play()
            }) { Text(if (playing) "Pause" else "Play") }
            Spacer(Modifier.width(10.dp))
            OutlinedButton(onClick = {
                val p = playerRef.value ?: return@OutlinedButton
                p.seek(p.currentTime.subtract(javafx.util.Duration.seconds(10.0)))
            }) { Text("-10s") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = {
                val p = playerRef.value ?: return@OutlinedButton
                p.seek(p.currentTime.add(javafx.util.Duration.seconds(10.0)))
            }) { Text("+10s") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = {
                val p = playerRef.value ?: return@OutlinedButton
                muted = !muted
                p.isMute = muted
            }) { Text(if (muted) "Unmute" else "Mute") }
        }
    }
}
