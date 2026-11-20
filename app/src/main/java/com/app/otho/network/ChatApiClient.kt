package com.app.otho.network

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.net.ConnectException
import java.net.SocketTimeoutException

data class ChatRequest(val message: String)
data class ChatResponse(val reply: String?, val timestamp: String?)

interface OthoApiService {
    @POST("chat/message")
    suspend fun sendMessage(@Body request: ChatRequest): ChatResponse
}

object RetrofitClient {
    // Production URL on Render
    private const val BASE_URL = "https://othoapp.onrender.com/"

    val apiService: OthoApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OthoApiService::class.java)
    }
}

object ChatApiClient {
    private const val TAG = "ChatApiClient"

    suspend fun sendMessage(userMessage: String): String {
        return withContext(Dispatchers.IO) {
            try {
                val response = RetrofitClient.apiService.sendMessage(ChatRequest(userMessage))
                response.reply ?: "Resposta recebida do servidor."
            } catch (e: SocketTimeoutException) {
                Log.e(TAG, "Timeout connecting to backend", e)
                "O servidor demorou muito para responder. Por favor, tente novamente."
            } catch (e: ConnectException) {
                Log.e(TAG, "Connection refused", e)
                "Falha ao conectar com o backend Otho. Verifique se o servidor está rodando em http://localhost:3000."
            } catch (e: retrofit2.HttpException) {
                Log.e(TAG, "HTTP error: ${e.code()}", e)
                when (e.code()) {
                    401, 403 -> "Acesso não autorizado ao backend Otho."
                    404 -> "Endpoint do chat não encontrado no backend."
                    429 -> "Muitas requisições enviadas. Aguarde um instante."
                    500 -> "Erro interno no servidor backend Otho."
                    else -> "Erro no servidor backend (${e.code()})."
                }
            } catch (e: Exception) {
                Log.e(TAG, "Connection exception", e)
                "Não foi possível se comunicar com o servidor backend. (${e.localizedMessage ?: e.javaClass.simpleName})"
            }
        }
    }
}
