package com.app.otho.ui.home

import android.app.Activity
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaRecorder
import java.io.File
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.os.Bundle
import android.util.Base64
import android.widget.Toast
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.window.Popup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.tooling.preview.Preview
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.compose.SubcomposeAsyncImage
import com.app.otho.R
import com.app.otho.data.LocalAppStrings
import com.app.otho.model.ChatItem
import com.app.otho.model.ChatMessage
import com.app.otho.network.ChatResponse
import com.app.otho.ui.theme.OthoTheme
import com.mikepenz.markdown.m3.Markdown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream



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
    val scope = CoroutineScope(Dispatchers.IO)
    scope.launch {
        try {
            val bitmap: Bitmap? = when {
                imageSource.startsWith("data:image", ignoreCase = true) -> {
                    val base64Data = imageSource.substringAfter(",")
                    val bytes = Base64.decode(base64Data, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
                imageSource.startsWith("content://", ignoreCase = true) || imageSource.startsWith("file://", ignoreCase = true) -> {
                    val uri = Uri.parse(imageSource)
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
                imageSource.startsWith("http://", ignoreCase = true) || imageSource.startsWith("https://", ignoreCase = true) -> {
                    val url = java.net.URL(imageSource)
                    BitmapFactory.decodeStream(url.openStream())
                }
                imageSource.length > 200 -> {
                    val bytes = Base64.decode(imageSource, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
                else -> null
            }

            withContext(Dispatchers.Main) {
                if (bitmap == null) {
                    Toast.makeText(context, "Não foi possível processar a imagem para salvar.", Toast.LENGTH_SHORT).show()
                    return@withContext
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
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Erro ao salvar imagem: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

private fun bitmapToBase64(bitmap: Bitmap): String {
    val outputStream = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
    val byteArray = outputStream.toByteArray()
    return Base64.encodeToString(byteArray, Base64.NO_WRAP)
}

private fun uriToBase64(context: Context, uri: Uri): String? {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val bytes = inputStream.readBytes()
        inputStream.close()
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}

data class PendingAttachment(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val uri: Uri? = null,
    val base64: String? = null,
    val mimeType: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

private fun getFileNameFromUri(context: Context, uri: Uri): String {
    var name = "Arquivo"
    try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1) {
                    val displayName = cursor.getString(nameIndex)
                    if (!displayName.isNullOrBlank()) {
                        name = displayName
                    }
                }
            }
        }
    } catch (_: Exception) {}
    if (name == "Arquivo") {
        uri.path?.let { path ->
            val cut = path.lastIndexOf('/')
            if (cut != -1) {
                name = path.substring(cut + 1)
            }
        }
    }
    return name
}

private fun getMimeTypeFromUri(context: Context, uri: Uri): String {
    return context.contentResolver.getType(uri) ?: "application/octet-stream"
}

@Composable
fun AttachmentPreviewCard(
    attachment: PendingAttachment,
    isDarkTheme: Boolean,
    textColor: Color,
    subTextColor: Color,
    onRemove: () -> Unit,
    onRetry: () -> Unit,
    onFullscreen: (String) -> Unit,
    onDocumentFullscreen: (DocumentPreviewData) -> Unit
) {
    val isImage = attachment.mimeType.startsWith("image/") || attachment.name.endsWith(".jpg", true) || attachment.name.endsWith(".png", true) || attachment.name.endsWith(".jpeg", true) || attachment.name.endsWith(".webp", true)
    val isPdf = attachment.mimeType == "application/pdf" || attachment.name.endsWith(".pdf", true)

    val cardBg = if (isDarkTheme) Color(0xFF1C1C1E) else Color(0xFFF3F4F6)
    val borderColor = if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFE5E7EB)

    Box(
        modifier = Modifier
            .size(if (isImage) 72.dp else 160.dp, 72.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable {
                if (isImage) {
                    if (!attachment.base64.isNullOrBlank()) {
                        onFullscreen(attachment.base64!!)
                    }
                } else {
                    val docSource = attachment.uri?.toString() ?: attachment.base64 ?: ""
                    if (docSource.isNotBlank()) {
                        onDocumentFullscreen(
                            DocumentPreviewData(
                                url = docSource,
                                name = attachment.name,
                                type = attachment.name.substringAfterLast('.').uppercase()
                            )
                        )
                    }
                }
            }
    ) {
        if (isImage) {
            if (!attachment.base64.isNullOrBlank()) {
                AsyncImage(
                    model = "data:${attachment.mimeType};base64,${attachment.base64}",
                    contentDescription = attachment.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_gallery),
                        contentDescription = null,
                        tint = subTextColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UnifiedFileIcon(
                    fileName = attachment.name,
                    fileType = attachment.mimeType,
                    sizeDp = 40,
                    isDarkTheme = isDarkTheme
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = attachment.name,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = textColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (attachment.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.4f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
            }
        } else if (attachment.errorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable { onRetry() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_delete),
                    contentDescription = "Erro, clique para tentar novamente",
                    tint = Color.Red,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(26.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.7f))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "✕",
                fontSize = 13.sp,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun PulsingThinkingIndicator(
    color: Color
) {
    val transition = rememberInfiniteTransition(label = "pulsingDots")
    val alpha1 by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha1"
    )
    val alpha2 by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, delayMillis = 150, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha2"
    )
    val alpha3 by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, delayMillis = 300, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha3"
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "Otho está pensando",
            fontSize = 14.sp,
            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
            color = color
        )
        Text(text = ".", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = color.copy(alpha = alpha1))
        Text(text = ".", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = color.copy(alpha = alpha2))
        Text(text = ".", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = color.copy(alpha = alpha3))
    }
}

private fun isCodeOrBase64Data(text: String): Boolean {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return false
    if (trimmed.startsWith("data:image", ignoreCase = true) || 
        trimmed.startsWith("data:application", ignoreCase = true) ||
        trimmed.startsWith("data:text", ignoreCase = true)) {
        return true
    }
    if (trimmed.startsWith("![") && (trimmed.contains("data:image") || trimmed.contains("base64"))) {
        return true
    }
    if (trimmed.length > 80 && !trimmed.contains(" ") && 
        (trimmed.startsWith("iVBORw0KG") || trimmed.startsWith("/9j/") || trimmed.startsWith("UklGR") || trimmed.startsWith("AAAA"))) {
        return true
    }
    return false
}

@Composable
fun MainHomeScreen(
    modifier: Modifier = Modifier,
    userName: String = "Klebson",
    userEmail: String = "klebson@email.com",
    avatarUrl: String? = null,
    isDarkTheme: Boolean = false,
    textSize: String = "Regular",
    initialMessages: List<ChatMessage> = emptyList(),
    onMessagesChange: (List<ChatMessage>) -> Unit = {},
    chatHistory: SnapshotStateList<ChatItem> = remember { mutableStateListOf() },
    chatMessagesMap: Map<String, List<ChatMessage>> = emptyMap(),
    onProfileClick: () -> Unit = {},
    onLibraryClick: () -> Unit = {},
    onSeeAllChatsClick: () -> Unit = {},
    onNewChatClick: () -> Unit = {},
    onChatItemClick: (ChatItem) -> Unit = {},
    onChatDeleted: (String) -> Unit = {},
    onSendMessage: suspend (String, Any?, String?, String?, String?, String?) -> ChatResponse = { _, _, _, _, _, _ -> ChatResponse(reply = "Resposta simulada") }
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val strings = LocalAppStrings.current

    val fontScale = when (textSize) {
        "Pequeno" -> 0.85f
        "Grande" -> 1.15f
        else -> 1.0f
    }
    var messageText by remember { mutableStateOf("") }
    var showAttachmentDialog by remember { mutableStateOf(false) }
    val pendingAttachments = remember { mutableStateListOf<PendingAttachment>() }
    var editingImageBase64 by remember { mutableStateOf<String?>(null) }
    var fullscreenImageBase64 by remember { mutableStateOf<String?>(null) }
    var fullscreenDocument by remember { mutableStateOf<DocumentPreviewData?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var audioRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordedAudioFile by remember { mutableStateOf<File?>(null) }
    var liveRecognizedText by remember { mutableStateOf("") }
    var activeSpeechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    val audioAmplitudes = remember { mutableStateListOf<Float>(0.2f, 0.5f, 0.3f, 0.7f, 0.4f, 0.6f) }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            audioAmplitudes.clear()
            audioAmplitudes.addAll(listOf(0.2f, 0.4f, 0.3f, 0.5f))
            while (isRecording) {
                kotlinx.coroutines.delay(100)
                val amp = try { audioRecorder?.maxAmplitude ?: 0 } catch (_: Exception) { 0 }
                val norm = (amp / 32767f).coerceIn(0.1f, 1f)
                audioAmplitudes.add(norm)
                if (audioAmplitudes.size > 20) audioAmplitudes.removeAt(0)
            }
        }
    }

    var messages by remember { mutableStateOf(initialMessages) }
    LaunchedEffect(initialMessages) {
        messages = initialMessages
        pendingAttachments.clear()
        editingImageBase64 = null
        messageText = ""
    }
    LaunchedEffect(messages) {
        onMessagesChange(messages)
    }
    var isLoading by remember { mutableStateOf(false) }
    var loadingText by remember { mutableStateOf("Otho está pensando...") }
    val listState = rememberLazyListState()

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isRecording = false
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.getOrNull(0)
            if (!spokenText.isNullOrBlank()) {
                messageText = spokenText
                Toast.makeText(context, "Fala convertida em texto!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun launchSystemSpeechRecognition() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Fale com o Otho...")
            }
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Reconhecimento de voz indisponível neste aparelho.", Toast.LENGTH_SHORT).show()
        }
    }

    fun startAudioRecording() {
        isRecording = true
        liveRecognizedText = ""

        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            try {
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                activeSpeechRecognizer = recognizer
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                }
                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {}
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onError(error: Int) {
                        activeSpeechRecognizer = null
                        if (liveRecognizedText.isBlank()) {
                            launchSystemSpeechRecognition()
                        }
                    }
                    override fun onResults(results: Bundle?) {
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull()
                        if (!text.isNullOrBlank()) {
                            liveRecognizedText = text
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull()
                        if (!text.isNullOrBlank()) {
                            liveRecognizedText = text
                        }
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                recognizer.startListening(intent)
            } catch (_: Exception) {
                activeSpeechRecognizer = null
                launchSystemSpeechRecognition()
            }
        } else {
            launchSystemSpeechRecognition()
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            startAudioRecording()
        } else {
            Toast.makeText(context, "Permissão de microfone negada.", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        showAttachmentDialog = false
        if (bitmap != null) {
            scope.launch {
                val name = "Foto_${System.currentTimeMillis()}.jpg"
                val id = java.util.UUID.randomUUID().toString()
                val pending = PendingAttachment(
                    id = id,
                    name = name,
                    base64 = null,
                    mimeType = "image/jpeg",
                    isLoading = true
                )
                pendingAttachments.add(pending)

                val b64 = withContext(Dispatchers.IO) {
                    bitmapToBase64(bitmap)
                }

                val index = pendingAttachments.indexOfFirst { it.id == id }
                if (index != -1) {
                    if (b64 != null) {
                        pendingAttachments[index] = pendingAttachments[index].copy(
                            base64 = b64,
                            isLoading = false
                        )
                    } else {
                        pendingAttachments[index] = pendingAttachments[index].copy(
                            isLoading = false,
                            errorMessage = "Erro ao processar foto"
                        )
                    }
                }
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        showAttachmentDialog = false
        if (uris.isNotEmpty()) {
            scope.launch {
                for (uri in uris) {
                    val name = getFileNameFromUri(context, uri)
                    val mimeType = getMimeTypeFromUri(context, uri)
                    val id = java.util.UUID.randomUUID().toString()
                    val pending = PendingAttachment(
                        id = id,
                        name = name,
                        uri = uri,
                        base64 = null,
                        mimeType = mimeType,
                        isLoading = true
                    )
                    pendingAttachments.add(pending)

                    val b64 = withContext(Dispatchers.IO) {
                        uriToBase64(context, uri)
                    }

                    val index = pendingAttachments.indexOfFirst { it.id == id }
                    if (index != -1) {
                        if (b64 != null) {
                            pendingAttachments[index] = pendingAttachments[index].copy(
                                base64 = b64,
                                isLoading = false
                            )
                        } else {
                            pendingAttachments[index] = pendingAttachments[index].copy(
                                isLoading = false,
                                errorMessage = "Erro ao carregar imagem"
                            )
                        }
                    }
                }
            }
        }
    }

    val fileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        showAttachmentDialog = false
        if (uris.isNotEmpty()) {
            scope.launch {
                for (uri in uris) {
                    val name = getFileNameFromUri(context, uri)
                    val mimeType = getMimeTypeFromUri(context, uri)
                    val id = java.util.UUID.randomUUID().toString()
                    val pending = PendingAttachment(
                        id = id,
                        name = name,
                        uri = uri,
                        base64 = null,
                        mimeType = mimeType,
                        isLoading = true
                    )
                    pendingAttachments.add(pending)

                    val b64 = withContext(Dispatchers.IO) {
                        uriToBase64(context, uri)
                    }

                    val index = pendingAttachments.indexOfFirst { it.id == id }
                    if (index != -1) {
                        if (b64 != null) {
                            pendingAttachments[index] = pendingAttachments[index].copy(
                                base64 = b64,
                                isLoading = false
                            )
                        } else {
                            pendingAttachments[index] = pendingAttachments[index].copy(
                                isLoading = false,
                                errorMessage = "Erro ao carregar arquivo"
                            )
                        }
                    }
                }
            }
        }
    }

    val bgColor = if (isDarkTheme) Color.Black else Color.White
    val cardColor = if (isDarkTheme) Color(0xFF141416) else Color(0xFFF3F4F6)
    val drawerBgColor = if (isDarkTheme) Color(0xFF0F0F10) else Color(0xFFFFFFFF)
    val inputBgColor = if (isDarkTheme) Color(0xFF141416) else Color(0xFFFFFFFF)
    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFFD1D5DB) else Color(0xFF4B5563)
    val iconColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val aiBubbleColor = if (isDarkTheme) Color(0xFF1F1F23) else Color(0xFFE5E7EB)
    val userBubbleColor = aiBubbleColor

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
                    avatarUrl = avatarUrl,
                    isDarkTheme = isDarkTheme,
                    chatHistory = chatHistory,
                    chatMessagesMap = chatMessagesMap,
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
                    onChatItemClick = { chatItem ->
                        scope.launch { drawerState.close() }
                        onChatItemClick(chatItem)
                    },
                    onChatDeleted = onChatDeleted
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
                var topBarHeight by remember { mutableStateOf(0) }
                val density = LocalDensity.current
                val topBarHeightDp = with(density) { topBarHeight.toDp() }

                // Top Bar (Solid header covering status bar, compact padding below icons)
                val topBarBgColor = if (isDarkTheme) Color.Black else Color.White
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .zIndex(1f)
                        .onGloballyPositioned { topBarHeight = it.size.height },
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
                                text = strings.howCanIHelp,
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
                            contentPadding = PaddingValues(
                                top = if (topBarHeightDp > 0.dp) topBarHeightDp + 12.dp else 100.dp,
                                bottom = 100.dp,
                                start = 20.dp,
                                end = 20.dp
                            ),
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
                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            modifier = Modifier.widthIn(max = 290.dp)
                                        ) {
                                            val hasUserImage = !msg.imageUrl.isNullOrBlank() || !msg.imageBase64.isNullOrBlank()
                                            val isUserImgFile = msg.fileName?.let { name ->
                                                name.endsWith(".jpg", true) || name.endsWith(".png", true) || name.endsWith(".jpeg", true) || name.endsWith(".webp", true)
                                            } ?: false
                                            val hasUserDoc = (!msg.fileUrl.isNullOrBlank() || !msg.fileName.isNullOrBlank()) && !isUserImgFile

                                            if (hasUserDoc) {
                                                val docSource = msg.fileUrl?.takeIf { it.isNotBlank() } 
                                                    ?: msg.imageBase64?.takeIf { it.isNotBlank() } 
                                                    ?: msg.imageUrl?.takeIf { it.isNotBlank() } 
                                                    ?: ("data:text/plain;base64," + Base64.encodeToString("Conteúdo do documento: ${msg.fileName ?: "Arquivo"}\nVisualização do documento.".toByteArray(), Base64.NO_WRAP))
                                                val docName = msg.fileName ?: "Documento"
                                                val docType = msg.fileType ?: "DOC"
                                                Surface(
                                                    modifier = Modifier
                                                        .widthIn(max = 240.dp)
                                                        .clickable {
                                                            Toast.makeText(context, "Abrindo documento...", Toast.LENGTH_SHORT).show()
                                                            fullscreenDocument = DocumentPreviewData(
                                                                url = docSource,
                                                                name = docName,
                                                                type = docType
                                                            )
                                                        },
                                                    shape = RoundedCornerShape(16.dp),
                                                    color = cardColor,
                                                    border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE5E7EB))
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(12.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        UnifiedFileIcon(
                                                            fileName = docName,
                                                            fileType = docType,
                                                            sizeDp = 38,
                                                            isDarkTheme = isDarkTheme
                                                        )
                                                        Spacer(modifier = Modifier.width(10.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = docName,
                                                                fontSize = 14.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = textColor,
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(8.dp))
                                            }

                                            val imageList = mutableListOf<String>()
                                            if (!msg.imageBase64List.isNullOrEmpty()) {
                                                imageList.addAll(msg.imageBase64List!!)
                                            } else {
                                                val single = msg.imageUrl ?: msg.imageBase64
                                                if (!single.isNullOrBlank()) {
                                                    imageList.add(single)
                                                }
                                            }

                                            if (imageList.isNotEmpty()) {
                                                if (imageList.size == 1) {
                                                    val rawModel = imageList.first()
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
                                                            contentDescription = "Imagem enviada",
                                                            modifier = Modifier
                                                                .widthIn(max = 200.dp)
                                                                .heightIn(max = 160.dp)
                                                                .clip(RoundedCornerShape(14.dp))
                                                                .clickable { fullscreenImageBase64 = rawModel },
                                                            contentScale = ContentScale.Crop
                                                        )
                                                    }
                                                } else {
                                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        for (rowImages in imageList.chunked(3)) {
                                                            Row(
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                            ) {
                                                                for (rawModel in rowImages) {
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
                                                                            contentDescription = "Imagem enviada",
                                                                            modifier = Modifier
                                                                                .size(76.dp)
                                                                                .clip(RoundedCornerShape(10.dp))
                                                                                .clickable { fullscreenImageBase64 = rawModel },
                                                                            contentScale = ContentScale.Crop
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                if (msg.text.isNotBlank()) {
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                }
                                            }
                                            val userDisplayText = msg.text.trim()
                                            val showUserText = userDisplayText.isNotBlank() && !isCodeOrBase64Data(userDisplayText)
                                            if (showUserText) {
                                                Surface(
                                                    shape = RoundedCornerShape(18.dp),
                                                    color = userBubbleColor,
                                                    modifier = Modifier.clickable {
                                                        clipboardManager.setText(AnnotatedString(userDisplayText))
                                                        Toast.makeText(context, "Texto copiado para a área de transferência", Toast.LENGTH_SHORT).show()
                                                    }
                                                ) {
                                                    Text(
                                                        text = userDisplayText,
                                                        fontSize = (15 * fontScale).sp,
                                                        color = textColor,
                                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                        ) {
                                            val hasImage = !msg.imageUrl.isNullOrBlank() || !msg.imageBase64.isNullOrBlank()
                                            val isAiImgFile = msg.fileName?.let { name ->
                                                name.endsWith(".jpg", true) || name.endsWith(".png", true) || name.endsWith(".jpeg", true) || name.endsWith(".webp", true)
                                            } ?: false
                                            val hasDoc = (!msg.fileUrl.isNullOrBlank() || !msg.fileName.isNullOrBlank()) && !isAiImgFile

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
                                                            .widthIn(max = 240.dp)
                                                            .heightIn(max = 180.dp)
                                                            .clip(RoundedCornerShape(14.dp))
                                                            .clickable { fullscreenImageBase64 = rawModel },
                                                        contentScale = ContentScale.Crop
                                                    )
                                                    Spacer(modifier = Modifier.height(12.dp))
                                                }
                                            }

                                            if (hasDoc) {
                                                val docSource = msg.fileUrl?.takeIf { it.isNotBlank() } 
                                                    ?: msg.imageBase64?.takeIf { it.isNotBlank() } 
                                                    ?: msg.imageUrl?.takeIf { it.isNotBlank() } 
                                                    ?: ("data:text/plain;base64," + Base64.encodeToString("Conteúdo do documento: ${msg.fileName ?: "Arquivo"}\nVisualização do documento.".toByteArray(), Base64.NO_WRAP))
                                                val docName = msg.fileName ?: "Documento"
                                                val docType = msg.fileType ?: "DOC"
                                                Surface(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            Toast.makeText(context, "Abrindo documento...", Toast.LENGTH_SHORT).show()
                                                            fullscreenDocument = DocumentPreviewData(
                                                                url = docSource,
                                                                name = docName,
                                                                type = docType
                                                            )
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
                                                        UnifiedFileIcon(
                                                            fileName = msg.fileName ?: "Documento",
                                                            fileType = msg.fileType,
                                                            sizeDp = 44,
                                                            isDarkTheme = isDarkTheme
                                                        )
                                                        Spacer(modifier = Modifier.width(12.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = msg.fileName ?: "Documento",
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

                                            val aiDisplayText = msg.text.trim()
                                            val showAiText = aiDisplayText.isNotBlank() && !isCodeOrBase64Data(aiDisplayText)
                                            if (showAiText) {
                                                Markdown(content = aiDisplayText)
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
                                                                    val resp = onSendMessage(lastUserMsg, null, null, null, null, null)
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
                                                    val docSource = msg.fileUrl?.takeIf { it.isNotBlank() } 
                                                        ?: msg.imageBase64?.takeIf { it.isNotBlank() } 
                                                        ?: msg.imageUrl?.takeIf { it.isNotBlank() } 
                                                        ?: ("data:text/plain;base64," + Base64.encodeToString("Conteúdo do documento: ${msg.fileName ?: "Arquivo"}\nVisualização do documento.".toByteArray(), Base64.NO_WRAP))
                                                    val docName = msg.fileName ?: "Documento"
                                                    val docType = msg.fileType ?: "DOC"
                                                    // Visualizar
                                                    Row(
                                                        modifier = Modifier
                                                            .clickable {
                                                                Toast.makeText(context, "Visualizando documento...", Toast.LENGTH_SHORT).show()
                                                                fullscreenDocument = DocumentPreviewData(
                                                                    url = docSource,
                                                                    name = docName,
                                                                    type = docType
                                                                )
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
                                                                saveFileToDownloads(context, docSource, docName)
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
                                                                shareFile(context, docSource, docName)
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
                                                                    val resp = onSendMessage(lastUserMsg, null, null, null, null, null)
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
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.Start
                                    ) {
                                        PulsingThinkingIndicator(color = subTextColor)
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Chat Input Bar (Pinned at bottom, clean container)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        color = inputBgColor,
                        shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
                        border = if (isDarkTheme) null else BorderStroke(1.dp, Color(0xFFE5E7EB))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            if (isRecording) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    // 1. Left: X cancel button
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(if (isDarkTheme) Color(0xFF2C2C2E) else Color(0xFFE5E7EB))
                                            .clickable {
                                                try {
                                                    audioRecorder?.stop()
                                                    audioRecorder?.release()
                                                } catch (_: Exception) {}
                                                audioRecorder = null
                                                try {
                                                    activeSpeechRecognizer?.stopListening()
                                                    activeSpeechRecognizer?.destroy()
                                                } catch (_: Exception) {}
                                                activeSpeechRecognizer = null
                                                recordedAudioFile?.delete()
                                                recordedAudioFile = null
                                                liveRecognizedText = ""
                                                isRecording = false
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = "✕", fontSize = 13.sp, color = textColor, fontWeight = FontWeight.Bold)
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    // 2. Center: Live Transcribed Text & Sound Wave Visualization
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(28.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val displayAmplitudes = if (audioAmplitudes.isNotEmpty()) audioAmplitudes else listOf(0.3f, 0.5f, 0.4f, 0.6f)
                                        displayAmplitudes.take(6).forEach { amp ->
                                            Box(
                                                modifier = Modifier
                                                    .width(3.dp)
                                                    .height((amp * 24.dp.value).dp.coerceIn(4.dp, 24.dp))
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(if (isDarkTheme) Color.White else Color.Black)
                                            )
                                        }

                                        Text(
                                            text = liveRecognizedText.ifBlank { "Ouvindo sua voz..." },
                                            color = textColor,
                                            fontSize = 13.sp,
                                            fontStyle = if (liveRecognizedText.isBlank()) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(start = 4.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    // 3. Right: Stop button & Send arrow button
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        // Stop button (converts voice to text into text box)
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(if (isDarkTheme) Color(0xFF2C2C30) else Color(0xFFE5E7EB))
                                                .clickable {
                                                    scope.launch {
                                                        try { audioRecorder?.stop(); audioRecorder?.release() } catch (_: Exception) {}
                                                        audioRecorder = null
                                                        try { activeSpeechRecognizer?.stopListening(); activeSpeechRecognizer?.destroy() } catch (_: Exception) {}
                                                        activeSpeechRecognizer = null

                                                        val file = recordedAudioFile
                                                        val b64Audio = if (file != null && file.exists()) {
                                                            try { Base64.encodeToString(file.readBytes(), Base64.NO_WRAP) } catch (_: Exception) { null }
                                                        } else null

                                                        var finalText = liveRecognizedText.trim()
                                                        if (finalText.isBlank() && !b64Audio.isNullOrBlank()) {
                                                            val whisperRes = com.app.otho.network.ChatApiClient.transcribeAudioWithWhisper(b64Audio)
                                                            if (!whisperRes.isNullOrBlank()) finalText = whisperRes
                                                        }

                                                        if (finalText.isNotBlank()) {
                                                            messageText = finalText
                                                            Toast.makeText(context, "Voz convertida em texto!", Toast.LENGTH_SHORT).show()
                                                        } else {
                                                            Toast.makeText(context, "Nenhuma fala detectada.", Toast.LENGTH_SHORT).show()
                                                        }

                                                        isRecording = false
                                                        recordedAudioFile = null
                                                        liveRecognizedText = ""
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .clip(RoundedCornerShape(2.dp))
                                                    .background(Color(0xFFEF4444))
                                            )
                                        }

                                        // Send arrow button (transcribes & sends directly as text message)
                                        IconButton(
                                            onClick = {
                                                scope.launch {
                                                    try { audioRecorder?.stop(); audioRecorder?.release() } catch (_: Exception) {}
                                                    audioRecorder = null
                                                    try { activeSpeechRecognizer?.stopListening(); activeSpeechRecognizer?.destroy() } catch (_: Exception) {}
                                                    activeSpeechRecognizer = null

                                                    val file = recordedAudioFile
                                                    val b64Audio = if (file != null && file.exists()) {
                                                        try { Base64.encodeToString(file.readBytes(), Base64.NO_WRAP) } catch (_: Exception) { null }
                                                    } else null

                                                    var finalText = liveRecognizedText.trim()
                                                    if (finalText.isBlank() && !b64Audio.isNullOrBlank()) {
                                                        val whisperRes = com.app.otho.network.ChatApiClient.transcribeAudioWithWhisper(b64Audio)
                                                        if (!whisperRes.isNullOrBlank()) finalText = whisperRes
                                                    }

                                                    if (finalText.isBlank()) {
                                                        finalText = "Mensagem de voz"
                                                    }

                                                    isRecording = false
                                                    recordedAudioFile = null
                                                    liveRecognizedText = ""

                                                    // Add user message as PLAIN TEXT in chat
                                                    messages = messages + ChatMessage(text = finalText, isUser = true)
                                                    isLoading = true
                                                    try {
                                                        val resp = onSendMessage(finalText, b64Audio, null, null, "audio/3gp", null)
                                                        messages = messages + ChatMessage(
                                                            text = resp.reply ?: "Resposta do Otho",
                                                            isUser = false,
                                                            imageUrl = resp.imageUrl,
                                                            imageBase64 = resp.imageBase64
                                                        )
                                                    } catch (e: Exception) {
                                                        messages = messages + ChatMessage(text = "Erro ao processar mensagem: ${e.localizedMessage}", isUser = false)
                                                    }
                                                    isLoading = false
                                                }
                                            },
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(if (isDarkTheme) Color.White else Color.Black)
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_arrow_up),
                                                contentDescription = "Enviar",
                                                tint = if (isDarkTheme) Color.Black else Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            } else {

                            if (editingImageBase64 != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp)
                                        .padding(bottom = 6.dp),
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
                                        text = "Editando imagem selecionada",
                                        fontSize = 13.sp,
                                        color = textColor,
                                        maxLines = 1,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.7f))
                                            .clickable { editingImageBase64 = null },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = "✕", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            if (pendingAttachments.isNotEmpty()) {
                                LazyRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp, start = 4.dp, end = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(pendingAttachments, key = { it.id }) { attachment ->
                                        AttachmentPreviewCard(
                                            attachment = attachment,
                                            isDarkTheme = isDarkTheme,
                                            textColor = textColor,
                                            subTextColor = subTextColor,
                                            onRemove = { pendingAttachments.remove(attachment) },
                                            onRetry = {
                                                scope.launch {
                                                    val index = pendingAttachments.indexOfFirst { it.id == attachment.id }
                                                    if (index != -1) {
                                                        pendingAttachments[index] = attachment.copy(isLoading = true, errorMessage = null)
                                                        val b64 = if (attachment.uri != null) {
                                                            withContext(Dispatchers.IO) { uriToBase64(context, attachment.uri) }
                                                        } else null
                                                        val updatedIndex = pendingAttachments.indexOfFirst { it.id == attachment.id }
                                                        if (updatedIndex != -1) {
                                                            if (b64 != null) {
                                                                pendingAttachments[updatedIndex] = pendingAttachments[updatedIndex].copy(base64 = b64, isLoading = false)
                                                            } else {
                                                                pendingAttachments[updatedIndex] = pendingAttachments[updatedIndex].copy(isLoading = false, errorMessage = "Falha ao carregar")
                                                            }
                                                        }
                                                    }
                                                }
                                            },
                                            onFullscreen = { b64 ->
                                                fullscreenImageBase64 = b64
                                            },
                                            onDocumentFullscreen = { doc ->
                                                fullscreenDocument = doc
                                            }
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                IconButton(
                                    onClick = { showAttachmentDialog = true },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_add),
                                        contentDescription = "Adicionar anexo",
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
                                            text = strings.askOtho,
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
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                            val hasContent = messageText.isNotBlank() || pendingAttachments.isNotEmpty() || editingImageBase64 != null

                            IconButton(
                                onClick = {
                                    if (hasContent && !isLoading) {
                                        if (pendingAttachments.any { it.isLoading }) {
                                            Toast.makeText(context, "Aguarde o carregamento dos anexos...", Toast.LENGTH_SHORT).show()
                                            return@IconButton
                                        }
                                        if (pendingAttachments.any { it.errorMessage != null }) {
                                            Toast.makeText(context, "Remova ou tente novamente os arquivos com erro.", Toast.LENGTH_SHORT).show()
                                            return@IconButton
                                        }

                                        val textToSend = messageText.trim()

                                        val processedAttachments = pendingAttachments.map { att ->
                                            val b64 = att.base64 ?: att.uri?.let { uriToBase64(context, it) }
                                            att.copy(base64 = b64)
                                        }

                                        val imageAttachments = processedAttachments.filter { att ->
                                            att.mimeType.startsWith("image/") || 
                                            att.name.endsWith(".jpg", true) || 
                                            att.name.endsWith(".png", true) || 
                                            att.name.endsWith(".jpeg", true) || 
                                            att.name.endsWith(".webp", true) ||
                                            att.name.endsWith(".gif", true)
                                        }.mapNotNull { it.base64 }

                                        val allImages = mutableListOf<String>()
                                        if (editingImageBase64 != null) {
                                            allImages.add(editingImageBase64!!)
                                        }
                                        imageAttachments.forEach { b64 ->
                                            if (!allImages.contains(b64)) {
                                                allImages.add(b64)
                                            }
                                        }

                                        if (allImages.isEmpty()) {
                                            val lower = textToSend.lowercase()
                                            val isEditingIntent = listOf("mude", "altere", "remova", "adicione", "coloque", "edite", "estilo", "fundo").any { lower.contains(it) }
                                            if (isEditingIntent) {
                                                messages.lastOrNull { !it.isUser && (!it.imageUrl.isNullOrBlank() || !it.imageBase64.isNullOrBlank()) }?.let { 
                                                    it.imageBase64?.let { b64 -> allImages.add(b64) } ?: it.imageUrl?.let { url -> allImages.add(url) }
                                                }
                                            }
                                        }

                                        val imageBase64ToSend = allImages.firstOrNull()

                                        val firstDoc = processedAttachments.firstOrNull { att ->
                                            val isImg = att.mimeType.startsWith("image/") || 
                                                        att.name.endsWith(".jpg", true) || 
                                                        att.name.endsWith(".png", true) || 
                                                        att.name.endsWith(".jpeg", true) || 
                                                        att.name.endsWith(".webp", true) ||
                                                        att.name.endsWith(".gif", true)
                                            !isImg
                                        }
                                        val fileUrlToSend = firstDoc?.uri?.toString() ?: firstDoc?.base64
                                        val fileNameToSend = firstDoc?.name
                                        val fileTypeToSend = fileNameToSend?.substringAfterLast('.')?.uppercase()

                                        val payloadToSend: Any? = if (allImages.isNotEmpty()) allImages else (imageBase64ToSend ?: firstDoc?.base64)

                                        val attachmentsToUpload = processedAttachments.filter { att ->
                                            val isImg = att.mimeType.startsWith("image/") || 
                                                        att.name.endsWith(".jpg", true) || 
                                                        att.name.endsWith(".png", true) || 
                                                        att.name.endsWith(".jpeg", true) || 
                                                        att.name.endsWith(".webp", true) ||
                                                        att.name.endsWith(".gif", true)
                                            !isImg
                                        }.toList()
                                        val imagesToUpload = allImages.toList()

                                        messageText = ""
                                        pendingAttachments.clear()
                                        editingImageBase64 = null

                                        if (attachmentsToUpload.isNotEmpty() || imagesToUpload.isNotEmpty()) {
                                            scope.launch(Dispatchers.IO) {
                                                for (att in attachmentsToUpload) {
                                                    val b64 = att.base64
                                                    if (b64 != null) {
                                                        val cleanB64 = com.app.otho.network.sanitizeBase64(b64)
                                                        if (!cleanB64.isNullOrBlank()) {
                                                            val ext = att.name.substringAfterLast('.', "").uppercase()
                                                            val isImageAtt = att.mimeType.startsWith("image/") || ext in listOf("PNG", "JPG", "JPEG", "WEBP", "GIF")
                                                            val fType = when {
                                                                isImageAtt -> "IMAGE"
                                                                ext == "PDF" -> "PDF"
                                                                ext in listOf("DOC", "DOCX") -> "WORD"
                                                                ext in listOf("XLS", "XLSX", "CSV") -> "EXCEL"
                                                                ext in listOf("PPT", "PPTX") -> "PPT"
                                                                ext == "TXT" -> "TXT"
                                                                else -> "PDF"
                                                            }

                                                            val localStoredFile = com.app.otho.data.StoredLibraryFile(
                                                                id = java.util.UUID.randomUUID().toString(),
                                                                name = att.name,
                                                                fileSize = "Documento",
                                                                fileType = fType,
                                                                date = "Hoje",
                                                                fileUrl = b64,
                                                                badgeText = null
                                                            )
                                                            com.app.otho.data.LibraryStorageManager.addFile(context, localStoredFile)

                                                            if (userEmail.isNotBlank()) {
                                                                try {
                                                                    val uploaded = com.app.otho.network.ChatApiClient.uploadLibraryFile(
                                                                        userEmail = userEmail,
                                                                        name = att.name,
                                                                        fileType = fType,
                                                                        fileSize = "Documento",
                                                                        fileBase64 = cleanB64,
                                                                        badgeText = null
                                                                    )
                                                                    if (uploaded != null) {
                                                                        com.app.otho.data.LibraryStorageManager.deleteFile(context, localStoredFile.id)
                                                                        com.app.otho.data.LibraryStorageManager.addFile(
                                                                            context,
                                                                            com.app.otho.data.StoredLibraryFile(
                                                                                id = uploaded.id,
                                                                                name = uploaded.name,
                                                                                fileSize = uploaded.fileSize,
                                                                                fileType = uploaded.fileType,
                                                                                date = uploaded.createdAt?.substringBefore("T") ?: "Hoje",
                                                                                fileUrl = uploaded.fileUrl,
                                                                                badgeText = uploaded.badgeText
                                                                            )
                                                                        )
                                                                    }
                                                                } catch (_: Exception) {}
                                                            }
                                                        }
                                                    }
                                                }

                                                for ((idx, imgB64) in imagesToUpload.withIndex()) {
                                                    if (attachmentsToUpload.any { it.base64 == imgB64 }) continue

                                                    val cleanB64 = com.app.otho.network.sanitizeBase64(imgB64)
                                                    if (!cleanB64.isNullOrBlank()) {
                                                        val imgName = "Imagem_${System.currentTimeMillis()}_$idx.png"
                                                        val localStoredFile = com.app.otho.data.StoredLibraryFile(
                                                            id = java.util.UUID.randomUUID().toString(),
                                                            name = imgName,
                                                            fileSize = "Imagem",
                                                            fileType = "IMAGE",
                                                            date = "Hoje",
                                                            fileUrl = imgB64,
                                                            badgeText = null
                                                        )
                                                        com.app.otho.data.LibraryStorageManager.addFile(context, localStoredFile)

                                                        if (userEmail.isNotBlank()) {
                                                            try {
                                                                val uploaded = com.app.otho.network.ChatApiClient.uploadLibraryFile(
                                                                    userEmail = userEmail,
                                                                    name = imgName,
                                                                    fileType = "IMAGE",
                                                                    fileSize = "Imagem",
                                                                    fileBase64 = cleanB64,
                                                                    badgeText = null
                                                                )
                                                                if (uploaded != null) {
                                                                    com.app.otho.data.LibraryStorageManager.deleteFile(context, localStoredFile.id)
                                                                    com.app.otho.data.LibraryStorageManager.addFile(
                                                                        context,
                                                                        com.app.otho.data.StoredLibraryFile(
                                                                            id = uploaded.id,
                                                                            name = uploaded.name,
                                                                            fileSize = uploaded.fileSize,
                                                                            fileType = uploaded.fileType,
                                                                            date = uploaded.createdAt?.substringBefore("T") ?: "Hoje",
                                                                            fileUrl = uploaded.fileUrl,
                                                                            badgeText = uploaded.badgeText
                                                                        )
                                                                    )
                                                                }
                                                            } catch (_: Exception) {}
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        val imageKeywords = listOf(
                                            "crie uma imagem", "gere uma imagem", "cria uma imagem", "gera uma imagem",
                                            "desenhe", "desenha", "faça um desenho", "faça uma foto", "crie um desenho",
                                            "crie uma arte", "crie um logo", "crie uma ilustração", "gerar imagem",
                                            "criar imagem", "generate image", "draw", "create image", "make a picture",
                                            "foto de", "imagem de", "desenho de", "ilustração de", "paisagem", "foto", "arte", "logo", "carro", "recraft"
                                        )
                                        val isImg = imageKeywords.any { textToSend.lowercase().contains(it) } || editingImageBase64 != null || pendingAttachments.any { it.mimeType.startsWith("image/") }
                                        loadingText = if (isImg) "Otho está criando..." else "Otho está digitando..."

                                        messages = messages + ChatMessage(
                                            text = textToSend,
                                            isUser = true,
                                            imageBase64 = imageBase64ToSend,
                                            imageBase64List = allImages.takeIf { it.size > 1 },
                                            fileUrl = fileUrlToSend,
                                            fileName = fileNameToSend,
                                            fileType = fileTypeToSend
                                        )
                                        isLoading = true

                                        val mimeTypeToSend = firstDoc?.mimeType ?: if (allImages.isNotEmpty()) "image/jpeg" else null
                                        val fileSizeToSend = if (firstDoc != null) "Documento" else null

                                        scope.launch(Dispatchers.IO) {
                                            val attachmentsToUpload = processedAttachments.toList()
                                            val imagesToUpload = allImages.toList()

                                            val uploadedUrls = mutableListOf<String>()

                                            for (att in attachmentsToUpload) {
                                                val b64 = att.base64
                                                if (b64 != null) {
                                                    val cleanB64 = com.app.otho.network.sanitizeBase64(b64)
                                                    if (!cleanB64.isNullOrBlank()) {
                                                        val ext = att.name.substringAfterLast('.', "").uppercase()
                                                        val isImageAtt = att.mimeType.startsWith("image/") || ext in listOf("PNG", "JPG", "JPEG", "WEBP", "GIF")
                                                        val fType = when {
                                                            isImageAtt -> "IMAGE"
                                                            ext == "PDF" -> "PDF"
                                                            ext in listOf("DOC", "DOCX") -> "WORD"
                                                            ext in listOf("XLS", "XLSX", "CSV") -> "EXCEL"
                                                            ext in listOf("PPT", "PPTX") -> "PPT"
                                                            ext == "TXT" -> "TXT"
                                                            else -> "PDF"
                                                        }

                                                        val localStoredFile = com.app.otho.data.StoredLibraryFile(
                                                            id = java.util.UUID.randomUUID().toString(),
                                                            name = att.name,
                                                            fileSize = "Documento",
                                                            fileType = fType,
                                                            date = "Hoje",
                                                            fileUrl = b64,
                                                            badgeText = null
                                                        )
                                                        com.app.otho.data.LibraryStorageManager.addFile(context, localStoredFile)

                                                        if (userEmail.isNotBlank()) {
                                                            try {
                                                                val uploaded = com.app.otho.network.ChatApiClient.uploadLibraryFile(
                                                                    userEmail = userEmail,
                                                                    name = att.name,
                                                                    fileType = fType,
                                                                    fileSize = "Documento",
                                                                    fileBase64 = cleanB64,
                                                                    badgeText = null
                                                                )
                                                                if (uploaded != null) {
                                                                    com.app.otho.data.LibraryStorageManager.deleteFile(context, localStoredFile.id)
                                                                    com.app.otho.data.LibraryStorageManager.addFile(
                                                                        context,
                                                                        com.app.otho.data.StoredLibraryFile(
                                                                            id = uploaded.id,
                                                                            name = uploaded.name,
                                                                            fileSize = uploaded.fileSize,
                                                                            fileType = uploaded.fileType,
                                                                            date = uploaded.createdAt?.substringBefore("T") ?: "Hoje",
                                                                            fileUrl = uploaded.fileUrl,
                                                                            badgeText = uploaded.badgeText
                                                                        )
                                                                    )
                                                                    if (uploaded.fileUrl.isNotBlank()) {
                                                                        uploadedUrls.add(uploaded.fileUrl)
                                                                    }
                                                                }
                                                            } catch (_: Exception) {}
                                                        }
                                                    }
                                                }
                                            }

                                            for ((idx, imgB64) in imagesToUpload.withIndex()) {
                                                if (attachmentsToUpload.any { it.base64 == imgB64 }) continue
                                                if (imgB64.startsWith("http://") || imgB64.startsWith("https://")) {
                                                    uploadedUrls.add(imgB64)
                                                    continue
                                                }

                                                val cleanB64 = com.app.otho.network.sanitizeBase64(imgB64)
                                                if (!cleanB64.isNullOrBlank()) {
                                                    val imgName = "Imagem_${System.currentTimeMillis()}_$idx.png"
                                                    val localStoredFile = com.app.otho.data.StoredLibraryFile(
                                                        id = java.util.UUID.randomUUID().toString(),
                                                        name = imgName,
                                                        fileSize = "Imagem",
                                                        fileType = "IMAGE",
                                                        date = "Hoje",
                                                        fileUrl = imgB64,
                                                        badgeText = null
                                                    )
                                                    com.app.otho.data.LibraryStorageManager.addFile(context, localStoredFile)

                                                    if (userEmail.isNotBlank()) {
                                                        try {
                                                            val uploaded = com.app.otho.network.ChatApiClient.uploadLibraryFile(
                                                                userEmail = userEmail,
                                                                name = imgName,
                                                                fileType = "IMAGE",
                                                                fileSize = "Imagem",
                                                                fileBase64 = cleanB64,
                                                                badgeText = null
                                                            )
                                                            if (uploaded != null) {
                                                                com.app.otho.data.LibraryStorageManager.deleteFile(context, localStoredFile.id)
                                                                com.app.otho.data.LibraryStorageManager.addFile(
                                                                    context,
                                                                    com.app.otho.data.StoredLibraryFile(
                                                                        id = uploaded.id,
                                                                        name = uploaded.name,
                                                                        fileSize = uploaded.fileSize,
                                                                        fileType = uploaded.fileType,
                                                                        date = uploaded.createdAt?.substringBefore("T") ?: "Hoje",
                                                                        fileUrl = uploaded.fileUrl,
                                                                        badgeText = uploaded.badgeText
                                                                    )
                                                                )
                                                                if (uploaded.fileUrl.isNotBlank()) {
                                                                    uploadedUrls.add(uploaded.fileUrl)
                                                                }
                                                            }
                                                        } catch (_: Exception) {}
                                                    }
                                                }
                                            }

                                            val finalPayload = if (uploadedUrls.isNotEmpty()) {
                                                if (uploadedUrls.size == 1) uploadedUrls.first() else uploadedUrls
                                            } else {
                                                payloadToSend
                                            }

                                            var response: ChatResponse? = null
                                            var attempts = 0
                                            val maxAttempts = 3
                                            var lastErr: String? = null

                                            while (attempts < maxAttempts && (response == null || (response.reply.isNullOrBlank() && response.imageUrl.isNullOrBlank() && response.imageBase64.isNullOrBlank()))) {
                                                attempts++
                                                try {
                                                    response = onSendMessage(textToSend, finalPayload, fileNameToSend, fileTypeToSend, mimeTypeToSend, fileSizeToSend)
                                                } catch (e: Exception) {
                                                    lastErr = e.localizedMessage
                                                    if (attempts < maxAttempts) {
                                                        kotlinx.coroutines.delay(2000)
                                                    }
                                                }
                                            }

                                            if (response != null && (!response.reply.isNullOrBlank() || !response.imageUrl.isNullOrBlank() || !response.imageBase64.isNullOrBlank())) {
                                                withContext(Dispatchers.Main) {
                                                    messages = messages + ChatMessage(
                                                        text = response.reply ?: "",
                                                        isUser = false,
                                                        imageUrl = response.imageUrl,
                                                        imageBase64 = response.imageBase64
                                                    )
                                                }
                                            } else {
                                                withContext(Dispatchers.Main) {
                                                    messages = messages + ChatMessage(
                                                        text = "Não foi possível processar seu pedido no momento. ${lastErr ?: "Verifique a conexão e tente novamente."}",
                                                        isUser = false
                                                    )
                                                }
                                            }
                                            withContext(Dispatchers.Main) {
                                                isLoading = false
                                            }
                                        }
                                    } else if (!hasContent && !isLoading) {
                                        val permissionCheck = androidx.core.content.ContextCompat.checkSelfPermission(
                                            context,
                                            android.Manifest.permission.RECORD_AUDIO
                                        )
                                        if (permissionCheck == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                            startAudioRecording()
                                        } else {
                                            permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (hasContent) (if (isDarkTheme) Color.White else Color.Black) else Color.Transparent)
                            ) {
                                Icon(
                                    painter = painterResource(
                                        id = if (hasContent) R.drawable.ic_arrow_up else R.drawable.ic_mic
                                    ),
                                    contentDescription = if (hasContent) "Enviar" else "Áudio",
                                    tint = if (hasContent) (if (isDarkTheme) Color.Black else Color.White) else iconColor,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

                // Attachment Popup Menu matching reference image
                if (showAttachmentDialog) {
                    val menuBottomPadding = if (pendingAttachments.isNotEmpty()) 150.dp else 96.dp
                    Popup(
                        alignment = Alignment.BottomStart,
                        onDismissRequest = { showAttachmentDialog = false }
                    ) {
                        Surface(
                            modifier = Modifier
                                .padding(start = 24.dp, bottom = menuBottomPadding)
                                .width(200.dp),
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
                                        showAttachmentDialog = false
                                        try {
                                            cameraLauncher.launch(null)
                                        } catch (_: Exception) {}
                                    }
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    color = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE5E7EB),
                                    thickness = 1.dp
                                )
                                AttachmentMenuItem(
                                    iconRes = R.drawable.ic_gallery,
                                    title = "Galeria",
                                    textColor = textColor,
                                    onClick = {
                                        showAttachmentDialog = false
                                        try {
                                            galleryLauncher.launch("image/*")
                                        } catch (_: Exception) {}
                                    }
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    color = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE5E7EB),
                                    thickness = 1.dp
                                )
                                AttachmentMenuItem(
                                    iconRes = R.drawable.ic_folder,
                                    title = "Arquivos",
                                    textColor = textColor,
                                    onClick = {
                                        showAttachmentDialog = false
                                        try {
                                            fileLauncher.launch(arrayOf("*/*"))
                                        } catch (_: Exception) {}
                                    }
                                )
                            }
                        }
                    }
                }

                // Fullscreen Image Preview Overlay
                if (fullscreenImageBase64 != null) {
                    FullscreenImageViewer(
                        imageSource = fullscreenImageBase64!!,
                        onDismiss = { fullscreenImageBase64 = null },
                        onSaveImage = { ctx: Context, src: String -> saveImageToGallery(ctx, src) }
                    )
                }

                // Fullscreen Document Preview Overlay
                if (fullscreenDocument != null) {
                    DocumentViewerDialog(
                        document = fullscreenDocument!!,
                        onDismiss = { fullscreenDocument = null }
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
