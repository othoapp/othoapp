package com.app.otho.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

data class StoredLibraryFile(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val fileSize: String,
    val fileType: String,
    val date: String = "Hoje",
    val fileUrl: String = "",
    val badgeText: String? = null
)

object LibraryStorageManager {
    private const val PREFS_NAME = "otho_library_prefs"
    private const val KEY_FILES = "stored_files"
    private val gson = Gson()

    private fun normalizeUrl(url: String?): String {
        if (url.isNullOrBlank()) return ""
        return if (url.contains("base64,")) {
            url.substringAfter("base64,").trim()
        } else {
            url.trim()
        }
    }

    fun loadFiles(context: Context): MutableList<StoredLibraryFile> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_FILES, null) ?: return mutableListOf()
        return try {
            val type = object : TypeToken<MutableList<StoredLibraryFile>>() {}.type
            val list: MutableList<StoredLibraryFile>? = gson.fromJson(json, type)
            if (list.isNullOrEmpty()) return mutableListOf()

            val seenKeys = mutableSetOf<String>()
            val deduplicated = mutableListOf<StoredLibraryFile>()
            for (file in list) {
                val normUrl = normalizeUrl(file.fileUrl)
                val key = if (normUrl.length > 30) normUrl.take(120) else if (file.fileUrl.isNotBlank()) file.fileUrl else file.name
                if (seenKeys.add(key)) {
                    deduplicated.add(file)
                }
            }
            if (deduplicated.size != list.size) {
                saveFiles(context, deduplicated)
            }
            deduplicated
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    fun saveFiles(context: Context, files: List<StoredLibraryFile>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = gson.toJson(files)
        prefs.edit().putString(KEY_FILES, json).apply()
    }

    fun addFile(context: Context, file: StoredLibraryFile) {
        val list = loadFiles(context)
        val normFileUrl = normalizeUrl(file.fileUrl)
        list.removeAll { 
            it.id == file.id || 
            (file.fileUrl.isNotBlank() && normalizeUrl(it.fileUrl) == normFileUrl) || 
            it.name == file.name 
        }
        list.add(0, file)
        saveFiles(context, list)
    }

    fun deleteFile(context: Context, fileId: String) {
        val list = loadFiles(context)
        val target = list.find { it.id == fileId }
        val targetUrl = target?.fileUrl
        list.removeAll { it.id == fileId }
        saveFiles(context, list)

        if (!targetUrl.isNullOrBlank()) {
            try {
                val sessions = ChatHistoryManager.loadLocalChats(context)
                var chatChanged = false
                for (session in sessions) {
                    for (msg in session.messages) {
                        val img = msg.imageBase64 ?: msg.imageUrl
                        if (img == targetUrl) {
                            msg.imageUrl = null
                            msg.imageBase64 = null
                            chatChanged = true
                        }
                        val fUrl = msg.fileUrl
                        if (fUrl == targetUrl) {
                            msg.fileUrl = null
                            msg.fileName = null
                            msg.fileType = null
                            msg.fileSize = null
                            chatChanged = true
                        }
                    }
                }
                if (chatChanged) {
                    ChatHistoryManager.saveLocalChats(context, sessions)
                }
            } catch (_: Exception) {}
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun syncChatFilesToLibrary(context: Context, sessions: List<ChatSessionItem>, userEmail: String? = null) {
        // Handled entirely on the backend via ChatService and LibraryService database synchronization.
    }
}
