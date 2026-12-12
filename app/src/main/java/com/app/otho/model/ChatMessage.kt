package com.app.otho.model

data class ChatMessage(
    val text: String,
    val isUser: Boolean,
    val imageUrl: String? = null,
    val imageBase64: String? = null,
    val imageBase64List: List<String>? = null,
    val fileUrl: String? = null,
    val fileName: String? = null,
    val fileType: String? = null,
    val fileSize: String? = null,
    val fileUrlList: List<String>? = null,
    val fileNameList: List<String>? = null,
    val fileTypeList: List<String>? = null
)
