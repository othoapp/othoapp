package com.app.otho.ui.recents

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.otho.R
import com.app.otho.data.ChatHistoryManager
import com.app.otho.data.ChatMessageItem
import com.app.otho.data.ChatSessionItem
import com.app.otho.model.ChatItem
import com.app.otho.model.ChatMessage
import com.app.otho.network.ChatApiClient
import com.app.otho.ui.theme.OthoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecentesScreen(
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = false,
    chatHistory: SnapshotStateList<ChatItem>,
    chatMessagesMap: Map<String, List<ChatMessage>> = emptyMap(),
    userEmail: String = "",
    onBackClick: () -> Unit = {},
    onChatClick: (ChatItem) -> Unit = {},
    onChatDeleted: (String) -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedChat by remember { mutableStateOf<ChatItem?>(null) }
    var showActionDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var newChatName by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val strings = com.app.otho.data.LocalAppStrings.current

    fun saveRecentesHistory() {
        val currentSaved = ChatHistoryManager.loadLocalChats(context)
        val diskMap = currentSaved.associate { it.id to it.messages }
        val newSessions = chatHistory.map { ch ->
            val memMsgs = chatMessagesMap[ch.id]
            val messagesToSave = if (!memMsgs.isNullOrEmpty()) {
                memMsgs.map { m -> 
                    ChatMessageItem(
                        isUser = m.isUser, 
                        text = m.text, 
                        imageUrl = m.imageUrl,
                        imageBase64 = m.imageBase64,
                        fileUrl = m.fileUrl,
                        fileName = m.fileName,
                        fileType = m.fileType,
                        fileSize = m.fileSize
                    ) 
                }.toMutableList()
            } else {
                (diskMap[ch.id] ?: emptyList()).toMutableList()
            }
            ChatSessionItem(
                id = ch.id,
                title = ch.title,
                isPinned = ch.isPinned,
                messages = messagesToSave
            )
        }
        ChatHistoryManager.saveLocalChats(context, newSessions)
    }

    val bgColor = if (isDarkTheme) Color.Black else Color(0xFFF9FAFB)
    val cardColor = if (isDarkTheme) Color(0xFF141416) else Color(0xFFFFFFFF)
    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)

    val sortedAndFilteredChats = chatHistory
        .sortedByDescending { it.isPinned }
        .filter { 
            it.title.isNotBlank() && 
            (it.title.contains(searchQuery, ignoreCase = true) || (it.title == "Nova conversa" && strings.newChat.contains(searchQuery, ignoreCase = true)))
        }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = bgColor
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Header: Recentes with back button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_back),
                        contentDescription = "Voltar",
                        tint = textColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Recentes",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Search Bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp),
                color = cardColor
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_search),
                        contentDescription = "Buscar",
                        tint = subTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Buscar conversas...",
                                fontSize = 15.sp,
                                color = Color(0xFF8E8E93)
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            textStyle = TextStyle(
                                fontSize = 15.sp,
                                color = textColor
                            ),
                            cursorBrush = SolidColor(textColor),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Chat List with Long Press
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                items(sortedAndFilteredChats, key = { it.id }) { chatItem ->
                    val isSelected = selectedChat == chatItem
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isSelected) (if (isDarkTheme) Color(0xFF1E1E22) else Color(0xFFE5E7EB)) else Color.Transparent,
                                RoundedCornerShape(12.dp)
                            )
                            .combinedClickable(
                                onClick = { onChatClick(chatItem) },
                                onLongClick = {
                                    selectedChat = chatItem
                                    newChatName = chatItem.title
                                    showActionDialog = true
                                }
                            )
                            .padding(vertical = 12.dp, horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_chat_bubble),
                                contentDescription = null,
                                tint = textColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                text = if (chatItem.title == "Nova conversa") strings.newChat else chatItem.title,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Normal,
                                color = textColor
                            )
                        }

                        if (chatItem.isPinned) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_pin),
                                contentDescription = "Fixado",
                                tint = Color(0xFF22C55E),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Action Popup Menu matching reference image
    if (showActionDialog && selectedChat != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable {
                    showActionDialog = false
                    selectedChat = null
                },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.width(260.dp),
                shape = RoundedCornerShape(16.dp),
                color = if (isDarkTheme) Color(0xFF1C1C1E) else Color(0xFFFFFFFF),
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    ChatMenuItem(
                        iconRes = R.drawable.ic_pin,
                        title = if (selectedChat?.isPinned == true) "Desafixar" else "Fixar",
                        textColor = textColor,
                        onClick = {
                            selectedChat?.let { chat ->
                                chat.isPinned = !chat.isPinned
                                saveRecentesHistory()
                                scope.launch {
                                    ChatApiClient.updateChat(chat.id, isPinned = chat.isPinned, userEmail = userEmail)
                                }
                            }
                            showActionDialog = false
                            selectedChat = null
                        }
                    )
                    HorizontalDivider(color = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE5E7EB), thickness = 1.dp)
                    ChatMenuItem(
                        iconRes = R.drawable.ic_edit,
                        title = "Renomear",
                        textColor = textColor,
                        onClick = {
                            newChatName = selectedChat?.title ?: ""
                            showActionDialog = false
                            showRenameDialog = true
                        }
                    )
                    HorizontalDivider(color = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE5E7EB), thickness = 1.dp)
                    ChatMenuItem(
                        iconRes = R.drawable.ic_delete,
                        title = "Excluir",
                        textColor = Color(0xFFEF4444),
                        onClick = {
                            selectedChat?.let { chat ->
                                chatHistory.remove(chat)
                                saveRecentesHistory()
                                onChatDeleted(chat.id)
                                scope.launch {
                                    ChatApiClient.deleteChat(chat.id)
                                }
                            }
                            showActionDialog = false
                            selectedChat = null
                        }
                    )
                }
            }
        }
    }

    // Rename Dialog
    if (showRenameDialog && selectedChat != null) {
        AlertDialog(
            onDismissRequest = {
                showRenameDialog = false
                selectedChat = null
            },
            containerColor = if (isDarkTheme) Color(0xFF1E1E22) else Color(0xFFFFFFFF),
            titleContentColor = textColor,
            title = { Text(text = "Renomear conversa") },
            text = {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = cardColor
                ) {
                    Box(modifier = Modifier.padding(12.dp)) {
                        BasicTextField(
                            value = newChatName,
                            onValueChange = { newChatName = it },
                            textStyle = TextStyle(fontSize = 16.sp, color = textColor),
                            cursorBrush = SolidColor(textColor),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newChatName.isNotBlank() && selectedChat != null) {
                            selectedChat?.let { chat ->
                                val index = chatHistory.indexOfFirst { it.id == chat.id }
                                if (index != -1) {
                                    chatHistory[index] = chat.copy(title = newChatName)
                                } else {
                                    chat.title = newChatName
                                }
                                saveRecentesHistory()
                                scope.launch {
                                    val (success, errorMsg) = ChatApiClient.updateChat(chat.id, title = newChatName, userEmail = userEmail)
                                    if (!success) {
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(context, "Erro ao atualizar: ${errorMsg ?: "Erro no servidor"}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            }
                        }
                        showRenameDialog = false
                        selectedChat = null
                    }
                ) {
                    Text(text = "Salvar", color = Color(0xFF22C55E))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showRenameDialog = false
                        selectedChat = null
                    }
                ) {
                    Text(text = "Cancelar", color = Color(0xFF9CA3AF))
                }
            }
        )
    }
}

@Composable
fun ChatMenuItem(
    iconRes: Int,
    title: String,
    textColor: Color = Color.White,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(id = iconRes),
            contentDescription = title,
            tint = textColor,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = textColor
        )
    }
}
