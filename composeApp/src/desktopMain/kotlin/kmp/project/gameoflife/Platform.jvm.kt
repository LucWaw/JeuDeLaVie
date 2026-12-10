package kmp.project.gameoflife

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTransferAction
import androidx.compose.ui.draganddrop.DragAndDropTransferData
import androidx.compose.ui.draganddrop.DragAndDropTransferable
import androidx.compose.ui.draganddrop.awtTransferable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kmp.project.gameoflife.data.GameOfLifeDatabase
import kmp.project.gameoflife.di.ToastManager
import kmp.project.gameoflife.ui.onboard.OnboardingUtils
import kmp.project.gameoflife.ui.theme.DarkColorScheme
import kmp.project.gameoflife.ui.theme.LightColorScheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.koin.core.module.Module
import org.koin.dsl.module
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.dnd.DropTargetDragEvent
import java.awt.dnd.DropTargetDropEvent
import java.io.File
import java.lang.reflect.Field

class JVMPlatform : Platform {
    override val name: String = "Java ${System.getProperty("java.version")}"
    override val isDynamicColorSupported: Boolean = false
}

actual fun getPlatform(): Platform = JVMPlatform()

@Composable
actual fun GifImage(
    ressources: DrawableResource,
    modifier: Modifier,
) {
    Image(
        painter = painterResource(ressources),
        contentDescription = null,
        modifier = modifier.fillMaxWidth(),
    )
}

// Build data using Desktop's StringSelection and Transferable wrappers
@OptIn(ExperimentalComposeUiApi::class)
actual fun buildTextTransferData(
    text: String,
    dragOffset: Offset,
): DragAndDropTransferData =
    DragAndDropTransferData(
        transferable = DragAndDropTransferable(StringSelection(text)),
        supportedActions =
            listOf(
                DragAndDropTransferAction.Copy,
                DragAndDropTransferAction.Move,
                DragAndDropTransferAction.Link,
            ),
        dragDecorationOffset = dragOffset,
    )

// Check if AWT payload contains a string
@OptIn(ExperimentalComposeUiApi::class)
actual fun DragAndDropEvent.hasText(): Boolean =
    try {
        this.awtTransferable.isDataFlavorSupported(DataFlavor.stringFlavor)
    } catch (_: Exception) {
        false
    }

// Extract the string using AWT DataFlavors
@OptIn(ExperimentalComposeUiApi::class)
actual fun DragAndDropEvent.getText(): String? =
    try {
        val transferable = this.awtTransferable
        if (transferable.isDataFlavorSupported(DataFlavor.stringFlavor)) {
            transferable.getTransferData(DataFlavor.stringFlavor) as? String
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }

@OptIn(ExperimentalComposeUiApi::class)
actual fun DragAndDropEvent.getPositionIn(container: LayoutCoordinates): Offset =
    try {
        // Compose DragAndDropEvent on Desktop wraps AWT events.
        // We use reflection to access the underlying AWT event location.
        val field: Field = this.javaClass.getDeclaredField("nativeEvent")
        field.isAccessible = true
        val nativeEvent = field.get(this)

        val point =
            when (nativeEvent) {
                is DropTargetDragEvent -> nativeEvent.location
                is DropTargetDropEvent -> nativeEvent.location
                else -> null
            }

        if (point != null) {
            container.windowToLocal(Offset(point.x.toFloat(), point.y.toFloat()))
        } else {
            Offset.Zero
        }
    } catch (_: Exception) {
        Offset.Zero
    }

fun getDatabaseBuilder(): RoomDatabase.Builder<GameOfLifeDatabase> {
    val dbFile = File(System.getProperty("java.io.tmpdir"), GameOfLifeDatabase.DB_NAME)
    return Room
        .databaseBuilder<GameOfLifeDatabase>(
            name = dbFile.absolutePath,
        ).setDriver(BundledSQLiteDriver())
}

@Composable
actual fun platformColors(useDarkTheme: Boolean): ColorScheme = if (useDarkTheme) DarkColorScheme else LightColorScheme

actual fun platformModule(): Module =
    module {
        single<DataStore<Preferences>> {
            createDataStore()
        }

        single<ToastManager> { DesktopToastManager() }

        single {
            getDatabaseBuilder()
        }

        single<OnboardingUtils> { DesktopOnboardingUtils() }
    }

fun createDataStore(): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        produceFile = {
            // Sur Desktop, on utilise le dossier temporaire ou un dossier utilisateur
            val directory = System.getProperty("java.io.tmpdir")
            File(directory, DATA_STORE_FILE_NAME)
        },
    )

class DesktopToastManager : ToastManager {
    override fun show(message: String) {
        // Not planned
    }
}
