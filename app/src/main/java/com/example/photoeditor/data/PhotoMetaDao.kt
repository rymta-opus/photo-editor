package com.example.photoeditor.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PhotoMetaDao {
    @Query("SELECT * FROM photo_meta")
    fun observeAll(): Flow<List<PhotoMetaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(meta: PhotoMetaEntity)

    @Query("DELETE FROM photo_meta WHERE mediaId = :id")
    suspend fun delete(id: Long)
}