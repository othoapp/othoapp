package com.app.otho.ui.profile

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.otho.data.LocalAppStrings

@Composable
fun ChangePlanScreen(
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = true,
    currentPlanName: String = "Otho Essencial",
    onBackClick: () -> Unit = {},
    onConfirmChange: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current

    val bgColor = if (isDarkTheme) Color.Black else Color(0xFFF9FAFB)
    val cardColor = if (isDarkTheme) Color(0xFF141416) else Color.White
    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val borderColor = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE5E7EB)

    var selectedPlan by remember { mutableStateOf(if (currentPlanName.contains("Pro", true)) "Otho Essencial" else "Otho Pro") }
    var showConfirmationDialog by remember { mutableStateOf(false) }

    val newPrice = if (selectedPlan == "Otho Pro") "R$ 79,90/mês" else "R$ 49,90/mês"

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
                        painter = androidx.compose.ui.res.painterResource(id = com.app.otho.R.drawable.ic_back),
                        contentDescription = strings.back,
                        tint = textColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.changePlan,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Plan Options
            val plans = listOf(
                Triple("Otho Essencial", "R$ 49,90/mês", listOf(strings.featureChat, strings.featureImageCreation, strings.feature250Mb)),
                Triple("Otho Pro", "R$ 79,90/mês", listOf(strings.featureAllEssential, strings.feature500Mb, strings.featureHigherLimits))
            )

            plans.forEach { (name, price, _) ->
                val isCurrent = currentPlanName.equals(name, true)
                val isSelected = selectedPlan == name

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedPlan = name },
                    shape = RoundedCornerShape(20.dp),
                    color = cardColor,
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) textColor else borderColor
                    )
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
                                text = name,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                            if (isCurrent) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF22C55E).copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = strings.activeStatus,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF22C55E),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = price,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = { showConfirmationDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDarkTheme) Color.White else Color(0xFF111827),
                    contentColor = if (isDarkTheme) Color.Black else Color.White
                )
            ) {
                Text(
                    text = strings.changePlan,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showConfirmationDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmationDialog = false },
            containerColor = cardColor,
            title = {
                Text(text = strings.changePlan, color = textColor, fontWeight = FontWeight.Bold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = "Plano atual: $currentPlanName", color = textColor)
                    Text(text = "Novo plano escolhido: $selectedPlan", color = textColor)
                    Text(text = "Novo valor mensal: $newPrice", color = textColor)
                    Text(text = "Data de aplicação: Próximo ciclo de faturamento", color = subTextColor, fontSize = 13.sp)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmationDialog = false
                        onConfirmChange(selectedPlan)
                    }
                ) {
                    Text(text = "Confirmar alteração", color = textColor, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmationDialog = false }) {
                    Text(text = strings.cancel, color = subTextColor)
                }
            }
        )
    }
}
