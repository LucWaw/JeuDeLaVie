package kmp.project.gameoflife.ui.onboard

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    val pages =
        listOf(
            OnboardingModel.FirstPage,
            OnboardingModel.SecondPage,
            OnboardingModel.ThirdPage,
            OnboardingModel.FourthPage,
            OnboardingModel.FifthPage,
            OnboardingModel.SixthPage,
            OnboardingModel.SeventhPage,
            OnboardingModel.EighthPage,
        )

    val pagerState =
        rememberPagerState(initialPage = 0) {
            pages.size
        }
    val buttonState =
        remember {
            derivedStateOf {
                when (pagerState.currentPage) {
                    0 -> listOf("", "Next")
                    1 -> listOf("Back", "Next")
                    2 -> listOf("Back", "Next")
                    3 -> listOf("Back", "Next")
                    4 -> listOf("Back", "Next")
                    5 -> listOf("Back", "Next")
                    6 -> listOf("Back", "Next")
                    7 -> listOf("Back", "Start")
                    else -> listOf("", "")
                }
            }
        }

    val scope = rememberCoroutineScope()

    Scaffold(
        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
        bottomBar = {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier,
                    contentAlignment = Alignment.CenterStart,
                ) {
                    ButtonUi(
                        modifier = Modifier.alpha(if (buttonState.value[0].isNotEmpty()) 1f else 0f),
                        text = buttonState.value[0],
                        backgroundColor = MaterialTheme.colorScheme.surface,
                        textColor = MaterialTheme.colorScheme.secondary,
                    ) {
                        scope.launch {
                            if (pagerState.currentPage > 0) {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    PageIndicator(
                        numberOfPages = pages.size,
                        selectedPage = pagerState.currentPage,
                        space = 5.dp,
                        selectedLength = 35.dp,
                    )
                }

                Box(
                    modifier = Modifier,
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    ButtonUi(
                        text = buttonState.value[1],
                        backgroundColor = MaterialTheme.colorScheme.primary,
                        textColor = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        scope.launch {
                            if (pagerState.currentPage < pages.size - 1) {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            } else {
                                onFinished()
                            }
                        }
                    }
                }
            }
        },
        content = { paddingValues ->
            Box(Modifier.padding(paddingValues)) {
                HorizontalPager(state = pagerState) { index ->
                    OnboardingGraphUI(onboardingModel = pages[index])
                }
            }
        },
    )
}
