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
import com.app.otho.ui.profile.MySubscriptionScreen
import com.app.otho.ui.profile.ChangePlanScreen
import com.app.otho.ui.profile.CancelSubscriptionScreen
import com.app.otho.ui.profile.TransactionHistoryScreen
import com.app.otho.network.SubscriptionDto
import com.app.otho.network.CreateSubscriptionRequest
import com.app.otho.network.ChangePlanRequest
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
    RECENTES,
    MY_SUBSCRIPTION,
    CHANGE_PLAN,
    CANCEL_SUBSCRIPTION,
    TRANSACTION_HISTORY
}

class MainActivity : ComponentActivity() {
    private var pendingDeepLinkData by mutableStateOf<android.net.Uri?>(null)

    private var googleSignInLauncher: androidx.activity.result.ActivityResultLauncher<android.content.Intent>? = null
    private var onGoogleSignInSuccessCallback: ((email: String, name: String, idToken: String) -> Unit)? = null
    private var onGoogleSignInErrorCallback: ((message: String) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        pendingDeepLinkData = intent?.data

        googleSignInLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                try {
                    val account = task.getResult(ApiException::class.java)
                    var email = account?.email ?: ""
                    var name = account?.displayName ?: ""
                    val idToken = account?.idToken ?: ""

                    if (!email.contains("@") && !idToken.isNullOrBlank()) {
                        val (extractedEmail, extractedName) = extractEmailAndNameFromIdToken(idToken)
                        if (!extractedEmail.isNullOrBlank()) email = extractedEmail
                        if (name.isBlank() && !extractedName.isNullOrBlank()) name = extractedName
                    }

                    if (email.contains("@")) {
                        onGoogleSignInSuccessCallback?.invoke(email, name, idToken)
                    } else {
                        onGoogleSignInErrorCallback?.invoke("Não foi possível obter o e-mail da conta do Google.")
                    }
                } catch (e: ApiException) {
                    if (e.statusCode != 12501 && e.statusCode != 16) {
                        onGoogleSignInErrorCallback?.invoke("Erro no Google Sign-In (${e.statusCode}).")
                    }
                }
            }
        }

        enableEdgeToEdge()
        setContent {
            val prefs = getSharedPreferences("otho_session", android.content.Context.MODE_PRIVATE)
            val savedEmail = remember { prefs.getString("email", "") ?: "" }
            val savedName = remember { prefs.getString("name", "") ?: "" }
            val savedBirthDate = remember { prefs.getString("birth_date", "") ?: "" }
            val savedAvatarUrl = remember { prefs.getString("avatar_url", "") ?: "" }

            var currentEmail by remember { mutableStateOf(savedEmail) }
            var currentScreen by remember { mutableStateOf(AppScreen.AUTH_WELCOME) }
            var currentUserName by remember { mutableStateOf(savedName) }
            var currentBirthDate by remember { mutableStateOf(savedBirthDate) }
            var currentAvatarUrl by remember { mutableStateOf(savedAvatarUrl) }
            var currentProvider by remember { mutableStateOf("Google") }
            var currentGoogleIdToken by remember { mutableStateOf("") }
            var currentUserToken by remember { mutableStateOf("") }
            var currentUserId by remember { mutableStateOf("") }
            val coroutineScope = rememberCoroutineScope()

            val savedDarkTheme = remember { prefs.getBoolean("is_dark_theme", false) }
            val savedLanguage = remember { LocalizationManager.getSavedLanguage(this@MainActivity) }
            var isDarkTheme by remember { mutableStateOf(savedDarkTheme) }
            var currentLanguage by remember { mutableStateOf(savedLanguage) }
            var userSubscription by remember { mutableStateOf<SubscriptionDto?>(null) }

            androidx.compose.runtime.LaunchedEffect(Unit) {
                if (savedEmail.isNotBlank() && savedBirthDate.isNotBlank()) {
                    try {
                        val checkRes = AuthApiClient.checkEmailDetails(savedEmail)
                        if (checkRes.exists && checkRes.user != null && !checkRes.user.birth_date.isNullOrBlank()) {
                            currentEmail = savedEmail
                            currentUserName = checkRes.user.name ?: savedName
                            currentBirthDate = checkRes.user.birth_date ?: savedBirthDate
                            currentAvatarUrl = checkRes.user.avatar_url ?: savedAvatarUrl
                            saveSession(this@MainActivity, currentEmail, currentUserName, currentBirthDate, currentAvatarUrl)
                            currentScreen = AppScreen.HOME
                        } else {
                            clearSession(this@MainActivity)
                            currentEmail = ""
                            currentUserName = ""
                            currentBirthDate = ""
                            currentAvatarUrl = ""
                            currentScreen = AppScreen.AUTH_WELCOME
                        }
                    } catch (_: Exception) {
                        clearSession(this@MainActivity)
                        currentEmail = ""
                        currentUserName = ""
                        currentBirthDate = ""
                        currentAvatarUrl = ""
                        currentScreen = AppScreen.AUTH_WELCOME
                    }
                } else {
                    clearSession(this@MainActivity)
                    currentEmail = ""
                    currentUserName = ""
                    currentBirthDate = ""
                    currentAvatarUrl = ""
                    currentScreen = AppScreen.AUTH_WELCOME
                }
            }

            androidx.compose.runtime.LaunchedEffect(pendingDeepLinkData) {
                pendingDeepLinkData?.let { uri ->
                    if (uri.scheme == "otho" && uri.host == "auth-callback") {
                        val accessToken = uri.getQueryParameter("access_token") ?: run {
                            uri.fragment?.let { fragment ->
                                fragment.split("&")
                                    .map { it.split("=") }
                                    .firstOrNull { it.size == 2 && it[0] == "access_token" }
                                    ?.get(1)
                            }
                        }
                        val code = uri.getQueryParameter("code")
                        val error = uri.getQueryParameter("error") ?: uri.getQueryParameter("error_description")

                        if (!error.isNullOrBlank()) {
                            Toast.makeText(this@MainActivity, "Erro na autenticação: $error", Toast.LENGTH_LONG).show()
                        } else if (!accessToken.isNullOrBlank() || !code.isNullOrBlank()) {
                            Toast.makeText(this@MainActivity, "Autenticação via Supabase realizada com sucesso!", Toast.LENGTH_LONG).show()
                            val emailParam = uri.getQueryParameter("email") ?: currentEmail
                            if (!emailParam.isNullOrBlank()) {
                                currentEmail = emailParam
                                coroutineScope.launch {
                                    try {
                                        val profileRes = AuthApiClient.getProfile(emailParam)
                                        if (profileRes.success && profileRes.user != null && !profileRes.user.birth_date.isNullOrBlank()) {
                                            currentUserName = profileRes.user.name ?: currentEmail.substringBefore("@")
                                            currentBirthDate = profileRes.user.birth_date ?: ""
                                            currentAvatarUrl = profileRes.user.avatar_url ?: ""
                                            val p = profileRes.user.provider?.lowercase() ?: ""
                                            if (p.isNotBlank()) {
                                                currentProvider = if (p.contains("google")) "Google" else "E-mail"
                                            }
                                            saveSession(this@MainActivity, currentEmail, currentUserName, currentBirthDate, currentAvatarUrl)
                                            currentScreen = AppScreen.HOME
                                        } else {
                                            currentScreen = AppScreen.AUTH_CREATE_ACCOUNT
                                        }
                                    } catch (_: Exception) {
                                        currentScreen = AppScreen.AUTH_CREATE_ACCOUNT
                                    }
                                }
                            } else {
                                currentScreen = AppScreen.AUTH_CREATE_ACCOUNT
                            }
                        } else {
                            Toast.makeText(this@MainActivity, "Callback de autenticação recebido.", Toast.LENGTH_SHORT).show()
                        }
                        pendingDeepLinkData = null
                    }
                }
            }

            androidx.compose.runtime.LaunchedEffect(currentEmail) {
                if (currentEmail.isNotEmpty()) {
                    try {
                        userSubscription = ChatApiClient.getSubscription(currentEmail)
                    } catch (_: Exception) {}
                }
            }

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
            val chatHistory = remember { mutableStateListOf<ChatItem>(ChatItem(initialNewChatId, "Nova conversa")) }
            val chatMessagesMap = remember { mutableStateMapOf<String, List<ChatMessage>>() }
            var activeChatMessages by remember { mutableStateOf<List<ChatMessage>>(chatMessagesMap[activeChatId] ?: emptyList()) }
            androidx.compose.runtime.LaunchedEffect(activeChatId) {
                activeChatMessages = chatMessagesMap[activeChatId] ?: emptyList()
            }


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
                chatHistory.clear()
                chatMessagesMap.clear()

                val userLocalChats = ChatHistoryManager.loadLocalChats(this@MainActivity, currentEmail)
                val emptyNova = userLocalChats.find { it.title == "Nova conversa" && it.messages.isEmpty() }
                val startId = emptyNova?.id ?: java.util.UUID.randomUUID().toString()
                
                chatHistory.add(ChatItem(startId, "Nova conversa"))
                activeChatId = startId

                if (userLocalChats.isNotEmpty()) {
                    for (c in userLocalChats) {
                        if (c.id != startId) {
                            chatHistory.add(ChatItem(c.id, c.title, c.isPinned))
                        }
                        chatMessagesMap[c.id] = c.messages.map { m ->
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
                }

                if (currentEmail.isNotBlank()) {
                    try {
                        userSubscription = ChatApiClient.getSubscription(currentEmail)
                    } catch (_: Exception) {}

                    try {
                        val profileRes = AuthApiClient.getProfile(currentEmail)
                        if (profileRes.success && profileRes.user != null) {
                            currentUserName = profileRes.user.name.takeIf { !it.isNullOrBlank() } ?: currentUserName
                            currentBirthDate = profileRes.user.birth_date.takeIf { !it.isNullOrBlank() } ?: currentBirthDate
                            currentAvatarUrl = profileRes.user.avatar_url.takeIf { !it.isNullOrBlank() } ?: currentAvatarUrl
                            saveSession(this@MainActivity, currentEmail, currentUserName, currentBirthDate, currentAvatarUrl)
                        }
                    } catch (_: Exception) {}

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
                        var isGoogleLoading by remember { mutableStateOf(false) }
                        AuthScreen(
                            isDarkTheme = isDarkTheme,
                            onGoogleClick = {
                                if (isGoogleLoading) return@AuthScreen
                                isGoogleLoading = true
                                val processGoogleResult: (String, String, String) -> Unit = { email, name, idToken ->
                                    // Limpa completamente qualquer sessão e estado da conta anterior
                                    clearSession(this@MainActivity)
                                    currentEmail = email
                                    currentUserName = name
                                    currentBirthDate = ""
                                    currentAvatarUrl = ""
                                    currentGoogleIdToken = idToken
                                    currentUserToken = ""

                                    coroutineScope.launch {
                                        try {
                                            val res = AuthApiClient.googleAuth(email, name, idToken, null)
                                            withContext(Dispatchers.Main) {
                                                isGoogleLoading = false
                                                if (res.success && res.user != null) {
                                                    currentUserToken = res.token ?: ""
                                                    currentUserId = res.user.id ?: ""
                                                    currentUserName = if (!res.user.name.isNullOrBlank()) res.user.name else name
                                                    currentAvatarUrl = res.user.avatar_url ?: ""

                                                    val dbDob = res.user.birth_date?.trim()
                                                    val hasValidDob = !dbDob.isNullOrBlank() && !dbDob.equals("null", ignoreCase = true)
                                                    val isProfileComplete = hasValidDob || res.needsProfileCompletion == false || res.user.profile_completed == true

                                                    if (hasValidDob) {
                                                        currentBirthDate = dbDob
                                                        saveSession(this@MainActivity, email, currentUserName, currentBirthDate, currentAvatarUrl)
                                                        startNewChatSession()
                                                        currentScreen = AppScreen.HOME
                                                    } else if (isProfileComplete) {
                                                        coroutineScope.launch {
                                                            try {
                                                                val prof = AuthApiClient.getProfile(email)
                                                                val profDob = prof.user?.birth_date?.trim()
                                                                if (prof.success && !profDob.isNullOrBlank() && !profDob.equals("null", ignoreCase = true)) {
                                                                    currentBirthDate = profDob
                                                                    saveSession(this@MainActivity, email, currentUserName, currentBirthDate, currentAvatarUrl)
                                                                    startNewChatSession()
                                                                    currentScreen = AppScreen.HOME
                                                                } else {
                                                                    currentBirthDate = ""
                                                                    currentScreen = AppScreen.AUTH_COMPLETE_PROFILE
                                                                }
                                                            } catch (_: Exception) {
                                                                currentBirthDate = ""
                                                                currentScreen = AppScreen.AUTH_COMPLETE_PROFILE
                                                            }
                                                        }
                                                    } else {
                                                        // Novo usuário ou perfil realmente incompleto -> vai para AUTH_COMPLETE_PROFILE
                                                        currentBirthDate = ""
                                                        currentScreen = AppScreen.AUTH_COMPLETE_PROFILE
                                                    }
                                                } else {
                                                    clearSession(this@MainActivity)
                                                    currentEmail = ""
                                                    currentUserName = ""
                                                    currentBirthDate = ""
                                                    currentAvatarUrl = ""
                                                    Toast.makeText(this@MainActivity, res.message ?: "Erro na autenticação com o Google.", Toast.LENGTH_LONG).show()
                                                }
                                            }
                                        } catch (e: Exception) {
                                            withContext(Dispatchers.Main) {
                                                isGoogleLoading = false
                                                clearSession(this@MainActivity)
                                                currentEmail = ""
                                                currentUserName = ""
                                                currentBirthDate = ""
                                                currentAvatarUrl = ""
                                                Toast.makeText(this@MainActivity, "Erro de conexão com o servidor. Tente novamente.", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    }
                                }

                                coroutineScope.launch {
                                    handleGoogleSignIn(
                                        context = this@MainActivity,
                                        onSuccess = processGoogleResult,
                                        onError = { errorMsg ->
                                            isGoogleLoading = false
                                            Toast.makeText(this@MainActivity, errorMsg, Toast.LENGTH_LONG).show()
                                        },
                                        onFallbackLegacy = {
                                            launchLegacyGoogleSignIn(
                                                onSuccess = processGoogleResult,
                                                onError = { errorMsg ->
                                                    isGoogleLoading = false
                                                    Toast.makeText(this@MainActivity, errorMsg, Toast.LENGTH_LONG).show()
                                                }
                                            )
                                        }
                                    )
                                }
                            }
                        )
                    }
                    AppScreen.AUTH_ENTER_EMAIL -> {
                        var isChecking by remember { mutableStateOf(false) }
                        EnterEmailScreen(
                            isLoading = isChecking,
                            onBackClick = { currentScreen = AppScreen.AUTH_WELCOME },
                            onContinueClick = { email ->
                                clearSession(this@MainActivity)
                                currentEmail = email
                                currentUserName = ""
                                currentBirthDate = ""
                                currentAvatarUrl = ""
                                currentUserToken = ""
                                isChecking = true
                                coroutineScope.launch {
                                    val checkRes = AuthApiClient.checkEmailDetails(email)
                                    withContext(Dispatchers.Main) {
                                        isChecking = false
                                        if (checkRes.exists) {
                                            currentScreen = AppScreen.AUTH_ENTER_PASSWORD
                                        } else {
                                            currentScreen = AppScreen.AUTH_COMPLETE_PROFILE
                                        }
                                    }
                                }
                            }
                        )
                    }
                    AppScreen.AUTH_CONFIRM_EMAIL -> {
                        ConfirmEmailScreen(
                            email = currentEmail,
                            onBackClick = { currentScreen = AppScreen.AUTH_ENTER_EMAIL }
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
                                            if (res.needsProfileCompletion == true || currentBirthDate.isBlank()) {
                                                currentScreen = AppScreen.AUTH_COMPLETE_PROFILE
                                            } else {
                                                startNewChatSession()
                                                currentScreen = AppScreen.HOME
                                            }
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
                                        val res = AuthApiClient.updateProfile(
                                            email = currentEmail,
                                            name = name,
                                            birthDate = birthDate,
                                            avatarUrl = currentAvatarUrl,
                                            userId = currentUserId.takeIf { !it.isNullOrBlank() } ?: currentUserToken.takeIf { it.length > 10 }
                                        )
                                        withContext(Dispatchers.Main) {
                                            if (res.success && res.user != null && !res.user.birth_date.isNullOrBlank()) {
                                                currentUserName = res.user.name ?: name
                                                currentBirthDate = res.user.birth_date
                                                currentAvatarUrl = res.user.avatar_url ?: currentAvatarUrl
                                                if (!res.token.isNullOrBlank()) {
                                                    currentUserToken = res.token
                                                }
                                                // Somente após confirmação de salvamento no Supabase
                                                saveSession(this@MainActivity, currentEmail, currentUserName, currentBirthDate, currentAvatarUrl)
                                                startNewChatSession()
                                                currentScreen = AppScreen.HOME
                                            } else {
                                                Toast.makeText(this@MainActivity, res.message ?: "Erro ao salvar perfil no Supabase. Tente novamente.", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    } catch (e: Exception) {
                                        withContext(Dispatchers.Main) {
                                            Toast.makeText(this@MainActivity, "Erro de conexão ao salvar perfil. Tente novamente.", Toast.LENGTH_LONG).show()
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
                                    ChatHistoryManager.saveLocalChats(this@MainActivity, sessions, currentEmail)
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
                            onSendMessage = { message, payload, fileName, fileType, mimeType, fileSize ->
                                val isImageMime = mimeType?.startsWith("image/") == true || fileType == "IMAGE" || (fileName == null && payload is String && (payload.length > 100 || payload.startsWith("data:image")))
                                val imageBase64Str = if (isImageMime && payload is String) payload else null
                                val docBase64Str = if (!isImageMime && payload is String) payload else null
                                val imageBase64ListParam = if (payload is List<*>) payload.filterIsInstance<String>() else null

                                ChatApiClient.sendChatMessage(
                                    userMessage = message,
                                    imageBase64 = imageBase64Str,
                                    imageBase64List = imageBase64ListParam,
                                    chatId = activeChatId,
                                    userEmail = currentEmail,
                                    userToken = currentUserToken,
                                    language = currentLanguage,
                                    fileName = fileName,
                                    fileType = fileType,
                                    mimeType = mimeType,
                                    fileSize = fileSize,
                                    fileBase64 = docBase64Str
                                )
                            }
                        )
                    }
                    AppScreen.PROFILE -> {
                        androidx.compose.runtime.LaunchedEffect(currentEmail) {
                            if (currentEmail.isNotEmpty()) {
                                try {
                                    val profileRes = AuthApiClient.getProfile(currentEmail)
                                    if (profileRes.success && profileRes.user != null) {
                                        currentUserName = profileRes.user.name.takeIf { !it.isNullOrBlank() } ?: currentUserName
                                        currentBirthDate = profileRes.user.birth_date.takeIf { !it.isNullOrBlank() } ?: currentBirthDate
                                        currentAvatarUrl = profileRes.user.avatar_url.takeIf { !it.isNullOrBlank() } ?: currentAvatarUrl
                                        saveSession(this@MainActivity, currentEmail, currentUserName, currentBirthDate, currentAvatarUrl)
                                    }
                                } catch (_: Exception) {}
                            }
                        }
                        val subStatus = userSubscription?.status
                        val isSubscribed = subStatus == "active" || subStatus == "scheduled_cancellation"
                        ProfileScreen(
                            isDarkTheme = isDarkTheme,
                            userName = currentUserName,
                            userEmail = if (currentEmail.isNotEmpty()) currentEmail else "klebson@email.com",
                            avatarUrl = currentAvatarUrl.ifEmpty { null },
                            currentLanguage = currentLanguage,
                            subscriptionStatus = subStatus,
                            onBackClick = { currentScreen = AppScreen.HOME },
                            onEditClick = {
                                coroutineScope.launch {
                                    try {
                                        val profileRes = AuthApiClient.getProfile(currentEmail)
                                        if (profileRes.success && profileRes.user != null) {
                                            currentUserName = profileRes.user.name ?: currentUserName
                                            currentBirthDate = profileRes.user.birth_date ?: currentBirthDate
                                            currentAvatarUrl = profileRes.user.avatar_url ?: currentAvatarUrl
                                            saveSession(this@MainActivity, currentEmail, currentUserName, currentBirthDate, currentAvatarUrl)
                                        }
                                    } catch (_: Exception) {}
                                    currentScreen = AppScreen.EDIT_PROFILE
                                }
                            },
                            onPremiumClick = {
                                if (isSubscribed) {
                                    currentScreen = AppScreen.MY_SUBSCRIPTION
                                } else {
                                    currentScreen = AppScreen.PREMIUM
                                }
                            },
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
                                userSubscription = null
                                chatHistory.clear()
                                val newId = java.util.UUID.randomUUID().toString()
                                chatHistory.add(ChatItem(newId, "Nova conversa"))
                                activeChatId = newId
                                chatMessagesMap.clear()
                                currentScreen = AppScreen.AUTH_WELCOME
                                Toast.makeText(this@MainActivity, "Você saiu da sua conta com sucesso.", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                    AppScreen.EDIT_PROFILE -> {
                        androidx.compose.runtime.LaunchedEffect(currentEmail) {
                            if (currentEmail.isNotEmpty()) {
                                try {
                                    val profileRes = AuthApiClient.getProfile(currentEmail)
                                    if (profileRes.success && profileRes.user != null) {
                                        currentUserName = profileRes.user.name.takeIf { !it.isNullOrBlank() } ?: currentUserName
                                        currentBirthDate = profileRes.user.birth_date.takeIf { !it.isNullOrBlank() } ?: currentBirthDate
                                        currentAvatarUrl = profileRes.user.avatar_url.takeIf { !it.isNullOrBlank() } ?: currentAvatarUrl
                                        saveSession(this@MainActivity, currentEmail, currentUserName, currentBirthDate, currentAvatarUrl)
                                    }
                                } catch (_: Exception) {}
                            }
                        }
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
                                        saveSession(this@MainActivity, currentEmail, currentUserName, currentBirthDate, currentAvatarUrl)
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
                            onSubscribeClick = { planName ->
                                coroutineScope.launch {
                                    try {
                                        userSubscription = ChatApiClient.createSubscription(
                                            email = if (currentEmail.isNotEmpty()) currentEmail else "klebson@email.com",
                                            planName = planName
                                        )
                                        currentScreen = AppScreen.PROFILE
                                    } catch (_: Exception) {}
                                }
                            },
                            onLearnMoreClick = { currentScreen = AppScreen.PROFILE }
                        )
                    }
                    AppScreen.MY_SUBSCRIPTION -> {
                        MySubscriptionScreen(
                            isDarkTheme = isDarkTheme,
                            subscription = userSubscription,
                            onBackClick = { currentScreen = AppScreen.PROFILE },
                            onChangePlanClick = { currentScreen = AppScreen.CHANGE_PLAN },
                            onCancelClick = {
                                coroutineScope.launch {
                                    try {
                                        userSubscription = ChatApiClient.cancelSubscription(
                                            if (currentEmail.isNotEmpty()) currentEmail else "klebson@email.com"
                                        )
                                    } catch (_: Exception) {}
                                }
                            },
                            onReactivateClick = {
                                coroutineScope.launch {
                                    try {
                                        userSubscription = ChatApiClient.reactivateSubscription(
                                            if (currentEmail.isNotEmpty()) currentEmail else "klebson@email.com"
                                        )
                                    } catch (_: Exception) {}
                                }
                            },
                            onHistoryClick = { currentScreen = AppScreen.TRANSACTION_HISTORY }
                        )
                    }
                    AppScreen.TRANSACTION_HISTORY -> {
                        TransactionHistoryScreen(
                            isDarkTheme = isDarkTheme,
                            onBackClick = { currentScreen = AppScreen.MY_SUBSCRIPTION }
                        )
                    }
                    AppScreen.CHANGE_PLAN -> {
                        ChangePlanScreen(
                            isDarkTheme = isDarkTheme,
                            currentPlanName = userSubscription?.planName ?: "Otho Essencial",
                            onBackClick = { currentScreen = AppScreen.MY_SUBSCRIPTION },
                            onConfirmChange = { newPlan ->
                                coroutineScope.launch {
                                    try {
                                        userSubscription = ChatApiClient.changePlan(
                                            if (currentEmail.isNotEmpty()) currentEmail else "klebson@email.com",
                                            planName = newPlan
                                        )
                                        currentScreen = AppScreen.MY_SUBSCRIPTION
                                    } catch (_: Exception) {}
                                }
                            }
                        )
                    }
                    AppScreen.CANCEL_SUBSCRIPTION -> {
                        CancelSubscriptionScreen(
                            isDarkTheme = isDarkTheme,
                            planName = userSubscription?.planName ?: "Otho Essencial",
                            endDate = userSubscription?.nextBillingDate?.take(10) ?: "08/01/2027",
                            onBackClick = { currentScreen = AppScreen.MY_SUBSCRIPTION },
                            onConfirmCancel = {
                                coroutineScope.launch {
                                    try {
                                        userSubscription = ChatApiClient.cancelSubscription(
                                            if (currentEmail.isNotEmpty()) currentEmail else "klebson@email.com"
                                        )
                                        currentScreen = AppScreen.MY_SUBSCRIPTION
                                    } catch (_: Exception) {}
                                }
                            }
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
                                val canonicalDeletedUrl = com.app.otho.data.normalizeUrl(fileUrl)
                                for ((chatId, msgs) in chatMessagesMap.entries.toList()) {
                                    val updated = msgs.map { m ->
                                        val matchFileUrl = m.fileUrl?.let { com.app.otho.data.normalizeUrl(it) } == canonicalDeletedUrl
                                        val matchImgUrl = (m.imageUrl ?: m.imageBase64)?.let { com.app.otho.data.normalizeUrl(it) } == canonicalDeletedUrl
                                        if (matchFileUrl) {
                                            m.copy(fileUrl = null, fileName = null, fileType = null, fileSize = null)
                                        } else if (matchImgUrl && m.isUser) {
                                            m.copy(imageUrl = null, imageBase64 = null)
                                        } else {
                                            m
                                        }
                                    }
                                    chatMessagesMap[chatId] = updated
                                }
                                activeChatMessages = chatMessagesMap[activeChatId] ?: emptyList()
                                try {
                                    val currentSessions = chatHistory.map { ch ->
                                        com.app.otho.data.ChatSessionItem(
                                            id = ch.id,
                                            title = ch.title,
                                            isPinned = ch.isPinned,
                                            messages = (chatMessagesMap[ch.id] ?: emptyList()).map { m ->
                                                com.app.otho.data.ChatMessageItem(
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
                                    com.app.otho.data.ChatHistoryManager.saveLocalChats(this@MainActivity, currentSessions, currentEmail)
                                } catch (_: Exception) {}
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
                                val canonicalDeletedUrl = com.app.otho.data.normalizeUrl(fileUrl)
                                for ((chatId, msgs) in chatMessagesMap.entries.toList()) {
                                    val updated = msgs.map { m ->
                                        val matchFileUrl = m.fileUrl?.let { com.app.otho.data.normalizeUrl(it) } == canonicalDeletedUrl
                                        val matchImgUrl = (m.imageUrl ?: m.imageBase64)?.let { com.app.otho.data.normalizeUrl(it) } == canonicalDeletedUrl
                                        if (matchFileUrl) {
                                            m.copy(fileUrl = null, fileName = null, fileType = null, fileSize = null)
                                        } else if (matchImgUrl && m.isUser) {
                                            m.copy(imageUrl = null, imageBase64 = null)
                                        } else {
                                            m
                                        }
                                    }
                                    chatMessagesMap[chatId] = updated
                                }
                                activeChatMessages = chatMessagesMap[activeChatId] ?: emptyList()
                                try {
                                    val currentSessions = chatHistory.map { ch ->
                                        com.app.otho.data.ChatSessionItem(
                                            id = ch.id,
                                            title = ch.title,
                                            isPinned = ch.isPinned,
                                            messages = (chatMessagesMap[ch.id] ?: emptyList()).map { m ->
                                                com.app.otho.data.ChatMessageItem(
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
                                    com.app.otho.data.ChatHistoryManager.saveLocalChats(this@MainActivity, currentSessions, currentEmail)
                                } catch (_: Exception) {}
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

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLinkData = intent.data
    }

    private fun launchLegacyGoogleSignIn(
        onSuccess: (email: String, name: String, idToken: String) -> Unit,
        onError: (message: String) -> Unit
    ) {
        onGoogleSignInSuccessCallback = onSuccess
        onGoogleSignInErrorCallback = onError
        try {
            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(WEB_CLIENT_ID)
                .requestEmail()
                .build()
            val client = GoogleSignIn.getClient(this, gso)
            client.signOut().addOnCompleteListener {
                val signInIntent = client.signInIntent
                googleSignInLauncher?.launch(signInIntent)
            }
        } catch (e: Exception) {
            onError("Google Sign-In indisponível: ${e.localizedMessage}")
        }
    }
}

private const val WEB_CLIENT_ID = "135815534628-mskepjac961u0vti2lj6o7606efemdp4.apps.googleusercontent.com"

private fun extractEmailAndNameFromIdToken(idToken: String): Pair<String?, String?> {
    return try {
        val parts = idToken.split(".")
        if (parts.size >= 2) {
            val payloadBytes = android.util.Base64.decode(
                parts[1],
                android.util.Base64.URL_SAFE or android.util.Base64.NO_PADDING or android.util.Base64.NO_WRAP
            )
            val payloadJson = String(payloadBytes, Charsets.UTF_8)
            val jsonObject = org.json.JSONObject(payloadJson)
            val email = if (jsonObject.has("email") && !jsonObject.isNull("email")) jsonObject.getString("email") else null
            val name = if (jsonObject.has("name") && !jsonObject.isNull("name")) jsonObject.getString("name") else null
            Pair(email, name)
        } else {
            Pair(null, null)
        }
    } catch (e: Exception) {
        android.util.Log.e("GoogleSignIn", "Error parsing ID token JWT: ${e.localizedMessage}")
        Pair(null, null)
    }
}

private suspend fun handleGoogleSignIn(
    context: android.content.Context,
    onSuccess: (email: String, name: String, idToken: String) -> Unit,
    onError: (message: String) -> Unit,
    onFallbackLegacy: (() -> Unit)? = null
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
        try {
            credentialManager.clearCredentialState(androidx.credentials.ClearCredentialStateRequest())
        } catch (_: Exception) {}

        val result = credentialManager.getCredential(context, request)
        val credential = result.credential

        if (credential is CustomCredential) {
            var email = ""
            var rawName = ""
            var idToken = ""

            try {
                if (credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                    email = googleIdTokenCredential.id
                    rawName = googleIdTokenCredential.displayName ?: ""
                    idToken = googleIdTokenCredential.idToken
                }
            } catch (_: Exception) {}

            if (idToken.isBlank()) {
                idToken = credential.data.getString("com.google.android.libraries.identity.googleid.BUNDLE_KEY_ID_TOKEN")
                    ?: credential.data.getString("idToken") ?: ""
            }
            if (email.isBlank() || !email.contains("@")) {
                val bundleId = credential.data.getString("com.google.android.libraries.identity.googleid.BUNDLE_KEY_ID")
                    ?: credential.data.getString("id") ?: ""
                if (bundleId.contains("@")) {
                    email = bundleId
                }
            }
            if (rawName.isBlank()) {
                rawName = credential.data.getString("com.google.android.libraries.identity.googleid.BUNDLE_KEY_DISPLAY_NAME")
                    ?: credential.data.getString("displayName") ?: ""
            }

            if (!email.contains("@") && idToken.isNotBlank()) {
                val (extractedEmail, extractedName) = extractEmailAndNameFromIdToken(idToken)
                if (!extractedEmail.isNullOrBlank()) {
                    email = extractedEmail
                }
                if (rawName.isBlank() && !extractedName.isNullOrBlank()) {
                    rawName = extractedName
                }
            }

            val displayName = if (rawName.isNotBlank() && rawName != "Usuário Google") rawName else ""

            if (email.contains("@")) {
                withContext(Dispatchers.Main) {
                    onSuccess(email, displayName, idToken)
                }
                return
            }
        }

        if (onFallbackLegacy != null) {
            withContext(Dispatchers.Main) {
                onFallbackLegacy()
            }
        } else {
            withContext(Dispatchers.Main) {
                onError("Credencial do Google não reconhecida.")
            }
        }
    } catch (e: Exception) {
        val className = e.javaClass.simpleName
        val msg = e.localizedMessage ?: e.message ?: ""
        val isCancelled = className.contains("Cancel", ignoreCase = true) || msg.contains("cancel", ignoreCase = true)

        if (isCancelled) {
            return
        }

        if (onFallbackLegacy != null) {
            withContext(Dispatchers.Main) {
                onFallbackLegacy()
            }
        } else {
            withContext(Dispatchers.Main) {
                onError("Google Sign-In: $msg")
            }
        }
    }
}

private fun formatIsoToDisplay(isoDate: String?): String {
    if (isoDate.isNullOrBlank() || isoDate.equals("null", ignoreCase = true)) return ""
    return try {
        val cleanDate = if (isoDate.contains("T")) isoDate.substringBefore("T") else isoDate
        val parts = cleanDate.split("-")
        if (parts.size == 3 && parts[0].length == 4) {
            val year = parts[0]
            val month = parts[1].padStart(2, '0')
            val day = parts[2].padStart(2, '0')
            "$day/$month/$year"
        } else {
            isoDate
        }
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

private fun cleanAuthMessage(msg: String?, defaultMsg: String): String {
    if (msg.isNullOrBlank()) return defaultMsg
    return if (msg.contains("JSON", ignoreCase = true) || msg.contains("input", ignoreCase = true) || msg.contains("EOF", ignoreCase = true) || msg.contains("End of input", ignoreCase = true)) {
        "Erro de comunicação com o servidor. Tente novamente."
    } else {
        msg
    }
}
