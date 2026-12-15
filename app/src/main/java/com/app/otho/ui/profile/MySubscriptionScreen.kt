package com.app.otho.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.otho.data.LocalAppStrings
import com.app.otho.network.SubscriptionDto

@Composable
fun MySubscriptionScreen(
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = true,
    subscription: SubscriptionDto? = null,
    onBackClick: () -> Unit = {},
    onChangePlanClick: () -> Unit = {},
    onCancelClick: () -> Unit = {},
    onReactivateClick: () -> Unit = {},
    onHistoryClick: () -> Unit = {}
) {
    val strings = LocalAppStrings.current

    val bgColor = if (isDarkTheme) Color.Black else Color(0xFFF9FAFB)
    val cardColor = if (isDarkTheme) Color(0xFF141416) else Color.White
    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val borderColor = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE5E7EB)

    val planName = subscription?.planName ?: "Otho Essencial"
    val isPro = planName.contains("Pro", ignoreCase = true)
    val price = if (isPro) "79,90" else "49,90"
    val status = subscription?.status ?: "active"
    val isScheduledCancellation = status == "scheduled_cancellation"
    val usagePercentage = subscription?.usagePercentage ?: 65
    val nextBilling = subscription?.nextBillingDate?.take(10) ?: "08/01/2027"

    var showReactivateDialog by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }

    val features = if (isPro) {
        listOf(
            strings.featureAllEssential,
            strings.feature500Mb,
            strings.featureHigherLimits
        )
    } else {
        listOf(
            strings.featureChat,
            strings.featureImageCreation,
            strings.feature250Mb
        )
    }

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                        text = strings.mySubscription,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }

                IconButton(onClick = onHistoryClick) {
                    Icon(
                        painter = androidx.compose.ui.res.painterResource(id = com.app.otho.R.drawable.ic_history),
                        contentDescription = "Histórico de Transações",
                        tint = textColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Main Subscription Info Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = cardColor,
                border = BorderStroke(1.dp, borderColor)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = planName,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (isScheduledCancellation) Color(0xFFF59E0B).copy(alpha = 0.2f) else Color(0xFF22C55E).copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = if (isScheduledCancellation) strings.scheduledCancellationStatus else strings.activeStatus,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isScheduledCancellation) Color(0xFFF59E0B) else Color(0xFF22C55E),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = "R$ ",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        Text(
                            text = price,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "/mês",
                            fontSize = 14.sp,
                            color = subTextColor,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    HorizontalDivider(color = borderColor, thickness = 1.dp)
                    Spacer(modifier = Modifier.height(20.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = strings.periodicity, fontSize = 14.sp, color = subTextColor)
                        Text(text = strings.monthly, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = strings.nextBilling, fontSize = 14.sp, color = subTextColor)
                        Text(text = nextBilling, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = textColor)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Plan Usage Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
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
                            text = strings.planUsage,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                        Text(
                            text = "$usagePercentage%",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    LinearProgressIndicator(
                        progress = { usagePercentage / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = textColor,
                        trackColor = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE5E7EB)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "$usagePercentage% ${strings.planUsedInCycle}",
                        fontSize = 13.sp,
                        color = subTextColor
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Included Features Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = cardColor,
                border = BorderStroke(1.dp, borderColor)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = strings.includedFeatures,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )

                    features.forEach { feature ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Transparent,
                                border = BorderStroke(1.5.dp, textColor),
                                modifier = Modifier.size(18.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "✓",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textColor
                                    )
                                }
                            }
                            Text(
                                text = feature,
                                fontSize = 14.sp,
                                color = textColor
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Action Buttons
            if (isScheduledCancellation) {
                Button(
                    onClick = { showReactivateDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF22C55E),
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = strings.reactivateSubscription,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Button(
                    onClick = onChangePlanClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDarkTheme) Color.White else Color(0xFF111827),
                        contentColor = if (isDarkTheme) Color.Black else Color(0xFFFFFFFF)
                    )
                ) {
                    Text(
                        text = strings.changePlan,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                TextButton(
                    onClick = { showCancelDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.cancelSubscription,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFEF4444)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Reactivate Confirmation Dialog / Card
    if (showReactivateDialog) {
        AlertDialog(
            onDismissRequest = { showReactivateDialog = false },
            containerColor = cardColor,
            title = {
                Text(
                    text = strings.reactivateSubscription,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            },
            text = {
                Text(
                    text = "Deseja reativar sua assinatura e cancelar o agendamento de encerramento?",
                    fontSize = 15.sp,
                    color = subTextColor
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReactivateDialog = false
                        onReactivateClick()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF22C55E),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(text = "Confirmar", fontWeight = FontWeight.Bold, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showReactivateDialog = false }
                ) {
                    Text(text = "Voltar", color = subTextColor, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    // Cancel Confirmation Dialog / Card
    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            containerColor = cardColor,
            title = {
                Text(
                    text = strings.cancelSubscription,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            },
            text = {
                Text(
                    text = "${strings.cancelWarning} $nextBilling.",
                    fontSize = 15.sp,
                    color = subTextColor,
                    lineHeight = 22.sp
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCancelDialog = false
                        onCancelClick()
                    }
                ) {
                    Text(
                        text = strings.confirmCancellation,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFEF4444)
                    )
                }
            },
            dismissButton = {
                Button(
                    onClick = { showCancelDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDarkTheme) Color.White else Color(0xFF111827),
                        contentColor = if (isDarkTheme) Color.Black else Color(0xFFFFFFFF)
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(text = strings.keepSubscription, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
