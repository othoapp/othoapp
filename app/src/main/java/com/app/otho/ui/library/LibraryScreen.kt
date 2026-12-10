package com.app.otho.ui.library

import android.net.Uri
import android.widget.Toast
import com.app.otho.data.formatFileSize
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.app.otho.R
import com.app.otho.data.LibraryStorageManager
import com.app.otho.data.LocalAppStrings
import com.app.otho.data.StoredLibraryFile
import com.app.otho.network.ChatApiClient
import com.app.otho.ui.home.DocumentPreviewData
import com.app.otho.ui.home.DocumentViewerDialog
import com.app.otho.ui.home.FullscreenImageViewer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LibraryFile(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val size: String,
    val date: String,
    val type: FileType,
    val badgeText: String? = null,
    val fileUrl: String = "",
    val cardColor: Color = Color(0xFF1E1E22)
)

enum class FileType {
    IMAGE, LOGO, PDF, EXCEL, PPT, WORD, TXT
}

@Composable
fun LibraryScreen(
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = false,
    userEmail: String = "",
    onBackClick: () -> Unit = {},
    onFileDeleted: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("") }
    if (selectedFilter.isEmpty()) selectedFilter = strings.all

    var fullscreenImageBase64 by remember { mutableStateOf<String?>(null) }
    var fullscreenDocument by remember { mutableStateOf<DocumentPreviewData?>(null) }

    val bgColor = if (isDarkTheme) Color.Black else Color(0xFFF9FAFB)
    val cardColor = if (isDarkTheme) Color(0xFF141416) else Color(0xFFFFFFFF)
    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)

    val files = remember { mutableStateListOf<LibraryFile>() }

    fun refreshLocalFiles() {
        val stored = LibraryStorageManager.loadFiles(context)
        files.clear()
        stored.forEach { s ->
            val ext = s.name.substringAfterLast('.', "").uppercase()
            val fType = when {
                ext in listOf("PNG", "JPG", "JPEG", "WEBP", "GIF") -> FileType.IMAGE
                ext == "PDF" -> FileType.PDF
                ext in listOf("XLS", "XLSX", "CSV") -> FileType.EXCEL
                ext in listOf("PPT", "PPTX") -> FileType.PPT
                ext in listOf("DOC", "DOCX") -> FileType.WORD
                ext == "TXT" -> FileType.TXT
                s.fileType.uppercase() in listOf("IMAGE", "PNG", "JPG", "JPEG", "WEBP") -> FileType.IMAGE
                s.fileType.uppercase() == "LOGO" -> FileType.LOGO
                s.fileType.uppercase() == "PDF" -> FileType.PDF
                s.fileType.uppercase() in listOf("EXCEL", "XLSX", "XLS", "CSV") -> FileType.EXCEL
                s.fileType.uppercase() in listOf("PPT", "PPTX") -> FileType.PPT
                s.fileType.uppercase() in listOf("WORD", "DOC", "DOCX") -> FileType.WORD
                s.fileType.uppercase() == "TXT" -> FileType.TXT
                else -> FileType.PDF
            }
            files.add(
                LibraryFile(
                    id = s.id,
                    name = s.name,
                    size = s.fileSize,
                    date = s.date,
                    type = fType,
                    badgeText = s.badgeText,
                    fileUrl = s.fileUrl
                )
            )
        }
    }

    LaunchedEffect(userEmail) {
        refreshLocalFiles()
        if (userEmail.isNotBlank()) {
            try {
                val remoteFiles = ChatApiClient.getLibraryFiles(userEmail)
                if (remoteFiles.isNotEmpty()) {
                    val newStoredFiles = remoteFiles.map { dto ->
                        StoredLibraryFile(
                            id = dto.id,
                            name = dto.name,
                            fileSize = dto.fileSize,
                            fileType = dto.fileType,
                            date = dto.createdAt?.substringBefore("T") ?: "Hoje",
                            fileUrl = dto.fileUrl,
                            badgeText = dto.badgeText
                        )
                    }
                    LibraryStorageManager.saveFiles(context, newStoredFiles)
                    refreshLocalFiles()
                }
            } catch (_: Exception) {}
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                var realName = "documento_anexo"
                var realSizeBytes = 0L
                try {
                    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                        if (cursor.moveToFirst()) {
                            if (nameIndex != -1) realName = cursor.getString(nameIndex) ?: realName
                            if (sizeIndex != -1) realSizeBytes = cursor.getLong(sizeIndex)
                        }
                    }
                } catch (_: Exception) {}

                val formattedSize = if (realSizeBytes > 0) formatFileSize(realSizeBytes) else "Desconhecido"

                val b64 = withContext(Dispatchers.IO) {
                    try {
                        val isStream = context.contentResolver.openInputStream(uri)
                        val bytes = isStream?.readBytes()
                        isStream?.close()
                        if (bytes != null) android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP) else null
                    } catch (_: Exception) {
                        null
                    }
                }
                val extension = realName.substringAfterLast('.', "").uppercase()
                val fType = when {
                    extension in listOf("PNG", "JPG", "JPEG", "WEBP") -> "IMAGE"
                    extension == "PDF" -> "PDF"
                    extension in listOf("XLS", "XLSX") -> "EXCEL"
                    extension in listOf("PPT", "PPTX") -> "PPT"
                    else -> "PDF"
                }

                val storedFile = StoredLibraryFile(
                    id = java.util.UUID.randomUUID().toString(),
                    name = realName,
                    fileSize = formattedSize,
                    fileType = fType,
                    date = "Hoje",
                    fileUrl = b64 ?: uri.toString(),
                    badgeText = null
                )

                LibraryStorageManager.addFile(context, storedFile)
                refreshLocalFiles()

                if (userEmail.isNotBlank() && b64 != null) {
                    val cleanB64 = com.app.otho.network.sanitizeBase64(b64)
                    if (!cleanB64.isNullOrBlank()) {
                        try {
                            val uploaded = ChatApiClient.uploadLibraryFile(
                                userEmail = userEmail,
                                name = realName,
                                fileType = fType,
                                fileSize = formattedSize,
                                fileBase64 = cleanB64,
                                badgeText = storedFile.badgeText
                            )
                            if (uploaded != null) {
                                LibraryStorageManager.addFile(
                                    context,
                                    StoredLibraryFile(
                                        id = uploaded.id,
                                        name = uploaded.name,
                                        fileSize = uploaded.fileSize,
                                        fileType = uploaded.fileType,
                                        date = uploaded.createdAt?.substringBefore("T") ?: "Hoje",
                                        fileUrl = uploaded.fileUrl,
                                        badgeText = uploaded.badgeText
                                    )
                                )
                                refreshLocalFiles()
                            }
                        } catch (e: Exception) {
                            android.util.Log.e("LibraryScreen", "Error uploading file: ${e.localizedMessage}")
                        }
                    }
                }
                Toast.makeText(context, "Arquivo adicionado à biblioteca!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val filteredFiles = files.filter { file ->
        val matchesSearch = file.name.contains(searchQuery, ignoreCase = true)
        val matchesFilter = when (selectedFilter) {
            strings.images -> file.type == FileType.IMAGE || file.type == FileType.LOGO
            strings.documents -> file.type != FileType.IMAGE && file.type != FileType.LOGO
            else -> true
        }
        matchesSearch && matchesFilter
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = bgColor,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { filePickerLauncher.launch("*/*") },
                containerColor = if (isDarkTheme) Color.White else Color.Black,
                contentColor = if (isDarkTheme) Color.Black else Color.White,
                shape = CircleShape
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_new_chat),
                    contentDescription = "Enviar Arquivo",
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                // Header: Biblioteca with back button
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
                        text = strings.library,
                        fontSize = 28.sp,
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
                            contentDescription = "Pesquisar",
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
                                    text = strings.searchFiles,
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

                Spacer(modifier = Modifier.height(16.dp))

                // Filter Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(strings.all, strings.images, strings.documents).forEach { filter ->
                        val isSelected = selectedFilter == filter
                        Surface(
                            modifier = Modifier.clickable { selectedFilter = filter },
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) textColor else cardColor
                        ) {
                            Text(
                                text = filter,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isSelected) bgColor else textColor,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // File List
                if (filteredFiles.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.noFilesLibrary,
                            fontSize = 15.sp,
                            color = subTextColor
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(filteredFiles, key = { it.id }) { file ->
                            FileRowItem(
                                file = file,
                                isDarkTheme = isDarkTheme,
                                onClick = {
                                    if (file.type == FileType.IMAGE || file.type == FileType.LOGO) {
                                        fullscreenImageBase64 = file.fileUrl
                                    } else {
                                        fullscreenDocument = DocumentPreviewData(
                                            url = file.fileUrl,
                                            name = file.name,
                                            type = file.type.name
                                        )
                                    }
                                },
                                onDelete = {
                                    scope.launch {
                                        val url = file.fileUrl
                                        LibraryStorageManager.deleteFile(context, file.id)
                                        if (userEmail.isNotBlank()) {
                                            try { ChatApiClient.deleteLibraryFile(file.id) } catch (_: Exception) {}
                                        }
                                        refreshLocalFiles()
                                        if (url.isNotBlank()) {
                                            onFileDeleted(url)
                                        }
                                        Toast.makeText(context, "Arquivo excluído", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    }
                }
            }

            if (fullscreenImageBase64 != null) {
                FullscreenImageViewer(
                    imageSource = fullscreenImageBase64!!,
                    onDismiss = { fullscreenImageBase64 = null }
                )
            }

            if (fullscreenDocument != null) {
                DocumentViewerDialog(
                    document = fullscreenDocument!!,
                    onDismiss = { fullscreenDocument = null }
                )
            }
        }
    }
}

@Composable
fun DocumentThumbnail(
    file: LibraryFile,
    isDarkTheme: Boolean,
    imageModel: Any?,
    subTextColor: Color
) {
    val ext = remember(file.name, file.type) {
        val extension = file.name.substringAfterLast('.', "").uppercase()
        if (extension.isNotBlank() && extension.length <= 4) extension else {
            when (file.type) {
                FileType.PDF -> "PDF"
                FileType.EXCEL -> "XLS"
                FileType.PPT -> "PPT"
                FileType.WORD -> "DOC"
                FileType.TXT -> "TXT"
                else -> "PDF"
            }
        }
    }

    val isPdf = ext == "PDF" || file.type == FileType.PDF
    val isExcel = ext in listOf("XLS", "XLSX", "CSV") || file.type == FileType.EXCEL
    val isWord = ext in listOf("DOC", "DOCX") || file.type == FileType.WORD
    val isPpt = ext in listOf("PPT", "PPTX") || file.type == FileType.PPT

    val (boxBg, badgeColor, borderColor) = when {
        isPdf -> Triple(
            if (isDarkTheme) Color(0xFF2D1515) else Color(0xFFFEF2F2),
            Color(0xFFEF4444),
            Color(0xFFEF4444).copy(alpha = 0.3f)
        )
        isExcel -> Triple(
            if (isDarkTheme) Color(0xFF132E22) else Color(0xFFECFDF5),
            Color(0xFF10B981),
            Color(0xFF10B981).copy(alpha = 0.3f)
        )
        isWord -> Triple(
            if (isDarkTheme) Color(0xFF15253F) else Color(0xFFEFF6FF),
            Color(0xFF3B82F6),
            Color(0xFF3B82F6).copy(alpha = 0.3f)
        )
        isPpt -> Triple(
            if (isDarkTheme) Color(0xFF2E2313) else Color(0xFFFFFBEB),
            Color(0xFFF59E0B),
            Color(0xFFF59E0B).copy(alpha = 0.3f)
        )
        else -> Triple(
            if (isDarkTheme) Color(0xFF1F1F23) else Color(0xFFF8FAFC),
            Color(0xFF64748B),
            Color(0xFF64748B).copy(alpha = 0.3f)
        )
    }

    Surface(
        modifier = Modifier.size(52.dp),
        shape = RoundedCornerShape(14.dp),
        color = boxBg,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if ((file.type == FileType.IMAGE || file.type == FileType.LOGO) && imageModel != null) {
                SubcomposeAsyncImage(
                    model = imageModel,
                    contentDescription = file.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    error = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_gallery),
                            contentDescription = null,
                            tint = subTextColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_document),
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = badgeColor
                    ) {
                        Text(
                            text = ext.take(4),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FileRowItem(
    file: LibraryFile,
    isDarkTheme: Boolean = true,
    onClick: () -> Unit = {},
    onDelete: () -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val strings = LocalAppStrings.current

    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val menuBgColor = if (isDarkTheme) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)

    val imageModel = remember(file.fileUrl) {
        val src = file.fileUrl.trim()
        when {
            src.isEmpty() -> null
            src.startsWith("http://", true) ||
            src.startsWith("https://", true) ||
            src.startsWith("content://", true) ||
            src.startsWith("file://", true) ||
            src.startsWith("data:", true) -> src
            else -> "data:image/png;base64,$src"
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            DocumentThumbnail(
                file = file,
                isDarkTheme = isDarkTheme,
                imageModel = imageModel,
                subTextColor = subTextColor
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = file.name,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val isImage = file.type == FileType.IMAGE || file.type == FileType.LOGO
                    val tagText = if (isImage) "IMAGEM" else file.type.name
                    val tagBg = if (isImage) (if (isDarkTheme) Color(0xFF27272A) else Color(0xFFF1F5F9)) else when(file.type) {
                        FileType.PDF -> if (isDarkTheme) Color(0xFF3F1D1D) else Color(0xFFFFEBEB)
                        FileType.EXCEL -> if (isDarkTheme) Color(0xFF1D3F2B) else Color(0xFFE6F4EA)
                        FileType.WORD -> if (isDarkTheme) Color(0xFF1D2B3F) else Color(0xFFEBF5FF)
                        FileType.PPT -> if (isDarkTheme) Color(0xFF3F311D) else Color(0xFFFEF3C7)
                        else -> if (isDarkTheme) Color(0xFF1D2B3F) else Color(0xFFEBF5FF)
                    }
                    val tagTextColor = if (isImage) subTextColor else when(file.type) {
                        FileType.PDF -> Color(0xFFEF4444)
                        FileType.EXCEL -> Color(0xFF10B981)
                        FileType.WORD -> Color(0xFF2563EB)
                        FileType.PPT -> Color(0xFFF59E0B)
                        else -> Color(0xFF2563EB)
                    }
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = tagBg
                    ) {
                        Text(
                            text = tagText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = tagTextColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                val typeLabel = if (file.type == FileType.IMAGE || file.type == FileType.LOGO) "Imagem" else "Documento (${file.type.name})"
                Text(
                    text = "$typeLabel • ${file.size} • ${file.date}",
                    fontSize = 12.sp,
                    color = subTextColor
                )
            }
        }

        Box(contentAlignment = Alignment.BottomEnd) {
            IconButton(onClick = { expanded = true }) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_more_horiz),
                    contentDescription = "Mais opções",
                    tint = if (expanded) textColor else subTextColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .background(menuBgColor)
                    .width(180.dp)
            ) {
                DropdownMenuItem(
                    text = { Text("Baixar", color = textColor) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_download),
                            contentDescription = null,
                            tint = textColor,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        expanded = false
                        Toast.makeText(context, "Download concluído: ${file.name}", Toast.LENGTH_SHORT).show()
                    }
                )
                HorizontalDivider(color = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE5E7EB), thickness = 1.dp)
                DropdownMenuItem(
                    text = { Text(strings.delete, color = Color(0xFFEF4444)) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_delete),
                            contentDescription = null,
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    onClick = {
                        expanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}
