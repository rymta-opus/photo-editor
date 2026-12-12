package com.example.photoeditor.data

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings
import com.example.photoeditor.data.remote.ApiClient
import com.example.photoeditor.data.remote.CloudPhotoDto
import com.example.photoeditor.data.remote.PhotoApi
import com.example.photoeditor.data.remote.PhotoUpdateDto
import com.example.photoeditor.model.Photo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.io.IOException

/** Робота з сервером: резервне копіювання та синхронізація позначок. */
class CloudRepository(private val context: Context) {

    @SuppressLint("HardwareIds")
    private val deviceId: String =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown-device"

    private val api: PhotoApi = ApiClient.create(deviceId)

    /** Завантажує файл фотографії на сервер. */
    suspend fun upload(photo: Photo): Result<CloudPhotoDto> = call {
        val bytes = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(photo.uri)?.use { it.readBytes() }
        } ?: throw IllegalStateException("Не вдалося прочитати файл")

        val text = "text/plain".toMediaType()
        val filePart = MultipartBody.Part.createFormData(
            "file", photo.name, bytes.toRequestBody("image/jpeg".toMediaType())
        )
        api.upload(
            filePart,
            photo.id.toString().toRequestBody(text),
            photo.name.toRequestBody(text),
            photo.dateAdded.toString().toRequestBody(text)
        )
    }

    /** Повертає відповідність mediaId -> id запису на сервері. */
    suspend fun cloudIds(): Result<Map<Long, Long>> = call {
        api.list().items.associate { it.mediaId to it.id }
    }

    suspend fun syncMeta(remoteId: Long, isFavorite: Boolean, description: String): Result<CloudPhotoDto> =
        call { api.update(remoteId, PhotoUpdateDto(isFavorite, description)) }

    suspend fun delete(remoteId: Long): Result<Unit> = call {
        val response = api.delete(remoteId)
        if (!response.isSuccessful && response.code() != 404) throw HttpException(response)
    }

    /** Перетворює мережеві винятки на зрозумілі повідомлення. */
    private suspend fun <T> call(block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: HttpException) {
            Result.failure(IOException(
                when (e.code()) {
                    401 -> "Помилка авторизації на сервері"
                    413 -> "Файл завеликий для сервера"
                    415 -> "Непідтримуваний формат файлу"
                    else -> "Помилка сервера (${e.code()})"
                }
            ))
        } catch (e: IOException) {
            Result.failure(IOException("Сервер недоступний. Перевірте з'єднання"))
        } catch (e: IllegalStateException) {
            Result.failure(e)
        }
}
