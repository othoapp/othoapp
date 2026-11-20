package com.app.otho.ui.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.otho.R
import com.app.otho.ui.theme.OthoTheme

@Composable
fun AppearanceScreen(
    modifier: Modifier = Modifier,
    isDarkTheme: Boolean = false,
    onThemeChange: (Boolean) -> Unit = {},
    onBackClick: () -> Unit = {}
) {
    var selectedTextSize by remember { mutableStateOf("Regular") }

    val bgColor = if (isDarkTheme) Color.Black else Color(0xFFF9FAFB)
    val cardColor = if (isDarkTheme) Color(0xFF141416) else Color.White
    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = bgColor
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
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
                    text = "Aparência",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Section 1: Tema
            Text(
                text = "Tema",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                modifier = Modifier.padding(bottom = 10.dp)
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = cardColor
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    RadioOptionItem(
                        text = "Claro",
                        selected = !isDarkTheme,
                        textColor = textColor,
                        unselectedColor = subTextColor,
                        onClick = {
                            onThemeChange(false)
                        }
                    )
                    RadioOptionItem(
                        text = "Escuro",
                        selected = isDarkTheme,
                        textColor = textColor,
                        unselectedColor = subTextColor,
                        onClick = {
                            onThemeChange(true)
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Section 2: Tamanho do texto
            Text(
                text = "Tamanho do texto",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                modifier = Modifier.padding(bottom = 10.dp)
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = cardColor
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    RadioOptionItem(
                        text = "Pequeno",
                        selected = selectedTextSize == "Pequeno",
                        textColor = textColor,
                        unselectedColor = subTextColor,
                        onClick = { selectedTextSize = "Pequeno" }
                    )
                    RadioOptionItem(
                        text = "Regular",
                        selected = selectedTextSize == "Regular",
                        textColor = textColor,
                        unselectedColor = subTextColor,
                        onClick = { selectedTextSize = "Regular" }
                    )
                    RadioOptionItem(
                        text = "Grande",
                        selected = selectedTextSize == "Grande",
                        textColor = textColor,
                        unselectedColor = subTextColor,
                        onClick = { selectedTextSize = "Grande" }
                    )
                }
            }
        }
    }
}

@Composable
fun RadioOptionItem(
    text: String,
    selected: Boolean,
    textColor: Color = Color.White,
    unselectedColor: Color = Color(0xFF9CA3AF),
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = textColor,
                unselectedColor = unselectedColor
            )
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = textColor
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun AppearanceScreenPreview() {
    OthoTheme {
        AppearanceScreen()
    }
}
