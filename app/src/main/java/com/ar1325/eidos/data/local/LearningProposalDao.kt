package com.ar1325.eidos.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LearningProposalDao {
    @Query(
        "SELECT * FROM learning_proposals " +
            "WHERE (:status IS NULL OR status = :status) " +
            "ORDER BY createdAt DESC"
    )
    fun observe(status: String?): Flow<List<LearningProposalEntity>>

    @Query("SELECT * FROM learning_proposals WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): LearningProposalEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(proposal: LearningProposalEntity)

    @Query(
        "UPDATE learning_proposals SET status = :status, reviewedAt = :reviewedAt, " +
            "reviewNote = :reviewNote WHERE id = :id AND status = 'pending'"
    )
    suspend fun reviewPending(
        id: String,
        status: String,
        reviewedAt: Long,
        reviewNote: String?
    ): Int
}
