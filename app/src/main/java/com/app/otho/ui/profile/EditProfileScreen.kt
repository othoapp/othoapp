package com.app.otho.ui.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.app.otho.R
import com.app.otho.data.AppStrings
import com.app.otho.ui.theme.OthoTheme

@Composable
fun EditProfileScreen(
    modifier: Modifier = Modifier,
    initialName: String = "Klebson",
    initialEmail: String = "klebson@email.com",
    initialBirthDate: String = "",
    initialAvatarUrl: String? = null,
    initialProvider: String = "E-mail",
    isDarkTheme: Boolean = true,
    currentLanguage: String = "pt",
    onBackClick: () -> Unit = {},
    onSaveClick: (String, String, Uri?) -> Unit = { _, _, _ -> }
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    val email by remember(initialEmail) { mutableStateOf(initialEmail) }
    val birthDate by remember(initialBirthDate) { mutableStateOf(initialBirthDate) }
    var profileImageUri by remember { mutableStateOf<Uri?>(null) }
    val strings = remember(currentLanguage) { AppStrings(currentLanguage) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            profileImageUri = uri
        }
    }

    val bgColor = if (isDarkTheme) Color.Black else Color(0xFFF9FAFB)
    val cardColor = if (isDarkTheme) Color(0xFF141416) else Color.White
    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)
    val btnBgColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val btnTextColor = if (isDarkTheme) Color.Black else Color.White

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
                    text = strings.editProfile,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Profile Avatar with Edit Badge
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .clickable { imagePickerLauncher.launch("image/*") },
                contentAlignment = Alignment.BottomEnd
            ) {
                val displayImage = profileImageUri ?: initialAvatarUrl
                if (displayImage != null) {
                    AsyncImage(
                        model = displayImage,
                        contentDescription = "Foto de perfil",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.ic_user_avatar),
                        contentDescription = "Avatar",
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(cardColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_camera),
                        contentDescription = "Alterar foto",
                        tint = textColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Input Field 1: Nome (Editable)
            EditProfileField(
                iconRes = R.drawable.ic_user_outline,
                label = strings.name,
                value = name,
                enabled = true,
                isDarkTheme = isDarkTheme,
                onValueChange = { name = it }
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Input Field 2: Email (Read-only)
            EditProfileField(
                iconRes = R.drawable.ic_email_outlined,
                label = strings.email,
                value = email,
                enabled = false,
                isDarkTheme = isDarkTheme,
                onValueChange = {}
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Input Field 3: Data de nascimento (Strictly fixed / Read-only)
            EditProfileField(
                iconRes = R.drawable.ic_calendar,
                label = strings.birthDate,
                value = birthDate,
                enabled = false,
                isDarkTheme = isDarkTheme,
                onValueChange = {}
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Input Field 4: Provedor (Read-only)
            EditProfileField(
                iconRes = R.drawable.ic_globe,
                label = "Provedor",
                value = initialProvider,
                enabled = false,
                isDarkTheme = isDarkTheme,
                onValueChange = {}
            )

            Spacer(modifier = Modifier.height(48.dp))

            // Save Button
            Button(
                onClick = {
                    val parts = birthDate.split("/")
                    val isoDob = if (parts.size == 3) "${parts[2]}-${parts[1]}-${parts[0]}" else birthDate
                    onSaveClick(name, isoDob, profileImageUri)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = btnBgColor,
                    contentColor = btnTextColor
                )
            ) {
                Text(
                    text = strings.saveChanges,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun EditProfileField(
    iconRes: Int,
    label: String,
    value: String,
    enabled: Boolean,
    isDarkTheme: Boolean,
    onValueChange: (String) -> Unit
) {
    val cardColor = if (isDarkTheme) Color(0xFF141416) else Color.White
    val textColor = if (isDarkTheme) Color.White else Color(0xFF111827)
    val subTextColor = if (isDarkTheme) Color(0xFF9CA3AF) else Color(0xFF6B7280)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = cardColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = subTextColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    color = subTextColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                if (enabled) {
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        textStyle = TextStyle(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = textColor
                        ),
                        cursorBrush = SolidColor(textColor),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = if (value.isBlank()) "20/03/2006" else value,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = textColor
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun EditProfileScreenPreview() {
    OthoTheme {
        EditProfileScreen()
    }
}
