package com.example.data.remote

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = false)
data class HealthResponse(
    val status: String = "",
    val engine: String = "",
    val version: String = ""
)

@JsonClass(generateAdapter = false)
data class RemoteClusterRequest(
    val dataset_name: String,
    val features: List<String>,
    val rows: List<List<Double>>,
    val k: Int,
    val normalize: Boolean = true
)

@JsonClass(generateAdapter = false)
data class RemoteElbowPoint(
    val k: Int,
    val inertia: Double,
    val silhouette_score: Double
)

@JsonClass(generateAdapter = false)
data class RemoteClusterResponse(
    val k: Int,
    val recommended_k: Int,
    val inertia: Double,
    val silhouette_score: Double,
    val iterations: Int,
    val labels: List<Int>,
    val centroids: List<Map<String, Double>>,
    val elbow_curve: List<RemoteElbowPoint>
)

interface FastApiMlService {
    @GET("health")
    suspend fun checkHealth(): HealthResponse

    @POST("api/v1/segment")
    suspend fun segment(@Body request: RemoteClusterRequest): RemoteClusterResponse
}

object FastApiClient {
    private val moshi: Moshi by lazy {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    }

    private val okHttp: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    fun create(baseUrl: String): FastApiMlService {
        val normalized = baseUrl.trim().let { if (it.endsWith("/")) it else "$it/" }
        require(normalized.startsWith("http://") || normalized.startsWith("https://")) {
            "Backend URL must start with http:// or https://"
        }
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(FastApiMlService::class.java)
    }
}
