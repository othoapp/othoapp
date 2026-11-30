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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.app.otho.R
import com.app.otho.network.ChatApiClient
import com.app.otho.ui.theme.OthoTheme
import kotlinx.coroutines.launch

data class StorageFile(
    val id: String,
    val name: String,
    val size: String,
    val date: String,
    val isImage: Boolean
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StorageScreen(
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = true,
    userEmail: String = "",
    onBackClick: () -> Unit = {}
) {
    var selectedTab by remember { mutableStateOf("Todos") }
    val tabs = listOf("Todos", "Imagens", "Documentos")
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val files = remember { mutableStateListOf<StorageFile>() }

    LaunchedEffect(userEmail) {
        if (userEmail.isNotBlank()) {
            val remoteFiles = ChatApiClient.getLibraryFiles(userEmail)
            files.clear()
            remoteFiles.forEach { dto ->
                val isImg = dto.fileType.uppercase() == "IMAGE" || dto.fileType.uppercase() == "LOGO"
                files.add(
                    StorageFile(
                        id = dto.id,
                        name = dto.name,
                        size = dto.fileSize,
                        date = dto.createdAt?.substringBefore("T") ?: "Hoje",
                        isImage = isImg
                    )
                )
            }
        }
    }

    val selectedFileIds = remember { mutableStateListOf<String>() }
    var isSelectionMode by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val filteredFiles = when (selectedTab) {
        "Imagens" -> files.filter { it.isImage }
        "Documentos" -> files.filter { !it.isImage }
        else -> files
    }

    // Dynamic storage calculation
    val totalMb = files.sumOf { file ->
        val sizeStr = file.size
        when {
            sizeStr.contains("GB") -> sizeStr.replace("GB", "").trim().replace(",", ".").toDoubleOrNull()?.times(1000.0) ?: 0.0
            sizeStr.contains("MB") -> sizeStr.replace("MB", "").trim().replace(",", ".").toDoubleOrNull() ?: 0.0
            sizeStr.contains("KB") -> sizeStr.replace("KB", "").trim().replace(",", ".").toDoubleOrNull()?.div(1000.0) ?: 0.0
            else -> 1.0
        }
    }
    val totalGb = totalMb / 1000.0
    val maxGb = 5.0
    val progress = (totalGb / maxGb).toFloat().coerceIn(0f, 1f)
    val percentage = (progress * 100).toInt()
    val formattedStorage = if (totalGb >= 1.0) String.format(java.util.Locale.US, "%.1f GB", totalGb) else String.format(java.util.Locale.US, "%.0f MB", totalMb)

    val bgColor = if (isDarkTheme) Color.Black else Color(0xFFF3F4F6)
    val cardColor = if (isDarkTheme) Color(0xFF141416) else Color.White
    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val unselectedTabBg = if (isDarkTheme) Color(0xFF1C1C1E) else Color(0xFFE5E7EB)
    val selectedTabBg = if (isDarkTheme) Color(0xFF323236) else Color(0xFF111827)
    val selectedTabText = Color.White
    val unselectedTabText = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF4B5563)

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
                        text = "Armazenamento",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }

                // Trash icon ONLY appears when selection mode is active and items are selected
                if (isSelectionMode && selectedFileIds.isNotEmpty()) {
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_delete),
                            contentDescription = "Apagar selecionados",
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Storage Progress Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = cardColor
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(76.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawCircle(
                                color = if (isDarkTheme) Color(0xFF2C2C30) else Color(0xFFE5E7EB),
                                radius = size.minDimension / 2,
                                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = Color.White,
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(if (isDarkTheme) Color(0xFF262629) else Color(0xFFF3F4F6), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_database),
                                contentDescription = null,
                                tint = textColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(20.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = formattedStorage,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "de 5 GB",
                                fontSize = 14.sp,
                                color = subTextColor,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = Color.White,
                            trackColor = if (isDarkTheme) Color(0xFF2C2C30) else Color(0xFFE5E7EB),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "$percentage% do seu armazenamento utilizado",
                            fontSize = 12.sp,
                            color = subTextColor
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
                        modifier = Modifier
                            .clickable { selectedTab = tab },
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) selectedTabBg else unselectedTabBg
                    ) {
                        Text(
                            text = tab,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isSelected) selectedTabText else unselectedTabText,
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Files List with Long-Press Selection Mode
            if (filteredFiles.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Nenhum arquivo no armazenamento",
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
                                        color = textColor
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
                        text = "Excluir arquivos",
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
                                    ChatApiClient.deleteLibraryFile(id)
                                }
                                files.removeAll { selectedFileIds.contains(it.id) }
                                selectedFileIds.clear()
                                isSelectionMode = false
                                showDeleteDialog = false
                                Toast.makeText(context, "Itens selecionados apagados do Neon", Toast.LENGTH_SHORT).show()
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
                            text = "Excluir",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clickable { showDeleteDialog = false },
                        shape = RoundedCornerShape(26.dp),
                        color = if (isDarkTheme) Color(0xFF262629) else Color(0xFFE5E7EB)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Cancelar",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }
                    }
                }
            }
        }
    }
}
