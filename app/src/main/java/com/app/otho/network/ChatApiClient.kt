package com.app.otho.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

data class ChatRequest(
    val message: String,
    val imageBase64: String? = null,
    val chatId: String? = null,
    val userEmail: String? = null,
    val aiId: String? = null
)

data class ChatResponse(
    val reply: String?,
    val imageUrl: String? = null,
    val imageBase64: String? = null,
    val fileUrl: String? = null,
    val fileName: String? = null,
    val fileType: String? = null,
    val fileSize: String? = null,
    val type: String? = null,
    val timestamp: String? = null
)

data class AuthRequest(
    val email: String,
    val name: String? = null,
    val password: String? = null,
    val idToken: String? = null,
    val birthDate: String? = null
)

data class UpdateProfileRequest(
    val email: String,
    val name: String? = null,
    val birthDate: String? = null,
    val avatarUrl: String? = null
)

data class AuthUser(
    val id: String?,
    val auth_user_id: String?,
    val email: String?,
    val name: String?,
    val avatar_url: String?,
    val birth_date: String?
)

data class AuthResponse(
    val success: Boolean,
    val message: String? = null,
    val user: AuthUser? = null
)

data class CheckEmailResponse(
    val exists: Boolean
)

interface OthoApiService {
    @POST("chat/message")
    suspend fun sendMessage(@Body request: ChatRequest): ChatResponse

    @DELETE("chat/{id}")
    suspend fun deleteChat(@Path("id") chatId: String): retrofit2.Response<Void>

    @PATCH("chat/{id}")
    suspend fun updateChat(@Path("id") chatId: String, @Body body: Map<String, Any?>): retrofit2.Response<Void>

    @DELETE("chat/all/history")
    suspend fun clearHistory(): retrofit2.Response<Void>

    @POST("auth/check-email")
    suspend fun checkEmail(@Body request: AuthRequest): CheckEmailResponse

    @POST("auth/register")
    suspend fun register(@Body request: AuthRequest): AuthResponse

    @POST("auth/login")
    suspend fun login(@Body request: AuthRequest): AuthResponse

    @POST("auth/google")
    suspend fun googleAuth(@Body request: AuthRequest): AuthResponse

    @POST("auth/update-profile")
    suspend fun updateProfile(@Body request: UpdateProfileRequest): AuthResponse
}

object RetrofitClient {
    private const val BASE_URL = "https://othoapp.onrender.com/"

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    val apiService: OthoApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OthoApiService::class.java)
    }
}

object ChatApiClient {
    suspend fun sendChatMessage(userMessage: String, imageBase64: String? = null, chatId: String? = null, userEmail: String? = null, aiId: String? = null): ChatResponse {
        return withContext(Dispatchers.IO) {
            val response = RetrofitClient.apiService.sendMessage(ChatRequest(userMessage, imageBase64, chatId, userEmail, aiId))
            response
        }
    }

    suspend fun sendMessage(userMessage: String): String {
        val response = sendChatMessage(userMessage)
        val replyText = response.reply
        if (replyText.isNullOrBlank() && response.imageUrl.isNullOrBlank()) {
            throw IllegalStateException("Empty reply from server")
        }
        return replyText ?: "Imagem gerada com sucesso."
    }

    suspend fun deleteChat(chatId: String) {
        withContext(Dispatchers.IO) {
            try { RetrofitClient.apiService.deleteChat(chatId) } catch (_: Exception) {}
        }
    }

    suspend fun updateChat(chatId: String, title: String? = null, isPinned: Boolean? = null, userEmail: String? = null) {
        withContext(Dispatchers.IO) {
            try {
                val map = mutableMapOf<String, Any?>()
                if (title != null) map["title"] = title
                if (isPinned != null) map["isPinned"] = isPinned
                if (userEmail != null) map["userEmail"] = userEmail
                RetrofitClient.apiService.updateChat(chatId, map)
            } catch (_: Exception) {}
        }
    }

    suspend fun clearHistory() {
        withContext(Dispatchers.IO) {
            try { RetrofitClient.apiService.clearHistory() } catch (_: Exception) {}
        }
    }
}

object AuthApiClient {
    suspend fun checkEmail(email: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val res = RetrofitClient.apiService.checkEmail(AuthRequest(email))
                res.exists
            } catch (_: Exception) {
                false
            }
        }
    }

    suspend fun registerUser(email: String, name: String, password: String? = null, birthDate: String? = null): AuthResponse {
        return withContext(Dispatchers.IO) {
            RetrofitClient.apiService.register(AuthRequest(email, name, password, null, birthDate))
        }
    }

    suspend fun loginUser(email: String, password: String? = null): AuthResponse {
        return withContext(Dispatchers.IO) {
            RetrofitClient.apiService.login(AuthRequest(email, password = password))
        }
    }

    suspend fun googleAuth(email: String, name: String, idToken: String? = null, birthDate: String? = null): AuthResponse {
        return withContext(Dispatchers.IO) {
            RetrofitClient.apiService.googleAuth(AuthRequest(email, name, null, idToken, birthDate))
        }
    }

    suspend fun updateProfile(email: String, name: String? = null, birthDate: String? = null, avatarUrl: String? = null): AuthResponse {
        return withContext(Dispatchers.IO) {
            RetrofitClient.apiService.updateProfile(UpdateProfileRequest(email, name, birthDate, avatarUrl))
        }
    }
}
