package com.app.otho.network

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

object ChatApiClient {
    private const val TAG = "ChatApiClient"
    private const val BASE_URL = "http://10.0.2.2:3000/chat/message"

    suspend fun sendMessage(userMessage: String): String {
        return withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                val url = URL(BASE_URL)
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                    connectTimeout = 20000
                    readTimeout = 60000
                    doOutput = true
                    doInput = true
                }

                val jsonInputString = JSONObject().put("message", userMessage).toString()
                conn.outputStream.use { os ->
                    val input = jsonInputString.toByteArray(Charsets.UTF_8)
                    os.write(input, 0, input.size)
                }

                val responseCode = conn.responseCode
                Log.d(TAG, "Backend response code: $responseCode")

                if (responseCode == HttpURLConnection.HTTP_OK || responseCode == HttpURLConnection.HTTP_CREATED) {
                    val responseStream = conn.inputStream.bufferedReader().use { it.readText() }
                    val jsonResponse = JSONObject(responseStream)
                    jsonResponse.optString("reply", "Resposta recebida do servidor.")
                } else {
                    val errorStreamText = conn.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                    Log.e(TAG, "Server error ($responseCode): $errorStreamText")
                    parseServerError(responseCode, errorStreamText)
                }
            } catch (e: SocketTimeoutException) {
                Log.e(TAG, "Timeout connecting to backend", e)
                "O servidor demorou muito para responder. Por favor, tente novamente."
            } catch (e: ConnectException) {
                Log.e(TAG, "Connection refused", e)
                "Falha ao conectar com o backend Otho. Verifique se o servidor está rodando em http://localhost:3000."
            } catch (e: Exception) {
                Log.e(TAG, "Connection exception", e)
                "Não foi possível se comunicar com o servidor backend. (${e.localizedMessage ?: e.javaClass.simpleName})"
            } finally {
                conn?.disconnect()
            }
        }
    }

    private fun parseServerError(statusCode: Int, errorStreamText: String): String {
        return try {
            if (errorStreamText.isNotBlank() && errorStreamText.trim().startsWith("{")) {
                val json = JSONObject(errorStreamText)
                if (json.has("reply")) {
                    return json.getString("reply")
                }
                if (json.has("message")) {
                    val msg = json.getString("message")
                    return "Erro no servidor ($statusCode): $msg"
                }
            }
            when (statusCode) {
                400 -> "Requisição inválida enviada ao servidor."
                401, 403 -> "Acesso não autorizado ao backend Otho."
                404 -> "Endpoint do chat não encontrado no backend."
                429 -> "Muitas requisições enviadas. Aguarde um instante."
                500 -> "Erro interno no servidor backend Otho."
                else -> "Erro no servidor backend ($statusCode)."
            }
        } catch (_: Exception) {
            "Erro no servidor backend ($statusCode)."
        }
    }
}
