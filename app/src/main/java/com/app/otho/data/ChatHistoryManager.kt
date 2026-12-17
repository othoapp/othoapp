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
    var imageBase64List: List<String>? = null,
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
    private const val FILE_PREFIX = "otho_chat_history"
    private val gson = Gson()

    private fun getFile(context: Context, userEmail: String? = null): File {
        val key = if (!userEmail.isNullOrBlank()) {
            userEmail.trim().lowercase().replace("[^a-z0-9]".toRegex(), "_")
        } else {
            "guest"
        }
        return File(context.filesDir, "${FILE_PREFIX}_$key.json")
    }

    fun loadLocalChats(context: Context, userEmail: String? = null): List<ChatSessionItem> {
        return try {
            val file = getFile(context, userEmail)
            if (!file.exists()) {
                val legacyFile = File(context.filesDir, "otho_chat_history.json")
                if (legacyFile.exists() && userEmail.isNullOrBlank()) {
                    return parseFile(legacyFile)
                }
                return emptyList()
            }
            parseFile(file)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseFile(file: File): List<ChatSessionItem> {
        val json = file.readText()
        val type = object : TypeToken<List<ChatSessionItem>>() {}.type
        val list: List<ChatSessionItem>? = gson.fromJson(json, type)
        if (list.isNullOrEmpty()) return emptyList()

        val seenIds = mutableSetOf<String>()
        val result = mutableListOf<ChatSessionItem>()

        for (session in list) {
            if (seenIds.add(session.id)) {
                val uniqueMsgs = session.messages.distinctBy { msg ->
                    "${msg.isUser}_${msg.text.trim()}_${msg.imageUrl ?: ""}_${msg.imageBase64 ?: ""}_${msg.fileUrl ?: ""}"
                }.toMutableList()
                session.messages.clear()
                session.messages.addAll(uniqueMsgs)
                result.add(session)
            }
        }
        return result
    }

    fun saveLocalChats(context: Context, chats: List<ChatSessionItem>, userEmail: String? = null) {
        try {
            val file = getFile(context, userEmail)
            val seenIds = mutableSetOf<String>()
            val deduplicated = mutableListOf<ChatSessionItem>()

            for (session in chats) {
                if (seenIds.add(session.id)) {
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

    fun updateChatTitle(context: Context, chatId: String, newTitle: String, userEmail: String? = null) {
        val chats = loadLocalChats(context, userEmail).toMutableList()
        val existing = chats.find { it.id == chatId }
        if (existing != null) {
            existing.title = newTitle
            existing.updatedAt = System.currentTimeMillis()
        } else {
            chats.add(0, ChatSessionItem(id = chatId, title = newTitle))
        }
        saveLocalChats(context, chats, userEmail)
    }

    fun updateChatPin(context: Context, chatId: String, isPinned: Boolean, userEmail: String? = null) {
        val chats = loadLocalChats(context, userEmail).toMutableList()
        val existing = chats.find { it.id == chatId }
        if (existing != null) {
            existing.isPinned = isPinned
            existing.updatedAt = System.currentTimeMillis()
            saveLocalChats(context, chats, userEmail)
        }
    }

    fun deleteChat(context: Context, chatId: String, userEmail: String? = null) {
        val chats = loadLocalChats(context, userEmail).toMutableList()
        chats.removeAll { it.id == chatId }
        saveLocalChats(context, chats, userEmail)
    }

    fun clearAllLocalChats(context: Context, userEmail: String? = null) {
        try {
            val file = getFile(context, userEmail)
            if (file.exists()) {
                file.delete()
            }
            if (userEmail.isNullOrBlank()) {
                val legacyFile = File(context.filesDir, "otho_chat_history.json")
                if (legacyFile.exists()) legacyFile.delete()
            }
        } catch (_: Exception) {}
    }
}
