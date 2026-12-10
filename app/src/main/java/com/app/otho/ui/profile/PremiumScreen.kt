package com.app.otho.ui.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.otho.data.LocalAppStrings
import com.app.otho.ui.theme.OthoTheme

@Composable
fun PremiumScreen(
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = true,
    onBackClick: () -> Unit = {},
    onSubscribeClick: (String) -> Unit = {},
    onLearnMoreClick: () -> Unit = {}
) {
    val strings = LocalAppStrings.current

    val bgColor = if (isDarkTheme) Color.Black else Color(0xFFF9FAFB)
    val cardColor = if (isDarkTheme) Color(0xFF141416) else Color.White
    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val borderColor = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE5E7EB)

    val btnContainerColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val btnContentColor = if (isDarkTheme) Color.Black else Color.White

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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = strings.subscribeToOtho,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.chooseIdealPlan,
                        fontSize = 15.sp,
                        color = subTextColor
                    )
                }
                IconButton(onClick = onBackClick) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(cardColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "✕",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Plan Card 1: Otho Essencial
            PlanCard(
                planName = strings.othoEssential,
                price = "49,90",
                buttonText = strings.subscribeEssential,
                features = listOf(
                    strings.featureChat,
                    strings.featureImageCreation,
                    strings.feature250Mb
                ),
                cardColor = cardColor,
                textColor = textColor,
                subTextColor = subTextColor,
                borderColor = borderColor,
                btnContainerColor = btnContainerColor,
                btnContentColor = btnContentColor,
                onSubscribeClick = { onSubscribeClick("Otho Essencial") }
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Plan Card 2: Otho Pro
            PlanCard(
                planName = strings.othoPro,
                price = "79,90",
                buttonText = strings.subscribeProPlan,
                features = listOf(
                    strings.featureAllEssential,
                    strings.feature500Mb,
                    strings.featureHigherLimits
                ),
                cardColor = cardColor,
                textColor = textColor,
                subTextColor = subTextColor,
                borderColor = borderColor,
                btnContainerColor = btnContainerColor,
                btnContentColor = btnContentColor,
                onSubscribeClick = { onSubscribeClick("Otho Pro") }
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Footer Security Info
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🔒  ${strings.securePayment}",
                    fontSize = 13.sp,
                    color = subTextColor
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "|",
                    fontSize = 13.sp,
                    color = subTextColor
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = strings.cancelAnytime,
                    fontSize = 13.sp,
                    color = subTextColor
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun PlanCard(
    planName: String,
    price: String,
    buttonText: String,
    features: List<String>,
    cardColor: Color,
    textColor: Color,
    subTextColor: Color,
    borderColor: Color,
    btnContainerColor: Color,
    btnContentColor: Color,
    onSubscribeClick: () -> Unit
) {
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
            Text(
                text = planName,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = textColor
            )

            Spacer(modifier = Modifier.height(12.dp))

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

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = onSubscribeClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = btnContainerColor,
                    contentColor = btnContentColor
                )
            ) {
                Text(
                    text = buttonText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                features.forEach { feature ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(1.5.dp, textColor),
                            modifier = Modifier.size(20.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "✓",
                                    fontSize = 11.sp,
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
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun PremiumScreenPreview() {
    OthoTheme {
        PremiumScreen()
    }
}
