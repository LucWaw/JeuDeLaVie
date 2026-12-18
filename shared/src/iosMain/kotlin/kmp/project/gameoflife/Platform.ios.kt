package kmp.project.gameoflife

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import org.jetbrains.compose.resources.DrawableResource
import org.koin.core.module.Module
import platform.UIKit.UIDevice

class IOSPlatform(
    override val isDynamicColorSupported: Boolean,
) : Platform {
    override val name: String = UIDevice.currentDevice.systemName() + " " + UIDevice.currentDevice.systemVersion
}

actual fun getPlatform(): Platform = IOSPlatform(false)

@Composable
actual fun GifImage(
    ressources: DrawableResource,
    modifier: Modifier,
) {
}

actual fun buildTextTransferData(
    text: String,
    dragOffset: Offset,
): DragAndDropTransferData {
    TODO("Not yet implemented")
}

actual fun DragAndDropEvent.hasText(): Boolean {
    TODO("Not yet implemented")
}

actual fun DragAndDropEvent.getText(): String? {
    TODO("Not yet implemented")
}

actual fun DragAndDropEvent.getPositionIn(container: LayoutCoordinates): Offset {
    TODO("Not yet implemented")
}

actual fun Modifier.excludeSystemBackGesture(): Modifier = this

@Composable
actual fun platformColors(useDarkTheme: Boolean): ColorScheme {
    TODO("Not yet implemented")
}

actual fun platformModule(): Module {
    TODO("Not yet implemented")
}
