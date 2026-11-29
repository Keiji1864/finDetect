package com.ghostteam.findetect.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.ghostteam.findetect.data.local.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query(
        """SELECT * FROM categories
            WHERE isIncome = :isIncome AND isArchived = 0
            ORDER BY `key`, id""",
    )
    fun observeAvailable(isIncome: Boolean): Flow<List<CategoryEntity>>

    @Query(
        """SELECT t.categoryId, COUNT(*) AS usageCount
            FROM transactions AS t
            INNER JOIN categories AS c ON c.id = t.categoryId
            WHERE t.deletedAt IS NULL AND c.isIncome = :isIncome AND c.isArchived = 0
            GROUP BY t.categoryId""",
    )
    fun observeUsageCounts(isIncome: Boolean): Flow<List<CategoryUsageCount>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(entities: List<CategoryEntity>)

    @Upsert
    suspend fun upsertAll(entities: List<CategoryEntity>)
}

data class CategoryUsageCount(val categoryId: String, val usageCount: Long)
