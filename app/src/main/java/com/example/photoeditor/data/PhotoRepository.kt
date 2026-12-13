package com.example.photoeditor.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.photoeditor.model.Photo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale

class PhotoRepository(private val context: Context) {

    private val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    private val folder = "Pictures/PhotoApp"

    suspend fun getPhotos(): List<Photo> = withContext(Dispatchers.IO) {
        val photos = mutableListOf<Photo>()
        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_ADDED
        )

        val selection: String?
        val args: Array<String>?
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            selection = "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
            args = arrayOf("$folder%")
        } else {
            selection = null
            args = null
        }

        context.contentResolver.query(
            collection, projection, selection, args,
            "${MediaStore.Images.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                photos += Photo(
                    id = id,
                    uri = ContentUris.withAppendedId(collection, id),
                    name = cursor.getString(nameCol),
                    dateAdded = cursor.getLong(dateCol)
                )
            }
        }
        photos
    }

    fun newPhotoValues(): ContentValues {
        val name = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
            .format(System.currentTimeMillis())
        return ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "IMG_$name.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, folder)
            }
        }
    }

    private fun newEditedPhotoValues(): ContentValues {
        val name = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
            .format(System.currentTimeMillis())

        return ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "EDIT_$name.jpg")
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, folder)
            }
        }
    }

    suspend fun saveEditedBitmap(bitmap: Bitmap): Uri =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val values = newEditedPhotoValues()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.put(MediaStore.Images.Media.IS_PENDING, 1)
            }

            val uri = resolver.insert(collection, values)
                ?: throw IOException("Не вдалося створити файл")
            try {
                val output = resolver.openOutputStream(uri)
                    ?: throw IOException("Не вдалося відкрити файл")
                output.use {
                    val saved = bitmap.compress(
                        Bitmap.CompressFormat.JPEG,
                        95,
                        it
                    )
                    if (!saved) {
                        throw IOException("Не вдалося записати фотографію")
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val completedValues = ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                    }
                    resolver.update(
                        uri,
                        completedValues,
                        null,
                        null
                    )
                }
                uri
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        }

    suspend fun deletePhoto(photo: Photo): Boolean = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.delete(photo.uri, null, null) > 0
        } catch (e: SecurityException) {
            false
        }
    }
}