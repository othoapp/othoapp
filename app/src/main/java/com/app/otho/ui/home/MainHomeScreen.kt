package com.app.otho.ui.home

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.app.otho.R
import com.app.otho.model.ChatItem
import com.app.otho.network.ChatResponse
import com.app.otho.ui.theme.OthoTheme
import com.mikepenz.markdown.m3.Markdown
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

data class ChatMessage(
    val text: String,
    val isUser: Boolean,
    val imageUrl: String? = null,
    val imageBase64: String? = null,
    val fileUrl: String? = null,
    val fileName: String? = null,
    val fileType: String? = null,
    val fileSize: String? = null
)

private fun saveFileToDownloads(context: Context, fileSource: String, fileName: String) {
    try {
        val base64Data = if (fileSource.contains(",")) fileSource.substringAfter(",") else fileSource
        val bytes = Base64.decode(base64Data, Base64.DEFAULT)

        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, when {
                fileName.endsWith(".pdf", true) -> "application/pdf"
                fileName.endsWith(".docx", true) -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                fileName.endsWith(".xlsx", true) -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                else -> "text/plain"
            })
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Otho")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val contentUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Downloads.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Files.getContentUri("external")
        }
        val uri = resolver.insert(contentUri, contentValues)

        if (uri != null) {
            resolver.openOutputStream(uri).use { out ->
                out?.write(bytes)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)
            }
            Toast.makeText(context, "Documento salvo em Downloads com sucesso!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Falha ao salvar o documento.", Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Erro ao salvar documento: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}

private fun shareFile(context: Context, fileSource: String, fileName: String) {
    try {
        saveFileToDownloads(context, fileSource, fileName)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            putExtra(Intent.EXTRA_TEXT, "Documento gerado pelo Otho AI: $fileName")
        }
        context.startActivity(Intent.createChooser(intent, "Compartilhar documento"))
    } catch (e: Exception) {
        Toast.makeText(context, "Erro ao compartilhar: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}

private fun saveImageToGallery(context: Context, imageSource: String) {
    try {
        val bitmap: Bitmap? = if (imageSource.startsWith("data:image")) {
            val base64Data = imageSource.substringAfter(",")
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } else if (imageSource.length > 200 && !imageSource.startsWith("http")) {
            val bytes = Base64.decode(imageSource, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } else {
            null
        }

        if (bitmap == null) {
            Toast.makeText(context, "Não foi possível processar a imagem para salvar.", Toast.LENGTH_SHORT).show()
            return
        }

        val filename = "Otho_AI_${System.currentTimeMillis()}.jpg"
        val contentValues = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Otho")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)

        if (uri != null) {
            resolver.openOutputStream(uri).use { out ->
                if (out != null) {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 100, out)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                contentValues.clear()
                contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)
            }
            Toast.makeText(context, "Imagem salva na Galeria com sucesso!", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Falha ao salvar a imagem.", Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        Toast.makeText(context, "Erro ao salvar imagem: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
    }
}

private fun bitmapToBase64(bitmap: Bitmap): String {
    val outputStream = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
    val byteArray = outputStream.toByteArray()
    return Base64.encodeToString(byteArray, Base64.DEFAULT)
}

private fun uriToBase64(context: Context, uri: Uri): String? {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val bytes = inputStream.readBytes()
        inputStream.close()
        Base64.encodeToString(bytes, Base64.DEFAULT)
    } catch (_: Exception) {
        null
    }
}

@Composable
fun MainHomeScreen(
    modifier: Modifier = Modifier,
    userName: String = "Klebson",
    userEmail: String = "klebson@email.com",
    isDarkTheme: Boolean = false,
    textSize: String = "Regular",
    chatHistory: SnapshotStateList<ChatItem> = remember { mutableStateListOf() },
    onProfileClick: () -> Unit = {},
    onLibraryClick: () -> Unit = {},
    onSeeAllChatsClick: () -> Unit = {},
    onNewChatClick: () -> Unit = {},
    onChatItemClick: (String) -> Unit = {},
    onSendMessage: suspend (String, String?) -> ChatResponse = { _, _ -> ChatResponse(reply = "Resposta simulada") }
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    val fontScale = when (textSize) {
        "Pequeno" -> 0.85f
        "Grande" -> 1.15f
        else -> 1.0f
    }
    var messageText by remember { mutableStateOf("") }
    var showAttachmentDialog by remember { mutableStateOf(false) }
    var pendingAttachmentName by remember { mutableStateOf<String?>(null) }
    var pendingAttachmentBase64 by remember { mutableStateOf<String?>(null) }
    var editingImageBase64 by remember { mutableStateOf<String?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var messages by remember { mutableStateOf(listOf<ChatMessage>()) }
    var isLoading by remember { mutableStateOf(false) }
    var loadingText by remember { mutableStateOf("Otho está digitando...") }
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
            pendingAttachmentBase64 = bitmapToBase64(bitmap)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        showAttachmentDialog = false
        if (uri != null) {
            pendingAttachmentName = "Imagem da Galeria"
            pendingAttachmentBase64 = uriToBase64(context, uri)
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        showAttachmentDialog = false
        if (uri != null) {
            pendingAttachmentName = "Arquivo ou Documento"
            pendingAttachmentBase64 = uriToBase64(context, uri)
        }
    }

    val bgColor = if (isDarkTheme) Color.Black else Color.White
    val cardColor = if (isDarkTheme) Color(0xFF141416) else Color(0xFFF3F4F6)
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
                        messages = listOf(
                            ChatMessage(text = chatTitle, isUser = true),
                            ChatMessage(text = "Conversa carregada: \"$chatTitle\". Como posso ajudar você a continuar?", isUser = false)
                        )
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
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
            ) {
                // Top Bar (Solid header covering status bar, compact padding below icons)
                val topBarBgColor = if (isDarkTheme) Color.Black else Color.White
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .zIndex(1f),
                    color = topBarBgColor,
                    shadowElevation = 1.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 2.dp),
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
                }

                // Center Content: Greeting (once per day) or Message List
                val prefs = context.getSharedPreferences("otho_prefs", Context.MODE_PRIVATE)
                val todayStr = java.time.LocalDate.now().toString()
                val lastGreetingDate = prefs.getString("last_greeting_date", "")
                val shouldShowGreeting = remember {
                    if (lastGreetingDate != todayStr) {
                        prefs.edit().putString("last_greeting_date", todayStr).apply()
                        true
                    } else {
                        false
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (messages.isEmpty() && shouldShowGreeting) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        ) {
                            Text(
                                text = "Olá, $userName!",
                                fontSize = (28 * fontScale).sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor,
                                textAlign = TextAlign.Center
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Text(
                                text = "Como posso ajudar você hoje?",
                                fontSize = (18 * fontScale).sp,
                                fontWeight = FontWeight.Normal,
                                color = subTextColor,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 80.dp, bottom = 100.dp, start = 20.dp, end = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            items(messages) { msg ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = if (msg.isUser) 0.dp else 4.dp),
                                    horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                                ) {
                                    if (msg.isUser) {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = userBubbleColor,
                                            modifier = Modifier
                                                .widthIn(max = 290.dp)
                                                .clickable {
                                                    if (msg.text.isNotBlank()) {
                                                        clipboardManager.setText(AnnotatedString(msg.text))
                                                        Toast.makeText(context, "Texto copiado para a área de transferência", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                        ) {
                                            Text(
                                                text = msg.text,
                                                fontSize = (15 * fontScale).sp,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                            )
                                        }
                                    } else {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                        ) {
                                            val hasImage = !msg.imageUrl.isNullOrBlank() || !msg.imageBase64.isNullOrBlank()
                                            val hasDoc = !msg.fileUrl.isNullOrBlank() || !msg.fileName.isNullOrBlank()

                                            if (hasImage) {
                                                val rawModel = msg.imageUrl ?: msg.imageBase64
                                                val imgModel = remember(rawModel) {
                                                    when {
                                                        rawModel.isNullOrBlank() -> null
                                                        rawModel.startsWith("http") || rawModel.startsWith("data:") -> rawModel
                                                        else -> "data:image/png;base64,$rawModel"
                                                    }
                                                }
                                                if (imgModel != null) {
                                                    AsyncImage(
                                                        model = imgModel,
                                                        contentDescription = "Imagem gerada pela IA Otho",
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(max = 340.dp)
                                                            .clip(RoundedCornerShape(12.dp)),
                                                        contentScale = ContentScale.Fit
                                                    )
                                                    Spacer(modifier = Modifier.height(12.dp))
                                                }
                                            }

                                            if (hasDoc) {
                                                Surface(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            if (!msg.fileUrl.isNullOrBlank() && !msg.fileName.isNullOrBlank()) {
                                                                saveFileToDownloads(context, msg.fileUrl, msg.fileName)
                                                            }
                                                        },
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = cardColor,
                                                    border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE5E7EB))
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(14.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(44.dp)
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .background(Color(0xFF22C55E).copy(alpha = 0.2f)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = msg.fileType ?: "DOC",
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = Color(0xFF22C55E)
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(12.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = msg.fileName ?: "Documento_Otho",
                                                                fontSize = 15.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = textColor,
                                                                maxLines = 1
                                                            )
                                                            if (!msg.fileSize.isNullOrBlank()) {
                                                                Text(
                                                                    text = msg.fileSize,
                                                                    fontSize = 12.sp,
                                                                    color = subTextColor
                                                                )
                                                            }
                                                        }
                                                        Icon(
                                                            painter = painterResource(id = R.drawable.ic_download),
                                                            contentDescription = "Baixar",
                                                            tint = subTextColor,
                                                            modifier = Modifier.size(20.dp)
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(12.dp))
                                            }

                                            if (msg.text.isNotBlank()) {
                                                Markdown(content = msg.text)
                                            }

                                            Spacer(modifier = Modifier.height(8.dp))

                                            Row(
                                                modifier = Modifier.padding(top = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                // Botão Copiar
                                                Row(
                                                    modifier = Modifier
                                                        .clickable {
                                                            if (msg.text.isNotBlank()) {
                                                                clipboardManager.setText(AnnotatedString(msg.text))
                                                                Toast.makeText(context, "Resposta copiada!", Toast.LENGTH_SHORT).show()
                                                            }
                                                        }
                                                        .padding(end = 16.dp),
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

                                                if (hasImage) {
                                                    // Botão Baixar Imagem
                                                    Row(
                                                        modifier = Modifier
                                                            .clickable {
                                                                saveImageToGallery(context, msg.imageUrl ?: msg.imageBase64!!)
                                                            }
                                                            .padding(end = 16.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(id = R.drawable.ic_download),
                                                            contentDescription = "Baixar imagem",
                                                            tint = subTextColor,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = "Baixar",
                                                            fontSize = 12.sp,
                                                            color = subTextColor,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    }

                                                    // Botão Gerar Novamente
                                                    Row(
                                                        modifier = Modifier.clickable {
                                                            val lastUserMsg = messages.lastOrNull { it.isUser }?.text ?: "Crie uma imagem"
                                                            messages = messages + ChatMessage(text = lastUserMsg, isUser = true)
                                                            isLoading = true
                                                            loadingText = "Otho está criando..."
                                                            scope.launch {
                                                                try {
                                                                    val resp = onSendMessage(lastUserMsg, null)
                                                                    messages = messages + ChatMessage(
                                                                        text = resp.reply ?: "",
                                                                        isUser = false,
                                                                        imageUrl = resp.imageUrl,
                                                                        imageBase64 = resp.imageBase64,
                                                                        fileUrl = resp.fileUrl,
                                                                        fileName = resp.fileName,
                                                                        fileType = resp.fileType,
                                                                        fileSize = resp.fileSize
                                                                    )
                                                                } catch (e: Exception) {
                                                                    messages = messages + ChatMessage(
                                                                        text = "Erro ao recriar imagem: ${e.localizedMessage}",
                                                                        isUser = false
                                                                    )
                                                                } finally {
                                                                    isLoading = false
                                                                }
                                                            }
                                                        },
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(id = R.drawable.ic_ai_stars),
                                                            contentDescription = "Gerar novamente",
                                                            tint = subTextColor,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = "Gerar novamente",
                                                            fontSize = 12.sp,
                                                            color = subTextColor,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    }
                                                }

                                                if (hasDoc) {
                                                    // Visualizar
                                                    Row(
                                                        modifier = Modifier
                                                            .clickable {
                                                                if (!msg.fileUrl.isNullOrBlank() && !msg.fileName.isNullOrBlank()) {
                                                                    saveFileToDownloads(context, msg.fileUrl, msg.fileName)
                                                                }
                                                            }
                                                            .padding(end = 16.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(id = R.drawable.ic_eye),
                                                            contentDescription = "Visualizar",
                                                            tint = subTextColor,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = "Visualizar",
                                                            fontSize = 12.sp,
                                                            color = subTextColor,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    }

                                                    // Baixar
                                                    Row(
                                                        modifier = Modifier
                                                            .clickable {
                                                                if (!msg.fileUrl.isNullOrBlank() && !msg.fileName.isNullOrBlank()) {
                                                                    saveFileToDownloads(context, msg.fileUrl, msg.fileName)
                                                                }
                                                            }
                                                            .padding(end = 16.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(id = R.drawable.ic_download),
                                                            contentDescription = "Baixar",
                                                            tint = subTextColor,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = "Baixar",
                                                            fontSize = 12.sp,
                                                            color = subTextColor,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    }

                                                    // Compartilhar
                                                    Row(
                                                        modifier = Modifier
                                                            .clickable {
                                                                if (!msg.fileUrl.isNullOrBlank() && !msg.fileName.isNullOrBlank()) {
                                                                    shareFile(context, msg.fileUrl, msg.fileName)
                                                                }
                                                            }
                                                            .padding(end = 16.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(id = R.drawable.ic_globe),
                                                            contentDescription = "Compartilhar",
                                                            tint = subTextColor,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = "Compartilhar",
                                                            fontSize = 12.sp,
                                                            color = subTextColor,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    }

                                                    // Gerar novamente
                                                    Row(
                                                        modifier = Modifier.clickable {
                                                            val lastUserMsg = messages.lastOrNull { it.isUser }?.text ?: "Crie o documento novamente"
                                                            messages = messages + ChatMessage(text = lastUserMsg, isUser = true)
                                                            isLoading = true
                                                            loadingText = "Otho está criando..."
                                                            scope.launch {
                                                                try {
                                                                    val resp = onSendMessage(lastUserMsg, null)
                                                                    messages = messages + ChatMessage(
                                                                        text = resp.reply ?: "",
                                                                        isUser = false,
                                                                        imageUrl = resp.imageUrl,
                                                                        imageBase64 = resp.imageBase64,
                                                                        fileUrl = resp.fileUrl,
                                                                        fileName = resp.fileName,
                                                                        fileType = resp.fileType,
                                                                        fileSize = resp.fileSize
                                                                    )
                                                                } catch (e: Exception) {
                                                                    messages = messages + ChatMessage(
                                                                        text = "Erro ao recriar documento: ${e.localizedMessage}",
                                                                        isUser = false
                                                                    )
                                                                } finally {
                                                                    isLoading = false
                                                                }
                                                            }
                                                        },
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            painter = painterResource(id = R.drawable.ic_ai_stars),
                                                            contentDescription = "Gerar novamente",
                                                            tint = subTextColor,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = "Gerar novamente",
                                                            fontSize = 12.sp,
                                                            color = subTextColor,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    }
                                                }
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
                                                text = loadingText,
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

                // Bottom Chat Input Bar (Lifted higher up from bottom edge)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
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

                    if (editingImageBase64 != null) {
                        Surface(
                            modifier = Modifier
                                .padding(bottom = 8.dp, start = 4.dp, end = 4.dp)
                                .height(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF3B82F6).copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, Color(0xFF3B82F6))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_edit),
                                    contentDescription = null,
                                    tint = Color(0xFF3B82F6),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Editando imagem selecionada (descreva as alterações)",
                                    fontSize = 13.sp,
                                    color = textColor,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { editingImageBase64 = null },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_delete),
                                        contentDescription = "Cancelar edição",
                                        tint = subTextColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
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
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = {
                                        pendingAttachmentName = null
                                        pendingAttachmentBase64 = null
                                    },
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
                                        text = "Pergunte ao Otho",
                                        fontSize = (16 * fontScale).sp,
                                        color = if (isDarkTheme) Color(0xFF8E8E93) else Color(0xFF9CA3AF)
                                    )
                                }
                                BasicTextField(
                                    value = messageText,
                                    onValueChange = { messageText = it },
                                    textStyle = TextStyle(
                                        fontSize = (16 * fontScale).sp,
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

                                        val imageBase64ToSend = editingImageBase64 ?: pendingAttachmentBase64 ?: run {
                                            // Se o texto parecer uma edição de imagem, utiliza automaticamente a última imagem da conversa
                                            val lower = textToSend.lowercase()
                                            val isEditingIntent = listOf("mude", "altere", "remova", "adicione", "coloque", "edite", "estilo", "fundo").any { lower.contains(it) }
                                            if (isEditingIntent) {
                                                messages.lastOrNull { !it.isUser && (!it.imageUrl.isNullOrBlank() || !it.imageBase64.isNullOrBlank()) }?.let { it.imageBase64 ?: it.imageUrl }
                                            } else {
                                                null
                                            }
                                        }

                                        messageText = ""
                                        pendingAttachmentName = null
                                        pendingAttachmentBase64 = null
                                        editingImageBase64 = null

                                        val imageKeywords = listOf(
                                            "crie uma imagem", "gere uma imagem", "cria uma imagem", "gera uma imagem",
                                            "desenhe", "desenha", "faça um desenho", "faça uma foto", "crie um desenho",
                                            "crie uma arte", "crie um logo", "crie uma ilustração", "gerar imagem",
                                            "criar imagem", "generate image", "draw", "create image", "make a picture",
                                            "foto de", "imagem de", "desenho de", "ilustração de", "paisagem", "foto", "arte", "logo", "carro", "recraft"
                                        )
                                        val isImg = imageKeywords.any { textToSend.lowercase().contains(it) } || editingImageBase64 != null || pendingAttachmentBase64 != null
                                        loadingText = if (isImg) "Otho está criando..." else "Otho está digitando..."

                                        messages = messages + ChatMessage(text = textToSend, isUser = true)
                                        isLoading = true

                                        scope.launch {
                                            var response: ChatResponse? = null
                                            var attempts = 0
                                            val maxAttempts = 3
                                            var lastErr: String? = null

                                            while (attempts < maxAttempts && (response == null || (response.reply.isNullOrBlank() && response.imageUrl.isNullOrBlank() && response.imageBase64.isNullOrBlank()))) {
                                                attempts++
                                                try {
                                                    response = onSendMessage(textToSend, imageBase64ToSend)
                                                } catch (e: Exception) {
                                                    lastErr = e.localizedMessage
                                                    if (attempts < maxAttempts) {
                                                        kotlinx.coroutines.delay(2000)
                                                    }
                                                }
                                            }

                                            if (response != null && (!response.reply.isNullOrBlank() || !response.imageUrl.isNullOrBlank() || !response.imageBase64.isNullOrBlank())) {
                                                messages = messages + ChatMessage(
                                                    text = response.reply ?: "",
                                                    isUser = false,
                                                    imageUrl = response.imageUrl,
                                                    imageBase64 = response.imageBase64
                                                )
                                            } else {
                                                messages = messages + ChatMessage(
                                                    text = "Não foi possível processar seu pedido no momento. ${lastErr ?: "Verifique a conexão e tente novamente."}",
                                                    isUser = false
                                                )
                                            }
                                            isLoading = false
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
