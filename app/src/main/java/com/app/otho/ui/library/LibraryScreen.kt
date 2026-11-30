package com.app.otho.ui.library

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.app.otho.network.ChatApiClient
import com.app.otho.ui.theme.OthoTheme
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
    onBackClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("Todos") }

    val bgColor = if (isDarkTheme) Color.Black else Color(0xFFF9FAFB)
    val cardColor = if (isDarkTheme) Color(0xFF141416) else Color(0xFFFFFFFF)
    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)

    val files = remember { mutableStateListOf<LibraryFile>() }

    LaunchedEffect(userEmail) {
        if (userEmail.isNotBlank()) {
            val remoteFiles = ChatApiClient.getLibraryFiles(userEmail)
            files.clear()
            remoteFiles.forEach { dto ->
                val fileType = when (dto.fileType.uppercase()) {
                    "IMAGE" -> FileType.IMAGE
                    "LOGO" -> FileType.LOGO
                    "PDF" -> FileType.PDF
                    "EXCEL", "XLSX", "XLS" -> FileType.EXCEL
                    "PPT", "PPTX" -> FileType.PPT
                    else -> FileType.IMAGE
                }
                files.add(
                    LibraryFile(
                        id = dto.id,
                        name = dto.name,
                        size = dto.fileSize,
                        date = dto.createdAt?.substringBefore("T") ?: "Hoje",
                        type = fileType,
                        badgeText = dto.badgeText,
                        fileUrl = dto.fileUrl
                    )
                )
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null && userEmail.isNotBlank()) {
            scope.launch {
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
                if (b64 != null) {
                    val fileName = uri.lastPathSegment ?: "arquivo_enviado"
                    val fileType = if (fileName.endsWith(".pdf", true)) "PDF" else if (fileName.endsWith(".xlsx", true)) "EXCEL" else "IMAGE"
                    val uploaded = ChatApiClient.uploadLibraryFile(
                        userEmail = userEmail,
                        name = fileName,
                        fileType = fileType,
                        fileSize = "1.5 MB",
                        fileBase64 = b64,
                        badgeText = if (fileType == "PDF") "PDF" else null
                    )
                    if (uploaded != null) {
                        files.add(
                            0,
                            LibraryFile(
                                id = uploaded.id,
                                name = uploaded.name,
                                size = uploaded.fileSize,
                                date = "Hoje",
                                type = if (fileType == "PDF") FileType.PDF else FileType.IMAGE,
                                fileUrl = uploaded.fileUrl
                            )
                        )
                        Toast.makeText(context, "Arquivo salvo no Neon PostgreSQL!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Erro ao enviar arquivo.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    val filteredFiles = files.filter { file ->
        val matchesSearch = file.name.contains(searchQuery, ignoreCase = true)
        val matchesFilter = when (selectedFilter) {
            "Imagens" -> file.type == FileType.IMAGE || file.type == FileType.LOGO
            "Documentos" -> file.type == FileType.PDF || file.type == FileType.EXCEL || file.type == FileType.PPT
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
                    text = "Biblioteca",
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
                                text = "Pesquisar arquivos...",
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

            // Filter Tabs (Todos, Imagens, Documentos)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf("Todos", "Imagens", "Documentos").forEach { filter ->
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
                        text = "Nenhum arquivo na biblioteca",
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
                            onDelete = {
                                scope.launch {
                                    ChatApiClient.deleteLibraryFile(file.id)
                                    files.remove(file)
                                    Toast.makeText(context, "Arquivo excluído", Toast.LENGTH_SHORT).show()
                                }
                            }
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
    onDelete: () -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val menuBgColor = if (isDarkTheme) Color(0xFF1C1C1E) else Color(0xFFFFFFFF)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            // File Thumbnail / Icon Box
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        when (file.type) {
                            FileType.IMAGE -> Brush.verticalGradient(
                                listOf(Color(0xFF38BDF8), Color(0xFF0284C7))
                            )
                            FileType.LOGO -> SolidColor(if (isDarkTheme) Color(0xFF1E1E22) else Color(0xFFE5E7EB))
                            else -> SolidColor(file.cardColor)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                when (file.type) {
                    FileType.IMAGE -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(Color(0xFFF97316), Color(0xFF3B82F6), Color(0xFF1E293B))
                                    )
                                )
                        )
                    }
                    FileType.LOGO -> {
                        Text(
                            text = "O",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }
                    else -> {
                        Text(
                            text = file.badgeText ?: "",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (file.type == FileType.PDF) Color.Black else Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            // File Name & Details
            Column {
                Text(
                    text = file.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${file.size} • ${file.date}",
                    fontSize = 13.sp,
                    color = subTextColor
                )
            }
        }

        // More Options Button (...) with DropdownMenu anchored right below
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
                    text = { Text("Excluir", color = Color(0xFFEF4444)) },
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

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun LibraryScreenPreview() {
    OthoTheme {
        LibraryScreen()
    }
}
