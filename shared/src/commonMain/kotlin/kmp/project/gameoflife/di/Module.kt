package kmp.project.gameoflife.di

import androidx.room3.RoomDatabase
import kmp.project.gameoflife.data.GameOfLifeDatabase
import kmp.project.gameoflife.data.repository.ThemeRepository
import kmp.project.gameoflife.data.repository.service.PatternRepository
import kmp.project.gameoflife.data.utils.DatabaseCallback
import kmp.project.gameoflife.domain.usecase.AddAPattern
import kmp.project.gameoflife.domain.usecase.DeletePattern
import kmp.project.gameoflife.domain.usecase.GetAllPatterns
import kmp.project.gameoflife.platformModule
import kmp.project.gameoflife.ui.GameOfLifeViewModel
import kmp.project.gameoflife.ui.game.ButtonsViewModel
import kmp.project.gameoflife.ui.pattern.MovablePatternViewModel
import kmp.project.gameoflife.ui.theme.ThemeViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import org.koin.core.context.startKoin
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module
import org.koin.plugin.module.dsl.factory
import org.koin.plugin.module.dsl.single
import org.koin.plugin.module.dsl.viewModel

val appModule =
    module {
        single<GameOfLifeDatabase> {
            val builder = get<RoomDatabase.Builder<GameOfLifeDatabase>>()

            builder
                .setQueryCoroutineContext(Dispatchers.IO)
                .addCallback(DatabaseCallback)
                .build()
        }

        // Services / Repositories
        single<PatternRepository>()
        single<ThemeRepository>()

        // Use Cases (Logic)
        factory<AddAPattern>()
        factory<DeletePattern>()
        factory<GetAllPatterns>()

        // ViewModels
        viewModel<GameOfLifeViewModel>()
        viewModel<ButtonsViewModel>()
        viewModel<MovablePatternViewModel>()
        viewModel<ThemeViewModel>()
    }

fun initKoin(config: KoinAppDeclaration? = null) {
    startKoin {
        config?.invoke(this)
        modules(platformModule(), appModule)
    }
}
