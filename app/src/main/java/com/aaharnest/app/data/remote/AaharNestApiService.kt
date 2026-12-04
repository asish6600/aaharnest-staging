package com.aaharnest.app.data.remote

import android.content.Context
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@Serializable
data class ApiHealthResponse(
    val status: String = "ok",
    val env: String = "",
    val mongo: Boolean = false
)

@Serializable
data class ApiCsrfResponse(
    val ok: Boolean = false
)

@Serializable
data class ApiEmailRequest(
    val email: String
)

@Serializable
data class ApiAuthCheckResponse(
    val exists: Boolean = false,
    @SerialName("has_password") val hasPassword: Boolean = false
)

@Serializable
data class ApiLoginRequest(
    val email: String,
    val password: String
)

@Serializable
data class ApiOtpVerifyRequest(
    val email: String,
    val code: String,
    val name: String? = null
)

@Serializable
data class ApiPasswordResetRequest(
    val email: String,
    val code: String,
    @SerialName("new_password") val newPassword: String
)

@Serializable
data class ApiBasicResponse(
    val ok: Boolean = true,
    val message: String = "",
    val detail: String = ""
)

@Serializable
data class ApiUserDto(
    val id: String = "",
    val email: String = "",
    @SerialName("display_name") val displayName: String = "",
    val name: String = "",
    val mobile: String = "",
    val city: String = "",
    val role: String = "customer",
    @SerialName("email_verified") val emailVerified: Boolean = false,
    @SerialName("mobile_verified") val mobileVerified: Boolean = false
)

@Serializable
data class ApiUserEnvelope(
    val user: ApiUserDto? = null,
    val ok: Boolean = true,
    val message: String = ""
)

@Serializable
data class ApiChatCustomerDto(
    val name: String = "",
    val email: String = "",
    val phone: String = ""
)

@Serializable
data class ApiChatStartRequest(
    val name: String,
    val email: String,
    val phone: String,
    val lang: String = "en",
    val consent: Boolean = true
)

@Serializable
data class ApiChatMessageRequest(
    val text: String,
    val lang: String? = null
)

@Serializable
data class ApiChatTicketDto(
    @SerialName("ticket_number") val ticketNumber: String = "",
    val category: String = "",
    val status: String = "",
    val summary: String = "",
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class ApiChatOrderSummaryDto(
    @SerialName("order_number") val orderNumber: String = "",
    val status: String = "",
    val eta: String = "",
    @SerialName("grand_total") val grandTotal: Int = 0
)

@Serializable
data class ApiChatRecommendedProductDto(
    val slug: String = "",
    val name: String = "",
    @SerialName("pack_size") val packSize: String = "",
    val price: Int? = null,
    val mrp: Int? = null,
    @SerialName("in_stock") val inStock: Boolean? = null,
    val image: String = "",
    val reason: String = ""
)

@Serializable
data class ApiChatRecommendedRecipeDto(
    val slug: String = "",
    val title: String = "",
    @SerialName("meal_category") val mealCategory: String = "",
    val minutes: Int? = null,
    val summary: String = ""
)

@Serializable
data class ApiChatMessageDto(
    val role: String = "assistant",
    val text: String = "",
    val at: String = "",
    @SerialName("ticket_number") val ticketNumber: String? = null,
    @SerialName("recommended_products") val recommendedProducts: List<ApiChatRecommendedProductDto> = emptyList(),
    @SerialName("recommended_recipes") val recommendedRecipes: List<ApiChatRecommendedRecipeDto> = emptyList()
)

@Serializable
data class ApiChatStartResponse(
    @SerialName("chat_id") val chatId: String = "",
    val customer: ApiChatCustomerDto = ApiChatCustomerDto(),
    val lang: String = "en",
    val messages: List<ApiChatMessageDto> = emptyList(),
    val suggestions: List<String> = emptyList()
)

@Serializable
data class ApiChatGetResponse(
    @SerialName("chat_id") val chatId: String = "",
    val customer: ApiChatCustomerDto = ApiChatCustomerDto(),
    val lang: String = "en",
    val messages: List<ApiChatMessageDto> = emptyList()
)

@Serializable
data class ApiChatMessageResponse(
    val reply: String = "",
    val intent: String = "GENERAL",
    val lang: String = "en",
    val ticket: ApiChatTicketDto? = null,
    val orders: List<ApiChatOrderSummaryDto> = emptyList(),
    @SerialName("recommended_products") val recommendedProducts: List<ApiChatRecommendedProductDto> = emptyList(),
    @SerialName("recommended_recipes") val recommendedRecipes: List<ApiChatRecommendedRecipeDto> = emptyList()
)

@Serializable
data class ApiTicketLookupResponse(
    val ticket: ApiChatTicketDto? = null
)

@Serializable
data class ApiFarmerDto(
    val id: String = "",
    val name: String = "",
    val region: String = "",
    val district: String = "",
    val crop: String = "",
    val story: String = "",
    val image: String = "",
    val grows: String = "",
    @SerialName("how_we_work") val howWeWork: String = "",
    val demo: Boolean = false
)

@Serializable
data class ApiFarmersResponse(
    val farmers: List<ApiFarmerDto> = emptyList()
)

@Serializable
data class ApiDeviceTokenRequest(
    val token: String,
    val platform: String = "android",
    val language: String = "en",
    @SerialName("allow_offers") val allowOffers: Boolean = true,
    @SerialName("allow_orders") val allowOrders: Boolean = true,
    @SerialName("allow_new_products") val allowNewProducts: Boolean = true,
    @SerialName("guest_id") val guestId: String = ""
)

@Serializable
data class ApiDeviceTokenDeleteRequest(
    val token: String
)

/**
 * Retrofit contract matching the live AaharNest FastAPI OpenAPI 3.1.0 specification.
 * Authentication uses HttpOnly session cookies plus double-submit CSRF protection
 * (`an_csrf` cookie paired with `X-CSRF-Token` header). No JWTs or client secrets exist.
 */
interface AaharNestApiService {

    @GET("api/health")
    suspend fun health(): retrofit2.Response<ApiHealthResponse>

    @GET("api/csrf")
    suspend fun csrf(): retrofit2.Response<ApiCsrfResponse>

    @POST("api/auth/check")
    suspend fun checkEmail(@Body body: ApiEmailRequest): retrofit2.Response<ApiAuthCheckResponse>

    @POST("api/auth/otp/request")
    suspend fun requestOtp(@Body body: ApiEmailRequest): retrofit2.Response<ApiBasicResponse>

    @POST("api/auth/otp/verify")
    suspend fun verifyOtp(@Body body: ApiOtpVerifyRequest): retrofit2.Response<ApiUserEnvelope>

    @POST("api/auth/login")
    suspend fun login(@Body body: ApiLoginRequest): retrofit2.Response<ApiUserEnvelope>

    @GET("api/auth/me")
    suspend fun me(): retrofit2.Response<ApiUserEnvelope>

    @POST("api/auth/logout")
    suspend fun logout(): retrofit2.Response<ApiBasicResponse>

    @POST("api/auth/logout-all")
    suspend fun logoutAll(): retrofit2.Response<ApiBasicResponse>

    @POST("api/auth/password/forgot")
    suspend fun forgotPassword(@Body body: ApiEmailRequest): retrofit2.Response<ApiBasicResponse>

    @POST("api/auth/password/reset")
    suspend fun resetPassword(@Body body: ApiPasswordResetRequest): retrofit2.Response<ApiBasicResponse>

    // Nesti AI assistant (matching backend/support_bot.py)
    @POST("api/support/chat/start")
    suspend fun startSupportChat(@Body body: ApiChatStartRequest): retrofit2.Response<ApiChatStartResponse>

    @GET("api/support/chat/{chatId}")
    suspend fun getSupportChat(@Path("chatId") chatId: String): retrofit2.Response<ApiChatGetResponse>

    @POST("api/support/chat/{chatId}/message")
    suspend fun sendSupportChatMessage(
        @Path("chatId") chatId: String,
        @Body body: ApiChatMessageRequest
    ): retrofit2.Response<ApiChatMessageResponse>

    @GET("api/support/tickets/{ticketNumber}")
    suspend fun lookupSupportTicket(
        @Path("ticketNumber") ticketNumber: String,
        @Query("chat_id") chatId: String
    ): retrofit2.Response<ApiTicketLookupResponse>

    // Farmer stories & heritage (matching backend/routes.py)
    @GET("api/farmers")
    suspend fun listFarmers(): retrofit2.Response<ApiFarmersResponse>

    // Push notifications device token lifecycle (requires Firebase + backend PR)
    @POST("api/notifications/device-token")
    suspend fun registerDeviceToken(@Body body: ApiDeviceTokenRequest): retrofit2.Response<ApiBasicResponse>

    @HTTP(method = "DELETE", path = "api/notifications/device-token", hasBody = true)
    suspend fun unregisterDeviceToken(@Body body: ApiDeviceTokenDeleteRequest): retrofit2.Response<ApiBasicResponse>
}

class AaharNestApiClient private constructor(context: Context) {

    val cookieStore = SecureCookieStore(context.applicationContext)

    private val csrfLock = Any()

    // Dedicated lightweight client without the mutating CSRF interceptor to fetch GET /api/csrf cleanly.
    private val csrfBootstrapClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieStore)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private fun fetchFreshCsrfToken(requestUrl: HttpUrl): String? {
        synchronized(csrfLock) {
            val csrfUrl = requestUrl.newBuilder()
                .encodedPath("/api/csrf")
                .query(null)
                .fragment(null)
                .build()
            val csrfRequest = Request.Builder()
                .url(csrfUrl)
                .get()
                .build()
            runCatching {
                csrfBootstrapClient.newCall(csrfRequest).execute().use { /* CookieJar persists an_csrf */ }
            }
            return cookieStore.getCookieValue(requestUrl, CSRF_COOKIE_NAME)
        }
    }

    private val csrfInterceptor = object : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val original = chain.request()
            val method = original.method.uppercase()
            if (method !in MUTATING_METHODS) {
                return chain.proceed(original)
            }

            val currentToken = cookieStore.getCookieValue(original.url, CSRF_COOKIE_NAME)
                ?: fetchFreshCsrfToken(original.url)

            val requestWithCsrf = if (!currentToken.isNullOrEmpty()) {
                original.newBuilder()
                    .header(CSRF_HEADER_NAME, currentToken)
                    .build()
            } else {
                original
            }

            val response: Response = chain.proceed(requestWithCsrf)
            if (response.code == 403) {
                val refreshedToken = fetchFreshCsrfToken(original.url)
                if (!refreshedToken.isNullOrEmpty()) {
                    response.close()
                    val retriedRequest = original.newBuilder()
                        .header(CSRF_HEADER_NAME, refreshedToken)
                        .build()
                    return chain.proceed(retriedRequest)
                }
            }
            return response
        }
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieStore)
        .addInterceptor(csrfInterceptor)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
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

    companion object {
        const val CSRF_COOKIE_NAME = "an_csrf"
        const val CSRF_HEADER_NAME = "X-CSRF-Token"
        private val MUTATING_METHODS = setOf("POST", "PUT", "PATCH", "DELETE")

        @Volatile
        private var instance: AaharNestApiClient? = null

        fun getInstance(context: Context): AaharNestApiClient =
            instance ?: synchronized(this) {
                instance ?: AaharNestApiClient(context.applicationContext).also { instance = it }
            }

        private val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

        /**
         * Parses FastAPI `detail` (string or Pydantic validation array) and `message` fields cleanly.
         */
        fun parseErrorMessage(rawError: String?, httpCode: Int, fallback: String): String {
            val parsedDetail = if (!rawError.isNullOrBlank()) {
                runCatching {
                    val element = json.parseToJsonElement(rawError)
                    if (element is JsonObject) {
                        val detail = element["detail"]
                        when (detail) {
                            is JsonPrimitive -> detail.content
                            is JsonArray -> detail.mapNotNull { item ->
                                runCatching { item.jsonObject["msg"]?.jsonPrimitive?.content }.getOrNull()
                            }.joinToString(" ")
                            else -> (element["message"] as? JsonPrimitive)?.content
                        }
                    } else null
                }.getOrNull()
            } else null

            if (!parsedDetail.isNullOrBlank()) return parsedDetail

            return when (httpCode) {
                401 -> "Your session has expired or your credentials are incorrect."
                403 -> "Security verification failed. Please try again."
                422 -> "Please check your email, 6-digit code, or password format."
                429 -> "Too many requests. Please wait a moment before trying again."
                502, 503, 504 -> "The AaharNest server is waking up or temporarily unavailable. Please try again in a few seconds."
                else -> fallback
            }
        }
    }
}
