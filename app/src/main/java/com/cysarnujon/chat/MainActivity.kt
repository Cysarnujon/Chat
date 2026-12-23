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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.cysarnujon.chat.data.Attachment
import com.cysarnujon.chat.data.ChatMessage
import com.cysarnujon.chat.data.Conversation
import com.cysarnujon.chat.data.FONTS
import com.cysarnujon.chat.data.PROVIDERS
import com.cysarnujon.chat.data.Provider
import com.cysarnujon.chat.data.Store
import com.cysarnujon.chat.data.conversationsFromJson
import com.cysarnujon.chat.data.conversationsToJson
import com.cysarnujon.chat.net.ChatApi
import com.cysarnujon.chat.net.StreamEvent
import com.cysarnujon.chat.ui.ChatTheme
import com.cysarnujon.chat.ui.markdownToAnnotated
import com.cysarnujon.chat.ui.rememberFontFamily
import com.cysarnujon.chat.voice.VoiceRecognizer
import com.cysarnujon.chat.voice.VoiceSpeaker
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ChatApp() }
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
    var agentId by remember { mutableStateOf("conversa") }
    var fontId by remember { mutableStateOf("bricolage") }
    var themeName by remember { mutableStateOf("preto") }
    var modelByProvider by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var customModelByProvider by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var keyVersion by remember { mutableStateOf(0) } // força reler chaves salvas

    val conversations = remember { mutableStateListOf<Conversation>() }
    var activeConversationId by remember { mutableStateOf<String?>(null) }
    var messagesVersion by remember { mutableStateOf(0) }

    var input by remember { mutableStateOf("") }
    val pendingAttachments = remember { mutableStateListOf<Attachment>() }
    var sending by remember { mutableStateOf(false) }
    var streamingText by remember { mutableStateOf("") }
    var sendJob by remember { mutableStateOf<Job?>(null) }

    var sidebarTab by remember { mutableStateOf("conversas") }
    var personalizacaoTab by remember { mutableStateOf("fontes") }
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

    fun activeConversation(): Conversation? =
        conversations.firstOrNull { it.id == activeConversationId }

    fun ensureConversation(): Conversation {
        activeConversation()?.let { return it }
        val conv = Conversation()
        conversations.add(0, conv)
        activeConversationId = conv.id
        return conv
    }

    fun persistConversations() {
        val json = conversationsToJson(conversations.toList())
        scope.launch { store.setConversations(json) }
    }

    val provider: Provider = PROVIDERS.firstOrNull { it.id == providerId } ?: PROVIDERS.first()
    val agent = AGENTS.firstOrNull { it.id == agentId } ?: AGENTS.first()
    val selectedModel = modelByProvider[provider.id] ?: provider.models.first()
    val effectiveModel = if (selectedModel == CUSTOM_MODEL)
        customModelByProvider[provider.id].orEmpty().trim() else selectedModel

    // Carrega preferências e histórico uma vez.
    LaunchedEffect(Unit) {
        val prefs = store.prefs.first()
        providerId = prefs.providerId
        agentId = prefs.agentId
        fontId = prefs.fontId
        themeName = prefs.theme
        modelByProvider = prefs.models
        customModelByProvider = prefs.customModels
        conversations.clear()
        conversations.addAll(conversationsFromJson(prefs.conversationsJson))
        activeConversationId = conversations.firstOrNull()?.id
        loaded = true
    }

    fun addErrorMessage(text: String) {
        val conv = ensureConversation()
        conv.messages.add(ChatMessage(role = "error", text = text))
        conv.updatedAt = System.currentTimeMillis()
        messagesVersion++
        persistConversations()
    }

    fun sendMessage(
        text: String,
        attachments: List<Attachment>,
        onAssistantDone: ((String) -> Unit)? = null
    ) {
        val trimmed = text.trim()
        if ((trimmed.isEmpty() && attachments.isEmpty()) || sending) return

        // keyVersion lido para recompor quando a chave muda
        @Suppress("UNUSED_EXPRESSION") keyVersion
        val apiKey = store.getKey(provider.id)
        if (apiKey.isNullOrBlank()) {
            val conv = ensureConversation()
            if (trimmed.isNotEmpty() || attachments.isNotEmpty()) {
                conv.messages.add(ChatMessage(role = "user", text = trimmed, attachments = attachments))
                if (conv.title == "Nova conversa" && trimmed.isNotEmpty()) {
                    conv.title = trimmed.take(42)
                }
            }
            messagesVersion++
            addErrorMessage(
                "Falta a chave de API do ${provider.name}. Abra a barra lateral (dois traços), " +
                    "entre em Provedores, pegue a chave gratuita pelo link e cole no campo do ${provider.name}."
            )
            onAssistantDone?.invoke("")
            return
        }
        if (effectiveModel.isBlank()) {
            addErrorMessage("Escolha um modelo ou digite o nome do modelo personalizado antes de enviar.")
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
        conv.messages.add(ChatMessage(role = "user", text = trimmed, attachments = attachments))
        if (conv.title == "Nova conversa" && trimmed.isNotEmpty()) conv.title = trimmed.take(42)
        conv.updatedAt = System.currentTimeMillis()
        messagesVersion++
        persistConversations()

        sending = true
        streamingText = ""
        val history = conv.messages.toList()
        sendJob = scope.launch {
            var finalText = ""
            var errorText: String? = null
            try {
                ChatApi.streamChat(
                    provider = provider,
                    apiKey = apiKey,
                    accountId = store.getExtra(provider.id),
                    model = effectiveModel,
                    agent = agent,
                    history = history
                ).collect { event ->
                    when (event) {
                        is StreamEvent.Delta -> streamingText += event.text
                        is StreamEvent.Done -> finalText = event.fullText
                        is StreamEvent.Error -> errorText = event.messagePt
                    }
                }
            } catch (e: Exception) {
                if (finalText.isEmpty() && streamingText.isNotEmpty()) finalText = streamingText
                else if (finalText.isEmpty()) errorText = "Algo deu errado ao falar com o ${provider.name}. Tente de novo."
            }
            sending = false
            val partial = streamingText
            streamingText = ""
            when {
                finalText.isNotEmpty() -> {
                    conv.messages.add(ChatMessage(role = "assistant", text = finalText))
                    conv.updatedAt = System.currentTimeMillis()
                    messagesVersion++
                    persistConversations()
                    onAssistantDone?.invoke(finalText)
                }
                errorText != null -> {
                    if (partial.isNotEmpty()) {
                        conv.messages.add(ChatMessage(role = "assistant", text = partial))
                        messagesVersion++
                    }
                    addErrorMessage(errorText!!)
                    onAssistantDone?.invoke("")
                }
                else -> onAssistantDone?.invoke("")
            }
        }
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
                        speaker.speak(reply) {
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

    fun endCall() {
        callActive = false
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
                        tab = sidebarTab,
                        onTabChange = { sidebarTab = it },
                        conversations = conversations,
                        activeConversationId = activeConversationId,
                        onNewChat = {
                            val conv = Conversation()
                            conversations.add(0, conv)
                            activeConversationId = conv.id
                            messagesVersion++
                            scope.launch { drawerState.close() }
                        },
                        onSelectConversation = { id ->
                            activeConversationId = id
                            messagesVersion++
                            scope.launch { drawerState.close() }
                        },
                        onDeleteConversation = { id ->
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
                        onClose = { scope.launch { drawerState.close() } }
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
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = provider.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = effectiveModel.ifBlank { "escolha um modelo" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = {
                            withMicPermission {
                                callActive = true
                                callTranscript = ""
                                callStatus = "Ouvindo... pode falar"
                                startListeningInCall(force = true)
                            }
                        }) {
                            Icon(
                                Icons.Filled.Phone,
                                contentDescription = "Chamada de voz",
                                modifier = Modifier.size(25.dp)
                            )
                        }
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
                                scope.launch { drawerState.open() }
                            }
                        )
                    } else {
                        MessageList(
                            modifier = Modifier.weight(1f),
                            messages = messages,
                            streamingText = streamingText,
                            sending = sending,
                            scrollKey = messages.size to streamingText.length
                        )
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

                    // Caixa de digitar
                    Composer(
                        input = input,
                        onInputChange = { input = it },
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
                        hasAttachments = pendingAttachments.isNotEmpty(),
                        sending = sending,
                        dictating = dictating,
                        onAttach = { filePicker.launch("*/*") },
                        onMic = {
                            if (dictating) dictationRecognizer.stop()
                            else withMicPermission { dictationRecognizer.start() }
                        },
                        onSend = {
                            val text = input
                            val atts = pendingAttachments.toList()
                            input = ""
                            pendingAttachments.clear()
                            sendMessage(text, atts)
                        },
                        onStop = { stopSending() }
                    )
                    Text(
                        text = "As respostas vêm do provedor escolhido, com a sua chave. Confira informações importantes.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 11.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
        }

        if (callActive) {
            CallOverlay(
                providerName = provider.name,
                status = callStatus,
                transcript = callTranscript,
                listening = callListening,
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
    scrollKey: Pair<Int, Int>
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
        items(messages, key = { it.id }) { msg -> MessageBubble(msg) }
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
                    MessageBubble(ChatMessage(role = "assistant", text = streamingText))
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(msg: ChatMessage) {
    val isUser = msg.role == "user"
    val isError = msg.role == "error"
    Row(
        modifier = Modifier.fillMaxWidth(),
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
                    Text(
                        text = remember(msg.text, codeBg) { markdownToAnnotated(msg.text, codeBg) },
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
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
    agentId: String,
    onAgentChange: (String) -> Unit,
    provider: Provider,
    selectedModel: String,
    onModelChange: (String) -> Unit,
    customModel: String,
    onCustomModelChange: (String) -> Unit,
    hasAttachments: Boolean,
    sending: Boolean,
    dictating: Boolean,
    onAttach: () -> Unit,
    onMic: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit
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
                TextField(
                    value = input,
                    onValueChange = onInputChange,
                    placeholder = { Text("Mensagem...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp, max = 150.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    ),
                    maxLines = 6
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // + de arquivos
                    IconButton(onClick = onAttach) {
                        Icon(Icons.Filled.Add, contentDescription = "Anexar arquivo")
                    }
                    // Seletor de agente (separado do +)
                    SelectorChip(
                        icon = Icons.Filled.SmartToy,
                        label = AGENTS.firstOrNull { it.id == agentId }?.name ?: "Agente",
                        options = AGENTS.map { it.id to "${it.name} — ${it.description}" },
                        selectedId = agentId,
                        onSelect = onAgentChange,
                        modifier = Modifier.widthIn(max = 150.dp)
                    )
                    // Seletor de modelo (do lado do agente)
                    SelectorChip(
                        icon = Icons.Filled.Memory,
                        label = if (selectedModel == CUSTOM_MODEL) "Personalizado" else selectedModel,
                        options = provider.models.map { it to it } +
                            (CUSTOM_MODEL to "Modelo personalizado..."),
                        selectedId = selectedModel,
                        onSelect = onModelChange,
                        modifier = Modifier.weight(1f, fill = false).widthIn(max = 190.dp)
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = onMic,
                        modifier = if (dictating)
                            Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.error)
                        else Modifier
                    ) {
                        Icon(
                            Icons.Filled.Mic,
                            contentDescription = "Ditar por voz",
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
                                    Icon(Icons.Filled.Stop, contentDescription = "Parar", modifier = Modifier.size(20.dp))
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
                                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Enviar", modifier = Modifier.size(21.dp))
                                }
                            }
                        }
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
    icon: ImageVector,
    label: String,
    options: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(999.dp))
                .clickable { expanded = true }
                .padding(start = 11.dp, end = 7.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(5.dp))
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(17.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (id, text) ->
                DropdownMenuItem(
                    text = { Text(text, maxLines = 2) },
                    leadingIcon = if (id == selectedId) {
                        { Icon(Icons.Filled.Check, contentDescription = null) }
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
            Spacer(Modifier.height(34.dp))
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
    onClose: () -> Unit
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SidebarTab(
                label = "Conversas", icon = Icons.AutoMirrored.Filled.Chat,
                selected = tab == "conversas", modifier = Modifier.weight(1f)
            ) { onTabChange("conversas") }
            SidebarTab(
                label = "Provedores", icon = Icons.Filled.VpnKey,
                selected = tab == "provedores", modifier = Modifier.weight(1f)
            ) { onTabChange("provedores") }
            SidebarTab(
                label = "Personalização", icon = Icons.Filled.Tune,
                selected = tab == "personalizacao", modifier = Modifier.weight(1.25f)
            ) { onTabChange("personalizacao") }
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
                    Spacer(Modifier.height(14.dp))
                    if (conversations.isEmpty()) {
                        Text(
                            "Nenhuma conversa ainda.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)
                        )
                    }
                    conversations.forEach { conv ->
                        val selected = conv.id == activeConversationId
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
                                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                        ) {
                            Text(
                                conv.title,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onDeleteConversation(conv.id) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Apagar conversa",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                "provedores" -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
                            .padding(14.dp)
                    ) {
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
                    PROVIDERS.forEach { provider ->
                        ProviderCard(
                            provider = provider,
                            store = store,
                            isActive = provider.id == activeProviderId,
                            keyVersion = keyVersion,
                            onKeyChanged = onKeyChanged,
                            onUse = { onUseProvider(provider.id) }
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }

                else -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubTab(
                            label = "Fontes", icon = Icons.Filled.TextFields,
                            selected = personalizacaoTab == "fontes",
                            modifier = Modifier.weight(1f)
                        ) { onPersonalizacaoTabChange("fontes") }
                        SubTab(
                            label = "Temas", icon = Icons.Filled.DarkMode,
                            selected = personalizacaoTab == "temas",
                            modifier = Modifier.weight(1f)
                        ) { onPersonalizacaoTabChange("temas") }
                    }
                    Spacer(Modifier.height(16.dp))
                    if (personalizacaoTab == "fontes") {
                        Text(
                            "Escolha a fonte das mensagens e da interface.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(12.dp))
                        FONTS.forEach { font ->
                            val selected = font.id == fontId
                            val family = rememberFontFamily(font.id)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .border(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.outline,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onFontChange(font.id) }
                                    .padding(horizontal = 15.dp, vertical = 13.dp)
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        font.name,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontFamily = family, fontWeight = FontWeight.SemiBold
                                        )
                                    )
                                    Text(
                                        "Olá! Assim ficam suas mensagens.",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = family),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (selected) {
                                    Icon(
                                        Icons.Filled.Check, contentDescription = "Selecionada",
                                        tint = Color(0xFF4ADE80)
                                    )
                                }
                            }
                            Spacer(Modifier.height(9.dp))
                        }
                    } else {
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
                }
            }
            Spacer(Modifier.height(16.dp))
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent
            )
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.outline else Color.Transparent,
                RoundedCornerShape(999.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 9.dp)
    ) {
        Icon(
            icon, contentDescription = null, modifier = Modifier.size(16.dp),
            tint = if (selected) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold, fontSize = 13.sp
            ),
            color = if (selected) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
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
            .padding(vertical = 11.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp), tint = fg)
        Spacer(Modifier.width(7.dp))
        Text(label, color = fg, style = MaterialTheme.typography.labelLarge)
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
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(18.dp)
            )
            .clickable { onClick() }
            .padding(12.dp)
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
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ProviderCard(
    provider: Provider,
    store: Store,
    isActive: Boolean,
    keyVersion: Int,
    onKeyChanged: () -> Unit,
    onUse: () -> Unit
) {
    val context = LocalContext.current
    @Suppress("UNUSED_EXPRESSION") keyVersion
    val savedKey = store.getKey(provider.id)
    var keyInput by remember(provider.id, savedKey) { mutableStateOf(savedKey.orEmpty()) }
    var extraInput by remember(provider.id) { mutableStateOf(store.getExtra(provider.id).orEmpty()) }
    var showKey by remember(provider.id) { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(provider.name, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        provider.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(10.dp))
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
            }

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

// ---- Anexos: leitura de arquivo escolhido ----
private fun readAttachment(context: android.content.Context, uri: Uri): Attachment? {
    return try {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        var name = "arquivo"
        resolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) name = cursor.getString(idx) ?: name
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
