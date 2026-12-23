package com.cysarnujon.chat

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.HistoryToggleOff
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.cysarnujon.chat.data.AGENTS
import com.cysarnujon.chat.data.AgentType
import com.cysarnujon.chat.data.NoteAgents
import com.cysarnujon.chat.data.Attachment
import com.cysarnujon.chat.data.ChatMessage
import com.cysarnujon.chat.data.Conversation
import com.cysarnujon.chat.data.FONTS
import com.cysarnujon.chat.data.FolderRef
import com.cysarnujon.chat.data.Folders
import com.cysarnujon.chat.data.GEMINI_DECISION_MODELS
import com.cysarnujon.chat.data.GEMINI_EMBEDDING_MODELS
import com.cysarnujon.chat.data.GEMINI_LIVE_MODELS
import com.cysarnujon.chat.data.GEMINI_TRANSCRIBE_MODELS
import com.cysarnujon.chat.data.GEMINI_TTS_MODELS
import com.cysarnujon.chat.data.PROVIDERS
import com.cysarnujon.chat.data.Provider
import com.cysarnujon.chat.data.Store
import com.cysarnujon.chat.data.ConversationNotes
import com.cysarnujon.chat.data.TextHighlight
import com.cysarnujon.chat.data.conversationsFromJson
import com.cysarnujon.chat.data.conversationsToJson
import com.cysarnujon.chat.net.ChatApi
import com.cysarnujon.chat.net.GeminiApi
import com.cysarnujon.chat.net.StreamEvent
import com.cysarnujon.chat.ui.ChatTheme
import com.cysarnujon.chat.update.Updater
import com.cysarnujon.chat.ui.HIGHLIGHT_COLORS
import com.cysarnujon.chat.ui.LinkPreviewCard
import com.cysarnujon.chat.ui.YouTubeEmbed
import com.cysarnujon.chat.ui.extractPreviewLinks
import com.cysarnujon.chat.ui.applyHighlights
import com.cysarnujon.chat.ui.extractYouTubeVideos
import com.cysarnujon.chat.ui.markdownToAnnotated
import com.cysarnujon.chat.ui.rememberFontFamily
import com.cysarnujon.chat.voice.GeminiLiveCall
import com.cysarnujon.chat.voice.PcmPlayer
import com.cysarnujon.chat.voice.VoiceRecognizer
import com.cysarnujon.chat.voice.WavRecorder
import com.cysarnujon.chat.voice.VoiceSpeaker
import kotlinx.coroutines.Job
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.json.JSONObject
import kotlinx.coroutines.flow.first

/** Pedidos vindos de fora (widget / compartilhar de outro app). */
object PendingIntents {
    var newChat by mutableStateOf(false)
    var shareText by mutableStateOf<String?>(null)
    var shareUri by mutableStateOf<String?>(null)
}

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_NEW_CHAT = "com.cysarnujon.chat.NEW_CHAT"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        setContent { ChatApp() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        when {
            intent.action == ACTION_NEW_CHAT -> PendingIntents.newChat = true
            intent.action == Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                @Suppress("DEPRECATION")
                val stream = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                if (!text.isNullOrBlank()) PendingIntents.shareText = text
                if (stream != null) PendingIntents.shareUri = stream.toString()
                if (text.isNullOrBlank() && stream == null) PendingIntents.newChat = true
            }
        }
    }

    /** Há digital/biometria ou PIN/senha do aparelho utilizável? */
    fun canUseBiometric(): Boolean {
        if (android.os.Build.VERSION.SDK_INT < 30) return false
        val manager = getSystemService(android.hardware.biometrics.BiometricManager::class.java)
            ?: return false
        val authenticators =
            android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
        return manager.canAuthenticate(authenticators) ==
            android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS
    }

    /**
     * Pede digital (com PIN/senha do aparelho como alternativa).
     * Sem biometria utilizável, libera direto — nunca trava o usuário fora.
     */
    fun authenticateBiometric(onResult: (Boolean) -> Unit) {
        if (!canUseBiometric()) {
            onResult(true)
            return
        }
        val prompt = android.hardware.biometrics.BiometricPrompt.Builder(this)
            .setTitle("Desbloquear o Chat")
            .setSubtitle("Use sua digital ou o PIN do aparelho")
            .apply {
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    setAllowedAuthenticators(
                        android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                } else {
                    @Suppress("DEPRECATION")
                    setDeviceCredentialAllowed(true)
                }
            }
            .build()
        prompt.authenticate(
            android.os.CancellationSignal(),
            ContextCompat.getMainExecutor(this),
            object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult?
                ) = onResult(true)

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) =
                    onResult(false)
            }
        )
    }
}

private const val CUSTOM_MODEL = "__custom__"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { Store(context) }

    var loaded by remember { mutableStateOf(false) }
    var providerId by remember { mutableStateOf("gemini") }
    var agentId by remember { mutableStateOf("") } // vazio = nenhum agente selecionado
    var fontId by remember { mutableStateOf("bricolage") }
    var themeName by remember { mutableStateOf("preto") }
    var modelByProvider by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var customModelByProvider by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var keyVersion by remember { mutableStateOf(0) } // força reler chaves salvas

    val conversations = remember { mutableStateListOf<Conversation>() }
    var activeConversationId by remember { mutableStateOf<String?>(null) }
    var messagesVersion by remember { mutableStateOf(0) }

    var input by remember { mutableStateOf("") }
    // Citação pendente (trecho selecionado ou mensagem arrastada), mostrada acima da caixa de digitar.
    var pendingQuote by remember { mutableStateOf<Pair<String, String>?>(null) } // autor to trecho
    val pendingAttachments = remember { mutableStateListOf<Attachment>() }
    var attachSheetOpen by remember { mutableStateOf(false) }
    var cameraPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var sending by remember { mutableStateOf(false) }
    var streamingText by remember { mutableStateOf("") }
    var sendJob by remember { mutableStateOf<Job?>(null) }

    var webSearch by remember { mutableStateOf(false) }
    // Salvar conversas como notas .md numa pasta (ex.: Obsidian)
    var saveFolderEnabled by remember { mutableStateOf(false) }
    var saveFolderUri by remember { mutableStateOf("") }
    var saveFolderName by remember { mutableStateOf("") }
    var lastNoteSyncErrorAt by remember { mutableStateOf(0L) }
    // Agentes criados pelo usuário como notas .md na subpasta "Agentes"
    // da pasta escolhida (convivem com os agentes embutidos).
    var noteAgents by remember { mutableStateOf<List<AgentType>>(emptyList()) }
    var liveModel by remember { mutableStateOf("gemini-live-1") }
    var liveCall by remember { mutableStateOf<GeminiLiveCall?>(null) }
    var callUsesLive by remember { mutableStateOf(false) }
    var saveToFolderMsg by remember { mutableStateOf<ChatMessage?>(null) }
    val wavRecorder = remember { WavRecorder() }
    var transcribing by remember { mutableStateOf(false) }

    // ---- v1.8 ----
    var fontScale by remember { mutableStateOf(1f) }
    var memoryText by remember { mutableStateOf("") }
    var quickPrompts by remember { mutableStateOf<List<QuickPrompt>>(emptyList()) }
    var temperature by remember { mutableStateOf(0.7f) }
    var autoFallback by remember { mutableStateOf(true) }
    var biometricLock by remember { mutableStateOf(false) }
    var notifyDone by remember { mutableStateOf(true) }
    var usageJson by remember { mutableStateOf("") }
    var temporaryMode by remember { mutableStateOf(false) }
    var compareEnabled by remember { mutableStateOf(false) }
    var compareProviderId by remember { mutableStateOf("") }
    var compareModel by remember { mutableStateOf("") }
    var appInBackground by remember { mutableStateOf(false) }
    var locked by remember { mutableStateOf(false) }
    var speakingMsgId by remember { mutableStateOf<String?>(null) }
    var editingMsg by remember { mutableStateOf<ChatMessage?>(null) }

    var sidebarTab by remember { mutableStateOf("configuracoes") }
    var settingsOpen by remember { mutableStateOf(false) }
    var personalizacaoTab by remember { mutableStateOf("menu") }
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    // Voz
    var dictating by remember { mutableStateOf(false) }
    var callActive by remember { mutableStateOf(false) }
    var callStatus by remember { mutableStateOf("") }
    var callTranscript by remember { mutableStateOf("") }
    var callListening by remember { mutableStateOf(false) }
    val speaker = remember { VoiceSpeaker(context) }
    DisposableEffect(Unit) { onDispose { speaker.shutdown() } }

    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    /** Relê os agentes das notas da pasta (ao abrir o seletor, ligar a pasta etc.). */
    fun refreshNoteAgents() {
        if (!saveFolderEnabled || saveFolderUri.isBlank()) {
            noteAgents = emptyList()
            return
        }
        val uri = saveFolderUri
        scope.launch {
            noteAgents = withContext(Dispatchers.IO) { NoteAgents.read(context, uri) }
        }
    }

    /** Embutidos + agentes de nota (nome repetido ganha "(nota)" para distinguir). */
    fun allAgents(): List<AgentType> {
        val builtinNames = AGENTS.map { it.name.lowercase() }.toSet()
        val fromNotes = noteAgents.map { agent ->
            if (agent.name.lowercase() in builtinNames) {
                agent.copy(name = agent.name + " (nota)")
            } else agent
        }
        return AGENTS + fromNotes
    }

    fun activeConversation(): Conversation? =
        conversations.firstOrNull { it.id == activeConversationId }

    fun ensureConversation(): Conversation {
        activeConversation()?.let { return it }
        val conv = Conversation(temporary = temporaryMode)
        conversations.add(0, conv)
        activeConversationId = conv.id
        return conv
    }

    /**
     * Grava/atualiza a nota .md de cada conversa na pasta escolhida.
     * Falha (pasta inacessível) só avisa, sem travar o chat.
     */
    fun syncConversationNotes() {
        if (!saveFolderEnabled || saveFolderUri.isBlank()) return
        var namedAny = false
        for (conv in conversations) {
            if (!conv.temporary && conv.messages.isNotEmpty() && conv.noteFileName.isNullOrBlank()) {
                conv.noteFileName = ConversationNotes.fileNameFor(conv)
                namedAny = true
            }
        }
        if (namedAny) {
            val json = conversationsToJson(conversations.filter { !it.temporary })
            scope.launch { store.setConversations(json) }
        }
        val currentProvider = PROVIDERS.firstOrNull { it.id == providerId } ?: PROVIDERS.first()
        val currentModel = modelByProvider[currentProvider.id].orEmpty().let {
            if (it == CUSTOM_MODEL) customModelByProvider[currentProvider.id].orEmpty().trim() else it
        }
        val currentAgent = allAgents().firstOrNull { it.id == agentId }?.name.orEmpty()
        val snapshot = conversations
            .filter { !it.temporary && it.messages.isNotEmpty() && !it.noteFileName.isNullOrBlank() }
            .map { conv -> conv.copy(messages = conv.messages.toMutableList()) }
        if (snapshot.isEmpty()) return
        val uri = saveFolderUri
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val vaultTitles = ConversationNotes.vaultNoteTitles(context, uri)
                    for (conv in snapshot) {
                        val content = ConversationNotes.markdown(
                            conv, currentProvider.name, currentModel, currentAgent,
                            ConversationNotes.relatedTitles(conv, vaultTitles)
                        )
                        ConversationNotes.writeNote(context, uri, conv.noteFileName!!, content)
                    }
                }
            } catch (e: Exception) {
                val now = System.currentTimeMillis()
                if (now - lastNoteSyncErrorAt > 60_000) {
                    lastNoteSyncErrorAt = now
                    toast(
                        "Não consegui salvar as conversas na pasta" +
                            (if (saveFolderName.isNotBlank()) " $saveFolderName" else "") +
                            ". Confira se ela ainda existe e se a permissão continua valendo."
                    )
                }
            }
        }
    }

    fun deleteConversationNote(conv: Conversation) {
        val fileName = conv.noteFileName ?: return
        if (!saveFolderEnabled || saveFolderUri.isBlank()) return
        val uri = saveFolderUri
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    ConversationNotes.deleteNote(context, uri, fileName)
                }
            } catch (e: Exception) {
                toast("Apaguei a conversa, mas não consegui apagar a nota dela na pasta.")
            }
        }
    }

    fun persistConversations(syncNotes: Boolean = true) {
        // Conversas temporárias nunca são salvas no histórico.
        val json = conversationsToJson(conversations.filter { !it.temporary })
        scope.launch { store.setConversations(json) }
        if (syncNotes) syncConversationNotes()
    }

    val provider: Provider = PROVIDERS.firstOrNull { it.id == providerId } ?: PROVIDERS.first()
    val agent = allAgents().firstOrNull { it.id == agentId } // null = sem agente
    val selectedModel = modelByProvider[provider.id].orEmpty() // vazio = nenhum modelo selecionado
    val effectiveModel = if (selectedModel == CUSTOM_MODEL)
        customModelByProvider[provider.id].orEmpty().trim() else selectedModel

    // Carrega preferências e histórico uma vez.
    LaunchedEffect(Unit) {
        val prefs = store.prefs.first()
        providerId = prefs.providerId
        agentId = prefs.agentId
        fontId = prefs.fontId
        themeName = prefs.theme
        webSearch = prefs.webSearch
        saveFolderEnabled = prefs.saveFolderEnabled
        saveFolderUri = prefs.saveFolderUri
        saveFolderName = prefs.saveFolderName
        liveModel = prefs.liveModel
        modelByProvider = prefs.models
        customModelByProvider = prefs.customModels
        fontScale = prefs.fontScale
        memoryText = prefs.memoryText
        quickPrompts = promptsFromJson(prefs.promptsJson)
        temperature = prefs.temperature
        autoFallback = prefs.autoFallback
        biometricLock = prefs.biometricLock
        notifyDone = prefs.notifyDone
        usageJson = prefs.usageJson
        if (prefs.biometricLock) locked = true
        conversations.clear()
        conversations.addAll(conversationsFromJson(prefs.conversationsJson))
        activeConversationId = conversations.firstOrNull()?.id
        loaded = true
        refreshNoteAgents()
    }

    fun addErrorMessage(text: String) {
        val conv = ensureConversation()
        conv.messages.add(ChatMessage(role = "error", text = text))
        conv.updatedAt = System.currentTimeMillis()
        messagesVersion++
        persistConversations()
    }

    val summaryInFlight = remember { mutableSetOf<String>() }

    /**
     * Resumo de 2-3 linhas para o topo da nota, gerado pela IA só de vez em
     * quando (1ª resposta e a cada 5) para não gastar cota em toda mensagem.
     * Se falhar, a nota usa o resumo local simples. Nunca trava o chat.
     */
    fun maybeUpdateSummary(conv: Conversation) {
        if (conv.temporary || !saveFolderEnabled || saveFolderUri.isBlank()) return
        val assistantCount = conv.messages.count { it.role == "assistant" }
        if (assistantCount == 0 || (assistantCount != 1 && assistantCount % 5 != 0)) return
        if (!summaryInFlight.add(conv.id)) return
        val apiKey = store.getKey(provider.id)
        if (apiKey.isNullOrBlank() || effectiveModel.isBlank()) {
            summaryInFlight.remove(conv.id)
            return
        }
        val transcript = conv.messages
            .filter { it.role == "user" || it.role == "assistant" }
            .joinToString("\n") {
                (if (it.role == "user") "Você: " else "IA: ") + it.text
            }.takeLast(6000)
        val prompt = "Resuma a conversa abaixo em português brasileiro, em 2 ou 3 linhas, " +
            "dizendo o assunto e o que foi concluído ou combinado. Responda só com o resumo, " +
            "sem título e sem markdown.\n\n" + transcript
        scope.launch {
            try {
                var result = ""
                ChatApi.streamChat(
                    provider = provider,
                    apiKey = apiKey,
                    accountId = store.getExtra(provider.id),
                    model = effectiveModel,
                    agent = null,
                    history = listOf(ChatMessage(role = "user", text = prompt)),
                    webSearch = false
                ).collect { event ->
                    if (event is StreamEvent.Done) result = event.fullText.trim()
                }
                if (result.isNotBlank()) {
                    conv.summary = result.take(600)
                    persistConversations()
                }
            } catch (_: Exception) {
                // Sem resumo da IA: a nota usa o resumo local.
            } finally {
                summaryInFlight.remove(conv.id)
            }
        }
    }

    /** Registra 1 mensagem enviada hoje para o provedor (contador de uso). */
    fun countUsage(providerId: String) {
        usageJson = usageIncrement(usageJson, providerId)
        val json = usageJson
        scope.launch { store.setUsage(json) }
    }

    /**
     * Uma tentativa com um provedor/modelo. Devolve (texto final, erro, código).
     * Texto parcial com erro volta como final + erro (comportamento da v1.7).
     */
    suspend fun runAttempt(
        attemptProvider: Provider,
        attemptModel: String,
        history: List<ChatMessage>,
        folderContext: String
    ): Triple<String, String?, Int> {
        val key = store.getKey(attemptProvider.id).orEmpty()
        countUsage(attemptProvider.id)
        var finalText = ""
        var errorText: String? = null
        var errorCode = 0
        try {
            ChatApi.streamChat(
                provider = attemptProvider,
                apiKey = key,
                accountId = store.getExtra(attemptProvider.id),
                model = attemptModel,
                agent = agent,
                history = history,
                webSearch = webSearch,
                folderContext = folderContext,
                temperature = temperature,
                memoryText = memoryText
            ).collect { event ->
                when (event) {
                    is StreamEvent.Delta -> streamingText += event.text
                    is StreamEvent.Done -> finalText = event.fullText
                    is StreamEvent.Error -> {
                        errorText = event.messagePt
                        errorCode = event.code
                    }
                }
            }
        } catch (e: Exception) {
            if (finalText.isEmpty() && streamingText.isNotEmpty()) finalText = streamingText
            else if (finalText.isEmpty()) {
                errorText = "Algo deu errado ao falar com o ${attemptProvider.name}. Tente de novo."
            }
        }
        if (finalText.isEmpty() && streamingText.isNotEmpty() && errorText != null) {
            finalText = streamingText
        }
        return Triple(finalText, errorText, errorCode)
    }

    /** Gera a resposta da conversa (com troca automática e comparar modelos). */
    fun generateResponse(conv: Conversation, onAssistantDone: ((String) -> Unit)? = null) {
        sending = true
        streamingText = ""
        val history = conv.messages.toList()
        val foldersSnapshot = conv.folders.toList().let { attached ->
            if (!conv.temporary && saveFolderEnabled && saveFolderUri.isNotBlank() &&
                attached.none { it.uri == saveFolderUri }
            ) attached + FolderRef(
                saveFolderUri,
                saveFolderName.ifBlank { "Pasta de conversas" }
            ) else attached
        }
        sendJob = scope.launch {
            val folderContext = if (foldersSnapshot.isEmpty()) "" else
                withContext(Dispatchers.IO) { Folders.readFoldersContext(context, foldersSnapshot) }

            fun appendAssistant(text: String, via: String?) {
                conv.messages.add(ChatMessage(role = "assistant", text = text, via = via))
                conv.updatedAt = System.currentTimeMillis()
                messagesVersion++
                persistConversations()
            }
            fun finish(firstText: String) {
                sending = false
                streamingText = ""
                if (firstText.isNotEmpty()) {
                    maybeUpdateSummary(conv)
                    if (notifyDone && appInBackground) {
                        notifyReplyDone(context, conv.title)
                    }
                }
                onAssistantDone?.invoke(firstText)
            }

            // Comparar modelos: mesma pergunta para dois provedores/modelos.
            val compareProvider = PROVIDERS.firstOrNull { it.id == compareProviderId }
            if (compareEnabled && compareProvider != null &&
                compareModel.isNotBlank() &&
                !store.getKey(compareProvider.id).isNullOrBlank() &&
                !(compareProvider.id == provider.id && compareModel == effectiveModel)
            ) {
                var firstText = ""
                for ((p, m) in listOf(provider to effectiveModel, compareProvider to compareModel)) {
                    streamingText = ""
                    val (text, error, _) = runAttempt(p, m, history, folderContext)
                    if (text.isNotEmpty()) {
                        appendAssistant(text, "${p.name} · $m")
                        if (firstText.isEmpty()) firstText = text
                    } else if (error != null) {
                        appendAssistant("⚠️ ${p.name} · $m: $error", "${p.name} · $m")
                    }
                }
                finish(firstText)
                return@launch
            }

            var (finalText, errorText, errorCode) =
                runAttempt(provider, effectiveModel, history, folderContext)
            var via: String? = null

            // Troca automática: cota estourada (429) tenta o próximo provedor com chave.
            if (finalText.isEmpty() && errorCode == 429 && autoFallback) {
                val candidates = PROVIDERS.filter { candidate ->
                    candidate.id != provider.id &&
                        !store.getKey(candidate.id).isNullOrBlank() &&
                        (candidate.extraFieldLabel == null ||
                            !store.getExtra(candidate.id).isNullOrBlank())
                }
                for (candidate in candidates) {
                    val candidateModel = modelByProvider[candidate.id].orEmpty().let {
                        if (it == CUSTOM_MODEL) {
                            customModelByProvider[candidate.id].orEmpty().trim()
                        } else it
                    }.ifBlank { candidate.models.firstOrNull().orEmpty() }
                    if (candidateModel.isBlank()) continue
                    streamingText = ""
                    val attempt = runAttempt(candidate, candidateModel, history, folderContext)
                    if (attempt.first.isNotEmpty()) {
                        finalText = attempt.first
                        errorText = null
                        via = "${candidate.name} · $candidateModel (troca automática: " +
                            "cota do ${provider.name} estourada)"
                        break
                    }
                    if (attempt.third != 429) {
                        // Erro que não é cota: para de tentar e mostra esse erro.
                        errorText = attempt.second
                        break
                    }
                }
            }

            when {
                finalText.isNotEmpty() -> {
                    appendAssistant(finalText, via)
                    if (errorText != null) addErrorMessage(errorText)
                    finish(finalText)
                }
                errorText != null -> {
                    sending = false
                    streamingText = ""
                    addErrorMessage(errorText)
                    onAssistantDone?.invoke("")
                }
                else -> finish("")
            }
        }
    }

    fun sendMessage(
        text: String,
        attachments: List<Attachment>,
        onAssistantDone: ((String) -> Unit)? = null,
        quote: Pair<String, String>? = null
    ) {
        val trimmed = text.trim()
        if ((trimmed.isEmpty() && attachments.isEmpty()) || sending) return

        if (effectiveModel.isBlank()) {
            addErrorMessage(
                if (selectedModel == CUSTOM_MODEL)
                    "Digite o nome do modelo personalizado antes de enviar."
                else
                    "Escolha um modelo no seletor Modelo, ao lado do seletor de agente, antes de enviar."
            )
            onAssistantDone?.invoke("")
            return
        }

        @Suppress("UNUSED_EXPRESSION") keyVersion
        val apiKey = store.getKey(provider.id)
        if (apiKey.isNullOrBlank()) {
            val conv = ensureConversation()
            conv.messages.add(ChatMessage(role = "user", text = trimmed, attachments = attachments, quotedText = quote?.second, quotedAuthor = quote?.first))
            if (conv.title == "Nova conversa" && trimmed.isNotEmpty()) {
                conv.title = trimmed.take(42)
            }
            messagesVersion++
            addErrorMessage(
                "Falta a chave de API do ${provider.name}. Abra a barra lateral (dois traços), " +
                    "entre em Provedores, pegue a chave gratuita pelo link e cole no campo do ${provider.name}."
            )
            onAssistantDone?.invoke("")
            return
        }
        if (provider.extraFieldLabel != null && store.getExtra(provider.id).isNullOrBlank()) {
            addErrorMessage(
                "Falta preencher \"${provider.extraFieldLabel}\" na aba Provedores, no cartão do ${provider.name}."
            )
            onAssistantDone?.invoke("")
            return
        }

        val conv = ensureConversation()
        conv.messages.add(ChatMessage(role = "user", text = trimmed, attachments = attachments, quotedText = quote?.second, quotedAuthor = quote?.first))
        if (conv.title == "Nova conversa" && trimmed.isNotEmpty()) conv.title = trimmed.take(42)
        conv.updatedAt = System.currentTimeMillis()
        messagesVersion++
        persistConversations()
        generateResponse(conv, onAssistantDone)
    }

    /** Regenerar: apaga esta resposta (e o que veio depois) e gera outra. */
    fun regenerateMessage(msg: ChatMessage) {
        val conv = activeConversation() ?: return
        if (sending) return
        val idx = conv.messages.indexOfFirst { it.id == msg.id }
        if (idx < 0) return
        // Volta até a última pergunta do usuário antes desta resposta.
        var userIdx = idx
        while (userIdx >= 0 && conv.messages[userIdx].role != "user") userIdx--
        if (userIdx < 0) {
            toast("Não achei a pergunta desta resposta para regenerar.")
            return
        }
        while (conv.messages.size > userIdx + 1) {
            conv.messages.removeAt(conv.messages.size - 1)
        }
        messagesVersion++
        persistConversations()
        generateResponse(conv)
    }

    /** Editar e reenviar: corta a conversa da mensagem em diante e envia a nova versão. */
    fun editAndResend(msg: ChatMessage, newText: String) {
        val conv = activeConversation() ?: return
        if (sending || newText.isBlank()) return
        val idx = conv.messages.indexOfFirst { it.id == msg.id }
        if (idx < 0) return
        val attachments = msg.attachments
        val quote = if (!msg.quotedText.isNullOrBlank()) {
            (msg.quotedAuthor ?: "Você") to msg.quotedText
        } else null
        while (conv.messages.size > idx) conv.messages.removeAt(conv.messages.size - 1)
        messagesVersion++
        persistConversations()
        sendMessage(newText, attachments, quote = quote)
    }

    /** Apagar uma mensagem só (a nota da pasta reflete na sincronização). */
    fun deleteMessage(msg: ChatMessage) {
        val conv = activeConversation() ?: return
        conv.messages.removeAll { it.id == msg.id }
        conv.updatedAt = System.currentTimeMillis()
        messagesVersion++
        persistConversations()
        toast("Mensagem apagada.")
    }

    fun stopSending() {
        sendJob?.cancel()
        sendJob = null
        if (streamingText.isNotEmpty()) {
            activeConversation()?.messages?.add(
                ChatMessage(role = "assistant", text = streamingText)
            )
            messagesVersion++
            persistConversations()
        }
        streamingText = ""
        sending = false
    }

    // ---- Reconhecimento de voz (ditar e chamada) ----
    var pendingVoiceAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) pendingVoiceAction?.invoke()
        else toast("Permissão de microfone negada.")
        pendingVoiceAction = null
    }
    fun withMicPermission(action: () -> Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) action()
        else {
            pendingVoiceAction = action
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val dictationRecognizer = remember {
        VoiceRecognizer(
            context = context,
            onPartial = { input = it },
            onFinal = { input = it },
            onErrorPt = { toast(it) },
            onListeningChanged = { dictating = it }
        )
    }
    DisposableEffect(Unit) { onDispose { dictationRecognizer.stop() } }

    // Resposta falada da chamada comum: TTS do Gemini se houver chave, senão voz do aparelho.
    fun speakReply(text: String, onFinished: () -> Unit) {
        val geminiKey = store.getKey("gemini")
        if (geminiKey.isNullOrBlank()) {
            speaker.speak(text, onFinished)
            return
        }
        scope.launch {
            try {
                val pcm = withContext(Dispatchers.IO) {
                    try {
                        GeminiApi.textToSpeechPcm(geminiKey, GEMINI_TTS_MODELS[0], text)
                    } catch (_: Exception) {
                        GeminiApi.textToSpeechPcm(geminiKey, GEMINI_TTS_MODELS[1], text)
                    }
                }
                val player = PcmPlayer(24000)
                withContext(Dispatchers.IO) {
                    player.write(pcm)
                    // Espera o áudio tocar (24 kHz, 16-bit mono = 48000 bytes/s).
                    kotlinx.coroutines.delay((pcm.size * 1000L / 48000L) + 250)
                    player.stop()
                }
                onFinished()
            } catch (_: Exception) {
                speaker.speak(text, onFinished)
            }
        }
    }

    /** Alto-falante numa resposta da IA: toca de novo para parar. */
    fun toggleSpeak(msg: ChatMessage) {
        if (speakingMsgId == msg.id) {
            speaker.stop()
            speakingMsgId = null
            return
        }
        speakingMsgId = msg.id
        speakReply(msg.text) {
            if (speakingMsgId == msg.id) speakingMsgId = null
        }
    }

    // Chamada de voz: ouve -> envia -> fala a resposta -> ouve de novo.
    // rememberUpdatedState evita callbacks de voz com estado antigo capturado.
    val currentCallActive by rememberUpdatedState(callActive)
    val currentSending by rememberUpdatedState(sending)
    val currentSendMessage by rememberUpdatedState<
        (String, List<Attachment>, ((String) -> Unit)?) -> Unit
    >({ text, atts, cb -> sendMessage(text, atts, cb) })
    lateinit var callRecognizer: VoiceRecognizer
    fun startListeningInCall(force: Boolean = false) {
        if (!force && !currentCallActive) return
        callStatus = "Ouvindo... pode falar"
        callRecognizer.start()
    }
    callRecognizer = remember {
        VoiceRecognizer(
            context = context,
            onPartial = { callTranscript = it },
            onFinal = { spoken ->
                callTranscript = spoken
                callStatus = "Pensando..."
                currentSendMessage(spoken, emptyList()) { reply ->
                    if (!currentCallActive) return@currentSendMessage
                    if (reply.isBlank()) {
                        callStatus = "Não consegui responder. Veja o erro na conversa."
                        startListeningInCall()
                    } else {
                        callStatus = "Falando..."
                        callTranscript = reply.take(280)
                        speakReply(reply) {
                            if (currentCallActive) startListeningInCall()
                        }
                    }
                }
            },
            onErrorPt = { msg ->
                if (currentCallActive) {
                    callStatus = msg
                    // Tenta ouvir de novo após uma pausa curta.
                    scope.launch {
                        kotlinx.coroutines.delay(1600)
                        if (currentCallActive && !currentSending) startListeningInCall()
                    }
                }
            },
            onListeningChanged = { callListening = it }
        )
    }
    DisposableEffect(Unit) { onDispose { callRecognizer.stop() } }

    fun startCall() {
        callActive = true
        callTranscript = ""
        val geminiKey = store.getKey("gemini")
        if (!geminiKey.isNullOrBlank()) {
            // Voz ao vivo do Gemini (Live API).
            callUsesLive = true
            callListening = true
            val call = GeminiLiveCall(
                apiKey = geminiKey,
                model = liveModel,
                systemInstruction = ChatApi.systemInstruction(
                    provider, liveModel, agent
                ) + "\nVocê está numa chamada de voz: responda falando, de forma natural e breve, em português brasileiro.",
                onStatus = { status -> scope.launch { if (callActive) callStatus = status } },
                onTranscript = { text -> scope.launch { if (callActive) callTranscript = text } },
                onError = { msg ->
                    scope.launch {
                        if (!callActive) return@launch
                        // Cai para a chamada comum (ouvir -> responder -> falar).
                        liveCall?.stop(); liveCall = null; callUsesLive = false
                        callStatus = msg
                        kotlinx.coroutines.delay(1200)
                        if (callActive) startListeningInCall(force = true)
                    }
                }
            )
            liveCall = call
            call.start()
        } else {
            callUsesLive = false
            callStatus = "Ouvindo... pode falar"
            startListeningInCall(force = true)
        }
    }

    fun endCall() {
        callActive = false
        liveCall?.stop()
        liveCall = null
        callUsesLive = false
        callRecognizer.stop()
        speaker.stop()
        callStatus = ""
        callTranscript = ""
    }

    // ---- Anexos ----
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        for (uri in uris) {
            val att = readAttachment(context, uri)
            if (att != null) pendingAttachments.add(att)
            else toast("Não consegui anexar um dos arquivos (talvez seja grande demais).")
        }
    }

    // Documentos: vários tipos de uma vez (PDF, textos e documentos de escritório)
    val documentsPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        for (uri in uris) {
            val att = readAttachment(context, uri)
            if (att != null) pendingAttachments.add(att)
            else toast("Não consegui anexar um dos arquivos (talvez seja grande demais).")
        }
    }

    // Câmera: foto salva em arquivo temporário do cache via FileProvider
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = cameraPhotoUri
        if (success && uri != null) {
            val att = readAttachment(context, uri)
            if (att != null) pendingAttachments.add(att)
            else toast("Não consegui anexar a foto (talvez seja grande demais).")
        }
        cameraPhotoUri = null
    }

    // Pasta de trabalho: várias por conversa, permissão persistente.
    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            Folders.takePersistable(context, uri)
            val conv = ensureConversation()
            if (conv.folders.none { it.uri == uri.toString() }) {
                conv.folders.add(FolderRef(uri.toString(), Folders.folderName(context, uri)))
                messagesVersion++
                persistConversations()
                toast("Pasta anexada: ${conv.folders.last().name}")
            } else {
                toast("Essa pasta já está anexada nesta conversa.")
            }
        }
    }

    fun launchCamera() {
        try {
            val dir = java.io.File(context.cacheDir, "camera").apply { mkdirs() }
            val file = java.io.File.createTempFile("foto_", ".jpg", dir)
            val uri = FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", file
            )
            cameraPhotoUri = uri
            cameraLauncher.launch(uri)
        } catch (_: Exception) {
            toast("Não consegui abrir a câmera.")
        }
    }

    var compareDialogOpen by remember { mutableStateOf(false) }

    /** Backup completo em JSON (contém as chaves — avisar o usuário na tela). */
    fun buildBackupJson(): String {
        val root = JSONObject()
        root.put("app", "chat")
        root.put("backupVersion", 1)
        root.put("exportedAt", System.currentTimeMillis())
        val keys = JSONObject()
        for ((id, key) in store.allKeys()) keys.put(id, key)
        root.put("keys", keys)
        val extras = JSONObject()
        for ((id, value) in store.allExtras()) extras.put(id, value)
        root.put("extras", extras)
        val prefs = JSONObject()
        prefs.put("providerId", providerId)
        prefs.put("agentId", agentId)
        prefs.put("fontId", fontId)
        prefs.put("theme", themeName)
        prefs.put("webSearch", webSearch)
        prefs.put("liveModel", liveModel)
        prefs.put("fontScale", fontScale.toDouble())
        prefs.put("memoryText", memoryText)
        prefs.put("promptsJson", promptsToJson(quickPrompts))
        prefs.put("temperature", temperature.toDouble())
        prefs.put("autoFallback", autoFallback)
        prefs.put("notifyDone", notifyDone)
        prefs.put("usageJson", usageJson)
        val models = JSONObject()
        for ((id, model) in modelByProvider) models.put(id, model)
        prefs.put("models", models)
        val customs = JSONObject()
        for ((id, model) in customModelByProvider) customs.put(id, model)
        prefs.put("customModels", customs)
        root.put("prefs", prefs)
        root.put(
            "conversations",
            org.json.JSONArray(conversationsToJson(conversations.filter { !it.temporary }))
        )
        return root.toString(2)
    }

    /** Restaura um backup; devolve false se o arquivo não for um backup válido. */
    fun restoreBackup(json: String): Boolean {
        return try {
            val root = JSONObject(json)
            if (root.optString("app") != "chat") return false
            val keys = root.optJSONObject("keys") ?: JSONObject()
            for (id in keys.keys()) store.setKey(id, keys.optString(id))
            val extras = root.optJSONObject("extras") ?: JSONObject()
            for (id in extras.keys()) store.setExtra(id, extras.optString(id))
            keyVersion++
            val prefs = root.optJSONObject("prefs") ?: JSONObject()
            providerId = prefs.optString("providerId", providerId)
            agentId = prefs.optString("agentId", agentId)
            fontId = prefs.optString("fontId", fontId)
            themeName = prefs.optString("theme", themeName)
            webSearch = prefs.optBoolean("webSearch", webSearch)
            liveModel = prefs.optString("liveModel", liveModel)
            fontScale = prefs.optDouble("fontScale", fontScale.toDouble()).toFloat()
            memoryText = prefs.optString("memoryText", memoryText)
            quickPrompts = promptsFromJson(prefs.optString("promptsJson", ""))
            temperature = prefs.optDouble("temperature", temperature.toDouble()).toFloat()
            autoFallback = prefs.optBoolean("autoFallback", autoFallback)
            notifyDone = prefs.optBoolean("notifyDone", notifyDone)
            usageJson = prefs.optString("usageJson", usageJson)
            val models = prefs.optJSONObject("models") ?: JSONObject()
            modelByProvider = models.keys().asSequence()
                .associateWith { models.optString(it) }
            val customs = prefs.optJSONObject("customModels") ?: JSONObject()
            customModelByProvider = customs.keys().asSequence()
                .associateWith { customs.optString(it) }
            val restored = conversationsFromJson(
                root.optJSONArray("conversations")?.toString()
            )
            conversations.removeAll { !it.temporary }
            conversations.addAll(0, restored)
            activeConversationId = conversations.firstOrNull()?.id
            messagesVersion++
            scope.launch {
                store.setProvider(providerId)
                store.setAgent(agentId)
                store.setFont(fontId)
                store.setTheme(themeName)
                store.setWebSearch(webSearch)
                store.setLiveModel(liveModel)
                store.setFontScale(fontScale)
                store.setMemoryText(memoryText)
                store.setPrompts(promptsToJson(quickPrompts))
                store.setTemperature(temperature)
                store.setAutoFallback(autoFallback)
                store.setNotifyDone(notifyDone)
                store.setUsage(usageJson)
                for ((id, model) in modelByProvider) store.setModel(id, model)
                for ((id, model) in customModelByProvider) store.setCustomModel(id, model)
            }
            persistConversations()
            true
        } catch (_: Exception) {
            false
        }
    }


    // App em segundo plano? (para notificar quando a resposta termina)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> appInBackground = true
                Lifecycle.Event.ON_START -> appInBackground = false
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(loaded) {
        if (loaded && notifyDone && android.os.Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Widget (conversa nova) e compartilhar de outro app.
    LaunchedEffect(
        loaded, PendingIntents.newChat,
        PendingIntents.shareText, PendingIntents.shareUri
    ) {
        if (!loaded) return@LaunchedEffect
        if (PendingIntents.newChat) {
            PendingIntents.newChat = false
            pendingQuote = null
            val conv = Conversation(temporary = temporaryMode)
            conversations.add(0, conv)
            activeConversationId = conv.id
            messagesVersion++
            settingsOpen = false
        }
        val sharedText = PendingIntents.shareText
        val sharedUri = PendingIntents.shareUri
        if (sharedText != null || sharedUri != null) {
            PendingIntents.shareText = null
            PendingIntents.shareUri = null
            pendingQuote = null
            val conv = Conversation(temporary = temporaryMode)
            conversations.add(0, conv)
            activeConversationId = conv.id
            messagesVersion++
            settingsOpen = false
            if (!sharedText.isNullOrBlank()) input = sharedText
            if (!sharedUri.isNullOrBlank()) {
                val att = readAttachment(context, Uri.parse(sharedUri))
                if (att != null) pendingAttachments.add(att)
                else toast("Não consegui anexar o que foi compartilhado.")
            }
        }
    }

    val fontFamily = rememberFontFamily(fontId)

    ChatTheme(themeName = themeName, fontFamily = fontFamily) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier.width(340.dp),
                    drawerContainerColor = MaterialTheme.colorScheme.background
                ) {
                    SidebarContent(
                        tab = "conversas",
                        onTabChange = { },
                        conversations = conversations,
                        activeConversationId = activeConversationId,
                        onNewChat = {
                            pendingQuote = null
                            val conv = Conversation()
                            conversations.add(0, conv)
                            activeConversationId = conv.id
                            messagesVersion++
                            scope.launch { drawerState.close() }
                        },
                        onSelectConversation = { id ->
                            pendingQuote = null
                            activeConversationId = id
                            messagesVersion++
                            scope.launch { drawerState.close() }
                        },
                        onDeleteConversation = { id ->
                            conversations.firstOrNull { it.id == id }
                                ?.let { deleteConversationNote(it) }
                            conversations.removeAll { it.id == id }
                            if (activeConversationId == id) {
                                activeConversationId = conversations.firstOrNull()?.id
                            }
                            messagesVersion++
                            persistConversations()
                        },
                        store = store,
                        activeProviderId = provider.id,
                        keyVersion = keyVersion,
                        onKeyChanged = { keyVersion++ },
                        onUseProvider = { id ->
                            providerId = id
                            scope.launch { store.setProvider(id) }
                            toast("Provedor ativo: ${PROVIDERS.first { it.id == id }.name}")
                        },
                        personalizacaoTab = personalizacaoTab,
                        onPersonalizacaoTabChange = { personalizacaoTab = it },
                        fontId = fontId,
                        onFontChange = { id ->
                            fontId = id
                            scope.launch { store.setFont(id) }
                        },
                        themeName = themeName,
                        onThemeChange = { theme ->
                            themeName = theme
                            scope.launch { store.setTheme(theme) }
                        },
                        onPinConversation = { id ->
                            conversations.firstOrNull { it.id == id }?.let {
                                it.pinned = !it.pinned
                            }
                            messagesVersion++
                            persistConversations()
                        },
                        onRenameConversation = { id, title ->
                            conversations.firstOrNull { it.id == id }?.title = title
                            messagesVersion++
                            persistConversations()
                        },
                        onExportConversation = { conv, pdf ->
                            try {
                                shareConversation(context, conv, pdf)
                            } catch (_: Exception) {
                                toast("Não consegui exportar a conversa.")
                            }
                        },
                        onClose = { scope.launch { drawerState.close() } },
                        onOpenSettings = {
                            sidebarTab = "configuracoes"
                            settingsOpen = true
                            scope.launch { drawerState.close() }
                        }
                    )
                }
            }
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding()
                ) {
                    // Topo: dois traços à esquerda, telefone à direita
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_two_lines),
                                contentDescription = "Abrir barra lateral",
                                modifier = Modifier.size(29.dp)
                            )
                        }
                        // Provedor/modelo só aparecem depois que ele selecionar
                        // um modelo; sem seleção (ex.: logo após instalar),
                        // não aparece nada no topo.
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (effectiveModel.isNotBlank()) {
                                Text(
                                    text = provider.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = effectiveModel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = {
                            temporaryMode = !temporaryMode
                            if (temporaryMode) {
                                val conv = Conversation(temporary = true)
                                conversations.add(0, conv)
                                activeConversationId = conv.id
                                messagesVersion++
                                toast("Modo temporário ligado: esta conversa não será salva.")
                            } else {
                                toast("Modo temporário desligado.")
                            }
                        }) {
                            Icon(
                                Icons.Filled.HistoryToggleOff,
                                contentDescription = "Modo temporário",
                                modifier = Modifier.size(26.dp),
                                tint = if (temporaryMode) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = {
                            withMicPermission { startCall() }
                        }) {
                            Icon(
                                Icons.Filled.Phone,
                                contentDescription = "Chamada de voz",
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    if (activeConversation()?.temporary == true) {
                        Text(
                            "Conversa temporária — não salva no histórico nem na pasta",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        )
                    }
                    if (compareEnabled) {
                        Text(
                            "Comparando com " +
                                (PROVIDERS.firstOrNull { it.id == compareProviderId }?.name ?: "") +
                                " · " + compareModel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                        )
                    }

                    // Mensagens
                    val conv = activeConversation()
                    @Suppress("UNUSED_EXPRESSION") messagesVersion
                    val messages = conv?.messages.orEmpty()
                    if (!loaded) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else if (messages.isEmpty() && !sending) {
                        Welcome(
                            modifier = Modifier.weight(1f),
                            provider = provider,
                            hasKey = !store.getKey(provider.id).isNullOrBlank().also { keyVersion },
                            onOpenProviders = {
                                sidebarTab = "provedores"
                                settingsOpen = true
                            }
                        )
                    } else {
                        MessageList(
                            modifier = Modifier.weight(1f),
                            messages = messages,
                            streamingText = streamingText,
                            sending = sending,
                            scrollKey = messages.size to streamingText.length,
                            onQuoteMessage = { msg ->
                                pendingQuote =
                                    (if (msg.role == "user") "Você" else "IA") to msg.text
                            },
                            onQuoteText = { author, trecho ->
                                pendingQuote = author to trecho
                            },
                            onSaveToFolder = if (activeConversation()?.folders.isNullOrEmpty()) null
                            else ({ msg -> saveToFolderMsg = msg }),
                            fontScale = fontScale,
                            onEditMessage = { msg -> editingMsg = msg },
                            onRegenerateMessage = { msg -> regenerateMessage(msg) },
                            onDeleteMessage = { msg -> deleteMessage(msg) },
                            onSpeakMessage = { msg -> toggleSpeak(msg) },
                            speakingMsgId = speakingMsgId,
                            onHighlightsChange = { msg, highlights ->
                                val conv = activeConversation()
                                val idx = conv?.messages?.indexOfFirst { it.id == msg.id } ?: -1
                                if (conv != null && idx >= 0) {
                                    conv.messages[idx] = conv.messages[idx].copy(highlights = highlights)
                                    messagesVersion++
                                    persistConversations()
                                }
                            }
                        )
                    }

                    // Pastas de trabalho anexadas a esta conversa
                    val activeFolders = activeConversation()?.folders.orEmpty()
                    if (activeFolders.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeFolders.forEach { folder ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                        .padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp)
                                ) {
                                    Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(19.dp))
                                    Spacer(Modifier.width(7.dp))
                                    Text(
                                        folder.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 150.dp)
                                    )
                                    IconButton(
                                        onClick = {
                                            activeConversation()?.folders?.remove(folder)
                                            messagesVersion++
                                            persistConversations()
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Remover pasta", modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                    }

                    // Anexos pendentes
                    if (pendingAttachments.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pendingAttachments.forEach { att ->
                                AttachmentChip(att) { pendingAttachments.remove(att) }
                            }
                        }
                    }

                    // Bloquinho da citação pendente, logo acima da caixa de digitar
                    pendingQuote?.let { (author, trecho) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                        ) {
                            Box(
                                Modifier
                                    .width(3.dp)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Respondendo a $author",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Bold, fontSize = 12.5.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    trecho,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { pendingQuote = null }) {
                                Icon(Icons.Filled.Close, contentDescription = "Cancelar citação")
                            }
                        }
                    }

                    // Caixa de digitar
                    Composer(
                        input = input,
                        onInputChange = { input = it },
                        agents = allAgents(),
                        onAgentSelectorOpen = { refreshNoteAgents() },
                        agentId = agentId,
                        onAgentChange = { id ->
                            agentId = id
                            scope.launch { store.setAgent(id) }
                        },
                        provider = provider,
                        selectedModel = selectedModel,
                        onModelChange = { model ->
                            modelByProvider = modelByProvider + (provider.id to model)
                            scope.launch { store.setModel(provider.id, model) }
                        },
                        customModel = customModelByProvider[provider.id].orEmpty(),
                        onCustomModelChange = { value ->
                            customModelByProvider = customModelByProvider + (provider.id to value)
                            scope.launch { store.setCustomModel(provider.id, value) }
                        },
                        webSearch = webSearch,
                        onWebSearchChange = { on ->
                            webSearch = on
                            scope.launch { store.setWebSearch(on) }
                            toast(
                                if (on) "Busca na internet ligada — vale para qualquer provedor e modelo."
                                else "Busca na internet desligada."
                            )
                        },
                        hasAttachments = pendingAttachments.isNotEmpty(),
                        sending = sending,
                        dictating = dictating,
                        onAttach = { attachSheetOpen = true },
                        onMic = {
                            val geminiKey = store.getKey("gemini")
                            when {
                                transcribing -> { }
                                dictating && wavRecorder.isRecording -> {
                                    dictating = false
                                    transcribing = true
                                    toast("Transcrevendo com o Gemini...")
                                    scope.launch {
                                        try {
                                            val wav = withContext(Dispatchers.IO) { wavRecorder.stopToWav() }
                                            val text = withContext(Dispatchers.IO) {
                                                GeminiApi.transcribeWav(geminiKey!!, wav)
                                            }
                                            input = if (input.isBlank()) text else input.trimEnd() + " " + text
                                        } catch (e: Exception) {
                                            toast(e.message ?: "Não consegui transcrever. Tente o microfone de novo.")
                                        }
                                        transcribing = false
                                    }
                                }
                                dictating -> dictationRecognizer.stop()
                                !geminiKey.isNullOrBlank() -> withMicPermission {
                                    wavRecorder.start()
                                    dictating = true
                                    toast("Gravando... toque no microfone de novo para transcrever.")
                                }
                                else -> withMicPermission { dictationRecognizer.start() }
                            }
                        },
                        onSend = {
                            if (effectiveModel.isBlank()) {
                                // Não limpa a caixa: o texto fica para enviar depois de escolher.
                                toast(
                                    if (selectedModel == CUSTOM_MODEL)
                                        "Digite o nome do modelo personalizado antes de enviar."
                                    else
                                        "Escolha um modelo no seletor Modelo antes de enviar."
                                )
                            } else {
                            val text = input
                            val atts = pendingAttachments.toList()
                            val quote = pendingQuote
                            input = ""
                            pendingAttachments.clear()
                            pendingQuote = null
                            sendMessage(text, atts, quote = quote)
                            }
                        },
                        onStop = { stopSending() },
                        quickPrompts = quickPrompts,
                        onPromptPick = { prompt ->
                            input = if (input.isBlank()) prompt.text
                            else input.trimEnd() + " " + prompt.text
                        },
                        compareEnabled = compareEnabled,
                        onCompareClick = { compareDialogOpen = true }
                    )
                }
            }
        }

        if (attachSheetOpen) {
            AttachSheet(
                onDismiss = { attachSheetOpen = false },
                onCamera = { attachSheetOpen = false; launchCamera() },
                onPick = { mime -> attachSheetOpen = false; filePicker.launch(mime) },
                onPickFolder = { attachSheetOpen = false; folderPicker.launch(null) },
                onPickDocuments = {
                    attachSheetOpen = false
                    documentsPicker.launch(
                        arrayOf(
                            "application/pdf",
                            "text/*",
                            "application/msword",
                            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                            "application/vnd.ms-excel",
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            "application/vnd.ms-powerpoint",
                            "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                            "application/json"
                        )
                    )
                }
            )
        }

        if (settingsOpen) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                SidebarContent(
                    tab = sidebarTab,
                    onTabChange = { sidebarTab = it },
                    conversations = conversations,
                    activeConversationId = activeConversationId,
                    onNewChat = { },
                    onSelectConversation = { },
                    onDeleteConversation = { },
                    store = store,
                    activeProviderId = provider.id,
                    keyVersion = keyVersion,
                    onKeyChanged = { keyVersion++ },
                    onUseProvider = { id ->
                        providerId = id
                        scope.launch { store.setProvider(id) }
                        toast("Provedor ativo: ${PROVIDERS.first { it.id == id }.name}")
                    },
                    personalizacaoTab = personalizacaoTab,
                    onPersonalizacaoTabChange = { personalizacaoTab = it },
                    fontId = fontId,
                    onFontChange = { id ->
                        fontId = id
                        scope.launch { store.setFont(id) }
                    },
                    themeName = themeName,
                    onThemeChange = { theme ->
                        themeName = theme
                        scope.launch { store.setTheme(theme) }
                    },
                    onClose = { settingsOpen = false },
                    onOpenSettings = { },
                    saveFolderEnabled = saveFolderEnabled,
                    saveFolderName = saveFolderName,
                    onSaveFolderToggle = { enabled ->
                        saveFolderEnabled = enabled
                        scope.launch {
                            store.setSaveFolder(enabled, saveFolderUri, saveFolderName)
                        }
                        refreshNoteAgents()
                        if (enabled) syncConversationNotes()
                    },
                    onSaveFolderChosen = { uri, name ->
                        saveFolderUri = uri
                        saveFolderName = name
                        saveFolderEnabled = true
                        scope.launch { store.setSaveFolder(true, uri, name) }
                        toast("Conversas serão salvas em: $name")
                        refreshNoteAgents()
                        syncConversationNotes()
                    },
                    onPinConversation = { },
                    onRenameConversation = { _, _ -> },
                    onExportConversation = { _, _ -> },
                    fontScale = fontScale,
                    onFontScaleChange = { value ->
                        fontScale = value
                        scope.launch { store.setFontScale(value) }
                    },
                    memoryText = memoryText,
                    onMemoryChange = { value ->
                        memoryText = value
                        scope.launch { store.setMemoryText(value) }
                    },
                    quickPrompts = quickPrompts,
                    onPromptsChange = { list ->
                        quickPrompts = list
                        scope.launch { store.setPrompts(promptsToJson(list)) }
                    },
                    temperature = temperature,
                    onTemperatureChange = { value ->
                        temperature = value
                        scope.launch { store.setTemperature(value) }
                    },
                    autoFallback = autoFallback,
                    onAutoFallbackChange = { on ->
                        autoFallback = on
                        scope.launch { store.setAutoFallback(on) }
                    },
                    biometricLock = biometricLock,
                    onBiometricLockChange = { on ->
                        biometricLock = on
                        scope.launch { store.setBiometricLock(on) }
                    },
                    notifyDone = notifyDone,
                    onNotifyDoneChange = { on ->
                        notifyDone = on
                        scope.launch { store.setNotifyDone(on) }
                        if (on && android.os.Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(
                                context, Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermissionLauncher.launch(
                                Manifest.permission.POST_NOTIFICATIONS
                            )
                        }
                    },
                    usageJson = usageJson,
                    backupExport = { buildBackupJson() },
                    onRestoreBackup = { json -> restoreBackup(json) },
                    showSettingsButton = false,
                    onOpenConversation = { id ->
                        settingsOpen = false
                        pendingQuote = null
                        activeConversationId = id
                        messagesVersion++
                    }
                )
            }
        }

        // Salvar resposta da IA numa pasta de trabalho (com confirmação)
        saveToFolderMsg?.let { msg ->
            val folders = activeConversation()?.folders.orEmpty()
            var chosenFolder by remember(msg.id) { mutableStateOf(folders.firstOrNull()) }
            var fileName by remember(msg.id) { mutableStateOf("resposta.md") }
            AlertDialog(
                onDismissRequest = { saveToFolderMsg = null },
                title = { Text("Salvar na pasta") },
                text = {
                    Column {
                        Text("Escolha a pasta e o nome do arquivo:")
                        Spacer(Modifier.height(10.dp))
                        folders.forEach { folder ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (folder == chosenFolder) MaterialTheme.colorScheme.surfaceVariant
                                        else Color.Transparent
                                    )
                                    .clickable { chosenFolder = folder }
                                    .padding(horizontal = 10.dp, vertical = 9.dp)
                            ) {
                                Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(9.dp))
                                Text(folder.name, style = MaterialTheme.typography.bodyLarge)
                                if (folder == chosenFolder) {
                                    Spacer(Modifier.weight(1f))
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color(0xFF4ADE80))
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = fileName,
                            onValueChange = { fileName = it },
                            label = { Text("Nome do arquivo") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(13.dp)
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val folder = chosenFolder
                            saveToFolderMsg = null
                            if (folder != null) {
                                scope.launch {
                                    try {
                                        val saved = withContext(Dispatchers.IO) {
                                            Folders.saveTextFile(context, folder, fileName, msg.text)
                                        }
                                        toast("Salvo como $saved na pasta ${folder.name}.")
                                    } catch (e: Exception) {
                                        toast(e.message ?: "Não consegui salvar na pasta.")
                                    }
                                }
                            }
                        },
                        enabled = chosenFolder != null && fileName.isNotBlank()
                    ) { Text("Salvar") }
                },
                dismissButton = {
                    TextButton(onClick = { saveToFolderMsg = null }) { Text("Cancelar") }
                }
            )
        }

        // Editar e reenviar mensagem
        editingMsg?.let { msg ->
            var edited by remember(msg.id) { mutableStateOf(msg.text) }
            AlertDialog(
                onDismissRequest = { editingMsg = null },
                title = { Text("Editar mensagem") },
                text = {
                    Column {
                        Text(
                            "A conversa é cortada daqui em diante e a IA responde à nova versão.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = edited,
                            onValueChange = { edited = it },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp),
                            shape = RoundedCornerShape(13.dp)
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            editingMsg = null
                            editAndResend(msg, edited)
                        },
                        enabled = edited.isNotBlank() && !sending
                    ) { Text("Reenviar") }
                },
                dismissButton = {
                    TextButton(onClick = { editingMsg = null }) { Text("Cancelar") }
                }
            )
        }

        // Comparar modelos: escolher o segundo provedor/modelo
        if (compareDialogOpen) {
            AlertDialog(
                onDismissRequest = { compareDialogOpen = false },
                title = { Text("Comparar modelos") },
                text = {
                    Column(
                        Modifier
                            .heightIn(max = 460.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            "Ligado, cada pergunta vai para o modelo atual e para o " +
                                "segundo modelo escolhido; as duas respostas aparecem " +
                                "identificadas na conversa. Gasta cota dos dois.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Comparar modelos",
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = compareEnabled,
                                onCheckedChange = { on ->
                                    compareEnabled = on
                                    if (on && compareProviderId.isBlank()) {
                                        val other = PROVIDERS.firstOrNull {
                                            it.id != provider.id &&
                                                !store.getKey(it.id).isNullOrBlank()
                                        } ?: PROVIDERS.firstOrNull { it.id != provider.id }
                                        if (other != null) {
                                            compareProviderId = other.id
                                            compareModel = other.models.firstOrNull().orEmpty()
                                        }
                                    }
                                }
                            )
                        }
                        if (compareEnabled) {
                            Spacer(Modifier.height(8.dp))
                            PROVIDERS.forEach { candidate ->
                                val hasKey = !store.getKey(candidate.id).isNullOrBlank()
                                Text(
                                    candidate.name + if (hasKey) "" else " (sem chave)",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (hasKey) MaterialTheme.colorScheme.onSurface
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 10.dp, bottom = 2.dp)
                                )
                                candidate.models.forEach { model ->
                                    val selected = compareProviderId == candidate.id &&
                                        compareModel == model
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = hasKey) {
                                                compareProviderId = candidate.id
                                                compareModel = model
                                            }
                                            .padding(horizontal = 4.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            model,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (selected) FontWeight.Bold
                                                else FontWeight.Normal
                                            ),
                                            color = if (hasKey) {
                                                MaterialTheme.colorScheme.onSurface
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (selected) {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = "Selecionado",
                                                tint = Color(0xFF4ADE80),
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = { compareDialogOpen = false }) { Text("Pronto") }
                }
            )
        }

        // Bloqueio com digital ao abrir
        if (locked) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        Icons.Filled.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp)
                    )
                    Spacer(Modifier.height(18.dp))
                    Text("Chat bloqueado", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Desbloqueie com sua digital ou o PIN do aparelho.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(22.dp))
                    Button(onClick = {
                        (context as? MainActivity)?.authenticateBiometric { ok ->
                            if (ok) locked = false
                            else toast("Não desbloqueou. Tente de novo.")
                        } ?: run { locked = false }
                    }) { Text("Desbloquear") }
                }
            }
            LaunchedEffect(Unit) {
                (context as? MainActivity)?.authenticateBiometric { ok ->
                    if (ok) locked = false
                } ?: run { locked = false }
            }
        }

        if (callActive) {
            CallOverlay(
                providerName = if (callUsesLive) "Google Gemini — voz ao vivo" else provider.name,
                status = callStatus,
                transcript = callTranscript,
                listening = callListening,
                liveModel = if (callUsesLive) liveModel else null,
                onLiveModelChange = { model ->
                    liveModel = model
                    scope.launch { store.setLiveModel(model) }
                    // Reinicia a chamada já com o modelo escolhido.
                    liveCall?.stop(); liveCall = null
                    callActive = false
                    startCall()
                },
                onEnd = { endCall() }
            )
        }
    }
}

@Composable
private fun Welcome(
    modifier: Modifier = Modifier,
    provider: Provider,
    hasKey: Boolean,
    onOpenProviders: () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text("Olá! Vamos conversar?", style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (hasKey)
                "Provedor ativo: ${provider.name}. Escreva abaixo, dite pelo microfone ou toque no telefone para uma chamada de voz."
            else
                "Para começar, pegue uma chave de API gratuita de um provedor e cole na aba Provedores. Ela fica salva só neste aparelho.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (!hasKey) {
            Spacer(Modifier.height(18.dp))
            Button(onClick = onOpenProviders) {
                Icon(Icons.Filled.VpnKey, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Abrir Provedores")
            }
        }
    }
}

@Composable
private fun MessageList(
    modifier: Modifier = Modifier,
    messages: List<ChatMessage>,
    streamingText: String,
    sending: Boolean,
    scrollKey: Pair<Int, Int>,
    onQuoteMessage: (ChatMessage) -> Unit,
    onQuoteText: (String, String) -> Unit,
    onSaveToFolder: ((ChatMessage) -> Unit)? = null,
    onHighlightsChange: ((ChatMessage, List<TextHighlight>) -> Unit)? = null,
    fontScale: Float = 1f,
    onEditMessage: ((ChatMessage) -> Unit)? = null,
    onRegenerateMessage: ((ChatMessage) -> Unit)? = null,
    onDeleteMessage: ((ChatMessage) -> Unit)? = null,
    onSpeakMessage: ((ChatMessage) -> Unit)? = null,
    speakingMsgId: String? = null
) {
    val listState = rememberLazyListState()
    val extra = if (sending) 1 else 0
    LaunchedEffect(scrollKey, extra) {
        val total = messages.size + extra
        if (total > 0) listState.animateScrollToItem(total - 1)
    }
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp)
    ) {
        items(messages, key = { it.id }) { msg ->
            MessageBubble(
                msg, onQuoteMessage = onQuoteMessage, onQuoteText = onQuoteText,
                onSaveToFolder = onSaveToFolder, onHighlightsChange = onHighlightsChange,
                fontScale = fontScale, onEditMessage = onEditMessage,
                onRegenerateMessage = onRegenerateMessage, onDeleteMessage = onDeleteMessage,
                onSpeakMessage = onSpeakMessage, speaking = speakingMsgId == msg.id
            )
        }
        if (sending) {
            item(key = "streaming") {
                if (streamingText.isEmpty()) {
                    Row(Modifier.fillMaxWidth()) {
                        Surface(
                            shape = RoundedCornerShape(22.dp, 22.dp, 22.dp, 7.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                repeat(3) {
                                    Box(
                                        Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onSurfaceVariant)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    MessageBubble(
                        ChatMessage(role = "assistant", text = streamingText),
                        onQuoteMessage = null,
                        onQuoteText = null
                    )
                }
            }
        }
    }
}

/**
 * Menu de seleção de texto próprio, com "Citar trecho" além de Copiar/Selecionar tudo.
 * O Compose não entrega o texto selecionado ao menu; então "Citar" aciona o copiar
 * nativo e lê o trecho da área de transferência logo em seguida.
 */
private class QuoteTextToolbar(
    private val clipboard: ClipboardManager,
    private val onQuote: (String) -> Unit
) : TextToolbar {
    var visible by mutableStateOf(false)
        private set
    /** Mostrando a paleta de cores do marca-texto em vez do menu. */
    var paletteVisible by mutableStateOf(false)
        private set
    private var copyAction: (() -> Unit)? = null
    private var selectAllAction: (() -> Unit)? = null

    override var status: TextToolbarStatus
        get() = if (visible) TextToolbarStatus.Shown else TextToolbarStatus.Hidden
        set(_) {}

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        copyAction = onCopyRequested
        selectAllAction = onSelectAllRequested
        paletteVisible = false
        visible = true
    }

    override fun hide() {
        visible = false
        paletteVisible = false
    }

    fun showPalette() {
        paletteVisible = true
    }

    /** Lê o trecho selecionado pelo mesmo truque do "Citar" (copia e lê a área de transferência). */
    fun selectedText(): String {
        copyAction?.invoke()
        return clipboard.getText()?.text?.trim().orEmpty()
    }

    fun copy() {
        copyAction?.invoke()
        hide()
    }

    fun quote() {
        copyAction?.invoke()
        val trecho = clipboard.getText()?.text?.trim().orEmpty()
        hide()
        if (trecho.isNotEmpty()) onQuote(trecho)
    }

    fun selectAll() {
        selectAllAction?.invoke()
    }
}

@Composable
private fun MessageBubble(
    msg: ChatMessage,
    onQuoteMessage: ((ChatMessage) -> Unit)?,
    onQuoteText: ((String, String) -> Unit)?,
    onSaveToFolder: ((ChatMessage) -> Unit)? = null,
    onHighlightsChange: ((ChatMessage, List<TextHighlight>) -> Unit)? = null,
    fontScale: Float = 1f,
    onEditMessage: ((ChatMessage) -> Unit)? = null,
    onRegenerateMessage: ((ChatMessage) -> Unit)? = null,
    onDeleteMessage: ((ChatMessage) -> Unit)? = null,
    onSpeakMessage: ((ChatMessage) -> Unit)? = null,
    speaking: Boolean = false
) {
    val isUser = msg.role == "user"
    val isError = msg.role == "error"
    val authorLabel = if (isUser) "Você" else "IA"
    val canQuote = onQuoteMessage != null && !isError && msg.text.isNotBlank()

    // Arrastar para o lado responde citando a mensagem inteira.
    val density = LocalDensity.current
    val maxDragPx = with(density) { 88.dp.toPx() }
    val thresholdPx = with(density) { 52.dp.toPx() }
    val offsetX = remember(msg.id) { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val clipboard = LocalClipboardManager.current
    val toolbar = remember(msg.id, clipboard) {
        QuoteTextToolbar(clipboard) { trecho -> onQuoteText?.invoke(authorLabel, trecho) }
    }

    // Vídeos do YouTube citados na mensagem viram player embutido em largura
    // total, logo abaixo do balão. Durante o streaming (sem callbacks) não
    // mostra, para não piscar com link ainda incompleto.
    val youTubeVideos = remember(msg.text, isError, onQuoteMessage) {
        if (!isError && onQuoteMessage != null) extractYouTubeVideos(msg.text)
        else emptyList()
    }
    // Links de site (fora o YouTube) viram cartão de prévia abaixo do balão.
    val previewLinks = remember(msg.text, isError, onQuoteMessage) {
        if (!isError && onQuoteMessage != null) extractPreviewLinks(msg.text)
        else emptyList()
    }

    Column(Modifier.fillMaxWidth()) {
    Box(Modifier.fillMaxWidth()) {
        // Ícone de responder que aparece atrás do balão durante o arrasto.
        if (canQuote && offsetX.value > 4f) {
            Icon(
                Icons.AutoMirrored.Filled.Reply,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .size(24.dp)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.toInt(), 0) }
                .then(
                    if (canQuote) Modifier.pointerInput(msg.id) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                val shouldQuote = offsetX.value >= thresholdPx
                                scope.launch { offsetX.animateTo(0f) }
                                if (shouldQuote) onQuoteMessage?.invoke(msg)
                            },
                            onDragCancel = {
                                scope.launch { offsetX.animateTo(0f) }
                            }
                        ) { change, dragAmount ->
                            val newValue = (offsetX.value + dragAmount).coerceIn(0f, maxDragPx)
                            if (newValue != offsetX.value) {
                                change.consume()
                                scope.launch { offsetX.snapTo(newValue) }
                            }
                        }
                    } else Modifier
                ),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
        ) {
            Surface(
                modifier = Modifier.widthIn(max = 560.dp),
                shape = if (isUser)
                    RoundedCornerShape(22.dp, 22.dp, 7.dp, 22.dp)
                else
                    RoundedCornerShape(22.dp, 22.dp, 22.dp, 7.dp),
                color = when {
                    isError -> Color.Transparent
                    isUser -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surface
                },
                contentColor = when {
                    isError -> MaterialTheme.colorScheme.error
                    isUser -> MaterialTheme.colorScheme.onPrimary
                    else -> MaterialTheme.colorScheme.onSurface
                },
                border = if (isError)
                    androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                else null
            ) {
                Column(Modifier.padding(horizontal = 15.dp, vertical = 11.dp)) {
                    // Bloco da citação dentro do balão
                    if (!msg.quotedText.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isUser) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Box(
                                Modifier
                                    .width(3.dp)
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(LocalContentColor.current.copy(alpha = 0.55f))
                            )
                            Spacer(Modifier.width(9.dp))
                            Column {
                                if (!msg.quotedAuthor.isNullOrBlank()) {
                                    Text(
                                        msg.quotedAuthor,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Bold, fontSize = 12.5.sp
                                        ),
                                        color = LocalContentColor.current.copy(alpha = 0.75f)
                                    )
                                }
                                Text(
                                    msg.quotedText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LocalContentColor.current.copy(alpha = 0.88f),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    msg.attachments.forEach { att ->
                        if (att.isImage) {
                            val bitmap = remember(att.dataUrl) { decodeDataUrl(att.dataUrl!!) }
                            if (bitmap != null) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = att.name,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 260.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                    contentScale = ContentScale.FillWidth
                                )
                                Spacer(Modifier.height(8.dp))
                            } else {
                                AttachmentLabel(att)
                            }
                        } else {
                            AttachmentLabel(att)
                        }
                    }
                    if (msg.text.isNotEmpty()) {
                        val codeBg = MaterialTheme.colorScheme.surfaceVariant
                        // Texto selecionável: segurar e selecionar abre o menu
                        // Copiar / Citar trecho / Selecionar tudo.
                        CompositionLocalProvider(LocalTextToolbar provides toolbar) {
                            SelectionContainer {
                                Text(
                                    text = remember(msg.text, msg.highlights, codeBg) {
                                        applyHighlights(
                                            markdownToAnnotated(msg.text, codeBg),
                                            msg.highlights
                                        )
                                    },
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = (16f * fontScale).sp,
                                        lineHeight = (23f * fontScale).sp
                                    )
                                )
                            }
                        }
                    }
                    if (!msg.via.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            msg.via,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = LocalContentColor.current.copy(alpha = 0.65f)
                        )
                    }
                    if (onSaveToFolder != null && msg.role == "assistant" && msg.text.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(999.dp))
                                .clickable { onSaveToFolder(msg) }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Salvar na pasta", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp))
                        }
                    }
                }
            }
        }
    }

    // Ações da mensagem: ouvir/regenerar (IA), editar (você), apagar.
    if (onQuoteMessage != null && !isError) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isUser && onSpeakMessage != null && msg.text.isNotBlank()) {
                IconButton(onClick = { onSpeakMessage(msg) }, modifier = Modifier.size(34.dp)) {
                    Icon(
                        if (speaking) Icons.Filled.Stop else Icons.Filled.VolumeUp,
                        contentDescription = if (speaking) "Parar de ouvir" else "Ouvir resposta",
                        modifier = Modifier.size(19.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (!isUser && onRegenerateMessage != null) {
                IconButton(onClick = { onRegenerateMessage(msg) }, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Filled.Refresh,
                        contentDescription = "Regenerar resposta",
                        modifier = Modifier.size(19.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (isUser && onEditMessage != null && msg.text.isNotBlank()) {
                IconButton(onClick = { onEditMessage(msg) }, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Filled.Edit,
                        contentDescription = "Editar e reenviar",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (onDeleteMessage != null) {
                IconButton(onClick = { onDeleteMessage(msg) }, modifier = Modifier.size(34.dp)) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Apagar mensagem",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    // Player do YouTube em largura total da conversa (16:9, Shorts 9:16),
    // fora do balão para não ficar pequeno/espremido.
    youTubeVideos.forEach { video ->
        Spacer(Modifier.height(8.dp))
        YouTubeEmbed(video, Modifier.fillMaxWidth())
    }
    previewLinks.forEach { link ->
        Spacer(Modifier.height(8.dp))
        LinkPreviewCard(link, Modifier.fillMaxWidth())
    }

        // Menu flutuante da seleção (não rouba o foco, para não desfazer a seleção).
        if (toolbar.visible) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, with(density) { (-54).dp.roundToPx() }),
                onDismissRequest = { toolbar.hide() },
                properties = PopupProperties(focusable = false)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, MaterialTheme.colorScheme.outline
                    ),
                    shadowElevation = 6.dp
                ) {
                    if (toolbar.paletteVisible && onHighlightsChange != null) {
                        // Paleta do marca-texto: tocar numa cor marca (ou troca a cor);
                        // "Desmarcar" tira a marcação do trecho selecionado.
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                HIGHLIGHT_COLORS.forEach { (key, color) ->
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.outline,
                                                CircleShape
                                            )
                                            .clickable {
                                                val trecho = toolbar.selectedText()
                                                toolbar.hide()
                                                if (trecho.isNotEmpty()) {
                                                    val existing = msg.highlights.firstOrNull {
                                                        it.text == trecho
                                                    }
                                                    val updated = if (existing != null) {
                                                        // Já marcado: troca a cor.
                                                        msg.highlights.map {
                                                            if (it === existing) it.copy(color = key) else it
                                                        }
                                                    } else {
                                                        // Nova marcação; remove marcações
                                                        // totalmente dentro do novo trecho.
                                                        msg.highlights.filterNot {
                                                            trecho.contains(it.text)
                                                        } + TextHighlight(trecho, key)
                                                    }
                                                    onHighlightsChange(msg, updated)
                                                }
                                            }
                                    )
                                }
                            }
                            if (msg.highlights.isNotEmpty()) {
                                TextButton(onClick = {
                                    val trecho = toolbar.selectedText()
                                    toolbar.hide()
                                    if (trecho.isNotEmpty()) {
                                        val updated = msg.highlights.filterNot {
                                            it.text == trecho ||
                                                trecho.contains(it.text) ||
                                                it.text.contains(trecho)
                                        }
                                        if (updated.size != msg.highlights.size) {
                                            onHighlightsChange(msg, updated)
                                        }
                                    }
                                }) { Text("Desmarcar") }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { toolbar.copy() }) { Text("Copiar") }
                            if (onQuoteText != null && !isError) {
                                TextButton(onClick = { toolbar.quote() }) { Text("Citar trecho") }
                            }
                            if (onHighlightsChange != null) {
                                TextButton(onClick = { toolbar.showPalette() }) { Text("Marcar") }
                            }
                            TextButton(onClick = { toolbar.selectAll() }) { Text("Selecionar tudo") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttachSheet(
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onPick: (String) -> Unit,
    onPickDocuments: () -> Unit,
    onPickFolder: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                "Anexar",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AttachOption(Icons.Filled.PhotoCamera, "Câmera") { onCamera() }
                AttachOption(Icons.Filled.PhotoLibrary, "Fotos") { onPick("image/*") }
                AttachOption(Icons.Filled.Movie, "Vídeos") { onPick("video/*") }
            }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AttachOption(Icons.Filled.AudioFile, "Áudios") { onPick("audio/*") }
                AttachOption(Icons.Filled.Description, "Documentos") { onPickDocuments() }
                AttachOption(Icons.Filled.AttachFile, "Arquivos") { onPick("*/*") }
            }
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AttachOption(Icons.Filled.Folder, "Pasta") { onPickFolder() }
                Spacer(Modifier.width(96.dp))
                Spacer(Modifier.width(96.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Pasta: a IA lê o material dela e pode salvar arquivos gerados ali dentro. " +
                    "Dá para anexar várias pastas na mesma conversa.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun AttachOption(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(vertical = 8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(7.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun AttachmentLabel(att: Attachment) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Icon(
            if (att.mimeType.startsWith("image/")) Icons.Filled.Image else Icons.Filled.Description,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(7.dp))
        Text(att.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun AttachmentChip(att: Attachment, onRemove: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
            .padding(start = 8.dp, end = 4.dp, top = 5.dp, bottom = 5.dp)
    ) {
        if (att.isImage) {
            val bitmap = remember(att.dataUrl) { decodeDataUrl(att.dataUrl!!) }
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = att.name,
                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)),
                    contentScale = ContentScale.Crop
                )
            } else {
                Icon(Icons.Filled.Image, contentDescription = null)
            }
        } else {
            Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(
            att.name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 140.dp)
        )
        IconButton(onClick = onRemove, modifier = Modifier.size(30.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "Remover anexo", modifier = Modifier.size(15.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Composer(
    input: String,
    onInputChange: (String) -> Unit,
    agents: List<AgentType> = AGENTS,
    onAgentSelectorOpen: () -> Unit = {},
    agentId: String,
    onAgentChange: (String) -> Unit,
    provider: Provider,
    selectedModel: String,
    onModelChange: (String) -> Unit,
    customModel: String,
    onCustomModelChange: (String) -> Unit,
    webSearch: Boolean,
    onWebSearchChange: (Boolean) -> Unit,
    hasAttachments: Boolean,
    sending: Boolean,
    dictating: Boolean,
    onAttach: () -> Unit,
    onMic: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    quickPrompts: List<QuickPrompt> = emptyList(),
    onPromptPick: (QuickPrompt) -> Unit = {},
    compareEnabled: Boolean = false,
    onCompareClick: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                // Linha de cima: +, campo de texto, microfone e enviar/parar.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onAttach) {
                        Icon(Icons.Filled.Add, contentDescription = "Anexar arquivo", modifier = Modifier.size(28.dp))
                    }
                    TextField(
                        value = input,
                        onValueChange = onInputChange,
                        placeholder = { Text("Mensagem...") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp, max = 150.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent
                        ),
                        maxLines = 6
                    )
                    IconButton(
                        onClick = onMic,
                        modifier = if (dictating)
                            Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.error)
                        else Modifier
                    ) {
                        Icon(
                            Icons.Filled.Mic,
                            contentDescription = "Ditar por voz",
                            modifier = Modifier.size(27.dp),
                            tint = if (dictating) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    when {
                        sending -> {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(40.dp).clickable { onStop() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Stop, contentDescription = "Parar", modifier = Modifier.size(23.dp))
                                }
                            }
                        }
                        input.isNotBlank() || hasAttachments -> {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(40.dp).clickable { onSend() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Enviar", modifier = Modifier.size(24.dp))
                                }
                            }
                        }
                    }
                }
                // Linha de baixo: agente, modelo e Web (só ícone) numa linha só.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    SelectorChip(
                        icon = null,
                        label = agents.firstOrNull { it.id == agentId }?.name ?: "Agente",
                        marked = agents.any { it.id == agentId },
                        options = agents.map { it.id to it.name },
                        selectedId = agentId,
                        onSelect = onAgentChange,
                        onExpand = onAgentSelectorOpen,
                        modifier = Modifier.widthIn(min = 80.dp, max = 104.dp)
                    )
                    SelectorChip(
                        icon = Icons.Filled.Memory,
                        label = when {
                            selectedModel.isBlank() -> "Modelo"
                            selectedModel == CUSTOM_MODEL ->
                                customModel.trim().ifBlank { "Personalizado" }
                            else -> selectedModel
                        },
                        marked = selectedModel.isNotBlank(),
                        options = provider.models.map { it to it } +
                            (CUSTOM_MODEL to "Modelo personalizado..."),
                        selectedId = selectedModel,
                        onSelect = onModelChange,
                        modifier = Modifier.weight(1f).widthIn(min = 130.dp)
                    )
                    // Prompts prontos (atalho rápido)
                    var promptsOpen by remember { mutableStateOf(false) }
                    Box {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                .clickable { promptsOpen = true }
                        ) {
                            Icon(
                                Icons.Filled.Bolt,
                                contentDescription = "Prompts prontos",
                                modifier = Modifier.size(21.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = promptsOpen,
                            onDismissRequest = { promptsOpen = false }
                        ) {
                            if (quickPrompts.isEmpty()) {
                                DropdownMenuItem(
                                    text = {
                                        Text("Nenhum prompt ainda. Crie em Configurações > Prompts prontos.")
                                    },
                                    onClick = { promptsOpen = false }
                                )
                            }
                            quickPrompts.forEach { prompt ->
                                DropdownMenuItem(
                                    text = { Text(prompt.title.ifBlank { prompt.text.take(40) }) },
                                    onClick = {
                                        promptsOpen = false
                                        onPromptPick(prompt)
                                    }
                                )
                            }
                        }
                    }
                    // Comparar modelos
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (compareEnabled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(
                                if (compareEnabled) 1.5.dp else 1.dp,
                                if (compareEnabled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline,
                                CircleShape
                            )
                            .clickable { onCompareClick() }
                    ) {
                        Icon(
                            Icons.Filled.CompareArrows,
                            contentDescription = "Comparar modelos",
                            modifier = Modifier.size(21.dp),
                            tint = if (compareEnabled) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    // Busca na internet: só o globo, estado bem visível.
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (webSearch) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(
                                if (webSearch) 1.5.dp else 1.dp,
                                if (webSearch) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline,
                                CircleShape
                            )
                            .clickable { onWebSearchChange(!webSearch) }
                    ) {
                        Icon(
                            Icons.Filled.Language,
                            contentDescription = if (webSearch) "Desligar busca na internet" else "Ligar busca na internet",
                            modifier = Modifier.size(22.dp),
                            tint = if (webSearch) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (selectedModel == CUSTOM_MODEL) {
                    OutlinedTextField(
                        value = customModel,
                        onValueChange = onCustomModelChange,
                        placeholder = { Text("Nome do modelo personalizado") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectorChip(
    icon: ImageVector?,
    label: String,
    marked: Boolean = false,
    options: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    onExpand: () -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .background(
                    if (marked) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
                )
                .border(
                    if (marked) 1.5.dp else 1.dp,
                    if (marked) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline,
                    RoundedCornerShape(999.dp)
                )
                .clickable { onExpand(); expanded = true }
                .padding(start = 11.dp, end = 7.dp, top = 8.dp, bottom = 8.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp),
                    tint = if (marked) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(5.dp))
            }
            Text(
                label,
                color = if (marked) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).widthIn(min = 38.dp)
            )
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(20.dp),
                tint = if (marked) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (id, text) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text,
                            maxLines = 2,
                            fontWeight = if (id == selectedId) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    trailingIcon = if (id == selectedId) {
                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    } else null,
                    onClick = {
                        onSelect(id)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun CallOverlay(
    providerName: String,
    status: String,
    transcript: String,
    listening: Boolean,
    liveModel: String? = null,
    onLiveModelChange: ((String) -> Unit)? = null,
    onEnd: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(122.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        width = if (listening) 2.dp else 1.dp,
                        color = if (listening) Color(0xFF4ADE80) else MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.SmartToy, contentDescription = null, modifier = Modifier.size(56.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text(providerName, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                status,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Text(
                transcript,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.heightIn(min = 52.dp)
            )
            if (liveModel != null && onLiveModelChange != null) {
                Spacer(Modifier.height(18.dp))
                Text(
                    "Modelo de voz ao vivo",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GEMINI_LIVE_MODELS.chunked(2).forEach { rowModels ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowModels.forEach { model ->
                                val selected = model == liveModel
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(999.dp))
                                        .clickable { if (!selected) onLiveModelChange(model) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        model,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.SemiBold, fontSize = 13.sp
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
            Spacer(Modifier.height(26.dp))
            Surface(
                shape = CircleShape,
                color = Color(0xFFE03131),
                contentColor = Color.White,
                modifier = Modifier.size(70.dp).clickable { onEnd() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.CallEnd, contentDescription = "Encerrar chamada", modifier = Modifier.size(30.dp))
                }
            }
        }
    }
}

@Composable
private fun SidebarContent(
    tab: String,
    onTabChange: (String) -> Unit,
    conversations: List<Conversation>,
    activeConversationId: String?,
    onNewChat: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    store: Store,
    activeProviderId: String,
    keyVersion: Int,
    onKeyChanged: () -> Unit,
    onUseProvider: (String) -> Unit,
    personalizacaoTab: String,
    onPersonalizacaoTabChange: (String) -> Unit,
    fontId: String,
    onFontChange: (String) -> Unit,
    themeName: String,
    onThemeChange: (String) -> Unit,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit,
    showSettingsButton: Boolean = true,
    onOpenConversation: (String) -> Unit = {},
    saveFolderEnabled: Boolean = false,
    saveFolderName: String = "",
    onSaveFolderToggle: (Boolean) -> Unit = {},
    onSaveFolderChosen: (String, String) -> Unit = { _, _ -> },
    onPinConversation: (String) -> Unit = {},
    onRenameConversation: (String, String) -> Unit = { _, _ -> },
    onExportConversation: (Conversation, Boolean) -> Unit = { _, _ -> },
    fontScale: Float = 1f,
    onFontScaleChange: (Float) -> Unit = {},
    memoryText: String = "",
    onMemoryChange: (String) -> Unit = {},
    quickPrompts: List<QuickPrompt> = emptyList(),
    onPromptsChange: (List<QuickPrompt>) -> Unit = {},
    temperature: Float = 0.7f,
    onTemperatureChange: (Float) -> Unit = {},
    autoFallback: Boolean = true,
    onAutoFallbackChange: (Boolean) -> Unit = {},
    biometricLock: Boolean = false,
    onBiometricLockChange: (Boolean) -> Unit = {},
    notifyDone: Boolean = true,
    onNotifyDoneChange: (Boolean) -> Unit = {},
    usageJson: String = "",
    backupExport: () -> String = { "" },
    onRestoreBackup: (String) -> Boolean = { false }
) {
    Column(Modifier.fillMaxHeight()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(9.dp))
            Text("Chat", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Fechar barra lateral")
            }
        }

        if (tab != "conversas") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    when {
                        tab == "configuracoes" -> onClose()
                        tab == "personalizacao" && personalizacaoTab != "menu" ->
                            onPersonalizacaoTabChange("menu")
                        else -> onTabChange("configuracoes")
                    }
                }) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar"
                    )
                }
                Text(
                    when (tab) {
                        "provedores" -> "Provedores"
                        "personalizacao" -> when (personalizacaoTab) {
                            "fontes" -> "Fontes"
                            "temas" -> "Temas"
                            "letra" -> "Tamanho da letra"
                            else -> "Personalização"
                        }
                        "busca" -> "Busca no histórico"
                        "gemini" -> "Modelos gratuitos do Gemini"
                        "pasta" -> "Salvar conversas numa pasta"
                        "atualizacao" -> "Atualização"
                        "memoria" -> "Memória do app"
                        "prompts" -> "Prompts prontos"
                        "uso" -> "Uso de hoje"
                        "backup" -> "Backup e restauração"
                        "respostas" -> "Respostas"
                        "seguranca" -> "Segurança"
                        else -> "Configurações"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .navigationBarsPadding()
        ) {
            when (tab) {
                "conversas" -> {
                    Button(
                        onClick = onNewChat,
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Nova conversa")
                    }
                    Spacer(Modifier.height(12.dp))
                    var conversationQuery by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = conversationQuery,
                        onValueChange = { conversationQuery = it },
                        placeholder = { Text("Pesquisar nas conversas") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (conversationQuery.isNotEmpty()) {
                                IconButton(onClick = { conversationQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Limpar pesquisa")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(999.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    val query = normalizeForSearch(conversationQuery.trim())
                    val visibleConversations = conversations
                        .filter { conv ->
                            query.isBlank() ||
                                normalizeForSearch(conv.title).contains(query) ||
                                conv.messages.any {
                                    normalizeForSearch(it.text).contains(query)
                                }
                        }
                        .sortedWith(
                            compareByDescending<Conversation> { it.pinned }
                                .thenByDescending { it.updatedAt }
                        )
                    if (visibleConversations.isEmpty()) {
                        Text(
                            if (query.isBlank()) "Nenhuma conversa ainda."
                            else "Nenhuma conversa encontrada para \"${conversationQuery.trim()}\".",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)
                        )
                    }
                    var renamingConv by remember { mutableStateOf<Conversation?>(null) }
                    visibleConversations.forEach { conv ->
                        val selected = conv.id == activeConversationId
                        var menuOpen by remember(conv.id) { mutableStateOf(false) }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.surfaceVariant
                                    else Color.Transparent
                                )
                                .clickable { onSelectConversation(conv.id) }
                                .padding(start = 12.dp, end = 2.dp, top = 6.dp, bottom = 6.dp)
                        ) {
                            if (conv.pinned) {
                                Icon(
                                    Icons.Filled.PushPin,
                                    contentDescription = "Fixada",
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(7.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text(
                                    conv.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (conv.temporary) {
                                    Text(
                                        "Temporária — não salva",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Box {
                                IconButton(
                                    onClick = { menuOpen = true },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.MoreVert,
                                        contentDescription = "Opções da conversa",
                                        modifier = Modifier.size(19.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false }
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(if (conv.pinned) "Desafixar" else "Fixar no topo")
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Filled.PushPin, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onPinConversation(conv.id)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Renomear") },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Edit, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            renamingConv = conv
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Exportar em PDF") },
                                        leadingIcon = {
                                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onExportConversation(conv, true)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Exportar em texto") },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Share, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onExportConversation(conv, false)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Apagar conversa") },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Delete, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onDeleteConversation(conv.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    renamingConv?.let { conv ->
                        var newTitle by remember(conv.id) { mutableStateOf(conv.title) }
                        AlertDialog(
                            onDismissRequest = { renamingConv = null },
                            title = { Text("Renomear conversa") },
                            text = {
                                OutlinedTextField(
                                    value = newTitle,
                                    onValueChange = { newTitle = it },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(13.dp)
                                )
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        renamingConv = null
                                        if (newTitle.isNotBlank()) {
                                            onRenameConversation(conv.id, newTitle.trim())
                                        }
                                    },
                                    enabled = newTitle.isNotBlank()
                                ) { Text("Salvar") }
                            },
                            dismissButton = {
                                TextButton(onClick = { renamingConv = null }) {
                                    Text("Cancelar")
                                }
                            }
                        )
                    }
                }

                "configuracoes" -> {
                    SidebarTab(
                        label = "Provedores", icon = Icons.Filled.VpnKey,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("provedores") }
                    Spacer(Modifier.height(8.dp))
                    SidebarTab(
                        label = "Personalização", icon = Icons.Filled.Tune,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("personalizacao") }
                    SidebarTab(
                        label = "Busca no histórico", icon = Icons.Filled.Search,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("busca") }
                    Spacer(Modifier.height(8.dp))
                    SidebarTab(
                        label = "Modelos gratuitos do Gemini", icon = Icons.Filled.AutoAwesome,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("gemini") }
                    Spacer(Modifier.height(8.dp))
                    SidebarTab(
                        label = "Salvar conversas numa pasta", icon = Icons.Filled.Folder,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("pasta") }
                    Spacer(Modifier.height(8.dp))
                    SidebarTab(
                        label = "Atualização", icon = Icons.Filled.SystemUpdate,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("atualizacao") }
                    SidebarTab(
                        label = "Memória do app", icon = Icons.Filled.Psychology,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("memoria") }
                    SidebarTab(
                        label = "Prompts prontos", icon = Icons.Filled.Bolt,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("prompts") }
                    SidebarTab(
                        label = "Uso de hoje", icon = Icons.Filled.BarChart,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("uso") }
                    SidebarTab(
                        label = "Respostas", icon = Icons.Filled.Thermostat,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("respostas") }
                    SidebarTab(
                        label = "Backup e restauração", icon = Icons.Filled.Backup,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("backup") }
                    SidebarTab(
                        label = "Segurança", icon = Icons.Filled.Fingerprint,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("seguranca") }
                }

                "memoria" -> {
                    MemorySection(memoryText, onMemoryChange)
                }

                "prompts" -> {
                    PromptsSection(quickPrompts, onPromptsChange)
                }

                "uso" -> {
                    UsageSection(usageJson)
                }

                "respostas" -> {
                    AnswersSection(
                        temperature, onTemperatureChange,
                        autoFallback, onAutoFallbackChange,
                        notifyDone, onNotifyDoneChange
                    )
                }

                "backup" -> {
                    BackupSection(backupExport, onRestoreBackup)
                }

                "seguranca" -> {
                    SecuritySection(biometricLock, onBiometricLockChange)
                }

                "pasta" -> {
                    SaveFolderSection(
                        enabled = saveFolderEnabled,
                        folderName = saveFolderName,
                        onToggle = onSaveFolderToggle,
                        onChosen = onSaveFolderChosen
                    )
                }

                "atualizacao" -> {
                    UpdateSection()
                }

                "gemini" -> {
                    GeminiFreeModelsSection(store = store, keyVersion = keyVersion)
                }

                "busca" -> {
                    SemanticSearchSection(
                        store = store,
                        conversations = conversations,
                        onOpenConversation = onOpenConversation
                    )
                }

                "provedores" -> {
                    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
                        Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Suas chaves ficam criptografadas só neste aparelho. " +
                                "Elas nunca são enviadas para nenhum servidor além do próprio provedor escolhido, " +
                                "e não ficam no código do aplicativo.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    var expandedProviderId by remember { mutableStateOf<String?>(null) }
                    var providerQuery by remember { mutableStateOf("") }
                    OutlinedTextField(
                        value = providerQuery,
                        onValueChange = { providerQuery = it },
                        placeholder = { Text("Pesquisar provedor") },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (providerQuery.isNotEmpty()) {
                                IconButton(onClick = { providerQuery = "" }) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Limpar pesquisa"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(999.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    val filteredProviders = PROVIDERS.filter { provider ->
                        providerQuery.isBlank() ||
                            normalizeForSearch(provider.name)
                                .contains(normalizeForSearch(providerQuery.trim()))
                    }
                    if (filteredProviders.isEmpty()) {
                        Text(
                            "Nenhum provedor encontrado para \"${providerQuery.trim()}\".",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)
                        )
                    }
                    filteredProviders.forEach { provider ->
                        ProviderCard(
                            provider = provider,
                            store = store,
                            isActive = provider.id == activeProviderId,
                            keyVersion = keyVersion,
                            onKeyChanged = onKeyChanged,
                            onUse = { onUseProvider(provider.id) },
                            expanded = expandedProviderId == provider.id,
                            onToggleExpand = {
                                expandedProviderId =
                                    if (expandedProviderId == provider.id) null else provider.id
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }

                else -> {
                    when (personalizacaoTab) {
                        "fontes" -> {
                            Text(
                                "Escolha a fonte das mensagens e da interface.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(8.dp))
                            FONTS.forEach { font ->
                                val selected = font.id == fontId
                                val family = rememberFontFamily(font.id)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onFontChange(font.id) }
                                        .padding(horizontal = 6.dp, vertical = 11.dp)
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            font.name,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontFamily = family,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        )
                                        Text(
                                            "Olá! Assim ficam suas mensagens.",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontFamily = family
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (selected) {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = "Selecionada",
                                            tint = Color(0xFF4ADE80)
                                        )
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                            }
                        }
                        "temas" -> {
                            Text(
                                "Escolha o tema do aplicativo.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                ThemeCard(
                                    label = "Preto", icon = Icons.Filled.DarkMode,
                                    previewBg = Color.Black, previewFg = Color.White,
                                    selected = themeName == "preto",
                                    modifier = Modifier.weight(1f)
                                ) { onThemeChange("preto") }
                                ThemeCard(
                                    label = "Branco", icon = Icons.Filled.LightMode,
                                    previewBg = Color.White, previewFg = Color(0xFF111114),
                                    selected = themeName == "branco",
                                    modifier = Modifier.weight(1f)
                                ) { onThemeChange("branco") }
                            }
                        }
                        "letra" -> {
                            Text(
                                "Tamanho da letra das mensagens da conversa.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                "Olá! Assim fica o tamanho das mensagens.",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = (16f * fontScale).sp,
                                    lineHeight = (23f * fontScale).sp
                                )
                            )
                            Spacer(Modifier.height(16.dp))
                            Slider(
                                value = fontScale,
                                onValueChange = { onFontScaleChange(it) },
                                valueRange = 0.8f..1.5f,
                                steps = 13
                            )
                            Row(Modifier.fillMaxWidth()) {
                                Text(
                                    "Menor",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "${(fontScale * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    "Maior",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        else -> {
                            SidebarTab(
                                label = "Fontes", icon = Icons.Filled.TextFields,
                                selected = false, modifier = Modifier.fillMaxWidth()
                            ) { onPersonalizacaoTabChange("fontes") }
                            SidebarTab(
                                label = "Temas", icon = Icons.Filled.DarkMode,
                                selected = false, modifier = Modifier.fillMaxWidth()
                            ) { onPersonalizacaoTabChange("temas") }
                            SidebarTab(
                                label = "Tamanho da letra", icon = Icons.Filled.FormatSize,
                                selected = false, modifier = Modifier.fillMaxWidth()
                            ) { onPersonalizacaoTabChange("letra") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        if (showSettingsButton) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 12.dp)
            ) {
                SidebarTab(
                    label = "Configurações", icon = Icons.Filled.Settings,
                    selected = false, modifier = Modifier.fillMaxWidth()
                ) { onOpenSettings() }
            }
        }
    }
}

@Composable
private fun SaveFolderSection(
    enabled: Boolean,
    folderName: String,
    onToggle: (Boolean) -> Unit,
    onChosen: (String, String) -> Unit
) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            Folders.takePersistable(context, uri)
            onChosen(uri.toString(), Folders.folderName(context, uri))
        }
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Salvar conversas numa pasta", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (folderName.isNotBlank()) "Pasta: $folderName"
                    else "Nenhuma pasta escolhida",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = { on ->
                    if (on && folderName.isBlank()) picker.launch(null) else onToggle(on)
                }
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Ligado, cada conversa vira uma nota .md na subpasta \"Conversas IA\" " +
                "(uma por conversa, com resumo, propriedades e tag #conversa-ia), " +
                "atualizada a cada mensagem — funciona com o cofre do Obsidian ou " +
                "qualquer pasta, e a IA lê a pasta como contexto. Apagar a conversa " +
                "no app apaga a nota junto. Desligar só para de salvar; as notas ficam.\n\n" +
                "Agentes seus: crie notas .md na subpasta \"Agentes\" dessa pasta — " +
                "cada nota vira um agente no seletor (o nome do arquivo é o nome " +
                "do agente e o conteúdo é a instrução que ele segue).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { picker.launch(null) },
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Text(if (folderName.isBlank()) "Escolher pasta" else "Trocar pasta")
        }
    }
}

@Composable
private fun UpdateSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val installed = remember { Updater.installedVersion(context) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var installing by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(-1f) }
    var available by remember { mutableStateOf<Updater.ReleaseInfo?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var downloadedApk by remember { mutableStateOf<java.io.File?>(null) }

    // Confere o APK e instala via PackageInstaller; qualquer falha vira
    // mensagem clara na tela (nunca falha calado).
    fun inspectAndInstall(apk: java.io.File) {
        when (val check = Updater.inspectApk(context, apk)) {
            is Updater.ApkCheck.Problem -> {
                status = check.message
                if (check.redownload) downloadedApk = null
            }
            Updater.ApkCheck.Ok -> {
                installing = true
                status = "Abrindo o instalador do Android..."
                scope.launch {
                    withContext(Dispatchers.IO) {
                        Updater.install(context, apk) { ok, message ->
                            scope.launch {
                                installing = false
                                status = message
                                if (!ok) {
                                    // Mantém o arquivo baixado para tentar de novo
                                    // sem baixar outra vez (se ele continuar válido).
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Atualização", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Versão atual: $installed",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (status != null) {
            Spacer(Modifier.height(10.dp))
            Text(status!!, style = MaterialTheme.typography.bodyMedium)
        }
        if (downloading) {
            Spacer(Modifier.height(12.dp))
            if (progress >= 0f) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Baixando atualização... ${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Text(
                    "Baixando atualização...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        val release = available
        if (release != null && !downloading) {
            Button(
                onClick = {
                    if (!Updater.canInstall(context)) {
                        status = "Permita instalar aplicativos por este app na tela que vai abrir, " +
                            "depois volte aqui e toque em Baixar e instalar de novo."
                        try {
                            Updater.openInstallPermissionSettings(context)
                        } catch (e: Exception) {
                            status = "Não consegui abrir a tela de permissão. Vá em " +
                                "Configurações do Android > Aplicativos > Chat > " +
                                "Instalar aplicativos desconhecidos e permita."
                        }
                    } else {
                        val existing = downloadedApk
                        if (existing != null && existing.exists()) {
                            inspectAndInstall(existing)
                        } else {
                            downloading = true
                            progress = -1f
                            status = null
                            scope.launch {
                                try {
                                    val apk = withContext(Dispatchers.IO) {
                                        Updater.download(context, release) { p ->
                                            scope.launch { progress = p }
                                        }
                                    }
                                    downloadedApk = apk
                                    downloading = false
                                    status = "Download concluído. Conferindo o arquivo..."
                                    inspectAndInstall(apk)
                                } catch (e: Exception) {
                                    downloading = false
                                    downloadedApk = null
                                    status = e.message
                                        ?: "Não consegui baixar a atualização. Confira sua internet e tente de novo."
                                }
                            }
                        }
                    }
                },
                enabled = !installing,
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                Text(
                    if (installing) "Instalando..."
                    else if (downloadedApk != null) "Instalar a versão ${release.version}"
                    else "Baixar e instalar a versão ${release.version}"
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        OutlinedButton(
            onClick = {
                checking = true
                status = null
                scope.launch {
                    val result = withContext(Dispatchers.IO) { Updater.check(context) }
                    checking = false
                    when (result) {
                        is Updater.CheckResult.UpdateAvailable -> {
                            available = result.release
                            downloadedApk = null
                            status = "Há uma versão nova: ${result.release.version} " +
                                "(você está na $installed)."
                        }
                        is Updater.CheckResult.UpToDate -> {
                            available = null
                            status = "Você já está na versão mais nova ($installed)."
                        }
                        is Updater.CheckResult.Error -> status = result.message
                    }
                }
            },
            enabled = !checking && !downloading && !installing,
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            if (checking) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Verificando...")
            } else {
                Text("Verificar atualização")
            }
        }
    }
}

@Composable
private fun SidebarTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    // Padrão único das Configurações (pedido do usuário): linha simples
    // ícone + nome direto no fundo, SEM bloco/cartão, sem fundo nem borda.
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick() }
                .padding(horizontal = 6.dp, vertical = 13.dp)
        ) {
            Icon(
                icon, contentDescription = null, modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.width(13.dp))
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold, fontSize = 17.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                Icons.Filled.ChevronRight, contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    }
}

@Composable
private fun SubTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary
    else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(vertical = 9.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = fg)
        Spacer(Modifier.width(7.dp))
        Text(
            label, color = fg,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.SemiBold, fontSize = 16.sp
            )
        )
    }
}

@Composable
private fun ThemeCard(
    label: String,
    icon: ImageVector,
    previewBg: Color,
    previewFg: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clickable { onClick() }
            .padding(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(previewBg)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = previewFg, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                )
            )
            if (selected) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Filled.Check, contentDescription = "Selecionado",
                    tint = Color(0xFF4ADE80), modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** Minúsculas e sem acentos, para pesquisar sem se preocupar com isso. */
private fun normalizeForSearch(text: String): String =
    java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")

@Composable
private fun ProviderCard(
    provider: Provider,
    store: Store,
    isActive: Boolean,
    keyVersion: Int,
    onKeyChanged: () -> Unit,
    onUse: () -> Unit,
    expanded: Boolean = false,
    onToggleExpand: () -> Unit = {}
) {
    val context = LocalContext.current
    @Suppress("UNUSED_EXPRESSION") keyVersion
    val savedKey = store.getKey(provider.id)
    var keyInput by remember(provider.id, savedKey) { mutableStateOf(savedKey.orEmpty()) }
    var extraInput by remember(provider.id) { mutableStateOf(store.getExtra(provider.id).orEmpty()) }
    var showKey by remember(provider.id) { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = if (expanded) 12.dp else 8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onToggleExpand() }
                    .padding(vertical = 2.dp)
            ) {
                Text(
                    provider.name,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                if (isActive) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Check, contentDescription = null,
                            modifier = Modifier.size(16.dp), tint = Color(0xFF4ADE80)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Em uso", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.width(10.dp))
                }
                val saved = !savedKey.isNullOrBlank()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Box(
                        Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (saved) Color(0xFF4ADE80)
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (saved) "Chave salva" else "Sem chave",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 11.5.sp, fontWeight = FontWeight.Bold
                        ),
                        color = if (saved) Color(0xFF4ADE80)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(6.dp))
                Icon(
                    if (expanded) Icons.Filled.KeyboardArrowUp
                    else Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (expanded) "Recolher" else "Expandir",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (expanded) {
            Spacer(Modifier.height(6.dp))
            Text(
                provider.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(provider.keyUrl)))
                },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) {
                Text(provider.keyLabel, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp))
            }

            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it },
                placeholder = { Text("Cole sua chave de API") },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None
                else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showKey) "Esconder chave" else "Mostrar chave"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(13.dp)
            )

            if (provider.extraFieldLabel != null) {
                Spacer(Modifier.height(9.dp))
                OutlinedTextField(
                    value = extraInput,
                    onValueChange = { extraInput = it },
                    label = { Text(provider.extraFieldLabel) },
                    placeholder = { Text(provider.extraFieldPlaceholder ?: "") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(13.dp)
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        if (keyInput.isBlank()) {
                            Toast.makeText(context, "Cole a chave antes de salvar.", Toast.LENGTH_SHORT).show()
                        } else {
                            store.setKey(provider.id, keyInput)
                            if (provider.extraFieldLabel != null) store.setExtra(provider.id, extraInput)
                            onKeyChanged()
                            Toast.makeText(
                                context,
                                "Chave do ${provider.name} salva neste aparelho.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors()
                ) { Text("Salvar") }

                if (!savedKey.isNullOrBlank()) {
                    OutlinedButton(onClick = {
                        store.removeKey(provider.id)
                        keyInput = ""
                        onKeyChanged()
                        Toast.makeText(context, "Chave removida.", Toast.LENGTH_SHORT).show()
                    }) { Text("Remover") }
                }

                Spacer(Modifier.weight(1f))

                if (isActive) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Check, contentDescription = null,
                            modifier = Modifier.size(17.dp), tint = Color(0xFF4ADE80)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text("Em uso", style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    TextButton(onClick = onUse) { Text("Usar este") }
                }
            }
            }
        }
    }
}

// ---- Anexos: leitura de arquivo escolhido ----
private fun readAttachment(context: android.content.Context, uri: Uri): Attachment? {
    return try {
        val resolver = context.contentResolver
        var mime = resolver.getType(uri) ?: "application/octet-stream"
        var name = "arquivo"
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) name = cursor.getString(idx) ?: name
        }
        if (mime == "application/octet-stream") {
            val lower = (name + uri.toString()).lowercase()
            mime = when {
                lower.endsWith(".jpg") || lower.endsWith(".jpeg") -> "image/jpeg"
                lower.endsWith(".png") -> "image/png"
                else -> mime
            }
            if (name == "arquivo" && mime == "image/jpeg") name = "foto.jpg"
        }
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        when {
            mime.startsWith("image/") -> {
                if (bytes.size > 4_500_000) return null
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                Attachment(name = name, mimeType = mime, dataUrl = "data:$mime;base64,$b64")
            }
            mime.startsWith("text/") || name.endsWith(".md") || name.endsWith(".json") ||
                name.endsWith(".csv") || name.endsWith(".log") -> {
                Attachment(
                    name = name,
                    mimeType = mime,
                    textContent = String(bytes, Charsets.UTF_8).take(60_000)
                )
            }
            else -> Attachment(name = name, mimeType = mime)
        }
    } catch (_: Exception) {
        null
    }
}

private fun decodeDataUrl(dataUrl: String): android.graphics.Bitmap? {
    return try {
        val b64 = dataUrl.substringAfter("base64,", "")
        if (b64.isBlank()) return null
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } catch (_: Exception) {
        null
    }
}

/** Modelos gratuitos do Gemini além do texto + teste simples do Decision. */
@Composable
private fun GeminiFreeModelsSection(store: Store, keyVersion: Int) {
    val scope = rememberCoroutineScope()
    @Suppress("UNUSED_EXPRESSION") keyVersion
    val hasGeminiKey = !store.getKey("gemini").isNullOrBlank()
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                "Modelos gratuitos do Gemini",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold, fontSize = 17.sp
                )
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Além dos modelos de texto do seletor Modelo, com a chave do Gemini o app usa:\n" +
                "• Voz ao vivo na chamada: ${GEMINI_LIVE_MODELS.joinToString(", ")}\n" +
                "• Texto pra fala: ${GEMINI_TTS_MODELS.joinToString(", ")}\n" +
                "• Transcrição do microfone: ${GEMINI_TRANSCRIBE_MODELS.joinToString(", ")}\n" +
                "• Embeddings na busca no histórico: ${GEMINI_EMBEDDING_MODELS.joinToString(", ")}\n" +
                "• Decision: ${GEMINI_DECISION_MODELS.joinToString(", ")}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!hasGeminiKey) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Salve a chave do Google Gemini em Provedores para usar esses modelos.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        if (testResult != null) {
            Spacer(Modifier.height(10.dp))
            Text(testResult!!, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = {
                val key = store.getKey("gemini")
                if (key.isNullOrBlank()) {
                    testResult = "Salve a chave do Google Gemini em Provedores primeiro."
                } else {
                    testing = true
                    testResult = null
                    scope.launch {
                        testResult = try {
                            withContext(Dispatchers.IO) {
                                GeminiApi.decisionTest(key, "O céu é azul? Responda sim ou não.")
                            }
                        } catch (e: Exception) {
                            e.message ?: "Não consegui testar os modelos Decision."
                        }
                        testing = false
                    }
                }
            },
            enabled = !testing,
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            if (testing) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Testando...", fontSize = 16.sp)
            } else {
                Text("Testar modelo Decision", fontSize = 16.sp)
            }
        }
    }
}

/**
 * Busca semântica no histórico usando embeddings gratuitos do Gemini:
 * compara o sentido da busca com o das conversas salvas.
 */
@Composable
private fun SemanticSearchSection(
    store: Store,
    conversations: List<Conversation>,
    onOpenConversation: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<Pair<Conversation, Double>>>(emptyList()) }

    Text(
        "Busque pelo sentido, não só pela palavra exata. Usa os embeddings gratuitos " +
            "do Gemini (${GEMINI_EMBEDDING_MODELS.joinToString(" / ")}) com a sua chave salva.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("Ex.: conversa sobre receitas") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(13.dp)
    )
    Spacer(Modifier.height(10.dp))
    Button(
        onClick = {
            val key = store.getKey("gemini")
            when {
                key.isNullOrBlank() ->
                    status = "Salve a chave do Google Gemini em Configurações → Provedores para buscar."
                query.isBlank() -> status = "Digite o que você quer encontrar."
                conversations.isEmpty() -> status = "Ainda não há conversas salvas."
                else -> {
                    searching = true
                    status = null
                    results = emptyList()
                    scope.launch {
                        try {
                            val scored = withContext(Dispatchers.IO) {
                                val queryVec = GeminiApi.embed(key, query)
                                conversations.mapNotNull { conv ->
                                    val text = (conv.title + "\n" + conv.messages
                                        .filter { it.role != "error" }
                                        .joinToString("\n") { it.text }).take(6000)
                                    if (text.isBlank()) null
                                    else conv to GeminiApi.cosine(queryVec, GeminiApi.embed(key, text))
                                }.sortedByDescending { it.second }.take(8)
                            }
                            results = scored
                            status = if (scored.isEmpty()) "Nada encontrado." else null
                        } catch (e: Exception) {
                            status = e.message ?: "Não consegui buscar agora. Tente de novo."
                        }
                        searching = false
                    }
                }
            }
        },
        enabled = !searching,
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) {
        if (searching) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
            Text("Buscando...", fontSize = 16.sp)
        } else {
            Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Buscar no histórico", fontSize = 16.sp)
        }
    }
    if (status != null) {
        Spacer(Modifier.height(10.dp))
        Text(status!!, style = MaterialTheme.typography.bodyMedium)
    }
    results.forEach { (conv, score) ->
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                .clickable { onOpenConversation(conv.id) }
                .padding(horizontal = 14.dp, vertical = 11.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    conv.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold, fontSize = 16.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    conv.messages.lastOrNull { it.role != "error" }?.text.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                "${(score * 100).toInt()}%",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFF4ADE80)
            )
        }
    }
}

// ---- Páginas novas de Configurações (v1.8), padrão sem bloco ----

@Composable
private fun MemorySection(memoryText: String, onMemoryChange: (String) -> Unit) {
    var draft by remember(memoryText) { mutableStateOf(memoryText) }
    val context = LocalContext.current
    Text(
        "Escreva o que a IA deve sempre lembrar de você (nome, preferências, " +
            "projetos...). Isso vai junto de toda conversa, em qualquer provedor.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(14.dp))
    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it },
        placeholder = { Text("Ex.: Meu nome é... Eu gosto de respostas curtas...") },
        modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp),
        shape = RoundedCornerShape(14.dp)
    )
    Spacer(Modifier.height(12.dp))
    Button(
        onClick = {
            onMemoryChange(draft)
            Toast.makeText(context, "Memória salva.", Toast.LENGTH_SHORT).show()
        },
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) { Text("Salvar memória") }
    if (memoryText.isNotBlank()) {
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                draft = ""
                onMemoryChange("")
            },
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) { Text("Apagar memória") }
    }
}

@Composable
private fun PromptsSection(
    quickPrompts: List<QuickPrompt>,
    onPromptsChange: (List<QuickPrompt>) -> Unit
) {
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    Text(
        "Atalhos que você cria (ex.: \"Resume isso\", \"Traduz para inglês\"). " +
            "Na conversa, toque no raio ao lado do globo para usar.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(12.dp))
    if (quickPrompts.isEmpty()) {
        Text(
            "Nenhum prompt ainda.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(12.dp))
    }
    quickPrompts.forEachIndexed { index, prompt ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 9.dp)
        ) {
            Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(21.dp))
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    prompt.title.ifBlank { prompt.text.take(40) },
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    prompt.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = {
                editingIndex = index
                showEditor = true
            }) {
                Icon(Icons.Filled.Edit, contentDescription = "Editar prompt", modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = {
                onPromptsChange(quickPrompts.filterIndexed { i, _ -> i != index })
            }) {
                Icon(Icons.Filled.Delete, contentDescription = "Apagar prompt", modifier = Modifier.size(19.dp))
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    }
    Spacer(Modifier.height(14.dp))
    Button(
        onClick = {
            editingIndex = null
            showEditor = true
        },
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Novo prompt")
    }
    if (showEditor) {
        val existing = editingIndex?.let { quickPrompts.getOrNull(it) }
        var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
        var text by remember(existing) { mutableStateOf(existing?.text.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (existing == null) "Novo prompt" else "Editar prompt") },
            text = {
                Column {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Nome do atalho") },
                        placeholder = { Text("Ex.: Resumir") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Texto do prompt") },
                        placeholder = { Text("Ex.: Resuma o texto a seguir em tópicos curtos:") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
                        shape = RoundedCornerShape(13.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val prompt = QuickPrompt(title.trim(), text.trim())
                        val updated = if (editingIndex == null) {
                            quickPrompts + prompt
                        } else {
                            quickPrompts.mapIndexed { i, p ->
                                if (i == editingIndex) prompt else p
                            }
                        }
                        onPromptsChange(updated)
                        showEditor = false
                    },
                    enabled = text.isNotBlank()
                ) { Text("Salvar") }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun UsageSection(usageJson: String) {
    val today = usageToday(usageJson)
    Text(
        "Mensagens enviadas hoje por provedor (contagem deste aparelho, " +
            "para acompanhar a cota gratuita).",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(12.dp))
    PROVIDERS.forEach { provider ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 11.dp)
        ) {
            Text(
                provider.name,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            Text(
                "${today[provider.id] ?: 0}",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold)
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "Total de hoje: ${today.values.sum()} mensagens.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun AnswersSection(
    temperature: Float,
    onTemperatureChange: (Float) -> Unit,
    autoFallback: Boolean,
    onAutoFallbackChange: (Boolean) -> Unit,
    notifyDone: Boolean,
    onNotifyDoneChange: (Boolean) -> Unit
) {
    Text(
        "Criatividade (temperatura)",
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
    )
    Spacer(Modifier.height(4.dp))
    Text(
        "Baixa: respostas mais certas e previsíveis. Alta: mais criativas e variadas.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(10.dp))
    Slider(
        value = temperature,
        onValueChange = { onTemperatureChange(it) },
        valueRange = 0f..1.5f,
        steps = 14
    )
    Row(Modifier.fillMaxWidth()) {
        Text(
            "Mais certa",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            String.format(java.util.Locale("pt", "BR"), "%.1f", temperature),
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            "Mais criativa",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
    Spacer(Modifier.height(20.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
    ) {
        Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(23.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Trocar de provedor automaticamente",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                "Se a cota estourar (erro 429), tenta o próximo provedor com " +
                    "chave salva e mostra na conversa quem respondeu.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = autoFallback, onCheckedChange = onAutoFallbackChange)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
    ) {
        Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(23.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Notificar quando a resposta terminar",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                "Se você sair do app enquanto a IA responde, chega uma notificação.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = notifyDone, onCheckedChange = onNotifyDoneChange)
    }
}

@Composable
private fun BackupSection(
    backupExport: () -> String,
    onRestoreBackup: (String) -> Boolean
) {
    val context = LocalContext.current
    val createLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(backupExport().toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "Backup salvo.", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(context, "Não consegui salvar o backup.", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val openLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val json = try {
                context.contentResolver.openInputStream(uri)?.use {
                    it.readBytes().toString(Charsets.UTF_8)
                }.orEmpty()
            } catch (_: Exception) {
                ""
            }
            val ok = json.isNotBlank() && onRestoreBackup(json)
            Toast.makeText(
                context,
                if (ok) "Backup restaurado: chaves, conversas e preferências de volta."
                else "Esse arquivo não é um backup válido do Chat.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            "O arquivo de backup contém suas chaves de API. Guarde num lugar " +
                "seguro e não compartilhe com ninguém.",
            style = MaterialTheme.typography.bodyMedium
        )
    }
    Spacer(Modifier.height(14.dp))
    Text(
        "O backup guarda chaves, conversas e preferências. Serve para trocar " +
            "de celular ou recuperar tudo se desinstalar o app. Restaurar " +
            "substitui as conversas e preferências atuais pelas do arquivo.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(16.dp))
    Button(
        onClick = { createLauncher.launch("chat-backup.json") },
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) { Text("Fazer backup") }
    Spacer(Modifier.height(10.dp))
    OutlinedButton(
        onClick = { openLauncher.launch(arrayOf("application/json", "*/*")) },
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) { Text("Restaurar backup") }
}

@Composable
private fun SecuritySection(
    biometricLock: Boolean,
    onBiometricLockChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? MainActivity
    val canUse = remember { activity?.canUseBiometric() == true }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
    ) {
        Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Bloquear com digital ao abrir",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                if (canUse) {
                    "Ao abrir o app, pede sua digital (ou o PIN do aparelho)."
                } else {
                    "Este aparelho não tem digital/PIN utilizável agora; o " +
                        "bloqueio não vai travar você fora do app."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = biometricLock,
            onCheckedChange = { on ->
                if (on && canUse) {
                    // Confirma a digital antes de ligar, para não travar ninguém.
                    activity?.authenticateBiometric { ok ->
                        if (ok) onBiometricLockChange(true)
                        else Toast.makeText(
                            context,
                            "Não confirmei sua digital; bloqueio continua desligado.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } else {
                    onBiometricLockChange(on)
                }
            }
        )
    }
}
