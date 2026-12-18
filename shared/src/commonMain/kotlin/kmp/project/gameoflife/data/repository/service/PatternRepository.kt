package kmp.project.gameoflife.data.repository.service

import kmp.project.gameoflife.data.GameOfLifeDatabase
import kmp.project.gameoflife.domain.modele.PatternMovable
import kmp.project.gameoflife.domain.modele.toDomain
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class PatternRepository(
    private val database: GameOfLifeDatabase,
) {
    suspend fun addPattern(pattern: PatternMovable) {
        // RLE encoding grows with the pattern area: keep it off the main thread.
        val entity = withContext(Dispatchers.Default) { pattern.toEntity() }
        database.patternDao().insert(entity)
    }

    // RLE decoding of every pattern runs again on each change of the table: keep it off
    // the main thread.
    val patterns: Flow<List<PatternMovable>> =
        database
            .patternDao()
            .getAllPatterns()
            .map { patterns -> patterns.map { it.toDomain() } }
            .flowOn(Dispatchers.Default)

    /** Deletes all the patterns at once, so the pattern list is reloaded only once. */
    suspend fun deletePatterns(ids: List<Long>) {
        if (ids.isEmpty()) return
        database.patternDao().deleteByIds(ids)
    }
}
