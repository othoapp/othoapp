package com.app.otho.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

data class ChatRequest(
    val message: String,
    val imageBase64: String? = null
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

interface OthoApiService {
    @POST("chat/message")
    suspend fun sendMessage(@Body request: ChatRequest): ChatResponse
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
    suspend fun sendChatMessage(userMessage: String, imageBase64: String? = null): ChatResponse {
        return withContext(Dispatchers.IO) {
            val response = RetrofitClient.apiService.sendMessage(ChatRequest(userMessage, imageBase64))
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
}
