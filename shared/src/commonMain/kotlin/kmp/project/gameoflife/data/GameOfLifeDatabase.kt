package kmp.project.gameoflife.data

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import kmp.project.gameoflife.data.dao.PatternDao
import kmp.project.gameoflife.data.entity.Pattern

@Database(
    entities = [
        Pattern::class,
    ],
    version = 1,
    exportSchema = true,
)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class GameOfLifeDatabase : RoomDatabase() {
    abstract fun patternDao(): PatternDao

    companion object {
        const val DB_NAME = "game_of_life_db"
    }
}
