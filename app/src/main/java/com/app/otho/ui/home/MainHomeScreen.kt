package com.app.otho.ui.home

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.app.otho.model.ChatItem
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.otho.R
import com.app.otho.ui.theme.OthoTheme
import kotlinx.coroutines.launch

data class ChatMessage(
    val text: String,
    val isUser: Boolean
)

@Composable
fun MainHomeScreen(
    modifier: Modifier = Modifier,
    userName: String = "Klebson",
    userEmail: String = "klebson@email.com",
    isDarkTheme: Boolean = false,
    chatHistory: SnapshotStateList<ChatItem> = remember { mutableStateListOf() },
    onProfileClick: () -> Unit = {},
    onLibraryClick: () -> Unit = {},
    onSeeAllChatsClick: () -> Unit = {},
    onNewChatClick: () -> Unit = {},
    onChatItemClick: (String) -> Unit = {},
    onSendMessage: suspend (String) -> String = { "Resposta simulada" }
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    var messageText by remember { mutableStateOf("") }
    var showAttachmentDialog by remember { mutableStateOf(false) }
    var pendingAttachmentName by remember { mutableStateOf<String?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var messages by remember { mutableStateOf(listOf<ChatMessage>()) }
    var isLoading by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isRecording = false
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.getOrNull(0)
            if (!spokenText.isNullOrBlank()) {
                messageText = spokenText
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Ouvindo... Fale agora com o Otho")
            }
            try {
                isRecording = true
                speechLauncher.launch(intent)
            } catch (_: Exception) {
                isRecording = false
                Toast.makeText(context, "Reconhecimento de voz indisponível neste dispositivo.", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Permissão de microfone negada.", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        showAttachmentDialog = false
        if (bitmap != null) {
            pendingAttachmentName = "Foto da Câmera"
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        showAttachmentDialog = false
        if (uri != null) {
            pendingAttachmentName = "Imagem da Galeria"
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        showAttachmentDialog = false
        if (uri != null) {
            pendingAttachmentName = "Arquivo ou Documento"
        }
    }

    val bgColor = if (isDarkTheme) Color.Black else Color(0xFFF9FAFB)
    val drawerBgColor = if (isDarkTheme) Color(0xFF0F0F10) else Color(0xFFFFFFFF)
    val inputBgColor = if (isDarkTheme) Color(0xFF141416) else Color(0xFFFFFFFF)
    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFFD1D5DB) else Color(0xFF4B5563)
    val iconColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val userBubbleColor = if (isDarkTheme) Color(0xFF22C55E) else Color(0xFF111827)
    val aiBubbleColor = if (isDarkTheme) Color(0xFF1F1F23) else Color(0xFFE5E7EB)

    // Auto scroll to bottom when new messages or loading state change
    LaunchedEffect(messages.size, isLoading) {
        val count = messages.size + if (isLoading) 1 else 0
        if (count > 0) {
            listState.animateScrollToItem(count - 1)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = drawerBgColor,
                drawerShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp),
                modifier = Modifier.fillMaxWidth(0.82f)
            ) {
                AppDrawerContent(
                    userName = userName,
                    userEmail = userEmail,
                    isDarkTheme = isDarkTheme,
                    chatHistory = chatHistory,
                    onProfileClick = {
                        scope.launch { drawerState.close() }
                        onProfileClick()
                    },
                    onLibraryClick = {
                        scope.launch { drawerState.close() }
                        onLibraryClick()
                    },
                    onSeeAllChatsClick = {
                        scope.launch { drawerState.close() }
                        onSeeAllChatsClick()
                    },
                    onChatItemClick = { chatTitle ->
                        scope.launch { drawerState.close() }
                        onChatItemClick(chatTitle)
                    }
                )
            }
        }
    ) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = bgColor,
            contentWindowInsets = WindowInsets(0)
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .imePadding()
            ) {
                // Top Bar Icons (Aligned to Top)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_menu_drawer),
                            contentDescription = "Menu",
                            tint = iconColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    IconButton(onClick = { messages = emptyList(); onNewChatClick() }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_new_chat),
                            contentDescription = "Novo Chat",
                            tint = iconColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // Center Content: Greeting or Message List
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 60.dp, bottom = 80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (messages.isEmpty()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Olá, $userName!",
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "Como posso ajudar você hoje?",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Normal,
                                color = subTextColor,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(messages) { msg ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                                ) {
                                    Column(
                                        horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = if (msg.isUser) userBubbleColor else aiBubbleColor,
                                            modifier = Modifier
                                                .widthIn(max = 280.dp)
                                                .clickable {
                                                    clipboardManager.setText(AnnotatedString(msg.text))
                                                    Toast.makeText(context, "Texto copiado para a área de transferência", Toast.LENGTH_SHORT).show()
                                                }
                                        ) {
                                            Text(
                                                text = msg.text,
                                                fontSize = 15.sp,
                                                color = if (msg.isUser) Color.White else textColor,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                            )
                                        }

                                        if (!msg.isUser) {
                                            Row(
                                                modifier = Modifier
                                                    .padding(top = 4.dp, start = 4.dp)
                                                    .clickable {
                                                        clipboardManager.setText(AnnotatedString(msg.text))
                                                        Toast.makeText(context, "Resposta copiada!", Toast.LENGTH_SHORT).show()
                                                    },
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.ic_copy),
                                                    contentDescription = "Copiar resposta",
                                                    tint = subTextColor,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Copiar",
                                                    fontSize = 12.sp,
                                                    color = subTextColor,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (isLoading) {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Start
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = aiBubbleColor,
                                            modifier = Modifier.widthIn(max = 280.dp)
                                        ) {
                                            Text(
                                                text = "Otho está digitando...",
                                                fontSize = 15.sp,
                                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                                color = subTextColor,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Chat Input Bar (Aligned to Bottom, tracks keyboard automatically)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                ) {
                    if (isRecording) {
                        Surface(
                            modifier = Modifier
                                .padding(bottom = 8.dp, start = 4.dp, end = 4.dp)
                                .height(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF22C55E).copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, Color(0xFF22C55E))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_mic),
                                    contentDescription = null,
                                    tint = Color(0xFF22C55E),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Ouvindo... Fale agora em português (pt-BR)",
                                    fontSize = 13.sp,
                                    color = textColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    if (pendingAttachmentName != null) {
                        Surface(
                            modifier = Modifier
                                .padding(bottom = 8.dp, start = 4.dp, end = 4.dp)
                                .height(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE5E7EB)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_attachment),
                                    contentDescription = null,
                                    tint = subTextColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = pendingAttachmentName ?: "",
                                    fontSize = 13.sp,
                                    color = textColor,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                IconButton(
                                    onClick = { pendingAttachmentName = null },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_delete),
                                        contentDescription = "Remover anexo",
                                        tint = subTextColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp, max = 140.dp),
                        shape = RoundedCornerShape(24.dp),
                        color = inputBgColor,
                        shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
                        border = if (isDarkTheme) null else BorderStroke(1.dp, Color(0xFFE5E7EB))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            IconButton(
                                onClick = { showAttachmentDialog = true },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_attachment),
                                    contentDescription = "Anexar arquivo",
                                    tint = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF4B5563),
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (messageText.isEmpty()) {
                                    Text(
                                        text = "Digite uma mensagem...",
                                        fontSize = 16.sp,
                                        color = if (isDarkTheme) Color(0xFF8E8E93) else Color(0xFF9CA3AF)
                                    )
                                }
                                BasicTextField(
                                    value = messageText,
                                    onValueChange = { messageText = it },
                                    textStyle = TextStyle(
                                        fontSize = 16.sp,
                                        color = textColor
                                    ),
                                    cursorBrush = SolidColor(textColor),
                                    maxLines = 4,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .verticalScroll(rememberScrollState())
                                )
                            }

                            val hasContent = messageText.isNotBlank() || pendingAttachmentName != null

                            IconButton(
                                onClick = {
                                    if (hasContent && !isLoading) {
                                        val textToSend = buildString {
                                            if (pendingAttachmentName != null) {
                                                append("📎 [Anexo: $pendingAttachmentName]\n")
                                            }
                                            append(messageText.trim())
                                        }.trim()

                                        messageText = ""
                                        pendingAttachmentName = null
                                        messages = messages + ChatMessage(text = textToSend, isUser = true)
                                        isLoading = true
                                        scope.launch {
                                            try {
                                                val reply = onSendMessage(textToSend)
                                                messages = messages + ChatMessage(text = reply, isUser = false)
                                            } catch (e: Exception) {
                                                messages = messages + ChatMessage(
                                                    text = "Não foi possível enviar a mensagem. (${e.localizedMessage ?: "Erro de conexão"})",
                                                    isUser = false
                                                )
                                            } finally {
                                                isLoading = false
                                            }
                                        }
                                    } else if (!hasContent && !isLoading) {
                                        val permissionCheck = androidx.core.content.ContextCompat.checkSelfPermission(
                                            context,
                                            android.Manifest.permission.RECORD_AUDIO
                                        )
                                        if (permissionCheck == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Ouvindo... Fale agora com o Otho")
                                            }
                                            try {
                                                isRecording = true
                                                speechLauncher.launch(intent)
                                            } catch (_: Exception) {
                                                isRecording = false
                                                Toast.makeText(context, "Reconhecimento de voz indisponível neste dispositivo.", Toast.LENGTH_SHORT).show()
                                            }
                                        } else {
                                            permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    painter = painterResource(
                                        id = if (hasContent) R.drawable.ic_send else R.drawable.ic_mic
                                    ),
                                    contentDescription = if (hasContent) "Enviar" else "Áudio",
                                    tint = if (hasContent) Color(0xFF22C55E) else iconColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Attachment Popup Menu matching reference image
    if (showAttachmentDialog) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable { showAttachmentDialog = false },
            contentAlignment = Alignment.BottomStart
        ) {
            Surface(
                modifier = Modifier
                    .padding(start = 24.dp, bottom = 80.dp)
                    .width(220.dp),
                shape = RoundedCornerShape(16.dp),
                color = if (isDarkTheme) Color(0xFF1C1C1E) else Color(0xFFFFFFFF),
                shadowElevation = 8.dp,
                border = if (isDarkTheme) null else BorderStroke(1.dp, Color(0xFFE5E7EB))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    AttachmentMenuItem(
                        iconRes = R.drawable.ic_camera,
                        title = "Câmera",
                        textColor = textColor,
                        onClick = {
                            try {
                                cameraLauncher.launch(null)
                            } catch (_: Exception) {
                                showAttachmentDialog = false
                            }
                        }
                    )
                    HorizontalDivider(color = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE5E7EB), thickness = 1.dp)
                    AttachmentMenuItem(
                        iconRes = R.drawable.ic_gallery,
                        title = "Galeria",
                        textColor = textColor,
                        onClick = {
                            try {
                                galleryLauncher.launch("image/*")
                            } catch (_: Exception) {
                                showAttachmentDialog = false
                            }
                        }
                    )
                    HorizontalDivider(color = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE5E7EB), thickness = 1.dp)
                    AttachmentMenuItem(
                        iconRes = R.drawable.ic_folder,
                        title = "Arquivos",
                        textColor = textColor,
                        onClick = {
                            try {
                                fileLauncher.launch(arrayOf("*/*"))
                            } catch (_: Exception) {
                                showAttachmentDialog = false
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun AttachmentMenuItem(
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
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = title,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = textColor
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun MainHomeScreenPreview() {
    OthoTheme {
        MainHomeScreen()
    }
}
