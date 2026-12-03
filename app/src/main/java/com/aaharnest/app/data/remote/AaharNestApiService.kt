package com.aaharnest.app.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

@Serializable
data class ApiHealthResponse(
    val status: String = "ok"
)

@Serializable
data class ApiLoginRequest(
    val email: String,
    val password: String
)

@Serializable
data class ApiLoginResponse(
    @SerialName("access_token") val accessToken: String,
    val email: String,
    val name: String = "",
    val role: String = "customer"
)

@Serializable
data class ApiCreateOrderItem(
    @SerialName("product_slug") val productSlug: String,
    @SerialName("pack_size") val packSize: String,
    @SerialName("unit_price") val unitPrice: Int,
    val quantity: Int
)

@Serializable
data class ApiCreateOrderRequest(
    val items: List<ApiCreateOrderItem>,
    @SerialName("payment_method") val paymentMethod: String,
    @SerialName("recipient_name") val recipientName: String,
    val phone: String,
    val street: String,
    val city: String,
    val state: String,
    val pincode: String,
    @SerialName("box_discount") val boxDiscount: Int = 0
)

@Serializable
data class ApiOrderResponse(
    @SerialName("order_number") val orderNumber: String,
    val status: String,
    val total: Int
)

@Serializable
data class ApiRazorpayOrderRequest(
    @SerialName("amount_inr") val amountInr: Int,
    val receipt: String
)

@Serializable
data class ApiRazorpayOrderResponse(
    @SerialName("razorpay_order_id") val razorpayOrderId: String,
    @SerialName("key_id") val keyId: String,
    val amount: Int,
    val currency: String = "INR"
)

@Serializable
data class ApiRazorpayVerifyRequest(
    @SerialName("razorpay_order_id") val razorpayOrderId: String,
    @SerialName("razorpay_payment_id") val razorpayPaymentId: String,
    @SerialName("razorpay_signature") val razorpaySignature: String
)

@Serializable
data class ApiVerifyResponse(
    val verified: Boolean,
    val message: String = ""
)

/**
 * Retrofit contract for the existing AaharNest FastAPI + MongoDB backend.
 * Zero provider secrets are stored in the Android APK — all Razorpay signatures,
 * AWS S3 media signing, Resend emails, and AI operations execute server-side.
 */
interface AaharNestApiService {

    @GET("api/health")
    suspend fun health(): Response<ApiHealthResponse>

    @POST("api/auth/login")
    suspend fun login(@Body body: ApiLoginRequest): Response<ApiLoginResponse>

    @POST("api/orders")
    suspend fun createOrder(
        @Header("Authorization") bearerToken: String,
        @Body body: ApiCreateOrderRequest
    ): Response<ApiOrderResponse>

    @POST("api/orders/{orderNumber}/cancel")
    suspend fun cancelOrder(
        @Header("Authorization") bearerToken: String,
        @Path("orderNumber") orderNumber: String
    ): Response<ApiOrderResponse>

    @POST("api/payments/razorpay/create-order")
    suspend fun createRazorpayOrder(
        @Header("Authorization") bearerToken: String,
        @Body body: ApiRazorpayOrderRequest
    ): Response<ApiRazorpayOrderResponse>

    @POST("api/payments/razorpay/verify")
    suspend fun verifyRazorpayPayment(
        @Header("Authorization") bearerToken: String,
        @Body body: ApiRazorpayVerifyRequest
    ): Response<ApiVerifyResponse>
}

object AaharNestApiClient {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    fun create(baseUrl: String): AaharNestApiService? {
        val normalized = baseUrl.trim()
        if (normalized.isEmpty()) return null
        val safeUrl = if (normalized.endsWith("/")) normalized else "$normalized/"
        return runCatching {
            Retrofit.Builder()
                .baseUrl(safeUrl)
                .client(okHttpClient)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(AaharNestApiService::class.java)
        }.getOrNull()
    }
}
