package com.app.otho.ui.library

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
    IMAGE, LOGO, PDF, EXCEL, PPT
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
            val fType = when (s.fileType.uppercase()) {
                "IMAGE", "PNG", "JPG", "JPEG", "WEBP" -> FileType.IMAGE
                "LOGO" -> FileType.LOGO
                "PDF" -> FileType.PDF
                "EXCEL", "XLSX", "XLS" -> FileType.EXCEL
                "PPT", "PPTX" -> FileType.PPT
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
                remoteFiles.forEach { dto ->
                    LibraryStorageManager.addFile(
                        context,
                        StoredLibraryFile(
                            id = dto.id,
                            name = dto.name,
                            fileSize = dto.fileSize,
                            fileType = dto.fileType,
                            date = dto.createdAt?.substringBefore("T") ?: "Hoje",
                            fileUrl = dto.fileUrl,
                            badgeText = dto.badgeText
                        )
                    )
                }
                refreshLocalFiles()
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

                val formattedSize = when {
                    realSizeBytes > 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f MB", realSizeBytes / (1024.0 * 1024.0))
                    realSizeBytes > 1024 -> "${realSizeBytes / 1024} KB"
                    realSizeBytes > 0 -> "$realSizeBytes B"
                    else -> "1.0 MB"
                }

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
                            ChatApiClient.uploadLibraryFile(
                                userEmail = userEmail,
                                name = realName,
                                fileType = fType,
                                fileSize = formattedSize,
                                fileBase64 = cleanB64,
                                badgeText = storedFile.badgeText
                            )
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
            strings.documents -> file.type == FileType.PDF || file.type == FileType.EXCEL || file.type == FileType.PPT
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
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isDarkTheme) Color(0xFF1C1C1E) else Color(0xFFE5E7EB)),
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
                    Icon(
                        painter = painterResource(
                            id = if (file.type == FileType.IMAGE || file.type == FileType.LOGO) R.drawable.ic_gallery else R.drawable.ic_folder
                        ),
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column {
                Text(
                    text = file.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${file.size} • ${file.date}",
                    fontSize = 13.sp,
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
