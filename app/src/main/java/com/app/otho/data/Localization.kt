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
        "en" -> "Unlock features"
        "es" -> "Desbloquea las funciones"
        else -> "Desbloqueie os recursos"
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
    val problemTypeLabel: String get() = when (langCode) {
        "en" -> "Problem type"
        "es" -> "Tipo de problema"
        else -> "Tipo de problema"
    }
    val selectCategory: String get() = when (langCode) {
        "en" -> "Select a category"
        "es" -> "Seleccione una categoría"
        else -> "Selecione uma categoria"
    }
    val problemTypeBug: String get() = when (langCode) {
        "en" -> "Bug / App Error"
        "es" -> "Error / Bug en la App"
        else -> "Bug / Erro no App"
    }
    val problemTypeChat: String get() = when (langCode) {
        "en" -> "Chat / AI Failure"
        "es" -> "Falla en el Chat / IA"
        else -> "Falha no Chat / IA"
    }
    val problemTypeAccount: String get() = when (langCode) {
        "en" -> "Account Issue"
        "es" -> "Problema de Cuenta"
        else -> "Problema de Conta"
    }
    val problemTypeOther: String get() = when (langCode) {
        "en" -> "Other"
        "es" -> "Otro"
        else -> "Outro"
    }
    val describeProblem: String get() = when (langCode) {
        "en" -> "Describe the problem"
        "es" -> "Describir el problema"
        else -> "Descrever o problema"
    }
    val explainWhatHappened: String get() = when (langCode) {
        "en" -> "Explain what happened"
        "es" -> "Explica qué pasó"
        else -> "Explique o que aconteceu"
    }
    val attachImageOptional: String get() = when (langCode) {
        "en" -> "Attach image (optional)"
        "es" -> "Adjuntar imagen (opcional)"
        else -> "Anexar imagem (opcional)"
    }
    val imageAttached: String get() = when (langCode) {
        "en" -> "Attached screenshot"
        "es" -> "Captura de pantalla adjunta"
        else -> "Captura de tela anexada"
    }
    val tapToChange: String get() = when (langCode) {
        "en" -> "Tap to change"
        "es" -> "Toca para cambiar"
        else -> "Toque para alterar"
    }
    val addScreenshot: String get() = when (langCode) {
        "en" -> "Add screenshot"
        "es" -> "Agregar captura de pantalla"
        else -> "Adicionar captura de tela"
    }
    val imageFormats: String get() = when (langCode) {
        "en" -> "PNG, JPG or JPEG"
        "es" -> "PNG, JPG o JPEG"
        else -> "PNG, JPG ou JPEG"
    }
    val problemSuccess: String get() = when (langCode) {
        "en" -> "Problem reported successfully. Thank you!"
        "es" -> "¡Problema reportado con éxito. ¡Gracias!"
        else -> "Problema relatado com sucesso. Obrigado!"
    }
    val problemEmpty: String get() = when (langCode) {
        "en" -> "Please describe the problem before submitting."
        "es" -> "Por favor, describe el problema antes de enviar."
        else -> "Por favor, descreva o problema antes de enviar."
    }
    val subscribeToOtho: String get() = when (langCode) {
        "en" -> "Subscribe to Otho"
        "es" -> "Suscríbete a Otho"
        else -> "Assine o Otho"
    }
    val chooseIdealPlan: String get() = when (langCode) {
        "en" -> "Choose the ideal plan."
        "es" -> "Elige el plan ideal."
        else -> "Escolha o plano ideal."
    }
    val othoEssential: String get() = when (langCode) {
        "en" -> "Otho Essential"
        "es" -> "Otho Esencial"
        else -> "Otho Essencial"
    }
    val subscribeEssential: String get() = when (langCode) {
        "en" -> "Subscribe to Otho Essential"
        "es" -> "Suscríbete a Otho Esencial"
        else -> "Assinar o Otho Essencial"
    }
    val featureChat: String get() = when (langCode) {
        "en" -> "Chat"
        "es" -> "Chat"
        else -> "Bate-papo"
    }
    val featureImageCreation: String get() = when (langCode) {
        "en" -> "Image creation"
        "es" -> "Creación de imágenes"
        else -> "Criação de imagens"
    }
    val feature250Mb: String get() = when (langCode) {
        "en" -> "250 MB of storage"
        "es" -> "250 MB de almacenamiento"
        else -> "250 MB de armazenamento"
    }
    val subscribeProPlan: String get() = when (langCode) {
        "en" -> "Subscribe to Otho Pro"
        "es" -> "Suscríbete a Otho Pro"
        else -> "Assinar o Otho Pro"
    }
    val featureAllEssential: String get() = when (langCode) {
        "en" -> "Everything in Otho Essential"
        "es" -> "Todo de Otho Esencial"
        else -> "Tudo do Otho Essencial"
    }
    val feature500Mb: String get() = when (langCode) {
        "en" -> "500 MB of storage"
        "es" -> "500 MB de almacenamiento"
        else -> "500 MB de armazenamento"
    }
    val featureHigherLimits: String get() = when (langCode) {
        "en" -> "Higher limits"
        "es" -> "Límites más altos"
        else -> "Limites maiores"
    }
    val securePayment: String get() = when (langCode) {
        "en" -> "Secure payment"
        "es" -> "Pago seguro"
        else -> "Pagamento seguro"
    }
    val cancelAnytime: String get() = when (langCode) {
        "en" -> "Cancel anytime"
        "es" -> "Cancela cuando quieras"
        else -> "Cancele quando quiser"
    }
    val mySubscription: String get() = when (langCode) {
        "en" -> "My subscription"
        "es" -> "Mi suscripción"
        else -> "Minha assinatura"
    }
    val manageYourPlan: String get() = when (langCode) {
        "en" -> "Manage your plan"
        "es" -> "Gestiona tu plan"
        else -> "Gerencie seu plano"
    }
    val activeStatus: String get() = when (langCode) {
        "en" -> "Active"
        "es" -> "Activo"
        else -> "Ativo"
    }
    val scheduledCancellationStatus: String get() = when (langCode) {
        "en" -> "Scheduled cancellation"
        "es" -> "Cancelación programada"
        else -> "Cancelamento agendado"
    }
    val periodicity: String get() = when (langCode) {
        "en" -> "Periodicity"
        "es" -> "Periodicidad"
        else -> "Periodicidade"
    }
    val monthly: String get() = when (langCode) {
        "en" -> "Monthly"
        "es" -> "Mensual"
        else -> "Mensal"
    }
    val nextBilling: String get() = when (langCode) {
        "en" -> "Next billing"
        "es" -> "Próxima facturación"
        else -> "Próxima cobrança"
    }
    val planUsage: String get() = when (langCode) {
        "en" -> "Plan usage"
        "es" -> "Uso del plan"
        else -> "Uso do plano"
    }
    val currentUsage: String get() = when (langCode) {
        "en" -> "Current usage"
        "es" -> "Uso actual"
        else -> "Utilização atual"
    }
    val planUsedInCycle: String get() = when (langCode) {
        "en" -> "of the plan used in this cycle."
        "es" -> "del plan utilizado en este ciclo."
        else -> "do plano utilizado neste ciclo."
    }
    val includedFeatures: String get() = when (langCode) {
        "en" -> "Included features"
        "es" -> "Recursos incluidos"
        else -> "Recursos incluídos"
    }
    val changePlan: String get() = when (langCode) {
        "en" -> "Change plan"
        "es" -> "Cambiar plan"
        else -> "Alterar plano"
    }
    val cancelSubscription: String get() = when (langCode) {
        "en" -> "Cancel subscription"
        "es" -> "Cancelar suscripción"
        else -> "Cancelar assinatura"
    }
    val reactivateSubscription: String get() = when (langCode) {
        "en" -> "Reactivate subscription"
        "es" -> "Reactivar suscripción"
        else -> "Reativar assinatura"
    }
    val keepSubscription: String get() = when (langCode) {
        "en" -> "Keep subscription"
        "es" -> "Mantener suscripción"
        else -> "Manter assinatura"
    }
    val confirmCancellation: String get() = when (langCode) {
        "en" -> "Confirm cancellation"
        "es" -> "Confirmar cancelación"
        else -> "Confirmar cancelamento"
    }
    val cancelWarning: String get() = when (langCode) {
        "en" -> "Your subscription will not be renewed. You will continue to have access until"
        "es" -> "Tu suscripción no se renovará. Seguirás teniendo acceso hasta"
        else -> "Sua assinatura não será renovada. Você continuará tendo acesso até"
    }
}

val LocalAppStrings = compositionLocalOf { AppStrings("pt") }
