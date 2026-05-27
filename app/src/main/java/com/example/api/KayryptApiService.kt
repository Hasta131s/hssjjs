package com.example.api

import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.*
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit

// --- Data Models ---

data class HealthResponse(
    val status: String,
    val timestamp: String,
    val keys_loaded: Int? = 0
)

data class CreateKeyRequest(
    val name: String,
    val expiry_hours: Float
)

data class CreateKeyResponse(
    val success: Boolean,
    val name: String? = null,
    val key: String? = null,
    val expires_at: String? = null,
    val message: String? = null
)

data class VerifyResponse(
    val valid: Boolean = false,
    val name: String? = null,
    val key: String? = null,
    val expires_at: String? = null,
    val message: String? = null
)

data class KeyItem(
    val key: String,
    val created_at: String,
    val expires_at: String,
    val is_valid: Boolean
)

data class ListResponse(
    val name: String? = null,
    val total: Int? = 0,
    val keys: List<KeyItem>? = null
)

data class ActivityItem(
    val ip: String? = null,
    val action: String? = null,
    val name: String? = null,
    val time: Long? = 0L
)

data class IpsResponse(
    val total_requests: Int = 0,
    val unique_ips: Int = 0,
    val recent_activity: List<ActivityItem>? = null,
    val ip_statistics: Map<String, Int>? = null
)

data class StatsResponse(
    val total_keys: Int = 0,
    val active_keys: Int = 0,
    val expired_keys: Int = 0,
    val total_names: Int = 0,
    val unique_ips: Int = 0,
    val total_requests: Int = 0
)

data class DeleteResponse(
    val success: Boolean,
    val message: String? = null
)

// --- Retrofit Interface ---

interface KayryptApi {
    @GET("api.php")
    suspend fun getHealth(
        @Query("endpoint") endpoint: String = "health"
    ): HealthResponse

    @POST("api.php")
    suspend fun createKey(
        @Query("endpoint") endpoint: String = "create",
        @Body request: CreateKeyRequest
    ): CreateKeyResponse

    @GET("api.php")
    suspend fun verifyKey(
        @Query("endpoint") endpoint: String = "verify",
        @Query("name") name: String,
        @Query("key") key: String
    ): VerifyResponse

    @GET("api.php")
    suspend fun listKeys(
        @Query("endpoint") endpoint: String = "list",
        @Query("name") name: String
    ): ListResponse

    @GET("api.php")
    suspend fun getAllKeys(
        @Query("endpoint") endpoint: String = "all"
    ): Map<String, List<KeyItem>>

    @GET("api.php")
    suspend fun getStats(
        @Query("endpoint") endpoint: String = "stats"
    ): StatsResponse

    @GET("api.php")
    suspend fun getIps(
        @Query("endpoint") endpoint: String = "ips"
    ): IpsResponse

    @DELETE("api.php")
    suspend fun deleteKey(
        @Query("endpoint") endpoint: String = "delete",
        @Query("name") name: String,
        @Query("key") key: String
    ): DeleteResponse
}

// --- Retrofit Client Singleton ---

object RetrofitClient {
    private const val BASE_URL = "http://bosforlab.online/"

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    val apiService: KayryptApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(KayryptApi::class.java)
    }
}
