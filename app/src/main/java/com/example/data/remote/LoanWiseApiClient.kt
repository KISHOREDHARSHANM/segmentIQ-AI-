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
data class LoanHealthResponse(
    val status: String = "",
    val engine: String = "",
    val dataset_records: Int = 0
)

@JsonClass(generateAdapter = false)
data class RemoteMetricsDto(
    val model_name: String = "",
    val accuracy: Double = 0.0,
    val precision: Double = 0.0,
    val recall: Double = 0.0,
    val f1_score: Double = 0.0,
    val roc_auc: Double = 0.0
)

@JsonClass(generateAdapter = false)
data class RemoteModelsSummaryDto(
    val total_records: Int = 0,
    val train_records: Int = 0,
    val test_records: Int = 0,
    val missing_values_imputed: Int = 0,
    val models: List<RemoteMetricsDto> = emptyList()
)

@JsonClass(generateAdapter = false)
data class RemotePredictRequest(
    val applicant_label: String,
    val annual_income: Double,
    val requested_loan_amount: Double,
    val loan_term_months: Int,
    val credit_history: Int,
    val existing_monthly_debt: Double,
    val employment_type: String,
    val property_ownership: String,
    val model_type: String
)

@JsonClass(generateAdapter = false)
data class RemotePredictResponse(
    val model_used: String = "",
    val risk_probability: Double = 0.0,
    val risk_score_100: Int = 0,
    val risk_band: String = "",
    val debt_to_income_ratio: Double = 0.0,
    val loan_to_income_ratio: Double = 0.0
)

interface LoanWiseFastApiService {
    @GET("health")
    suspend fun health(): LoanHealthResponse

    @GET("api/v1/models")
    suspend fun getModels(): RemoteModelsSummaryDto

    @POST("api/v1/predict")
    suspend fun predict(@Body req: RemotePredictRequest): RemotePredictResponse
}

object LoanWiseApiClient {
    private val moshi by lazy { Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build() }
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun create(baseUrl: String): LoanWiseFastApiService {
        val normalized = baseUrl.trim().let { if (it.endsWith("/")) it else "$it/" }
        require(normalized.startsWith("http://") || normalized.startsWith("https://")) {
            "Backend URL must start with http:// or https://"
        }
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(LoanWiseFastApiService::class.java)
    }
}
