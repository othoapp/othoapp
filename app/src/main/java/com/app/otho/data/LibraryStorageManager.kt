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

    fun syncChatFilesToLibrary(context: Context, sessions: List<ChatSessionItem>, userEmail: String? = null) {
        val existing = loadFiles(context)
        val seenKeys = existing.map { file ->
            val norm = normalizeUrl(file.fileUrl)
            if (norm.length > 30) norm.take(120) else if (file.fileUrl.isNotBlank()) file.fileUrl else file.name
        }.toMutableSet()

        var changed = false
        val newList = existing.toMutableList()
        val newlyAdded = mutableListOf<StoredLibraryFile>()

        for (session in sessions) {
            for (msg in session.messages) {
                val fName = msg.fileName
                val fUrl = msg.fileUrl
                val hasDoc = !fName.isNullOrBlank() && !fUrl.isNullOrBlank()

                if (hasDoc) {
                    val safeName = fName!!
                    val safeUrl = fUrl!!
                    val normUrl = normalizeUrl(safeUrl)
                    val key = if (normUrl.length > 30) normUrl.take(120) else safeName
                    if (!seenKeys.contains(key)) {
                        val ext = safeName.substringAfterLast('.', "").uppercase()
                        val calculatedType = when {
                            ext in listOf("PNG", "JPG", "JPEG", "WEBP") -> "IMAGE"
                            ext == "PDF" -> "PDF"
                            ext in listOf("XLS", "XLSX") -> "EXCEL"
                            ext in listOf("PPT", "PPTX") -> "PPT"
                            else -> msg.fileType ?: "PDF"
                        }
                        val newFile = StoredLibraryFile(
                            id = "chat_doc_${java.util.UUID.randomUUID()}",
                            name = safeName,
                            fileSize = msg.fileSize ?: "1.5 MB",
                            fileType = calculatedType,
                            date = android.text.format.DateFormat.format("dd/MM/yyyy", msg.timestamp).toString(),
                            fileUrl = safeUrl,
                            badgeText = calculatedType
                        )
                        newList.add(0, newFile)
                        newlyAdded.add(newFile)
                        seenKeys.add(key)
                        changed = true
                    }
                } else {
                    val img = msg.imageBase64 ?: msg.imageUrl
                    if (!img.isNullOrBlank() && img.length > 50) {
                        val normImg = normalizeUrl(img)
                        val key = if (normImg.length > 30) normImg.take(120) else img
                        if (!seenKeys.contains(key)) {
                            val newFile = StoredLibraryFile(
                                id = "chat_img_${java.util.UUID.randomUUID()}",
                                name = "Imagem_${android.text.format.DateFormat.format("yyyyMMdd_HHmmss", msg.timestamp)}.png",
                                fileSize = "1.2 MB",
                                fileType = "IMAGE",
                                date = android.text.format.DateFormat.format("dd/MM/yyyy", msg.timestamp).toString(),
                                fileUrl = img
                            )
                            newList.add(0, newFile)
                            newlyAdded.add(newFile)
                            seenKeys.add(key)
                            changed = true
                        }
                    }
                }
            }
        }

        if (changed) {
            saveFiles(context, newList)
            if (!userEmail.isNullOrBlank() && newlyAdded.isNotEmpty()) {
                CoroutineScope(Dispatchers.IO).launch {
                    for (file in newlyAdded) {
                        try {
                            val b64 = try {
                                if (file.fileUrl.startsWith("content://") || file.fileUrl.startsWith("file://")) {
                                    val stream = context.contentResolver.openInputStream(android.net.Uri.parse(file.fileUrl))
                                    val bytes = stream?.readBytes()
                                    stream?.close()
                                    if (bytes != null && bytes.isNotEmpty()) {
                                        android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                                    } else {
                                        null
                                    }
                                } else if (file.fileUrl.startsWith("data:")) {
                                    file.fileUrl.substringAfter("base64,").trim()
                                } else if (file.fileUrl.length > 100) {
                                    file.fileUrl
                                } else {
                                    null
                                }
                            } catch (_: Exception) {
                                null
                            }

                            val cleanB64 = com.app.otho.network.sanitizeBase64(b64)
                            if (!cleanB64.isNullOrBlank()) {
                                com.app.otho.network.ChatApiClient.uploadLibraryFile(
                                    userEmail = userEmail,
                                    name = file.name,
                                    fileType = file.fileType,
                                    fileSize = file.fileSize,
                                    fileBase64 = cleanB64,
                                    badgeText = file.badgeText
                                )
                            }
                        } catch (_: Exception) {}
                    }
                }
            }
        }
    }
}
