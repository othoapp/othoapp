package com.app.otho.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File

data class ChatMessageItem(
    val id: String = java.util.UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    var imageUrl: String? = null,
    var imageBase64: String? = null,
    var fileUrl: String? = null,
    var fileName: String? = null,
    var fileType: String? = null,
    var fileSize: String? = null,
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
            val list: List<ChatSessionItem>? = gson.fromJson(json, type)
            if (list.isNullOrEmpty()) return emptyList()

            val seenIds = mutableSetOf<String>()
            val seenTitles = mutableSetOf<String>()
            val result = mutableListOf<ChatSessionItem>()

            for (session in list) {
                val cleanTitle = session.title.trim().lowercase()
                val isDup = if (session.title == "Nova conversa") {
                    !seenIds.add(session.id)
                } else {
                    !seenIds.add(session.id) || !seenTitles.add(cleanTitle)
                }

                if (!isDup) {
                    val uniqueMsgs = session.messages.distinctBy { msg ->
                        "${msg.isUser}_${msg.text.trim()}_${msg.imageUrl ?: ""}_${msg.imageBase64 ?: ""}_${msg.fileUrl ?: ""}"
                    }.toMutableList()
                    session.messages.clear()
                    session.messages.addAll(uniqueMsgs)
                    result.add(session)
                }
            }

            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveLocalChats(context: Context, chats: List<ChatSessionItem>) {
        try {
            val file = getFile(context)
            val seenIds = mutableSetOf<String>()
            val seenTitles = mutableSetOf<String>()
            val deduplicated = mutableListOf<ChatSessionItem>()

            for (session in chats) {
                val cleanTitle = session.title.trim().lowercase()
                val isDup = if (session.title == "Nova conversa") {
                    !seenIds.add(session.id)
                } else {
                    !seenIds.add(session.id) || !seenTitles.add(cleanTitle)
                }

                if (!isDup) {
                    val uniqueMsgs = session.messages.distinctBy { msg ->
                        "${msg.isUser}_${msg.text.trim()}_${msg.imageUrl ?: ""}_${msg.imageBase64 ?: ""}_${msg.fileUrl ?: ""}"
                    }.toMutableList()
                    session.messages.clear()
                    session.messages.addAll(uniqueMsgs)
                    deduplicated.add(session)
                }
            }

            val json = gson.toJson(deduplicated)
            file.writeText(json)
        } catch (_: Exception) {}
    }

    fun updateChatTitle(context: Context, chatId: String, newTitle: String) {
        val chats = loadLocalChats(context).toMutableList()
        val existing = chats.find { it.id == chatId }
        if (existing != null) {
            existing.title = newTitle
            existing.updatedAt = System.currentTimeMillis()
        } else {
            chats.add(0, ChatSessionItem(id = chatId, title = newTitle))
        }
        saveLocalChats(context, chats)
    }

    fun updateChatPin(context: Context, chatId: String, isPinned: Boolean) {
        val chats = loadLocalChats(context).toMutableList()
        val existing = chats.find { it.id == chatId }
        if (existing != null) {
            existing.isPinned = isPinned
            existing.updatedAt = System.currentTimeMillis()
            saveLocalChats(context, chats)
        }
    }

    fun deleteChat(context: Context, chatId: String) {
        val chats = loadLocalChats(context).toMutableList()
        chats.removeAll { it.id == chatId }
        saveLocalChats(context, chats)
    }

    fun clearAllLocalChats(context: Context) {
        try {
            val file = getFile(context)
            if (file.exists()) {
                file.delete()
            }
        } catch (_: Exception) {}
    }
}
