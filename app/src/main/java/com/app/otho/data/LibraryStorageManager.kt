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
            list ?: mutableListOf()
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
        list.removeAll { it.id == file.id || (file.fileUrl.isNotBlank() && it.fileUrl == file.fileUrl) || it.name == file.name }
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

    fun syncChatFilesToLibrary(context: Context, sessions: List<ChatSessionItem>) {
        val existing = loadFiles(context)
        val mutableUrls = existing.map { it.fileUrl }.filter { it.isNotBlank() }.toMutableSet()
        val mutableNames = existing.map { it.name }.toMutableSet()
        var changed = false

        val newList = existing.toMutableList()

        for (session in sessions) {
            for (msg in session.messages) {
                val img = msg.imageBase64 ?: msg.imageUrl
                if (!img.isNullOrBlank() && img.length > 50) {
                    if (!mutableUrls.contains(img)) {
                        val newFile = StoredLibraryFile(
                            id = "chat_img_${java.util.UUID.randomUUID()}",
                            name = "Imagem_${android.text.format.DateFormat.format("yyyyMMdd_HHmmss", msg.timestamp)}.png",
                            fileSize = "1.2 MB",
                            fileType = "IMAGE",
                            date = android.text.format.DateFormat.format("dd/MM/yyyy", msg.timestamp).toString(),
                            fileUrl = img
                        )
                        newList.add(0, newFile)
                        mutableUrls.add(img)
                        changed = true
                    }
                }
                val fName = msg.fileName
                val fUrl = msg.fileUrl
                if (!fName.isNullOrBlank() && !fUrl.isNullOrBlank()) {
                    if (!mutableUrls.contains(fUrl) && !mutableNames.contains(fName)) {
                        val newFile = StoredLibraryFile(
                            id = "chat_doc_${java.util.UUID.randomUUID()}",
                            name = fName,
                            fileSize = msg.fileSize ?: "1.5 MB",
                            fileType = msg.fileType ?: "PDF",
                            date = android.text.format.DateFormat.format("dd/MM/yyyy", msg.timestamp).toString(),
                            fileUrl = fUrl,
                            badgeText = msg.fileType ?: "DOC"
                        )
                        newList.add(0, newFile)
                        mutableUrls.add(fUrl)
                        mutableNames.add(fName)
                        changed = true
                    }
                }
            }
        }

        if (changed) {
            saveFiles(context, newList)
        }
    }
}
