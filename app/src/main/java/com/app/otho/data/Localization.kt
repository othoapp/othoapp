package com.app.otho.data

import android.content.Context
import androidx.compose.runtime.compositionLocalOf

object LocalizationManager {
    private const val PREFS_NAME = "otho_session"
    private const val KEY_LANG = "app_language"

    fun getSavedLanguage(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LANG, "pt") ?: "pt"
    }

    fun saveLanguage(context: Context, langCode: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LANG, langCode).commit()
    }
}

class AppStrings(val langCode: String) {
    val newChat: String get() = when (langCode) {
        "en" -> "New chat"
        "es" -> "Nuevo chat"
        else -> "Nova conversa"
    }
    val library: String get() = when (langCode) {
        "en" -> "Library"
        "es" -> "Biblioteca"
        else -> "Biblioteca"
    }
    val storage: String get() = when (langCode) {
        "en" -> "Storage"
        "es" -> "Almacenamiento"
        else -> "Armazenamento"
    }
    val recents: String get() = when (langCode) {
        "en" -> "Recents"
        "es" -> "Recientes"
        else -> "Recentes"
    }
    val settings: String get() = when (langCode) {
        "en" -> "Settings"
        "es" -> "Configuración"
        else -> "Configurações"
    }
    val profile: String get() = when (langCode) {
        "en" -> "Profile"
        "es" -> "Perfil"
        else -> "Perfil"
    }
    val appearance: String get() = when (langCode) {
        "en" -> "Appearance"
        "es" -> "Apariencia"
        else -> "Aparência"
    }
    val language: String get() = when (langCode) {
        "en" -> "Language"
        "es" -> "Idioma"
        else -> "Idioma"
    }
    val logout: String get() = when (langCode) {
        "en" -> "Log out"
        "es" -> "Cerrar sesión"
        else -> "Sair da conta"
    }
    val dark: String get() = when (langCode) {
        "en" -> "Dark"
        "es" -> "Oscuro"
        else -> "Escuro"
    }
    val light: String get() = when (langCode) {
        "en" -> "Light"
        "es" -> "Claro"
        else -> "Claro"
    }
    val searchFiles: String get() = when (langCode) {
        "en" -> "Search files..."
        "es" -> "Buscar archivos..."
        else -> "Pesquisar arquivos..."
    }
    val noFilesLibrary: String get() = when (langCode) {
        "en" -> "No files in library"
        "es" -> "No hay archivos en la biblioteca"
        else -> "Nenhum arquivo na biblioteca"
    }
    val noFilesStorage: String get() = when (langCode) {
        "en" -> "No files in storage"
        "es" -> "No hay archivos en el almacenamiento"
        else -> "Nenhum arquivo no armazenamento"
    }
    val occupiedSpace: String get() = when (langCode) {
        "en" -> "Space used"
        "es" -> "Espacio ocupado"
        else -> "Espaço ocupado"
    }
    val usedOf250: String get() = when (langCode) {
        "en" -> "of 250 MB used"
        "es" -> "de 250 MB utilizados"
        else -> "de 250 MB utilizados"
    }
    val delete: String get() = when (langCode) {
        "en" -> "Delete"
        "es" -> "Eliminar"
        else -> "Excluir"
    }
    val cancel: String get() = when (langCode) {
        "en" -> "Cancel"
        "es" -> "Cancelar"
        else -> "Cancelar"
    }
    val theme: String get() = when (langCode) {
        "en" -> "Theme"
        "es" -> "Tema"
        else -> "Tema"
    }
    val notifications: String get() = when (langCode) {
        "en" -> "Notifications"
        "es" -> "Notificaciones"
        else -> "Notificações"
    }
    val feedback: String get() = when (langCode) {
        "en" -> "Feedback"
        "es" -> "Comentarios"
        else -> "Enviar feedback"
    }
    val dataControl: String get() = when (langCode) {
        "en" -> "Data controls"
        "es" -> "Controles de datos"
        else -> "Controle de dados"
    }
    val chats: String get() = when (langCode) {
        "en" -> "Chats"
        "es" -> "Chats"
        else -> "Chats"
    }
    val all: String get() = when (langCode) {
        "en" -> "All"
        "es" -> "Todos"
        else -> "Todos"
    }
    val images: String get() = when (langCode) {
        "en" -> "Images"
        "es" -> "Imágenes"
        else -> "Imagens"
    }
    val documents: String get() = when (langCode) {
        "en" -> "Documents"
        "es" -> "Documentos"
        else -> "Documentos"
    }
    val helpCenter: String get() = when (langCode) {
        "en" -> "Report a problem"
        "es" -> "Reportar un problema"
        else -> "Relatar um problema"
    }
    val back: String get() = when (langCode) {
        "en" -> "Back"
        "es" -> "Volver"
        else -> "Voltar"
    }
    val confirmLogoutTitle: String get() = when (langCode) {
        "en" -> "Log out"
        "es" -> "Cerrar sesión"
        else -> "Sair da conta"
    }
    val confirmLogoutMessage: String get() = when (langCode) {
        "en" -> "Are you sure you want to log out of your account?"
        "es" -> "¿Estás seguro de que deseas cerrar sesión en tu cuenta?"
        else -> "Tem certeza que deseja sair da sua conta?"
    }
    val seeAll: String get() = when (langCode) {
        "en" -> "See all"
        "es" -> "Ver todos"
        else -> "Ver todos"
    }
    val pushNotifications: String get() = when (langCode) {
        "en" -> "Push notifications"
        "es" -> "Notificaciones push"
        else -> "Notificações push"
    }
    val emailNotifications: String get() = when (langCode) {
        "en" -> "Email notifications"
        "es" -> "Notificaciones por correo"
        else -> "Notificações por e-mail"
    }
    val clearChatHistory: String get() = when (langCode) {
        "en" -> "Clear chat history"
        "es" -> "Borrar historial de chat"
        else -> "Limpar histórico de chats"
    }
    val deleteAccount: String get() = when (langCode) {
        "en" -> "Delete account"
        "es" -> "Eliminar cuenta"
        else -> "Excluir conta"
    }
    val submit: String get() = when (langCode) {
        "en" -> "Submit"
        "es" -> "Enviar"
        else -> "Enviar"
    }
    val othoPro: String get() = when (langCode) {
        "en" -> "Otho Pro Plan"
        "es" -> "Plan Otho Pro"
        else -> "Plano Otho Pro"
    }
    val feedbackHint: String get() = when (langCode) {
        "en" -> "Tell us what you think or report an issue..."
        "es" -> "Cuéntanos qué piensas o reporta un problema..."
        else -> "Conte-nos o que você acha ou relate um problema..."
    }
    val feedbackSuccess: String get() = when (langCode) {
        "en" -> "Feedback sent successfully!"
        "es" -> "¡Comentarios enviados con éxito!"
        else -> "Feedback enviado com sucesso!"
    }
    val feedbackEmpty: String get() = when (langCode) {
        "en" -> "Please write your feedback before submitting."
        "es" -> "Por favor escribe tus comentarios antes de enviar."
        else -> "Escreva seu feedback antes de enviar."
    }
    val pushSubtitle: String get() = when (langCode) {
        "en" -> "Receive notifications when responses are completed."
        "es" -> "Recibe notificaciones cuando las respuestas estén listas."
        else -> "Receba notificações quando as respostas forem concluídas."
    }
    val emailSubtitle: String get() = when (langCode) {
        "en" -> "Receive alerts about new features and promotions."
        "es" -> "Recibe alertas sobre nuevas funciones y promociones."
        else -> "Receber alertas sobre novos recursos e promoções."
    }
    val storageSubtitle: String get() = when (langCode) {
        "en" -> "See how much space your data is occupying"
        "es" -> "Mira cuánto espacio ocupan tus datos"
        else -> "Veja quanto espaço seus dados estão ocupando"
    }
    val storageDesc: String get() = when (langCode) {
        "en" -> "See how much space your data is occupying"
        "es" -> "Mira cuánto espacio ocupan tus datos"
        else -> "Veja quanto espaço seus dados estão ocupando"
    }
    val clearHistoryConfirm: String get() = when (langCode) {
        "en" -> "Are you sure you want to clear your chat history? This action cannot be undone."
        "es" -> "¿Estás seguro de que deseas borrar tu historial de chat? Esta acción no se puede deshacer."
        else -> "Tem certeza que deseja limpar seu histórico de chats? Esta ação não poderá ser desfeita."
    }
    val deleteAccountConfirm: String get() = when (langCode) {
        "en" -> "Are you sure you want to delete your account? All your data and history will be permanently removed."
        "es" -> "¿Estás seguro de que deseas eliminar tu cuenta? Todos tus datos e historial se eliminarán permanentemente."
        else -> "Tem certeza que deseja excluir sua conta? Todos os seus dados e histórico serão permanentemente removidos."
    }
    val proSubtitle: String get() = when (langCode) {
        "en" -> "Access advanced AI features"
        "es" -> "Accede a funciones avanzadas de IA"
        else -> "Acesse recursos avançados de IA"
    }
    val premiumPlan: String get() = when (langCode) {
        "en" -> "Premium Plan"
        "es" -> "Plan Premium"
        else -> "Plano Premium"
    }
    val unlockPremium: String get() = when (langCode) {
        "en" -> "Unlock the\nPremium Plan"
        "es" -> "Desbloquea el\nPlan Premium"
        else -> "Desbloqueie o\nPlano Premium"
    }
    val betterExperience: String get() = when (langCode) {
        "en" -> "Get an even better experience with our AI."
        "es" -> "Obtén una experiencia aún mejor con nuestra IA."
        else -> "Tenha uma experiência ainda melhor\ncom a nossa IA."
    }
    val featureFast: String get() = when (langCode) {
        "en" -> "Even faster responses"
        "es" -> "Respuestas aún más rápidas"
        else -> "Respostas ainda mais rápidas"
    }
    val featureMessages: String get() = when (langCode) {
        "en" -> "More messages"
        "es" -> "Más mensajes"
        else -> "Mais mensagens"
    }
    val featureEarly: String get() = when (langCode) {
        "en" -> "Early access to new features"
        "es" -> "Acceso anticipado a nuevas funciones"
        else -> "Acesso antecipado a novos produtos"
    }
    val subscribeNow: String get() = when (langCode) {
        "en" -> "Subscribe now"
        "es" -> "Suscribirse ahora"
        else -> "Assinar agora"
    }
    val askOtho: String get() = when (langCode) {
        "en" -> "Ask Otho"
        "es" -> "Pregunta a Otho"
        else -> "Pergunte ao Otho"
    }
    val howCanIHelp: String get() = when (langCode) {
        "en" -> "How can I help you today?"
        "es" -> "¿Cómo puedo ayudarte hoy?"
        else -> "Como posso ajudar você hoje?"
    }
    val thinking: String get() = when (langCode) {
        "en" -> "Otho is thinking..."
        "es" -> "Otho está pensando..."
        else -> "Otho está pensando..."
    }
    val editProfile: String get() = when (langCode) {
        "en" -> "Edit profile"
        "es" -> "Editar perfil"
        else -> "Editar perfil"
    }
    val name: String get() = when (langCode) {
        "en" -> "Name"
        "es" -> "Nombre"
        else -> "Nome"
    }
    val email: String get() = when (langCode) {
        "en" -> "Email"
        "es" -> "Correo"
        else -> "E-mail"
    }
    val birthDate: String get() = when (langCode) {
        "en" -> "Date of birth"
        "es" -> "Fecha de nacimiento"
        else -> "Data de nascimento"
    }
    val saveChanges: String get() = when (langCode) {
        "en" -> "Save changes"
        "es" -> "Guardar cambios"
        else -> "Salvar alterações"
    }
}

val LocalAppStrings = compositionLocalOf { AppStrings("pt") }
