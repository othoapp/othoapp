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

fun normalizeUrl(url: String): String {
    if (url.isBlank()) return ""
    val noQuery = url.substringBefore("?")
    return if (noQuery.contains(".r2.") || noQuery.contains("amazonaws.com") || noQuery.contains("/")) {
        noQuery.substringAfterLast("/")
    } else {
        noQuery
    }
}

fun normalizeSize(size: String): String {
    return size.lowercase()
        .replace(",", ".")
        .replace("kb", "kb")
        .replace("mb", "mb")
        .replace("gb", "gb")
        .replace("\\s+".toRegex(), "")
}

fun isSameFile(a: StoredLibraryFile, b: StoredLibraryFile): Boolean {
    if (a.id == b.id) return true

    val urlA = normalizeUrl(a.fileUrl)
    val urlB = normalizeUrl(b.fileUrl)
    if (urlA.isNotBlank() && urlB.isNotBlank() && urlA == urlB) return true

    val nameA = a.name.trim().lowercase()
    val nameB = b.name.trim().lowercase()
    val sizeA = normalizeSize(a.fileSize)
    val sizeB = normalizeSize(b.fileSize)

    if (nameA == nameB && sizeA == sizeB && sizeA.isNotBlank() && sizeA != "desconhecido" && sizeA != "0b") return true

    return false
}

object LibraryStorageManager {
    private const val PREFS_PREFIX = "otho_library_prefs"
    private const val KEY_FILES = "stored_files"
    private const val KEY_DELETED_IDS = "deleted_file_ids"
    private const val KEY_DELETED_URLS = "deleted_file_urls"
    private val gson = Gson()

    private fun getPrefsName(userEmail: String? = null): String {
        val key = if (!userEmail.isNullOrBlank()) {
            userEmail.trim().lowercase().replace("[^a-z0-9]".toRegex(), "_")
        } else {
            "guest"
        }
        return "${PREFS_PREFIX}_$key"
    }

    private fun getDeletedIds(context: Context, userEmail: String? = null): MutableSet<String> {
        val prefs = context.getSharedPreferences(getPrefsName(userEmail), Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_DELETED_IDS, null)?.toMutableSet() ?: mutableSetOf()
    }

    private fun getDeletedUrls(context: Context, userEmail: String? = null): MutableSet<String> {
        val prefs = context.getSharedPreferences(getPrefsName(userEmail), Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_DELETED_URLS, null)?.toMutableSet() ?: mutableSetOf()
    }

    private fun addDeletedReference(context: Context, id: String, url: String, userEmail: String? = null) {
        val prefs = context.getSharedPreferences(getPrefsName(userEmail), Context.MODE_PRIVATE)
        val ids = getDeletedIds(context, userEmail)
        val urls = getDeletedUrls(context, userEmail)

        if (id.isNotBlank()) ids.add(id)
        val canon = normalizeUrl(url)
        if (canon.isNotBlank()) urls.add(canon)

        prefs.edit()
            .putStringSet(KEY_DELETED_IDS, ids)
            .putStringSet(KEY_DELETED_URLS, urls)
            .apply()
    }

    fun isDeleted(context: Context, file: StoredLibraryFile, userEmail: String? = null): Boolean {
        val ids = getDeletedIds(context, userEmail)
        val urls = getDeletedUrls(context, userEmail)

        if (file.id.isNotBlank() && ids.contains(file.id)) return true
        val canon = normalizeUrl(file.fileUrl)
        if (canon.isNotBlank() && urls.contains(canon)) return true

        return false
    }

    fun loadFiles(context: Context, userEmail: String? = null): MutableList<StoredLibraryFile> {
        val prefs = context.getSharedPreferences(getPrefsName(userEmail), Context.MODE_PRIVATE)
        val json = prefs.getString(KEY_FILES, null) ?: return mutableListOf()
        return try {
            val type = object : TypeToken<MutableList<StoredLibraryFile>>() {}.type
            val list: MutableList<StoredLibraryFile>? = gson.fromJson(json, type)
            if (list.isNullOrEmpty()) return mutableListOf()

            val uniqueList = mutableListOf<StoredLibraryFile>()

            for (file in list) {
                if (isDeleted(context, file, userEmail)) continue

                val isRemote = file.fileUrl.isNotBlank() && !file.fileUrl.startsWith("data:")
                val existingIndex = uniqueList.indexOfFirst { isSameFile(it, file) }

                if (existingIndex != -1) {
                    val existing = uniqueList[existingIndex]
                    if (isRemote || (file.id.length > 30 && existing.fileUrl.startsWith("data:"))) {
                        uniqueList[existingIndex] = file
                    }
                } else {
                    uniqueList.add(file)
                }
            }
            saveFiles(context, uniqueList, userEmail)
            uniqueList
        } catch (_: Exception) {
            mutableListOf()
        }
    }

    fun saveFiles(context: Context, files: List<StoredLibraryFile>, userEmail: String? = null) {
        val prefs = context.getSharedPreferences(getPrefsName(userEmail), Context.MODE_PRIVATE)
        val filtered = files.filter { !isDeleted(context, it, userEmail) }
        val json = gson.toJson(filtered)
        prefs.edit().putString(KEY_FILES, json).apply()
    }

    fun addFile(context: Context, file: StoredLibraryFile, userEmail: String? = null) {
        if (isDeleted(context, file, userEmail)) return
        val list = loadFiles(context, userEmail)
        list.removeAll { isSameFile(it, file) }
        list.add(0, file)
        saveFiles(context, list, userEmail)
    }

    fun deleteFile(context: Context, fileId: String, userEmail: String? = null) {
        val prefs = context.getSharedPreferences(getPrefsName(userEmail), Context.MODE_PRIVATE)
        val rawJson = prefs.getString(KEY_FILES, null)
        val rawList: MutableList<StoredLibraryFile> = try {
            if (!rawJson.isNullOrEmpty()) {
                val type = object : TypeToken<MutableList<StoredLibraryFile>>() {}.type
                gson.fromJson(rawJson, type) ?: mutableListOf()
            } else mutableListOf()
        } catch (_: Exception) { mutableListOf() }

        val target = rawList.find { it.id == fileId }
        val targetUrl = target?.fileUrl ?: ""
        val targetSize = target?.fileSize ?: ""

        addDeletedReference(context, fileId, targetUrl, userEmail)

        val canonicalTargetUrl = normalizeUrl(targetUrl)

        rawList.removeAll { 
            it.id == fileId || 
            (canonicalTargetUrl.isNotBlank() && normalizeUrl(it.fileUrl) == canonicalTargetUrl) ||
            (target != null && target.name.substringAfterLast('.', "").uppercase() == "PDF" && it.name.startsWith("Imagem_") && it.fileSize == targetSize)
        }

        val filtered = rawList.filter { !isDeleted(context, it, userEmail) }
        val json = gson.toJson(filtered)
        prefs.edit().putString(KEY_FILES, json).apply()

        if (targetUrl.isNotBlank()) {
            try {
                val sessions = ChatHistoryManager.loadLocalChats(context, userEmail)
                var chatChanged = false
                for (session in sessions) {
                    for (msg in session.messages) {
                        val img = msg.imageBase64 ?: msg.imageUrl
                        if (msg.isUser && (img == targetUrl || (canonicalTargetUrl.isNotBlank() && normalizeUrl(img ?: "") == canonicalTargetUrl))) {
                            msg.imageUrl = null
                            msg.imageBase64 = null
                            chatChanged = true
                        }
                        val fUrl = msg.fileUrl
                        if (fUrl == targetUrl || (canonicalTargetUrl.isNotBlank() && normalizeUrl(fUrl ?: "") == canonicalTargetUrl)) {
                            msg.fileUrl = null
                            msg.fileName = null
                            msg.fileType = null
                            msg.fileSize = null
                            chatChanged = true
                        }
                    }
                }
                if (chatChanged) {
                    ChatHistoryManager.saveLocalChats(context, sessions, userEmail)
                }
            } catch (_: Exception) {}
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun syncChatFilesToLibrary(context: Context, sessions: List<ChatSessionItem>, userEmail: String? = null) {
        // Handled entirely on the backend via ChatService and LibraryService database synchronization.
    }
}
