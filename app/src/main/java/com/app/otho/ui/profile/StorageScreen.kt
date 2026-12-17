package com.app.otho.ui.profile

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.app.otho.R
import com.app.otho.data.LibraryStorageManager
import com.app.otho.data.LocalAppStrings
import com.app.otho.data.StoredLibraryFile
import com.app.otho.network.ChatApiClient
import com.app.otho.ui.home.DocumentPreviewData
import com.app.otho.ui.home.DocumentViewerDialog
import com.app.otho.ui.home.FullscreenImageViewer
import kotlinx.coroutines.launch

data class StorageFile(
    val id: String,
    val name: String,
    val size: String,
    val date: String,
    val isImage: Boolean,
    val fileUrl: String = ""
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StorageScreen(
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = true,
    userEmail: String = "",
    onBackClick: () -> Unit = {},
    onFileDeleted: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableStateOf("") }
    if (selectedTab.isEmpty()) selectedTab = strings.all

    val tabs = listOf(strings.all, strings.images, strings.documents)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fullscreenImageBase64 by remember { mutableStateOf<String?>(null) }
    var fullscreenDocument by remember { mutableStateOf<DocumentPreviewData?>(null) }

    val files = remember { mutableStateListOf<StorageFile>() }

    fun refreshStorageFiles() {
        val stored = LibraryStorageManager.loadFiles(context, userEmail)
        files.clear()
        stored.forEach { s ->
            val ext = s.name.substringAfterLast('.', "").uppercase()
            val isImg = ext in listOf("PNG", "JPG", "JPEG", "WEBP", "GIF") || s.fileType.uppercase() in listOf("IMAGE", "PNG", "JPG", "JPEG", "WEBP", "LOGO")
            files.add(
                StorageFile(
                    id = s.id,
                    name = s.name,
                    size = s.fileSize,
                    date = s.date,
                    isImage = isImg,
                    fileUrl = s.fileUrl
                )
            )
        }
    }

    LaunchedEffect(userEmail) {
        refreshStorageFiles()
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
                    LibraryStorageManager.saveFiles(context, newStoredFiles, userEmail)
                    refreshStorageFiles()
                }
            } catch (_: Exception) {}
        }
    }

    val selectedFileIds = remember { mutableStateListOf<String>() }
    var isSelectionMode by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val filteredFiles = when (selectedTab) {
        strings.images -> files.filter { it.isImage }
        strings.documents -> files.filter { !it.isImage }
        else -> files
    }

    val totalMb = if (files.isEmpty()) 0.0 else files.sumOf { file ->
        val sizeStr = file.size
        when {
            sizeStr.contains("GB", true) -> sizeStr.replace("GB", "", true).trim().replace(",", ".").toDoubleOrNull()?.times(1000.0) ?: 0.0
            sizeStr.contains("MB", true) -> sizeStr.replace("MB", "", true).trim().replace(",", ".").toDoubleOrNull() ?: 0.0
            sizeStr.contains("KB", true) -> sizeStr.replace("KB", "", true).trim().replace(",", ".").toDoubleOrNull()?.div(1000.0) ?: 0.0
            sizeStr.contains("B", true) -> sizeStr.replace("B", "", true).trim().replace(",", ".").toDoubleOrNull()?.div(1000000.0) ?: 0.0
            else -> 0.0
        }
    }
    val maxMb = 250.0
    val progress = (totalMb / maxMb).toFloat().coerceIn(0f, 1f)
    val percentage = (progress * 100).toInt()
    val formattedStorage = when {
        totalMb >= 1000.0 -> String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.2f GB", totalMb / 1000.0).replace(".", ",")
        totalMb > 0.0 -> String.format(java.util.Locale.forLanguageTag("pt-BR"), "%.2f MB", totalMb).replace(".", ",").replace(",00", "")
        else -> "0 MB"
    }

    val bgColor = if (isDarkTheme) Color.Black else Color(0xFFF3F4F6)
    val cardColor = if (isDarkTheme) Color(0xFF141416) else Color.White
    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val unselectedTabBg = if (isDarkTheme) Color(0xFF1C1C1E) else Color(0xFFE5E7EB)
    val selectedTabBg = if (isDarkTheme) Color(0xFF323236) else Color(0xFF111827)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = bgColor
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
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
                            text = strings.storage,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }

                    if (isSelectionMode && selectedFileIds.isNotEmpty()) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_delete),
                                contentDescription = "Excluir selecionados",
                                tint = Color(0xFFEF4444),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Storage Progress Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = cardColor
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = strings.occupiedSpace,
                                fontSize = 14.sp,
                                color = subTextColor
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formattedStorage,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "$percentage% ${strings.usedOf250}",
                                fontSize = 13.sp,
                                color = subTextColor
                            )
                        }

                        // Circular Gauge Progress Bar
                        Box(
                            modifier = Modifier.size(70.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawArc(
                                    color = Color(0xFF27272A),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = Color(0xFF3B82F6),
                                    startAngle = -90f,
                                    sweepAngle = progress * 360f,
                                    useCenter = false,
                                    style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                            Text(
                                text = "$percentage%",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Filter Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    tabs.forEach { tab ->
                        val isSelected = selectedTab == tab
                        Surface(
                            modifier = Modifier.clickable { selectedTab = tab },
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSelected) selectedTabBg else unselectedTabBg
                        ) {
                            Text(
                                text = tab,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isSelected) Color.White else subTextColor,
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
                            text = strings.noFilesStorage,
                            fontSize = 15.sp,
                            color = subTextColor
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filteredFiles, key = { it.id }) { file ->
                            val isChecked = selectedFileIds.contains(file.id)
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                if (isSelectionMode) {
                                                    if (isChecked) {
                                                        selectedFileIds.remove(file.id)
                                                        if (selectedFileIds.isEmpty()) isSelectionMode = false
                                                    } else {
                                                        selectedFileIds.add(file.id)
                                                    }
                                                } else {
                                                    if (file.isImage) {
                                                        fullscreenImageBase64 = file.fileUrl
                                                    } else {
                                                        fullscreenDocument = DocumentPreviewData(
                                                            url = file.fileUrl,
                                                            name = file.name,
                                                            type = "PDF"
                                                        )
                                                    }
                                                }
                                            },
                                            onLongClick = {
                                                isSelectionMode = true
                                                if (!selectedFileIds.contains(file.id)) {
                                                    selectedFileIds.add(file.id)
                                                }
                                            }
                                        )
                                        .padding(vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isSelectionMode) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { checked ->
                                                if (checked) {
                                                    selectedFileIds.add(file.id)
                                                } else {
                                                    selectedFileIds.remove(file.id)
                                                    if (selectedFileIds.isEmpty()) isSelectionMode = false
                                                }
                                            }
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .background(cardColor, RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            painter = painterResource(
                                                id = if (file.isImage) R.drawable.ic_gallery else R.drawable.ic_folder
                                            ),
                                            contentDescription = null,
                                            tint = textColor,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(16.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = file.name,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = textColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${file.size}  •  ${file.date}",
                                            fontSize = 13.sp,
                                            color = subTextColor
                                        )
                                    }
                                }
                                HorizontalDivider(
                                    color = if (isDarkTheme) Color(0xFF1F1F23) else Color(0xFFE5E7EB),
                                    thickness = 0.8.dp
                                )
                            }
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

    // Delete Confirmation Dialog
    if (showDeleteDialog) {
        Dialog(onDismissRequest = { showDeleteDialog = false }) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(24.dp),
                color = cardColor
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = strings.delete,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Tem certeza que deseja excluir ${selectedFileIds.size} item(ns) selecionado(s)?",
                        fontSize = 14.sp,
                        color = subTextColor,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                for (id in selectedFileIds) {
                                    val target = files.find { it.id == id }
                                    val url = target?.fileUrl ?: ""
                                    val name = target?.name ?: ""
                                    LibraryStorageManager.deleteFile(context, id, userEmail)
                                    if (userEmail.isNotBlank()) {
                                        try { ChatApiClient.deleteLibraryFile(fileId = id, fileUrl = url, fileName = name, userEmail = userEmail) } catch (_: Exception) {}
                                    }
                                    if (url.isNotBlank()) {
                                        onFileDeleted(url)
                                    }
                                }
                                refreshStorageFiles()
                                selectedFileIds.clear()
                                isSelectionMode = false
                                showDeleteDialog = false
                                Toast.makeText(context, "Arquivos excluídos do chat e armazenamento", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFEF4444),
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = strings.delete,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(26.dp),
                        color = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE5E7EB)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable { showDeleteDialog = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.cancel,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = textColor
                            )
                        }
                    }
                }
            }
        }
    }
}
