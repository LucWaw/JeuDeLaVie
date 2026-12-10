package kmp.project.gameoflife.domain.usecase

import kmp.project.gameoflife.data.repository.service.PatternRepository

class DeletePattern(
    private val repo: PatternRepository,
) {
    suspend fun invoke(ids: List<Long>) {
        repo.deletePatterns(ids)
    }
}
