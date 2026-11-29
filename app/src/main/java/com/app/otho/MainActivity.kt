package com.app.otho

import android.os.Bundle
import android.widget.Toast
import android.app.Activity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.app.otho.model.ChatItem
import com.app.otho.model.ChatMessage
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.app.otho.network.ChatApiClient
import com.app.otho.network.AuthApiClient
import com.app.otho.ui.auth.AuthScreen
import com.app.otho.ui.auth.EnterEmailScreen
import com.app.otho.ui.auth.EnterPasswordScreen
import com.app.otho.ui.auth.CreateAccountScreen
import com.app.otho.ui.auth.CompleteProfileScreen
import com.app.otho.ui.home.MainHomeScreen
import com.app.otho.ui.library.LibraryScreen
import com.app.otho.ui.profile.AppearanceScreen
import com.app.otho.ui.profile.DataControlScreen
import com.app.otho.ui.profile.EditProfileScreen
import com.app.otho.ui.profile.FeedbackScreen
import com.app.otho.ui.profile.LanguageScreen
import com.app.otho.ui.profile.NotificationsScreen
import com.app.otho.ui.profile.PremiumScreen
import com.app.otho.ui.profile.ProfileScreen
import com.app.otho.ui.recents.RecentesScreen
import com.app.otho.ui.profile.StorageScreen
import com.app.otho.ui.theme.OthoTheme
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppScreen {
    AUTH_WELCOME,
    AUTH_ENTER_EMAIL,
    AUTH_ENTER_PASSWORD,
    AUTH_CREATE_ACCOUNT,
    AUTH_COMPLETE_PROFILE,
    HOME,
    PROFILE,
    EDIT_PROFILE,
    PREMIUM,
    APPEARANCE,
    DATA_CONTROL,
    STORAGE,
    LANGUAGE,
    NOTIFICATIONS,
    FEEDBACK,
    LIBRARY,
    RECENTES
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefs = getSharedPreferences("otho_session", android.content.Context.MODE_PRIVATE)
            val savedEmail = remember { prefs.getString("email", "") ?: "" }
            val savedName = remember { prefs.getString("name", "") ?: "" }
            val savedBirthDate = remember { prefs.getString("birth_date", "") ?: "" }
            val savedAvatarUrl = remember { prefs.getString("avatar_url", "") ?: "" }

            var isDarkTheme by remember { mutableStateOf(false) }
            var selectedTextSize by remember { mutableStateOf("Regular") }
            var activeChatId by remember { mutableStateOf("1") }
            val chatMessagesMap = remember { mutableStateMapOf<String, List<ChatMessage>>() }
            var activeChatMessages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
            var currentScreen by remember { mutableStateOf(if (savedEmail.isNotBlank()) AppScreen.HOME else AppScreen.AUTH_WELCOME) }
            var currentEmail by remember { mutableStateOf(savedEmail) }
            var currentUserName by remember { mutableStateOf(savedName) }
            var currentBirthDate by remember { mutableStateOf(savedBirthDate) }
            var currentAvatarUrl by remember { mutableStateOf(savedAvatarUrl) }
            var currentGoogleIdToken by remember { mutableStateOf("") }
            val coroutineScope = rememberCoroutineScope()

            val chatHistory = remember {
                mutableStateListOf(
                    ChatItem("1", "Nova conversa"),
                    ChatItem("2", "Como criar um app?"),
                    ChatItem("3", "Cuidados com o celular"),
                    ChatItem("4", "Dicas de marketing"),
                    ChatItem("5", "Ideias de negócio"),
                    ChatItem("6", "Ajuda no código"),
                    ChatItem("7", "Planejamento da loja"),
                    ChatItem("8", "Investimentos"),
                    ChatItem("9", "Tecnologia e IA"),
                    ChatItem("10", "Desenvolvimento mobile")
                )
            }

            val googleSignInLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { result ->
                if (result.resultCode == Activity.RESULT_OK) {
                    val task = com.google.android.gms.auth.api.signin.GoogleSignIn.getSignedInAccountFromIntent(result.data)
                    try {
                        val account = task.getResult(com.google.android.gms.common.api.ApiException::class.java)
                        val email = account?.email ?: ""
                        val name = account?.displayName ?: ""
                        val idToken = account?.idToken ?: ""
                        if (email.isNotBlank()) {
                            currentEmail = email
                            currentUserName = if (name.isNotBlank()) name else "Usuário Google"
                            currentGoogleIdToken = idToken
                            currentScreen = AppScreen.AUTH_COMPLETE_PROFILE
                        } else {
                            Toast.makeText(this@MainActivity, "Não foi possível obter o e-mail da conta do Google.", Toast.LENGTH_SHORT).show()
                        }
                    } catch (e: com.google.android.gms.common.api.ApiException) {
                        val reason = when (e.statusCode) {
                            12501 -> "Usuário cancelou o login (12501)"
                            7 -> "Sem conexão com a internet (7)"
                            10 -> "Erro de configuração no Google Console / SHA-1 (10)"
                            else -> "Erro (${e.statusCode}): ${e}"
                        }
                        Toast.makeText(this@MainActivity, "Google Sign-In falhou: $reason", Toast.LENGTH_LONG).show()
                    }
                } else {
                    Toast.makeText(this@MainActivity, "Login com o Google cancelado.", Toast.LENGTH_SHORT).show()
                }
            }

            OthoTheme(darkTheme = isDarkTheme) {
                when (currentScreen) {
                    AppScreen.AUTH_WELCOME -> {
                        AuthScreen(
                            isDarkTheme = isDarkTheme,
                            onGoogleClick = {
                                val gso = com.google.android.gms.auth.api.signin.GoogleSignInOptions.Builder(com.google.android.gms.auth.api.signin.GoogleSignInOptions.DEFAULT_SIGN_IN)
                                    .requestIdToken(WEB_CLIENT_ID)
                                    .requestEmail()
                                    .build()
                                val client = com.google.android.gms.auth.api.signin.GoogleSignIn.getClient(this@MainActivity, gso)
                                client.signOut().addOnCompleteListener {
                                    googleSignInLauncher.launch(client.signInIntent)
                                }
                            },
                            onEmailClick = {
                                currentScreen = AppScreen.AUTH_ENTER_EMAIL
                            }
                        )
                    }
                    AppScreen.AUTH_ENTER_EMAIL -> {
                        EnterEmailScreen(
                            onBackClick = { currentScreen = AppScreen.AUTH_WELCOME },
                            onContinueClick = { email ->
                                currentEmail = email
                                coroutineScope.launch {
                                    val exists = AuthApiClient.checkEmail(email)
                                    if (exists) {
                                        currentScreen = AppScreen.AUTH_ENTER_PASSWORD
                                    } else {
                                        currentScreen = AppScreen.AUTH_CREATE_ACCOUNT
                                    }
                                }
                            }
                        )
                    }
                    AppScreen.AUTH_ENTER_PASSWORD -> {
                        EnterPasswordScreen(
                            email = currentEmail,
                            onBackClick = { currentScreen = AppScreen.AUTH_ENTER_EMAIL },
                            onLoginClick = { password ->
                                coroutineScope.launch {
                                    try {
                                        val res = AuthApiClient.loginUser(currentEmail, password)
                                        if (res.success && res.user != null) {
                                            currentUserName = res.user.name ?: currentEmail.substringBefore("@")
                                            currentBirthDate = res.user.birth_date ?: ""
                                            currentAvatarUrl = res.user.avatar_url ?: ""
                                            saveSession(this@MainActivity, currentEmail, currentUserName, currentBirthDate, currentAvatarUrl)
                                            currentScreen = AppScreen.HOME
                                        } else {
                                            withContext(Dispatchers.Main) {
                                                Toast.makeText(this@MainActivity, res.message ?: "E-mail ou senha incorretos.", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    } catch (e: Exception) {
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(this@MainActivity, "Erro de conexão com o servidor.", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            },
                            onForgotPasswordClick = { /* Handle forgot password */ }
                        )
                    }
                    AppScreen.AUTH_CREATE_ACCOUNT -> {
                        CreateAccountScreen(
                            email = currentEmail,
                            onBackClick = { currentScreen = AppScreen.AUTH_ENTER_EMAIL },
                            onCreateAccountClick = { name, birthDate, password ->
                                coroutineScope.launch {
                                    try {
                                        val res = AuthApiClient.registerUser(currentEmail, name, password, birthDate)
                                        if (res.success) {
                                            currentUserName = res.user?.name ?: name
                                            currentBirthDate = res.user?.birth_date ?: birthDate
                                            currentAvatarUrl = res.user?.avatar_url ?: ""
                                            saveSession(this@MainActivity, currentEmail, currentUserName, currentBirthDate, currentAvatarUrl)
                                            currentScreen = AppScreen.HOME
                                        } else {
                                            withContext(Dispatchers.Main) {
                                                Toast.makeText(this@MainActivity, res.message ?: "Erro ao criar conta.", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    } catch (e: Exception) {
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(this@MainActivity, "Erro de conexão ao criar conta.", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            }
                        )
                    }
                    AppScreen.AUTH_COMPLETE_PROFILE -> {
                        CompleteProfileScreen(
                            initialName = currentUserName,
                            onBackClick = { currentScreen = AppScreen.AUTH_WELCOME },
                            onContinueClick = { name, birthDate ->
                                coroutineScope.launch {
                                    try {
                                        val res = AuthApiClient.googleAuth(currentEmail, name, currentGoogleIdToken, birthDate)
                                        if (res.success) {
                                            currentUserName = res.user?.name ?: name
                                            currentBirthDate = res.user?.birth_date ?: birthDate
                                            currentAvatarUrl = res.user?.avatar_url ?: ""
                                            saveSession(this@MainActivity, currentEmail, currentUserName, currentBirthDate, currentAvatarUrl)
                                            currentScreen = AppScreen.HOME
                                        } else {
                                            withContext(Dispatchers.Main) {
                                                Toast.makeText(this@MainActivity, res.message ?: "Erro ao completar perfil.", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    } catch (e: Exception) {
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(this@MainActivity, "Erro de conexão.", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            }
                        )
                    }
                    AppScreen.HOME -> {
                        MainHomeScreen(
                            isDarkTheme = isDarkTheme,
                            textSize = selectedTextSize,
                            initialMessages = activeChatMessages,
                            onMessagesChange = { newMessages ->
                                chatMessagesMap[activeChatId] = newMessages
                            },
                            userName = currentUserName.substringBefore(" "),
                            userEmail = if (currentEmail.isNotEmpty()) currentEmail else "klebson@email.com",
                            avatarUrl = currentAvatarUrl.ifEmpty { null },
                            chatHistory = chatHistory,
                            onProfileClick = { currentScreen = AppScreen.PROFILE },
                            onLibraryClick = { currentScreen = AppScreen.LIBRARY },
                            onSeeAllChatsClick = { currentScreen = AppScreen.RECENTES },
                            onNewChatClick = {
                                val newId = System.currentTimeMillis().toString()
                                chatHistory.add(0, ChatItem(newId, "Nova conversa"))
                                activeChatId = newId
                                activeChatMessages = emptyList()
                            },
                            onChatItemClick = { chatItem ->
                                activeChatId = chatItem.id
                                activeChatMessages = chatMessagesMap[chatItem.id] ?: emptyList()
                                currentScreen = AppScreen.HOME
                            },
                            onSendMessage = { message, imageBase64 ->
                                ChatApiClient.sendChatMessage(message, imageBase64)
                            }
                        )
                    }
                    AppScreen.PROFILE -> {
                        ProfileScreen(
                            isDarkTheme = isDarkTheme,
                            userName = currentUserName,
                            userEmail = if (currentEmail.isNotEmpty()) currentEmail else "klebson@email.com",
                            avatarUrl = currentAvatarUrl.ifEmpty { null },
                            onBackClick = { currentScreen = AppScreen.HOME },
                            onEditClick = { currentScreen = AppScreen.EDIT_PROFILE },
                            onPremiumClick = { currentScreen = AppScreen.PREMIUM },
                            onAppearanceClick = { currentScreen = AppScreen.APPEARANCE },
                            onDataControlClick = { currentScreen = AppScreen.DATA_CONTROL },
                            onNotificationsClick = { currentScreen = AppScreen.NOTIFICATIONS },
                            onLanguageClick = { currentScreen = AppScreen.LANGUAGE },
                            onFeedbackClick = { currentScreen = AppScreen.FEEDBACK },
                            onLogoutClick = {
                                clearSession(this@MainActivity)
                                currentEmail = ""
                                currentUserName = ""
                                currentBirthDate = ""
                                currentAvatarUrl = ""
                                currentScreen = AppScreen.AUTH_WELCOME
                            }
                        )
                    }
                    AppScreen.EDIT_PROFILE -> {
                        EditProfileScreen(
                            initialName = currentUserName,
                            initialEmail = currentEmail,
                            initialBirthDate = formatIsoToDisplay(currentBirthDate),
                            initialAvatarUrl = currentAvatarUrl.ifEmpty { null },
                            isDarkTheme = isDarkTheme,
                            onBackClick = { currentScreen = AppScreen.PROFILE },
                            onSaveClick = { newName, newBirthDate, newAvatarUri ->
                                currentUserName = newName
                                currentBirthDate = newBirthDate
                                coroutineScope.launch {
                                    val avatarB64 = if (newAvatarUri != null) {
                                        val b64 = uriToBase64(this@MainActivity, newAvatarUri)
                                        if (b64 != null) "data:image/jpeg;base64,$b64" else null
                                    } else {
                                        currentAvatarUrl
                                    }
                                    try {
                                        if (avatarB64 != null) currentAvatarUrl = avatarB64
                                        AuthApiClient.updateProfile(currentEmail, newName, newBirthDate, avatarB64)
                                    } catch (_: Exception) {}
                                    currentScreen = AppScreen.PROFILE
                                }
                            }
                        )
                    }
                    AppScreen.PREMIUM -> {
                        PremiumScreen(
                            isDarkTheme = isDarkTheme,
                            onBackClick = { currentScreen = AppScreen.PROFILE },
                            onSubscribeClick = { currentScreen = AppScreen.PROFILE },
                            onLearnMoreClick = { currentScreen = AppScreen.PROFILE }
                        )
                    }
                    AppScreen.APPEARANCE -> {
                        AppearanceScreen(
                            isDarkTheme = isDarkTheme,
                            selectedTextSize = selectedTextSize,
                            onThemeChange = { isDarkTheme = it },
                            onTextSizeChange = { selectedTextSize = it },
                            onBackClick = { currentScreen = AppScreen.PROFILE }
                        )
                    }
                    AppScreen.DATA_CONTROL -> {
                        DataControlScreen(
                            isDarkTheme = isDarkTheme,
                            onBackClick = { currentScreen = AppScreen.PROFILE },
                            onStorageClick = { currentScreen = AppScreen.STORAGE },
                            onClearHistory = {
                                chatHistory.clear()
                            },
                            onDeleteAccount = {
                                currentScreen = AppScreen.AUTH_WELCOME
                            }
                        )
                    }
                    AppScreen.STORAGE -> {
                        StorageScreen(
                            isDarkTheme = isDarkTheme,
                            onBackClick = { currentScreen = AppScreen.DATA_CONTROL }
                        )
                    }
                    AppScreen.LANGUAGE -> {
                        LanguageScreen(
                            isDarkTheme = isDarkTheme,
                            onBackClick = { currentScreen = AppScreen.PROFILE }
                        )
                    }
                    AppScreen.NOTIFICATIONS -> {
                        NotificationsScreen(
                            isDarkTheme = isDarkTheme,
                            onBackClick = { currentScreen = AppScreen.PROFILE }
                        )
                    }
                    AppScreen.FEEDBACK -> {
                        FeedbackScreen(
                            isDarkTheme = isDarkTheme,
                            onBackClick = { currentScreen = AppScreen.PROFILE },
                            onSubmitClick = { currentScreen = AppScreen.PROFILE }
                        )
                    }
                    AppScreen.LIBRARY -> {
                        LibraryScreen(
                            isDarkTheme = isDarkTheme,
                            onBackClick = { currentScreen = AppScreen.HOME }
                        )
                    }
                    AppScreen.RECENTES -> {
                        RecentesScreen(
                            isDarkTheme = isDarkTheme,
                            chatHistory = chatHistory,
                            onBackClick = { currentScreen = AppScreen.HOME },
                            onChatClick = { chatItem ->
                                activeChatId = chatItem.id
                                activeChatMessages = chatMessagesMap[chatItem.id] ?: emptyList()
                                currentScreen = AppScreen.HOME
                            }
                        )
                    }
                }
            }
        }
    }
}

private const val WEB_CLIENT_ID = "135815534628-8vj94nko2fenum4m7d2bqq8up24ivsoi.apps.googleusercontent.com"

private fun formatIsoToDisplay(isoDate: String): String {
    return try {
        val parts = isoDate.split("-")
        if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else isoDate
    } catch (_: Exception) {
        isoDate
    }
}

private fun saveSession(context: android.content.Context, email: String, name: String, birthDate: String, avatarUrl: String) {
    val prefs = context.getSharedPreferences("otho_session", android.content.Context.MODE_PRIVATE)
    prefs.edit()
        .putString("email", email)
        .putString("name", name)
        .putString("birth_date", birthDate)
        .putString("avatar_url", avatarUrl)
        .apply()
}

private fun clearSession(context: android.content.Context) {
    val prefs = context.getSharedPreferences("otho_session", android.content.Context.MODE_PRIVATE)
    prefs.edit().clear().apply()
}

private fun uriToBase64(context: android.content.Context, uri: android.net.Uri): String? {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val bytes = inputStream.readBytes()
        inputStream.close()
        android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}
