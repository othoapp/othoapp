package com.app.otho.ui.auth

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.otho.R
import com.app.otho.ui.theme.OthoTheme

@Composable
fun AuthScreen(
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = true,
    onGoogleClick: () -> Unit = {},
    onEmailClick: () -> Unit = {},
    onTermsClick: () -> Unit = {},
    onPrivacyClick: () -> Unit = {}
) {
    // AuthScreen always maintains clean white background
    val bgColor = Color.White
    val cardColor = Color(0xFFF3F4F6)
    val textColor = Color(0xFF0F172A)
    val subTextColor = Color(0xFF64748B)
    val dividerColor = Color(0xFFE2E8F0)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = bgColor
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Upper & Middle Content
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Brand Logo
                Image(
                    painter = painterResource(id = R.drawable.file_logo_otho),
                    contentDescription = stringResource(id = R.string.app_name),
                    modifier = Modifier
                        .height(84.dp)
                        .fillMaxWidth(0.85f),
                    contentScale = ContentScale.Fit
                )

                Spacer(modifier = Modifier.height(36.dp))

                // Title & Subtitle
                Text(
                    text = "Bem-vindo(a) ao Otho!",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Entre na sua conta para continuar.",
                    fontSize = 16.sp,
                    color = subTextColor,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(40.dp))

                // Google Button
                Surface(
                    onClick = onGoogleClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = cardColor
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_google),
                            contentDescription = "Google",
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(20.dp)
                                .background(dividerColor)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = "Continuar com Google",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = textColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Divider with "Ou"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = dividerColor
                    )
                    Text(
                        text = "Ou",
                        modifier = Modifier.padding(horizontal = 16.dp),
                        fontSize = 14.sp,
                        color = subTextColor
                    )
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        color = dividerColor
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Email Button
                Surface(
                    onClick = onEmailClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = cardColor
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_email_outlined),
                            contentDescription = "Email",
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(20.dp)
                                .background(dividerColor)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = "Continuar com o Email",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = textColor
                        )
                    }
                }
            }

            // Footer Text / Terms
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Ao continuar, você concorda com os",
                    fontSize = 13.sp,
                    color = subTextColor,
                    textAlign = TextAlign.Center
                )
                Row(horizontalArrangement = Arrangement.Center) {
                    Text(
                        text = "Termos de uso",
                        fontSize = 13.sp,
                        color = textColor,
                        fontWeight = FontWeight.Medium,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable { onTermsClick() }
                    )
                    Text(
                        text = " e ",
                        fontSize = 13.sp,
                        color = subTextColor
                    )
                    Text(
                        text = "Política de Privacidade.",
                        fontSize = 13.sp,
                        color = textColor,
                        fontWeight = FontWeight.Medium,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable { onPrivacyClick() }
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun AuthScreenPreview() {
    OthoTheme {
        AuthScreen()
    }
}
