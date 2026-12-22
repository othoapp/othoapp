package com.app.otho.ui.profile

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.app.otho.R
import java.io.File
import java.io.FileOutputStream

data class TransactionItem(
    val id: String,
    val title: String,
    val date: String,
    val amount: String,
    val status: String,
    val paymentMethod: String,
    val transactionCode: String,
    val cardBrand: String? = null,
    val cardLast4: String? = null,
    val billingPeriod: String? = null,
    val companyName: String = "Otho Tecnologia Ltda.",
    val companyCnpj: String = "58.412.983/0001-90"
)

@Composable
fun TransactionHistoryScreen(
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = true,
    onBackClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val bgColor = if (isDarkTheme) Color.Black else Color(0xFFF9FAFB)
    val cardColor = if (isDarkTheme) Color(0xFF141416) else Color.White
    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val borderColor = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE5E7EB)

    val transactions = listOf(
        TransactionItem(
            id = "1",
            title = "Assinatura Otho Essencial",
            date = "08/12/2026",
            amount = "R$ 49,90",
            status = "Pago",
            paymentMethod = "Cartão de Crédito",
            transactionCode = "TXN-20261208-8941",
            cardBrand = "Mastercard",
            cardLast4 = "8941",
            billingPeriod = "08/12/2026 a 08/01/2027",
            companyName = "Otho Tecnologia Ltda.",
            companyCnpj = "58.412.983/0001-90"
        ),
        TransactionItem(
            id = "2",
            title = "Assinatura Otho Essencial",
            date = "08/11/2026",
            amount = "R$ 49,90",
            status = "Pago",
            paymentMethod = "PIX",
            transactionCode = "TXN-20261108-7320",
            cardBrand = null,
            cardLast4 = null,
            billingPeriod = "08/11/2026 a 08/12/2026",
            companyName = "Otho Tecnologia Ltda.",
            companyCnpj = "58.412.983/0001-90"
        ),
        TransactionItem(
            id = "3",
            title = "Assinatura Otho Essencial",
            date = "08/10/2026",
            amount = "R$ 49,90",
            status = "Pago",
            paymentMethod = "Cartão de Crédito",
            transactionCode = "TXN-20261008-5412",
            cardBrand = "Visa",
            cardLast4 = "5412",
            billingPeriod = "08/10/2026 a 08/11/2026",
            companyName = "Otho Tecnologia Ltda.",
            companyCnpj = "58.412.983/0001-90"
        )
    )

    var selectedTransaction by remember { mutableStateOf<TransactionItem?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = bgColor
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar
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
                    text = "Histórico de Transações",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            if (transactions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Nenhuma transação encontrada.",
                        fontSize = 15.sp,
                        color = subTextColor
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    transactions.forEach { tx ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedTransaction = tx },
                            shape = RoundedCornerShape(20.dp),
                            color = cardColor,
                            border = BorderStroke(1.dp, borderColor)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = tx.title,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textColor
                                    )
                                    Text(
                                        text = tx.amount,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textColor
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = tx.date,
                                        fontSize = 13.sp,
                                        color = subTextColor
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFF22C55E).copy(alpha = 0.15f)
                                    ) {
                                        Text(
                                            text = tx.status,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF22C55E),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Receipt Dialog / Screen when clicking a transaction
    selectedTransaction?.let { tx ->
        AlertDialog(
            onDismissRequest = { selectedTransaction = null },
            containerColor = cardColor,
            shape = RoundedCornerShape(24.dp),
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recibo",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF22C55E).copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = tx.status,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF22C55E),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HorizontalDivider(color = borderColor)

                    // Empresa responsável pelo recebimento
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "EMISSOR DO RECIBO",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = subTextColor,
                            letterSpacing = 0.5.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = "Empresa:", fontSize = 14.sp, color = subTextColor)
                            Text(
                                text = tx.companyName,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = textColor
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = "CNPJ:", fontSize = 14.sp, color = subTextColor)
                            Text(
                                text = tx.companyCnpj,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = textColor
                            )
                        }
                    }

                    HorizontalDivider(color = borderColor)

                    // Detalhes da transação
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "DETALHES DA TRANSAÇÃO",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = subTextColor,
                            letterSpacing = 0.5.sp
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = "Descrição:", fontSize = 14.sp, color = subTextColor)
                            Text(
                                text = tx.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = "Valor:", fontSize = 14.sp, color = subTextColor)
                            Text(
                                text = tx.amount,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = "Data:", fontSize = 14.sp, color = subTextColor)
                            Text(
                                text = tx.date,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = textColor
                            )
                        }

                        if (!tx.billingPeriod.isNullOrBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = "Período:", fontSize = 14.sp, color = subTextColor)
                                Text(
                                    text = tx.billingPeriod,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textColor
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = "Método:", fontSize = 14.sp, color = subTextColor)
                            Text(
                                text = tx.paymentMethod,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = textColor
                            )
                        }

                        if (!tx.cardBrand.isNullOrBlank() && !tx.cardLast4.isNullOrBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(text = "Cartão:", fontSize = 14.sp, color = subTextColor)
                                Text(
                                    text = "${tx.cardBrand} •••• ${tx.cardLast4}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textColor
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = "Status:", fontSize = 14.sp, color = subTextColor)
                            Text(
                                text = tx.status,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF22C55E)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(text = "ID da transação:", fontSize = 14.sp, color = subTextColor)
                            Text(
                                text = tx.transactionCode,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = textColor
                            )
                        }
                    }

                    HorizontalDivider(color = borderColor)
                }
            },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { selectedTransaction = null }
                    ) {
                        Text(
                            text = "Fechar",
                            color = subTextColor,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                    }

                    Button(
                        onClick = {
                            try {
                                val pdfFile = generateReceiptPdf(context, tx)
                                sharePdf(context, pdfFile)
                            } catch (e: Exception) {
                                Toast.makeText(
                                    context,
                                    "Erro ao gerar PDF: ${e.message}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF22C55E),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_download),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Baixar", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }
        )
    }
}

private fun generateReceiptPdf(context: Context, tx: TransactionItem): File {
    val pdfDocument = PdfDocument()

    val pageWidth = 595
    val pageHeight = 842
    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
    val page = pdfDocument.startPage(pageInfo)
    val canvas = page.canvas

    val titlePaint = Paint().apply {
        color = android.graphics.Color.parseColor("#111827")
        textSize = 22f
        isFakeBoldText = true
        isAntiAlias = true
    }

    val subtitlePaint = Paint().apply {
        color = android.graphics.Color.parseColor("#6B7280")
        textSize = 12f
        isAntiAlias = true
    }

    val sectionHeaderPaint = Paint().apply {
        color = android.graphics.Color.parseColor("#111827")
        textSize = 13f
        isFakeBoldText = true
        isAntiAlias = true
    }

    val labelPaint = Paint().apply {
        color = android.graphics.Color.parseColor("#6B7280")
        textSize = 12f
        isAntiAlias = true
    }

    val valuePaint = Paint().apply {
        color = android.graphics.Color.parseColor("#111827")
        textSize = 12f
        isFakeBoldText = true
        isAntiAlias = true
    }

    val valueRegularPaint = Paint().apply {
        color = android.graphics.Color.parseColor("#111827")
        textSize = 12f
        isAntiAlias = true
    }

    val greenPaint = Paint().apply {
        color = android.graphics.Color.parseColor("#22C55E")
        textSize = 12f
        isFakeBoldText = true
        isAntiAlias = true
    }

    val linePaint = Paint().apply {
        color = android.graphics.Color.parseColor("#E5E7EB")
        strokeWidth = 1f
        style = Paint.Style.STROKE
    }

    val cardBgPaint = Paint().apply {
        color = android.graphics.Color.parseColor("#F9FAFB")
        style = Paint.Style.FILL
    }

    val greenBadgeBgPaint = Paint().apply {
        color = android.graphics.Color.parseColor("#DCFCE7")
        style = Paint.Style.FILL
    }

    var y = 50f
    val margin = 40f

    // Top Header
    canvas.drawText("OTHO", margin, y + 20f, titlePaint)
    canvas.drawText("COMPROVANTE DE PAGAMENTO / RECIBO DE ASSINATURA", margin, y + 38f, subtitlePaint)

    // Status Badge Top Right
    val badgeWidth = 70f
    val badgeHeight = 24f
    val badgeX = pageWidth - margin - badgeWidth
    val badgeY = y + 10f
    val badgeRect = RectF(badgeX, badgeY, badgeX + badgeWidth, badgeY + badgeHeight)
    canvas.drawRoundRect(badgeRect, 6f, 6f, greenBadgeBgPaint)
    canvas.drawText("PAGO", badgeX + 18f, badgeY + 16f, greenPaint)

    y += 65f
    canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
    y += 25f

    fun drawRow(label: String, value: String, isBold: Boolean = false) {
        canvas.drawText(label, margin, y, labelPaint)
        val paintToUse = if (isBold) valuePaint else valueRegularPaint
        val textWidth = paintToUse.measureText(value)
        canvas.drawText(value, pageWidth - margin - textWidth, y, paintToUse)
        y += 22f
    }

    // Section 1: EMISSOR DO RECIBO
    canvas.drawText("EMISSOR DO RECIBO", margin, y, sectionHeaderPaint)
    y += 20f
    drawRow("Razão Social:", tx.companyName)
    drawRow("CNPJ:", tx.companyCnpj)

    y += 10f
    canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
    y += 25f

    // Section 2: DETALHES DA TRANSAÇÃO
    canvas.drawText("DETALHES DA TRANSAÇÃO", margin, y, sectionHeaderPaint)
    y += 20f
    drawRow("ID da transação:", tx.transactionCode)
    drawRow("Descrição:", tx.title, isBold = true)
    drawRow("Data do pagamento:", tx.date)

    if (!tx.billingPeriod.isNullOrBlank()) {
        drawRow("Período de cobrança:", tx.billingPeriod)
    }

    drawRow("Método de pagamento:", tx.paymentMethod)

    if (!tx.cardBrand.isNullOrBlank() && !tx.cardLast4.isNullOrBlank()) {
        drawRow("Cartão:", "${tx.cardBrand} •••• ${tx.cardLast4}")
    }

    // Status row
    canvas.drawText("Status:", margin, y, labelPaint)
    val statusTextWidth = greenPaint.measureText(tx.status)
    canvas.drawText(tx.status, pageWidth - margin - statusTextWidth, y, greenPaint)
    y += 28f

    canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
    y += 20f

    // Section 3: VALOR TOTAL CARD
    val totalCardHeight = 50f
    val totalCardRect = RectF(margin, y, pageWidth - margin, y + totalCardHeight)
    canvas.drawRoundRect(totalCardRect, 10f, 10f, cardBgPaint)

    val totalLabelPaint = Paint(sectionHeaderPaint).apply { textSize = 14f }
    val totalValuePaint = Paint(titlePaint).apply { textSize = 18f }

    canvas.drawText("VALOR TOTAL", margin + 15f, y + 30f, totalLabelPaint)
    val totalValStr = tx.amount
    val totalValWidth = totalValuePaint.measureText(totalValStr)
    canvas.drawText(totalValStr, pageWidth - margin - 15f - totalValWidth, y + 32f, totalValuePaint)

    y += totalCardHeight + 50f

    // Footer
    val footerPaint = Paint().apply {
        color = android.graphics.Color.parseColor("#9CA3AF")
        textSize = 10f
        isAntiAlias = true
    }
    val footerLine1 = "Este recibo é um comprovante digital gerado pelo aplicativo Otho."
    val footerLine2 = "Documento emitido em ${tx.date}. Todos os direitos reservados."
    canvas.drawText(footerLine1, margin, y, footerPaint)
    y += 14f
    canvas.drawText(footerLine2, margin, y, footerPaint)

    pdfDocument.finishPage(page)

    val pdfFile = File(context.cacheDir, "recibo_otho_${tx.id}.pdf")
    val fos = FileOutputStream(pdfFile)
    pdfDocument.writeTo(fos)
    fos.close()
    pdfDocument.close()

    return pdfFile
}

private fun sharePdf(context: Context, pdfFile: File) {
    val authority = "${context.packageName}.fileprovider"
    val uri = FileProvider.getUriForFile(context, authority, pdfFile)

    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    context.startActivity(Intent.createChooser(shareIntent, "Salvar ou compartilhar recibo"))
}
