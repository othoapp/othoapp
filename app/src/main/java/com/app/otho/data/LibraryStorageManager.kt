package com.app.otho.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

data class StoredLibraryFile(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val fileSize: String,
    val fileType: String,
    val date: String = "Hoje",
    val fileUrl: String = "",
    val badgeText: String? = null
)

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val k = 1000.0
    val sizes = arrayOf("B", "KB", "MB", "GB", "TB")
    val i = (Math.log(bytes.toDouble()) / Math.log(k)).toInt().coerceIn(0, sizes.size - 1)
    if (i == 0) return "$bytes B"
    val valD = bytes / Math.pow(k, i.toDouble())
    var formatted = String.format(java.util.Locale("pt", "BR"), "%.2f", valD).replace(".", ",")
    if (formatted.endsWith(",00")) {
        formatted = formatted.substringBefore(",00")
    } else if (formatted.endsWith("0")) {
        formatted = formatted.dropLast(1)
    }
    return "$formatted ${sizes[i]}"
}

object LibraryStorageManager {
    private const val PREFS_NAME = "otho_library_prefs"
    private const val KEY_FILES = "stored_files"
    private val gson = Gson()

    fun loadFiles(context: Context): MutableList<StoredLibraryFile> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_FILES, null) ?: return mutableListOf()
        return try {
            val type = object : TypeToken<MutableList<StoredLibraryFile>>() {}.type
            val list: MutableList<StoredLibraryFile>? = gson.fromJson(json, type)
            if (list.isNullOrEmpty()) return mutableListOf()

            val seenIds = mutableSetOf<String>()
            val uniqueList = mutableListOf<StoredLibraryFile>()
            for (file in list) {
                if (file.id.isNotBlank() && seenIds.add(file.id)) {
                    uniqueList.add(file)
                } else if (file.id.isBlank()) {
                    uniqueList.add(file)
                }
            }
            uniqueList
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
        list.removeAll { it.id == file.id }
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
