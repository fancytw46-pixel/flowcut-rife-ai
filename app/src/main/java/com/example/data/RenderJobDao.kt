package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RenderJobDao {
    @Query("SELECT * FROM render_jobs ORDER BY createdAtMs DESC")
    fun observeAll(): Flow<List<RenderJobEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(job: RenderJobEntity): Long

    @Query("UPDATE render_jobs SET galleryUri = :galleryUri WHERE id = :id")
    suspend fun updateGalleryUri(id: Long, galleryUri: String)

    @Query("DELETE FROM render_jobs WHERE id = :id")
    suspend fun deleteById(id: Long)
}
