package com.example.photoeditor.data.remote

import com.example.photoeditor.BuildConfig
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/** Створює єдиний екземпляр PhotoApi з потрібними заголовками. */
object ApiClient {

    fun create(deviceId: String): PhotoApi {
        // Кожен запит отримує API-ключ та ідентифікатор пристрою
        val headers = Interceptor { chain ->
            chain.proceed(
                chain.request().newBuilder()
                    .header("X-Api-Key", BuildConfig.API_KEY)
                    .header("X-Device-Id", deviceId)
                    .build()
            )
        }
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
            else HttpLoggingInterceptor.Level.NONE
        }
        val client = OkHttpClient.Builder()
            .addInterceptor(headers)
            .addInterceptor(logging)
            .connectTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(BuildConfig.SERVER_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(PhotoApi::class.java)
    }
}
