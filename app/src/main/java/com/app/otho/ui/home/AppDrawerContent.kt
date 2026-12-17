package com.app.otho.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.app.otho.data.ChatHistoryManager
import com.app.otho.data.ChatSessionItem
import com.app.otho.network.ChatApiClient
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.otho.R
import com.app.otho.data.LocalAppStrings
import com.app.otho.model.ChatItem
import com.app.otho.model.ChatMessage
import com.app.otho.ui.recents.ChatMenuItem
import com.app.otho.ui.theme.OthoTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawerContent(
    modifier: Modifier = Modifier,
    userName: String = "Klebson",
    userEmail: String = "klebson@email.com",
    avatarUrl: String? = null,
    isDarkTheme: Boolean = false,
    chatHistory: SnapshotStateList<ChatItem>,
    chatMessagesMap: Map<String, List<ChatMessage>> = emptyMap(),
    onProfileClick: () -> Unit = {},
    onLibraryClick: () -> Unit = {},
    onSeeAllChatsClick: () -> Unit = {},
    onChatItemClick: (ChatItem) -> Unit = {},
    onChatDeleted: (String) -> Unit = {}
) {
    var selectedChat by remember { mutableStateOf<ChatItem?>(null) }
    var showActionDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var newChatName by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val strings = LocalAppStrings.current

    fun saveDrawerHistory() {
        val currentSaved = ChatHistoryManager.loadLocalChats(context, userEmail)
        val diskMap = currentSaved.associate { it.id to it.messages }
        val newSessions = chatHistory.map { ch ->
            val memMsgs = chatMessagesMap[ch.id]
            val messagesToSave = if (!memMsgs.isNullOrEmpty()) {
                memMsgs.map { m -> 
                    com.app.otho.data.ChatMessageItem(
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
        ChatHistoryManager.saveLocalChats(context, newSessions, userEmail)
    }

    val sortedChats = chatHistory.sortedByDescending { it.isPinned }

    val bgColor = if (isDarkTheme) Color(0xFF0F0F10) else Color(0xFFFFFFFF)
    val cardColor = if (isDarkTheme) Color(0xFF1B1B1E) else Color(0xFFF3F4F6)
    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .background(bgColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(16.dp))

                // User Profile Section
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onProfileClick() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        val avatarModel = remember(avatarUrl) {
                            when {
                                avatarUrl.isNullOrBlank() -> null
                                avatarUrl.startsWith("http") || avatarUrl.startsWith("data:") -> avatarUrl
                                else -> "data:image/png;base64,$avatarUrl"
                            }
                        }
                        if (avatarModel != null) {
                            AsyncImage(
                                model = avatarModel,
                                contentDescription = "User Avatar",
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.ic_user_avatar),
                                contentDescription = "User Avatar",
                                modifier = Modifier.size(52.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userName,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = userEmail,
                                fontSize = 14.sp,
                                color = subTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Icon(
                        painter = painterResource(id = R.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Biblioteca Card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clickable { onLibraryClick() },
                    shape = RoundedCornerShape(16.dp),
                    color = cardColor,
                    border = if (isDarkTheme) null else BorderStroke(1.dp, Color(0xFFE5E7EB))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isDarkTheme) Color.Transparent else Color(0xFF1B1B1E)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_library_icon),
                                contentDescription = strings.library,
                                modifier = Modifier.size(56.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = strings.library,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = textColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                val visibleChats = sortedChats.filter { it.title != "Nova conversa" && it.title.isNotBlank() }
                val drawerChats = visibleChats.take(9)

                if (visibleChats.isNotEmpty()) {
                    // Chats Section
                    Text(
                        text = strings.chats,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = subTextColor,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(drawerChats, key = { it.id }) { chatItem ->
                            val isSelected = selectedChat == chatItem
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isSelected) (if (isDarkTheme) Color(0xFF1E1E22) else Color(0xFFE5E7EB)) else Color.Transparent,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .combinedClickable(
                                        onClick = { onChatItemClick(chatItem) },
                                        onLongClick = {
                                            selectedChat = chatItem
                                            newChatName = chatItem.title
                                            showActionDialog = true
                                        }
                                    )
                                    .padding(vertical = 8.dp, horizontal = 12.dp),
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
                                        fontSize = 15.sp,
                                        color = textColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (chatItem.isPinned) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_pin),
                                        contentDescription = "Fixado",
                                        tint = Color(0xFF22C55E),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (visibleChats.size >= 9) {
                        Spacer(modifier = Modifier.height(12.dp))

                        // Button: Ver todos
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { onSeeAllChatsClick() },
                            shape = RoundedCornerShape(14.dp),
                            color = cardColor
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Ver todos",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textColor
                                )
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_chevron_right),
                                    contentDescription = null,
                                    tint = textColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Action Popup Menu overlay inside Box
        if (showActionDialog && selectedChat != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable {
                        showActionDialog = false
                        selectedChat = null
                    },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .width(260.dp)
                        .clickable(enabled = false) { },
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
                                    val newPinned = !chat.isPinned
                                    val index = chatHistory.indexOfFirst { it.id == chat.id }
                                    if (index != -1) {
                                        chatHistory[index] = chat.copy(isPinned = newPinned)
                                    } else {
                                        chat.isPinned = newPinned
                                    }
                                    saveDrawerHistory()
                                    scope.launch {
                                        ChatApiClient.updateChat(chat.id, isPinned = newPinned, userEmail = userEmail)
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
                                    saveDrawerHistory()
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

        // Rename Dialog overlay inside Box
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
                        color = if (isDarkTheme) Color(0xFF141416) else Color(0xFFF3F4F6)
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
                                    saveDrawerHistory()
                                    scope.launch {
                                        val (success, errorMsg) = ChatApiClient.updateChat(chat.id, title = newChatName, userEmail = userEmail)
                                        if (!success) {
                                            withContext(Dispatchers.Main) {
                                                android.widget.Toast.makeText(context, "Erro ao atualizar: ${errorMsg ?: "Erro no servidor"}", android.widget.Toast.LENGTH_SHORT).show()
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
}
