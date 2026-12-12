package com.example.photoeditor.data.remote

import com.google.gson.annotations.SerializedName

/** Відповідь сервера з даними про копію фотографії. */
data class CloudPhotoDto(
    val id: Long,
    @SerializedName("media_id") val mediaId: Long,
    val name: String,
    @SerializedName("date_added") val dateAdded: Long,
    @SerializedName("size_bytes") val sizeBytes: Long,
    @SerializedName("is_favorite") val isFavorite: Boolean,
    val description: String
)

data class CloudPhotoPage(
    val total: Int,
    val items: List<CloudPhotoDto>
)

/** Тіло PATCH-запиту: передаються лише змінені поля. */
data class PhotoUpdateDto(
    @SerializedName("is_favorite") val isFavorite: Boolean? = null,
    val description: String? = null
)
