package com.example.photoeditor.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "photo_meta")
data class PhotoMetaEntity(
    @PrimaryKey val mediaId: Long,
    val isFavorite: Boolean = false,
    val description: String = ""
)