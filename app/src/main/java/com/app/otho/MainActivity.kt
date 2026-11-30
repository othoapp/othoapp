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
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.CustomCredential
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.app.otho.network.ChatApiClient
import com.app.otho.network.AuthApiClient
import com.app.otho.data.ChatHistoryManager
import com.app.otho.data.ChatSessionItem
import com.app.otho.data.ChatMessageItem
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

            val savedLocalChats = remember { ChatHistoryManager.loadLocalChats(this@MainActivity) }
            var isDarkTheme by remember { mutableStateOf(false) }
            var selectedTextSize by remember { mutableStateOf("Regular") }
            var activeChatId by remember { mutableStateOf(savedLocalChats.firstOrNull()?.id ?: "1") }
            val chatHistory = remember {
                val list = mutableStateListOf<ChatItem>()
                if (savedLocalChats.isNotEmpty()) {
                    for (c in savedLocalChats) {
                        list.add(ChatItem(c.id, c.title, c.isPinned))
                    }
                } else {
                    list.add(ChatItem("1", "Nova conversa"))
                }
                list
            }
            val chatMessagesMap = remember {
                val map = mutableStateMapOf<String, List<ChatMessage>>()
                for (c in savedLocalChats) {
                    map[c.id] = c.messages.map { m ->
                        ChatMessage(text = m.text, isUser = m.isUser, imageUrl = m.imageUrl)
                    }
                }
                map
            }
            var activeChatMessages by remember { mutableStateOf<List<ChatMessage>>(chatMessagesMap[activeChatId] ?: emptyList()) }
            var currentScreen by remember { mutableStateOf(if (savedEmail.isNotBlank()) AppScreen.HOME else AppScreen.AUTH_WELCOME) }
            var currentEmail by remember { mutableStateOf(savedEmail) }
            var currentUserName by remember { mutableStateOf(savedName) }
            var currentBirthDate by remember { mutableStateOf(savedBirthDate) }
            var currentAvatarUrl by remember { mutableStateOf(savedAvatarUrl) }
            var currentGoogleIdToken by remember { mutableStateOf("") }
            var currentUserToken by remember { mutableStateOf("") }
            val coroutineScope = rememberCoroutineScope()

            androidx.compose.runtime.LaunchedEffect(currentEmail) {
                if (currentEmail.isNotBlank()) {
                    val remoteConversations = ChatApiClient.getConversations(currentEmail)
                    if (remoteConversations.isNotEmpty()) {
                        chatHistory.clear()
                        for (conv in remoteConversations) {
                            chatHistory.add(ChatItem(conv.id, conv.title, conv.isPinned))
                            val remoteMsgs = ChatApiClient.getMessages(conv.id)
                            if (remoteMsgs.isNotEmpty()) {
                                chatMessagesMap[conv.id] = remoteMsgs.map { m ->
                                    ChatMessage(text = m.text ?: "", isUser = m.isUser, imageUrl = m.imageUrl)
                                }
                            }
                        }
                        if (activeChatId == "1" || !chatHistory.any { it.id == activeChatId }) {
                            activeChatId = chatHistory.first().id
                            activeChatMessages = chatMessagesMap[activeChatId] ?: emptyList()
                        }
                    }
                }
            }

            OthoTheme(darkTheme = isDarkTheme) {
                when (currentScreen) {
                    AppScreen.AUTH_WELCOME -> {
                        AuthScreen(
                            isDarkTheme = isDarkTheme,
                            onGoogleClick = {
                                coroutineScope.launch {
                                    handleGoogleSignIn(
                                        context = this@MainActivity,
                                        onSuccess = { email, name, idToken ->
                                            currentEmail = email
                                            currentUserName = name
                                            currentGoogleIdToken = idToken
                                            coroutineScope.launch {
                                                try {
                                                    val res = AuthApiClient.googleAuth(email, name, idToken, null)
                                                    if (res.success && res.user != null) {
                                                        currentUserName = res.user.name ?: name
                                                        currentBirthDate = res.user.birth_date ?: ""
                                                        currentAvatarUrl = res.user.avatar_url ?: ""
                                                        saveSession(this@MainActivity, currentEmail, currentUserName, currentBirthDate, currentAvatarUrl)
                                                        
                                                        if (currentBirthDate.isBlank()) {
                                                            currentScreen = AppScreen.AUTH_COMPLETE_PROFILE
                                                        } else {
                                                            currentScreen = AppScreen.HOME
                                                        }
                                                    } else {
                                                        currentScreen = AppScreen.AUTH_COMPLETE_PROFILE
                                                    }
                                                } catch (e: Exception) {
                                                    currentScreen = AppScreen.AUTH_COMPLETE_PROFILE
                                                }
                                            }
                                        },
                                        onError = { errorMsg ->
                                            Toast.makeText(this@MainActivity, errorMsg, Toast.LENGTH_LONG).show()
                                        }
                                    )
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
                                            currentUserToken = res.token ?: ""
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
                                            currentUserToken = res.token ?: ""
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
                                            currentUserToken = res.token ?: ""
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
                                if (newMessages.isNotEmpty()) {
                                    chatMessagesMap[activeChatId] = newMessages
                                    val firstUserMsg = newMessages.firstOrNull { it.isUser }?.text ?: newMessages.first().text
                                    val title = if (firstUserMsg.length > 28) firstUserMsg.substring(0, 25) + "..." else firstUserMsg
                                    val item = chatHistory.find { it.id == activeChatId }
                                    if (item != null) {
                                        if (item.title == "Nova conversa" || item.title.isBlank()) {
                                            item.title = title
                                        }
                                    } else {
                                        chatHistory.add(0, ChatItem(activeChatId, title))
                                    }
                                    val sessions = chatHistory.map { ch ->
                                        ChatSessionItem(
                                            id = ch.id,
                                            title = ch.title,
                                            isPinned = ch.isPinned,
                                            messages = (chatMessagesMap[ch.id] ?: emptyList()).map { msg ->
                                                ChatMessageItem(isUser = msg.isUser, text = msg.text, imageUrl = msg.imageUrl)
                                            }.toMutableList()
                                        )
                                    }
                                    ChatHistoryManager.saveLocalChats(this@MainActivity, sessions)
                                }
                            },
                            userName = currentUserName.substringBefore(" "),
                            userEmail = if (currentEmail.isNotEmpty()) currentEmail else "klebson@email.com",
                            avatarUrl = currentAvatarUrl.ifEmpty { null },
                            chatHistory = chatHistory,
                            chatMessagesMap = chatMessagesMap,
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
                                ChatApiClient.sendChatMessage(message, imageBase64, activeChatId, currentEmail, "otho_main")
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
                            userEmail = currentEmail,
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
                            userEmail = currentEmail,
                            onBackClick = { currentScreen = AppScreen.HOME }
                        )
                    }
                    AppScreen.RECENTES -> {
                        RecentesScreen(
                            isDarkTheme = isDarkTheme,
                            chatHistory = chatHistory,
                            chatMessagesMap = chatMessagesMap,
                            userEmail = currentEmail,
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

private const val WEB_CLIENT_ID = "135815534628-mskepjac961u0vti2lj6o7606efemdp4.apps.googleusercontent.com"

private suspend fun handleGoogleSignIn(
    context: android.content.Context,
    onSuccess: (email: String, name: String, idToken: String) -> Unit,
    onError: (message: String) -> Unit
) {
    try {
        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(WEB_CLIENT_ID)
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val credentialManager = CredentialManager.create(context)
        val result = credentialManager.getCredential(context, request)
        val credential = result.credential

        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val email = googleIdTokenCredential.id
            val rawName = googleIdTokenCredential.displayName
            val idToken = googleIdTokenCredential.idToken
            val displayName = if (!rawName.isNullOrBlank() && rawName != "Usuário Google") rawName else ""
            if (email.contains("@")) {
                withContext(Dispatchers.Main) {
                    onSuccess(email, displayName, idToken)
                }
            } else {
                withContext(Dispatchers.Main) {
                    onError("Não foi possível obter o e-mail da conta do Google.")
                }
            }
        } else {
            withContext(Dispatchers.Main) {
                onError("Credencial do Google não reconhecida.")
            }
        }
    } catch (e: Exception) {
        val detail = e.localizedMessage ?: e.message ?: "Cancelado ou indisponível"
        withContext(Dispatchers.Main) {
            onError("Google Sign-In: $detail")
        }
    }
}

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
