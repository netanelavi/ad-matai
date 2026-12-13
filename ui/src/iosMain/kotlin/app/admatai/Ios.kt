package app.admatai

import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.window.ComposeUIViewController
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.Image
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.dataWithContentsOfFile
import platform.UIKit.UIViewController
import platform.posix.memcpy

/** The shared screens as a view controller; SwiftUI supplies the phone side through [host]. */
fun MainViewController(host: Host): UIViewController = ComposeUIViewController {
    val platform = remember {
        Platform(
            host = host,
            read = ::readBundle,
            image = { Image.makeFromEncoded(it).toComposeImageBitmap() },
            font = themeFont(),
        )
    }
    App(platform)
}

private fun themeFont(): FontFamily {
    val theme = Palette(readBundle("themes/tablecloth/theme.json").decodeToString())
    return FontFamily(
        Font(
            identity = theme.font,
            data = readBundle("themes/tablecloth/" + theme.font),
            weight = FontWeight.ExtraBold,
            style = FontStyle.Normal,
            variationSettings = FontVariation.Settings(FontVariation.weight(800)),
        ),
    )
}

@OptIn(ExperimentalForeignApi::class)
private fun readBundle(path: String): ByteArray {
    val data = NSData.dataWithContentsOfFile(NSBundle.mainBundle.bundlePath + "/" + path) ?: error("missing $path")
    val bytes = ByteArray(data.length.toInt())
    if (bytes.isNotEmpty()) bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
    return bytes
}
