package com.talkietalkie.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TalkDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttempt(attempt: AttemptEntity)

    @Update
    suspend fun updateAttempt(attempt: AttemptEntity)

    @Insert
    suspend fun insertMistake(mistake: MistakeEntity): Long

    @Query("UPDATE mistakes SET mastered = :mastered WHERE id = :mistakeId")
    suspend fun setMistakeMastered(mistakeId: Long, mastered: Boolean)

    @Transaction
    @Query("SELECT * FROM attempts WHERE endedAt IS NOT NULL ORDER BY startedAt DESC")
    fun observeCompletedAttempts(): Flow<List<AttemptWithMistakes>>

    @Transaction
    @Query("SELECT * FROM attempts WHERE id = :attemptId")
    fun observeAttempt(attemptId: String): Flow<AttemptWithMistakes?>

    @Transaction
    @Query("SELECT * FROM attempts WHERE id = :attemptId")
    suspend fun getAttempt(attemptId: String): AttemptWithMistakes?

    @Query("SELECT * FROM mistakes WHERE mastered = 0 ORDER BY createdAt DESC")
    fun observeUnmasteredMistakes(): Flow<List<MistakeEntity>>

    @Query("DELETE FROM attempts WHERE id = :attemptId")
    suspend fun deleteAttempt(attemptId: String)
}
