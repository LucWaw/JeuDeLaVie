package kmp.project.gameoflife

import androidx.compose.ui.window.ComposeUIViewController
import kmp.project.gameoflife.di.initKoin
import platform.UIKit.UIViewController

fun mainViewController(): UIViewController {
    initKoin()
    return ComposeUIViewController { App() }
}
