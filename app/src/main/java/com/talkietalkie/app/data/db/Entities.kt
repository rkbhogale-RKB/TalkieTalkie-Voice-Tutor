package com.talkietalkie.app.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "attempts")
data class AttemptEntity(
    @PrimaryKey val id: String,
    val lessonId: String,
    val title: String,
    val mode: String, // "free_talk", "lesson", "roleplay"
    val helpLanguage: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val durationSeconds: Int = 0,
    val learnerTurns: Int = 0,
    val goalCompleted: Boolean? = null,
    val score: Int? = null,
    val phrasesUsedJson: String = "[]",
    val targetPhrasesJson: String = "[]",
    val strength: String? = null
)

@Entity(
    tableName = "mistakes",
    foreignKeys = [
        ForeignKey(
            entity = AttemptEntity::class,
            parentColumns = ["id"],
            childColumns = ["attemptId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("attemptId")]
)
data class MistakeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val attemptId: String,
    val said: String,
    val better: String,
    val type: String,
    val hint: String,
    val createdAt: Long = System.currentTimeMillis(),
    val mastered: Boolean = false
)

data class AttemptWithMistakes(
    @Embedded val attempt: AttemptEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "attemptId"
    )
    val mistakes: List<MistakeEntity>
)
