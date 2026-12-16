package kmp.project.gameoflife

import androidx.compose.ui.window.ComposeUIViewController
import kmp.project.gameoflife.di.initKoin

fun MainViewController() = ComposeUIViewController {
    initKoin()
    App()
}
