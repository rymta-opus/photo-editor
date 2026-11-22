package com.example.photoeditor.model

import android.net.Uri

data class Photo(
    val id: Long,
    val uri: Uri,
    val name: String,
    val dateAdded: Long,
    val isFavorite: Boolean = false,
    val description: String = ""
)