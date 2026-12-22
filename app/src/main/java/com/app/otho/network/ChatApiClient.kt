package com.app.otho.network

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.IOException
import java.util.concurrent.TimeUnit

fun sanitizeBase64(input: String?): String? {
    if (input.isNullOrBlank()) return null
    val raw = if (input.contains(",")) input.substringAfter(",") else input
    return raw.replace(Regex("[^A-Za-z0-9+/=]"), "")
}

data class ChatRequest(
    val message: String,
    val imageBase64: String? = null,
    val imageBase64List: List<String>? = null,
    val chatId: String? = null,
    val userEmail: String? = null,
    val aiId: String? = null,
    val userToken: String? = null,
    val language: String? = null,
    val fileName: String? = null,
    val fileType: String? = null,
    val mimeType: String? = null,
    val fileSize: String? = null,
    val fileBase64: String? = null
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

data class SubscriptionDto(
    val id: String? = null,
    val userEmail: String? = null,
    val planName: String? = null,
    val status: String? = null,
    val monthlyPrice: Double? = null,
    val periodicity: String? = null,
    val nextBillingDate: String? = null,
    val usagePercentage: Int? = 0,
    val createdAt: String? = null
)

data class CreateSubscriptionRequest(
    val email: String,
    val planName: String,
    val monthlyPrice: Double? = null
)

data class ChangePlanRequest(
    val planName: String
)

data class AuthRequest(
    val email: String,
    val name: String? = null,
    val password: String? = null,
    val idToken: String? = null,
    @com.google.gson.annotations.SerializedName("birthDate", alternate = ["birth_date"]) val birthDate: String? = null
)

data class UpdateProfileRequest(
    val email: String,
    val name: String? = null,
    @com.google.gson.annotations.SerializedName("birthDate", alternate = ["birth_date"]) val birthDate: String? = null,
    @com.google.gson.annotations.SerializedName("avatarUrl", alternate = ["avatar_url"]) val avatarUrl: String? = null,
    @com.google.gson.annotations.SerializedName("userId", alternate = ["user_id", "id"]) val userId: String? = null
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
    @com.google.gson.annotations.SerializedName("auth_user_id") val auth_user_id: String?,
    val email: String?,
    val name: String?,
    @com.google.gson.annotations.SerializedName("avatar_url", alternate = ["avatarUrl"]) val avatar_url: String?,
    @com.google.gson.annotations.SerializedName("birth_date", alternate = ["birthDate", "birth_Date", "birthdate"]) val birth_date: String?,
    val provider: String? = null,
    val providers: List<String>? = null,
    @com.google.gson.annotations.SerializedName("profile_completed", alternate = ["profileCompleted"]) val profile_completed: Boolean? = null
)

data class AuthResponse(
    val success: Boolean,
    val message: String? = null,
    val user: AuthUser? = null,
    val token: String? = null,
    @com.google.gson.annotations.SerializedName("needsProfileCompletion", alternate = ["isNewUser"]) val needsProfileCompletion: Boolean? = null
)

data class CheckEmailResponse(
    val exists: Boolean,
    val hasAuth: Boolean? = null,
    val hasProfile: Boolean? = null,
    val profileCompleted: Boolean? = null,
    val status: String? = null,
    val user: AuthUser? = null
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
    suspend fun deleteLibraryFile(
        @Path("id") fileId: String,
        @Query("userEmail") userEmail: String? = null,
        @Query("fileUrl") fileUrl: String? = null,
        @Query("fileName") fileName: String? = null
    ): SimpleResponse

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

    @GET("auth/profile/{email}")
    suspend fun getProfile(@Path("email") email: String): AuthResponse

    @POST("audio/transcribe")
    suspend fun transcribeAudio(@Body request: TranscribeRequest): TranscribeResponse

    @POST("auth/delete-account")
    suspend fun deleteAccount(@Body request: DeleteAccountRequest): SimpleResponse

    @GET("subscriptions/{email}")
    suspend fun getSubscription(@Path("email") email: String): SubscriptionDto

    @POST("subscriptions")
    suspend fun createSubscription(@Body request: CreateSubscriptionRequest): SubscriptionDto

    @PATCH("subscriptions/{email}/plan")
    suspend fun changePlan(@Path("email") email: String, @Body request: ChangePlanRequest): SubscriptionDto

    @POST("subscriptions/{email}/cancel")
    suspend fun cancelSubscription(@Path("email") email: String): SubscriptionDto

    @POST("subscriptions/{email}/reactivate")
    suspend fun reactivateSubscription(@Path("email") email: String): SubscriptionDto
}

object RetrofitClient {
    private const val BASE_URL = "https://othoapp.onrender.com/"

    private val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request()
                val response = chain.proceed(request)
                val body = response.body
                if (response.isSuccessful && body != null) {
                    val source = body.source()
                    source.request(Long.MAX_VALUE)
                    val buffer = source.buffer
                    val contentType = body.contentType()
                    val content = buffer.clone().readString(Charsets.UTF_8)
                    if (content.isBlank()) {
                        val emptyJsonBody = okhttp3.ResponseBody.create(contentType, "{}")
                        return@addInterceptor response.newBuilder().body(emptyJsonBody).build()
                    }
                }
                response
            }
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
    suspend fun getSubscription(email: String): SubscriptionDto? {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.getSubscription(email)
            } catch (e: Exception) {
                null
            }
        }
    }

    suspend fun createSubscription(email: String, planName: String): SubscriptionDto? {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.createSubscription(CreateSubscriptionRequest(email, planName))
            } catch (e: Exception) {
                null
            }
        }
    }

    suspend fun changePlan(email: String, planName: String): SubscriptionDto? {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.changePlan(email, ChangePlanRequest(planName))
            } catch (e: Exception) {
                null
            }
        }
    }

    suspend fun cancelSubscription(email: String): SubscriptionDto? {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.cancelSubscription(email)
            } catch (e: Exception) {
                null
            }
        }
    }

    suspend fun reactivateSubscription(email: String): SubscriptionDto? {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.reactivateSubscription(email)
            } catch (e: Exception) {
                null
            }
        }
    }

    suspend fun sendChatMessage(
        userMessage: String,
        imageBase64: String? = null,
        imageBase64List: List<String>? = null,
        chatId: String? = null,
        userEmail: String? = null,
        aiId: String? = null,
        userToken: String? = null,
        language: String? = null,
        fileName: String? = null,
        fileType: String? = null,
        mimeType: String? = null,
        fileSize: String? = null,
        fileBase64: String? = null
    ): ChatResponse {
        return withContext(Dispatchers.IO) {
            try {
                val cleanB64 = sanitizeBase64(imageBase64)
                val cleanDocB64 = sanitizeBase64(fileBase64)
                val cleanList = imageBase64List?.mapNotNull { sanitizeBase64(it) }?.takeIf { it.isNotEmpty() }
                val response = RetrofitClient.apiService.sendMessage(
                    ChatRequest(
                        message = userMessage,
                        imageBase64 = cleanB64,
                        imageBase64List = cleanList,
                        chatId = chatId,
                        userEmail = userEmail,
                        aiId = aiId,
                        userToken = userToken,
                        language = language,
                        fileName = fileName,
                        fileType = fileType,
                        mimeType = mimeType,
                        fileSize = fileSize,
                        fileBase64 = cleanDocB64
                    )
                )
                response
            } catch (e: HttpException) {
                val errorBody = e.response()?.errorBody()?.string()
                Log.e("ChatApiClient", "HTTP error sending chat message: HTTP ${e.code()} - $errorBody")
                ChatResponse(reply = "Erro ao processar mensagem (HTTP ${e.code()}).")
            } catch (e: IOException) {
                Log.e("ChatApiClient", "Network connection error sending chat message: ${e.localizedMessage}")
                ChatResponse(reply = "Erro de conexão com o servidor.")
            } catch (e: Exception) {
                Log.e("ChatApiClient", "Unexpected error sending chat message: ${e.localizedMessage}")
                ChatResponse(reply = "Erro inesperado ao enviar mensagem.")
            }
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
                val cleanB64 = sanitizeBase64(audioBase64) ?: audioBase64
                val res = RetrofitClient.apiService.transcribeAudio(TranscribeRequest(audioBase64 = cleanB64))
                res.text?.takeIf { it.isNotBlank() }
            } catch (e: HttpException) {
                Log.e("ChatApiClient", "HTTP error transcribing audio: HTTP ${e.code()}")
                null
            } catch (e: IOException) {
                Log.e("ChatApiClient", "Network connection error transcribing audio: ${e.localizedMessage}")
                null
            } catch (e: Exception) {
                Log.e("ChatApiClient", "Unexpected error transcribing audio: ${e.localizedMessage}")
                null
            }
        }
    }

    suspend fun getConversations(userEmail: String): List<ConversationDto> {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.getConversations(userEmail)
            } catch (e: HttpException) {
                Log.e("ChatApiClient", "HTTP error getting conversations: HTTP ${e.code()}")
                emptyList()
            } catch (e: IOException) {
                Log.e("ChatApiClient", "Network connection error getting conversations: ${e.localizedMessage}")
                emptyList()
            } catch (e: Exception) {
                Log.e("ChatApiClient", "Unexpected error getting conversations: ${e.localizedMessage}")
                emptyList()
            }
        }
    }

    suspend fun getMessages(chatId: String): List<MessageDto> {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.getMessages(chatId)
            } catch (e: HttpException) {
                Log.e("ChatApiClient", "HTTP error getting messages: HTTP ${e.code()}")
                emptyList()
            } catch (e: IOException) {
                Log.e("ChatApiClient", "Network connection error getting messages: ${e.localizedMessage}")
                emptyList()
            } catch (e: Exception) {
                Log.e("ChatApiClient", "Unexpected error getting messages: ${e.localizedMessage}")
                emptyList()
            }
        }
    }

    suspend fun deleteChat(chatId: String) {
        withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.deleteChat(chatId)
            } catch (e: HttpException) {
                Log.e("ChatApiClient", "HTTP error deleting chat: HTTP ${e.code()}")
            } catch (e: IOException) {
                Log.e("ChatApiClient", "Network connection error deleting chat: ${e.localizedMessage}")
            } catch (e: Exception) {
                Log.e("ChatApiClient", "Unexpected error deleting chat: ${e.localizedMessage}")
            }
        }
    }

    suspend fun updateChat(chatId: String, title: String? = null, isPinned: Boolean? = null, userEmail: String? = null): Pair<Boolean, String?> {
        return withContext(Dispatchers.IO) {
            try {
                val request = UpdateChatRequest(title = title, isPinned = isPinned, userEmail = userEmail)
                val res = RetrofitClient.apiService.updateChat(chatId, request)
                Pair(res.success, res.message)
            } catch (e: HttpException) {
                val errBody = e.response()?.errorBody()?.string()
                Log.e("ChatApiClient", "HTTP error updating chat: HTTP ${e.code()} - $errBody")
                Pair(false, "Erro HTTP ${e.code()}")
            } catch (e: IOException) {
                Log.e("ChatApiClient", "Network connection error updating chat: ${e.localizedMessage}")
                Pair(false, "Erro de conexão")
            } catch (e: Exception) {
                Log.e("ChatApiClient", "Unexpected error updating chat: ${e.localizedMessage}")
                Pair(false, e.message ?: "Erro desconhecido")
            }
        }
    }

    suspend fun clearHistory(userEmail: String? = null) {
        withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.clearHistory()
            } catch (e: HttpException) {
                Log.e("ChatApiClient", "HTTP error clearing history: HTTP ${e.code()}")
            } catch (e: IOException) {
                Log.e("ChatApiClient", "Network connection error clearing history: ${e.localizedMessage}")
            } catch (e: Exception) {
                Log.e("ChatApiClient", "Unexpected error clearing history: ${e.localizedMessage}")
            }
        }
    }

    suspend fun getLibraryFiles(userEmail: String): List<LibraryFileDto> {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.getLibraryFiles(userEmail)
            } catch (e: HttpException) {
                Log.e("ChatApiClient", "HTTP error getting library files: HTTP ${e.code()}")
                emptyList()
            } catch (e: IOException) {
                Log.e("ChatApiClient", "Network connection error getting library files: ${e.localizedMessage}")
                emptyList()
            } catch (e: Exception) {
                Log.e("ChatApiClient", "Unexpected error getting library files: ${e.localizedMessage}")
                emptyList()
            }
        }
    }

    suspend fun uploadLibraryFile(userEmail: String, name: String, fileType: String, fileSize: String, fileBase64: String, folderId: String? = null, badgeText: String? = null): LibraryFileDto? {
        return withContext(Dispatchers.IO) {
            try {
                val cleanB64 = sanitizeBase64(fileBase64) ?: fileBase64
                RetrofitClient.apiService.uploadLibraryFile(LibraryFileUploadRequest(userEmail, name, fileType, fileSize, cleanB64, folderId, badgeText))
            } catch (e: HttpException) {
                val errorBody = e.response()?.errorBody()?.string()
                Log.e("ChatApiClient", "HTTP error uploading library file: HTTP ${e.code()} - $errorBody")
                null
            } catch (e: IOException) {
                Log.e("ChatApiClient", "Network connection error uploading library file: ${e.localizedMessage}")
                null
            } catch (e: Exception) {
                Log.e("ChatApiClient", "Unexpected error uploading library file: ${e.localizedMessage}")
                null
            }
        }
    }

    suspend fun deleteLibraryFile(fileId: String, fileUrl: String? = null, fileName: String? = null, userEmail: String? = null): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val encodedId = java.net.URLEncoder.encode(fileId, "UTF-8")
                val res = RetrofitClient.apiService.deleteLibraryFile(
                    fileId = encodedId,
                    userEmail = userEmail,
                    fileUrl = fileUrl,
                    fileName = fileName
                )
                res.success
            } catch (e: HttpException) {
                Log.e("ChatApiClient", "HTTP error deleting library file: HTTP ${e.code()}")
                false
            } catch (e: IOException) {
                Log.e("ChatApiClient", "Network connection error deleting library file: ${e.localizedMessage}")
                false
            } catch (e: Exception) {
                Log.e("ChatApiClient", "Unexpected error deleting library file: ${e.localizedMessage}")
                false
            }
        }
    }
}

private fun parseHttpErrorMessage(e: HttpException, defaultMsg: String): String {
    return try {
        val errBody = e.response()?.errorBody()?.string()
        if (!errBody.isNullOrBlank()) {
            val trimmed = errBody.trim()
            if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
                val obj = org.json.JSONObject(trimmed)
                if (obj.has("message") && !obj.isNull("message")) {
                    val msg = obj.get("message")
                    if (msg is org.json.JSONArray) {
                        msg.getString(0)
                    } else {
                        msg.toString()
                    }
                } else if (obj.has("error") && !obj.isNull("error")) {
                    obj.getString("error")
                } else {
                    defaultMsg
                }
            } else {
                defaultMsg
            }
        } else {
            defaultMsg
        }
    } catch (_: Exception) {
        defaultMsg
    }
}

object AuthApiClient {
    suspend fun checkEmail(email: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val res = RetrofitClient.apiService.checkEmail(AuthRequest(email))
                res.exists
            } catch (e: HttpException) {
                Log.e("AuthApiClient", "HTTP error checking email: HTTP ${e.code()}")
                false
            } catch (e: IOException) {
                Log.e("AuthApiClient", "Network connection error checking email: ${e.localizedMessage}")
                false
            } catch (e: Exception) {
                Log.e("AuthApiClient", "Unexpected error checking email: ${e.localizedMessage}")
                false
            }
        }
    }

    suspend fun checkEmailDetails(email: String): CheckEmailResponse {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.checkEmail(AuthRequest(email))
            } catch (e: Exception) {
                CheckEmailResponse(exists = false, user = null)
            }
        }
    }

    suspend fun sendOtp(email: String): SimpleResponse {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.sendOtp(SendOtpRequest(email))
            } catch (e: HttpException) {
                val msg = parseHttpErrorMessage(e, "Erro ao enviar código (HTTP ${e.code()}).")
                Log.e("AuthApiClient", "HTTP error sending OTP: HTTP ${e.code()} - $msg")
                SimpleResponse(success = false, message = msg)
            } catch (e: IOException) {
                Log.e("AuthApiClient", "Network connection error sending OTP: ${e.localizedMessage}")
                SimpleResponse(success = false, message = "Erro de conexão ao enviar código.")
            } catch (e: Exception) {
                Log.e("AuthApiClient", "Unexpected error sending OTP: ${e.localizedMessage}")
                SimpleResponse(success = false, message = "Erro inesperado ao enviar código.")
            }
        }
    }

    suspend fun verifyOtp(email: String, code: String): VerifyOtpResponse {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.verifyOtp(VerifyOtpRequest(email, code))
            } catch (e: HttpException) {
                val msg = parseHttpErrorMessage(e, "Código incorreto ou expirado (HTTP ${e.code()}).")
                Log.e("AuthApiClient", "HTTP error verifying OTP: HTTP ${e.code()} - $msg")
                VerifyOtpResponse(success = false, message = msg)
            } catch (e: IOException) {
                Log.e("AuthApiClient", "Network connection error verifying OTP: ${e.localizedMessage}")
                VerifyOtpResponse(success = false, message = "Erro de conexão ao verificar código.")
            } catch (e: Exception) {
                Log.e("AuthApiClient", "Unexpected error verifying OTP: ${e.localizedMessage}")
                VerifyOtpResponse(success = false, message = "Erro inesperado ao verificar código.")
            }
        }
    }

    suspend fun registerUser(email: String, name: String, password: String? = null, birthDate: String? = null): AuthResponse {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.register(AuthRequest(email, name, password, null, birthDate))
            } catch (e: HttpException) {
                val msg = parseHttpErrorMessage(e, "Erro ao cadastrar conta (HTTP ${e.code()}).")
                Log.e("AuthApiClient", "HTTP error registering user: HTTP ${e.code()} - $msg")
                AuthResponse(success = false, message = msg)
            } catch (e: IOException) {
                Log.e("AuthApiClient", "Network connection error registering user: ${e.localizedMessage}")
                AuthResponse(success = false, message = "Erro de conexão ao cadastrar.")
            } catch (e: Exception) {
                Log.e("AuthApiClient", "Unexpected error registering user: ${e.localizedMessage}")
                AuthResponse(success = false, message = "Erro inesperado ao cadastrar.")
            }
        }
    }

    suspend fun loginUser(email: String, password: String? = null): AuthResponse {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.login(AuthRequest(email, password = password))
            } catch (e: HttpException) {
                val msg = parseHttpErrorMessage(e, "E-mail ou senha incorretos (HTTP ${e.code()}).")
                Log.e("AuthApiClient", "HTTP error logging in: HTTP ${e.code()} - $msg")
                AuthResponse(success = false, message = msg)
            } catch (e: IOException) {
                Log.e("AuthApiClient", "Network connection error logging in: ${e.localizedMessage}")
                AuthResponse(success = false, message = "Erro de conexão ao fazer login.")
            } catch (e: Exception) {
                Log.e("AuthApiClient", "Unexpected error logging in: ${e.localizedMessage}")
                AuthResponse(success = false, message = "Erro inesperado ao fazer login.")
            }
        }
    }

    suspend fun googleAuth(email: String, name: String, idToken: String? = null, birthDate: String? = null): AuthResponse {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.googleAuth(AuthRequest(email, name, null, idToken, birthDate))
            } catch (e: HttpException) {
                val msg = parseHttpErrorMessage(e, "Erro na autenticação Google (HTTP ${e.code()}).")
                Log.e("AuthApiClient", "HTTP error Google auth: HTTP ${e.code()} - $msg")
                AuthResponse(success = false, message = msg)
            } catch (e: IOException) {
                Log.e("AuthApiClient", "Network connection error Google auth: ${e.localizedMessage}")
                AuthResponse(success = false, message = "Erro de conexão na autenticação Google.")
            } catch (e: Exception) {
                Log.e("AuthApiClient", "Unexpected error Google auth: ${e.localizedMessage}")
                AuthResponse(success = false, message = "Erro inesperado na autenticação Google.")
            }
        }
    }

    suspend fun updateProfile(email: String, name: String? = null, birthDate: String? = null, avatarUrl: String? = null, userId: String? = null): AuthResponse {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.updateProfile(UpdateProfileRequest(email, name, birthDate, avatarUrl, userId))
            } catch (e: HttpException) {
                val msg = parseHttpErrorMessage(e, "Erro ao atualizar perfil (HTTP ${e.code()}).")
                Log.e("AuthApiClient", "HTTP error updating profile: HTTP ${e.code()} - $msg")
                AuthResponse(success = false, message = msg)
            } catch (e: IOException) {
                Log.e("AuthApiClient", "Network connection error updating profile: ${e.localizedMessage}")
                AuthResponse(success = false, message = "Erro de conexão ao atualizar perfil.")
            } catch (e: Exception) {
                Log.e("AuthApiClient", "Unexpected error updating profile: ${e.localizedMessage}")
                AuthResponse(success = false, message = "Erro inesperado ao atualizar perfil.")
            }
        }
    }

    suspend fun getProfile(email: String): AuthResponse {
        return withContext(Dispatchers.IO) {
            try {
                RetrofitClient.apiService.getProfile(email)
            } catch (e: Exception) {
                AuthResponse(success = false, message = e.localizedMessage)
            }
        }
    }

    suspend fun deleteAccount(email: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val res = RetrofitClient.apiService.deleteAccount(DeleteAccountRequest(email))
                res.success
            } catch (e: HttpException) {
                val msg = parseHttpErrorMessage(e, "HTTP ${e.code()}")
                Log.e("AuthApiClient", "HTTP error deleting account: HTTP ${e.code()} - $msg")
                false
            } catch (e: IOException) {
                Log.e("AuthApiClient", "Network connection error deleting account: ${e.localizedMessage}")
                false
            } catch (e: Exception) {
                Log.e("AuthApiClient", "Unexpected error deleting account: ${e.localizedMessage}")
                false
            }
        }
    }
}
