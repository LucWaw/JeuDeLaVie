package kmp.project.gameoflife.data.entity

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import kmp.project.gameoflife.domain.modele.PatternType

@Entity
data class Pattern(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val rle: String,
    val type: PatternType = PatternType.CUSTOM,
)
