package com.example.photoeditor.data.remote

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/** Опис REST API сервера PhotoApp для Retrofit. */
interface PhotoApi {

    @Multipart
    @POST("api/photos")
    suspend fun upload(
        @Part file: MultipartBody.Part,
        @Part("media_id") mediaId: RequestBody,
        @Part("name") name: RequestBody,
        @Part("date_added") dateAdded: RequestBody
    ): CloudPhotoDto

    @GET("api/photos")
    suspend fun list(
        @Query("favorite") favorite: Boolean? = null,
        @Query("limit") limit: Int = 200
    ): CloudPhotoPage

    @PATCH("api/photos/{id}")
    suspend fun update(@Path("id") id: Long, @Body body: PhotoUpdateDto): CloudPhotoDto

    @DELETE("api/photos/{id}")
    suspend fun delete(@Path("id") id: Long): Response<Unit>
}
