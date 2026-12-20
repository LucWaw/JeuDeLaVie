package kmp.project.gameoflife

import androidx.compose.ui.window.ComposeUIViewController
import kmp.project.gameoflife.di.initKoin
import platform.UIKit.UIViewController

/** Starts Koin. Call it once, when the iOS app launches. */
fun startKoin() = initKoin()

fun mainViewController(): UIViewController = ComposeUIViewController { App() }
