package com.app.otho.ui.profile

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
import com.app.otho.R

data class TransactionItem(
    val id: String,
    val title: String,
    val date: String,
    val amount: String,
    val status: String,
    val paymentMethod: String,
    val transactionCode: String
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
        TransactionItem("1", "Assinatura Otho Essencial", "08/12/2026", "R$ 49,90", "Pago", "Cartão de Crédito", "TXN-20261208-8941"),
        TransactionItem("2", "Assinatura Otho Essencial", "08/11/2026", "R$ 49,90", "Pago", "PIX", "TXN-20261108-7320"),
        TransactionItem("3", "Assinatura Otho Essencial", "08/10/2026", "R$ 49,90", "Pago", "Cartão de Crédito", "TXN-20261008-5412")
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
            title = {
                Column {
                    Text(
                        text = "Comprovante de Pagamento",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Otho App • Transação Segura",
                        fontSize = 12.sp,
                        color = subTextColor
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = borderColor)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Descrição:", fontSize = 14.sp, color = subTextColor)
                        Text(text = tx.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textColor)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Valor:", fontSize = 14.sp, color = subTextColor)
                        Text(text = tx.amount, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textColor)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Data:", fontSize = 14.sp, color = subTextColor)
                        Text(text = tx.date, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = textColor)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Método:", fontSize = 14.sp, color = subTextColor)
                        Text(text = tx.paymentMethod, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = textColor)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Status:", fontSize = 14.sp, color = subTextColor)
                        Text(text = tx.status, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF22C55E))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "Código ID:", fontSize = 14.sp, color = subTextColor)
                        Text(text = tx.transactionCode, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = textColor)
                    }

                    HorizontalDivider(color = borderColor)
                }
            },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = { selectedTransaction = null }
                    ) {
                        Text(text = "Fechar", color = subTextColor, fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            Toast.makeText(context, "Comprovante baixado com sucesso!", Toast.LENGTH_SHORT).show()
                            selectedTransaction = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF22C55E),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(text = "Baixar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        )
    }
}
