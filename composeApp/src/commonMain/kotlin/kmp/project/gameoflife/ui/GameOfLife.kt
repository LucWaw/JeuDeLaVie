package kmp.project.gameoflife.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import gameoflife.composeapp.generated.resources.Res
import gameoflife.composeapp.generated.resources.info_24px
import gameoflife.composeapp.generated.resources.settings_24px
import kmp.project.gameoflife.excludeSystemBackGesture
import kmp.project.gameoflife.ui.board.Board
import kmp.project.gameoflife.ui.game.Buttons
import kmp.project.gameoflife.ui.game.ButtonsViewModel
import kmp.project.gameoflife.ui.game.runGameLoop
import kmp.project.gameoflife.ui.pattern.MovablePatternViewModel
import kmp.project.gameoflife.ui.pattern.PatternsUI
import kmp.project.gameoflife.ui.theme.ThemeViewModel
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun GameOfLife(
    modifier: Modifier = Modifier,
    isTablet: Boolean = false,
    goToSettings: () -> Unit,
    showOnboarding: () -> Unit,
) {
    val gameOfLifeViewModel = koinViewModel<GameOfLifeViewModel>()
    val gameUIState by gameOfLifeViewModel.mutableGameUiState.collectAsStateWithLifecycle()
    val speed by gameOfLifeViewModel.speedState.collectAsStateWithLifecycle()
    val buttonsViewModel = koinViewModel<ButtonsViewModel>()
    val patternViewModel = koinViewModel<MovablePatternViewModel>()

    val themeViewModel = koinViewModel<ThemeViewModel>()
    val gridRows by themeViewModel.gridRows.collectAsState()
    val gridCols by themeViewModel.gridColumns(isTablet).collectAsState()

    LaunchedEffect(gridRows, gridCols) {
        gameOfLifeViewModel.initCellularSpace(gridRows, gridCols)
    }

    // Game Loop logic
    val cellularSpace by gameOfLifeViewModel.cellularSpace.collectAsStateWithLifecycle()
    val boardCamera by gameOfLifeViewModel.boardCamera.collectAsStateWithLifecycle()
    LaunchedEffect(buttonsViewModel.isRunning, cellularSpace) {
        if (buttonsViewModel.isRunning) {
            gameOfLifeViewModel.capturePreviousGrid()
            runGameLoop(
                updateCells = { gameOfLifeViewModel.updateCells(it) },
                addToCounter = { gameOfLifeViewModel.addToCounter() },
                cellularSpace = cellularSpace,
                speedFlow = gameOfLifeViewModel.speedState,
            )
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Board(
            modifier = Modifier.weight(1f),
            rows = gridRows,
            columns = gridCols,
            gameUIState = gameUIState,
            camera = boardCamera,
            onCameraChange = gameOfLifeViewModel::updateBoardCamera,
            onCellClick = gameOfLifeViewModel.onCellClick,
            onToggleCell = gameOfLifeViewModel::toggleCell,
            gridChange = { gameOfLifeViewModel.modifyGridSize(it) },
        )

        val boardGridSize by gameOfLifeViewModel.gridSize.collectAsStateWithLifecycle()
        val patterns by patternViewModel.patterns.collectAsStateWithLifecycle()
        PatternsUI(
            modifier = Modifier.fillMaxWidth(),
            boardGridSize = boardGridSize,
            boardZoom = { boardCamera.scale },
            gridRows = gridRows,
            gridCols = gridCols,
            patterns = patterns,
            onAddCustomPattern = { cells, text ->
                patternViewModel.addCustomPattern(
                    cells,
                    text,
                )
            },
            onGetPatternById = patternViewModel::getPatternById,
            onRotatePattern = patternViewModel::rotatePattern,
            onTogglePatternSelection = buttonsViewModel::togglePatternSelection,
            isEditingMode = buttonsViewModel.isEditingMode,
            selectedPatternIds = buttonsViewModel.selectedPatternIds,
            currentGrid = gameUIState.colored,
            previousGrid = gameOfLifeViewModel.previousGrid,
            isGameRunning = buttonsViewModel.isRunning,
        )

        // Play pause button
        Buttons(
            aliveCells = gameUIState.colored,
            onResetGrid = {
                gameOfLifeViewModel.resetGrid()
                if (buttonsViewModel.isRunning) {
                    buttonsViewModel.togglePause()
                }
            },
            isEditingMode = buttonsViewModel.isEditingMode,
            isRunning = buttonsViewModel.isRunning,
            onToggleEditingMode = { buttonsViewModel.toggleEditingMode() },
            onTogglePause = { buttonsViewModel.togglePause() },
            onDeleteSelectedPatterns = {
                patternViewModel.deletePatterns(buttonsViewModel.selectedPatternIds.toList())
            },
        )

        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SliderSpeed(
                modifier = Modifier.weight(1f),
                speed = speed,
                onPositionChange = { gameOfLifeViewModel.changeSpeedGeneration(it) },
            )

            IconButton(
                onClick = {
                    showOnboarding()
                },
            ) {
                Icon(
                    painter = painterResource(Res.drawable.info_24px),
                    contentDescription = "Info",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }

            IconButton(
                onClick = {
                    goToSettings()
                },
            ) {
                Icon(
                    painter = painterResource(Res.drawable.settings_24px),
                    contentDescription = "Settings",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }

            GenerationCounter(gameUIState)
        }
    }
}

@Composable
fun SliderSpeed(
    speed: Float,
    modifier: Modifier = Modifier,
    onPositionChange: (Float) -> Unit,
) {
    // The ViewModel owns the speed and outlives this composable: the slider shows it
    // instead of keeping a saved value of its own.
    val sliderState = remember { SliderState(value = speed) }
    LaunchedEffect(speed) { sliderState.value = speed }
    Column(modifier = modifier.padding(horizontal = 8.dp)) {
        Slider(
            state = sliderState,
            // The slider starts near the left edge, where a drag would otherwise trigger the
            // Android back gesture and leave the app.
            modifier = Modifier.excludeSystemBackGesture(),
            // With the SliderState overload, the caller must write the new value back into the state.
            onValueChange = {
                sliderState.value = it
                onPositionChange(it)
            },
        )
    }
}

@Composable
private fun GenerationCounter(gameUIState: GameUiState) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
    ) {
        Text(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            text = "Gen #${gameUIState.generationCounter}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}
