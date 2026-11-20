package com.app.otho.model

data class ChatItem(
    val id: String,
    var title: String,
    var isPinned: Boolean = false
)
