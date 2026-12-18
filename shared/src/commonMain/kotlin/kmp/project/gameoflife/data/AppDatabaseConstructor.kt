package kmp.project.gameoflife.data

import androidx.room3.RoomDatabaseConstructor

@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object AppDatabaseConstructor :
    RoomDatabaseConstructor<GameOfLifeDatabase>
