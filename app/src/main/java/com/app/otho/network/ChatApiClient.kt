package com.app.otho.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

data class ChatRequest(
    val message: String,
    val imageBase64: String? = null,
    val chatId: String? = null,
    val userEmail: String? = null,
    val aiId: String? = null,
    val userToken: String? = null,
    val language: String? = null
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

data class ConversationDto(
    val id: String,
    val userEmail: String? = null,
    val title: String,
    val isPinned: Boolean = false,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

data class MessageDto(
    val id: String? = null,
    val conversationId: String,
    val isUser: Boolean,
    val text: String? = null,
    val imageUrl: String? = null,
    val timestamp: String? = null
)

data class LibraryFileDto(
    val id: String,
    val userEmail: String? = null,
    val folderId: String? = null,
    val name: String,
    val fileType: String,
    val fileSize: String,
    val fileUrl: String,
    val storageKey: String? = null,
    val badgeText: String? = null,
    val createdAt: String? = null
)

data class LibraryFileUploadRequest(
    val userEmail: String,
    val name: String,
    val fileType: String,
    val fileSize: String,
    val fileBase64: String,
    val folderId: String? = null,
    val badgeText: String? = null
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

data class UpdateChatRequest(
    val title: String? = null,
    val isPinned: Boolean? = null,
    val userEmail: String? = null
)

data class TranscribeRequest(
    val audioBase64: String,
    val mimeType: String = "audio/3gp"
)

data class TranscribeResponse(
    val text: String?
)

data class DeleteAccountRequest(
    val email: String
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
    val user: AuthUser? = null,
    val token: String? = null
)

data class CheckEmailResponse(
    val exists: Boolean
)

data class SimpleResponse(
    val success: Boolean,
    val message: String? = null
)

data class SendOtpRequest(
    val email: String
)

data class VerifyOtpRequest(
    val email: String,
    val token: String
)

data class VerifyOtpResponse(
    val success: Boolean,
    val message: String? = null,
    val user: AuthUser? = null,
    val token: String? = null,
    val isNewUser: Boolean? = null
)

interface OthoApiService {
    @POST("chat/message")
    suspend fun sendMessage(@Body request: ChatRequest): ChatResponse

    @GET("chat/conversations")
    suspend fun getConversations(@Query("userEmail") userEmail: String): List<ConversationDto>

    @GET("chat/{id}/messages")
    suspend fun getMessages(@Path("id") chatId: String): List<MessageDto>

    @DELETE("chat/{id}")
    suspend fun deleteChat(@Path("id") chatId: String): retrofit2.Response<Void>

    @PATCH("chat/{id}")
    suspend fun updateChat(@Path("id") chatId: String, @Body request: UpdateChatRequest): SimpleResponse

    @DELETE("chat/all/history")
    suspend fun clearHistory(): retrofit2.Response<Void>

    @GET("library/files")
    suspend fun getLibraryFiles(@Query("userEmail") userEmail: String): List<LibraryFileDto>

    @POST("library/upload")
    suspend fun uploadLibraryFile(@Body request: LibraryFileUploadRequest): LibraryFileDto

    @DELETE("library/files/{id}")
    suspend fun deleteLibraryFile(@Path("id") fileId: String): SimpleResponse

    @POST("auth/check-email")
    suspend fun checkEmail(@Body request: AuthRequest): CheckEmailResponse

    @POST("auth/send-otp")
    suspend fun sendOtp(@Body request: SendOtpRequest): SimpleResponse

    @POST("auth/verify-otp")
    suspend fun verifyOtp(@Body request: VerifyOtpRequest): VerifyOtpResponse

    @POST("auth/register")
    suspend fun register(@Body request: AuthRequest): AuthResponse

    @POST("auth/login")
    suspend fun login(@Body request: AuthRequest): AuthResponse

    @POST("auth/google")
    suspend fun googleAuth(@Body request: AuthRequest): AuthResponse

    @POST("auth/update-profile")
    suspend fun updateProfile(@Body request: UpdateProfileRequest): AuthResponse

    @POST("audio/transcribe")
    suspend fun transcribeAudio(@Body request: TranscribeRequest): TranscribeResponse

    @POST("auth/delete-account")
    suspend fun deleteAccount(@Body request: DeleteAccountRequest): SimpleResponse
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
    suspend fun sendChatMessage(userMessage: String, imageBase64: String? = null, chatId: String? = null, userEmail: String? = null, aiId: String? = null, userToken: String? = null, language: String? = null): ChatResponse {
        return withContext(Dispatchers.IO) {
            val response = RetrofitClient.apiService.sendMessage(ChatRequest(userMessage, imageBase64, chatId, userEmail, aiId, userToken, language))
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

    suspend fun transcribeAudioWithWhisper(audioBase64: String): String? {
        return withContext(Dispatchers.IO) {
            try {
                val res = RetrofitClient.apiService.transcribeAudio(TranscribeRequest(audioBase64 = audioBase64))
                res.text?.takeIf { it.isNotBlank() }
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun getConversations(userEmail: String): List<ConversationDto> {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.getConversations(userEmail)
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    suspend fun getMessages(chatId: String): List<MessageDto> {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.getMessages(chatId)
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    suspend fun deleteChat(chatId: String) {
        withContext(Dispatchers.IO) {
            try { RetrofitClient.apiService.deleteChat(chatId) } catch (_: Exception) {}
        }
    }

    suspend fun updateChat(chatId: String, title: String? = null, isPinned: Boolean? = null, userEmail: String? = null): Pair<Boolean, String?> {
        return withContext(Dispatchers.IO) {
            try {
                val request = UpdateChatRequest(title = title, isPinned = isPinned, userEmail = userEmail)
                val res = RetrofitClient.apiService.updateChat(chatId, request)
                Pair(res.success, res.message)
            } catch (e: Exception) {
                Pair(false, e.message ?: "Erro de conexão")
            }
        }
    }

    suspend fun clearHistory(userEmail: String? = null) {
        withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.clearHistory()
            } catch (_: Exception) {}
        }
    }

    suspend fun getLibraryFiles(userEmail: String): List<LibraryFileDto> {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.getLibraryFiles(userEmail)
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    suspend fun uploadLibraryFile(userEmail: String, name: String, fileType: String, fileSize: String, fileBase64: String, folderId: String? = null, badgeText: String? = null): LibraryFileDto? {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.uploadLibraryFile(LibraryFileUploadRequest(userEmail, name, fileType, fileSize, fileBase64, folderId, badgeText))
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun deleteLibraryFile(fileId: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val res = RetrofitClient.apiService.deleteLibraryFile(fileId)
                res.success
            } catch (_: Exception) {
                false
            }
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

    suspend fun sendOtp(email: String): SimpleResponse {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.sendOtp(SendOtpRequest(email))
            } catch (e: Exception) {
                SimpleResponse(success = false, message = "Erro de conexão ao enviar código.")
            }
        }
    }

    suspend fun verifyOtp(email: String, code: String): VerifyOtpResponse {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.verifyOtp(VerifyOtpRequest(email, code))
            } catch (e: Exception) {
                VerifyOtpResponse(success = false, message = "Erro de conexão ao verificar código.")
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

    suspend fun deleteAccount(email: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val res = RetrofitClient.apiService.deleteAccount(DeleteAccountRequest(email))
                res.success
            } catch (_: Exception) {
                false
            }
        }
    }
}
