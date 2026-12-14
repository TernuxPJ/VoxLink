package com.oryvex.voxlink.desktop

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.oryvex.voxlink.desktop.network.WindowsStreamServer
import com.oryvex.voxlink.desktop.ui.DesktopAppScreen
import com.oryvex.voxlink.shared.BuildVersion
import com.oryvex.voxlink.shared.ui.theme.VoxLinkTheme
import org.jetbrains.skia.Image as SkiaImage
import java.awt.Dimension

fun main() = application {
    val server = remember { WindowsStreamServer() }
    val windowIcon = remember { loadAppIconPainter() }
    val windowState = rememberWindowState(
        size = DpSize(980.dp, 700.dp),
        position = WindowPosition.Aligned(androidx.compose.ui.Alignment.Center)
    )

    Window(
        onCloseRequest = {
            server.shutdown()
            exitApplication()
        },
        state = windowState,
        title = "${BuildVersion.APP_NAME} v${BuildVersion.VERSION_NAME} — Virtual Microphone Receiver",
        icon = windowIcon
    ) {
        window.minimumSize = Dimension(860, 620)

        DisposableEffect(Unit) {
            onDispose {
                server.shutdown()
            }
        }

        VoxLinkTheme {
            DesktopAppScreen(server = server)
        }
    }
}

private fun loadAppIconPainter(): BitmapPainter? {
    return runCatching {
        val stream = Thread.currentThread().contextClassLoader.getResourceAsStream("icon.png")
            ?: return null
        val bytes = stream.use { it.readBytes() }
        BitmapPainter(SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap())
    }.getOrNull()
}
