package com.app.otho.ui.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.SubcomposeAsyncImage
import com.app.otho.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream

data class DocumentPreviewData(
    val url: String,
    val name: String,
    val type: String
)

@Composable
fun UnifiedFileIcon(
    fileName: String,
    fileType: String? = null,
    sizeDp: Int = 48,
    isDarkTheme: Boolean = true,
    modifier: Modifier = Modifier
) {
    val ext = remember(fileName, fileType) {
        val extension = fileName.substringAfterLast('.', "").uppercase()
        if (extension.isNotBlank() && extension.length <= 4) extension else {
            when (fileType?.uppercase()) {
                "PDF" -> "PDF"
                "EXCEL", "XLS", "XLSX", "CSV" -> "XLS"
                "PPT", "PPTX" -> "PPT"
                "WORD", "DOC", "DOCX" -> "DOC"
                "TXT" -> "TXT"
                else -> "DOC"
            }
        }
    }

    val isPdf = ext == "PDF" || fileType?.uppercase() == "PDF"
    val isExcel = ext in listOf("XLS", "XLSX", "CSV") || fileType?.uppercase() in listOf("EXCEL", "XLS", "XLSX")
    val isWord = ext in listOf("DOC", "DOCX") || fileType?.uppercase() in listOf("WORD", "DOC", "DOCX")
    val isPpt = ext in listOf("PPT", "PPTX") || fileType?.uppercase() in listOf("PPT", "PPTX")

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

    val iconSize = (sizeDp * 0.40f).dp
    val fontSize = (sizeDp * 0.16f).sp
    val shapeRadius = (sizeDp * 0.28f).dp

    Surface(
        modifier = modifier.size(sizeDp.dp),
        shape = RoundedCornerShape(shapeRadius),
        color = boxBg,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_document),
                    contentDescription = null,
                    tint = badgeColor,
                    modifier = Modifier.size(iconSize)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = badgeColor
                ) {
                    Text(
                        text = ext.take(4),
                        fontSize = fontSize,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FullscreenImageViewer(
    imageSource: String,
    onDismiss: () -> Unit,
    onSaveImage: ((Context, String) -> Unit)? = null
) {
    val context = LocalContext.current
    val imageModel = remember(imageSource) {
        val src = imageSource.trim()
        when {
            src.isEmpty() -> null
            src.startsWith("http://", ignoreCase = true) ||
            src.startsWith("https://", ignoreCase = true) ||
            src.startsWith("content://", ignoreCase = true) ||
            src.startsWith("file://", ignoreCase = true) ||
            src.startsWith("data:", ignoreCase = true) -> src
            else -> "data:image/png;base64,$src"
        }
    }

    if (imageModel == null) return

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler { onDismiss() }

        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        var containerSize by remember { mutableStateOf(IntSize.Zero) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0A0C))
                .onSizeChanged { containerSize = it }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                    offset = Offset.Zero
                                }
                            },
                            onTap = {
                                if (scale == 1f) onDismiss()
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 5f)
                            if (newScale == 1f) {
                                offset = Offset.Zero
                            } else {
                                val maxX = (containerSize.width * (newScale - 1f)) / 2f
                                val maxY = (containerSize.height * (newScale - 1f)) / 2f
                                val newX = (offset.x + pan.x).coerceIn(-maxX, maxX)
                                val newY = (offset.y + pan.y).coerceIn(-maxY, maxY)
                                offset = Offset(newX, newY)
                            }
                            scale = newScale
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                SubcomposeAsyncImage(
                    model = imageModel,
                    contentDescription = "Visualização de imagem",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                    loading = {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(36.dp), strokeWidth = 3.dp)
                        }
                    },
                    error = {
                        Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Icon(painter = painterResource(id = R.drawable.ic_gallery), contentDescription = null, tint = Color.White.copy(alpha = 0.4f), modifier = Modifier.size(48.dp))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(text = "Não foi possível carregar a imagem", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
                        }
                    }
                )
            }

            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "✕", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
                }

                if (onSaveImage != null) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.5f))
                            .clickable { onSaveImage(context, imageSource) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(painter = painterResource(id = R.drawable.ic_download), contentDescription = "Salvar imagem", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

private fun extractRealWordText(bytes: ByteArray?): List<String> {
    if (bytes != null) {
        try {
            val bais = ByteArrayInputStream(bytes)
            val zis = ZipInputStream(bais)
            var entry = zis.nextEntry
            val sb = StringBuilder()
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    val xml = zis.readBytes().toString(Charsets.UTF_8)
                    val regex = Regex("<w:t[^>]*>(.*?)</w:t>")
                    regex.findAll(xml).forEach { match ->
                        val text = match.groupValues[1]
                        sb.append(text).append(" ")
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
            zis.close()
            val extracted = sb.toString().trim()
            if (extracted.isNotBlank()) {
                return extracted.split("\n\n").filter { it.isNotBlank() }
            }
        } catch (_: Exception) {}

        try {
            val text = String(bytes, Charsets.UTF_8).filter { it.code in 32..126 || it == '\n' || it == '\r' || it == '\t' }
            if (text.length > 5) {
                return text.split("\n").filter { it.trim().isNotBlank() }
            }
        } catch (_: Exception) {}
    }

    return emptyList()
}

private fun extractRealExcelGrid(bytes: ByteArray?, rawText: String?): List<List<String>> {
    if (bytes != null) {
        try {
            val bais = ByteArrayInputStream(bytes)
            val zis = ZipInputStream(bais)
            var entry = zis.nextEntry
            val strings = mutableListOf<String>()

            while (entry != null) {
                if (entry.name == "xl/sharedStrings.xml") {
                    val xml = zis.readBytes().toString(Charsets.UTF_8)
                    val regex = Regex("<t[^>]*>(.*?)</t>")
                    regex.findAll(xml).forEach { strings.add(it.groupValues[1]) }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
            zis.close()

            if (strings.isNotEmpty()) {
                return strings.chunked(4)
            }
        } catch (_: Exception) {}
    }

    if (!rawText.isNullOrBlank()) {
        val lines = rawText.lines().filter { it.isNotBlank() }
        val grid = lines.map { line -> line.split('\t', ',', ';').map { it.trim() } }
        if (grid.isNotEmpty() && grid.any { it.size > 1 }) {
            return grid
        }
    }

    return emptyList()
}

private fun extractRealPptSlides(bytes: ByteArray?): List<Pair<String, List<String>>> {
    if (bytes != null) {
        try {
            val bais = ByteArrayInputStream(bytes)
            val zis = ZipInputStream(bais)
            var entry = zis.nextEntry
            val slideMap = mutableMapOf<String, List<String>>()

            while (entry != null) {
                if (entry.name.startsWith("ppt/slides/slide") && entry.name.endsWith(".xml")) {
                    val xml = zis.readBytes().toString(Charsets.UTF_8)
                    val regex = Regex("<a:t[^>]*>(.*?)</a:t>")
                    val texts = regex.findAll(xml).map { it.groupValues[1] }.filter { it.isNotBlank() }.toList()
                    if (texts.isNotEmpty()) {
                        slideMap[entry.name] = texts
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
            zis.close()

            if (slideMap.isNotEmpty()) {
                return slideMap.entries.sortedBy { it.key }.mapIndexed { idx, e ->
                    val title = e.value.firstOrNull() ?: "Slide ${idx + 1}"
                    val bullets = if (e.value.size > 1) e.value.drop(1) else e.value
                    title to bullets
                }
            }
        } catch (_: Exception) {}
    }

    return emptyList()
}

@Composable
fun DocumentViewerDialog(
    document: DocumentPreviewData,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var pdfBitmaps by remember { mutableStateOf<List<Bitmap>>(emptyList()) }
    var textContent by remember { mutableStateOf<String?>(null) }
    var rawBytes by remember { mutableStateOf<ByteArray?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    val extension = document.name.substringAfterLast('.', "").lowercase()
    val isPdf = extension == "pdf" || document.type.equals("PDF", true)
    val isExcel = extension in listOf("xls", "xlsx") || document.type.equals("EXCEL", true)
    val isWord = extension in listOf("doc", "docx") || document.type.equals("WORD", true)
    val isPpt = extension in listOf("ppt", "pptx") || document.type.equals("PPT", true)

    LaunchedEffect(document.url) {
        isLoading = true
        pdfBitmaps = emptyList()
        textContent = null
        rawBytes = null

        withContext(Dispatchers.IO) {
            try {
                val bytes = when {
                    document.url.startsWith("data:") -> {
                        try {
                            val b64 = document.url.substringAfter(",")
                            Base64.decode(b64, Base64.DEFAULT)
                        } catch (_: Exception) { null }
                    }
                    document.url.startsWith("http://") || document.url.startsWith("https://") -> {
                        try { java.net.URL(document.url).openStream().readBytes() } catch (_: Exception) { null }
                    }
                    document.url.startsWith("content://") || document.url.startsWith("file://") -> {
                        try { context.contentResolver.openInputStream(Uri.parse(document.url))?.readBytes() } catch (_: Exception) { null }
                    }
                    document.url.length > 200 -> {
                        try { Base64.decode(document.url, Base64.DEFAULT) } catch (_: Exception) { null }
                    }
                    else -> null
                }

                rawBytes = bytes

                if (bytes != null && isPdf) {
                    try {
                        val tempFile = File.createTempFile("preview_pdf", ".pdf", context.cacheDir)
                        tempFile.writeBytes(bytes)
                        val fileDescriptor = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
                        val renderer = PdfRenderer(fileDescriptor)
                        val bitmaps = mutableListOf<Bitmap>()
                        for (i in 0 until renderer.pageCount) {
                            val page = renderer.openPage(i)
                            val bitmap = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                            val canvas = android.graphics.Canvas(bitmap)
                            canvas.drawColor(android.graphics.Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmaps.add(bitmap)
                            page.close()
                        }
                        renderer.close()
                        fileDescriptor.close()
                        tempFile.delete()
                        withContext(Dispatchers.Main) {
                            pdfBitmaps = bitmaps
                            isLoading = false
                        }
                    } catch (_: Exception) {
                        val text = String(bytes, Charsets.UTF_8)
                        withContext(Dispatchers.Main) {
                            textContent = text.ifBlank { null }
                            isLoading = false
                        }
                    }
                } else if (bytes != null) {
                    val text = try { String(bytes, Charsets.UTF_8) } catch (_: Exception) { null }
                    withContext(Dispatchers.Main) {
                        textContent = text
                        isLoading = false
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        textContent = null
                        isLoading = false
                    }
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    textContent = null
                    isLoading = false
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler { onDismiss() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0A0C))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 70.dp, bottom = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isLoading -> {
                        CircularProgressIndicator(color = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(40.dp))
                    }
                    isPdf && pdfBitmaps.isNotEmpty() -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            items(pdfBitmaps.size) { index ->
                                val bitmap = pdfBitmaps[index]
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White,
                                    shadowElevation = 8.dp
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Image(
                                            bitmap = bitmap.asImageBitmap(),
                                            contentDescription = "Página ${index + 1}",
                                            modifier = Modifier.fillMaxWidth().heightIn(max = 600.dp),
                                            contentScale = ContentScale.FillWidth
                                        )
                                        Box(modifier = Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) {
                                            Text(text = "Página ${index + 1} de ${pdfBitmaps.size}", fontSize = 12.sp, color = Color.Gray)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    isExcel -> {
                        val gridData = remember(rawBytes, textContent) { extractRealExcelGrid(rawBytes, textContent) }

                        if (gridData.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(painter = painterResource(id = R.drawable.ic_folder), contentDescription = null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(48.dp))
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(text = "Planilha: ${document.name}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(text = "Nenhum texto extraível na visualização rápida.", color = Color.Gray, fontSize = 13.sp, textAlign = TextAlign.Center)
                                }
                            }
                        } else {
                            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF107C41)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                                        Text(text = "EXCEL • XLSX", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = document.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                Surface(modifier = Modifier.weight(1f).fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = Color.White, shadowElevation = 8.dp) {
                                    Column(modifier = Modifier.fillMaxSize().horizontalScroll(rememberScrollState()).verticalScroll(rememberScrollState())) {
                                        Row(modifier = Modifier.background(Color(0xFFE2E8F0))) {
                                            Box(modifier = Modifier.size(36.dp, 28.dp).border(0.5.dp, Color(0xFFCBD5E1)), contentAlignment = Alignment.Center) {
                                                Text(text = " ", fontSize = 11.sp, color = Color.Gray)
                                            }
                                            val colCount = gridData.maxOfOrNull { it.size } ?: 5
                                            for (c in 0 until colCount) {
                                                val colLabel = (('A'.code + c).toChar()).toString()
                                                Box(modifier = Modifier.size(110.dp, 28.dp).border(0.5.dp, Color(0xFFCBD5E1)), contentAlignment = Alignment.Center) {
                                                    Text(text = colLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                                                }
                                            }
                                        }

                                        gridData.forEachIndexed { rowIndex, row ->
                                            Row {
                                                Box(modifier = Modifier.size(36.dp, 32.dp).background(Color(0xFFF1F5F9)).border(0.5.dp, Color(0xFFCBD5E1)), contentAlignment = Alignment.Center) {
                                                    Text(text = "${rowIndex + 1}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF64748B))
                                                }
                                                val colCount = gridData.maxOfOrNull { it.size } ?: 5
                                                for (colIndex in 0 until colCount) {
                                                    val cellValue = row.getOrNull(colIndex) ?: ""
                                                    val isHeaderRow = rowIndex == 0
                                                    Box(
                                                        modifier = Modifier
                                                            .size(110.dp, 32.dp)
                                                            .background(if (isHeaderRow) Color(0xFFF8FAFC) else Color.White)
                                                            .border(0.5.dp, Color(0xFFE2E8F0))
                                                            .padding(horizontal = 6.dp),
                                                        contentAlignment = Alignment.CenterStart
                                                    ) {
                                                        Text(text = cellValue, fontSize = 12.sp, fontWeight = if (isHeaderRow) FontWeight.Bold else FontWeight.Normal, color = if (isHeaderRow) Color(0xFF0F172A) else Color(0xFF334155), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    isPpt -> {
                        val slideDeck = remember(rawBytes) { extractRealPptSlides(rawBytes) }
                        var currentSlide by remember { mutableIntStateOf(0) }
                        val totalSlides = slideDeck.size

                        if (slideDeck.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(painter = painterResource(id = R.drawable.ic_folder), contentDescription = null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(48.dp))
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(text = "Apresentação: ${document.name}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(text = "Nenhum texto extraível na visualização rápida.", color = Color.Gray, fontSize = 13.sp, textAlign = TextAlign.Center)
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFFD97706)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                                        Text(text = "POWERPOINT • PPTX", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = document.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                val (title, bullets) = slideDeck.getOrElse(currentSlide) { "Slide" to listOf() }
                                Surface(
                                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).padding(vertical = 12.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    shadowElevation = 16.dp
                                ) {
                                    Column(modifier = Modifier.fillMaxSize().padding(20.dp)) {
                                        Box(modifier = Modifier.fillMaxWidth().height(4.dp).background(Color(0xFFD97706)))
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(text = title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E293B))
                                        Spacer(modifier = Modifier.height(12.dp))
                                        bullets.forEach { bullet ->
                                            Row(modifier = Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                                                Text(text = "• ", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD97706))
                                                Text(text = bullet, fontSize = 13.sp, color = Color(0xFF334155))
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = { if (currentSlide > 0) currentSlide-- }, enabled = currentSlide > 0) {
                                        Text(text = "◀ Anterior", color = if (currentSlide > 0) Color.White else Color.Gray, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text(text = "Slide ${currentSlide + 1} de $totalSlides", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                    IconButton(onClick = { if (currentSlide < totalSlides - 1) currentSlide++ }, enabled = currentSlide < totalSlides - 1) {
                                        Text(text = "Próximo ▶", color = if (currentSlide < totalSlides - 1) Color.White else Color.Gray, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    isWord -> {
                        val paragraphs = remember(rawBytes) { extractRealWordText(rawBytes) }

                        if (paragraphs.isEmpty()) {
                            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(painter = painterResource(id = R.drawable.ic_folder), contentDescription = null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(48.dp))
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(text = "Documento: ${document.name}", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(text = "Nenhum texto extraível na visualização rápida.", color = Color.Gray, fontSize = 13.sp, textAlign = TextAlign.Center)
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp).verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF2563EB)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                                        Text(text = "WORD • DOCX", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = document.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                Surface(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp), shape = RoundedCornerShape(8.dp), color = Color.White, shadowElevation = 12.dp) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(24.dp)) {
                                        Text(text = document.name.substringBeforeLast('.'), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E293B))
                                        Spacer(modifier = Modifier.height(8.dp))
                                        HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 1.dp)
                                        Spacer(modifier = Modifier.height(16.dp))

                                        paragraphs.forEach { para ->
                                            Text(text = para, fontSize = 14.sp, color = Color(0xFF334155), lineHeight = 22.sp)
                                            Spacer(modifier = Modifier.height(12.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        if (textContent.isNullOrBlank()) {
                            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(painter = painterResource(id = R.drawable.ic_folder), contentDescription = null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(48.dp))
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(text = document.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(text = "Nenhum texto extraível na visualização rápida.", color = Color.Gray, fontSize = 13.sp, textAlign = TextAlign.Center)
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp).verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFF64748B)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                                        Text(text = "TEXTO • TXT", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(text = document.name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                Surface(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp), shape = RoundedCornerShape(8.dp), color = Color(0xFFFAF9F6), shadowElevation = 12.dp) {
                                    Text(text = textContent!!, color = Color(0xFF1E293B), fontSize = 14.sp, lineHeight = 22.sp, modifier = Modifier.padding(20.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "✕", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = document.name,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    textAlign = TextAlign.Center
                )

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.5f))
                        .clickable { },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painter = painterResource(id = R.drawable.ic_download), contentDescription = "Baixar arquivo", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
