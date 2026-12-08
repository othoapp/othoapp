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
import com.app.otho.data.LibraryStorageManager
import com.app.otho.data.ChatSessionItem
import com.app.otho.data.ChatMessageItem
import com.app.otho.data.LocalizationManager
import com.app.otho.data.AppStrings
import com.app.otho.data.LocalAppStrings
import androidx.compose.runtime.CompositionLocalProvider
import com.app.otho.ui.auth.AuthScreen
import com.app.otho.ui.auth.EnterEmailScreen
import com.app.otho.ui.auth.ConfirmEmailScreen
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
import com.app.otho.ui.profile.ReportProblemScreen
import com.app.otho.ui.recents.RecentesScreen
import com.app.otho.ui.profile.StorageScreen
import com.app.otho.ui.theme.OthoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppScreen {
    AUTH_WELCOME,
    AUTH_ENTER_EMAIL,
    AUTH_CONFIRM_EMAIL,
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
    REPORT_PROBLEM,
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

            val savedDarkTheme = remember { prefs.getBoolean("is_dark_theme", false) }
            val savedLanguage = remember { LocalizationManager.getSavedLanguage(this@MainActivity) }
            val savedLocalChats = remember { ChatHistoryManager.loadLocalChats(this@MainActivity) }
            var isDarkTheme by remember { mutableStateOf(savedDarkTheme) }
            var currentLanguage by remember { mutableStateOf(savedLanguage) }

            androidx.compose.runtime.LaunchedEffect(currentLanguage) {
                val locale = when (currentLanguage) {
                    "en" -> java.util.Locale.forLanguageTag("en")
                    "es" -> java.util.Locale.forLanguageTag("es")
                    else -> java.util.Locale.forLanguageTag("pt-BR")
                }
                java.util.Locale.setDefault(locale)
            }
            val initialNewChatId = remember { java.util.UUID.randomUUID().toString() }
            var activeChatId by remember { mutableStateOf(initialNewChatId) }
            val chatHistory = remember {
                val list = mutableStateListOf<ChatItem>()
                val emptyNova = savedLocalChats.find { it.title == "Nova conversa" && it.messages.isEmpty() }
                val startId = emptyNova?.id ?: initialNewChatId
                list.add(ChatItem(startId, "Nova conversa"))
                if (savedLocalChats.isNotEmpty()) {
                    for (c in savedLocalChats) {
                        if (c.id != startId && c.id != initialNewChatId) {
                            list.add(ChatItem(c.id, c.title, c.isPinned))
                        }
                    }
                }
                list
            }
            val chatMessagesMap = remember {
                val map = mutableStateMapOf<String, List<ChatMessage>>()
                for (c in savedLocalChats) {
                    map[c.id] = c.messages.map { m ->
                        ChatMessage(
                            text = m.text,
                            isUser = m.isUser,
                            imageUrl = m.imageUrl,
                            imageBase64 = m.imageBase64,
                            imageBase64List = m.imageBase64List,
                            fileUrl = m.fileUrl,
                            fileName = m.fileName,
                            fileType = m.fileType,
                            fileSize = m.fileSize
                        )
                    }
                }
                map
            }
            var activeChatMessages by remember { mutableStateOf<List<ChatMessage>>(chatMessagesMap[activeChatId] ?: emptyList()) }
            androidx.compose.runtime.LaunchedEffect(activeChatId) {
                activeChatMessages = chatMessagesMap[activeChatId] ?: emptyList()
            }
            var currentScreen by remember { mutableStateOf(if (savedEmail.isNotBlank()) AppScreen.HOME else AppScreen.AUTH_WELCOME) }
            var currentEmail by remember { mutableStateOf(savedEmail) }
            var currentUserName by remember { mutableStateOf(savedName) }
            var currentBirthDate by remember { mutableStateOf(savedBirthDate) }
            var currentAvatarUrl by remember { mutableStateOf(savedAvatarUrl) }
            var currentGoogleIdToken by remember { mutableStateOf("") }
            var currentUserToken by remember { mutableStateOf("") }
            val coroutineScope = rememberCoroutineScope()

            fun toBackendUuid(id: String): String {
                if (id.isBlank()) return java.util.UUID.randomUUID().toString()
                val uuidRegex = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", RegexOption.IGNORE_CASE)
                if (uuidRegex.matches(id)) return id
                return try {
                    val md5 = java.security.MessageDigest.getInstance("MD5").digest(id.toByteArray())
                    val hex = md5.joinToString("") { "%02x".format(it) }
                    "${hex.substring(0,8)}-${hex.substring(8,12)}-${hex.substring(12,16)}-${hex.substring(16,20)}-${hex.substring(20,32)}"
                } catch (_: Exception) {
                    id
                }
            }

            fun startNewChatSession() {
                val currentMessages = chatMessagesMap[activeChatId] ?: emptyList()
                val currentChat = chatHistory.find { it.id == activeChatId }
                if (currentChat != null && currentChat.title == "Nova conversa" && currentMessages.isEmpty()) {
                    return
                }

                val existingEmpty = chatHistory.firstOrNull { it.title == "Nova conversa" && (chatMessagesMap[it.id].isNullOrEmpty()) }
                if (existingEmpty != null) {
                    activeChatId = existingEmpty.id
                    activeChatMessages = chatMessagesMap[existingEmpty.id] ?: emptyList()
                } else {
                    val newId = java.util.UUID.randomUUID().toString()
                    chatHistory.add(0, ChatItem(newId, "Nova conversa"))
                    activeChatId = newId
                    activeChatMessages = emptyList()
                }

                val emptyNovaChats = chatHistory.filter { it.title == "Nova conversa" && chatMessagesMap[it.id].isNullOrEmpty() }
                if (emptyNovaChats.size > 1) {
                    val keepId = activeChatId
                    chatHistory.removeAll { it.title == "Nova conversa" && chatMessagesMap[it.id].isNullOrEmpty() && it.id != keepId }
                }
            }

            val onChatDeleted: (String) -> Unit = { deletedId ->
                chatMessagesMap.remove(deletedId)
                if (activeChatId == deletedId) {
                    val nextChat = chatHistory.firstOrNull()
                    if (nextChat != null) {
                        activeChatId = nextChat.id
                        activeChatMessages = chatMessagesMap[activeChatId] ?: emptyList()
                    } else {
                        startNewChatSession()
                    }
                }
            }

            androidx.compose.runtime.LaunchedEffect(currentEmail) {
                if (currentEmail.isNotBlank()) {
                    try {
                        val remoteConversations = ChatApiClient.getConversations(currentEmail)
                        if (remoteConversations.isNotEmpty()) {
                            for (conv in remoteConversations) {
                                if (conv.title.isBlank() || conv.title == "Nova conversa") continue

                                val existingIndex = chatHistory.indexOfFirst {
                                    it.id == conv.id || toBackendUuid(it.id) == conv.id
                                }

                                if (existingIndex != -1) {
                                    val existingItem = chatHistory[existingIndex]
                                    val oldId = existingItem.id
                                    chatHistory[existingIndex] = existingItem.copy(id = conv.id, isPinned = conv.isPinned)

                                    val remoteMsgs = ChatApiClient.getMessages(conv.id)
                                    if (remoteMsgs.isNotEmpty()) {
                                        val mappedRemote = remoteMsgs.map { m ->
                                            ChatMessage(text = m.text ?: "", isUser = m.isUser, imageUrl = m.imageUrl)
                                        }
                                        val localMsgs = chatMessagesMap.remove(oldId) ?: emptyList()
                                        val combined = (localMsgs + mappedRemote).distinctBy { msg ->
                                            val cleanText = msg.text.trim()
                                            if (cleanText.isNotBlank()) {
                                                "${msg.isUser}_${cleanText}"
                                            } else {
                                                "${msg.isUser}_${msg.imageUrl?.take(40) ?: ""}_${msg.imageBase64?.take(40) ?: ""}_${msg.fileUrl?.take(40) ?: ""}"
                                            }
                                        }
                                        chatMessagesMap[conv.id] = combined
                                    } else if (oldId != conv.id) {
                                        val localMsgs = chatMessagesMap.remove(oldId)
                                        if (localMsgs != null) {
                                            chatMessagesMap[conv.id] = localMsgs
                                        }
                                    }
                                } else {
                                    chatHistory.add(ChatItem(conv.id, conv.title, conv.isPinned))
                                    val remoteMsgs = ChatApiClient.getMessages(conv.id)
                                    if (remoteMsgs.isNotEmpty()) {
                                        chatMessagesMap[conv.id] = remoteMsgs.map { m ->
                                            ChatMessage(text = m.text ?: "", isUser = m.isUser, imageUrl = m.imageUrl)
                                        }
                                    }
                                }
                            }

                            val seenIds = mutableSetOf<String>()
                            val uniqueChats = mutableListOf<ChatItem>()
                            for (chat in chatHistory) {
                                if (seenIds.add(chat.id)) {
                                    uniqueChats.add(chat)
                                }
                            }
                            if (uniqueChats.size != chatHistory.size) {
                                chatHistory.clear()
                                chatHistory.addAll(uniqueChats)
                            }
                        }
                    } catch (_: Exception) {}
                }
            }

            androidx.compose.runtime.LaunchedEffect(chatHistory.size, chatMessagesMap.size) {
                try {
                    val currentSessions = chatHistory.map { ch ->
                        ChatSessionItem(
                            id = ch.id,
                            title = ch.title,
                            isPinned = ch.isPinned,
                            messages = (chatMessagesMap[ch.id] ?: emptyList()).map { m ->
                                ChatMessageItem(
                                    isUser = m.isUser,
                                    text = m.text,
                                    imageUrl = m.imageUrl,
                                    imageBase64 = m.imageBase64,
                                    imageBase64List = m.imageBase64List,
                                    fileUrl = m.fileUrl,
                                    fileName = m.fileName,
                                    fileType = m.fileType,
                                    fileSize = m.fileSize
                                )
                            }.toMutableList()
                        )
                    }
                    LibraryStorageManager.syncChatFilesToLibrary(this@MainActivity, currentSessions, currentEmail)
                } catch (_: Exception) {}
            }

            CompositionLocalProvider(LocalAppStrings provides AppStrings(currentLanguage)) {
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
                                                            startNewChatSession()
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
                                    val res = AuthApiClient.sendOtp(email)
                                    withContext(Dispatchers.Main) {
                                        if (!res.message.isNullOrBlank()) {
                                            Toast.makeText(this@MainActivity, res.message, Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    currentScreen = AppScreen.AUTH_CONFIRM_EMAIL
                                }
                            }
                        )
                    }
                    AppScreen.AUTH_CONFIRM_EMAIL -> {
                        ConfirmEmailScreen(
                            email = currentEmail,
                            onBackClick = { currentScreen = AppScreen.AUTH_ENTER_EMAIL },
                            onResendClick = {
                                coroutineScope.launch {
                                    val res = AuthApiClient.sendOtp(currentEmail)
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(this@MainActivity, res.message ?: "Novo código enviado.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            onConfirmClick = { code, onError ->
                                coroutineScope.launch {
                                    try {
                                        val res = AuthApiClient.verifyOtp(currentEmail, code)
                                        if (res.success) {
                                            if (res.isNewUser == true || res.user == null) {
                                                currentScreen = AppScreen.AUTH_CREATE_ACCOUNT
                                            } else {
                                                currentUserName = res.user.name ?: currentEmail.substringBefore("@")
                                                currentBirthDate = res.user.birth_date ?: ""
                                                currentAvatarUrl = res.user.avatar_url ?: ""
                                                currentUserToken = res.token ?: ""
                                                saveSession(this@MainActivity, currentEmail, currentUserName, currentBirthDate, currentAvatarUrl)
                                                startNewChatSession()
                                                currentScreen = AppScreen.HOME
                                            }
                                        } else {
                                            withContext(Dispatchers.Main) {
                                                onError(res.message ?: "Código incorreto ou expirado.")
                                            }
                                        }
                                    } catch (e: Exception) {
                                        withContext(Dispatchers.Main) {
                                            onError("Erro de conexão ao verificar código.")
                                        }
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
                                            startNewChatSession()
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
                            onBackClick = { currentScreen = AppScreen.AUTH_CONFIRM_EMAIL },
                            onCreateAccountClick = { name, birthDate ->
                                coroutineScope.launch {
                                    try {
                                        val res = AuthApiClient.registerUser(currentEmail, name, null, birthDate)
                                        if (res.success) {
                                            currentUserName = res.user?.name ?: name
                                            currentBirthDate = res.user?.birth_date ?: birthDate
                                            currentAvatarUrl = res.user?.avatar_url ?: ""
                                            currentUserToken = res.token ?: ""
                                            saveSession(this@MainActivity, currentEmail, currentUserName, currentBirthDate, currentAvatarUrl)
                                            startNewChatSession()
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
                                            startNewChatSession()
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
                            initialMessages = activeChatMessages,
                            onMessagesChange = { newMessages ->
                                if (newMessages.isNotEmpty()) {
                                    chatMessagesMap[activeChatId] = newMessages
                                    val firstUserMsgObj = newMessages.firstOrNull { it.isUser } ?: newMessages.first()
                                    val rawText = firstUserMsgObj.text.trim()
                                    val title = when {
                                        rawText.isNotBlank() -> {
                                            if (rawText.length > 28) rawText.substring(0, 25) + "..." else rawText
                                        }
                                        !firstUserMsgObj.imageBase64.isNullOrBlank() || !firstUserMsgObj.imageUrl.isNullOrBlank() -> {
                                            "Imagem enviada"
                                        }
                                        !firstUserMsgObj.fileName.isNullOrBlank() -> {
                                            firstUserMsgObj.fileName
                                        }
                                        else -> {
                                            "Nova conversa"
                                        }
                                    }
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
                                                ChatMessageItem(
                                                    isUser = msg.isUser,
                                                    text = msg.text,
                                                    imageUrl = msg.imageUrl,
                                                    imageBase64 = msg.imageBase64,
                                                    imageBase64List = msg.imageBase64List,
                                                    fileUrl = msg.fileUrl,
                                                    fileName = msg.fileName,
                                                    fileType = msg.fileType,
                                                    fileSize = msg.fileSize
                                                )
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
                                startNewChatSession()
                            },
                            onChatItemClick = { chatItem ->
                                activeChatId = chatItem.id
                                activeChatMessages = chatMessagesMap[chatItem.id] ?: emptyList()
                                currentScreen = AppScreen.HOME
                            },
                            onChatDeleted = onChatDeleted,
                            onSendMessage = { message, payload ->
                                val imageBase64Str = payload as? String
                                val imageBase64ListParam = if (payload is List<*>) payload.filterIsInstance<String>() else null
                                ChatApiClient.sendChatMessage(
                                    userMessage = message,
                                    imageBase64 = imageBase64Str,
                                    imageBase64List = imageBase64ListParam,
                                    chatId = activeChatId,
                                    userEmail = currentEmail,
                                    userToken = currentUserToken,
                                    language = currentLanguage
                                )
                            }
                        )
                    }
                    AppScreen.PROFILE -> {
                        ProfileScreen(
                            isDarkTheme = isDarkTheme,
                            userName = currentUserName,
                            userEmail = if (currentEmail.isNotEmpty()) currentEmail else "klebson@email.com",
                            avatarUrl = currentAvatarUrl.ifEmpty { null },
                            currentLanguage = currentLanguage,
                            onBackClick = { currentScreen = AppScreen.HOME },
                            onEditClick = { currentScreen = AppScreen.EDIT_PROFILE },
                            onPremiumClick = { currentScreen = AppScreen.PREMIUM },
                            onAppearanceClick = { currentScreen = AppScreen.APPEARANCE },
                            onDataControlClick = { currentScreen = AppScreen.DATA_CONTROL },
                            onNotificationsClick = { currentScreen = AppScreen.NOTIFICATIONS },
                            onLanguageClick = { currentScreen = AppScreen.LANGUAGE },
                            onFeedbackClick = { currentScreen = AppScreen.FEEDBACK },
                            onReportProblemClick = { currentScreen = AppScreen.REPORT_PROBLEM },
                            onLogoutClick = {
                                clearSession(this@MainActivity)
                                currentEmail = ""
                                currentUserName = "Klebson"
                                currentBirthDate = ""
                                currentAvatarUrl = ""
                                currentScreen = AppScreen.AUTH_WELCOME
                                Toast.makeText(this@MainActivity, "Você saiu da sua conta com sucesso.", Toast.LENGTH_SHORT).show()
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
                            currentLanguage = currentLanguage,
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
                            onThemeChange = { dark ->
                                isDarkTheme = dark
                                prefs.edit().putBoolean("is_dark_theme", dark).apply()
                            },
                            onBackClick = { currentScreen = AppScreen.PROFILE }
                        )
                    }
                    AppScreen.DATA_CONTROL -> {
                        DataControlScreen(
                            isDarkTheme = isDarkTheme,
                            onBackClick = { currentScreen = AppScreen.PROFILE },
                            onStorageClick = { currentScreen = AppScreen.STORAGE },
                            onClearHistory = {
                                coroutineScope.launch {
                                    ChatHistoryManager.clearAllLocalChats(this@MainActivity)
                                    chatHistory.clear()
                                    chatMessagesMap.clear()
                                    try { ChatApiClient.clearHistory(currentEmail) } catch (_: Exception) {}

                                    startNewChatSession()

                                    Toast.makeText(this@MainActivity, "Histórico de conversas limpo!", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onDeleteAccount = {
                                coroutineScope.launch {
                                    if (currentEmail.isNotBlank()) {
                                        try { AuthApiClient.deleteAccount(currentEmail) } catch (_: Exception) {}
                                    }
                                    ChatHistoryManager.clearAllLocalChats(this@MainActivity)
                                    LibraryStorageManager.saveFiles(this@MainActivity, emptyList())
                                    chatHistory.clear()
                                    chatMessagesMap.clear()
                                    try { ChatApiClient.clearHistory(currentEmail) } catch (_: Exception) {}
                                    currentEmail = ""
                                    currentUserName = "Klebson"
                                    clearSession(this@MainActivity)
                                    currentScreen = AppScreen.AUTH_WELCOME
                                    Toast.makeText(this@MainActivity, "Conta excluída com sucesso.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                    AppScreen.STORAGE -> {
                        StorageScreen(
                            isDarkTheme = isDarkTheme,
                            userEmail = currentEmail,
                            onBackClick = { currentScreen = AppScreen.DATA_CONTROL },
                            onFileDeleted = { fileUrl ->
                                for ((chatId, msgs) in chatMessagesMap.entries.toList()) {
                                    val updated = msgs.map { m ->
                                        val img = m.imageBase64 ?: m.imageUrl
                                        if (img == fileUrl || m.fileUrl == fileUrl) {
                                            m.copy(imageUrl = null, imageBase64 = null, fileUrl = null, fileName = null, fileType = null, fileSize = null)
                                        } else {
                                            m
                                        }
                                    }
                                    chatMessagesMap[chatId] = updated
                                }
                                activeChatMessages = chatMessagesMap[activeChatId] ?: emptyList()
                            }
                        )
                    }
                    AppScreen.LANGUAGE -> {
                        LanguageScreen(
                            isDarkTheme = isDarkTheme,
                            currentLanguage = currentLanguage,
                            onLanguageChange = { langCode ->
                                currentLanguage = langCode
                                LocalizationManager.saveLanguage(this@MainActivity, langCode)
                                Toast.makeText(this@MainActivity, "Idioma atualizado com sucesso", Toast.LENGTH_SHORT).show()
                            },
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
                    AppScreen.REPORT_PROBLEM -> {
                        ReportProblemScreen(
                            isDarkTheme = isDarkTheme,
                            onBackClick = { currentScreen = AppScreen.PROFILE },
                            onSubmitClick = { currentScreen = AppScreen.PROFILE }
                        )
                    }
                    AppScreen.LIBRARY -> {
                        LibraryScreen(
                            isDarkTheme = isDarkTheme,
                            userEmail = currentEmail,
                            onBackClick = { currentScreen = AppScreen.HOME },
                            onFileDeleted = { fileUrl ->
                                for ((chatId, msgs) in chatMessagesMap.entries.toList()) {
                                    val updated = msgs.map { m ->
                                        val img = m.imageBase64 ?: m.imageUrl
                                        if (img == fileUrl || m.fileUrl == fileUrl) {
                                            m.copy(imageUrl = null, imageBase64 = null, fileUrl = null, fileName = null, fileType = null, fileSize = null)
                                        } else {
                                            m
                                        }
                                    }
                                    chatMessagesMap[chatId] = updated
                                }
                                activeChatMessages = chatMessagesMap[activeChatId] ?: emptyList()
                            }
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
                            },
                            onChatDeleted = onChatDeleted
                        )
                    }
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
    prefs.edit()
        .remove("email")
        .remove("name")
        .remove("birth_date")
        .remove("avatar_url")
        .apply()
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
