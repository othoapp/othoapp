package com.app.otho.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

data class ChatMessageItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val imageUrl: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

data class ChatSessionItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    var title: String,
    val aiId: String = "otho_main",
    var isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    var updatedAt: Long = System.currentTimeMillis(),
    val messages: MutableList<ChatMessageItem> = mutableListOf()
)

object ChatHistoryManager {
    private const val FILE_NAME = "otho_chat_history.json"
    private val gson = Gson()

    private fun getFile(context: Context): File {
        return File(context.filesDir, FILE_NAME)
    }

    fun loadLocalChats(context: Context): List<ChatSessionItem> {
        return try {
            val file = getFile(context)
            if (!file.exists()) return emptyList()
            val json = file.readText()
            val type = object : TypeToken<List<ChatSessionItem>>() {}.type
            gson.fromJson<List<ChatSessionItem>>(json, type) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveLocalChats(context: Context, chats: List<ChatSessionItem>) {
        try {
            val file = getFile(context)
            val json = gson.toJson(chats)
            file.writeText(json)
        } catch (_: Exception) {}
    }
}
