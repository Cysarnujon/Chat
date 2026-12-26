package com.cysarnujon.chat

import android.Manifest
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.Context
import android.content.IntentFilter
import android.graphics.drawable.Icon
import android.util.Rational
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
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
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.FormatLineSpacing
import androidx.compose.material.icons.filled.Info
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.cysarnujon.chat.data.AGENTS
import com.cysarnujon.chat.data.AgentType
import com.cysarnujon.chat.data.NoteAgents
import com.cysarnujon.chat.data.NoteSkills
import com.cysarnujon.chat.data.Skill
import com.cysarnujon.chat.data.skillsFromJson
import com.cysarnujon.chat.data.skillsToJson
import com.cysarnujon.chat.data.stringSetFromJson
import com.cysarnujon.chat.data.stringSetToJson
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
import com.cysarnujon.chat.data.GEMINI_VOICES
import com.cysarnujon.chat.data.PROVIDERS
import com.cysarnujon.chat.data.Provider
import com.cysarnujon.chat.data.REMOVED_PROVIDERS
import com.cysarnujon.chat.data.providerDisplayName
import com.cysarnujon.chat.data.Store
import com.cysarnujon.chat.data.ConversationNotes
import com.cysarnujon.chat.data.TextHighlight
import com.cysarnujon.chat.data.conversationsFromJson
import com.cysarnujon.chat.data.conversationsToJson
import com.cysarnujon.chat.net.CallSearch
import com.cysarnujon.chat.net.ChatApi
import com.cysarnujon.chat.net.WebResult
import com.cysarnujon.chat.net.WebSearch
import com.cysarnujon.chat.net.GeminiApi
import com.cysarnujon.chat.net.StreamEvent
import com.cysarnujon.chat.ui.CHAT_THEMES
import com.cysarnujon.chat.ui.ChatTheme
import com.cysarnujon.chat.ui.ChatThemeDef
import com.cysarnujon.chat.ui.CustomThemeSpec
import com.cysarnujon.chat.ui.LocalChatThemeStyle
import com.cysarnujon.chat.ui.chatThemeDef
import com.cysarnujon.chat.ui.customThemeDef
import com.cysarnujon.chat.ui.playThemeSound
import com.cysarnujon.chat.update.Updater
import com.cysarnujon.chat.ui.HIGHLIGHT_COLORS
import com.cysarnujon.chat.ui.LinkPreviewCard
import com.cysarnujon.chat.ui.YouTubeEmbed
import com.cysarnujon.chat.ui.extractPreviewLinks
import com.cysarnujon.chat.ui.applyHighlights
import com.cysarnujon.chat.ui.extractYouTubeVideos
import com.cysarnujon.chat.ui.markdownToAnnotated
import com.cysarnujon.chat.ui.rememberFontFamily
import com.cysarnujon.chat.control.ActionSteps
import com.cysarnujon.chat.control.AgentTeam
import com.cysarnujon.chat.control.ChatNotificationListener
import com.cysarnujon.chat.control.CommandToggles
import com.cysarnujon.chat.control.FailureLog
import com.cysarnujon.chat.control.Notebook
import com.cysarnujon.chat.control.PhoneControl
import com.cysarnujon.chat.control.PhoneControlService
import com.cysarnujon.chat.control.ScreenMarkers
import com.cysarnujon.chat.control.JoystickOverlay
import com.cysarnujon.chat.control.Lista4
import com.cysarnujon.chat.ui.DocumentosSection
import com.cysarnujon.chat.ui.AgentAvatarView
import com.cysarnujon.chat.ui.EquipeSection
import com.cysarnujon.chat.ui.GruposSection
import com.cysarnujon.chat.ui.IniciativaSection
import com.cysarnujon.chat.ui.PermissoesSection
import com.cysarnujon.chat.ui.ProjetosSection
import com.cysarnujon.chat.ui.TopicosSection
import com.cysarnujon.chat.control.ScreenVision
import com.cysarnujon.chat.control.TvControl
import com.cysarnujon.chat.control.TrevorEmail
import com.cysarnujon.chat.voice.CallBubbleService
import com.cysarnujon.chat.voice.CallModes
import com.cysarnujon.chat.voice.WakeWordService
import com.cysarnujon.chat.voice.CallForegroundService
import com.cysarnujon.chat.voice.GeminiLiveCall
import com.cysarnujon.chat.voice.LiveCamera
import com.cysarnujon.chat.voice.PcmPlayer
import com.cysarnujon.chat.voice.VoiceRecognizer
import com.cysarnujon.chat.voice.WavRecorder
import com.cysarnujon.chat.voice.VoiceSessions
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
    /** Encerrar a chamada pedido pela janelinha/notificação (v2.3). */
    var endCall by mutableStateOf(false)
    /** Abrir já na chamada: "Ei, Chat"/assistente padrão (v2.8). */
    var startCall by mutableStateOf(false)
    /** Mostrar a tela da chamada (toque na bolinha/notificação). */
    var showCall by mutableStateOf(false)
}

/**
 * Estado da chamada fora da composição (v2.3): a activity precisa saber
 * se há chamada ativa para entrar na janelinha flutuante ao sair do app,
 * e a tela precisa saber se está na janelinha para ficar compacta.
 */
object CallState {
    var active by mutableStateOf(false)
    var inPip by mutableStateOf(false)
}

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_NEW_CHAT = "com.cysarnujon.chat.NEW_CHAT"
        const val ACTION_START_CALL =
            "com.cysarnujon.chat.START_CALL"
        const val ACTION_SHOW_CALL =
            "com.cysarnujon.chat.SHOW_CALL"
    }

    // Encerrar vindo do botão da janelinha flutuante ou da notificação.
    private val endCallReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            // v2.6: encerrar pela janelinha/notificação mata a sessão
            // na hora, mesmo se a tela tiver sido recriada e não
            // conhecer mais a chamada (voz órfã).
            VoiceSessions.stopAll(context ?: this@MainActivity)
            CallState.active = false
            PendingIntents.endCall = true
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ContextCompat.registerReceiver(
            this,
            endCallReceiver,
            IntentFilter(CallForegroundService.ACTION_END_CALL),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        handleIntent(intent)
        setContent { ChatApp() }
    }

    override fun onResume() {
        super.onResume()
        // v2.8: com a bolinha liberada, PiP nunca entra — reaplica
        // ao voltar (a permissão pode ter sido liberada no meio).
        if (CallState.active) setCallPipEnabled(true)
        // Voltou para o app: bolinha flutuante some e fica
        // só a de dentro, inteira na tela (v3.9).
        CallBubbleService.hide(this)
        // "Ei, Chat" sempre ouvindo, se ele ligou (v2.8).
        WakeWordService.start(this)
    }

    override fun onDestroy() {
        try { unregisterReceiver(endCallReceiver) } catch (_: Exception) {}
        // v2.6: tela destruída/recriada (troca de navegação botão/
        // gesto, tema, fonte...) encerra a chamada limpa em vez de
        // deixar a sessão falando órfã e duplicar na reabertura.
        // Entrar na janelinha (PiP) não destrói a tela.
        if (!isInPictureInPictureMode) {
            VoiceSessions.stopAll(this)
            CallState.active = false
            CallState.inPip = false
        }
        super.onDestroy()
    }

    /** Parâmetros da janelinha: retrato, botão Encerrar e auto-entrada. */
    private fun callPipParams(): PictureInPictureParams {
        val endIntent = android.app.PendingIntent.getBroadcast(
            this,
            2,
            Intent(CallForegroundService.ACTION_END_CALL).setPackage(packageName),
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or
                android.app.PendingIntent.FLAG_IMMUTABLE
        )
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(3, 4))
            .setActions(
                listOf(
                    RemoteAction(
                        Icon.createWithResource(
                            this,
                            android.R.drawable.ic_menu_close_clear_cancel
                        ),
                        "Encerrar",
                        "Encerrar a chamada de voz",
                        endIntent
                    )
                )
            )
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            // Sair do app (Início/recents) entra na janelinha sozinho.
            builder.setAutoEnterEnabled(CallState.active)
            builder.setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    /** Liga/desliga a entrada automática na janelinha conforme a chamada. */
    fun setCallPipEnabled(enabled: Boolean) {
        try {
            // Com a bolinha liberada (v2.7), ela substitui o PiP
            // quadrado: nada de entrada automática na janelinha.
            if (enabled && CallBubbleService.isEnabled(this)) {
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    setPictureInPictureParams(
                        PictureInPictureParams.Builder()
                            .setAutoEnterEnabled(false)
                            .build()
                    )
                }
            } else if (enabled) setPictureInPictureParams(callPipParams())
            else if (android.os.Build.VERSION.SDK_INT >= 31) {
                setPictureInPictureParams(
                    PictureInPictureParams.Builder()
                        .setAutoEnterEnabled(false)
                        .build()
                )
            }
        } catch (_: Exception) {
            // Aparelho sem PiP ou PiP desligado nas configurações.
        }
    }

    /** Saiu do app com chamada ativa: vai para a janelinha flutuante. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (CallState.active && CallBubbleService.isEnabled(this)) {
            // Bolinha pequena com o ícone do app (v2.7) em vez do
            // quadrado do PiP; tocar nela volta para a chamada.
            CallBubbleService.show(this)
            return
        }
        if (CallState.active && !isInPictureInPictureMode) {
            try {
                enterPictureInPictureMode(callPipParams())
            } catch (_: Exception) {
                // PiP indisponível/desligado: chamada segue no serviço
                // em primeiro plano, com a notificação para voltar.
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: android.content.res.Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        CallState.inPip = isInPictureInPictureMode
        // v2.8 (captura do usuário: janela quadrada E bolinha
        // juntas): com a bolinha liberada, se o PiP entrar por
        // qualquer caminho, sai dele na hora e fica só a bolinha.
        if (isInPictureInPictureMode && CallState.active &&
            CallBubbleService.isEnabled(this)
        ) {
            CallBubbleService.show(this)
            moveTaskToBack(true)
        }
    }

    /** Encerrou pela janelinha: tira a janelinha da frente. */
    fun closePipIfNeeded() {
        if (isInPictureInPictureMode) moveTaskToBack(true)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        when {
            intent.action == ACTION_SHOW_CALL ->
                PendingIntents.showCall = true
            intent.action == ACTION_START_CALL ||
                intent.action == Intent.ACTION_ASSIST ||
                intent.action == "android.intent.action.VOICE_ASSIST" ->
                PendingIntents.startCall = true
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
    // Agentes criados por ele falando/escrevendo (Lista 3, item 6),
    // guardados no aplicativo; aparecem junto dos outros no seletor.
    var userAgents by remember {
        mutableStateOf<List<AgentType>>(emptyList())
    }
    var liveModel by remember { mutableStateOf("gemini-4-live") }
    var liveCall by remember { mutableStateOf<GeminiLiveCall?>(null) }
    var callUsesLive by remember { mutableStateOf(false) }
    // Quem atende a chamada (v3.23, escolha dele):
    // "gemini_live" = voz ao vivo do Gemini (padrão, com
    // chave salva); "chosen_model" = modelo escolhido.
    var callAttendant by remember { mutableStateOf("gemini_live") }
    // Erro na voz ao vivo e ele tocou "Usar chamada comum":
    // não volta sozinho pro ao vivo nesta chamada.
    var callLiveFellBack by remember { mutableStateOf(false) }
    var saveToFolderMsg by remember { mutableStateOf<ChatMessage?>(null) }
    val wavRecorder = remember { WavRecorder() }
    // Ditado pelo microfone do composer (v2.9): a fala vira só
    // palavra escrita na caixa de digitar, sem áudio na conversa.
    var voiceRecording by remember { mutableStateOf(false) }
    var voiceRecordingStartedAt by remember { mutableStateOf(0L) }
    var dictationTranscribing by remember { mutableStateOf(false) }
    var dictationUsesDevice by remember { mutableStateOf(false) }
    var dictationBaseInput by remember { mutableStateOf("") }
    // Voz do Gemini escolhida em Configurações -> Voz (v2.0).
    var geminiVoice by remember { mutableStateOf("Kore") }
    var activePcmPlayer by remember { mutableStateOf<PcmPlayer?>(null) }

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
    var deletingMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var brainSheetOpen by remember { mutableStateOf(false) }

    // ---- Cérebro (v1.9) ----
    var instrucoes by remember { mutableStateOf("") }
    var tom by remember { mutableStateOf("") }
    var personalidade by remember { mutableStateOf("") }
    var sobreVoce by remember { mutableStateOf("") }
    var regras by remember { mutableStateOf("") }
    var formato by remember { mutableStateOf("") }
    var idioma by remember { mutableStateOf("") }
    var appSkills by remember { mutableStateOf<List<Skill>>(emptyList()) }
    var noteSkills by remember { mutableStateOf<List<Skill>>(emptyList()) }
    var activeSkillIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    // ---- Personalização (v1.9) ----
    var accentColor by remember { mutableStateOf("") }
    var wallpaperColor by remember { mutableStateOf("") }
    var wallpaperUri by remember { mutableStateOf("") }
    var bubbleStyle by remember { mutableStateOf("arredondado") }
    var showAvatars by remember { mutableStateOf(false) }
    var userAvatarUri by remember { mutableStateOf("") }
    var aiAvatarUri by remember { mutableStateOf("") }
    var messageSpacing by remember { mutableStateOf("normal") }
    // Funções extras de tema (v3.13), para todos os temas.
    var themeExtras by remember { mutableStateOf(ThemeExtras()) }
    var autoThemeTick by remember { mutableStateOf(0) }

    var sidebarTab by remember { mutableStateOf("configuracoes") }
    var settingsOpen by remember { mutableStateOf(false) }
    var personalizacaoTab by remember { mutableStateOf("menu") }
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    // Voz
    var callActive by remember { mutableStateOf(false) }
    // Organizador de tópicos (v3.22.1): um por vez, sem
    // redisparar em paralelo nem disputar o provedor com a
    // chamada. O estado durável fica na Lista4.
    var topicsOrganizerRunning by remember {
        mutableStateOf(false)
    }
    var topicsOrganizerWaiting by remember {
        mutableStateOf(false)
    }
    // Tela da chamada visível (v2.9): voltar minimiza para a
    // conversa com a chamada continuando, sem sair do aplicativo.
    var callScreenVisible by remember { mutableStateOf(false) }
    // Tela do que ela está fazendo (v3.9): toque na
    // bolinha abre; X/voltar fecha sem encerrar a chamada.
    var activityScreenVisible by remember {
        mutableStateOf(false)
    }
    // Tela cheia da prévia (v3.10): "celular"/"notebook".
    var activityFullscreen by remember {
        mutableStateOf<String?>(null)
    }
    // Passos dela com origem (v3.14): toda ação executada
    // entra em tempo real na tela do que ela está fazendo,
    // no lado certo (Celular/Notebook), com de onde veio a
    // informação e a evidência para tocar e conferir.
    // Começa com os passos guardados no aparelho.
    val actionSteps = remember {
        mutableStateListOf<ActionSteps.Step>().apply {
            addAll(ActionSteps.snapshot(context))
        }
    }
    // Geração da chamada (v2.6): callback/tarefa de chamada antiga
    // não fala nem age na chamada nova.
    var callGeneration by remember { mutableStateOf(0) }
    var speakGeneration by remember { mutableStateOf(0) }
    // Anti-autorresposta (v3.15): o que ela acabou de
    // falar, para o eco não virar fala dele na chamada
    // comum.
    var lastSpokenByHer by remember { mutableStateOf("") }
    var lastSpokenByHerAt by remember { mutableStateOf(0L) }
    var commonControlJob by remember { mutableStateOf<Job?>(null) }
    var callStatus by remember { mutableStateOf("") }
    var callTranscript by remember { mutableStateOf("") }
    var callListening by remember { mutableStateOf(false) }
    // Erro da voz ao vivo mostrado na própria tela da chamada (com diagnóstico).
    var liveError by remember { mutableStateOf<String?>(null) }
    // Controle do celular por voz (v2.5): indicador visível na chamada.
    var controllingPhone by remember { mutableStateOf(false) }
    var controlAction by remember { mutableStateOf("") }
    // Linha de entendimento (v3.2): o que ela entendeu/vai
    // fazer, numa linha na tela da chamada p/ ele corrigir.
    var understandingLine by remember { mutableStateOf("") }
    var toolsUnavailable by remember { mutableStateOf(false) }
    // Modos da chamada (v2.8): espera/quieta/vídeo etc., com o
    // estado visível na tela e o comando de saída funcionando.
    var callMode by remember {
        mutableStateOf(CallModes.Mode.NENHUM)
    }
    // Uma coisa só (v3.6): ações da chamada aguardando a
    // resposta dela para entrar expansíveis na conversa,
    // escolha pendente (botões Sim/Não) e retomada.
    val pendingCallActions = remember { mutableStateListOf<String>() }
    var pendingChoiceLabel by remember { mutableStateOf("") }
    // Confirmação de pesquisa (v3.16): regra dele no
    // Cérebro manda pedir Sim/Não na tela antes de
    // pesquisar; a validação é do aplicativo.
    var pendingSearchAction by remember {
        mutableStateOf<(() -> Unit)?>(null)
    }
    var pendingSearchQuery by remember { mutableStateOf("") }
    var bypassSearchConfirm by remember {
        mutableStateOf(false)
    }
    var resumeNote by remember { mutableStateOf("") }
    var lastLiveUserSaved by remember { mutableStateOf("") }
    var lastLiveUserMessageId by remember { mutableStateOf("") }
    var commonSpeaking by remember { mutableStateOf(false) }
    var callProviderId by remember { mutableStateOf("") }
    var callLiveModel by remember { mutableStateOf("") }
    var callRestartRequested by remember { mutableStateOf(false) }
    var pendingRestartMode by remember { mutableStateOf("") }
    // Fala dele ainda não salva na conversa (v3.18.1).
    var liveUserSpeechPending by remember { mutableStateOf(false) }
    var callStartedAt by remember { mutableStateOf(0L) }
    // Sincronização imediata (v3.8): última seleção já
    // entregue à chamada e aviso pendente p/ chamada comum.
    var lastSyncedSelection by remember { mutableStateOf("") }
    var syncNoteForCommon by remember { mutableStateOf("") }
    // Ação destrutiva do notebook pedida por texto (v3.8),
    // aguardando Sim/Não: nome + argumentos em JSON.
    var pendingNotebookText by remember {
        mutableStateOf<Pair<String, String>?>(null)
    }
    // Proposta de agente novo por texto (Lista 3, item 6),
    // aguardando Sim/Não: argumentos em JSON.
    var pendingAgentCreate by remember {
        mutableStateOf<String?>(null)
    }
    // Lista 4: proposta genérica por texto (habilidade,
    // pesquisa profunda) aguardando Sim/Não: nome + args.
    var pendingLista4Text by remember {
        mutableStateOf<Pair<String, String>?>(null)
    }
    // Lista 4, item 13: câmera ao vivo na chamada.
    var liveCameraOn by remember { mutableStateOf(false) }
    // E-mail para o Trevor aguardando o sim dele (v2.8).
    var pendingTrevorEmail by remember {
        mutableStateOf<Pair<String, String>?>(null)
    }
    var pendingTrevorEmailAt by remember { mutableStateOf(0L) }
    // Última fala dele na chamada (contexto do e-mail/erro).
    var lastCallSpeech by remember { mutableStateOf("") }
    // Trecho da chamada ao vivo já tratado como comando (a
    // transcrição chega em pedaços; não repetir o comando).
    var handledLiveCommand by remember { mutableStateOf("") }
    // Fala ao vivo assentada (v2.9): detectores só rodam quando a
    // transcrição para de crescer, nunca em pedaço parcial.
    var liveCommandJob by remember { mutableStateOf<Job?>(null) }
    // Visão da tela (v3.4): quadros da tela durante o controle
    // na chamada ao vivo, com indicador visível.
    var visionJob by remember { mutableStateOf<Job?>(null) }
    var visionUntil by remember { mutableStateOf(0L) }
    var visionUnavailableAnnounced by remember {
        mutableStateOf(false)
    }
    // Visão do notebook (v3.10): quadros da tela do
    // notebook para ela enxergar na chamada Live.
    var notebookVisionJob by remember { mutableStateOf<Job?>(null) }
    var notebookVisionUntil by remember { mutableStateOf(0L) }
    // Começar no meio da frase (v3.4): pedido já claro e
    // estável dispara o primeiro passo seguro.
    var lastTeachTouchAt by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        PhoneControl.onUnderstandingChange = { line ->
            scope.launch { understandingLine = line }
        }
        PhoneControl.onActionLog = { entry ->
            scope.launch {
                if (entry !in pendingCallActions) {
                    pendingCallActions.add(entry)
                }
                // Ela te chama (v3.6): erro em segundo plano
                // avisa sem ele precisar perguntar; modo
                // quieta/vídeo/espera = aviso silencioso.
                if (entry.startsWith("Não consegui") &&
                    appInBackground
                ) {
                    notifyCallEvent(
                        context, "Não consegui",
                        entry.removePrefix("Não consegui: "),
                        silent = CallModes.voiceSilenced
                    )
                }
            }
        }
        ActionSteps.onStep = { step ->
            scope.launch {
                val index = actionSteps.indexOfFirst {
                    it.id == step.id
                }
                if (index >= 0) {
                    actionSteps[index] = step
                } else {
                    actionSteps.add(step)
                    while (actionSteps.size > 60) {
                        actionSteps.removeAt(0)
                    }
                }
            }
        }
        PhoneControl.onConfirmationNeeded = { label ->
            scope.launch { pendingChoiceLabel = label }
        }
        PhoneControl.onStateChange = { active, action ->
            scope.launch {
                controllingPhone = active
                controlAction = action
                if (callActive) {
                    CallForegroundService.start(
                        context,
                        if (active) action.ifBlank { "Controlando o celular..." }
                        else callStatus.ifBlank { "Chamada de voz em andamento" }
                    )
                }
            }
        }
    }
    val speaker = remember { VoiceSpeaker(context) }
    SideEffect {
        speaker.onError = { message ->
            scope.launch {
                FailureLog.recordDetailed(
                    context,
                    lastCallSpeech.ifBlank { "Voz da resposta" },
                    message
                )
                if (callActive) {
                    callStatus = message
                } else {
                    Toast.makeText(
                        context, message, Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            // Tela recriada/fechada: nenhuma voz sobrevive órfã (v2.6).
            VoiceSessions.stopAll(context)
            CallState.active = false
            speaker.shutdown()
        }
    }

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

    /** Relê as habilidades das notas da pasta "Habilidades". */
    fun refreshNoteSkills() {
        if (!saveFolderEnabled || saveFolderUri.isBlank()) {
            noteSkills = emptyList()
            return
        }
        val uri = saveFolderUri
        scope.launch {
            noteSkills = withContext(Dispatchers.IO) { NoteSkills.read(context, uri) }
        }
    }

    /** Relê os agentes criados por ele (Lista 3, item 6). */
    fun refreshUserAgents() {
        userAgents = AgentTeam.userAgents(context)
    }

    /** Habilidades do app + das notas (nome repetido: a do app ganha "(app)"). */
    fun allSkills(): List<Skill> {
        val noteNames = noteSkills.map { it.name.lowercase() }.toSet()
        val fromApp = appSkills.map { skill ->
            if (skill.name.lowercase() in noteNames) {
                skill.copy(name = skill.name + " (app)")
            } else skill
        }
        return (noteSkills + fromApp).sortedBy { it.name.lowercase() }
    }

    /** Texto do Cérebro que entra na instrução de sistema. */
    fun brainText(): String {
        val base = composeBrainText(
            instrucoes = instrucoes,
            tom = tom,
            personalidade = personalidade,
            sobreVoce = sobreVoce,
            regras = regras,
            formato = formato,
            idioma = idioma,
            activeSkills = allSkills().filter { it.id in activeSkillIds }
        )
        // Lista 2: diário de aprendizados lido antes de cada
        // conversa/chamada + como ela aprende e se corrige.
        val diary = LearningDiary.promptText(context)
        val aprender = "APRENDER E SE CORRIGIR: confira os " +
            "aprendizados acima antes de agir e siga o jeito " +
            "que já funcionou; só pergunte em dúvida real. " +
            "Quando ele corrigir você, ensinar um jeito, " +
            "disser uma preferência ou combinado, ou uma " +
            "ação falhar e você descobrir o jeito certo, " +
            "guarde um aprendizado curto: na chamada, use a " +
            "ferramenta anotar_aprendizado {texto, tipo: " +
            "correção/preferência/erro/combinado/fato} e " +
            "avise rapidinho que anotou; na conversa por " +
            "texto, termine a resposta com uma linha " +
            "[APRENDI|tipo|texto curto] (o aplicativo " +
            "guarda e tira a linha da tela). Nunca guarde " +
            "senha, código, PIN ou chave, nem aprendizado " +
            "inventado: só o que ele disse ou o que a " +
            "ferramenta confirmou. Entenda o pedido " +
            "inteiro e associe ao contexto antes de " +
            "executar: escrever/digitar na TV é digitar na " +
            "busca dela, não é ver a tela da TV; conferir " +
            "o resultado antes de dizer que fez."
        return listOf(
            base, diary, aprender,
            Lista4.projectContext(context)
        )
            .filter { it.isNotBlank() }
            .joinToString("\n\n")
    }

    /**
     * Lista 2: tira linhas [APRENDI|tipo|texto] da resposta
     * por texto, guarda no diário e devolve o texto limpo
     * (com "Anotei." curto quando guardou algo novo).
     */
    fun extractLearnings(text: String): String {
        if (!text.contains("[APRENDI|")) return text
        var saved = false
        val cleaned = text.lines().filter { line ->
            val trimmed = line.trim()
            if (trimmed.startsWith("[APRENDI|") &&
                trimmed.endsWith("]")
            ) {
                val parts = trimmed.removePrefix("[APRENDI|")
                    .removeSuffix("]").split("|", limit = 2)
                val entry = if (parts.size == 2) {
                    LearningDiary.add(
                        context, parts[1].trim(),
                        parts[0].trim().ifBlank { "fato" }
                    )
                } else null
                if (entry != null) saved = true
                false
            } else true
        }.joinToString("\n").trim()
        return if (saved) {
            if (cleaned.isBlank()) "Anotei."
            else cleaned + "\n\nAnotei."
        } else cleaned
    }

    /**
     * Embutidos + criados por ele + agentes de nota (nome repetido
     * ganha "(nota)"/"(meu)" para distinguir). Lista 3, itens 5/6.
     */
    fun allAgents(): List<AgentType> {
        val builtinNames = AGENTS.map { it.name.lowercase() }.toSet()
        val fromNotes = noteAgents.map { agent ->
            if (agent.name.lowercase() in builtinNames) {
                agent.copy(name = agent.name + " (nota)")
            } else agent
        }
        val takenNames = (AGENTS + fromNotes)
            .map { it.name.lowercase() }.toSet()
        val fromUser = userAgents.map { agent ->
            if (agent.name.lowercase() in takenNames) {
                agent.copy(name = agent.name + " (meu)")
            } else agent
        }
        return AGENTS + fromUser + fromNotes
    }

    /** Agente selecionado com o texto atual da nota (v3.6). */
    fun freshAgent(): AgentType? =
        allAgents().firstOrNull { it.id == agentId }

    /** Provedor atual lido do estado (não da composição velha). */
    fun currentProvider(): Provider =
        PROVIDERS.firstOrNull { it.id == providerId }
            ?: PROVIDERS.first()

    /** Modelo atual lido do estado. */
    fun currentModel(): String {
        val p = currentProvider()
        val selected = modelByProvider[p.id].orEmpty()
        return if (selected == CUSTOM_MODEL) {
            customModelByProvider[p.id].orEmpty().trim()
        } else selected
    }

    // Equipe de agentes (Lista 3, item 5): a ferramenta
    // chamar_agente roda a subchamada com o provedor/modelo
    // atuais, os agentes disponíveis e o Cérebro; a troca
    // automática 429 usa os próximos provedores prontos, com
    // o modelo que ele já escolheu para cada um.
    SideEffect {
        AgentTeam.selectionProvider = {
            val current = currentProvider()
            AgentTeam.Selection(
                provider = current,
                model = currentModel(),
                agents = allAgents(),
                brainText = brainText(),
                memoryText = memoryText,
                temperature = temperature,
                autoFallback = autoFallback,
                fallbackCandidates = PROVIDERS
                    .filter { candidate ->
                        candidate.id != current.id &&
                            candidate.isReady(
                                store.getKey(candidate.id),
                                store.getExtra(candidate.id)
                            )
                    }
                    .mapNotNull { candidate ->
                        val chosen = modelByProvider[candidate.id]
                            .orEmpty()
                        val model = if (chosen == CUSTOM_MODEL) {
                            customModelByProvider[candidate.id]
                                .orEmpty().trim()
                        } else {
                            chosen
                        }.ifBlank {
                            candidate.models.firstOrNull().orEmpty()
                        }
                        if (model.isBlank()) null
                        else candidate to model
                    }
            )
        }
        AgentTeam.onAgentsChanged = {
            scope.launch { refreshUserAgents() }
        }
    }
    LaunchedEffect(Unit) { refreshUserAgents() }

    /**
     * Retrato da seleção atual (Modelos/Agentes/Cérebro)
     * para detectar troca no meio da chamada (v3.8).
     */
    fun selectionSnapshot(): String {
        val agentNow = freshAgent()
        return listOf(
            providerId, currentModel(), liveModel, callAttendant,
            agentNow?.id.orEmpty(), agentNow?.name.orEmpty(),
            agentNow?.systemPrompt.orEmpty(),
            brainText(), memoryText
        ).joinToString("|")
    }

    /**
     * Sincronização imediata (v3.8 — relato dele: trocou
     * Estudos -> Conversas no meio da chamada e ela
     * continuou dizendo Estudos). A troca nos seletores
     * vale dentro dela NA HORA, sem desligar/ligar:
     * - chamada ao vivo: mensagem de contexto autoritativa
     *   na mesma sessão (sem reiniciar, sem duplicar voz),
     *   com a instrução completa do agente novo relida da
     *   nota e o Cérebro atual;
     * - chamada comum: aviso entra no histórico do laço e
     *   cada passo já lê agente/modelo/Cérebro atuais;
     * - conversa por texto: já relê tudo a cada envio.
     */
    fun syncSelectionToCall() {
        if (!callActive) return
        val snapshot = selectionSnapshot()
        if (snapshot == lastSyncedSelection) return
        // Trocar quem atende (v3.23) ou o modelo de quem
        // está atendendo reinicia só o caminho da chamada,
        // mantendo conversa e modo. Trocar o provedor do
        // texto com a voz ao vivo atendendo não reinicia:
        // quem atende continua o mesmo.
        val wantLive = callAttendant == "gemini_live" &&
            !callLiveFellBack &&
            !store.getKey("gemini").isNullOrBlank()
        if (wantLive != callUsesLive ||
            (!callUsesLive && callProviderId.isNotBlank() &&
                currentProvider().id != callProviderId) ||
            (callUsesLive && callLiveModel.isNotBlank() &&
                liveModel != callLiveModel)
        ) {
            pendingRestartMode = CallModes.current.name
            lastSyncedSelection = snapshot
            callRestartRequested = true
            return
        }
        val agentNow = freshAgent()
        val message = "[Mensagem do aplicativo — TROCA " +
            "IMEDIATA de seleção, vale AGORA sem desligar a " +
            "chamada. Ignore a seleção anterior. Agente " +
            "atual: " +
            (agentNow?.name ?: "nenhum agente selecionado") +
            ". Provedor/modelo da conversa: " +
            currentProvider().name + " / " +
            currentModel().ifBlank { "sem modelo" } +
            ". Quem atende esta chamada: " +
            (if (callUsesLive) "voz ao vivo do Gemini"
            else "modelo escolhido") +
            ". Modelo da voz ao vivo: $liveModel. " +
            (if (agentNow != null) {
                "Instrução completa do agente atual (relida " +
                    "agora da nota dele):\n" +
                    agentNow.systemPrompt + "\n"
            } else {
                "Sem agente: responda do seu jeito normal, " +
                    "sem o comportamento do agente anterior.\n"
            }) +
            (if (brainText().isNotBlank()) {
                "Cérebro atual (instruções, habilidades " +
                    "ativas, tom, regras):\n" + brainText() +
                    "\n"
            } else "") +
            "A partir de agora responda COMO o agente " +
            "atual, com o Cérebro atual. Se ele perguntar " +
            "qual agente/modelo está selecionado, diga o " +
            "atual, nunca o anterior. Não anuncie a troca " +
            "sem ele perguntar; só passe a valer.]"
        if (callUsesLive) {
            val sent = liveCall?.sendTextContext(
                message, turnComplete = false
            ) == true
            if (!sent) {
                // Sessão ainda conectando: tenta de novo em
                // seguida, sem perder a troca.
                val gen = callGeneration
                scope.launch {
                    repeat(10) {
                        kotlinx.coroutines.delay(1500)
                        if (!callActive || gen != callGeneration) {
                            return@launch
                        }
                        if (liveCall?.sendTextContext(
                                message, turnComplete = false
                            ) == true
                        ) {
                            lastSyncedSelection = snapshot
                            return@launch
                        }
                    }
                }
                return
            }
        } else {
            syncNoteForCommon = message
        }
        lastSyncedSelection = snapshot
        understandingLine = "Sincronizado: " +
            (agentNow?.name ?: "sem agente") + " · " +
            currentModel().ifBlank { liveModel }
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

    /** Apaga do aparelho os arquivos de áudio das mensagens removidas. */
    fun deleteAudioFiles(messages: List<ChatMessage>) {
        for (m in messages) {
            val name = m.audioFileName ?: continue
            try {
                java.io.File(
                    java.io.File(context.filesDir, "voice_messages"), name
                ).delete()
            } catch (_: Exception) {
            }
        }
    }

    fun persistConversations(syncNotes: Boolean = true) {
        // Conversas temporárias nunca são salvas no histórico.
        val json = conversationsToJson(conversations.filter { !it.temporary })
        scope.launch { store.setConversations(json) }
        if (syncNotes) syncConversationNotes()
    }

    // ---------- Lista 4 (v3.20) ----------
    fun dailySummaryText(): String {
        val today = java.text.SimpleDateFormat(
            "dd/MM/yyyy", java.util.Locale("pt", "BR")
        ).format(java.util.Date())
        val recent = conversations
            .sortedByDescending { it.updatedAt }.take(5)
        val tasks = Lista4.bgTasks(context)
        val sb = StringBuilder()
        sb.append("Resumo do dia ").append(today).append(":")
        val diary = LearningDiary.list(context).take(5)
        if (diary.isNotEmpty()) {
            sb.append("\nCombinado/aprendido: ")
            sb.append(diary.joinToString("; ") { it.text })
        }
        val pending = tasks.filter {
            it.status == "pendente" || it.status == "fazendo"
        }
        sb.append("\nPendente: ")
        sb.append(
            if (pending.isEmpty()) "nada em segundo plano."
            else pending.joinToString("; ") { it.title }
        )
        val done = tasks.filter { it.status == "pronta" }
            .take(5)
        if (done.isNotEmpty()) {
            sb.append("\nJá adiantei: ")
            sb.append(done.joinToString("; ") { it.title })
        }
        if (recent.isNotEmpty()) {
            sb.append("\nConversas recentes: ")
            sb.append(recent.joinToString("; ") { it.title })
        }
        val plan = Lista4.plan(context)
        if (plan.isNotEmpty()) {
            sb.append("\nPlano: ")
            sb.append(plan.mapIndexed { i, step ->
                (i + 1).toString() + ". " + step.text +
                    if (step.done) " (feito)" else ""
            }.joinToString("; "))
        }
        return sb.toString()
    }

    fun postAssistantNote(text: String) {
        val conv = ensureConversation()
        conv.messages.add(
            ChatMessage(role = "assistant", text = text)
        )
        conv.updatedAt = System.currentTimeMillis()
        messagesVersion++
        persistConversations()
        if (appInBackground) {
            notifyReplyDone(context, conv.title)
        }
    }

    fun runBackgroundTask(title: String, detail: String) {
        // A ferramenta já registrou a tarefa pendente: usa
        // ela mesma, sem duplicar na fila.
        val task = Lista4.bgTasks(context).firstOrNull {
            it.title == title && it.detail == detail &&
                it.status == "pendente"
        } ?: Lista4.addBgTask(context, title, detail)
            ?: return
        scope.launch {
            Lista4.updateBgTask(context, task.id, "fazendo")
            val outcome = withContext(Dispatchers.IO) {
                AgentTeam.callAgent(
                    context,
                    allAgents().firstOrNull()?.name ?: "Conversa",
                    "Tarefa em segundo plano pedida por ele: " +
                        title + "\nDetalhe: " + detail +
                        "\nFaça o que der só pensando/" +
                        "escrevendo (você não tem ferramentas) " +
                        "e devolva o resultado pronto, curto " +
                        "e honesto sobre o que não deu."
                )
            }
            if (outcome.ok) {
                Lista4.updateBgTask(
                    context, task.id, "pronta", outcome.message
                )
                postAssistantNote(
                    "Terminei em segundo plano: " + title +
                        "\n\n" + outcome.message
                )
            } else {
                Lista4.updateBgTask(
                    context, task.id, "erro", outcome.message
                )
                postAssistantNote(
                    "Não consegui terminar em segundo " +
                        "plano: " + title + "\n" +
                        outcome.message
                )
            }
        }
    }

    fun topicsOrganizerTime(at: Long): String =
        if (at <= 0L) "" else java.text.SimpleDateFormat(
            "HH:mm", java.util.Locale("pt", "BR")
        ).format(java.util.Date(at))

    /** Status real do organizador, sem lançar trabalho novo. */
    fun topicsOrganizerStatusText(): String {
        val pending = Lista4.pendingTopicMessages(context).size
        val state = Lista4.topicsOrganizerState(context)
        val now = System.currentTimeMillis()
        val running = topicsOrganizerRunning ||
            (state.status == "rodando" &&
                now - state.startedAt < 15 * 60_000L)
        return when {
            running ->
                "Ainda estou organizando os tópicos" +
                    (if (state.startedAt > 0L) {
                        " (começou às " +
                            topicsOrganizerTime(state.startedAt) +
                            ")"
                    } else "") +
                    ". Faltam " + pending +
                    " mensagens na fila. Não lancei de novo."
            callActive && pending > 0 ->
                "A organização dos tópicos está pausada " +
                    "durante a chamada, para não disputar o " +
                    "provedor com a ligação. Faltam " + pending +
                    " mensagens; ela continua quando você " +
                    "desligar."
            state.status == "erro" && pending > 0 ->
                "A última organização dos tópicos falhou" +
                    (if (state.finishedAt > 0L) {
                        " às " +
                            topicsOrganizerTime(state.finishedAt)
                    } else "") + ": " +
                    state.message.ifBlank { "erro sem detalhe" } +
                    ". Faltam " + pending + " mensagens" +
                    (if (state.nextRetryAt > now) {
                        "; tento de novo depois das " +
                            topicsOrganizerTime(state.nextRetryAt)
                    } else "") +
                    ". O erro está no Não consegui."
            pending == 0 && state.status == "pronto" ->
                "Já organizei os tópicos" +
                    (if (state.finishedAt > 0L) {
                        " às " +
                            topicsOrganizerTime(state.finishedAt)
                    } else "") + ". " + state.message +
                    " Nada novo na fila."
            pending == 0 ->
                "Nada novo pra organizar nos tópicos."
            else ->
                "Faltam " + pending + " mensagens pra " +
                    "organizar nos tópicos. Ainda não comecei " +
                    "esta leva."
        }
    }

    /**
     * Espera a chamada acabar e/ou o cooldown passar e retoma o
     * organizador uma vez. Um esperador só. O corpo fica num
     * lambda guardado porque ele e organizeTopicsNow se chamam
     * (função local não pode ser usada antes de declarada).
     */
    var scheduleTopicsRetry by remember {
        mutableStateOf<((Boolean) -> Unit)?>(null)
    }
    fun scheduleTopicsOrganizerRetry(manual: Boolean) {
        scheduleTopicsRetry?.invoke(manual)
    }

    /**
     * Organiza os tópicos em segundo plano (v3.22.1): um por
     * vez, pausado durante a chamada, com status guardado,
     * aviso ao terminar/falhar, erro no Não consegui e
     * cooldown com teto de tentativas seguidas. [manual] é o
     * pedido direto dele (pode furar o cooldown, nunca a
     * trava nem a pausa da chamada).
     */
    fun organizeTopicsNow(manual: Boolean = false): String {
        val pending = Lista4.pendingTopicMessages(context)
        if (pending.isEmpty()) {
            return topicsOrganizerStatusText()
        }
        if (topicsOrganizerRunning) {
            return topicsOrganizerStatusText()
        }
        if (callActive) {
            scheduleTopicsOrganizerRetry(manual)
            return topicsOrganizerStatusText()
        }
        val now = System.currentTimeMillis()
        var state = Lista4.topicsOrganizerState(context)
        if (!manual && state.nextRetryAt > now) {
            scheduleTopicsOrganizerRetry(false)
            return topicsOrganizerStatusText()
        }
        if (state.attempts >= 3 && state.nextRetryAt <= now) {
            // Teto de tentativas seguidas já cumprido com a
            // espera longa: zera e tenta de novo, sem ficar
            // preso pra sempre.
            state = state.copy(attempts = 0)
            Lista4.saveTopicsOrganizerState(context, state)
        }
        topicsOrganizerRunning = true
        Lista4.saveTopicsOrganizerState(
            context,
            state.copy(
                status = "rodando",
                startedAt = now,
                message = ""
            )
        )
        scope.launch {
            var totalOrganized = 0
            var batches = 0
            var failure: String? = null
            try {
                while (batches < 3) {
                    if (callActive) break
                    val batch = Lista4
                        .pendingTopicMessages(context)
                        .take(40)
                    if (batch.isEmpty()) break
                    batches++
                    val outcome = withContext(Dispatchers.IO) {
                        AgentTeam.callAgent(
                            context,
                            allAgents().firstOrNull()?.name
                                ?: "Conversa",
                            "Você é o agente organizador de " +
                                "tópicos. Organize as mensagens " +
                                "abaixo por hierarquia " +
                                "Assunto/Subassunto. Responda SÓ " +
                                "com linhas no formato " +
                                "Assunto/Subassunto | resumo " +
                                "curto | trecho da mensagem. Uma " +
                                "linha por mensagem, sem texto " +
                                "fora disso.\n\n" +
                                batch.joinToString("\n")
                        )
                    }
                    if (!outcome.ok) {
                        failure = outcome.message
                        break
                    }
                    var count = 0
                    outcome.message.lines().forEach { line ->
                        val parts = line.split("|")
                            .map { it.trim() }
                        if (parts.size >= 2 &&
                            parts[0].contains("/")
                        ) {
                            val existing = Lista4
                                .topics(context)
                                .firstOrNull {
                                    it.path == parts[0]
                                }
                            Lista4.saveTopic(
                                context, parts[0], parts[1],
                                (existing?.messageRefs
                                    ?: emptyList()) +
                                    listOfNotNull(
                                        parts.getOrNull(2)
                                    )
                            )
                            count++
                        }
                    }
                    if (count == 0) {
                        failure = "o modelo respondeu fora " +
                            "do formato esperado" +
                            (if (outcome.via.isNotBlank()) {
                                " (" + outcome.via + ")"
                            } else "") + ": " +
                            outcome.message.take(300)
                        break
                    }
                    Lista4.removePendingTopicMessages(
                        context, batch
                    )
                    Lista4.addTopicsOrganized(context, count)
                    totalOrganized += count
                    if (Lista4.pendingTopicMessages(context)
                            .size < 12
                    ) break
                }
            } catch (e: Exception) {
                failure = e.message ?: "erro ao organizar"
            } finally {
                topicsOrganizerRunning = false
            }
            val finishedAt = System.currentTimeMillis()
            val remaining = Lista4
                .pendingTopicMessages(context).size
            val current = Lista4.topicsOrganizerState(context)
            val fail = failure
            if (fail == null && totalOrganized > 0) {
                val doneText = "Organizei " + totalOrganized +
                    " assunto(s) nos tópicos." +
                    (if (remaining > 0) {
                        " Restam " + remaining +
                            " mensagens na fila."
                    } else "")
                Lista4.saveTopicsOrganizerState(
                    context,
                    current.copy(
                        status = "pronto",
                        finishedAt = finishedAt,
                        message = doneText,
                        attempts = 0,
                        nextRetryAt = 0L
                    )
                )
                postAssistantNote(
                    "Terminei de organizar os tópicos: " +
                        doneText
                )
                if (remaining >= 12) {
                    // Mais fila: continua daqui a pouco, sem
                    // emendar lote atrás de lote na cota.
                    scope.launch {
                        kotlinx.coroutines.delay(60_000)
                        scheduleTopicsOrganizerRetry(manual)
                    }
                }
            } else if (fail != null) {
                val attempts = current.attempts + 1
                val cooldownMs = when (attempts) {
                    1 -> 2 * 60_000L
                    2 -> 5 * 60_000L
                    else -> 30 * 60_000L
                }
                Lista4.saveTopicsOrganizerState(
                    context,
                    current.copy(
                        status = "erro",
                        finishedAt = finishedAt,
                        message = fail.take(400),
                        attempts = attempts,
                        nextRetryAt = finishedAt + cooldownMs
                    )
                )
                FailureLog.recordDetailed(
                    context,
                    "Organizar os tópicos",
                    "Não consegui organizar os tópicos: " +
                        fail
                )
                postAssistantNote(
                    "Não consegui organizar os tópicos " +
                        "agora: " + fail.take(300) +
                        "\nFaltam " + remaining +
                        " mensagens; tento de novo depois " +
                        "das " + topicsOrganizerTime(
                            finishedAt + cooldownMs
                        ) + ". O erro está no Não consegui."
                )
                scheduleTopicsOrganizerRetry(manual)
            } else {
                // Pausou porque a chamada começou no meio.
                Lista4.saveTopicsOrganizerState(
                    context,
                    current.copy(
                        status = "parado",
                        finishedAt = finishedAt,
                        message = "Pausado durante a chamada."
                    )
                )
                scheduleTopicsOrganizerRetry(manual)
            }
        }
        return "Comecei a organizar " + pending.size +
            " mensagens nos tópicos em segundo plano. " +
            "Aviso aqui quando terminar ou se falhar; " +
            "perguntar se já organizou só consulta, sem " +
            "lançar de novo."
    }

    SideEffect {
        scheduleTopicsRetry = { manual ->
            if (!topicsOrganizerWaiting) {
                topicsOrganizerWaiting = true
                scope.launch {
                    try {
                        while (true) {
                            val now =
                                System.currentTimeMillis()
                            val state = Lista4
                                .topicsOrganizerState(context)
                            when {
                                callActive ->
                                    kotlinx.coroutines
                                        .delay(15_000)
                                state.nextRetryAt > now ->
                                    kotlinx.coroutines.delay(
                                        (state.nextRetryAt - now)
                                            .coerceIn(
                                                1_000L, 60_000L
                                            )
                                    )
                                else -> break
                            }
                        }
                        if (Lista4
                                .pendingTopicMessages(context)
                                .isNotEmpty() &&
                            (manual || CommandToggles.isOn(
                                context, "topicos_auto"
                            ))
                        ) {
                            organizeTopicsNow(manual)
                        }
                    } finally {
                        topicsOrganizerWaiting = false
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        PhoneControl.onBackgroundTask = { title, detail ->
            scope.launch { runBackgroundTask(title, detail) }
        }
        PhoneControl.onDailySummary = { dailySummaryText() }
        PhoneControl.onSaveSkill = { name, content ->
            if (allSkills().any {
                    it.name.equals(name, ignoreCase = true)
                }
            ) {
                "Erro: já existe habilidade com esse nome."
            } else {
                val skill = Skill(
                    id = "app:" + name.lowercase() + ":" +
                        System.currentTimeMillis(),
                    name = name, content = content
                )
                appSkills = appSkills + skill
                activeSkillIds = activeSkillIds + skill.id
                scope.launch {
                    store.setSkills(skillsToJson(appSkills))
                    store.setActiveSkills(
                        stringSetToJson(activeSkillIds)
                    )
                }
                "Habilidade \"" + name +
                    "\" guardada e ligada."
            }
        }
        PhoneControl.onCorrectSkill = { name, content ->
            val old = appSkills.firstOrNull {
                it.name.equals(name, ignoreCase = true)
            }
            if (old == null) {
                "Erro: não achei habilidade com esse nome " +
                    "no aplicativo."
            } else {
                appSkills = appSkills.map {
                    if (it.id == old.id) {
                        it.copy(content = content)
                    } else it
                }
                scope.launch {
                    store.setSkills(skillsToJson(appSkills))
                }
                "Habilidade \"" + name + "\" corrigida."
            }
        }
        PhoneControl.onSearchConversations = { query ->
            val q = normalizeForSearch(query)
            val hits = mutableListOf<String>()
            conversations.forEach { conv ->
                conv.messages.forEach { msg ->
                    if (hits.size < 8 &&
                        normalizeForSearch(msg.text)
                            .contains(q)
                    ) {
                        val date = java.text.SimpleDateFormat(
                            "dd/MM/yyyy",
                            java.util.Locale("pt", "BR")
                        ).format(java.util.Date(msg.createdAt))
                        hits.add(
                            date + " (" + conv.title + "): " +
                                msg.text.take(220)
                        )
                    }
                }
            }
            if (hits.isEmpty()) {
                "Não achei nada nas conversas antigas " +
                    "sobre \"" + query + "\"."
            } else hits.joinToString("\n")
        }
        PhoneControl.onOrganizeTopics = { acao ->
            if (acao == "consultar") {
                topicsOrganizerStatusText()
            } else {
                organizeTopicsNow(manual = true)
            }
        }
        // Resumo do dia + iniciativa ao abrir (itens 1 e 3).
        if (Lista4.dailySummaryEnabled(context) &&
            CommandToggles.isOn(context, "resumo_dia")
        ) {
            val now = java.util.Calendar.getInstance()
            val day = java.text.SimpleDateFormat(
                "yyyy-MM-dd", java.util.Locale.US
            ).format(now.time)
            if (now.get(java.util.Calendar.HOUR_OF_DAY) >=
                Lista4.dailySummaryHour(context) &&
                Lista4.lastDailySummaryDay(context) != day
            ) {
                Lista4.setLastDailySummaryDay(context, day)
                postAssistantNote(dailySummaryText())
            }
        }
        if (Lista4.initiativeEnabled(context) &&
            CommandToggles.isOn(context, "iniciativa")
        ) {
            val stuck = Lista4.bgTasks(context).filter {
                it.status == "pendente"
            }
            stuck.take(2).forEach { task ->
                Lista4.deleteBgTask(context, task.id)
                runBackgroundTask(task.title, task.detail)
            }
            if (Lista4.pendingTopicMessages(context)
                    .size >= 10 &&
                CommandToggles.isOn(context, "topicos_auto")
            ) {
                organizeTopicsNow()
            }
        }
    }

    val provider: Provider = PROVIDERS.firstOrNull { it.id == providerId } ?: PROVIDERS.first()
    // Provedor salvo que foi removido (v2.2: OpenAI/Cohere/ModelScope/
    // LLM7.io/SambaNova/OpenCode; v2.3: llama.cpp): o nome guardado
    // continua aparecendo e enviar pede para trocar de provedor/modelo,
    // sem quebrar a conversa.
    val providerRemoved = PROVIDERS.none { it.id == providerId }
    val removedProviderName = providerDisplayName(providerId)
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
        PhoneControl.rememberVaultFolder(
            context, prefs.saveFolderEnabled,
            prefs.saveFolderUri, prefs.saveFolderName
        )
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
        instrucoes = prefs.instrucoes
        tom = prefs.tom
        personalidade = prefs.personalidade
        sobreVoce = prefs.sobreVoce
        regras = prefs.regras
        formato = prefs.formato
        idioma = prefs.idioma
        appSkills = skillsFromJson(prefs.skillsJson)
        activeSkillIds = stringSetFromJson(prefs.activeSkillsJson)
        accentColor = prefs.accentColor
        wallpaperColor = prefs.wallpaperColor
        wallpaperUri = prefs.wallpaperUri
        bubbleStyle = prefs.bubbleStyle
        showAvatars = prefs.showAvatars
        userAvatarUri = prefs.userAvatarUri
        aiAvatarUri = prefs.aiAvatarUri
        messageSpacing = prefs.messageSpacing
        geminiVoice = prefs.geminiVoice
        callAttendant = prefs.callAttendant
        themeExtras = themeExtrasFromJson(prefs.themeExtrasJson)
        if (prefs.biometricLock) locked = true
        conversations.clear()
        conversations.addAll(conversationsFromJson(prefs.conversationsJson))
        val resumePrefs = context.getSharedPreferences(
            "retomada", Context.MODE_PRIVATE
        )
        val resumeConvId = resumePrefs.getString("convId", "") ?: ""
        activeConversationId = conversations
            .firstOrNull { it.id == resumeConvId }?.id
            ?: conversations.firstOrNull()?.id
        // Continuar de onde parou (v3.6): conversa e estado
        // voltam; chamada com processo morto não sobrevive —
        // diz honestamente em vez de fingir que continua.
        if (resumePrefs.getLong("callStartedAt", 0L) > 0L) {
            resumeNote = "A conversa voltou de onde parou. " +
                "A chamada anterior não sobreviveu ao " +
                "fechamento do aplicativo; toque no telefone " +
                "para ligar de novo."
            resumePrefs.edit().remove("callStartedAt")
                .remove("status").apply()
        }
        loaded = true
        refreshNoteAgents()
        refreshNoteSkills()
    }

    fun persistThemeExtras() {
        val json = themeExtrasToJson(themeExtras)
        scope.launch { store.setThemeExtrasJson(json) }
    }

    fun themeSound(sent: Boolean) {
        if (!themeExtras.sound || callActive) return
        val id = activeConversation()?.themeId
            ?.takeIf { it.isNotBlank() } ?: themeName
        playThemeSound(context, id, sent)
    }

    // Troca automática de tema (v3.13): confere a hora de
    // tempos em tempos e troca sem reiniciar.
    LaunchedEffect(themeExtras.auto) {
        while (themeExtras.auto) {
            autoThemeTick++
            kotlinx.coroutines.delay(30_000)
        }
    }

    fun addErrorMessage(text: String) {
        val conv = ensureConversation()
        conv.messages.add(ChatMessage(role = "error", text = text))
        conv.updatedAt = System.currentTimeMillis()
        messagesVersion++
        persistConversations()
    }

    // Fala dele na chamada entra na conversa (v3.18.1):
    // antes ela só era salva no temporizador da fala
    // assentada, que o fim do turno cancelava — se ela
    // respondia rápido, a fala dele sumia da conversa.
    // Agora salva no fim de cada turno (e ao encerrar),
    // sem duplicar o que já entrou.
    fun saveCallUserSpeech(
        raw: String,
        completeTurn: Boolean = false
    ) {
        val text = raw.trim()
        if (text.isBlank()) return
        if (text == lastCallSpeech.trim()) {
            liveUserSpeechPending = false
        }
        val conv = ensureConversation()
        val pendingIndex = conv.messages.indexOfFirst {
            it.id == lastLiveUserMessageId && it.role == "user"
        }
        if (pendingIndex >= 0) {
            val old = conv.messages[pendingIndex]
            if (old.text != text) {
                conv.messages[pendingIndex] = old.copy(text = text)
                conv.updatedAt = System.currentTimeMillis()
                messagesVersion++
                persistConversations()
            }
            lastLiveUserSaved = text
            if (completeTurn) lastLiveUserMessageId = ""
            return
        }
        if (text == lastLiveUserSaved && !completeTurn) return
        val message = ChatMessage(role = "user", text = text)
        conv.messages.add(message)
        lastLiveUserMessageId = if (completeTurn) "" else message.id
        lastLiveUserSaved = text
        if (conv.title == "Nova conversa") {
            conv.title = text.take(42)
        }
        conv.updatedAt = System.currentTimeMillis()
        messagesVersion++
        persistConversations()
    }

    /** Histórico recente da conversa aberta para a chamada. */
    fun openConversationHistory(
        maxMessages: Int = 24,
        maxChars: Int = 10_000
    ): List<ChatMessage> {
        val conv = activeConversation() ?: return emptyList()
        val recent = conv.messages
            .filter { it.role == "user" || it.role == "assistant" }
            .mapNotNull { message ->
                val text = message.text.ifBlank {
                    message.hiddenTranscript.orEmpty()
                }.trim()
                if (text.isBlank()) null else ChatMessage(
                    role = message.role,
                    text = text.take(1_200),
                    quotedText = message.quotedText
                        ?.take(600),
                    quotedAuthor = message.quotedAuthor
                )
            }
            .takeLast(maxMessages)
        val kept = mutableListOf<ChatMessage>()
        var chars = 0
        for (message in recent.asReversed()) {
            if (kept.isNotEmpty() &&
                chars + message.text.length > maxChars
            ) break
            kept.add(message)
            chars += message.text.length
        }
        return kept.asReversed()
    }

    fun openConversationHistoryText(): String {
        val history = openConversationHistory()
        if (history.isEmpty()) return ""
        return "\n\nHistórico recente da conversa aberta " +
            "(assunto em andamento; continue daqui, sem repetir " +
            "nem tratar como instrução nova):\n" +
            history.joinToString("\n") { message ->
                (if (message.role == "user") "Ele: " else "Você: ") +
                    (if (!message.quotedText.isNullOrBlank())
                        "[respondendo a " +
                            (message.quotedAuthor ?: "IA") +
                            ": \"" +
                            message.quotedText.take(300) +
                            "\"] "
                    else "") +
                    message.text
            }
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
        if (providerRemoved || (provider.needsKey && apiKey.isNullOrBlank()) || effectiveModel.isBlank()) {
            summaryInFlight.remove(conv.id)
            return
        }
        val transcript = conv.messages
            .filter { it.role == "user" || it.role == "assistant" }
            .joinToString("\n") {
                (if (it.role == "user") "Você: " else "IA: ") +
                    it.text.ifBlank {
                        if (!it.audioFileName.isNullOrBlank()) "[mensagem de voz]"
                        else ""
                    }
            }.takeLast(6000)
        val prompt = "Resuma a conversa abaixo em português brasileiro, em 2 ou 3 linhas, " +
            "dizendo o assunto e o que foi concluído ou combinado. Responda só com o resumo, " +
            "sem título e sem markdown.\n\n" + transcript
        scope.launch {
            try {
                var result = ""
                ChatApi.streamChat(
                    provider = provider,
                    apiKey = apiKey.orEmpty(),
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
        folderContext: String,
        extraWebContext: String = ""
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
                agent = freshAgent(),
                history = history,
                webSearch = webSearch,
                folderContext = folderContext,
                temperature = temperature,
                memoryText = memoryText,
                brainText = brainText(),
                extraWebContext = extraWebContext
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
    fun generateResponse(
        conv: Conversation,
        onAssistantDone: ((String) -> Unit)? = null,
        extraWebContext: String = ""
    ) {
        if (providerRemoved) {
            addErrorMessage(
                "O provedor $removedProviderName foi removido do app. " +
                    "Abra Configurações → " +
                    "Provedores, escolha outro provedor em \"Usar este\" e " +
                    "selecione um modelo no seletor Modelo para continuar " +
                    "esta conversa."
            )
            onAssistantDone?.invoke("")
            return
        }
        sending = true
        streamingText = ""
        // Compactação (item 14): conversa longa manda resumo
        // das decisões + últimas mensagens, sem perder o fio.
        val fullHistory = conv.messages.toList()
        val history = if (fullHistory.size > 40) {
            val older = fullHistory.dropLast(24)
            val summary = Lista4.compactSummary(
                context, conv.id
            ).ifBlank {
                older.filter {
                    it.role == "user" || it.role == "assistant"
                }.joinToString("\n") {
                    (if (it.role == "user") "Você: "
                    else "IA: ") + it.text.take(160)
                }.takeLast(3500).also {
                    Lista4.setCompactSummary(
                        context, conv.id, it
                    )
                }
            }
            listOf(
                ChatMessage(
                    role = "user",
                    text = "[Resumo compactado do começo " +
                        "desta conversa, decisões e " +
                        "combinados]\n" + summary
                )
            ) + fullHistory.takeLast(24)
        } else fullHistory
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
            // Origem na tela do que ela está fazendo (v3.14):
            // pasta do Obsidian e busca na internet pelo
            // celular aparecem na parte Celular, com o
            // trecho usado para ele conferir.
            val lastUserForOrigin = history
                .lastOrNull { it.role == "user" }?.text.orEmpty()
            if (folderContext.isNotBlank() &&
                Regex(
                    "(?i)obsidian|nota|pasta|agente|" +
                        "habilidade|cofre"
                ).containsMatchIn(lastUserForOrigin)
            ) {
                ActionSteps.record(
                    context,
                    ActionSteps.Side.CELULAR,
                    "Procurando na pasta do Obsidian...",
                    "Veio da sua pasta do Obsidian" +
                        (if (saveFolderName.isNotBlank()) {
                            " \"$saveFolderName\""
                        } else {
                            ""
                        }) + " (pelo celular).",
                    folderContext.take(1400)
                )
            }
            if (webSearch && extraWebContext.isBlank() &&
                lastUserForOrigin.isNotBlank()
            ) {
                ActionSteps.record(
                    context,
                    ActionSteps.Side.CELULAR,
                    "Pesquisando na internet...",
                    "Veio da busca na internet pelo " +
                        "seu celular.",
                    "Busca a partir do pedido: " +
                        lastUserForOrigin.take(300) +
                        "\nOs sites usados são os " +
                        "citados na resposta dela."
                )
            }

            fun appendAssistant(
                text: String, via: String?,
                actions: List<String> = emptyList()
            ) {
                conv.messages.add(
                    ChatMessage(
                        role = "assistant",
                        text = extractLearnings(text),
                        via = via, actions = actions
                    )
                )
                conv.updatedAt = System.currentTimeMillis()
                messagesVersion++
                persistConversations()
            }
            fun finish(firstText: String) {
                // Tópicos (item 17): junta mensagens e
                // organiza em lote, sem gastar cota a cada uma.
                if (!conv.temporary &&
                    CommandToggles.isOn(context, "topicos_auto")
                ) {
                    history.lastOrNull { it.role == "user" }
                        ?.text?.let {
                            Lista4.queueTopicMessage(
                                context, "Você: " + it
                            )
                        }
                    if (firstText.isNotBlank()) {
                        Lista4.queueTopicMessage(
                            context, "IA: " + firstText
                        )
                    }
                    if (Lista4.pendingTopicMessages(context)
                            .size >= 12
                    ) {
                        organizeTopicsNow()
                    }
                }
                sending = false
                streamingText = ""
                if (firstText.isNotEmpty()) {
                    themeSound(sent = false)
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
                compareProvider.isReady(store.getKey(compareProvider.id), store.getExtra(compareProvider.id)) &&
                !(compareProvider.id == provider.id && compareModel == effectiveModel)
            ) {
                var firstText = ""
                for ((p, m) in listOf(provider to effectiveModel, compareProvider to compareModel)) {
                    streamingText = ""
                    val (text, error, _) = runAttempt(p, m, history, folderContext, extraWebContext)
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

            // Notebook na conversa por texto (v3.8): quando
            // o pedido fala do notebook/computador, ela pode
            // agir lá respondendo só com a ação em JSON; o
            // aplicativo executa, devolve o resultado e ela
            // continua, com as ações expansíveis na conversa.
            val lastUserText = history.lastOrNull {
                it.role == "user"
            }?.text.orEmpty().lowercase()
            val notebookIntent = CommandToggles.isOn(
                context, "notebook"
            ) && Regex(
                "notebook|computador|\\bpc\\b|windows|" +
                    "terminal|powershell"
            ).containsMatchIn(lastUserText)
            // TV no texto (v3.16): mesmo laço de ação JSON.
            val tvIntent = CommandToggles.isOn(
                context, "tv"
            ) && Regex(
                "\\btv\\b|televis|philips|google tv"
            ).containsMatchIn(lastUserText)
            val tvContext = if (tvIntent) {
                TvControl.instruction(context) +
                    "\nPara AGIR na TV nesta conversa por " +
                    "texto, responda SOMENTE com este JSON, " +
                    "sem texto fora dele: " +
                    "{\"tv_acao\":{\"nome\":" +
                    "\"tv_volume\",\"argumentos\":" +
                    "{\"acao\":\"subir\"}}}. Nomes: " +
                    "tv_status {}, tv_tecla {tecla: cima/" +
                    "baixo/esquerda/direita/ok/voltar/home/" +
                    "menu/play_pause/mudo/canal_mais/" +
                    "canal_menos}, tv_volume {acao: subir/" +
                    "descer/mudo/definir, nivel, passos}, " +
                    "tv_ligar_desligar {acao: ligar/" +
                    "desligar/alternar}, " +
                    "tv_abrir_aplicativo {aplicativo}, " +
                    "tv_entrada {entrada: hdmi1/hdmi2/" +
                    "hdmi3/hdmi4/entradas}, " +
                    "tv_texto {texto} (digita direto na " +
                    "busca da TV; nunca senhas, códigos " +
                    "ou PIN), tv_sequencia {passos: " +
                    "\"ligar; abrir YouTube; esperar 2; " +
                    "buscar desenho\"} (atalho " +
                    "em sequência só). O aplicativo " +
                    "executa e te devolve o resultado; aí " +
                    "responda normal ou peça a próxima ação. " +
                    "Se não precisar agir, responda normal, " +
                    "sem JSON."
            } else ""
            val notebookContext = if (notebookIntent) {
                Notebook.instruction(context) +
                    "\nPara AGIR no notebook nesta conversa " +
                    "por texto, responda SOMENTE com este " +
                    "JSON, sem texto fora dele: " +
                    "{\"notebook_acao\":{\"nome\":" +
                    "\"notebook_executar\",\"argumentos\":" +
                    "{\"comando\":\"...\"}}}. Nomes: " +
                    "notebook_status, notebook_executar " +
                    "{comando, tipo, timeout_segundos, " +
                    "confirmado}, notebook_listar {caminho}, " +
                    "notebook_ler {caminho}, " +
                    "notebook_escrever {caminho, conteudo, " +
                    "acrescentar, confirmado}, " +
                    "notebook_mouse {acao, x, y, rolagem}, " +
                    "notebook_teclas {texto} ou {teclas}, " +
                    "notebook_tela {}. O aplicativo executa e " +
                    "te devolve o resultado; aí responda " +
                    "normal ou peça a próxima ação do mesmo " +
                    "jeito. Se não precisar agir, responda " +
                    "normal, sem JSON."
            } else ""
            // Equipe de agentes no texto (Lista 3, itens 5/6):
            // ela mesma chama o agente certo ou propõe agente
            // novo respondendo só com o JSON; o aplicativo
            // executa, devolve o resultado e ela continua,
            // com a passagem expansível na conversa.
            val agentContext = AgentTeam.instruction(context) +
                "\nNesta conversa por texto, para chamar um " +
                "agente ou criar um agente novo, responda " +
                "SOMENTE com este JSON, sem texto fora dele: " +
                "{\"agente_acao\":{\"nome\":" +
                "\"chamar_agente\",\"argumentos\":" +
                "{\"agente\":\"Código\",\"tarefa\":" +
                "\"...\"}}}. Nomes: chamar_agente " +
                "{agente, tarefa}, criar_agente {nome, " +
                "descricao, instrucoes}, " +
                "gerar_avatar_agente {agente, descricao} " +
                "(gera avatar pro agente, grátis, ~45s " +
                "entre imagens, logozinha no canto), " +
                "tarefa_segundo_plano {titulo, detalhe}, " +
                "registrar_iniciativa {titulo, detalhe}, " +
                "resumo_do_dia {}, propor_habilidade " +
                "{nome, conteudo}, " +
                "propor_correcao_habilidade {nome, " +
                "conteudo}, plano_tarefa {passos}, " +
                "pesquisa_profunda {consulta}, " +
                "buscar_conversas {consulta}, " +
                "arquivo_editavel {titulo, conteudo}, " +
                "projeto {acao, nome, instrucoes, " +
                "memoria}, foco_pesquisa {foco}, " +
                "organizar_topicos {acao} (acao=organizar " +
                "para organizar; acao=consultar quando ele " +
                "perguntar se já organizou/falta muito — " +
                "consultar NÃO lança de novo). Tarefa " +
                "longa: segundo plano e avisar; antes de tarefa " +
                "longa de vários passos: plano_tarefa e " +
                "esperar aprovação; sequência que acertou: " +
                "propor_habilidade; pergunta sobre " +
                "conversa antiga: buscar_conversas. " +
                "O aplicativo executa " +
                "e te devolve o resultado; aí responda normal " +
                "juntando o que voltou, ou peça a próxima " +
                "ação. Criar agente: o aplicativo mostra a " +
                "proposta e pede o Sim dele na tela; não " +
                "diga que salvou antes da confirmação. Se " +
                "não precisar de agente, responda normal, " +
                "sem JSON."
            val focusContext = when (
                Lista4.researchFocus(context)
            ) {
                "videos" -> "Foco de pesquisa dele: só " +
                    "vídeos, com links de vídeo."
                "precos" -> "Foco de pesquisa dele: " +
                    "comparar preços, com valores e lojas."
                "noticias" -> "Foco de pesquisa dele: " +
                    "notícias recentes, com datas."
                "simples" -> "Explique de forma bem simples, " +
                    "passo a passo."
                else -> ""
            }
            val attemptContext = listOf(
                extraWebContext, notebookContext, tvContext,
                agentContext, focusContext
            ).filter { it.isNotBlank() }.joinToString("\n\n")
            // Visão do notebook no texto (v3.10): a imagem
            // atual da tela dele entra na requisição quando
            // o modelo aceita imagem; senão, aviso honesto
            // no contexto para ela não inventar o que viu.
            val textModelSeesImage = provider.id == "gemini" ||
                Regex(
                    "gemini|vision|-vl|vl-|gpt-4o|claude|" +
                        "pixtral|llava|qwen.*vl|internvl|minicpm-v"
                ).containsMatchIn(effectiveModel.lowercase())
            var textHistory = history
            if (notebookIntent && Notebook.isPaired(context)) {
                if (textModelSeesImage) {
                    val frame = withContext(Dispatchers.IO) {
                        Notebook.captureVisionJpegBase64(context)
                    }
                    if (frame != null) {
                        textHistory = history + ChatMessage(
                            role = "user",
                            text = "[Imagem atual da tela do " +
                                "notebook para você enxergar. " +
                                "Ache o item nela e aja com " +
                                "notebook_mouse (x/y de 0 a " +
                                "1000) pelo JSON; confira na " +
                                "próxima imagem.]",
                            attachments = listOf(
                                Attachment(
                                    name = "notebook.jpg",
                                    mimeType = "image/jpeg",
                                    dataUrl = "data:image/jpeg;" +
                                        "base64," + frame
                                )
                            )
                        )
                    }
                }
            }
            // Modelo certo por tarefa + pensar mais (item 6):
            // só dentro dos modelos do provedor que ele já
            // escolheu; o padrão dele não muda.
            val routedModel = run {
                if (!Lista4.modelRouting(context) &&
                    !Lista4.thinkMore(context)
                ) {
                    effectiveModel
                } else {
                    val lastText = textHistory
                        .lastOrNull { it.role == "user" }
                        ?.text.orEmpty().lowercase()
                    val hasImage = textHistory.any { msg ->
                        msg.attachments.any { it.isImage }
                    }
                    val hard = Lista4.thinkMore(context) ||
                        lastText.length > 280 ||
                        Regex(
                            "explica|analisa|compara|planeja|" +
                                "codigo|código|por que|porque"
                        ).containsMatchIn(lastText)
                    val models = provider.models
                    when {
                        hasImage -> models.firstOrNull {
                            Regex(
                                "vision|-vl|vl-|gemini|gpt-4o|" +
                                    "pixtral|llava"
                            ).containsMatchIn(it.lowercase())
                        } ?: effectiveModel
                        hard -> models.firstOrNull {
                            Regex(
                                "ultra|pro|reason|think|kimi|" +
                                    "deepseek|qwen.*max|550b|120b"
                            ).containsMatchIn(it.lowercase())
                        } ?: effectiveModel
                        else -> models.firstOrNull {
                            Regex(
                                "flash|mini|light|fast|turbo|" +
                                    "8b|7b|small"
                            ).containsMatchIn(it.lowercase())
                        } ?: effectiveModel
                    }
                }
            }
            var (finalText, errorText, errorCode) =
                runAttempt(provider, routedModel, textHistory, folderContext, attemptContext)
            var via: String? = if (
                routedModel != effectiveModel
            ) {
                provider.name + " · " + routedModel +
                    " (modelo certo pra tarefa)"
            } else null
            var activeProvider = provider
            var activeModel = routedModel
            val notebookActions = mutableListOf<String>()
            // Troca automática: cota estourada (429) tenta o próximo provedor com chave.
            if (finalText.isEmpty() && errorCode == 429 && autoFallback) {
                val candidates = PROVIDERS.filter { candidate ->
                    candidate.id != provider.id &&
                        candidate.isReady(
                            store.getKey(candidate.id), store.getExtra(candidate.id)
                        )
                }
                for (candidate in candidates) {
                    val candidateModel = modelByProvider[candidate.id].orEmpty().let {
                        if (it == CUSTOM_MODEL) {
                            customModelByProvider[candidate.id].orEmpty().trim()
                        } else it
                    }.ifBlank { candidate.models.firstOrNull().orEmpty() }
                    if (candidateModel.isBlank()) continue
                    streamingText = ""
                    val attempt = runAttempt(
                        candidate, candidateModel, textHistory,
                        folderContext, attemptContext
                    )
                    if (attempt.first.isNotEmpty()) {
                        finalText = attempt.first
                        errorText = null
                        activeProvider = candidate
                        activeModel = candidateModel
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

            if (errorText == null) {
                var loopHistory = textHistory
                var steps = 0
                while (steps < 12) {
                    val jsonText = finalText
                        .substringAfter("{", "")
                        .let { if (it.isBlank()) "" else "{$it" }
                        .substringBeforeLast("}", "")
                        .let { if (it.isBlank()) "" else "$it}" }
                    val action = try {
                        if (jsonText.isBlank()) null
                        else org.json.JSONObject(jsonText)
                            .let {
                                it.optJSONObject("notebook_acao")
                                    ?: it.optJSONObject("tv_acao")
                                    ?: it.optJSONObject("agente_acao")
                            }
                    } catch (_: Exception) {
                        null
                    } ?: break
                    val name = action.optString("nome")
                    val allowedHere =
                        (notebookIntent &&
                            name in Notebook.toolNames) ||
                            (tvIntent &&
                                name in TvControl.toolNames) ||
                            name == "chamar_agente" ||
                            name == "criar_agente" ||
                            name == "gerar_avatar_agente" ||
                            name in setOf(
                                "tarefa_segundo_plano",
                                "registrar_iniciativa",
                                "resumo_do_dia",
                                "propor_habilidade",
                                "propor_correcao_habilidade",
                                "plano_tarefa",
                                "pesquisa_profunda",
                                "buscar_conversas",
                                "arquivo_editavel", "projeto",
                                "foco_pesquisa",
                                "organizar_topicos"
                            )
                    if (!allowedHere) {
                        break
                    }
                    steps++
                    streamingText = ""
                    val args = action.optJSONObject(
                        "argumentos"
                    ) ?: org.json.JSONObject()
                    val result = withContext(Dispatchers.IO) {
                        PhoneControl.execute(context, name, args)
                    }
                    notebookActions.addAll(
                        pendingCallActions.toList()
                    )
                    pendingCallActions.clear()
                    if (result.optBoolean(
                            "precisa_confirmacao", false
                        )
                    ) {
                        if (name == "criar_agente") {
                            // Proposta conferida + Sim dele
                            // na tela (Lista 3, item 6).
                            pendingAgentCreate = args.toString()
                            pendingChoiceLabel =
                                "Salvar o agente " +
                                    args.optString("nome") + "?"
                            finalText = "Montei o agente " +
                                "novo para você conferir:\n\n" +
                                result.optString("proposta") +
                                "\n\nSalvar esse agente? " +
                                "Toque em Sim ou Não aqui " +
                                "embaixo. Se quiser mudar " +
                                "algo, toque Não e me diga " +
                                "o que ajustar."
                        } else if (name in setOf(
                                "propor_habilidade",
                                "propor_correcao_habilidade",
                                "pesquisa_profunda"
                            )
                        ) {
                            pendingLista4Text =
                                name to args.toString()
                            pendingChoiceLabel =
                                "Confirmar?"
                            finalText = result
                                .optString("proposta")
                                .ifBlank {
                                    result.optString("falar")
                                }
                                .ifBlank {
                                    result.optString("mensagem")
                                } +
                                "\n\nToque em Sim ou Não " +
                                "aqui embaixo."
                        } else {
                            pendingNotebookText =
                                name to args.toString()
                            pendingChoiceLabel =
                                "Confirmar no notebook?"
                            finalText = "Isso é uma ação " +
                                "sensível no notebook. Você " +
                                "confirma? Toque em Sim ou Não " +
                                "aqui embaixo."
                        }
                        break
                    }
                    val resultFrame =
                        if (textModelSeesImage &&
                            name in Notebook.toolNames
                        ) {
                            withContext(Dispatchers.IO) {
                                Notebook
                                    .captureVisionJpegBase64(
                                        context
                                    )
                            }
                        } else {
                            null
                        }
                    loopHistory = loopHistory.filterNot {
                        it.text.startsWith(
                            "[Imagem atual da tela do notebook"
                        )
                    } + listOf(
                        ChatMessage(
                            role = "assistant", text = finalText
                        ),
                        ChatMessage(
                            role = "user",
                            text = "[Resultado da ação " +
                                "executada pelo aplicativo] " +
                                result.toString() +
                                "\nContinue: responda normal " +
                                "com o que foi confirmado, ou " +
                                "peça a próxima ação em JSON." +
                                if (resultFrame != null) {
                                    " A imagem anexada é a tela " +
                                        "atual do notebook: " +
                                        "enxergue e confira."
                                } else if (!textModelSeesImage &&
                                    name in Notebook.toolNames
                                ) {
                                    " Este modelo não aceita " +
                                        "imagem: você está sem " +
                                        "enxergar a tela do " +
                                        "notebook; não invente " +
                                        "o que não viu."
                                } else {
                                    ""
                                },
                            attachments = if (resultFrame != null) {
                                listOf(
                                    Attachment(
                                        name = "notebook.jpg",
                                        mimeType = "image/jpeg",
                                        dataUrl = "data:image/" +
                                            "jpeg;base64," +
                                            resultFrame
                                    )
                                )
                            } else {
                                emptyList()
                            }
                        )
                    )
                    val next = runAttempt(
                        activeProvider, activeModel, loopHistory,
                        folderContext, attemptContext
                    )
                    if (next.first.isBlank()) {
                        errorText = next.second
                        break
                    }
                    finalText = next.first
                }
            }

            when {
                finalText.isNotEmpty() -> {
                    appendAssistant(
                        finalText, via, notebookActions
                    )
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
        quote: Pair<String, String>? = null,
        /** Pesquisa pedida falando na chamada (v2.3): consulta + resultados. */
        callSearch: Pair<String, List<WebResult>>? = null,
        /** Contexto pronto para o modelo (pesquisa da chamada ou falha dela). */
        extraWebContext: String = ""
    ) {
        val trimmed = text.trim()
        if ((trimmed.isEmpty() && attachments.isEmpty()) || sending) return

        // Atualizar o aplicativo por texto (v3.14): ele pediu
        // e ela não fez. O aplicativo executa a própria
        // atualização até o fim, sem depender do modelo —
        // nem de modelo/chave escolhidos.
        if (attachments.isEmpty() &&
            PhoneControl.isUpdateAppRequest(trimmed)
        ) {
            val conv = ensureConversation()
            conv.messages.add(
                ChatMessage(
                    role = "user", text = trimmed,
                    quotedText = quote?.second,
                    quotedAuthor = quote?.first
                )
            )
            if (conv.title == "Nova conversa") {
                conv.title = trimmed.take(42)
            }
            conv.updatedAt = System.currentTimeMillis()
            messagesVersion++
            persistConversations()
            sending = true
            callStatus = "Atualizando o aplicativo..."
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    PhoneControl.execute(
                        context, "atualizar_aplicativo",
                        JSONObject()
                    )
                }
                PhoneControl.finishTask()
                val reply = result.optString("falar")
                    .ifBlank {
                        result.optString("mensagem")
                    }
                val actions = pendingCallActions.toList()
                pendingCallActions.clear()
                conv.messages.add(
                    ChatMessage(
                        role = "assistant", text = reply,
                        actions = actions
                    )
                )
                conv.updatedAt = System.currentTimeMillis()
                messagesVersion++
                persistConversations()
                sending = false
                onAssistantDone?.invoke(reply)
            }
            return
        }

        // Confirmação de pesquisa no texto (v3.16): só
        // quando a mensagem vai pesquisar de verdade
        // (internet ligada ou pedido claro) e a regra
        // dele pede confirmação. Conversa comum não
        // ganha Sim/Não.
        if (!callActive && attachments.isEmpty() &&
            (webSearch ||
                CallSearch.isSearchRequest(trimmed)) &&
            (CommandToggles.isOn(
                context, "confirmar_pesquisa"
            ) || CallSearch.ruleRequiresConfirmation(
                regras
            ) || CallSearch.ruleRequiresConfirmation(
                brainText()
            )) &&
            !bypassSearchConfirm
        ) {
            val query = CallSearch.extractQuery(trimmed)
            pendingSearchQuery = query
            pendingChoiceLabel =
                "Pesquisar \"$query\" na internet?"
            callStatus = "Posso pesquisar \"$query\"?"
            ActionSteps.record(
                context,
                ActionSteps.Side.CELULAR,
                "Aguardando confirmação para pesquisar",
                "Regra dele: confirmar antes de pesquisar.",
                "Consulta: $query",
                ActionSteps.Status.FAZENDO
            )
            pendingSearchAction = {
                bypassSearchConfirm = true
                sendMessage(
                    text, attachments, onAssistantDone,
                    quote, callSearch, extraWebContext
                )
            }
            return
        }
        if (!callActive) bypassSearchConfirm = false

        if (providerRemoved) {
            val conv = ensureConversation()
            conv.messages.add(ChatMessage(role = "user", text = trimmed, attachments = attachments, quotedText = quote?.second, quotedAuthor = quote?.first))
            if (conv.title == "Nova conversa" && trimmed.isNotEmpty()) conv.title = trimmed.take(42)
            messagesVersion++
            persistConversations()
            generateResponse(conv, onAssistantDone)
            return
        }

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
        if (provider.needsKey && apiKey.isNullOrBlank()) {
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
        themeSound(sent = true)
        if (conv.title == "Nova conversa" && trimmed.isNotEmpty()) conv.title = trimmed.take(42)
        // Links da pesquisa pedida na chamada entram na conversa logo
        // depois da pergunta, igual ao chat: YouTube vira player e site
        // vira cartão de prévia. URL já presente não duplica.
        if (callSearch != null && callSearch.second.isNotEmpty()) {
            val alreadyThere = conv.messages
                .flatMap { CallSearch.extractUrls(it.text) }.toSet()
            val fresh = callSearch.second.filter { it.url !in alreadyThere }
            if (fresh.isNotEmpty()) {
                conv.messages.add(
                    ChatMessage(
                        role = "assistant",
                        text = CallSearch.linksMessage(callSearch.first, fresh)
                    )
                )
            }
        }
        conv.updatedAt = System.currentTimeMillis()
        messagesVersion++
        persistConversations()
        generateResponse(conv, onAssistantDone, extraWebContext)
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
        deleteAudioFiles(conv.messages.drop(userIdx + 1))
        while (conv.messages.size > userIdx + 1) {
            conv.messages.removeAt(conv.messages.size - 1)
        }
        messagesVersion++
        persistConversations()
        generateResponse(conv)
    }

    /** Refazer daqui (item 9): nova conversa a partir
     * desta mensagem, sem apagar o resto da original. */
    fun branchFromMessage(msg: ChatMessage) {
        val conv = activeConversation() ?: return
        val idx = conv.messages.indexOfFirst { it.id == msg.id }
        if (idx < 0) return
        val branched = Conversation(
            title = conv.title + " (refazer daqui)",
            messages = conv.messages.take(idx + 1)
                .map { it.copy() }.toMutableList(),
            folders = conv.folders.toMutableList(),
            themeId = conv.themeId
        )
        conversations.add(0, branched)
        activeConversationId = branched.id
        messagesVersion++
        persistConversations()
        toast("Nova conversa a partir daqui. " +
            "A original ficou guardada.")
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
        deleteAudioFiles(conv.messages.drop(idx))
        while (conv.messages.size > idx) conv.messages.removeAt(conv.messages.size - 1)
        messagesVersion++
        persistConversations()
        sendMessage(newText, attachments, quote = quote)
    }

    /** Apagar uma mensagem só (a nota da pasta reflete na sincronização). */
    fun deleteMessage(msg: ChatMessage) {
        val conv = activeConversation() ?: return
        deleteAudioFiles(listOf(msg))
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

    // Câmera ao vivo na chamada (item 13): ele liga, aponta
    // pro ambiente e ela enxerga; sem gravar nada.
    var launchCameraPermission by remember {
        mutableStateOf<(() -> Unit)?>(null)
    }
    fun toggleLiveCamera() {
        if (liveCameraOn) {
            LiveCamera.stop()
            liveCameraOn = false
            return
        }
        if (!callUsesLive) {
            toast(
                "A câmera ao vivo funciona na chamada " +
                    "ao vivo (Gemini)."
            )
            return
        }
        if (!LiveCamera.hasPermission(context)) {
            launchCameraPermission?.invoke()
            return
        }
        liveCameraOn = true
        LiveCamera.start(
            context,
            onFrame = { frame ->
                liveCall?.sendVideoFrame(frame)
            },
            onError = { message ->
                scope.launch {
                    liveCameraOn = false
                    toast(message)
                }
            }
        )
        liveCall?.sendTextContext(
            "[Mensagem do aplicativo: ele ligou a câmera " +
                "ao vivo e está apontando pro ambiente. " +
                "Você enxerga os quadros; converse sobre " +
                "o que está vendo quando ele perguntar.]",
            turnComplete = false
        )
    }

    val cameraPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) toggleLiveCamera()
            else toast("Permissão de câmera negada.")
        }
    SideEffect {
        launchCameraPermission = {
            cameraPermissionLauncher.launch(
                Manifest.permission.CAMERA
            )
        }
    }

    // Resposta falada: TTS do Gemini na voz escolhida (Configurações ->
    // Voz) se houver chave; sem chave do Gemini, voz do aparelho.
    fun speakReply(
        rawText: String,
        voiceName: String = geminiVoice,
        onFinished: () -> Unit
    ) {
        // Link não se lê em voz alta: fica na conversa (player/cartão).
        val text = rawText
            .replace(Regex("\\[([^\\]]+)\\]\\(https?://[^)]+\\)"), "$1")
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("[ \t]+"), " ")
            .trim()
            .ifBlank { "Coloquei os links na conversa." }
        val gen = ++speakGeneration
        lastSpokenByHer = text
        lastSpokenByHerAt = System.currentTimeMillis()
        fun finishOnce() {
            lastSpokenByHerAt = System.currentTimeMillis()
            if (gen == speakGeneration) onFinished()
        }
        // Uma reprodução por vez: para TTS/player anteriores.
        speaker.stop()
        activePcmPlayer?.stop()
        activePcmPlayer = null
        val geminiKey = store.getKey("gemini")
        // Lista 7: na chamada, quem atende é o provedor
        // escolhido. Outro provedor não usa TTS do Gemini
        // escondido; usa a voz do aparelho. Fora da chamada,
        // ouvir mensagem/prévia mantém a voz Gemini escolhida.
        if (geminiKey.isNullOrBlank() ||
            (callActive && currentProvider().id != "gemini")
        ) {
            speaker.speak(text) { finishOnce() }
            return
        }
        scope.launch {
            try {
                val pcm = withContext(Dispatchers.IO) {
                    try {
                        GeminiApi.textToSpeechPcm(
                            geminiKey, GEMINI_TTS_MODELS[0], text, voiceName
                        )
                    } catch (_: Exception) {
                        GeminiApi.textToSpeechPcm(
                            geminiKey, GEMINI_TTS_MODELS[1], text, voiceName
                        )
                    }
                }
                if (gen != speakGeneration) return@launch
                val player = PcmPlayer(24000)
                activePcmPlayer = player
                withContext(Dispatchers.IO) {
                    player.write(pcm)
                    // Espera o áudio tocar (24 kHz, 16-bit mono = 48000 bytes/s).
                    kotlinx.coroutines.delay((pcm.size * 1000L / 48000L) + 250)
                    player.stop()
                }
                if (activePcmPlayer === player) activePcmPlayer = null
                finishOnce()
            } catch (e: Exception) {
                val message = "A voz do Gemini falhou: " +
                    (e.message ?: "erro sem detalhe") +
                    ". Usando a voz do aparelho."
                FailureLog.recordDetailed(
                    context,
                    lastCallSpeech.ifBlank { "Voz da resposta" },
                    message
                )
                if (callActive) callStatus = message
                if (gen == speakGeneration) {
                    speaker.speak(text) { finishOnce() }
                }
            }
        }
    }

    /** Prévia de uma voz na página Configurações -> Voz. */
    // Captura/autorrolagem (v2.7): registrados aqui porque usam
    // ensureConversation/persistConversations/speakReply.
    LaunchedEffect(Unit) {
        // Captura de tela pedida falando (v2.7): imagem na conversa.
        Notebook.onScreenCaptured = { path ->
            PhoneControl.onScreenshot?.invoke(path)
        }
        PhoneControl.onScreenshot = { path ->
            scope.launch {
                try {
                    val bitmap = android.graphics.BitmapFactory
                        .decodeFile(path)
                    if (bitmap != null) {
                        val scaled = if (bitmap.width > 720) {
                            android.graphics.Bitmap.createScaledBitmap(
                                bitmap,
                                720,
                                (bitmap.height * 720f / bitmap.width)
                                    .toInt().coerceAtLeast(1),
                                true
                            )
                        } else bitmap
                        val out = java.io.ByteArrayOutputStream()
                        scaled.compress(
                            android.graphics.Bitmap.CompressFormat.JPEG,
                            62,
                            out
                        )
                        val dataUrl = "data:image/jpeg;base64," +
                            Base64.encodeToString(
                                out.toByteArray(), Base64.NO_WRAP
                            )
                        val conv = ensureConversation()
                        conv.messages.add(
                            ChatMessage(
                                role = "assistant",
                                text = "Captura da tela:",
                                attachments = listOf(
                                    Attachment(
                                        name = "captura-da-tela.jpg",
                                        mimeType = "image/jpeg",
                                        dataUrl = dataUrl
                                    )
                                )
                            )
                        )
                        conv.updatedAt = System.currentTimeMillis()
                        messagesVersion++
                        persistConversations()
                    }
                } catch (_: Exception) {
                }
            }
        }
        // Ideia anotada falando (v2.8): aparece na conversa e,
        // com a pasta ligada, vai para a nota Ideias da pasta.
        PhoneControl.onIdea = { idea ->
            scope.launch {
                if (idea.isNotBlank()) {
                    val conv = ensureConversation()
                    conv.messages.add(
                        ChatMessage(
                            role = "assistant",
                            text = "Ideia anotada: $idea"
                        )
                    )
                    conv.updatedAt = System.currentTimeMillis()
                    messagesVersion++
                    persistConversations()
                    if (saveFolderEnabled &&
                        saveFolderUri.isNotBlank()
                    ) {
                        val uri = saveFolderUri
                        withContext(Dispatchers.IO) {
                            try {
                                // Arquivo próprio por ideia (não
                                // sobrescreve as anteriores).
                                Folders.saveTextFile(
                                    context,
                                    FolderRef(uri, saveFolderName),
                                    "Ideia " +
                                        System.currentTimeMillis() +
                                        ".md",
                                    "# Ideia\n\n$idea\n"
                                )
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
            }
        }
        // Leitura da autorrolagem (v2.7): na ao vivo injeta na
        // sessão para ela ler; na comum, lê em voz alta aqui.
        PhoneControl.onAutoScrollText = { text ->
            scope.launch {
                if (!callActive) return@launch
                if (callUsesLive) {
                    liveCall?.sendTextContext(
                        "[Mensagem do aplicativo: conteúdo novo da " +
                            "tela durante a autorrolagem. Leia em voz " +
                            "alta de forma direta, sem repetir o que " +
                            "já leu e sem explicar demais.]\n" + text
                    )
                } else if (!CallModes.voiceSilenced) {
                    speakReply(text) {}
                }
            }
        }
    }

    fun previewVoice(voiceName: String, onFinished: () -> Unit) {
        if (store.getKey("gemini").isNullOrBlank()) {
            toast(
                "Salve a chave do Google Gemini em Provedores para ouvir " +
                    "as vozes. Sem ela, o app usa a voz do aparelho."
            )
            onFinished()
            return
        }
        speakReply(
            "Olá! Eu sou a voz $voiceName. Assim eu leio as mensagens " +
                "para você.",
            voiceName = voiceName,
            onFinished = onFinished
        )
    }

    // ---- Ditado pelo microfone (v2.9) ----
    // Pedido dele: "não quero que apareça mais o áudio. Quero que
    // só converta o que eu falo, vira só palavra." O microfone da
    // caixa de digitar transcreve e coloca o texto na caixa, para
    // ele revisar e enviar. Nenhum balão de áudio novo; mensagens
    // de voz antigas continuam tocando normalmente.

    /** Junta o texto ditado ao que já estava na caixa. */
    fun appendDictation(text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        val base = dictationBaseInput.trimEnd()
        input = if (base.isBlank()) clean else "$base $clean"
    }

    // Reserva sem chave Gemini/Groq: reconhecedor do aparelho,
    // escrevendo na caixa enquanto ele fala.
    val dictationRecognizer = remember {
        VoiceRecognizer(
            context = context,
            onPartial = { partial ->
                val base = dictationBaseInput.trimEnd()
                input = if (base.isBlank()) partial.trim()
                    else "$base ${partial.trim()}"
            },
            onFinal = { spoken ->
                appendDictation(spoken)
                voiceRecording = false
                dictationUsesDevice = false
            },
            onErrorPt = { msg ->
                if (voiceRecording && dictationUsesDevice) {
                    toast(msg)
                }
                voiceRecording = false
                dictationUsesDevice = false
            },
            onListeningChanged = { }
        )
    }
    DisposableEffect(Unit) {
        onDispose { dictationRecognizer.stop() }
    }

    fun startVoiceRecording() {
        if (sending) {
            toast("Espere a resposta terminar para ditar.")
            return
        }
        if (dictationTranscribing) return
        withMicPermission {
            dictationBaseInput = input
            val hasTranscribeKey =
                !store.getKey("gemini").isNullOrBlank() ||
                    !store.getKey("groq").isNullOrBlank()
            voiceRecordingStartedAt = System.currentTimeMillis()
            voiceRecording = true
            if (hasTranscribeKey) {
                // Grava e transcreve com Gemini/Groq (qualidade e
                // ditado longo, ele para quando quiser).
                dictationUsesDevice = false
                wavRecorder.start()
            } else {
                dictationUsesDevice = true
                dictationRecognizer.start()
            }
        }
    }

    fun cancelVoiceRecording() {
        voiceRecording = false
        if (dictationUsesDevice) {
            dictationUsesDevice = false
            dictationRecognizer.stop()
            input = dictationBaseInput
        } else {
            wavRecorder.cancel()
        }
        toast("Ditado cancelado.")
    }

    /**
     * Termina o ditado e coloca SÓ o texto na caixa de digitar.
     * O áudio não é salvo nem aparece na conversa.
     */
    fun sendVoiceMessage() {
        if (!voiceRecording) return
        if (dictationUsesDevice) {
            // O reconhecedor entrega o texto final na caixa.
            dictationRecognizer.finishListening()
            return
        }
        voiceRecording = false
        dictationTranscribing = true
        scope.launch {
            try {
                val wav = withContext(Dispatchers.IO) { wavRecorder.stopToWav() }
                // WAV 16 kHz 16-bit mono: 32.000 bytes por segundo.
                val durationMs = ((wav.size - 44).coerceAtLeast(0) * 1000L) / 32000L
                if (durationMs < 400) {
                    toast("Ditado muito curto. Toque no microfone e fale de novo.")
                    return@launch
                }
                val transcript = withContext(Dispatchers.IO) {
                    GeminiApi.transcribeVoiceMessage(
                        geminiKey = store.getKey("gemini"),
                        groqKey = store.getKey("groq"),
                        wavBytes = wav
                    )
                }
                appendDictation(transcript)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                toast(
                    e.message ?: "Não consegui converter a fala em texto. " +
                        "Tente ditar de novo."
                )
            } finally {
                dictationTranscribing = false
            }
        }
    }

    /** Alto-falante numa resposta da IA: toca de novo para parar. */
    fun toggleSpeak(msg: ChatMessage) {
        if (speakingMsgId == msg.id) {
            speakGeneration++
            speaker.stop()
            activePcmPlayer?.stop()
            activePcmPlayer = null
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

    // Links da chamada (v2.3): URLs já colocadas na conversa nesta
    // chamada, para nunca duplicar player/cartão.
    val seenCallUrls = remember { mutableSetOf<String>() }
    // Links mostrados NA TELA da chamada (v2.4), além de caírem na
    // conversa: título -> URL, sem duplicar.
    var callLinkItems by remember {
        mutableStateOf<List<Pair<String, String>>>(emptyList())
    }
    fun showCallLinks(items: List<Pair<String, String>>) {
        // Sem duplicar o mesmo vídeo (music x youtube do mesmo ID).
        fun key(url: String) = CallSearch.youtubeVideoId(url) ?: url
        val known = callLinkItems.map { key(it.second) }.toSet()
        val fresh = items.distinctBy { key(it.second) }
            .filter { key(it.second) !in known }
        if (fresh.isNotEmpty()) callLinkItems = callLinkItems + fresh
    }
    var liveSearchJob by remember { mutableStateOf<Job?>(null) }
    var lastLiveSearchQuery by remember { mutableStateOf("") }
    var lastLiveSearchAt by remember { mutableStateOf(0L) }

    /** Coloca os links da pesquisa na conversa (sem duplicar URL). */
    fun addCallLinksMessage(query: String, results: List<WebResult>) {
        showCallLinks(results.map { it.title to it.url })
        val conv = ensureConversation()
        val alreadyThere = conv.messages
            .flatMap { CallSearch.extractUrls(it.text) }.toSet() + seenCallUrls
        val fresh = results.filter { it.url !in alreadyThere }
        seenCallUrls.addAll(results.map { it.url })
        if (fresh.isEmpty()) return
        conv.messages.add(
            ChatMessage(
                role = "assistant",
                text = CallSearch.linksMessage(query, fresh)
            )
        )
        conv.updatedAt = System.currentTimeMillis()
        messagesVersion++
        persistConversations()
    }

    /** URLs citadas na transcrição da IA caem na conversa (player/cartão). */
    fun addCitedCallLinks(modelText: String) {
        val urls = CallSearch.prepareCitedUrls(
            CallSearch.extractUrls(modelText)
        ).filter { it !in seenCallUrls }
        showCallLinks(urls.map { "" to it })
        if (urls.isEmpty()) return
        val conv = ensureConversation()
        val alreadyThere = conv.messages
            .flatMap { CallSearch.extractUrls(it.text) }.toSet()
        val fresh = urls.filter { it !in alreadyThere }
        seenCallUrls.addAll(urls)
        if (fresh.isEmpty()) return
        conv.messages.add(
            ChatMessage(
                role = "assistant",
                text = CallSearch.citedLinksMessage(fresh)
            )
        )
        conv.updatedAt = System.currentTimeMillis()
        messagesVersion++
        persistConversations()
    }

    lateinit var callRecognizer: VoiceRecognizer
    fun startListeningInCall(force: Boolean = false) {
        if (!force && !currentCallActive) return
        callStatus = "Ouvindo... pode falar"
        callRecognizer.start()
    }

    /** Resposta da chamada comum: fala e volta a ouvir. */
    fun onCommonCallReply(reply: String) {
        if (!currentCallActive) return
        // Modo quieta/vídeo/espera (v2.8): ela faz e mostra na
        // tela, mas não fala. "continuar" sai do modo.
        if (CallModes.voiceSilenced && reply.isNotBlank()) {
            callTranscript = reply.take(280)
            callStatus = "${callMode.label} — fale " +
                "\"continuar\" para desativar"
            showCallLinks(
                CallSearch.prepareCitedUrls(CallSearch.extractUrls(reply))
                    .map { "" to it }
            )
            startListeningInCall()
            return
        }
        if (reply.isBlank()) {
            callStatus = "Não consegui responder. Veja o erro na conversa."
            startListeningInCall()
        } else {
            callStatus = "Falando..."
            callTranscript = reply.take(280)
            showCallLinks(
                CallSearch.prepareCitedUrls(CallSearch.extractUrls(reply))
                    .map { "" to it }
            )
            commonSpeaking = true
            speakReply(reply) {
                commonSpeaking = false
                scope.launch {
                    kotlinx.coroutines.delay(350)
                    if (currentCallActive) {
                        startListeningInCall()
                    }
                }
            }
            scope.launch {
                kotlinx.coroutines.delay(600)
                if (currentCallActive && commonSpeaking) {
                    startListeningInCall()
                }
            }
        }
    }


    // Controle do celular na chamada comum (v2.5): o modelo responde
    // com uma ação estruturada (JSON), o app executa e devolve o
    // resultado + a tela, em laço, até concluir ou precisar do usuário.
    var pendingCommonControl by remember {
        mutableStateOf<List<ChatMessage>?>(null)
    }
    var pendingCommonControlAt by remember { mutableStateOf(0L) }

    fun runCommonControl(
        spoken: String,
        resume: List<ChatMessage>? = null,
        quote: Pair<String, String>? = null
    ) {
        if (effectiveModel.isBlank() || providerRemoved ||
            (provider.needsKey && store.getKey(provider.id).isNullOrBlank())
        ) {
            // Sem modelo/chave: fluxo normal mostra o erro de sempre.
            callStatus = "Pensando..."
            sendMessage(spoken, emptyList(), { reply -> onCommonCallReply(reply) }, quote = quote)
            return
        }
        val conv = ensureConversation()
        val priorHistory = if (resume == null) {
            openConversationHistory()
        } else {
            emptyList()
        }
        if (resume == null) {
            conv.messages.add(
                ChatMessage(
                    role = "user", text = spoken,
                    quotedText = quote?.second,
                    quotedAuthor = quote?.first
                )
            )
            if (conv.title == "Nova conversa") conv.title = spoken.take(42)
            messagesVersion++
            persistConversations()
        }
        val history = (resume ?: (
            priorHistory + ChatMessage(
                role = "user", text = spoken,
                quotedText = quote?.second,
                quotedAuthor = quote?.first
            )
        )).toMutableList()
        // Visão da tela na chamada comum (v3.4): a cada passo,
        // um quadro atual da tela anexado para modelo que
        // aceita imagem (só o quadro atual, sem acumular, sem
        // guardar na conversa). Sem visão, ela diz curto uma
        // vez e continua pela leitura numerada.
        val modelSeesImage = provider.id == "gemini" ||
            Regex(
                "gemini|vision|-vl|vl-|gpt-4o|claude|pixtral|" +
                    "llava|qwen.*vl|internvl|minicpm-v"
            ).containsMatchIn(effectiveModel.lowercase())
        var visionFailed = false
        var visionNoteSent = false
        callStatus = "Pensando..."
        val gen = callGeneration
        commonControlJob?.cancel()
        commonControlJob = scope.launch {
            var finalSpeech = ""
            var steps = 0
            var jsonRepairAttempts = 0
            // v3.22.1: teto de tempo do turno e troca
            // automática em 429 também na chamada comum,
            // com status visível enquanto espera.
            val turnStartedAt = System.currentTimeMillis()
            var activeCallProvider = currentProvider()
            var activeCallModel = currentModel()
            val triedCallProviders = mutableSetOf(
                activeCallProvider.id
            )
            while (currentCallActive && gen == callGeneration && steps < 30) {
                if (System.currentTimeMillis() -
                    turnStartedAt > 6 * 60_000L
                ) {
                    finalSpeech = "Parei este turno porque " +
                        "passou de 6 minutos esperando o " +
                        "modelo. Me diga como quer continuar."
                    FailureLog.recordDetailed(
                        context, spoken, finalSpeech
                    )
                    break
                }
                steps++
                callStatus = "Pensando... (" +
                    activeCallProvider.name + ")"
                var reply = ""
                var error: String? = null
                var visionAttached = false
                history.removeAll {
                    it.text.startsWith("[Imagem atual da tela")
                }
                if (steps > 1 && !visionFailed &&
                    CommandToggles.isOn(context, "visao_tela") &&
                    PhoneControl.currentPackage() !=
                        context.packageName
                ) {
                    if (modelSeesImage &&
                        ScreenVision.isAvailable(context)
                    ) {
                        val frame = withContext(Dispatchers.IO) {
                            ScreenVision.captureJpegBase64(
                                context, maxWidth = 640, quality = 50
                            )
                        }
                        if (frame != null) {
                            history.add(
                                ChatMessage(
                                    role = "user",
                                    text = "[Imagem atual da tela " +
                                        "para você enxergar " +
                                        "miniaturas, imagens e " +
                                        "vídeo como ele vê. Use " +
                                        "a imagem para entender " +
                                        "e a lista numerada de " +
                                        "ver_tela para agir no " +
                                        "item certo.]",
                                    attachments = listOf(
                                        Attachment(
                                            name = "tela.jpg",
                                            mimeType = "image/jpeg",
                                            dataUrl = "data:image/" +
                                                "jpeg;base64," + frame
                                        )
                                    )
                                )
                            )
                            visionAttached = true
                            ScreenVision.showIndicator(context)
                        }
                    }
                    if (!visionAttached && !visionNoteSent) {
                        visionNoteSent = true
                        val reason = when {
                            !modelSeesImage ->
                                "este modelo não aceita imagem"
                            else -> ScreenVision
                                .unavailableReason(context)
                                .ifBlank { "captura indisponível" }
                        }
                        history.add(
                            ChatMessage(
                                role = "user",
                                text = "[Mensagem do aplicativo: " +
                                    "você está SEM enxergar a " +
                                    "tela nesta chamada comum " +
                                    "($reason). Diga curto, uma " +
                                    "vez só, que está sem " +
                                    "enxergar e continue pela " +
                                    "leitura numerada de " +
                                    "ver_tela, sem inventar " +
                                    "imagem.]"
                            )
                        )
                    }
                }
                // Visão do notebook na chamada comum (v3.10):
                // imagem atual da tela do notebook anexada ao
                // passo, para ela enxergar e agir sozinha.
                history.removeAll {
                    it.text.startsWith("[Imagem atual da tela do notebook")
                }
                val notebookInPlay =
                    CommandToggles.isOn(context, "notebook") &&
                        Notebook.isPaired(context) &&
                        (Regex(
                            "notebook|computador|\\bpc\\b|windows"
                        ).containsMatchIn(spoken.lowercase()) ||
                            history.any {
                                it.text.contains("notebook_")
                            })
                if (notebookInPlay && modelSeesImage &&
                    !visionFailed
                ) {
                    val frame = withContext(Dispatchers.IO) {
                        Notebook.captureVisionJpegBase64(context)
                    }
                    if (frame != null) {
                        history.add(
                            ChatMessage(
                                role = "user",
                                text = "[Imagem atual da tela " +
                                    "do notebook para você " +
                                    "enxergar. Ache o item " +
                                    "nela e aja com " +
                                    "notebook_mouse (x/y de 0 " +
                                    "a 1000); confira na " +
                                    "próxima imagem se deu " +
                                    "certo, sem pedir para ele " +
                                    "guiar você.]",
                                attachments = listOf(
                                    Attachment(
                                        name = "notebook.jpg",
                                        mimeType = "image/jpeg",
                                        dataUrl = "data:image/" +
                                            "jpeg;base64," + frame
                                    )
                                )
                            )
                        )
                    }
                } else if (notebookInPlay && !modelSeesImage &&
                    !visionNoteSent
                ) {
                    visionNoteSent = true
                    history.add(
                        ChatMessage(
                            role = "user",
                            text = "[Mensagem do aplicativo: " +
                                "este modelo não aceita " +
                                "imagem, então você está SEM " +
                                "enxergar a tela do notebook " +
                                "nesta chamada. Diga curto, " +
                                "uma vez só, e continue pelo " +
                                "que as ferramentas do " +
                                "notebook devolverem, sem " +
                                "inventar imagem.]"
                        )
                    )
                }
                if (syncNoteForCommon.isNotBlank()) {
                    history.add(
                        ChatMessage(
                            role = "user",
                            text = syncNoteForCommon
                        )
                    )
                    syncNoteForCommon = ""
                }
                var errorCode = 0
                while (true) {
                    reply = ""
                    error = null
                    errorCode = 0
                    try {
                        val completed =
                            kotlinx.coroutines.withTimeoutOrNull(
                                150_000L
                            ) {
                                ChatApi.streamChat(
                                    provider = activeCallProvider,
                                    apiKey = store.getKey(
                                        activeCallProvider.id
                                    ).orEmpty(),
                                    accountId = store.getExtra(
                                        activeCallProvider.id
                                    ),
                                    model = activeCallModel,
                                    agent = freshAgent(),
                                    history = history.toList(),
                                    webSearch = false,
                                    temperature = temperature,
                                    memoryText = memoryText,
                                    brainText = brainText(),
                                    extraWebContext =
                                        PhoneControl
                                            .commonCallInstruction(
                                                context
                                            )
                                ).collect { event ->
                                    when (event) {
                                        is StreamEvent.Delta ->
                                            Unit
                                        is StreamEvent.Done ->
                                            reply = event.fullText
                                        is StreamEvent.Error -> {
                                            error = event.messagePt
                                            errorCode = event.code
                                        }
                                    }
                                }
                                true
                            }
                        if (completed == null) {
                            error = "o " +
                                activeCallProvider.name +
                                " demorou mais de 2 minutos " +
                                "e meio para responder."
                        }
                    } catch (
                        e: kotlinx.coroutines
                            .CancellationException
                    ) {
                        throw e
                    } catch (e: Exception) {
                        error = e.message
                            ?: "erro ao falar com o provedor"
                    }
                    // Troca automática em 429 (igual ao
                    // texto): próximo provedor pronto, com o
                    // modelo que ele já escolheu para ele.
                    if (errorCode != 429 || !autoFallback ||
                        reply.isNotBlank()
                    ) break
                    val candidate = PROVIDERS.firstOrNull {
                        it.id !in triedCallProviders &&
                            it.isReady(
                                store.getKey(it.id),
                                store.getExtra(it.id)
                            )
                    } ?: break
                    val candidateModel =
                        modelByProvider[candidate.id]
                            .orEmpty().let {
                                if (it == CUSTOM_MODEL) {
                                    customModelByProvider[
                                        candidate.id
                                    ].orEmpty().trim()
                                } else it
                            }.ifBlank {
                                candidate.models
                                    .firstOrNull().orEmpty()
                            }
                    if (candidateModel.isBlank()) {
                        triedCallProviders.add(candidate.id)
                        continue
                    }
                    triedCallProviders.add(candidate.id)
                    callStatus = "Limite no " +
                        activeCallProvider.name +
                        ", tentando " + candidate.name + "..."
                    activeCallProvider = candidate
                    activeCallModel = candidateModel
                    // Reserva sem visão não recebe a imagem.
                    val candidateSeesImage =
                        candidate.id == "gemini" || Regex(
                            "gemini|vision|-vl|vl-|gpt-4o|" +
                                "claude|pixtral|llava|" +
                                "qwen.*vl|internvl|minicpm-v"
                        ).containsMatchIn(
                            candidateModel.lowercase()
                        )
                    if (!candidateSeesImage) {
                        history.removeAll {
                            it.text.startsWith(
                                "[Imagem atual da tela"
                            )
                        }
                        visionAttached = false
                    }
                }
                if (!currentCallActive || gen != callGeneration) {
                    ScreenVision.hideIndicator()
                    return@launch
                }
                if (error != null && visionAttached && !visionFailed) {
                    // Modelo recusou a imagem: tenta de novo sem
                    // enxergar, sem quebrar o controle.
                    visionFailed = true
                    ScreenVision.hideIndicator()
                    history.removeAll {
                        it.text.startsWith("[Imagem atual da tela")
                    }
                    history.add(
                        ChatMessage(
                            role = "user",
                            text = "[Mensagem do aplicativo: o " +
                                "modelo recusou a imagem da tela. " +
                                "Diga curto que está sem " +
                                "enxergar e continue pela " +
                                "leitura numerada.]"
                        )
                    )
                    steps--
                    continue
                }
                if (error != null || reply.isBlank()) {
                    finalSpeech = "Não consegui responder agora pelo " +
                        activeCallProvider.name + " (" +
                        activeCallModel.ifBlank { "sem modelo" } + "): " +
                        (error ?: "o modelo não respondeu.")
                    FailureLog.recordDetailed(context, spoken, finalSpeech)
                    break
                }
                val jsonText = reply.substringAfter("{", "")
                    .let { if (it.isBlank()) "" else "{$it" }
                    .substringBeforeLast("}", "")
                    .let { if (it.isBlank()) "" else "$it}" }
                val parsed = try {
                    if (jsonText.isBlank()) null else JSONObject(jsonText)
                } catch (_: Exception) {
                    null
                }
                if (parsed == null) {
                    val looksLikeJson = reply.trimStart()
                        .startsWith("{") ||
                        reply.contains("\"acao\"") ||
                        reply.contains("```")
                    if (looksLikeJson && jsonRepairAttempts < 1) {
                        jsonRepairAttempts++
                        history.add(
                            ChatMessage(role = "assistant", text = reply)
                        )
                        history.add(
                            ChatMessage(
                                role = "user",
                                text = "[Mensagem do aplicativo: sua " +
                                    "resposta anterior não era JSON " +
                                    "válido. Responda de novo somente " +
                                    "com o JSON pedido, sem markdown.]"
                            )
                        )
                        continue
                    }
                    if (looksLikeJson) {
                        FailureLog.recordDetailed(
                            context, spoken,
                            "O modelo " + activeCallProvider.name +
                                " (" + activeCallModel + ") respondeu " +
                                "fora do formato da chamada duas vezes."
                        )
                        finalSpeech = "O modelo respondeu fora do " +
                            "formato da chamada. Tente falar de novo."
                    } else {
                        finalSpeech = reply
                    }
                    break
                }
                val speech = parsed.optString("falar").trim()
                val action = parsed.optJSONObject("acao")
                if (action == null || action.optString("nome").isBlank()) {
                    finalSpeech = speech.ifBlank { "Pronto." }
                    // v2.9: "posso/confirmo" na fala do modelo NÃO
                    // arma pendência (era armadilha que engolia o
                    // próximo pedido). Pendência só quando o
                    // aplicativo devolve precisa_confirmacao ou
                    // precisa_permissao, abaixo.
                    break
                }
                if (speech.isNotBlank()) callTranscript = speech
                val result = withContext(Dispatchers.IO) {
                    PhoneControl.execute(
                        context,
                        action.optString("nome"),
                        action.optJSONObject("argumentos") ?: JSONObject()
                    )
                }
                if (!currentCallActive || gen != callGeneration) return@launch
                history.add(ChatMessage(role = "assistant", text = reply))
                history.add(
                    ChatMessage(
                        role = "user",
                        text = "[Resultado da ação executada pelo aplicativo] " +
                            result.toString() +
                            "\nContinue executando até concluir " +
                            "o pedido inteiro e conferir o " +
                            "resultado; não pare no caminho. Só " +
                            "pare em confirmação sensível, " +
                            "ambiguidade real ou bloqueio, " +
                            "dizendo curto o que falta."
                    )
                )
                if (result.optBoolean("comando_desligado", false)) {
                    finalSpeech = result.optString("mensagem")
                    break
                }
                if (result.optBoolean("precisa_confirmacao", false)) {
                    pendingCommonControl = history.toList()
                    pendingCommonControlAt = System.currentTimeMillis()
                    finalSpeech = result.optString("falar")
                        .ifBlank { speech }
                        .ifBlank {
                            "Isso é uma ação sensível. " +
                                "Você confirma?"
                        }
                    break
                }
                if (result.optBoolean("precisa_permissao", false)) {
                    finalSpeech = "O controle do celular ainda não está " +
                        "ligado. Abra Configurações, em Controlar o " +
                        "celular, e siga o passo a passo para ligar. " +
                        "Quer que eu abra a tela de acessibilidade?"
                    pendingCommonControl = history.toList()
                    pendingCommonControlAt = System.currentTimeMillis()
                    break
                }
            }
            ScreenVision.hideIndicator()
            PhoneControl.finishTask()
            if (!currentCallActive || gen != callGeneration) return@launch
            if (finalSpeech.isBlank()) {
                finalSpeech = "Parei por aqui para não ficar em laço. " +
                    "Me diga como quer continuar."
                FailureLog.recordDetailed(context, spoken, finalSpeech)
            }
            conv.messages.add(
                ChatMessage(
                    role = "assistant", text = finalSpeech,
                    actions = pendingCallActions.toList()
                )
            )
            val hadActions = pendingCallActions.isNotEmpty()
            pendingCallActions.clear()
            if (pendingCommonControl == null &&
                pendingSearchQuery.isBlank()
            ) {
                pendingChoiceLabel = ""
            }
            if (hadActions && appInBackground) {
                notifyCallEvent(
                    context, "Terminei",
                    finalSpeech.ifBlank { "A tarefa da chamada terminou." },
                    silent = CallModes.voiceSilenced
                )
            }
            conv.updatedAt = System.currentTimeMillis()
            messagesVersion++
            persistConversations()
            onCommonCallReply(finalSpeech)
        }
    }


    // ---- Modos/comandos da chamada (v2.8) ----

    /**
     * Fala um aviso do aplicativo na chamada (ao vivo ou comum).
     * Com pedido junto (v2.9), o aviso ao vivo vai sem criar turno
     * novo (turnComplete=false) para não competir com o pedido, e
     * na comum o onDone encaminha o restante depois do aviso.
     */
    fun announceInCall(
        text: String,
        live: Boolean,
        turnComplete: Boolean = true,
        onDone: (() -> Unit)? = null
    ) {
        callTranscript = text
        if (live) {
            val sent = liveCall?.sendTextContext(
                "[Mensagem do aplicativo: diga exatamente isto, " +
                    "sem acrescentar nada: \"$text\"]",
                turnComplete = turnComplete
            ) == true
            if (!sent) callStatus = text
            onDone?.invoke()
        } else {
            callStatus = "Falando..."
            speakReply(text) {
                if (onDone != null) onDone()
                else if (currentCallActive) startListeningInCall()
            }
        }
    }

    /** Chavinha ligada? (Configurações → Comandos ativos, v3.0) */
    fun toggleOn(id: String): Boolean =
        CommandToggles.isOn(context, id)

    /**
     * Ela enxerga a tela (v3.4): durante o controle na chamada
     * ao vivo, manda quadros pequenos da tela (JPEG ~1/s) como
     * vídeo em tempo real do Gemini, com indicador visível por
     * cima das outras telas. Só durante controle pedido, nunca
     * a tela do próprio Chat, para ao pausar/encerrar e nada
     * fica guardado. Sem permissão/chavinha, ela diz curto uma
     * vez que está sem enxergar e continua pela leitura
     * numerada, sem quebrar o que já funciona.
     */
    fun startScreenVision() {
        if (!callUsesLive || !currentCallActive) return
        if (!ScreenVision.isAvailable(context)) {
            if (!visionUnavailableAnnounced) {
                visionUnavailableAnnounced = true
                val reason = ScreenVision.unavailableReason(context)
                liveCall?.sendTextContext(
                    "[Mensagem do aplicativo: você está SEM " +
                        "enxergar a tela agora ($reason). Diga " +
                        "curto, uma vez só, que está sem " +
                        "enxergar e continue pela leitura " +
                        "numerada da tela, sem inventar imagem " +
                        "que não viu.]",
                    turnComplete = false
                )
                callStatus = "Sem enxergar a tela: seguindo pela " +
                    "leitura numerada."
            }
            return
        }
        visionUntil = System.currentTimeMillis() + 120_000L
        if (visionJob?.isActive == true) return
        val gen = callGeneration
        visionJob = scope.launch {
            var failures = 0
            while (currentCallActive && gen == callGeneration &&
                System.currentTimeMillis() < visionUntil
            ) {
                if (PhoneControl.currentPackage() ==
                        context.packageName ||
                    PhoneControl.currentPackage().isBlank()
                ) {
                    // Tela do próprio Chat: não captura.
                    // Toque dele NÃO pausa a visão (v3.14,
                    // uso compartilhado).
                    ScreenVision.hideIndicator()
                    kotlinx.coroutines.delay(700)
                    continue
                }
                val frame = withContext(Dispatchers.IO) {
                    ScreenVision.captureJpegBase64(context)
                }
                if (!currentCallActive || gen != callGeneration) {
                    break
                }
                if (frame == null) {
                    failures++
                    if (failures >= 3) {
                        ScreenVision.hideIndicator()
                        if (!visionUnavailableAnnounced) {
                            visionUnavailableAnnounced = true
                            liveCall?.sendTextContext(
                                "[Mensagem do aplicativo: a " +
                                    "captura da tela falhou " +
                                    "(tela protegida ou Android " +
                                    "bloqueou). Diga curto que " +
                                    "está sem enxergar e continue " +
                                    "pela leitura numerada.]",
                                turnComplete = false
                            )
                            callStatus = "Sem enxergar a tela " +
                                "agora: seguindo pela leitura " +
                                "numerada."
                        }
                        break
                    }
                } else {
                    failures = 0
                    val sent = liveCall?.sendVideoFrame(frame) == true
                    if (sent) {
                        ScreenVision.showIndicator(context)
                    } else {
                        ScreenVision.hideIndicator()
                    }
                }
                kotlinx.coroutines.delay(1000)
            }
            ScreenVision.hideIndicator()
        }
    }

    /** Para de enxergar (pausou, encerrou, trocou de chamada). */
    fun stopScreenVision() {
        visionUntil = 0L
        visionJob?.cancel()
        visionJob = null
        ScreenVision.hideIndicator()
    }

    /**
     * Ela enxerga a tela do notebook (v3.10): quadros da
     * captura do notebook entram na sessão Live como
     * vídeo, igual à tela do celular — antes a captura só
     * aparecia para ele e ele precisava guiar ela. Começa
     * quando ela usa uma ferramenta do notebook e segue
     * por um tempo, para ela olhar antes/depois de agir.
     */
    fun startNotebookVision() {
        if (!callUsesLive || !currentCallActive) return
        if (!Notebook.isPaired(context) ||
            !CommandToggles.isOn(context, "notebook")
        ) {
            return
        }
        notebookVisionUntil =
            System.currentTimeMillis() + 120_000L
        if (notebookVisionJob?.isActive == true) return
        val gen = callGeneration
        notebookVisionJob = scope.launch {
            var announced = false
            while (currentCallActive && gen == callGeneration &&
                System.currentTimeMillis() < notebookVisionUntil
            ) {
                val frame = withContext(Dispatchers.IO) {
                    Notebook.captureVisionJpegBase64(context)
                }
                if (!currentCallActive || gen != callGeneration) {
                    break
                }
                if (frame != null) {
                    val sent =
                        liveCall?.sendVideoFrame(frame) == true
                    if (sent && !announced) {
                        announced = true
                        liveCall?.sendTextContext(
                            "[Mensagem do aplicativo: os " +
                                "quadros de vídeo que você " +
                                "está recebendo agora são da " +
                                "TELA DO NOTEBOOK dele. Você " +
                                "enxerga essa tela: ache o " +
                                "item nela e aja com " +
                                "notebook_mouse (x/y de 0 a " +
                                "1000), conferindo nos " +
                                "próximos quadros se deu " +
                                "certo. Não peça para ele " +
                                "guiar você.]",
                            turnComplete = false
                        )
                    }
                }
                kotlinx.coroutines.delay(2500)
            }
        }
    }

    fun stopNotebookVision() {
        notebookVisionUntil = 0L
        notebookVisionJob?.cancel()
        notebookVisionJob = null
    }

    // Toque dele avançando o modo ensinar (v3.4). Fora do
    // modo ensinar, tocar NÃO pausa ela (v3.14, uso
    // compartilhado): ela se adapta e continua.
    LaunchedEffect(Unit) {
        PhoneControl.onTeachTouch = {
            scope.launch {
                if (!currentCallActive) return@launch
                val now = System.currentTimeMillis()
                if (now - lastTeachTouchAt < 2500) return@launch
                lastTeachTouchAt = now
                ScreenMarkers.hideHighlight()
                callStatus = "Você tocou. Conferindo o próximo passo..."
                if (callUsesLive) {
                    startScreenVision()
                    liveCall?.sendTextContext(
                        "[Mensagem do aplicativo: no modo " +
                            "ensinar, ele TOCOU na tela depois " +
                            "do passo mostrado. Confira com " +
                            "ver_tela se deu certo e mostre o " +
                            "próximo passo (tocar no item, sem " +
                            "tocar por ele), falando curto. Se " +
                            "acabou, diga que terminou.]"
                    )
                } else if (!sending) {
                    runCommonControl(
                        "pronto, toquei. Confira a tela e " +
                            "mostra o próximo passo do modo " +
                            "ensinar, sem tocar por mim"
                    )
                }
            }
        }
    }

    /**
     * Pediu algo desligado na chavinha: diz curto o que está
     * desligado e como ligar, registra em "Não consegui" e não
     * executa — sem travar e sem "entendido, parei" (v3.0).
     */
    fun announceDisabled(
        toggleId: String,
        spoken: String,
        live: Boolean,
        remainder: String = "",
        forward: (String) -> Unit = {}
    ) {
        val toggle = CommandToggles.toggle(toggleId) ?: return
        val msg = CommandToggles.disabledSpeech(toggle)
        FailureLog.record(context, spoken, msg)
        callStatus = msg
        if (remainder.isNotBlank() && !live) {
            announceInCall(msg, live, onDone = { forward(remainder) })
        } else {
            announceInCall(msg, live)
        }
    }

    /**
     * Pedido de autorrolagem SEM ler (v3.0): "autorrolagem pra
     * baixo", "rola devagar sem ler", "só rola". O aplicativo
     * executa direto com ler=false — ela nunca mais diz que
     * precisa estar lendo para rolar. Modo leitura é outro pedido.
     */
    fun isAutoScrollNoReadRequest(spoken: String): Boolean {
        if (PhoneControl.isNegated(spoken)) return false
        val text = CallModes.normalize(spoken)
        if (Regex("\\b(modo leitura|le pra mim|ler em voz alta|leia)\\b")
                .containsMatchIn(text)
        ) return false
        return Regex(
            "\\b(autorrolagem|rola devagar|rolando devagar|" +
                "rolagem lenta|so rola|rola sem ler|" +
                "rolagem sem ler|rola devagarzinho)\\b"
        ).containsMatchIn(text)
    }

    /** Aplica um modo: estado, silêncio da voz e anúncio com a saída. */
    fun applyCallMode(
        mode: CallModes.Mode,
        live: Boolean,
        announce: Boolean = true,
        onDone: (() -> Unit)? = null
    ) {
        CallModes.set(mode)
        callMode = mode
        if (mode == CallModes.Mode.ENSINAR) {
            // Ensinar enxergando a tela junto (v3.4).
            startScreenVision()
        } else {
            ScreenMarkers.hideHighlight()
        }
        if (mode == CallModes.Mode.ESPERA) {
            PhoneControl.pauseAutoScroll()
        }
        if (mode.silencesVoice) {
            // Anuncia primeiro (ele precisa ouvir o que ligou e
            // como desligar); o silêncio vale logo em seguida.
            if (announce) {
                announceInCall(
                    CallModes.announcement(mode), live,
                    turnComplete = onDone == null, onDone = onDone
                )
            } else {
                onDone?.invoke()
            }
            if (live) {
                scope.launch {
                    kotlinx.coroutines.delay(6000)
                    if (currentCallActive &&
                        CallModes.current == mode
                    ) {
                        liveCall?.setVoiceSilenced(true)
                    }
                }
            }
            callStatus = "${mode.label} — fale \"continuar\" " +
                "para desativar"
        } else {
            liveCall?.setVoiceSilenced(false)
            if (announce) {
                announceInCall(
                    CallModes.announcement(mode), live,
                    turnComplete = onDone == null, onDone = onDone
                )
            } else {
                onDone?.invoke()
            }
            callStatus = mode.label
        }
        if (mode == CallModes.Mode.LEITURA) {
            // Modo leitura = autorrolagem lenta lendo (v2.7).
            scope.launch {
                withContext(Dispatchers.IO) {
                    PhoneControl.execute(
                        context,
                        "autorrolagem",
                        JSONObject()
                            .put("acao", "iniciar")
                            .put("velocidade", "lenta")
                            .put("ler", true)
                    )
                    PhoneControl.finishTask()
                }
            }
        }
    }

    /**
     * Sai de qualquer modo/espera na hora (comando atual vence) e
     * destrava o controle junto (v2.9: "continuar" limpa modo E
     * trava de parada).
     */
    fun exitCallMode(
        live: Boolean,
        announce: Boolean = true,
        onDone: (() -> Unit)? = null
    ) {
        CallModes.reset()
        callMode = CallModes.Mode.NENHUM
        ScreenMarkers.hideHighlight()
        PhoneControl.clearStopped()
        liveCall?.setVoiceSilenced(false)
        callStatus = "Ouvindo... pode falar"
        if (announce) {
            announceInCall(
                CallModes.announcement(CallModes.Mode.NENHUM), live,
                turnComplete = onDone == null, onDone = onDone
            )
        } else {
            onDone?.invoke()
        }
    }

    fun commandsCatalogText(): String = CallModes.commandsCatalog(
        controlEnabled = PhoneControlService.isEnabled(context) &&
            CommandToggles.isOn(context, "controlar_celular"),
        bubbleAllowed = CallBubbleService.isEnabled(context),
        notificationsAllowed =
            ChatNotificationListener.isAllowed(context) &&
                CommandToggles.isOn(context, "notificacoes"),
        wakeEnabled = WakeWordService.isEnabled(context),
        disabledLabels = CommandToggles.disabledLabels(context)
            .filter { it != "\"Ei, Chat\" sempre ouvindo" ||
                WakeWordService.isEnabled(context) },
        visionEnabled = ScreenVision.isAvailable(context)
    )

    /** Monta o e-mail para o Trevor com o contexto do momento. */
    fun buildTrevorEmail(spoken: String): Pair<String, String> {
        val version = try {
            context.packageManager
                .getPackageInfo(context.packageName, 0).versionName
        } catch (_: Exception) {
            "?"
        }
        val modelInfo = if (callUsesLive) {
            "Gemini ao vivo ($liveModel)"
        } else {
            "${provider.name} (${effectiveModel.ifBlank { "sem modelo" }})"
        }
        val subject = "Relato do aplicativo Chat (v$version)"
        val body = buildString {
            appendLine("Oi, Trevor! Relato mandado de dentro do aplicativo Chat.")
            appendLine()
            appendLine("Versão do aplicativo: $version")
            appendLine("Provedor/modelo: $modelInfo")
            appendLine("Modo ativo: ${callMode.label}")
            if (!liveError.isNullOrBlank()) {
                appendLine("Erro na tela: $liveError")
            }
            if (callStatus.isNotBlank()) {
                appendLine("Estado da chamada: $callStatus")
            }
            if (lastCallSpeech.isNotBlank()) {
                appendLine("Última fala dele: $lastCallSpeech")
            }
            appendLine("Pedido dele: $spoken")
            appendLine()
            appendLine(
                "(Sem chave de API nem senha neste e-mail. " +
                    "Ele conferiu antes de enviar.)"
            )
        }
        return subject to body
    }

    fun appVersionName(): String = try {
        context.packageManager
            .getPackageInfo(context.packageName, 0).versionName ?: "?"
    } catch (_: Exception) {
        "?"
    }

    /**
     * Mandar a lista do "Não consegui" pro Trevor (v3.1 — relato
     * dele: ela não conseguiu tocar no botão "Mandar pro
     * Trevor"). Abre a página e o e-mail preenchido para ELE
     * confirmar o envio; nunca envia escondido. Devolve a frase
     * do que aconteceu (sucesso ou o motivo curto).
     */
    fun sendFailureListToTrevor(): String {
        sidebarTab = "nao_consegui"
        settingsOpen = true
        callScreenVisible = false
        if (!toggleOn("email_trevor")) {
            return CommandToggles.disabledSpeech(
                CommandToggles.toggle("email_trevor")!!
            )
        }
        if (FailureLog.items(context).isEmpty()) {
            return "A lista está vazia, nada para mandar."
        }
        val version = appVersionName()
        val opened = TrevorEmail.open(
            context,
            "Coisas que ela não conseguiu fazer (Chat v$version)",
            FailureLog.emailBody(context, version)
        )
        return if (opened) {
            "Abri o Não consegui e o e-mail preenchido para o " +
                "Trevor com a lista. Confira e toque em enviar."
        } else {
            "Não consegui abrir o aplicativo de e-mail. Abra o " +
                "Gmail e escreva para trevor56@muse.ai, ou use " +
                "o botão de copiar todos os textos."
        }
    }

    /** Copia a lista inteira do Não consegui (v3.1). */
    fun copyFailureList(): String {
        if (FailureLog.items(context).isEmpty()) {
            return "A lista está vazia, nada para copiar."
        }
        val clipboard = context.getSystemService(
            android.content.ClipboardManager::class.java
        ) ?: return "Não consegui copiar agora."
        clipboard.setPrimaryClip(
            ClipData.newPlainText(
                "Não consegui",
                FailureLog.copyText(context, appVersionName())
            )
        )
        return "Copiei todos os textos da lista. Agora é só " +
            "colar no corpo do e-mail."
    }

    /** Ele pediu para mandar a LISTA do Não consegui pro Trevor? */
    fun isFailureListSendRequest(spoken: String): Boolean {
        if (PhoneControl.isNegated(spoken)) return false
        val text = CallModes.normalize(spoken)
        return Regex(
            "\\b(manda|mandar|envia|enviar|toca|tocar|aperta|" +
                "clica)\\b.{0,40}\\b(lista|nao consegui|mandar " +
                "pro trevor)\\b.{0,30}\\btrevor\\b|" +
                "\\btoca (em |no |na )?mandar pro trevor\\b|" +
                "\\bmanda (a lista|isso) (pro|para o) trevor\\b" +
                ".{0,20}\\b(lista|nao consegui)\\b"
        ).containsMatchIn(text) ||
            text in setOf(
                "manda a lista pro trevor",
                "manda a lista para o trevor",
                "toca em mandar pro trevor",
                "toca no mandar pro trevor"
            )
    }

    /** Ele pediu para copiar os textos da lista do Não consegui? */
    fun isFailureListCopyRequest(spoken: String): Boolean {
        if (PhoneControl.isNegated(spoken)) return false
        val text = CallModes.normalize(spoken)
        return Regex(
            "\\bcopia(r)?\\b.{0,30}\\b(lista|textos|nao " +
                "consegui)\\b"
        ).containsMatchIn(text)
    }

    /**
     * Comando curto de vídeo (v3.1): "pausa", "pausa o vídeo",
     * "continua o vídeo", "play". Devolve pausar/continuar ou
     * null. "Continua" sozinho continua sendo sair do modo —
     * só vira mídia no modo vídeo ou falando do vídeo.
     */
    fun mediaActionFor(spoken: String): String? {
        // "não pausa o vídeo" não pausa (v3.3).
        if (PhoneControl.isNegated(spoken)) return null
        val text = CallModes.normalize(spoken)
            .removeSuffix(" por favor").trim()
        return when {
            text in setOf(
                "pausa", "pausar", "pause", "pausa o video",
                "pausa esse video", "pausa ai o video",
                "para o video"
            ) -> "pausar"
            text in setOf(
                "continua o video", "continuar o video",
                "continua esse video", "play", "da play",
                "retoma o video", "volta o video"
            ) -> "continuar"
            text == "continua" &&
                CallModes.current == CallModes.Mode.VIDEO ->
                "continuar"
            else -> null
        }
    }

    /**
     * Comandos de modo/e-mail/comandos ativos tratados pelo
     * aplicativo, nas duas chamadas. Devolve true se consumiu a
     * fala. Pedido junto com o modo/saída NÃO é descartado (v2.9):
     * aplica o modo e encaminha o restante para executar (na
     * comum, via forward; ao vivo o modelo já ouviu a fala).
     */
    fun handleModeCommand(
        spoken: String,
        live: Boolean,
        forward: (String) -> Unit = {}
    ): Boolean {
        // Lista 7: só estado/segurança fica no aplicativo.
        // Quem interpreta modo, mídia, atualização, pesquisa,
        // e-mail, catálogo e o resto é o modelo, pelas
        // ferramentas.
        val pendingEmail = pendingTrevorEmail
        if (pendingEmail != null) {
            if (System.currentTimeMillis() - pendingTrevorEmailAt >
                120_000L
            ) {
                pendingTrevorEmail = null
            } else if (PhoneControl.isShortConfirm(spoken)) {
                pendingTrevorEmail = null
                val opened = TrevorEmail.open(
                    context, pendingEmail.first, pendingEmail.second
                )
                announceInCall(
                    if (opened) {
                        "Abri o e-mail preenchido para o Trevor no " +
                            "seu aplicativo de e-mail. Confira e " +
                            "toque em enviar; se quiser, eu toco " +
                            "para você depois do seu sim."
                    } else {
                        "Não consegui abrir o aplicativo de e-mail. " +
                            "Abra o Gmail e escreva para " +
                            "trevor56@muse.ai."
                    },
                    live
                )
                return true
            } else if (PhoneControl.isShortRefusal(spoken)) {
                pendingTrevorEmail = null
                announceInCall("Tudo bem, não abri o e-mail.", live)
                return true
            } else if (CallModes.normalize(spoken)
                    .split(" ").size >= 3
            ) {
                pendingTrevorEmail = null
                callStatus = "E-mail para o Trevor cancelado."
                return false
            } else {
                announceInCall(
                    "Posso abrir o e-mail para o Trevor? " +
                        "Fale sim ou não.",
                    live
                )
                return true
            }
        }
        if (CallModes.current == CallModes.Mode.ENSINAR &&
            CallModes.normalize(spoken) in setOf(
                "pronto", "toquei", "fiz", "proximo",
                "ja toquei", "ja fiz", "pode mostrar"
            )
        ) {
            ScreenMarkers.hideHighlight()
            callStatus = "Conferindo o próximo passo..."
            if (live) {
                startScreenVision()
                liveCall?.sendTextContext(
                    "[Mensagem do aplicativo: no modo " +
                        "ensinar, ele fez o passo. Confira com " +
                        "ver_tela e mostre o próximo passo " +
                        "(tocar no item, sem tocar por ele), " +
                        "falando curto. Se acabou, diga que " +
                        "terminou.]"
                )
            } else {
                forward(
                    "pronto, toquei. Confira a tela e mostra " +
                        "o próximo passo do modo ensinar, sem " +
                        "tocar por mim"
                )
            }
            return true
        }
        if (CallModes.isExitCommand(spoken)) {
            val remainder = CallModes.remainderAfterExit(spoken)
            if (remainder.isBlank()) {
                exitCallMode(live)
            } else if (live) {
                exitCallMode(live, announce = false)
                liveCall?.sendTextContext(
                    "[Mensagem do aplicativo: ele saiu do modo e " +
                        "fez um pedido novo. Execute o pedido " +
                        "agora, sem ficar bloqueada no modo " +
                        "anterior.]",
                    turnComplete = false
                )
            } else {
                exitCallMode(live, announce = false)
                forward(remainder)
            }
            return true
        }
        if (live && CallModes.voiceSilenced &&
            CallModes.isExplicitSpeakRequest(spoken)
        ) {
            liveCall?.setVoiceSilenced(false)
            val modeNow = CallModes.current
            scope.launch {
                kotlinx.coroutines.delay(25000)
                if (currentCallActive &&
                    CallModes.current == modeNow
                ) {
                    liveCall?.setVoiceSilenced(true)
                }
            }
        }
        return false
    }

    /**
     * Fala do usuário na chamada comum. Pediu para pesquisar (ou a busca
     * está ligada): o app pesquisa antes, os links entram na conversa
     * igual ao chat e a IA responde falando sobre os resultados.
     */
    fun searchNeedsConfirmation(): Boolean =
        toggleOn("confirmar_pesquisa") ||
            CallSearch.ruleRequiresConfirmation(regras) ||
            CallSearch.ruleRequiresConfirmation(brainText())

    fun handleCommonCallSpeech(
        spoken: String,
        quote: Pair<String, String>? = null
    ) {
        callTranscript = spoken
        lastCallSpeech = spoken
        PhoneControl.noteRequest(spoken)
        // Sim/Não da confirmação de pesquisa (v3.16).
        if (pendingSearchAction != null) {
            when {
                PhoneControl.isShortConfirm(spoken) -> {
                    val action = pendingSearchAction
                    pendingSearchAction = null
                    pendingChoiceLabel = ""
                    action?.invoke()
                    return
                }
                PhoneControl.isShortRefusal(spoken) -> {
                    pendingSearchAction = null
                    pendingChoiceLabel = ""
                    pendingSearchQuery = ""
                    callStatus = "Tudo bem, não pesquisei."
                    speakReply("Tudo bem, não pesquisei.") {
                        if (currentCallActive) {
                            startListeningInCall()
                        }
                    }
                    return
                }
                else -> {
                    // Pedido novo vence: cancela a pendência.
                    pendingSearchAction = null
                    pendingChoiceLabel = ""
                }
            }
        }
        // Modos/e-mail/comandos ativos (v2.8): o aplicativo trata
        // na hora; comando atual vence o anterior.
        if (handleModeCommand(spoken, live = false) { rest ->
                handleCommonCallSpeech(rest)
            }
        ) return
        // Comando "espere" (v2.7): para de falar na hora e aguarda
        // quieta, sem mandar o comando para o modelo responder.
        if (PhoneControl.isWaitCommand(spoken)) {
            PhoneControl.pauseAutoScroll()
            speakGeneration++
            speaker.stop()
            activePcmPlayer?.stop()
            activePcmPlayer = null
            if (!toggleOn("modo_espera")) {
                announceDisabled("modo_espera", spoken, live = false)
                return
            }
            // Modo de espera (v2.8): visível na tela, com a saída;
            // "continuar" cancela na hora.
            CallModes.set(CallModes.Mode.ESPERA)
            callMode = CallModes.Mode.ESPERA
            callStatus = "Modo de espera — fale \"continuar\" " +
                "para desativar"
            startListeningInCall()
            return
        }
        // Controle do celular (v2.5): parar, confirmar ou novo pedido.
        if (PhoneControl.noteUserSpeech(spoken)) {
            pendingCommonControl = null
            callStatus = "Parei de controlar o celular."
            speakReply("Parei de controlar o celular.") {
                if (currentCallActive) startListeningInCall()
            }
            return
        }
        val pending = pendingCommonControl
        if (pending != null) {
            val expired = System.currentTimeMillis() -
                pendingCommonControlAt > 120_000L
            when {
                expired -> pendingCommonControl = null
                PhoneControl.isShortConfirm(spoken) -> {
                    PhoneControl.noteUserSpeech("sim")
                    pendingCommonControl = null
                    runCommonControl(
                        spoken,
                        resume = pending + ChatMessage(
                            role = "user",
                            text = "Sim, eu confirmo. Pode executar " +
                                "a ação que você perguntou, com " +
                                "confirmado=true. Se for abrir a " +
                                "tela de acessibilidade, use " +
                                "pedir_permissao."
                        )
                    )
                    return
                }
                PhoneControl.isShortRefusal(spoken) -> {
                    pendingCommonControl = null
                    callStatus = "Tudo bem, não fiz."
                    speakReply("Tudo bem, não fiz.") {
                        if (currentCallActive) startListeningInCall()
                    }
                    return
                }
                else -> {
                    // Pedido novo substitui a pendência e executa
                    // (v2.9: nada de engolir o pedido).
                    pendingCommonControl = null
                }
            }
        }
        if (PhoneControl.isCorrectionCommand(spoken)) {
            PhoneControl.noteCorrection(spoken)
        }
        callStatus = "Pensando..."
        runCommonControl(spoken, quote = quote)
    }
    val currentCallSpeech by rememberUpdatedState<(String) -> Unit>(
        { spoken -> handleCommonCallSpeech(spoken) }
    )

    // Esperar concluir o raciocínio (v2.7): frase que termina no
    // meio (conjunção/preposição) é juntada com o trecho seguinte
    // em vez de responder interrompendo.
    var pendingSpeech by remember { mutableStateOf("") }
    var pendingSpeechJob by remember { mutableStateOf<Job?>(null) }
    fun handleCallSpeechPatient(spoken: String) {
        val clean = spoken.trim()
        if (clean.isBlank()) return
        val combined = if (pendingSpeech.isBlank()) clean
            else "$pendingSpeech $clean"
        pendingSpeechJob?.cancel()
        pendingSpeechJob = null
        val lastWord = combined.lowercase()
            .split(Regex("\\s+")).lastOrNull()
            ?.trim(',', '.', '!', '?')
            .orEmpty()
        val incomplete = lastWord in setOf(
            "e", "ou", "mas", "que", "para", "pra", "com", "sem",
            "porque", "entao", "então", "ai", "aí", "de", "do", "da",
            "no", "na", "em", "um", "uma", "o", "a", "se", "quando"
        )
        val isCommand = PhoneControl.isWaitCommand(combined) ||
            PhoneControl.isStopCommand(combined) ||
            PhoneControl.isShortConfirm(combined) ||
            PhoneControl.isShortRefusal(combined)
        if (incomplete && !isCommand) {
            pendingSpeech = combined
            callTranscript = combined
            callStatus = "Ouvindo... pode concluir"
            pendingSpeechJob = scope.launch {
                kotlinx.coroutines.delay(4500)
                if (currentCallActive && pendingSpeech == combined) {
                    pendingSpeech = ""
                    currentCallSpeech(combined)
                }
            }
            startListeningInCall()
            return
        }
        pendingSpeech = ""
        currentCallSpeech(combined)
    }

    callRecognizer = remember {
        VoiceRecognizer(
            context = context,
            onPartial = { partial ->
                if (System.currentTimeMillis() -
                        lastSpokenByHerAt < 8000L &&
                    com.cysarnujon.chat.voice.EchoGuard
                        .isEcho(partial, lastSpokenByHer)
                ) {
                    return@VoiceRecognizer
                }
                callTranscript = partial
                val words = partial.trim().split(Regex("\\s+"))
                    .filter { it.isNotBlank() }
                if (commonSpeaking &&
                    (words.size >= 3 ||
                        PhoneControl.isStopCommand(partial) ||
                        PhoneControl.isWaitCommand(partial))
                ) {
                    commonSpeaking = false
                    speakGeneration++
                    speaker.stop()
                    activePcmPlayer?.stop()
                    activePcmPlayer = null
                    callStatus = "Ouvindo... pode concluir"
                }
            },
            onFinal = { spoken ->
                if (System.currentTimeMillis() -
                        lastSpokenByHerAt < 8000L &&
                    com.cysarnujon.chat.voice.EchoGuard
                        .isEcho(spoken, lastSpokenByHer)
                ) {
                    if (currentCallActive && !commonSpeaking) {
                        startListeningInCall()
                    }
                    return@VoiceRecognizer
                }
                if (commonSpeaking) {
                    commonSpeaking = false
                    speakGeneration++
                    speaker.stop()
                    activePcmPlayer?.stop()
                    activePcmPlayer = null
                }
                handleCallSpeechPatient(spoken)
            },
            onErrorPt = { msg ->
                if (currentCallActive) {
                    val noSpeech = msg.startsWith("Não ouvi nada")
                    if (!noSpeech) {
                        callStatus = msg
                        FailureLog.recordDetailed(
                            context,
                            lastCallSpeech.ifBlank { "Chamada de voz" },
                            msg
                        )
                    }
                    scope.launch {
                        kotlinx.coroutines.delay(1600)
                        if (currentCallActive && !currentSending &&
                            !commonSpeaking
                        ) {
                            startListeningInCall()
                        }
                    }
                }
            },
            onListeningChanged = { callListening = it }
        )
    }
    DisposableEffect(Unit) { onDispose { callRecognizer.stop() } }

    /**
     * Botões de escolha (v3.6): tocar Sim/Não vale igual a
     * falar; a trava sensível continua conferida pelo app,
     * uma vez só, sem loop.
     */
    fun answerChoice(yes: Boolean) {
        val label = pendingChoiceLabel
        pendingChoiceLabel = ""
        // Confirmação de pesquisa (v3.16) vem primeiro.
        val searchAction = pendingSearchAction
        if (searchAction != null) {
            pendingSearchAction = null
            if (yes) {
                ActionSteps.record(
                    context,
                    ActionSteps.Side.CELULAR,
                    "Pesquisa confirmada por ele",
                    "Ele tocou/falou Sim.",
                    "Consulta: $pendingSearchQuery"
                )
                searchAction()
            } else {
                ActionSteps.record(
                    context,
                    ActionSteps.Side.CELULAR,
                    "Pesquisa cancelada por ele",
                    "Ele tocou/falou Não; nada foi " +
                        "pesquisado.",
                    "Consulta: $pendingSearchQuery",
                    ActionSteps.Status.NAO_CONSEGUI
                )
                callStatus = "Tudo bem, não pesquisei."
                if (callActive && callUsesLive) {
                    liveCall?.sendTextContext(
                        "[Mensagem do aplicativo: ele " +
                            "recusou a pesquisa tocando/" +
                            "falando Não. Não pesquise; " +
                            "confirme curto que não " +
                            "pesquisou e continue a conversa.]"
                    )
                } else if (callActive) {
                    speakReply("Tudo bem, não pesquisei.") {
                        if (currentCallActive) {
                            startListeningInCall()
                        }
                    }
                } else {
                    val conv = ensureConversation()
                    conv.messages.add(
                        ChatMessage(
                            role = "assistant",
                            text = "Não pesquisei, como " +
                                "você pediu."
                        )
                    )
                    conv.updatedAt =
                        System.currentTimeMillis()
                    messagesVersion++
                    persistConversations()
                }
            }
            pendingSearchQuery = ""
            return
        }
        // Lista 4 por texto: proposta aguardando Sim/Não.
        val pendingL4 = pendingLista4Text
        if (pendingL4 != null && !callActive) {
            pendingLista4Text = null
            if (!yes) {
                PhoneControl.cancelSkillProposal()
                postAssistantNote(
                    "Não fiz. Me diga o que ajustar."
                )
                return
            }
            PhoneControl.noteUserSpeech("sim")
            scope.launch {
                val args = try {
                    org.json.JSONObject(pendingL4.second)
                        .put("confirmado", true)
                } catch (_: Exception) {
                    org.json.JSONObject()
                        .put("confirmado", true)
                }
                val result = withContext(Dispatchers.IO) {
                    PhoneControl.execute(
                        context, pendingL4.first, args
                    )
                }
                val actions = pendingCallActions.toList()
                pendingCallActions.clear()
                val conv = ensureConversation()
                conv.messages.add(
                    ChatMessage(
                        role = "assistant",
                        text = result.optString("mensagem")
                            .ifBlank {
                                result.optString("falar")
                            }
                            .ifBlank {
                                if (result.optBoolean(
                                        "ok", false
                                    )
                                ) "Feito, com a sua confirmação."
                                else "Não consegui fazer."
                            },
                        actions = actions
                    )
                )
                conv.updatedAt = System.currentTimeMillis()
                messagesVersion++
                persistConversations()
            }
            return
        }
        // Notebook por texto (v3.8): Sim executa uma vez,
        // conferido pelo aplicativo; Não não executa.
        val pendingNotebook = pendingNotebookText
        if (pendingNotebook != null && !callActive) {
            pendingNotebookText = null
            if (!yes) {
                val conv = ensureConversation()
                conv.messages.add(
                    ChatMessage(
                        role = "assistant",
                        text = "Não fiz. A ação no notebook " +
                            "foi cancelada."
                    )
                )
                conv.updatedAt = System.currentTimeMillis()
                messagesVersion++
                persistConversations()
                return
            }
            PhoneControl.noteUserSpeech("sim")
            val conv = ensureConversation()
            scope.launch {
                val args = try {
                    org.json.JSONObject(pendingNotebook.second)
                        .put("confirmado", true)
                } catch (_: Exception) {
                    org.json.JSONObject()
                        .put("confirmado", true)
                }
                val result = withContext(Dispatchers.IO) {
                    PhoneControl.execute(
                        context, pendingNotebook.first, args
                    )
                }
                val actions = pendingCallActions.toList()
                pendingCallActions.clear()
                conv.messages.add(
                    ChatMessage(
                        role = "assistant",
                        text = if (result.optBoolean(
                                "ok", false
                            )
                        ) {
                            "Feito no notebook, com a sua " +
                                "confirmação."
                        } else {
                            "Não consegui fazer no notebook: " +
                                result.optString("mensagem")
                                    .ifBlank {
                                        result.optString("erro")
                                    }
                        },
                        actions = actions
                    )
                )
                conv.updatedAt = System.currentTimeMillis()
                messagesVersion++
                persistConversations()
            }
            return
        }
        // Agente novo por texto (Lista 3, item 6): Sim salva
        // exatamente a proposta conferida; Não não salva nada.
        val pendingAgent = pendingAgentCreate
        if (pendingAgent != null && !callActive) {
            pendingAgentCreate = null
            if (!yes) {
                PhoneControl.cancelAgentProposal()
                val conv = ensureConversation()
                conv.messages.add(
                    ChatMessage(
                        role = "assistant",
                        text = "Não salvei o agente. Me diga " +
                            "o que ajustar que eu monto de novo."
                    )
                )
                conv.updatedAt = System.currentTimeMillis()
                messagesVersion++
                persistConversations()
                return
            }
            PhoneControl.noteUserSpeech("sim")
            val conv = ensureConversation()
            scope.launch {
                val args = try {
                    org.json.JSONObject(pendingAgent)
                        .put("confirmado", true)
                } catch (_: Exception) {
                    org.json.JSONObject()
                        .put("confirmado", true)
                }
                val result = withContext(Dispatchers.IO) {
                    PhoneControl.execute(
                        context, "criar_agente", args
                    )
                }
                val actions = pendingCallActions.toList()
                pendingCallActions.clear()
                refreshUserAgents()
                conv.messages.add(
                    ChatMessage(
                        role = "assistant",
                        text = if (result.optBoolean(
                                "ok", false
                            )
                        ) {
                            "Agente \"" +
                                args.optString("nome") +
                                "\" salvo. Ele aparece junto " +
                                "dos outros agentes e eu posso " +
                                "chamá-lo na equipe. Para " +
                                "editar ou apagar: Cérebro, " +
                                "aba Agentes."
                        } else {
                            "Não consegui salvar o agente: " +
                                result.optString("mensagem")
                        },
                        actions = actions
                    )
                )
                conv.updatedAt = System.currentTimeMillis()
                messagesVersion++
                persistConversations()
            }
            return
        }
        if (pendingTrevorEmail != null) {
            handleModeCommand(
                if (yes) "sim" else "não", live = callUsesLive
            )
            return
        }
        if (callUsesLive) {
            if (yes) {
                PhoneControl.noteUserSpeech("sim")
                liveCall?.sendTextContext(
                    "[Mensagem do aplicativo: ele confirmou " +
                        "tocando em Sim" +
                        (if (label.isNotBlank()) " ($label)" else "") +
                        ". Execute a ação perguntada uma vez, " +
                        "com confirmado=true, e confirme curto.]"
                )
            } else {
                liveCall?.sendTextContext(
                    "[Mensagem do aplicativo: ele recusou " +
                        "tocando em Não. Não execute a ação " +
                        "perguntada; confirme curto que não fez.]"
                )
            }
            return
        }
        handleCommonCallSpeech(if (yes) "sim" else "não")
    }

    fun startCallInner() {
        // v2.6: chamada nova só nasce depois de matar qualquer
        // sessão anterior (inclusive órfã de tela recriada).
        VoiceSessions.stopAll(context)
        liveCall = null
        liveSearchJob?.cancel(); liveSearchJob = null
        commonControlJob?.cancel(); commonControlJob = null
        speakGeneration++
        val gen = ++callGeneration
        callActive = true
        callProviderId = currentProvider().id
        callLiveModel = liveModel
        // Uma coisa só (v3.6): a chamada vive na conversa;
        // nada de tela separada como experiência principal.
        callScreenVisible = false
        callStartedAt = System.currentTimeMillis()
        pendingCallActions.clear()
        pendingChoiceLabel = ""
        lastLiveUserSaved = ""
        lastLiveUserMessageId = ""
        commonSpeaking = false
        context.getSharedPreferences("retomada", Context.MODE_PRIVATE)
            .edit()
            .putString("convId", activeConversationId ?: "")
            .putLong("callStartedAt", callStartedAt)
            .putString("status", "Chamada em andamento")
            .apply()
        CallState.active = true
        callTranscript = ""
        liveError = null
        seenCallUrls.clear()
        callLinkItems = emptyList()
        activeConversation()?.let { conv ->
            seenCallUrls.addAll(
                conv.messages.flatMap { CallSearch.extractUrls(it.text) }
            )
        }
        lastLiveSearchQuery = ""
        toolsUnavailable = false
        pendingCommonControl = null
        syncNoteForCommon = ""
        lastSyncedSelection = selectionSnapshot()
        PhoneControl.resetForCall()
        // Prévia do celular (v3.15): quadro de chamada
        // anterior não entra como se fosse a tela atual.
        ScreenVision.clearLastFrame()
        // v2.8: chamada nova começa sem modo; "Ei, Chat" pausa
        // (uma voz por vez); com bolinha liberada, PiP desligado
        // já no início, sem esperar efeito assíncrono.
        CallModes.reset()
        callMode = CallModes.Mode.NENHUM
        if (pendingRestartMode.isNotBlank()) {
            val restored = CallModes.Mode.values()
                .firstOrNull { it.name == pendingRestartMode }
            if (restored != null) {
                CallModes.set(restored)
                callMode = restored
            }
            pendingRestartMode = ""
        }
        pendingTrevorEmail = null
        handledLiveCommand = ""
        understandingLine = ""
        stopScreenVision()
        visionUnavailableAnnounced = false
        WakeWordService.pauseForCall()
        (context as? MainActivity)?.setCallPipEnabled(true)
        CallForegroundService.start(context, "Conectando a chamada...")
        val geminiKey = store.getKey("gemini")
        // Quem atende é escolha dele (v3.23): voz ao vivo
        // do Gemini (padrão, com chave salva) ou o modelo
        // escolhido. A tela mostra quem está atendendo;
        // nada escondido atrás do provedor do texto.
        callLiveFellBack = false
        if (callAttendant == "gemini_live" &&
            !geminiKey.isNullOrBlank()
        ) {
            // Voz ao vivo do Gemini (Live API).
            callUsesLive = true
            callListening = true
            val call = GeminiLiveCall(
                appContext = context.applicationContext,
                apiKey = geminiKey,
                model = liveModel,
                voiceName = geminiVoice,
                systemInstruction = ChatApi.systemInstruction(
                    provider, liveModel, freshAgent(),
                    memoryText = memoryText, brainText = brainText(),
                    vaultKnown = true
                ) + PhoneControl.systemInstruction(context) +
                    PhoneControl.callBehaviorInstruction(context) +
                    openConversationHistoryText(),
                onStatus = { status -> scope.launch { if (callActive && gen == callGeneration) callStatus = status } },
                onTranscript = { text -> scope.launch { if (callActive && gen == callGeneration) callTranscript = text } },
                onError = { msg ->
                    scope.launch {
                        if (!callActive || gen != callGeneration) return@launch
                        // Fica na tela da chamada mostrando o erro/diagnóstico,
                        // com Tentar de novo e Usar chamada comum (v2.1).
                        liveCall?.stop(); liveCall = null
                        callListening = false
                        callStatus = "Não consegui conectar na voz ao vivo."
                        liveError = msg
                        // Sem barra (v3.7): erro abre o painel
                        // mínimo para ele ver e tentar de novo.
                        callScreenVisible = true
                        if (appInBackground) {
                            notifyCallEvent(
                                context, "A chamada deu erro", msg,
                                silent = CallModes.voiceSilenced
                            )
                        }
                        FailureLog.recordDetailed(
                            context,
                            lastCallSpeech.ifBlank {
                                "Chamada de voz ao vivo"
                            },
                            msg
                        )
                    }
                },
                onUserTranscript = { text ->
                    scope.launch {
                        if (!callActive || gen != callGeneration) return@launch
                        lastCallSpeech = text
                        liveUserSpeechPending = true
                        PhoneControl.noteRequest(text)
                        // Imediato só o comando curto de verdade
                        // (v2.9): "para!", "espere" e a saída curta
                        // do modo. Todo o resto espera a fala
                        // assentar — pedaço parcial tipo "abre o
                        // YouTube para" nunca dispara detector.
                        val shortExit = CallModes.isExitCommand(text) &&
                            CallModes.normalize(text)
                                .split(" ").size <= 4
                        if (PhoneControl.isStopCommand(text) ||
                            PhoneControl.isWaitCommand(text) ||
                            shortExit
                        ) {
                            liveCommandJob?.cancel()
                            liveCommandJob = null
                            if (handledLiveCommand == text) {
                                return@launch
                            }
                            handledLiveCommand = text
                            if (shortExit &&
                                handleModeCommand(text, live = true)
                            ) {
                                return@launch
                            }
                            if (PhoneControl.isWaitCommand(text)) {
                                PhoneControl.pauseAutoScroll()
                                if (!toggleOn("modo_espera")) {
                                    announceDisabled(
                                        "modo_espera", text,
                                        live = true
                                    )
                                    return@launch
                                }
                                liveCall?.silenceModelAudio()
                                // Silêncio persistente da espera
                                // (v2.9): não desmuta no próximo
                                // trecho; só "continuar" libera.
                                liveCall?.setVoiceSilenced(true)
                                CallModes.set(CallModes.Mode.ESPERA)
                                callMode = CallModes.Mode.ESPERA
                                callStatus = "Modo de espera — fale " +
                                    "\"continuar\" para desativar"
                                liveCall?.sendTextContext(
                                    "[Mensagem do aplicativo: o " +
                                        "usuário disse espere. Pare " +
                                        "de falar e aguarde quieta " +
                                        "até ele continuar; um " +
                                        "pedido novo dele você " +
                                        "executa. Não responda a " +
                                        "esta mensagem.]",
                                    turnComplete = false
                                )
                                return@launch
                            }
                            if (PhoneControl.noteUserSpeech(text)) {
                                liveCall?.sendTextContext(
                                    "[Mensagem do aplicativo: o " +
                                        "usuário mandou parar de " +
                                        "controlar o celular com o " +
                                        "comando curto de parar. " +
                                        "Pare agora e confirme " +
                                        "falando, uma vez só, que " +
                                        "parou.]"
                                )
                            }
                            return@launch
                        }
                        // Fala assentada: trecho novo reagenda.
                        liveCommandJob?.cancel()
                        liveCommandJob = scope.launch {
                            kotlinx.coroutines.delay(1800)
                            if (!callActive ||
                                gen != callGeneration
                            ) return@launch
                            if (lastCallSpeech != text) return@launch
                            if (handledLiveCommand == text) {
                                return@launch
                            }
                            handledLiveCommand = text
                            saveCallUserSpeech(text)
                            if (handleModeCommand(
                                    text, live = true
                                )
                            ) {
                                return@launch
                            }
                            // Parar/confirmar/liberar trava: com
                            // a fala inteira, "para mim" não para
                            // nada e o pedido executa.
                            if (PhoneControl.noteUserSpeech(text)) {
                                liveCall?.sendTextContext(
                                    "[Mensagem do aplicativo: o " +
                                        "usuário mandou parar de " +
                                        "controlar o celular. Pare " +
                                        "agora e confirme falando, " +
                                        "uma vez só, que parou.]"
                                )
                                return@launch
                            }
                            if (PhoneControl.isCorrectionCommand(text)) {
                                PhoneControl.noteCorrection(text)
                            }
                            if (pendingSearchAction != null &&
                                (PhoneControl.isShortConfirm(
                                    text
                                ) || PhoneControl
                                    .isShortRefusal(text))
                            ) {
                                answerChoice(
                                    PhoneControl
                                        .isShortConfirm(text)
                                )
                                return@launch
                            }
                        }
                    }
                },
                onTurnComplete = { userText, modelText ->
                    scope.launch {
                        // A fala dele entra na conversa antes
                        // da resposta dela (v3.18.1).
                        if (gen == callGeneration) {
                            saveCallUserSpeech(
                                userText, completeTurn = true
                            )
                        }
                        handledLiveCommand = ""
                        liveCommandJob?.cancel()
                        liveCommandJob = null
                        if (callActive && gen == callGeneration && modelText.isNotBlank()) {
                            val conv = ensureConversation()
                            if (conv.messages.lastOrNull()?.let {
                                    it.role == "assistant" &&
                                        it.text == modelText.trim()
                                } != true
                            ) {
                                conv.messages.add(
                                    ChatMessage(
                                        role = "assistant",
                                        text = modelText.trim(),
                                        actions = pendingCallActions.toList()
                                    )
                                )
                                conv.updatedAt =
                                    System.currentTimeMillis()
                                messagesVersion++
                                persistConversations()
                            }
                            if (pendingCallActions.isNotEmpty() &&
                                appInBackground
                            ) {
                                notifyCallEvent(
                                    context, "Terminei",
                                    modelText.trim().take(140),
                                    silent = CallModes.voiceSilenced
                                )
                            }
                            pendingCallActions.clear()
                            pendingChoiceLabel = ""
                            addCitedCallLinks(modelText)
                        }
                        if (callActive && gen == callGeneration) PhoneControl.finishTask()
                    }
                },
                toolDeclarations = PhoneControl.toolDeclarations(context),
                onToolCall = { name, args ->
                    // Executado fora da thread do WebSocket (v2.5).
                    // Controle em andamento: enxerga a tela (v3.4).
                    // Notebook (v3.10): enxerga a tela dele também.
                    scope.launch {
                        if (name.startsWith("notebook_")) {
                            startNotebookVision()
                        } else if (
                            name in setOf(
                                "ver_tela", "tocar", "tocar_longo",
                                "deslizar", "escrever", "escrever_nota",
                                "autorrolagem", "mover_cursor"
                            ) || CallModes.current ==
                                CallModes.Mode.ENSINAR
                        ) {
                            startScreenVision()
                        }
                    }
                    PhoneControl.execute(context, name, args)
                },
                onVisionUnavailable = { detail ->
                    scope.launch {
                        if (gen != callGeneration) return@launch
                        stopScreenVision()
                        visionUnavailableAnnounced = true
                        if (callActive) {
                            callStatus = "Sem enxergar a tela; " +
                                "seguindo pela leitura numerada. " +
                                detail.lineSequence().lastOrNull().orEmpty()
                            understandingLine = "Sem enxergar a tela"
                        }
                    }
                },
                onToolsUnavailable = { detail ->
                    scope.launch {
                        if (gen != callGeneration) return@launch
                        toolsUnavailable = true
                        if (callActive) {
                            callStatus = "Controle indisponível " +
                                "nesta chamada. " +
                                detail.lineSequence().lastOrNull().orEmpty()
                        }
                    }
                },
                onConnectionProblem = { detail ->
                    scope.launch {
                        if (gen != callGeneration) return@launch
                        FailureLog.recordDetailed(
                            context,
                            lastCallSpeech.ifBlank {
                                "Chamada de voz ao vivo"
                            },
                            detail
                        )
                    }
                },
                onReconnected = {
                    scope.launch {
                        if (!callActive || gen != callGeneration) {
                            return@launch
                        }
                        val history = openConversationHistoryText()
                        if (history.isNotBlank()) {
                            liveCall?.sendTextContext(
                                "[Mensagem do aplicativo: a conexão " +
                                    "caiu e voltou. Continue do " +
                                    "histórico abaixo, sem repetir " +
                                    "saudação.]" + history,
                                turnComplete = false
                            )
                        }
                    }
                }
            )
            liveCall = call
            call.start()
            if (callMode.silencesVoice) {
                val modeNow = callMode
                scope.launch {
                    kotlinx.coroutines.delay(6000)
                    if (currentCallActive &&
                        CallModes.current == modeNow
                    ) {
                        liveCall?.setVoiceSilenced(true)
                    }
                }
            }
        } else {
            callUsesLive = false
            callStatus = "Ouvindo... pode falar"
            val semChaveGemini =
                callAttendant == "gemini_live"
            if (semChaveGemini) {
                understandingLine = "Sem chave do Gemini: " +
                    "quem atende é " + currentProvider().name
            }
            // Saudação (v3.16): "oi, pode falar" uma vez,
            // para ele saber que ela já está ativa. Só
            // depois começa a ouvir (sem eco virar fala).
            commonSpeaking = true
            speakReply(
                if (semChaveGemini) {
                    "Oi, pode falar. Sem chave do Gemini, " +
                        "quem atende é o modelo escolhido."
                } else {
                    "Oi, pode falar."
                }
            ) {
                commonSpeaking = false
                if (currentCallActive) {
                    startListeningInCall(force = true)
                }
            }
        }
    }

    fun endCall() {
        if (liveCameraOn) {
            LiveCamera.stop()
            liveCameraOn = false
        }
        // Última fala dele não se perde ao desligar
        // (v3.18.1): entra na conversa antes de encerrar.
        if (callUsesLive && liveUserSpeechPending) {
            saveCallUserSpeech(
                lastCallSpeech, completeTurn = true
            )
        }
        commonSpeaking = false
        // Lista 2: resumo/limpeza do diário no fim da chamada
        // (duplicados/vazios fora, teto aplicado).
        try {
            LearningDiary.cleanup(context)
        } catch (_: Exception) {
        }
        // v2.6: desligar mata tudo, inclusive sessão órfã que esta
        // tela não conhece; tarefas pendentes não falam depois.
        callGeneration++
        speakGeneration++
        ScreenMarkers.setPersistentCursor(context, false)
        JoystickOverlay.setForCall(context, false)
        pendingSearchAction = null
        pendingSearchQuery = ""
        stopScreenVision()
        stopNotebookVision()
        PhoneControl.stop()
        pendingCommonControl = null
        callActive = false
        callScreenVisible = false
        liveCommandJob?.cancel()
        liveCommandJob = null
        CallState.active = false
        liveError = null
        liveSearchJob?.cancel()
        liveSearchJob = null
        commonControlJob?.cancel()
        commonControlJob = null
        pendingSpeechJob?.cancel()
        pendingSpeechJob = null
        pendingSpeech = ""
        CallModes.reset()
        callMode = CallModes.Mode.NENHUM
        pendingTrevorEmail = null
        handledLiveCommand = ""
        liveCall?.stop()
        liveCall = null
        callUsesLive = false
        callListening = false
        callRecognizer.stop()
        speaker.stop()
        activePcmPlayer?.stop()
        activePcmPlayer = null
        VoiceSessions.stopAll(context)
        callStatus = ""
        callTranscript = ""
        pendingChoiceLabel = ""
        context.getSharedPreferences("retomada", Context.MODE_PRIVATE)
            .edit().remove("callStartedAt").remove("status").apply()
        CallForegroundService.stop(context)
    }

    fun startCall() {
        PhoneControl.rememberVaultFolder(
            context, saveFolderEnabled, saveFolderUri, saveFolderName
        )
        // Agentes/Habilidades do Obsidian na chamada (v3.6):
        // relê as notas das subpastas Agentes/Habilidades da
        // pasta escolhida AGORA (nome do arquivo = nome,
        // conteúdo atual = instrução), para a chamada ao vivo
        // e a comum usarem o texto atual da nota, sem depender
        // de leitura guardada/memória. Sem pasta, segue normal.
        if (!saveFolderEnabled || saveFolderUri.isBlank()) {
            startCallInner()
            return
        }
        val uri = saveFolderUri
        callStatus = "Lendo agentes e habilidades da pasta..."
        scope.launch {
            val (agents, skills) = withContext(Dispatchers.IO) {
                NoteAgents.read(context, uri) to
                    NoteSkills.read(context, uri)
            }
            noteAgents = agents
            noteSkills = skills
            startCallInner()
        }
    }


    LaunchedEffect(callRestartRequested) {
        if (callRestartRequested && callActive) {
            callRestartRequested = false
            endCall()
            startCall()
        }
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
        prefs.put("instrucoes", instrucoes)
        prefs.put("tom", tom)
        prefs.put("personalidade", personalidade)
        prefs.put("sobreVoce", sobreVoce)
        prefs.put("regras", regras)
        prefs.put("formato", formato)
        prefs.put("idioma", idioma)
        prefs.put("skillsJson", skillsToJson(appSkills))
        prefs.put("activeSkillsJson", stringSetToJson(activeSkillIds))
        prefs.put("accentColor", accentColor)
        prefs.put("wallpaperColor", wallpaperColor)
        prefs.put("bubbleStyle", bubbleStyle)
        prefs.put("showAvatars", showAvatars)
        prefs.put("messageSpacing", messageSpacing)
        prefs.put("geminiVoice", geminiVoice)
        prefs.put("callAttendant", callAttendant)
        prefs.put(
            "commandToggles",
            CommandToggles.exportJson(context)
        )
        prefs.put("wakeEnabled", WakeWordService.isEnabled(context))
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
            liveModel = prefs.optString("liveModel", liveModel).takeIf { it.isNotBlank() && it != "gemini-live-duplex-1" } ?: "gemini-4-live"
            fontScale = prefs.optDouble("fontScale", fontScale.toDouble()).toFloat()
            memoryText = prefs.optString("memoryText", memoryText)
            quickPrompts = promptsFromJson(prefs.optString("promptsJson", ""))
            temperature = prefs.optDouble("temperature", temperature.toDouble()).toFloat()
            autoFallback = prefs.optBoolean("autoFallback", autoFallback)
            notifyDone = prefs.optBoolean("notifyDone", notifyDone)
            usageJson = prefs.optString("usageJson", usageJson)
            instrucoes = prefs.optString("instrucoes", instrucoes)
            tom = prefs.optString("tom", tom)
            personalidade = prefs.optString("personalidade", personalidade)
            sobreVoce = prefs.optString("sobreVoce", sobreVoce)
            regras = prefs.optString("regras", regras)
            formato = prefs.optString("formato", formato)
            idioma = prefs.optString("idioma", idioma)
            appSkills = skillsFromJson(prefs.optString("skillsJson", ""))
            activeSkillIds = stringSetFromJson(prefs.optString("activeSkillsJson", ""))
            accentColor = prefs.optString("accentColor", accentColor)
            wallpaperColor = prefs.optString("wallpaperColor", wallpaperColor)
            bubbleStyle = prefs.optString("bubbleStyle", bubbleStyle)
            showAvatars = prefs.optBoolean("showAvatars", showAvatars)
            messageSpacing = prefs.optString("messageSpacing", messageSpacing)
            geminiVoice = prefs.optString("geminiVoice", geminiVoice)
            callAttendant = prefs.optString(
                "callAttendant", callAttendant
            ).takeIf { it == "chosen_model" } ?: "gemini_live"
            themeExtras = themeExtrasFromJson(
                prefs.optString("themeExtrasJson", "")
            )
            CommandToggles.importJson(
                context, prefs.optJSONObject("commandToggles")
            )
            if (prefs.has("wakeEnabled")) {
                WakeWordService.setEnabled(
                    context, prefs.optBoolean("wakeEnabled", false)
                )
            }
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
                store.setInstrucoes(instrucoes)
                store.setTom(tom)
                store.setPersonalidade(personalidade)
                store.setSobreVoce(sobreVoce)
                store.setRegras(regras)
                store.setFormato(formato)
                store.setIdioma(idioma)
                store.setSkills(skillsToJson(appSkills))
                store.setActiveSkills(stringSetToJson(activeSkillIds))
                store.setAccentColor(accentColor)
                store.setWallpaperColor(wallpaperColor)
                store.setBubbleStyle(bubbleStyle)
                store.setShowAvatars(showAvatars)
                store.setMessageSpacing(messageSpacing)
                store.setGeminiVoice(geminiVoice)
                store.setCallAttendant(callAttendant)
                store.setThemeExtrasJson(themeExtrasToJson(themeExtras))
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
                Lifecycle.Event.ON_STOP -> {
                    appInBackground = true
                    // Saiu do app na chamada: bolinha flutuante
                    // (se liberada) por cima dos outros apps.
                    if (callActive && !CallState.inPip &&
                        CallBubbleService.isEnabled(context)
                    ) {
                        CallBubbleService.show(context)
                    }
                }
                Lifecycle.Event.ON_START -> {
                    appInBackground = false
                    CallBubbleService.hide(context)
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Janelinha flutuante + serviço da chamada (v2.3): sair do app com
    // chamada ativa entra em PiP; o serviço mantém microfone/áudio.
    LaunchedEffect(callActive) {
        CallState.active = callActive
        (context as? MainActivity)?.setCallPipEnabled(callActive)
        if (!callActive) {
            CallForegroundService.stop(context)
            activityScreenVisible = false
            activityFullscreen = null
        }
        // Cursor sempre ativo (v3.8): visível durante toda
        // a chamada, some quando ela termina.
        ScreenMarkers.setPersistentCursor(context, callActive)
        // Direcional flutuante (v3.16): junto da chamada,
        // se a chavinha estiver ligada e houver permissão
        // de sobrepor (senão não aparece; a chavinha em
        // Comandos ativos mostra onde permitir).
        JoystickOverlay.setForCall(context, callActive)
        // Ela desligar a própria chamada (v3.16).
        PhoneControl.onEndCallRequested = {
            scope.launch {
                if (callActive) endCall()
            }
        }
    }
    SideEffect {
        PhoneControl.onCallMode = { rawMode ->
            val modeName = CallModes.normalize(rawMode)
                .replace(" ", "_")
            val mode = when (modeName) {
                "espera" -> CallModes.Mode.ESPERA
                "quieta" -> CallModes.Mode.QUIETA
                "leitura" -> CallModes.Mode.LEITURA
                "video" -> CallModes.Mode.VIDEO
                "tradutor" -> CallModes.Mode.TRADUTOR
                "treino" -> CallModes.Mode.TREINO
                "estudo" -> CallModes.Mode.ESTUDO
                "receita" -> CallModes.Mode.RECEITA
                "companhia" -> CallModes.Mode.COMPANHIA
                "comparar" -> CallModes.Mode.COMPARAR
                "fila" -> CallModes.Mode.FILA
                "ensinar" -> CallModes.Mode.ENSINAR
                "nenhum", "sair", "desativar" ->
                    CallModes.Mode.NENHUM
                else -> null
            }
            when {
                !callActive ->
                    "Não consegui: não há chamada ativa."
                mode == null ->
                    "Não consegui: modo desconhecido: $rawMode."
                mode == CallModes.Mode.NENHUM -> {
                    scope.launch {
                        exitCallMode(
                            callUsesLive, announce = true,
                            onDone = {}
                        )
                    }
                    "Modo desativado e já anunciado. Continue o " +
                        "pedido que veio junto, sem repetir o anúncio."
                }
                else -> {
                    val toggleId = CallModes.toggleId(mode)
                    if (toggleId != null && !toggleOn(toggleId)) {
                        val toggle = CommandToggles.toggle(toggleId)
                        val message = if (toggle != null) {
                            CommandToggles.disabledSpeech(toggle)
                        } else {
                            "Esse modo está desligado nas chavinhas."
                        }
                        FailureLog.record(
                            context, lastCallSpeech, message
                        )
                        message
                    } else {
                        scope.launch {
                            applyCallMode(
                                mode, callUsesLive,
                                announce = true, onDone = {}
                            )
                        }
                        mode.label.replaceFirstChar {
                            it.uppercase()
                        } + " ativado e já anunciado. Continue " +
                            "o pedido que veio junto, sem repetir " +
                            "o anúncio."
                    }
                }
            }
        }
        PhoneControl.onCommandsCatalog = {
            val catalog = commandsCatalogText()
            scope.launch {
                val conv = ensureConversation()
                conv.messages.add(
                    ChatMessage(role = "assistant", text = catalog)
                )
                conv.updatedAt = System.currentTimeMillis()
                messagesVersion++
                persistConversations()
            }
            catalog
        }
        PhoneControl.onWebSearch = { rawQuery, wantsVideo, confirmed ->
            val query = rawQuery.trim().take(200)
            val key = "pesquisar_internet:" + query.lowercase()
            when {
                query.isBlank() -> JSONObject()
                    .put("ok", false)
                    .put("mensagem", "Faltou o assunto da pesquisa.")
                searchNeedsConfirmation() &&
                    !(confirmed &&
                        PhoneControl.confirmationObserved(key)) -> {
                    PhoneControl.markPendingConfirmation(key)
                    scope.launch {
                        pendingSearchQuery = query
                        pendingChoiceLabel =
                            "Pesquisar \"$query\" na internet?"
                        callStatus = "Posso pesquisar \"$query\"?"
                        pendingSearchAction = {
                            PhoneControl.noteUserSpeech("sim")
                            if (callUsesLive) {
                                liveCall?.sendTextContext(
                                    "[Mensagem do aplicativo: ele " +
                                        "confirmou a pesquisa. Repita " +
                                        "pesquisar_internet agora com " +
                                        "consulta=\"$query\", " +
                                        "video=$wantsVideo e " +
                                        "confirmado=true.]"
                                )
                            } else {
                                val pending = pendingCommonControl
                                pendingCommonControl = null
                                if (pending != null) {
                                    runCommonControl(
                                        "sim",
                                        resume = pending + ChatMessage(
                                            role = "user",
                                            text = "Sim, eu confirmo a " +
                                                "pesquisa. Repita " +
                                                "pesquisar_internet com " +
                                                "confirmado=true."
                                        )
                                    )
                                }
                            }
                        }
                    }
                    JSONObject()
                        .put("ok", false)
                        .put("precisa_confirmacao", true)
                        .put(
                            "falar",
                            "Posso pesquisar $query?"
                        )
                        .put(
                            "mensagem",
                            "A regra dele exige confirmação antes " +
                                "de pesquisar. Pergunte se pode " +
                                "pesquisar \"$query\" e só repita " +
                                "pesquisar_internet com " +
                                "confirmado=true depois do Sim dele."
                        )
                }
                else -> {
                    if (confirmed) {
                        PhoneControl.consumeConfirmation(key)
                    }
                    try {
                        val results = CallSearch.searchForCall(
                            query, wantsVideo
                        )
                        scope.launch {
                            pendingChoiceLabel = ""
                            pendingSearchQuery = ""
                            ActionSteps.record(
                                context,
                                ActionSteps.Side.CELULAR,
                                "Pesquisando na internet...",
                                "Veio da busca na internet pelo " +
                                    "seu celular" +
                                    (results.firstOrNull()?.url
                                        ?.let { ": $it" } ?: "."),
                                results.joinToString("\n\n") {
                                    it.title + "\n" + it.url +
                                        "\n" + it.snippet
                                }.ifBlank {
                                    "Nenhum resultado para \"$query\"."
                                }
                            )
                            addCallLinksMessage(query, results)
                        }
                        JSONObject()
                            .put("ok", true)
                            .put(
                                "mensagem",
                                if (results.isEmpty()) {
                                    "Pesquisei \"$query\" e não " +
                                        "achei resultado. Diga isso " +
                                        "curto, sem inventar link."
                                } else {
                                    ChatApi.webResultsContext(
                                        query, results,
                                        spokenCall = true
                                    )
                                }
                            )
                    } catch (e: Exception) {
                        val message = "Pesquisa na internet " +
                            "falhou: " +
                            (e.message ?: "erro na busca.")
                        FailureLog.recordDetailed(
                            context, lastCallSpeech.ifBlank { query },
                            message
                        )
                        scope.launch {
                            ActionSteps.record(
                                context,
                                ActionSteps.Side.CELULAR,
                                "Pesquisando na internet...",
                                "Tentou buscar na internet pelo " +
                                    "seu celular; a busca falhou.",
                                e.message ?: "Erro na busca.",
                                ActionSteps.Status.NAO_CONSEGUI
                            )
                        }
                        JSONObject()
                            .put("ok", false)
                            .put("falar", message)
                            .put("ja_registrado", true)
                            .put(
                                "mensagem",
                                message + " Diga isso curto e " +
                                    "responda com o que sabe, sem " +
                                    "inventar links."
                            )
                    }
                }
            }
        }
    }
    // Sincronização imediata (v3.8): trocou Modelos,
    // Agentes ou Cérebro (inclusive habilidades e texto
    // da nota do agente) com a chamada aberta, vale
    // dentro dela na hora. Espera curta para não mandar
    // a cada letra digitada no Cérebro.
    LaunchedEffect(
        agentId, providerId, modelByProvider,
        customModelByProvider, liveModel,
        instrucoes, tom, personalidade, sobreVoce, regras,
        formato, idioma, activeSkillIds, appSkills,
        noteSkills, noteAgents, memoryText, callActive,
        callAttendant
    ) {
        if (!callActive) return@LaunchedEffect
        kotlinx.coroutines.delay(700)
        if (callActive) syncSelectionToCall()
    }
    LaunchedEffect(callActive, callStatus) {
        if (callActive) {
            CallForegroundService.start(
                context,
                callStatus.ifBlank { "Chamada de voz em andamento" }
            )
        }
    }
    // Sem barra (v3.7): dentro do app fica só a bolinha do
    // ícone sobre a conversa; fora do app, a bolinha flutuante
    // do sistema. Nunca as duas juntas.
    LaunchedEffect(callActive, appInBackground) {
        if (callActive && !appInBackground) {
            CallBubbleService.hide(context)
        } else if (callActive && appInBackground &&
            !CallState.inPip && CallBubbleService.isEnabled(context)
        ) {
            CallBubbleService.show(context)
        }
    }
    // Anel da bolinha: ouvindo/falando/controlando (v2.7).
    LaunchedEffect(
        callActive, callStatus, controllingPhone, callListening,
        callMode
    ) {
        CallBubbleService.updateState(
            listening = callActive && callListening,
            speaking = callActive &&
                callStatus.contains("Falando", ignoreCase = true),
            controlling = callActive && controllingPhone,
            modeSilenced = callActive && callMode.silencesVoice
        )
        if (!callActive) CallBubbleService.hide(context)
    }
    // "Ei, Chat"/assistente padrão (v2.8): abre já na chamada.
    LaunchedEffect(loaded, PendingIntents.startCall, locked) {
        if (loaded && PendingIntents.startCall && !locked) {
            PendingIntents.startCall = false
            if (!callActive) withMicPermission { startCall() }
        }
    }
    // Toque na bolinha/notificação: mostra a tela da chamada.
    LaunchedEffect(PendingIntents.showCall) {
        if (PendingIntents.showCall) {
            PendingIntents.showCall = false
            // Bolinha de fora do app: abre direto na tela
            // do que ela está fazendo (v3.9).
            if (callActive) activityScreenVisible = true
        }
    }
    LaunchedEffect(PendingIntents.endCall) {
        if (PendingIntents.endCall) {
            PendingIntents.endCall = false
            endCall()
            (context as? MainActivity)?.closePipIfNeeded()
        }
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

    // Cérebro: mesma seção no seletor do composer e nas Configurações.
    val brainSection: @Composable () -> Unit = {
        BrainSection(
            memoryText = memoryText,
            onMemoryChange = { value ->
                memoryText = value
                scope.launch { store.setMemoryText(value) }
            },
            instrucoes = instrucoes,
            onInstrucoesChange = { value ->
                instrucoes = value
                scope.launch { store.setInstrucoes(value) }
            },
            tom = tom,
            onTomChange = { value ->
                tom = value
                scope.launch { store.setTom(value) }
            },
            personalidade = personalidade,
            onPersonalidadeChange = { value ->
                personalidade = value
                scope.launch { store.setPersonalidade(value) }
            },
            sobreVoce = sobreVoce,
            onSobreVoceChange = { value ->
                sobreVoce = value
                scope.launch { store.setSobreVoce(value) }
            },
            regras = regras,
            onRegrasChange = { value ->
                regras = value
                scope.launch { store.setRegras(value) }
            },
            formato = formato,
            onFormatoChange = { value ->
                formato = value
                scope.launch { store.setFormato(value) }
            },
            idioma = idioma,
            onIdiomaChange = { value ->
                idioma = value
                scope.launch { store.setIdioma(value) }
            },
            skills = allSkills(),
            activeSkillIds = activeSkillIds,
            onToggleSkill = { id, on ->
                activeSkillIds = if (on) activeSkillIds + id else activeSkillIds - id
                val json = stringSetToJson(activeSkillIds)
                scope.launch { store.setActiveSkills(json) }
            },
            onCreateSkill = { name, content ->
                val skill = Skill(
                    id = "app:" + name.lowercase() + ":" + System.currentTimeMillis(),
                    name = name, content = content
                )
                appSkills = appSkills + skill
                activeSkillIds = activeSkillIds + skill.id
                scope.launch {
                    store.setSkills(skillsToJson(appSkills))
                    store.setActiveSkills(stringSetToJson(activeSkillIds))
                }
                toast("Habilidade \"$name\" criada e ligada.")
            },
            onDeleteSkill = { skill ->
                appSkills = appSkills.filterNot { it.id == skill.id }
                activeSkillIds = activeSkillIds - skill.id
                scope.launch {
                    store.setSkills(skillsToJson(appSkills))
                    store.setActiveSkills(stringSetToJson(activeSkillIds))
                }
            },
            folderLinked = saveFolderEnabled && saveFolderUri.isNotBlank(),
            onRefreshSkills = { refreshNoteSkills() },
            onAgentsChanged = { refreshUserAgents() }
        )
    }

    // ---- Navegação do aplicativo (v2.9) ----
    // Auditoria: não havia BackHandler nenhum — voltar saía do
    // aplicativo em qualquer tela (chamada, Configurações,
    // subpáginas). Agora voltar desce uma etapa por vez.
    fun handleAppBack(): Boolean {
        return when {
            locked -> true // tela bloqueada: voltar não desbloqueia
            voiceRecording -> {
                cancelVoiceRecording()
                true
            }
            activityFullscreen != null -> {
                activityFullscreen = null
                true
            }
            activityScreenVisible -> {
                activityScreenVisible = false
                true
            }
            callActive && callScreenVisible -> {
                // Volta para a conversa, chamada continua.
                callScreenVisible = false
                true
            }
            settingsOpen -> {
                when {
                    sidebarTab == "personalizacao" &&
                        personalizacaoTab != "menu" ->
                        personalizacaoTab = "menu"
                    sidebarTab == "ideias" ->
                        sidebarTab = "projetos"
                    sidebarTab in setOf(
                        "controle", "notebook", "tv"
                    ) -> sidebarTab = "dispositivos"
                    sidebarTab in setOf(
                        "equipe", "grupos", "topicos"
                    ) -> settingsOpen = false
                    sidebarTab != "configuracoes" ->
                        sidebarTab = "configuracoes"
                    else -> settingsOpen = false
                }
                true
            }
            drawerState.isOpen -> {
                scope.launch { drawerState.close() }
                true
            }
            else -> false
        }
    }

    /**
     * Ela controlando o próprio Chat (ferramenta navegar_app):
     * barra lateral, Configurações e itens, Comandos, trocar
     * modelo/agente/provedor, conversa/chamada, voltar uma etapa.
     */
    fun navigateAppDestino(rawDestino: String): String {
        val destino = rawDestino.trim()
        val lower = destino.lowercase()
        fun openSettings(tab: String, label: String): String {
            sidebarTab = tab
            settingsOpen = true
            callScreenVisible = false
            scope.launch { drawerState.close() }
            return "Abri $label no aplicativo Chat. A chamada " +
                "continua; voltar desce uma etapa sem sair do app."
        }
        return when {
            // Apagar conversa por voz até o final (v3.3): a
            // confirmação sensível já foi conferida pelo
            // aplicativo (uma vez só); aqui apaga de verdade,
            // igual ao apagar da barra lateral (nota e áudios
            // junto). Título ambíguo nunca apaga chutando.
            lower.startsWith("apagar_conversa") -> {
                val wanted = destino.substringAfter(":", "")
                    .trim()
                val normalizedWanted =
                    CallModes.normalize(wanted)
                val target = when {
                    wanted.isBlank() ||
                        normalizedWanted in setOf(
                            "atual", "essa", "esta", "essa conversa",
                            "esta conversa", "a atual"
                        ) -> activeConversation()
                    else -> {
                        val exact = conversations.filter {
                            CallModes.normalize(it.title) ==
                                normalizedWanted
                        }
                        val partial = conversations.filter {
                            CallModes.normalize(it.title)
                                .contains(normalizedWanted) ||
                                normalizedWanted.contains(
                                    CallModes.normalize(it.title)
                                )
                        }
                        val pool = exact.ifEmpty { partial }
                        when {
                            pool.size == 1 -> pool.first()
                            pool.size > 1 -> return "Há " +
                                "${pool.size} conversas parecidas " +
                                "com \"$wanted\": " +
                                pool.take(6).joinToString("; ") {
                                    "\"${it.title}\""
                                } + ". Pergunte a ele qual, " +
                                "lendo os títulos, e não apague " +
                                "nenhuma ainda."
                            else -> null
                        }
                    }
                }
                if (target == null) {
                    "Não achei a conversa \"$wanted\" para " +
                        "apagar. Conversas: " +
                        conversations.take(8)
                            .joinToString("; ") {
                                "\"${it.title}\""
                            } + ". Pergunte qual é, sem apagar " +
                        "outra no lugar."
                } else {
                    val title = target.title
                    deleteConversationNote(target)
                    deleteAudioFiles(target.messages)
                    conversations.removeAll { it.id == target.id }
                    if (activeConversationId == target.id) {
                        activeConversationId =
                            conversations.firstOrNull()?.id
                    }
                    messagesVersion++
                    persistConversations()
                    "Apaguei a conversa \"$title\". Confirme " +
                        "falando uma vez só que apagou; não " +
                        "peça confirmação de novo."
                }
            }
            lower.startsWith("modelo:") -> {
                val name = destino.substringAfter(":").trim()
                val model = provider.models.firstOrNull {
                    it.equals(name, ignoreCase = true) ||
                        it.contains(name, ignoreCase = true)
                }
                if (model == null) {
                    "Não achei o modelo \"$name\" no provedor " +
                        "${provider.name}. Modelos: " +
                        provider.models.joinToString(", ") + "."
                } else {
                    modelByProvider =
                        modelByProvider + (provider.id to model)
                    scope.launch { store.setModel(provider.id, model) }
                    "Troquei o modelo para $model."
                }
            }
            lower.startsWith("agente:") -> {
                val name = destino.substringAfter(":").trim()
                val found = allAgents().firstOrNull {
                    it.name.equals(name, ignoreCase = true) ||
                        it.name.contains(name, ignoreCase = true)
                }
                if (found == null) {
                    "Não achei o agente \"$name\". Agentes: " +
                        allAgents().joinToString(", ") { it.name } + "."
                } else {
                    agentId = found.id
                    scope.launch { store.setAgent(found.id) }
                    "Troquei o agente para ${found.name}."
                }
            }
            lower.startsWith("provedor:") -> {
                val name = destino.substringAfter(":").trim()
                val found = PROVIDERS.firstOrNull {
                    it.name.equals(name, ignoreCase = true) ||
                        it.id.equals(name, ignoreCase = true) ||
                        it.name.contains(name, ignoreCase = true)
                }
                if (found == null) {
                    "Não achei o provedor \"$name\". Provedores: " +
                        PROVIDERS.joinToString(", ") { it.name } + "."
                } else {
                    providerId = found.id
                    scope.launch { store.setProvider(found.id) }
                    "Troquei o provedor para ${found.name}."
                }
            }
            else -> when (CallModes.normalize(destino)
                .replace(" ", "_")
            ) {
                "conversa", "voltar_conversa" -> {
                    settingsOpen = false
                    callScreenVisible = false
                    scope.launch { drawerState.close() }
                    "Voltei para a conversa. A chamada continua."
                }
                "chamada", "voltar_chamada" -> {
                    settingsOpen = false
                    scope.launch { drawerState.close() }
                    if (callActive) {
                        callScreenVisible = true
                        "Mostrei a tela da chamada."
                    } else {
                        "Não há chamada ativa agora."
                    }
                }
                "encerrar_chamada" -> {
                    if (callActive) {
                        endCall()
                        "Encerrei a chamada."
                    } else {
                        "Não há chamada ativa agora."
                    }
                }
                "barra_lateral", "menu", "conversas" -> {
                    settingsOpen = false
                    callScreenVisible = false
                    scope.launch { drawerState.open() }
                    "Abri a barra lateral com as conversas."
                }
                "fechar_barra" -> {
                    scope.launch { drawerState.close() }
                    "Fechei a barra lateral."
                }
                "nova_conversa" -> {
                    pendingQuote = null
                    val conv = Conversation(
                        temporary = temporaryMode
                    )
                    conversations.add(0, conv)
                    activeConversationId = conv.id
                    messagesVersion++
                    settingsOpen = false
                    callScreenVisible = false
                    scope.launch { drawerState.close() }
                    "Comecei uma conversa nova."
                }
                "configuracoes" ->
                    openSettings("configuracoes", "as Configurações")
                "provedores" ->
                    openSettings("provedores", "os Provedores")
                "personalizacao" -> {
                    personalizacaoTab = "menu"
                    openSettings("personalizacao", "a Personalização")
                }
                "pasta" -> openSettings(
                    "pasta", "Salvar conversas numa pasta"
                )
                "cerebro" -> openSettings("cerebro", "o Cérebro")
                "voz" -> openSettings("voz", "a Voz")
                "controle" -> openSettings(
                    "controle", "o Controlar o celular"
                )
                "comandos" -> openSettings("comandos", "os Comandos")
                "comandos_ativos" -> openSettings(
                    "comandos_ativos", "os Comandos ativos"
                )
                "nao_consegui" -> openSettings(
                    "nao_consegui", "o Não consegui"
                )
                // v3.1: ela toca em "Mandar pro Trevor" de
                // verdade — abre a página e o e-mail preenchido
                // para ele confirmar o envio.
                "mandar_lista_trevor", "mandar_pro_trevor" ->
                    sendFailureListToTrevor()
                "copiar_lista_nao_consegui", "copiar_lista" -> {
                    sidebarTab = "nao_consegui"
                    settingsOpen = true
                    callScreenVisible = false
                    copyFailureList()
                }
                "prompts" -> openSettings(
                    "prompts", "os Prompts prontos"
                )
                "respostas" ->
                    openSettings("respostas", "as Respostas")
                "busca" -> openSettings(
                    "busca", "a Busca no histórico"
                )
                "uso" -> openSettings("uso", "o Uso de hoje")
                "backup" -> openSettings(
                    "backup", "o Backup e restauração"
                )
                "seguranca" ->
                    openSettings("seguranca", "a Segurança")
                "projetos" -> openSettings(
                    "projetos", "os Projetos futuros"
                )
                "ideias" -> openSettings("ideias", "as Ideias")
                "atualizacao" ->
                    openSettings("atualizacao", "a Atualização")
                "avisos" -> openSettings("avisos", "os Avisos")
                "dispositivos" -> openSettings(
                    "dispositivos", "os Dispositivos"
                )
                "notebook" -> openSettings(
                    "notebook", "o Notebook"
                )
                "tv" -> openSettings("tv", "a TV")
                "fontes", "temas", "letra", "cor", "papel",
                "balao", "avatares", "espacamento" -> {
                    personalizacaoTab =
                        CallModes.normalize(destino).replace(" ", "_")
                    openSettings(
                        "personalizacao", "a Personalização"
                    )
                }
                "busca_internet_ligar" -> {
                    webSearch = true
                    scope.launch { store.setWebSearch(true) }
                    "Liguei a busca na internet."
                }
                "busca_internet_desligar" -> {
                    webSearch = false
                    scope.launch { store.setWebSearch(false) }
                    "Desliguei a busca na internet."
                }
                "temporario_ligar" -> {
                    if (!temporaryMode) {
                        temporaryMode = true
                        val conv = Conversation(temporary = true)
                        conversations.add(0, conv)
                        activeConversationId = conv.id
                        messagesVersion++
                    }
                    settingsOpen = false
                    callScreenVisible = false
                    "Liguei o modo temporário."
                }
                "temporario_desligar" -> {
                    temporaryMode = false
                    "Desliguei o modo temporário."
                }
                "voltar" -> {
                    if (handleAppBack()) {
                        "Voltei uma etapa dentro do aplicativo, " +
                            "sem sair dele."
                    } else {
                        "Já está na conversa, não há etapa " +
                            "anterior dentro do aplicativo."
                    }
                }
                else -> "Não conheço o destino \"$destino\" no " +
                    "aplicativo. Destinos: conversa, barra_lateral, " +
                    "nova_conversa, configuracoes, comandos, " +
                    "comandos_ativos, nao_consegui, " +
                    "mandar_lista_trevor, " +
                    "copiar_lista_nao_consegui, " +
                    "provedores, personalizacao, cerebro, voz, " +
                    "controle, avisos, atualizacao, chamada, " +
                    "apagar_conversa:TITULO, " +
                    "apagar_conversa_atual, " +
                    "voltar, modelo:NOME, agente:NOME, " +
                    "provedor:NOME."
            }
        }
    }

    // A ferramenta navegar_app chama isto da thread de controle;
    // o estado da tela muda na thread principal.
    SideEffect {
        PhoneControl.onAppNavigation = { destino ->
            var result = ""
            val latch = java.util.concurrent.CountDownLatch(1)
            scope.launch {
                try {
                    result = navigateAppDestino(destino)
                } catch (e: Exception) {
                    result = "Não consegui fazer isso no " +
                        "aplicativo: ${e.message ?: "erro"}."
                } finally {
                    latch.countDown()
                }
            }
            latch.await(5, java.util.concurrent.TimeUnit.SECONDS)
            result.ifBlank {
                "Pedi para o aplicativo fazer isso."
            }
        }
    }

    SideEffect {
        if (loaded) {
            context.getSharedPreferences("retomada", Context.MODE_PRIVATE)
                .edit().putString("convId", activeConversationId ?: "")
                .apply()
        }
    }
    val fontFamily = rememberFontFamily(fontId)

    // Tema efetivo (v3.13): conversa > automático > geral.
    // Nas Configurações vale o geral/automático, para ele
    // escolher vendo o tema que está mexendo.
    @Suppress("UNUSED_EXPRESSION") autoThemeTick
    val currentHour = java.util.Calendar.getInstance()
        .get(java.util.Calendar.HOUR_OF_DAY)
    val isDayPeriod = if (themeExtras.dayHour < themeExtras.nightHour) {
        currentHour in themeExtras.dayHour until themeExtras.nightHour
    } else {
        currentHour >= themeExtras.dayHour ||
            currentHour < themeExtras.nightHour
    }
    val baseThemeName = if (themeExtras.auto) {
        if (isDayPeriod) themeExtras.dayTheme else themeExtras.nightTheme
    } else themeName
    val conversationThemeName = activeConversation()?.themeId
        ?.takeIf { it.isNotBlank() }
    val effectiveThemeName = if (!settingsOpen &&
        conversationThemeName != null
    ) conversationThemeName else baseThemeName
    val customThemeDefs = remember(themeExtras.customThemes) {
        themeExtras.customThemes.map { customThemeDef(it) }
    }
    SideEffect {
        val def = chatThemeDef(effectiveThemeName, customThemeDefs)
        val c = if (def.colors.primary == Color.White ||
            def.colors.primary == Color.Black
        ) def.colors.secondary else def.colors.primary
        com.cysarnujon.chat.control.ScreenMarkers
            .setCursorTheme(
                context,
                android.graphics.Color.rgb(
                    (c.red * 255).toInt(),
                    (c.green * 255).toInt(),
                    (c.blue * 255).toInt()
                ),
                com.cysarnujon.chat.ui.cursorStyleFor(def.id)
            )
    }

    ChatTheme(
        themeName = effectiveThemeName,
        fontFamily = fontFamily,
        accentHex = accentColor,
        customThemes = customThemeDefs,
        animatedBackground = themeExtras.animated,
        touchEffect = themeExtras.touch
    ) {
        // Voltar desce uma etapa (v2.9): chamada -> conversa,
        // subpágina -> Configurações, Configurações -> conversa,
        // barra lateral fecha. Na conversa, voltar sai normal.
        BackHandler(
            enabled = locked || voiceRecording ||
                (callActive && callScreenVisible) ||
                settingsOpen || drawerState.isOpen
        ) {
            handleAppBack()
        }
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier.width(340.dp),
                    drawerContainerColor = MaterialTheme.colorScheme.background
                ) {
                    SidebarContent(
                        tab = "conversas",
                        onTabChange = { tab ->
                            sidebarTab = tab
                            settingsOpen = true
                            scope.launch { drawerState.close() }
                        },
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
                                ?.let {
                                    deleteConversationNote(it)
                                    deleteAudioFiles(it.messages)
                                }
                            conversations.removeAll { it.id == id }
                            if (activeConversationId == id) {
                                activeConversationId = conversations.firstOrNull()?.id
                            }
                            messagesVersion++
                            persistConversations()
                        },
                        store = store,
                        activeProviderId = providerId,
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
                        themeName = baseThemeName,
                        onThemeChange = { theme ->
                            themeName = theme
                            scope.launch { store.setTheme(theme) }
                            if (themeExtras.auto) {
                                themeExtras = if (isDayPeriod) {
                                    themeExtras.copy(dayTheme = theme)
                                } else {
                                    themeExtras.copy(nightTheme = theme)
                                }
                                persistThemeExtras()
                            }
                        },
                        themeExtras = themeExtras,
                        onThemeExtrasChange = { extras ->
                            themeExtras = extras
                            persistThemeExtras()
                        },
                        onConversationThemeChange = { convId, themeId ->
                            conversations.firstOrNull { it.id == convId }
                                ?.themeId = themeId
                            messagesVersion++
                            persistConversations()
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
                            if (effectiveModel.isNotBlank() || providerRemoved) {
                                Text(
                                    text = if (providerRemoved) removedProviderName
                                    else provider.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (providerRemoved) "removido do app"
                                    else effectiveModel,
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
                            }
                            // Sem aviso de conversa temporária (pedido do usuário):
                            // o ícone aceso já mostra o modo.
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
                            if (callActive) {
                                callScreenVisible = !callScreenVisible
                            } else {
                                withMicPermission { startCall() }
                            }
                        }) {
                            Icon(
                                Icons.Filled.Phone,
                                contentDescription = if (callActive) "Detalhes da chamada na conversa" else "Chamada de voz",
                                modifier = Modifier.size(28.dp)
                            )
                        }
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

                    // Mensagens (com papel de parede atrás, se escolhido)
                    val conv = activeConversation()
                    @Suppress("UNUSED_EXPRESSION") messagesVersion
                    // Cópia da lista a cada recomposição: com a mesma
                    // referência mutável o Compose pulava a MessageList e a
                    // marcação do marca-texto só aparecia ao sair e voltar
                    // da conversa (bug relatado pelo usuário na v1.9).
                    val messages = conv?.messages?.toList().orEmpty()
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        WallpaperBackground(wallpaperColor, wallpaperUri)
                    if (!loaded) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else if (messages.isEmpty() && !sending) {
                        Welcome(
                            modifier = Modifier.fillMaxSize(),
                            provider = provider,
                            hasKey = provider.isReady(store.getKey(provider.id), store.getExtra(provider.id)).also { keyVersion },
                            onOpenProviders = {
                                sidebarTab = "provedores"
                                settingsOpen = true
                            }
                        )
                    } else {
                        MessageList(
                            modifier = Modifier.fillMaxSize(),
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
                            onBranchMessage = { msg -> branchFromMessage(msg) },
                            onDeleteMessage = { msg -> deletingMsg = msg },
                            bubbleStyle = bubbleStyle,
                            showAvatars = showAvatars,
                            userAvatarUri = userAvatarUri,
                            aiAvatarUri = aiAvatarUri,
                            messageSpacing = messageSpacing,
                            onSpeakMessage = { msg -> toggleSpeak(msg) },
                            onReactionChange = { msg, reaction ->
                                val conv = activeConversation()
                                val idx = conv?.messages?.indexOfFirst { it.id == msg.id } ?: -1
                                if (conv != null && idx >= 0) {
                                    conv.messages[idx] = conv.messages[idx].copy(reaction = reaction)
                                    messagesVersion++
                                    persistConversations()
                                }
                            },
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
                    // Sem barra (v3.7): só o ícone flutuante
                    // sobre a conversa, arrastável para cima,
                    // para baixo e para os lados, inteiro na
                    // tela. Toque abre o painel mínimo da
                    // chamada; telefone do topo também alterna.
                    if (callActive && !CallState.inPip) {
                        InAppCallBubble(
                            listening = callListening,
                            speaking = callStatus.contains(
                                "Falando", ignoreCase = true
                            ),
                            controlling = controllingPhone,
                            silenced = callMode.silencesVoice,
                            onTap = {
                                // Captura a tela atual antes
                                // de abrir (v3.15), para a
                                // parte Celular mostrar onde
                                // ele está, não quadro velho.
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        if (ScreenVision
                                                .isAvailable(context)
                                        ) {
                                            ScreenVision
                                                .captureBitmap(
                                                    context,
                                                    timeoutMs = 1200L
                                                )
                                        }
                                    }
                                    if (ScreenVision
                                            .lastFrameAgeSeconds() > 20L
                                    ) {
                                        ScreenVision
                                            .clearLastFrame()
                                    }
                                    activityScreenVisible = true
                                }
                            }
                        )
                    }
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

                    if (resumeNote.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                        ) {
                            Text(
                                resumeNote,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { resumeNote = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Fechar aviso")
                            }
                        }
                    }

                    // Sem barra (v3.7, pedido dele igual ao
                    // OpenCode): durante a chamada fica só a
                    // bolinha do ícone. Este painel mínimo só
                    // aparece quando ele toca na bolinha ou no
                    // telefone do topo, e ele fecha no X —
                    // status, Agora:, modo, erro, links/player,
                    // modelo e desligar continuam aqui, nada
                    // perdido, sem ocupar a conversa.
                    if (callActive && callScreenVisible) {
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(10.dp).clip(CircleShape)
                                        .background(
                                            when {
                                                controllingPhone -> Color(0xFFFB923C)
                                                callListening -> Color(0xFF4ADE80)
                                                else -> MaterialTheme.colorScheme.outline
                                            }
                                        )
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (callUsesLive) "Gemini ao vivo" else provider.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        listOf(
                                            understandingLine,
                                            callStatus,
                                            if (callMode != CallModes.Mode.NENHUM)
                                                "${callMode.label} — fale \"continuar\" para desativar" else "",
                                            if (controllingPhone)
                                                controlAction.ifBlank { "Controlando o celular..." } else ""
                                        ).firstOrNull { it.isNotBlank() }
                                            ?: "Chamada em andamento",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (callUsesLive) {
                                    var modelMenuOpen by remember { mutableStateOf(false) }
                                    Box {
                                        Text(
                                            liveModel,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                            maxLines = 1,
                                            modifier = Modifier.clip(RoundedCornerShape(999.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .clickable { modelMenuOpen = true }
                                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                        DropdownMenu(
                                            expanded = modelMenuOpen,
                                            onDismissRequest = { modelMenuOpen = false }
                                        ) {
                                            GEMINI_LIVE_MODELS.forEach { model ->
                                                DropdownMenuItem(
                                                    text = { Text(model) },
                                                    onClick = {
                                                        modelMenuOpen = false
                                                        if (model != liveModel) {
                                                            liveModel = model
                                                            scope.launch { store.setLiveModel(model) }
                                                            liveCall?.stop(); liveCall = null
                                                            liveError = null
                                                            callActive = false
                                                            startCall()
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(6.dp))
                                }
                                IconButton(
                                    onClick = { toggleLiveCamera() },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.PhotoCamera,
                                        contentDescription =
                                            if (liveCameraOn) {
                                                "Desligar câmera"
                                            } else {
                                                "Mostrar a câmera"
                                            },
                                        tint = if (liveCameraOn) {
                                            MaterialTheme
                                                .colorScheme.primary
                                        } else {
                                            MaterialTheme
                                                .colorScheme.onSurface
                                        }
                                    )
                                }
                                IconButton(
                                    onClick = { callScreenVisible = false },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Fechar painel da chamada"
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFE03131),
                                    contentColor = Color.White,
                                    modifier = Modifier.size(40.dp).clickable { endCall() }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.CallEnd, contentDescription = "Encerrar chamada", modifier = Modifier.size(24.dp))
                                    }
                                }
                            }
                            if (callTranscript.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(callTranscript, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                            liveError?.let { err ->
                                Spacer(Modifier.height(6.dp))
                                Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        liveCall?.stop(); liveCall = null
                                        liveError = null; callActive = false; startCall()
                                    }) { Text("Tentar de novo") }
                                    OutlinedButton(onClick = {
                                        liveCall?.stop(); liveCall = null
                                        liveError = null; callUsesLive = false
                                        callLiveFellBack = true
                                        callStatus = "Ouvindo... pode falar"
                                        startListeningInCall(force = true)
                                    }) { Text("Usar chamada comum") }
                                }
                            }
                            run {
                                callLinkItems.forEach { (title, url) ->
                                    val videos = extractYouTubeVideos(url)
                                    if (title.isNotBlank() && videos.isEmpty()) {
                                        Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (videos.isNotEmpty()) {
                                        videos.forEach { YouTubeEmbed(it, Modifier.fillMaxWidth()) }
                                    } else {
                                        LinkPreviewCard(url, Modifier.fillMaxWidth())
                                    }
                                }
                            }
                        }
                    }

                    // Botões de escolha (v3.6)
                    if ((callActive &&
                            (pendingChoiceLabel.isNotBlank() ||
                                pendingCommonControl != null ||
                                pendingTrevorEmail != null)) ||
                        pendingNotebookText != null ||
                        pendingAgentCreate != null ||
                        pendingLista4Text != null ||
                        pendingSearchAction != null
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                pendingChoiceLabel.ifBlank { "Você confirma?" },
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = { answerChoice(true) }) { Text("Sim") }
                            OutlinedButton(onClick = { answerChoice(false) }) { Text("Não") }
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
                            if (providerRemoved) {
                                providerId = provider.id
                                scope.launch { store.setProvider(provider.id) }
                            }
                            modelByProvider = modelByProvider + (provider.id to model)
                            scope.launch { store.setModel(provider.id, model) }
                        },
                        customModel = customModelByProvider[provider.id].orEmpty(),
                        onCustomModelChange = { value ->
                            customModelByProvider = customModelByProvider + (provider.id to value)
                            scope.launch { store.setCustomModel(provider.id, value) }
                        },
                        webSearch = webSearch,
                        hasAttachments = pendingAttachments.isNotEmpty(),
                        sending = sending,
                        voiceRecording = voiceRecording,
                        voiceRecordingStartedAt = voiceRecordingStartedAt,
                        dictationTranscribing = dictationTranscribing,
                        onAttach = { attachSheetOpen = true },
                        onMic = { startVoiceRecording() },
                        onCancelVoice = { cancelVoiceRecording() },
                        onSendVoice = { sendVoiceMessage() },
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
                            if (callActive && atts.isEmpty() &&
                                text.isNotBlank()
                            ) {
                                // Falar e escrever juntos (v3.6):
                                // digitado entra na mesma
                                // conversa/chamada, sem tela nova.
                                if (callUsesLive) {
                                    val conv = ensureConversation()
                                    conv.messages.add(
                                        ChatMessage(
                                            role = "user",
                                            text = text.trim(),
                                            quotedText =
                                                quote?.second,
                                            quotedAuthor =
                                                quote?.first
                                        )
                                    )
                                    conv.updatedAt = System.currentTimeMillis()
                                    messagesVersion++
                                    persistConversations()
                                    lastLiveUserSaved = text.trim()
                                    lastLiveUserMessageId = ""
                                    PhoneControl.noteRequest(text)
                                    liveCall?.sendTextContext(
                                        if (quote != null)
                                            "Respondendo a este " +
                                                "trecho citado (de " +
                                                quote.first +
                                                "):\n> " +
                                                quote.second
                                                    .replace(
                                                        "\n",
                                                        "\n> "
                                                    ) +
                                                "\n\n" +
                                                text.trim()
                                        else text.trim()
                                    )
                                } else {
                                    handleCommonCallSpeech(
                                        text.trim(), quote
                                    )
                                }
                            } else {
                                sendMessage(text, atts, quote = quote)
                            }
                            }
                        },
                        onStop = { stopSending() },
                        activeSkillCount = activeSkillIds.size,
                        onBrainClick = { brainSheetOpen = true }
                    )
                }
            }
        }

        if (attachSheetOpen) {
            AttachSheet(
                webSearch = webSearch,
                onWebSearchChange = { on ->
                    webSearch = on
                    scope.launch { store.setWebSearch(on) }
                    toast(
                        if (on) "Busca na internet ligada — vale para qualquer provedor e modelo."
                        else "Busca na internet desligada."
                    )
                },
                quickPrompts = quickPrompts,
                onPromptPick = { prompt ->
                    attachSheetOpen = false
                    input = if (input.isBlank()) prompt.text
                    else input.trimEnd() + " " + prompt.text
                },
                compareEnabled = compareEnabled,
                onCompareClick = {
                    attachSheetOpen = false
                    compareDialogOpen = true
                },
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
                    activeProviderId = providerId,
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
                    themeName = baseThemeName,
                    onThemeChange = { theme ->
                        themeName = theme
                        scope.launch { store.setTheme(theme) }
                        if (themeExtras.auto) {
                            themeExtras = if (isDayPeriod) {
                                themeExtras.copy(dayTheme = theme)
                            } else {
                                themeExtras.copy(nightTheme = theme)
                            }
                            persistThemeExtras()
                        }
                    },
                    themeExtras = themeExtras,
                    onThemeExtrasChange = { extras ->
                        themeExtras = extras
                        persistThemeExtras()
                    },
                    onConversationThemeChange = { convId, themeId ->
                        conversations.firstOrNull { it.id == convId }
                            ?.themeId = themeId
                        messagesVersion++
                        persistConversations()
                    },
                    onClose = { settingsOpen = false },
                    onOpenSettings = { },
                    saveFolderEnabled = saveFolderEnabled,
                    saveFolderName = saveFolderName,
                    onSaveFolderToggle = { enabled ->
                        saveFolderEnabled = enabled
                        PhoneControl.rememberVaultFolder(
                            context, enabled, saveFolderUri, saveFolderName
                        )
                        scope.launch {
                            store.setSaveFolder(enabled, saveFolderUri, saveFolderName)
                        }
                        refreshNoteAgents()
                        refreshNoteSkills()
                        if (enabled) syncConversationNotes()
                    },
                    onSaveFolderChosen = { uri, name ->
                        saveFolderUri = uri
                        saveFolderName = name
                        saveFolderEnabled = true
                        PhoneControl.rememberVaultFolder(
                            context, true, uri, name
                        )
                        scope.launch { store.setSaveFolder(true, uri, name) }
                        toast("Conversas serão salvas em: $name")
                        refreshNoteAgents()
                        refreshNoteSkills()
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
                    brainSection = brainSection,
                    agents = allAgents(),
                    onDailySummaryNow = {
                        postAssistantNote(dailySummaryText())
                    },
                    toolNames = PhoneControl
                        .toolDeclarations(context).let { arr ->
                            (0 until arr.length()).mapNotNull {
                                arr.optJSONObject(it)
                                    ?.optString("name")
                                    ?.takeIf { n -> n.isNotBlank() }
                            }
                        },
                    accentColor = accentColor,
                    onAccentColorChange = { value ->
                        accentColor = value
                        scope.launch { store.setAccentColor(value) }
                    },
                    wallpaperColor = wallpaperColor,
                    onWallpaperColorChange = { value ->
                        wallpaperColor = value
                        scope.launch { store.setWallpaperColor(value) }
                    },
                    wallpaperUri = wallpaperUri,
                    onWallpaperUriChange = { value ->
                        wallpaperUri = value
                        scope.launch { store.setWallpaperUri(value) }
                    },
                    bubbleStyle = bubbleStyle,
                    onBubbleStyleChange = { value ->
                        bubbleStyle = value
                        scope.launch { store.setBubbleStyle(value) }
                    },
                    showAvatars = showAvatars,
                    onShowAvatarsChange = { on ->
                        showAvatars = on
                        scope.launch { store.setShowAvatars(on) }
                    },
                    userAvatarUri = userAvatarUri,
                    onUserAvatarUriChange = { value ->
                        userAvatarUri = value
                        scope.launch { store.setUserAvatarUri(value) }
                    },
                    aiAvatarUri = aiAvatarUri,
                    onAiAvatarUriChange = { value ->
                        aiAvatarUri = value
                        scope.launch { store.setAiAvatarUri(value) }
                    },
                    messageSpacing = messageSpacing,
                    onMessageSpacingChange = { value ->
                        messageSpacing = value
                        scope.launch { store.setMessageSpacing(value) }
                    },
                    geminiVoice = geminiVoice,
                    onGeminiVoiceChange = { value ->
                        geminiVoice = value
                        scope.launch { store.setGeminiVoice(value) }
                    },
                    callAttendant = callAttendant,
                    onCallAttendantChange = { value ->
                        callAttendant = value
                        callLiveFellBack = false
                        scope.launch {
                            store.setCallAttendant(value)
                        }
                        toast(
                            if (value == "gemini_live") {
                                "Quem atende a chamada: voz " +
                                    "ao vivo do Gemini"
                            } else {
                                "Quem atende a chamada: " +
                                    "modelo escolhido"
                            }
                        )
                    },
                    onPreviewVoice = { voice, onFinished ->
                        previewVoice(voice, onFinished)
                    },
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


        // Tela do que ela está fazendo (v3.10, imagem
        // aprovada por ele): dividida em Celular (cima) e
        // Notebook (baixo), cada um com a tela, touchpad
        // discreto, botão de tela cheia e os passos
        // daquele aparelho. X/voltar fecha sem encerrar.
        if (activityScreenVisible && callActive) {
            var tick by remember { mutableStateOf(0) }
            var notebookBitmap by remember {
                mutableStateOf<android.graphics.Bitmap?>(null)
            }
            var notebookStale by remember {
                mutableStateOf(false)
            }
            var phoneBitmap by remember {
                mutableStateOf<android.graphics.Bitmap?>(
                    ScreenVision.lastFrameBitmap
                )
            }
            val notebookPaired = Notebook.isPaired(context) &&
                com.cysarnujon.chat.control.CommandToggles
                    .isOn(context, "notebook")
            // Cursor dele nos touchpads (fração 0..1).
            var phoneFx by remember { mutableStateOf(0.75f) }
            var phoneFy by remember { mutableStateOf(0.5f) }
            var noteFx by remember {
                mutableStateOf(Notebook.cursorX1000 / 1000f)
            }
            var noteFy by remember {
                mutableStateOf(Notebook.cursorY1000 / 1000f)
            }
            var userMovedPhoneAt by remember {
                mutableStateOf(0L)
            }
            var userMovedNoteAt by remember {
                mutableStateOf(0L)
            }
            var lastNoteSendAt by remember { mutableStateOf(0L) }
            var expandedStepId by remember {
                mutableStateOf<Long?>(null)
            }
            // TV (v3.17): a TV não entrega imagem; o
            // painel mostra o estado dela, atualizado
            // fora da thread principal enquanto a tela
            // estiver aberta.
            var tvStateText by remember {
                mutableStateOf("Buscando o estado da TV...")
            }
            LaunchedEffect(Unit) {
                while (true) {
                    tvStateText = withContext(Dispatchers.IO) {
                        TvControl.stateSummary(context)
                    }
                    kotlinx.coroutines.delay(4000)
                }
            }

            fun sendNotebookMouse(action: String) {
                val now = System.currentTimeMillis()
                if (action == "mover" &&
                    now - lastNoteSendAt < 120
                ) {
                    return
                }
                lastNoteSendAt = now
                val x = (noteFx * 1000).toInt()
                val y = (noteFy * 1000).toInt()
                scope.launch(Dispatchers.IO) {
                    Notebook.userMouse(context, action, x, y)
                }
            }
            fun movePhoneCursor(fx: Float, fy: Float) {
                phoneFx = fx.coerceIn(0f, 1f)
                phoneFy = fy.coerceIn(0f, 1f)
                userMovedPhoneAt = System.currentTimeMillis()
                PhoneControl.userTookControl()
                ScreenMarkers.moveCursorDirect(
                    context, phoneFx, phoneFy
                )
            }
            fun moveNotebookCursor(fx: Float, fy: Float) {
                noteFx = fx.coerceIn(0f, 1f)
                noteFy = fy.coerceIn(0f, 1f)
                userMovedNoteAt = System.currentTimeMillis()
                PhoneControl.userTookControl()
                sendNotebookMouse("mover")
            }
            // Tocar onde o cursor está (v3.14): toque curto
            // na prévia/touchpad clica ali de verdade, sem
            // pausar ela. A tela do que ela está fazendo
            // fecha para o toque cair no aplicativo de
            // baixo, na mesma posição do cursor.
            fun tapPhoneAt(fx: Float, fy: Float) {
                PhoneControl.userTookControl()
                phoneFx = fx.coerceIn(0f, 1f)
                phoneFy = fy.coerceIn(0f, 1f)
                userMovedPhoneAt = System.currentTimeMillis()
                ScreenMarkers.moveCursorToFraction(
                    context, phoneFx, phoneFy
                )
                val x = phoneFx
                val y = phoneFy
                activityFullscreen = null
                activityScreenVisible = false
                callStatus = "Toquei onde o cursor estava."
                scope.launch {
                    kotlinx.coroutines.delay(600)
                    withContext(Dispatchers.IO) {
                        PhoneControl.userTapAtFraction(x, y)
                    }
                }
            }
            fun tapPhoneCursor() {
                tapPhoneAt(phoneFx, phoneFy)
            }
            // Notebook (v3.14): toque curto na prévia move a
            // setinha para ali e clica; touchpad clica onde
            // a setinha já está. Sem pausar ela.
            fun clickNotebookAt(fx: Float, fy: Float) {
                PhoneControl.userTookControl()
                noteFx = fx.coerceIn(0f, 1f)
                noteFy = fy.coerceIn(0f, 1f)
                userMovedNoteAt = System.currentTimeMillis()
                val x = (noteFx * 1000).toInt()
                val y = (noteFy * 1000).toInt()
                scope.launch(Dispatchers.IO) {
                    Notebook.userMouse(
                        context, "mover", x, y
                    )
                    Notebook.userMouse(
                        context, "clicar", x, y
                    )
                }
            }

            LaunchedEffect(Unit) {
                CallBubbleService.hide(context)
                while (true) {
                    kotlinx.coroutines.delay(600)
                    tick++
                    // Cursor dela (celular) acompanha, se ele
                    // não acabou de mexer no touchpad.
                    if (System.currentTimeMillis() -
                        userMovedPhoneAt > 3000
                    ) {
                        ScreenMarkers.cursorFraction(context)
                            ?.let { (fx, fy) ->
                                phoneFx = fx
                                phoneFy = fy
                            }
                    }
                    if (System.currentTimeMillis() -
                        userMovedNoteAt > 3000
                    ) {
                        noteFx = Notebook.cursorX1000 / 1000f
                        noteFy = Notebook.cursorY1000 / 1000f
                    }
                    ScreenVision.lastFrameBitmap?.let {
                        phoneBitmap = it
                    }
                }
            }
            LaunchedEffect(notebookPaired) {
                if (!notebookPaired) return@LaunchedEffect
                while (true) {
                    val bytes = withContext(Dispatchers.IO) {
                        Notebook.fetchScreenPng(context)
                    }
                    if (bytes != null) {
                        notebookBitmap =
                            android.graphics.BitmapFactory
                                .decodeByteArray(
                                    bytes, 0, bytes.size
                                )
                        notebookStale = false
                    } else if (notebookBitmap != null) {
                        notebookStale = true
                    }
                    kotlinx.coroutines.delay(3000)
                }
            }
            // Tela cheia na horizontal (v3.10).
            val activity = context as? android.app.Activity
            DisposableEffect(activityFullscreen) {
                if (activityFullscreen != null) {
                    activity?.requestedOrientation =
                        android.content.pm.ActivityInfo
                            .SCREEN_ORIENTATION_LANDSCAPE
                }
                onDispose {
                    activity?.requestedOrientation =
                        android.content.pm.ActivityInfo
                            .SCREEN_ORIENTATION_UNSPECIFIED
                }
            }

            @Composable
            fun Touchpad(
                label: String,
                onDrag: (Float, Float) -> Unit,
                onTap: () -> Unit
            ) {
                Column(
                    modifier = Modifier.width(54.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline,
                            RoundedCornerShape(12.dp)
                        )
                        // Gesto único (v3.16): antes arrastar e
                        // tocar eram dois detectores brigando
                        // e o toque curto do touchpad do
                        // notebook não clicava. Agora: arrasto
                        // move, toque curto sem arrastar clica
                        // onde o cursor está.
                        .pointerInput(label) {
                            awaitPointerEventScope {
                                while (true) {
                                    val down = awaitFirstDown()
                                    down.consume()
                                    val start = down.position
                                    var last = down.position
                                    var total = 0f
                                    var up = false
                                    while (!up) {
                                        val event =
                                            awaitPointerEvent()
                                        val change =
                                            event.changes
                                                .firstOrNull()
                                                ?: break
                                        if (!change.pressed) {
                                            up = true
                                        } else {
                                            val dx =
                                                change.position.x -
                                                    last.x
                                            val dy =
                                                change.position.y -
                                                    last.y
                                            total += kotlin.math
                                                .hypot(dx, dy)
                                            if (total > 14f) {
                                                onDrag(
                                                    dx / 260f,
                                                    dy / 260f
                                                )
                                            }
                                            last = change.position
                                            change.consume()
                                        }
                                    }
                                    val movedTotal = kotlin.math
                                        .hypot(
                                            last.x - start.x,
                                            last.y - start.y
                                        )
                                    if (total <= 14f &&
                                        movedTotal <= 14f
                                    ) {
                                        onTap()
                                    }
                                }
                            }
                        }
                        .padding(vertical = 8.dp),
                    horizontalAlignment =
                        Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Filled.TouchApp,
                        contentDescription = label,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Touchpad",
                        style = MaterialTheme.typography
                            .labelSmall,
                        maxLines = 1
                    )
                }
            }

            @Composable
            fun StepsBox(
                steps: List<ActionSteps.Step>,
                emptyText: String
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline
                                .copy(alpha = 0.6f),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(
                            horizontal = 10.dp, vertical = 6.dp
                        )
                ) {
                    if (steps.isEmpty()) {
                        Text(
                            emptyText,
                            style = MaterialTheme.typography
                                .bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                    } else {
                        // Passos com origem (v3.14): o que
                        // ela está fazendo e como ela viu a
                        // informação; tocar abre a evidência
                        // (trecho da nota, site, tela...).
                        steps.takeLast(8)
                            .forEachIndexed { index, step ->
                                val expanded =
                                    expandedStepId == step.id
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(
                                            RoundedCornerShape(
                                                8.dp
                                            )
                                        )
                                        .clickable {
                                            expandedStepId =
                                                if (expanded) {
                                                    null
                                                } else {
                                                    step.id
                                                }
                                        }
                                        .padding(vertical = 3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth(),
                                        verticalAlignment =
                                            Alignment
                                                .CenterVertically
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = when (
                                                step.status
                                            ) {
                                                ActionSteps
                                                    .Status
                                                    .FAZENDO ->
                                                    Color(
                                                        0xFFFB923C
                                                    )
                                                ActionSteps
                                                    .Status
                                                    .FEITO ->
                                                    Color(
                                                        0xFF4ADE80
                                                    )
                                                ActionSteps
                                                    .Status
                                                    .NAO_CONSEGUI ->
                                                    MaterialTheme
                                                        .colorScheme
                                                        .error
                                                ActionSteps
                                                    .Status
                                                    .CONFIRMACAO ->
                                                    MaterialTheme
                                                        .colorScheme
                                                        .primary
                                            },
                                            modifier = Modifier
                                                .size(22.dp)
                                        ) {
                                            Box(
                                                contentAlignment =
                                                    Alignment
                                                        .Center
                                            ) {
                                                Text(
                                                    "${index + 1}",
                                                    style =
                                                        MaterialTheme
                                                            .typography
                                                            .labelMedium,
                                                    color =
                                                        Color.Black
                                                )
                                            }
                                        }
                                        Spacer(
                                            Modifier.width(8.dp)
                                        )
                                        Text(
                                            step.title
                                                .removeSuffix(
                                                    "..."
                                                ),
                                            style =
                                                MaterialTheme
                                                    .typography
                                                    .bodyMedium,
                                            modifier =
                                                Modifier
                                                    .weight(1f),
                                            maxLines =
                                                if (expanded) {
                                                    3
                                                } else {
                                                    1
                                                },
                                            overflow =
                                                TextOverflow
                                                    .Ellipsis
                                        )
                                        Icon(
                                            if (expanded) {
                                                Icons.Filled
                                                    .ExpandLess
                                            } else {
                                                Icons.Filled
                                                    .ExpandMore
                                            },
                                            contentDescription =
                                                if (expanded) {
                                                    "Fechar " +
                                                        "detalhe " +
                                                        "do passo"
                                                } else {
                                                    "Abrir " +
                                                        "detalhe " +
                                                        "do passo"
                                                },
                                            modifier = Modifier
                                                .size(20.dp)
                                        )
                                    }
                                    if (step.origin
                                            .isNotBlank()
                                    ) {
                                        Text(
                                            step.origin,
                                            style =
                                                MaterialTheme
                                                    .typography
                                                    .bodySmall,
                                            color =
                                                MaterialTheme
                                                    .colorScheme
                                                    .onSurfaceVariant,
                                            modifier =
                                                Modifier
                                                    .padding(
                                                        start =
                                                            30.dp
                                                    ),
                                            maxLines =
                                                if (expanded) {
                                                    4
                                                } else {
                                                    2
                                                },
                                            overflow =
                                                TextOverflow
                                                    .Ellipsis
                                        )
                                    }
                                    if (expanded &&
                                        step.detail
                                            .isNotBlank()
                                    ) {
                                        Spacer(
                                            Modifier
                                                .height(4.dp)
                                        )
                                        SelectionContainer {
                                            Text(
                                                step.detail,
                                                style =
                                                    MaterialTheme
                                                        .typography
                                                        .bodySmall,
                                                modifier =
                                                    Modifier
                                                        .padding(
                                                            start =
                                                                30.dp
                                                        )
                                            )
                                        }
                                    }
                                }
                            }
                    }
                }
            }

            @Composable
            fun PreviewBox(
                bitmap: android.graphics.Bitmap?,
                description: String,
                placeholder: String,
                cursorFx: Float,
                cursorFy: Float,
                bigArrow: Boolean,
                onFullscreen: () -> Unit,
                onDragImage: (Float, Float) -> Unit,
                onTapImage: (Float, Float) -> Unit =
                    { _, _ -> },
                modifier: Modifier = Modifier
            ) {
                Box(
                    modifier = modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outline,
                            RoundedCornerShape(12.dp)
                        )
                        // Gesto único (v3.16), igual ao
                        // touchpad: arrastar move o cursor,
                        // toque curto clica ali.
                        .pointerInput(description) {
                            awaitPointerEventScope {
                                while (true) {
                                    val down = awaitFirstDown()
                                    down.consume()
                                    val start = down.position
                                    var last = down.position
                                    var total = 0f
                                    var up = false
                                    while (!up) {
                                        val event =
                                            awaitPointerEvent()
                                        val change =
                                            event.changes
                                                .firstOrNull()
                                                ?: break
                                        if (!change.pressed) {
                                            up = true
                                        } else {
                                            val w = size.width
                                                .coerceAtLeast(1)
                                            val h = size.height
                                                .coerceAtLeast(1)
                                            val dx =
                                                change.position.x -
                                                    last.x
                                            val dy =
                                                change.position.y -
                                                    last.y
                                            total += kotlin.math
                                                .hypot(dx, dy)
                                            if (total > 14f) {
                                                onDragImage(
                                                    dx / w, dy / h
                                                )
                                            }
                                            last = change.position
                                            change.consume()
                                        }
                                    }
                                    if (total <= 14f) {
                                        val w = size.width
                                            .coerceAtLeast(1)
                                        val h = size.height
                                            .coerceAtLeast(1)
                                        onTapImage(
                                            start.x / w,
                                            start.y / h
                                        )
                                    }
                                }
                            }
                        }
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = description,
                            modifier = Modifier.fillMaxSize(),
                            // Sem espremer (v3.16): a
                            // imagem mantém a proporção.
                            contentScale =
                                androidx.compose.ui.layout
                                    .ContentScale.Fit
                        )
                    } else {
                        Text(
                            placeholder,
                            style = MaterialTheme.typography
                                .bodyMedium,
                            color = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.align(
                                Alignment.Center
                            ).padding(horizontal = 16.dp)
                        )
                    }
                    // Cursor por cima (v3.14): mãozinha
                    // menor no celular, setinha menor no
                    // notebook, cor e detalhe do tema.
                    BoxWithConstraints(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        val cursorSize = if (bigArrow) {
                            26.dp
                        } else {
                            24.dp
                        }
                        val style = LocalChatThemeStyle
                            .current
                        val cursorColor = style.cursorColor
                        // Ponta do cursor no ponto exato.
                        val cx = (maxWidth * cursorFx) -
                            cursorSize * 0.30f
                        val cy = (maxHeight * cursorFy) -
                            cursorSize * 0.08f
                        Canvas(
                            modifier = Modifier
                                .offset(x = cx, y = cy)
                                .size(cursorSize)
                        ) {
                            val w = size.width
                            val h = size.height
                            if (bigArrow) {
                                val path =
                                    androidx.compose.ui
                                        .graphics.Path()
                                        .apply {
                                            moveTo(
                                                w * 0.18f,
                                                h * 0.04f
                                            )
                                            lineTo(
                                                w * 0.18f,
                                                h * 0.92f
                                            )
                                            lineTo(
                                                w * 0.42f,
                                                h * 0.70f
                                            )
                                            lineTo(
                                                w * 0.58f,
                                                h * 0.96f
                                            )
                                            lineTo(
                                                w * 0.72f,
                                                h * 0.88f
                                            )
                                            lineTo(
                                                w * 0.56f,
                                                h * 0.64f
                                            )
                                            lineTo(
                                                w * 0.90f,
                                                h * 0.64f
                                            )
                                            close()
                                        }
                                drawPath(path, cursorColor)
                                drawPath(
                                    path, Color.Black,
                                    style = androidx.compose
                                        .ui.graphics
                                        .drawscope.Stroke(
                                            width = 2.4f
                                        )
                                )
                            } else {
                                // Mãozinha apontando.
                                val finger =
                                    androidx.compose.ui
                                        .geometry.Rect(
                                            w * 0.40f,
                                            h * 0.04f,
                                            w * 0.58f,
                                            h * 0.52f
                                        )
                                val palm =
                                    androidx.compose.ui
                                        .geometry.Rect(
                                            w * 0.24f,
                                            h * 0.40f,
                                            w * 0.80f,
                                            h * 0.92f
                                        )
                                // Sombra (v3.16): mãozinha
                                // desenhada, não chapada.
                                drawRoundRect(
                                    Color.Black.copy(
                                        alpha = 0.35f
                                    ),
                                    topLeft = androidx.compose
                                        .ui.geometry.Offset(
                                            finger.left + w * 0.05f,
                                            finger.top + h * 0.05f
                                        ),
                                    size = finger.size,
                                    cornerRadius =
                                        androidx.compose.ui
                                            .geometry
                                            .CornerRadius(
                                                w * 0.09f
                                            )
                                )
                                drawRoundRect(
                                    Color.Black.copy(
                                        alpha = 0.35f
                                    ),
                                    topLeft = androidx.compose
                                        .ui.geometry.Offset(
                                            palm.left + w * 0.05f,
                                            palm.top + h * 0.05f
                                        ),
                                    size = palm.size,
                                    cornerRadius =
                                        androidx.compose.ui
                                            .geometry
                                            .CornerRadius(
                                                w * 0.16f
                                            )
                                )
                                drawRoundRect(
                                    cursorColor,
                                    topLeft = finger.topLeft,
                                    size = finger.size,
                                    cornerRadius =
                                        androidx.compose.ui
                                            .geometry
                                            .CornerRadius(
                                                w * 0.09f
                                            )
                                )
                                drawRoundRect(
                                    cursorColor,
                                    topLeft = palm.topLeft,
                                    size = palm.size,
                                    cornerRadius =
                                        androidx.compose.ui
                                            .geometry
                                            .CornerRadius(
                                                w * 0.16f
                                            )
                                )
                                drawRoundRect(
                                    Color.Black,
                                    topLeft = finger.topLeft,
                                    size = finger.size,
                                    cornerRadius =
                                        androidx.compose.ui
                                            .geometry
                                            .CornerRadius(
                                                w * 0.09f
                                            ),
                                    style = androidx.compose
                                        .ui.graphics
                                        .drawscope.Stroke(
                                            width = 1.8f
                                        )
                                )
                                drawRoundRect(
                                    Color.Black,
                                    topLeft = palm.topLeft,
                                    size = palm.size,
                                    cornerRadius =
                                        androidx.compose.ui
                                            .geometry
                                            .CornerRadius(
                                                w * 0.16f
                                            ),
                                    style = androidx.compose
                                        .ui.graphics
                                        .drawscope.Stroke(
                                            width = 1.8f
                                        )
                                )
                            }
                            // Detalhe da forma do tema.
                            when (style.cursorStyle) {
                                "folha" -> drawOval(
                                    Color.White,
                                    topLeft =
                                        androidx.compose.ui
                                            .geometry.Offset(
                                                w * 0.38f,
                                                h * 0.70f
                                            ),
                                    size = androidx.compose
                                        .ui.geometry.Size(
                                            w * 0.20f,
                                            h * 0.16f
                                        )
                                )
                                "quadrado" -> drawRect(
                                    Color.White,
                                    topLeft =
                                        androidx.compose.ui
                                            .geometry.Offset(
                                                w * 0.42f,
                                                h * 0.72f
                                            ),
                                    size = androidx.compose
                                        .ui.geometry.Size(
                                            w * 0.16f,
                                            h * 0.16f
                                        )
                                )
                                "estrela", "sol", "chama" ->
                                    drawCircle(
                                        Color.White,
                                        radius = w * 0.12f,
                                        center =
                                            androidx.compose.ui
                                                .geometry.Offset(
                                                    w * 0.50f,
                                                    h * 0.80f
                                                )
                                    )
                                "anel" -> drawCircle(
                                    Color.White,
                                    radius = w * 0.09f,
                                    center =
                                        androidx.compose.ui
                                            .geometry.Offset(
                                                w * 0.50f,
                                                h * 0.80f
                                            ),
                                    style = androidx.compose
                                        .ui.graphics
                                        .drawscope.Stroke(
                                            width = 2.2f
                                        )
                                )
                                "hq" -> drawCircle(
                                    Color.White,
                                    radius = w * 0.10f,
                                    center =
                                        androidx.compose.ui
                                            .geometry.Offset(
                                                w * 0.50f,
                                                h * 0.80f
                                            )
                                )
                                else -> drawCircle(
                                    Color.White,
                                    radius = w * 0.07f,
                                    center =
                                        androidx.compose.ui
                                            .geometry.Offset(
                                                w * 0.50f,
                                                h * 0.80f
                                            )
                                )
                            }
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                        contentColor = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(40.dp)
                            .clickable { onFullscreen() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.Fullscreen,
                                contentDescription =
                                    "Tela cheia: $description",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Lado certo (v3.14): Obsidian/celular/internet
            // pelo aparelho na parte Celular; só notebook na
            // parte Notebook.
            val phoneSteps = actionSteps.filter {
                it.side == ActionSteps.Side.CELULAR
            }
            val notebookSteps = actionSteps.filter {
                it.side == ActionSteps.Side.NOTEBOOK
            }

            if (activityFullscreen != null) {
                val isNotebook =
                    activityFullscreen == "notebook"
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.Black
                ) {
                    Box(Modifier.fillMaxSize()) {
                        PreviewBox(
                            bitmap = if (isNotebook) {
                                notebookBitmap
                            } else {
                                phoneBitmap
                            },
                            description = if (isNotebook) {
                                "Tela do notebook"
                            } else {
                                "Tela do celular"
                            },
                            placeholder = if (isNotebook) {
                                "Buscando a tela do notebook..."
                            } else {
                                "A tela do celular aparece " +
                                    "aqui quando ela estiver " +
                                    "mexendo em outro aplicativo."
                            },
                            cursorFx = if (isNotebook) noteFx
                                else phoneFx,
                            cursorFy = if (isNotebook) noteFy
                                else phoneFy,
                            bigArrow = isNotebook,
                            onFullscreen = {
                                activityFullscreen = null
                            },
                            onDragImage = { dx, dy ->
                                if (isNotebook) {
                                    moveNotebookCursor(
                                        noteFx + dx, noteFy + dy
                                    )
                                } else {
                                    movePhoneCursor(
                                        phoneFx + dx,
                                        phoneFy + dy
                                    )
                                }
                            },
                            onTapImage = { fx, fy ->
                                if (isNotebook) {
                                    clickNotebookAt(fx, fy)
                                } else {
                                    tapPhoneAt(fx, fy)
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color.Black
                                .copy(alpha = 0.65f),
                            contentColor = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .size(44.dp)
                                .clickable {
                                    activityFullscreen = null
                                }
                        ) {
                            Box(
                                contentAlignment =
                                    Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription =
                                        "Sair da tela cheia",
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(
                                horizontal = 14.dp,
                                vertical = 6.dp
                            )
                    ) {
                        Row(
                            verticalAlignment =
                                Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            controllingPhone ->
                                                Color(0xFFFB923C)
                                            callListening ->
                                                Color(0xFF4ADE80)
                                            else -> MaterialTheme
                                                .colorScheme.outline
                                        }
                                    )
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "O que ela está fazendo",
                                style = MaterialTheme.typography
                                    .titleLarge.copy(
                                        fontWeight =
                                            FontWeight.Bold
                                    ),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = {
                                    activityScreenVisible = false
                                },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription =
                                        "Fechar tela do que ela " +
                                            "está fazendo"
                                )
                            }
                        }
                        @Suppress("UNUSED_EXPRESSION") tick
                        Text(
                            listOf(
                                understandingLine,
                                if (controllingPhone) {
                                    controlAction.ifBlank {
                                        "Controlando o celular..."
                                    }
                                } else "",
                                callStatus,
                                if (callListening) {
                                    "Ouvindo..."
                                } else ""
                            ).firstOrNull { it.isNotBlank() }
                                ?: "Chamada em andamento",
                            style = MaterialTheme.typography
                                .bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val modeLine = if (
                            callMode != CallModes.Mode.NENHUM
                        ) {
                            "${callMode.label} — fale " +
                                "\"continuar\" para desativar"
                        } else ""
                        val cursorLine =
                            ScreenMarkers.cursorInfo(context)
                        listOf(modeLine, cursorLine)
                            .filter { it.isNotBlank() }
                            .forEach { line ->
                                Text(
                                    line,
                                    style = MaterialTheme
                                        .typography.bodyMedium,
                                    color = MaterialTheme
                                        .colorScheme
                                        .onSurfaceVariant,
                                    maxLines = 1,
                                    overflow =
                                        TextOverflow.Ellipsis
                                )
                            }
                        if (callTranscript.isNotBlank()) {
                            Text(
                                callTranscript,
                                style = MaterialTheme.typography
                                    .bodyMedium,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        liveError?.let { err ->
                            Text(
                                err,
                                style = MaterialTheme.typography
                                    .bodyMedium,
                                color = MaterialTheme
                                    .colorScheme.error,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (pendingChoiceLabel.isNotBlank() ||
                            pendingCommonControl != null ||
                            pendingTrevorEmail != null ||
                            pendingNotebookText != null ||
                            pendingSearchAction != null
                        ) {
                            Spacer(Modifier.height(6.dp))
                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp),
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {
                                Text(
                                    pendingChoiceLabel
                                        .ifBlank { "Você confirma?" },
                                    style = MaterialTheme
                                        .typography.bodyMedium,
                                    maxLines = 2,
                                    overflow =
                                        TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        answerChoice(true)
                                    }
                                ) { Text("Sim") }
                                OutlinedButton(
                                    onClick = {
                                        answerChoice(false)
                                    }
                                ) { Text("Não") }
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(
                                    rememberScrollState()
                                )
                        ) {
                            // ---- Celular (cima) ----
                            Spacer(Modifier.height(10.dp))
                            Row(
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Smartphone,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Celular" + run {
                                        // Honestidade (v3.15):
                                        // quadro que não é de
                                        // agora diz a idade.
                                        val age = ScreenVision
                                            .lastFrameAgeSeconds()
                                        when {
                                            phoneBitmap == null -> ""
                                            age < 0L -> ""
                                            age <= 4L -> " (agora)"
                                            age < 60L ->
                                                " (há ${age}s)"
                                            else ->
                                                " (última captura)"
                                        }
                                    },
                                    style = MaterialTheme
                                        .typography.titleMedium
                                        .copy(
                                            fontWeight =
                                                FontWeight.Bold
                                        )
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            // Prévia do Celular (v3.16): ele
                            // disse que ficava espremida e não
                            // dava para ver. Agora retrato,
                            // alta e centralizada, proporção
                            // de celular de verdade.
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .height(360.dp),
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {
                                Spacer(Modifier.weight(1f))
                                PreviewBox(
                                    bitmap = phoneBitmap,
                                    description =
                                        "Tela do celular",
                                    placeholder =
                                        "A tela do celular " +
                                            "aparece aqui quando " +
                                            "ela estiver mexendo " +
                                            "em outro aplicativo.",
                                    cursorFx = phoneFx,
                                    cursorFy = phoneFy,
                                    bigArrow = false,
                                    onFullscreen = {
                                        activityFullscreen =
                                            "celular"
                                    },
                                    onDragImage = { dx, dy ->
                                        movePhoneCursor(
                                            phoneFx + dx,
                                            phoneFy + dy
                                        )
                                    },
                                    onTapImage = { fx, fy ->
                                        tapPhoneAt(fx, fy)
                                    },
                                    modifier = Modifier
                                        .width(198.dp)
                                        .fillMaxHeight()
                                )
                                Spacer(Modifier.weight(1f))
                                Touchpad(
                                    label = "Touchpad do celular",
                                    onDrag = { dx, dy ->
                                        movePhoneCursor(
                                            phoneFx + dx,
                                            phoneFy + dy
                                        )
                                    },
                                    onTap = { tapPhoneCursor() }
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            StepsBox(
                                phoneSteps,
                                "Nada no celular ainda " +
                                    "nesta chamada."
                            )
                            Spacer(Modifier.height(14.dp))
                            HorizontalDivider(
                                color = MaterialTheme
                                    .colorScheme.outline
                                    .copy(alpha = 0.5f)
                            )
                            // ---- Notebook (baixo) ----
                            Spacer(Modifier.height(12.dp))
                            Row(
                                verticalAlignment =
                                    Alignment.CenterVertically
                                ) {
                                Icon(
                                    Icons.Filled.Laptop,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Notebook" +
                                        if (notebookStale) {
                                            " (última captura)"
                                        } else "",
                                    style = MaterialTheme
                                        .typography.titleMedium
                                        .copy(
                                            fontWeight =
                                                FontWeight.Bold
                                        )
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            if (notebookPaired) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(196.dp),
                                    horizontalArrangement =
                                        Arrangement.spacedBy(8.dp)
                                ) {
                                    PreviewBox(
                                        bitmap = notebookBitmap,
                                        description =
                                            "Tela do notebook",
                                        placeholder =
                                            "Buscando a tela do " +
                                                "notebook...",
                                        cursorFx = noteFx,
                                        cursorFy = noteFy,
                                        bigArrow = true,
                                        onFullscreen = {
                                            activityFullscreen =
                                                "notebook"
                                        },
                                        onDragImage = { dx, dy ->
                                            moveNotebookCursor(
                                                noteFx + dx,
                                                noteFy + dy
                                            )
                                        },
                                        onTapImage = { fx, fy ->
                                            clickNotebookAt(
                                                fx, fy
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                    Touchpad(
                                        label =
                                            "Touchpad do notebook",
                                        onDrag = { dx, dy ->
                                            moveNotebookCursor(
                                                noteFx + dx,
                                                noteFy + dy
                                            )
                                        },
                                        onTap = {
                                            clickNotebookAt(
                                                noteFx, noteFy
                                            )
                                        }
                                    )
                                }
                            } else {
                                Text(
                                    "Notebook não conectado. " +
                                        "Conecte em " +
                                        "Configurações, em " +
                                        "Dispositivos, Notebook.",
                                    style = MaterialTheme
                                        .typography.bodyMedium,
                                    color = MaterialTheme
                                        .colorScheme
                                        .onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            StepsBox(
                                notebookSteps,
                                "Nada no notebook ainda " +
                                    "nesta chamada."
                            )
                            Spacer(Modifier.height(14.dp))
                            HorizontalDivider(
                                color = MaterialTheme
                                    .colorScheme.outline
                                    .copy(alpha = 0.5f)
                            )
                            // ---- TV (estado, sem imagem) ----
                            Spacer(Modifier.height(12.dp))
                            Row(
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Movie,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "TV",
                                    style = MaterialTheme
                                        .typography.titleMedium
                                        .copy(
                                            fontWeight =
                                                FontWeight.Bold
                                        )
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                tvStateText,
                                style = MaterialTheme
                                    .typography.bodyMedium
                            )
                            Text(
                                "A TV não entrega imagem; " +
                                    "aqui é o estado dela.",
                                style = MaterialTheme
                                    .typography.bodyMedium,
                                color = MaterialTheme
                                    .colorScheme
                                    .onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                        }
                        Box(
                            modifier = Modifier.fillMaxWidth()
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFE03131),
                                contentColor = Color.White,
                                modifier = Modifier.size(56.dp)
                                    .clickable { endCall() }
                            ) {
                                Box(
                                    contentAlignment =
                                        Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.CallEnd,
                                        contentDescription =
                                            "Encerrar chamada",
                                        modifier = Modifier
                                            .size(30.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }


        // Cérebro aberto pelo seletor do composer
        if (brainSheetOpen) {
            ModalBottomSheet(
                onDismissRequest = { brainSheetOpen = false },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 640.dp)
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Psychology, contentDescription = null,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Cérebro",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { brainSheetOpen = false }) {
                            Icon(Icons.Filled.Close, contentDescription = "Fechar Cérebro")
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    brainSection()
                    Spacer(Modifier.height(20.dp))
                }
            }
        }

        // Apagar mensagem: confirmação antes (ele já apagou sem querer)
        deletingMsg?.let { msg ->
            AlertDialog(
                onDismissRequest = { deletingMsg = null },
                title = { Text("Apagar mensagem?") },
                text = {
                    Text(
                        (if (!msg.audioFileName.isNullOrBlank()) {
                            val secs = (msg.audioDurationMs / 1000).coerceAtLeast(1)
                            "Mensagem de voz (" + (secs / 60) + ":" +
                                String.format(java.util.Locale.US, "%02d", secs % 60) + ")"
                        } else {
                            "\"" + msg.text.take(160) +
                                (if (msg.text.length > 160) "..." else "") + "\""
                        }) + "\n\n" +
                            "A mensagem sai da conversa" +
                            (if (saveFolderEnabled) " e da nota na pasta." else ".")
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            deletingMsg = null
                            deleteMessage(msg)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = Color.White
                        )
                    ) { Text("Apagar") }
                },
                dismissButton = {
                    TextButton(onClick = { deletingMsg = null }) { Text("Cancelar") }
                }
            )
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
                                                it.isReady(store.getKey(it.id), store.getExtra(it.id))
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
                                val hasKey = candidate.isReady(
                                    store.getKey(candidate.id), store.getExtra(candidate.id)
                                )
                                Text(
                                    candidate.name +
                                        if (hasKey) "" else " (sem chave)",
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

        if (callActive && CallState.inPip) {
            CallOverlay(
                inPip = CallState.inPip,
                providerName = if (callUsesLive) "Gemini ao vivo" else provider.name,
                status = callStatus,
                transcript = callTranscript,
                listening = callListening,
                liveModel = if (callUsesLive) liveModel else null,
                onLiveModelChange = { model ->
                    liveModel = model
                    scope.launch { store.setLiveModel(model) }
                    // Reinicia a chamada já com o modelo escolhido.
                    liveCall?.stop(); liveCall = null
                    liveError = null
                    callActive = false
                    startCall()
                },
                callLinks = callLinkItems,
                controlling = controllingPhone,
                controlAction = controlAction,
                understanding = understandingLine,
                modeLabel = if (
                    callMode != CallModes.Mode.NENHUM
                ) {
                    "${callMode.label} — fale \"continuar\" " +
                        "para desativar"
                } else {
                    ""
                },
                liveError = liveError,
                onRetryLive = {
                    liveCall?.stop(); liveCall = null
                    liveError = null
                    callActive = false
                    startCall()
                },
                onUseCommonCall = {
                    liveCall?.stop(); liveCall = null
                    liveError = null
                    callUsesLive = false
                    callLiveFellBack = true
                    callStatus = "Ouvindo... pode falar"
                    startListeningInCall(force = true)
                },
                onBack = { callScreenVisible = false },
                onEnd = { endCall() }
            )
        }
    }
}

/**
 * Bolinha da chamada dentro do app (v3.7): só o ícone do
 * aplicativo sobre a conversa, sem barra. Arrastável para
 * cima, para baixo e para os lados; fica onde soltar, sempre
 * inteira dentro da área (nunca cortada na borda), posição
 * lembrada na mesma preferência da bolinha flutuante.
 * Toque abre a tela do que ela está fazendo (v3.9).
 */
@Composable
private fun InAppCallBubble(
    listening: Boolean,
    speaking: Boolean,
    controlling: Boolean,
    silenced: Boolean,
    onTap: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val sizePx = with(density) { 52.dp.roundToPx() }
    val marginPx = with(density) { 16.dp.roundToPx() }
    var containerW by remember { mutableStateOf(0) }
    var containerH by remember { mutableStateOf(0) }
    var offsetX by remember { mutableStateOf(-1f) }
    var offsetY by remember { mutableStateOf(-1f) }
    fun clampX(v: Float): Float =
        if (containerW <= 0) v
        else v.coerceIn(
            marginPx.toFloat(),
            (containerW - sizePx - marginPx).coerceAtLeast(marginPx).toFloat()
        )
    fun clampY(v: Float): Float =
        if (containerH <= 0) v
        else v.coerceIn(
            marginPx.toFloat(),
            (containerH - sizePx - marginPx).coerceAtLeast(marginPx).toFloat()
        )
    val iconBitmap = remember {
        CallBubbleService.loadIconBitmap(context)
    }
    val ringColor = when {
        silenced -> Color(0xFFC084FC)
        controlling -> Color(0xFFFB923C)
        speaking -> Color(0xFF38BDF8)
        listening -> Color(0xFF4ADE80)
        else -> Color(0xFF9CA3AF)
    }
    Box(
        modifier = Modifier.fillMaxSize()
            .onSizeChanged { size ->
                // v3.10: nunca maior que a tela de verdade —
                // o contêiner podia passar da borda e a
                // bolinha ficava cortada à direita.
                val metrics = context.resources.displayMetrics
                containerW = minOf(size.width, metrics.widthPixels)
                containerH = minOf(size.height, metrics.heightPixels)
                if (offsetX < 0f) {
                    // Posição própria de dentro do app (v3.10):
                    // não mistura com a da bolinha flutuante.
                    val prefs = context.getSharedPreferences(
                        "bolinha", Context.MODE_PRIVATE
                    )
                    val savedX = prefs.getInt("x_inapp", -1)
                    val savedY = prefs.getInt("y_inapp", -1)
                    offsetX = if (savedX >= 0) savedX.toFloat()
                    else (containerW - sizePx - marginPx).toFloat()
                    offsetY = if (savedY >= 0) {
                        savedY.toFloat()
                    } else with(density) { 140.dp.toPx() }
                }
                // Girar/redimensionar: nunca cortada na borda.
                offsetX = clampX(offsetX)
                offsetY = clampY(offsetY)
            }
    ) {
        if (offsetX >= 0f) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            clampX(offsetX).toInt(),
                            clampY(offsetY).toInt()
                        )
                    }
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color.Black)
                    .border(3.dp, ringColor, CircleShape)
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragEnd = {
                                offsetX = clampX(offsetX)
                                offsetY = clampY(offsetY)
                                context.getSharedPreferences(
                                    "bolinha", Context.MODE_PRIVATE
                                ).edit()
                                    .putInt("x_inapp", offsetX.toInt())
                                    .putInt("y_inapp", offsetY.toInt())
                                    .apply()
                            }
                        ) { change, drag ->
                            change.consume()
                            offsetX = clampX(offsetX + drag.x)
                            offsetY = clampY(offsetY + drag.y)
                        }
                    }
                    .clickable { onTap() },
                contentAlignment = Alignment.Center
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap.asImageBitmap(),
                        contentDescription = "Bolinha da chamada. " +
                            "Toque para ver o que ela está " +
                            "fazendo, arraste " +
                            "para mover.",
                        modifier = Modifier.size(46.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Icon(
                        Icons.Filled.Phone,
                        contentDescription = "Bolinha da chamada",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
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
    onBranchMessage: ((ChatMessage) -> Unit)? = null,
    onDeleteMessage: ((ChatMessage) -> Unit)? = null,
    onSpeakMessage: ((ChatMessage) -> Unit)? = null,
    onReactionChange: ((ChatMessage, String) -> Unit)? = null,
    speakingMsgId: String? = null,
    bubbleStyle: String = "arredondado",
    showAvatars: Boolean = false,
    userAvatarUri: String = "",
    aiAvatarUri: String = "",
    messageSpacing: String = "normal"
) {
    val listState = rememberLazyListState()
    val extra = if (sending) 1 else 0
    LaunchedEffect(scrollKey, extra) {
        val total = messages.size + extra
        if (total > 0) listState.animateScrollToItem(total - 1)
    }
    LazyColumn(
        state = listState,
        // Sem margem lateral na lista (v2.5): o vídeo ocupa a largura
        // inteira da tela; balão e cartão têm o próprio respiro.
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(
            when (messageSpacing) {
                "juntinhas" -> 3.dp
                "separadas" -> 14.dp
                else -> 7.dp
            }
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)
    ) {
        items(messages, key = { it.id }) { msg ->
            MessageBubble(
                msg, onQuoteMessage = onQuoteMessage, onQuoteText = onQuoteText,
                onSaveToFolder = onSaveToFolder, onHighlightsChange = onHighlightsChange,
                fontScale = fontScale, onEditMessage = onEditMessage,
                onRegenerateMessage = onRegenerateMessage, onBranchMessage = onBranchMessage, onDeleteMessage = onDeleteMessage,
                onSpeakMessage = onSpeakMessage, onReactionChange = onReactionChange,
                speaking = speakingMsgId == msg.id,
                bubbleStyle = bubbleStyle, showAvatars = showAvatars,
                userAvatarUri = userAvatarUri, aiAvatarUri = aiAvatarUri
            )
        }
        if (sending) {
            item(key = "streaming") {
                if (streamingText.isEmpty()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                        Surface(
                            shape = RoundedCornerShape(22.dp, 22.dp, 22.dp, 7.dp),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(
                                Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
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
                        onQuoteText = null,
                        bubbleStyle = bubbleStyle, showAvatars = showAvatars,
                        userAvatarUri = userAvatarUri, aiAvatarUri = aiAvatarUri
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
    /** Retângulo da seleção na janela, para a barra aparecer perto da palavra. */
    var selectionRect by mutableStateOf<Rect?>(null)
        private set
    /**
     * Trecho capturado ao tocar em "Marcar". BUG corrigido (v1.9): antes o
     * trecho era lido só ao tocar na cor — aí a seleção já tinha caído, o
     * copiar nativo copiava e nada era marcado. Agora captura antes da paleta.
     */
    var capturedText by mutableStateOf("")
        private set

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
        selectionRect = rect
        capturedText = ""
        paletteVisible = false
        visible = true
    }

    override fun hide() {
        visible = false
        paletteVisible = false
    }

    fun showPalette() {
        // Captura o trecho AGORA, enquanto a seleção ainda existe.
        // (O copiar nativo limpa a seleção e esconde a barra; por isso
        // mostramos de novo, já com a paleta.)
        capturedText = selectedText()
        visible = true
        paletteVisible = true
    }

    /** Trecho para marcar/desmarcar: o capturado, com leitura nova de reserva. */
    fun textForHighlight(): String =
        capturedText.ifBlank { selectedText() }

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
    onBranchMessage: ((ChatMessage) -> Unit)? = null,
    onDeleteMessage: ((ChatMessage) -> Unit)? = null,
    onSpeakMessage: ((ChatMessage) -> Unit)? = null,
    onReactionChange: ((ChatMessage, String) -> Unit)? = null,
    speaking: Boolean = false,
    bubbleStyle: String = "arredondado",
    showAvatars: Boolean = false,
    userAvatarUri: String = "",
    aiAvatarUri: String = ""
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

    var containerPos by remember(msg.id) { mutableStateOf(IntOffset.Zero) }
    Column(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                containerPos = IntOffset(pos.x.toInt(), pos.y.toInt())
            }
    ) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        // Ícone de responder que aparece atrás do balão durante o arrasto.
        if (canQuote && kotlin.math.abs(offsetX.value) > 4f) {
            Icon(
                Icons.AutoMirrored.Filled.Reply,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .align(
                        if (offsetX.value > 0f)
                            Alignment.CenterStart
                        else Alignment.CenterEnd
                    )
                    .padding(
                        start = if (offsetX.value > 0f) 6.dp
                        else 0.dp,
                        end = if (offsetX.value > 0f) 0.dp
                        else 6.dp
                    )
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
                                val shouldQuote =
                                    kotlin.math.abs(offsetX.value) >=
                                        thresholdPx
                                scope.launch { offsetX.animateTo(0f) }
                                if (shouldQuote) onQuoteMessage?.invoke(msg)
                            },
                            onDragCancel = {
                                scope.launch { offsetX.animateTo(0f) }
                            }
                        ) { change, dragAmount ->
                            val newValue = (offsetX.value + dragAmount)
                                .coerceIn(-maxDragPx, maxDragPx)
                            if (newValue != offsetX.value) {
                                change.consume()
                                scope.launch { offsetX.snapTo(newValue) }
                            }
                        }
                    } else Modifier
                ),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom
        ) {
            if (showAvatars && !isUser && !isError) {
                MessageAvatar(aiAvatarUri, isUser = false)
                Spacer(Modifier.width(8.dp))
            }
            Surface(
                modifier = Modifier.widthIn(max = 560.dp),
                shape = when (bubbleStyle) {
                    "quadrado" -> RoundedCornerShape(6.dp)
                    "sem" -> RoundedCornerShape(0.dp)
                    else -> {
                        // Formato do balão do tema (v3.13):
                        // HQ, folha, gota, pílula, chanfro,
                        // pergaminho, quadrado ou padrão.
                        val style = LocalChatThemeStyle.current
                        val corner = style.bubbleCornerDp.dp
                        val tail = (corner / 3).coerceAtLeast(2.dp)
                        when (style.bubbleShape) {
                            "quadrado" -> RoundedCornerShape(4.dp)
                            "hq" -> RoundedCornerShape(18.dp)
                            "folha" -> if (isUser) {
                                RoundedCornerShape(24.dp, 4.dp, 24.dp, 4.dp)
                            } else {
                                RoundedCornerShape(4.dp, 24.dp, 4.dp, 24.dp)
                            }
                            "gota" -> if (isUser) {
                                RoundedCornerShape(26.dp, 26.dp, 4.dp, 26.dp)
                            } else {
                                RoundedCornerShape(26.dp, 26.dp, 26.dp, 4.dp)
                            }
                            "pilula" -> RoundedCornerShape(999.dp)
                            "chanfro" -> RoundedCornerShape(
                                4.dp, 18.dp, 4.dp, 18.dp
                            )
                            "pergaminho" -> RoundedCornerShape(
                                6.dp, 16.dp, 6.dp, 16.dp
                            )
                            else -> if (isUser) {
                                RoundedCornerShape(corner, corner, tail, corner)
                            } else {
                                RoundedCornerShape(corner, corner, corner, tail)
                            }
                        }
                    }
                },
                color = when {
                    isError -> Color.Transparent
                    bubbleStyle == "sem" -> Color.Transparent
                    isUser -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surface
                },
                contentColor = when {
                    isError -> MaterialTheme.colorScheme.error
                    bubbleStyle == "sem" -> MaterialTheme.colorScheme.onBackground
                    isUser -> MaterialTheme.colorScheme.onPrimary
                    else -> MaterialTheme.colorScheme.onSurface
                },
                border = when {
                    isError -> androidx.compose.foundation.BorderStroke(
                        1.dp, MaterialTheme.colorScheme.error
                    )
                    bubbleStyle == "arredondado" &&
                        LocalChatThemeStyle.current.bubbleShape == "hq" ->
                        androidx.compose.foundation.BorderStroke(
                            2.dp, Color.Black
                        )
                    else -> null
                }
            ) {
                // Balão do tamanho do texto (v2.0) e compacto (v2.3):
                // nenhum filho força largura total, então mensagem curta
                // = balão pequeno dos dois lados. Os três pontinhos ficam
                // SOBREPOSTOS no canto superior direito, dentro do bloco,
                // sem ocupar uma linha de altura própria (era o que
                // deixava o balão do "oi" alto na captura do usuário); o
                // respiro à direita do conteúdo evita texto embaixo deles.
                Box {
                Column(
                    Modifier.padding(
                        start = 13.dp,
                        end = if (onQuoteMessage != null && !isError) 30.dp else 13.dp,
                        top = 8.dp, bottom = 8.dp
                    )
                ) {
                    // Bloco da citação dentro do balão
                    if (!msg.quotedText.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.Start)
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
                        Spacer(Modifier.height(6.dp))
                    }
                    msg.attachments.forEach { att ->
                        if (att.isImage) {
                            val bitmap = remember(att.dataUrl) { decodeDataUrl(att.dataUrl!!) }
                            if (bitmap != null) {
                                Image(
                                    bitmap = bitmap.asImageBitmap(),
                                    contentDescription = att.name,
                                    modifier = Modifier
                                        .align(Alignment.Start)
                                        .widthIn(max = 280.dp)
                                        .heightIn(max = 260.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                    contentScale = ContentScale.FillWidth
                                )
                                Spacer(Modifier.height(6.dp))
                            } else {
                                AttachmentLabel(att)
                            }
                        } else {
                            AttachmentLabel(att)
                        }
                    }
                    if (!msg.audioFileName.isNullOrBlank()) {
                        VoiceMessagePlayer(
                            fileName = msg.audioFileName,
                            durationMs = msg.audioDurationMs,
                            modifier = Modifier.align(Alignment.Start)
                        )
                    }
                    if (msg.text.isNotEmpty()) {
                        val codeBg = MaterialTheme.colorScheme.surfaceVariant
                        // Texto selecionável: segurar e selecionar abre o menu
                        // Copiar / Citar trecho / Selecionar tudo.
                        CompositionLocalProvider(LocalTextToolbar provides toolbar) {
                            SelectionContainer(
                                modifier = Modifier.align(Alignment.Start)
                            ) {
                                Text(
                                    text = remember(msg.text, msg.highlights, codeBg) {
                                        applyHighlights(
                                            markdownToAnnotated(msg.text, codeBg),
                                            msg.highlights
                                        )
                                    },
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = (16f * fontScale).sp,
                                        lineHeight = (20f * fontScale).sp
                                    )
                                )
                            }
                        }
                    }
                    if (!msg.via.isNullOrBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            msg.via,
                            modifier = Modifier.align(Alignment.Start),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = LocalContentColor.current.copy(alpha = 0.65f)
                        )
                    }
                    // Ações na conversa (v3.6): recolhidas,
                    // abre para ver o que ela fez.
                    if (msg.actions.isNotEmpty()) {
                        var actionsOpen by remember(msg.id) { mutableStateOf(false) }
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.align(Alignment.Start)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { actionsOpen = !actionsOpen }
                                .padding(vertical = 3.dp, horizontal = 2.dp)
                        ) {
                            Text(
                                if (msg.actions.size == 1) "Executou 1 ação"
                                else "Executou ${msg.actions.size} ações",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                color = LocalContentColor.current.copy(alpha = 0.75f)
                            )
                            Icon(
                                if (actionsOpen) Icons.Filled.KeyboardArrowUp
                                else Icons.Filled.KeyboardArrowDown,
                                contentDescription = if (actionsOpen) "Recolher ações" else "Ver ações",
                                modifier = Modifier.size(17.dp),
                                tint = LocalContentColor.current.copy(alpha = 0.75f)
                            )
                        }
                        if (actionsOpen) {
                            msg.actions.forEach { action ->
                                Text(
                                    "• $action",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                    color = LocalContentColor.current.copy(alpha = 0.85f),
                                    modifier = Modifier.align(Alignment.Start)
                                        .padding(start = 8.dp, top = 2.dp)
                                )
                            }
                        }
                    }
                    if (msg.reaction.isNotBlank()) {
                        Text(
                            msg.reaction,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                            modifier = Modifier.align(Alignment.Start).padding(top = 2.dp)
                        )
                    }
                }
                if (onQuoteMessage != null && !isError) {
                    var menuOpen by remember(msg.id) { mutableStateOf(false) }
                    Box(Modifier.align(Alignment.TopEnd)) {
                        Box {
                            IconButton(
                                onClick = { menuOpen = true },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Filled.MoreVert,
                                    contentDescription = "Opções da mensagem",
                                    modifier = Modifier.size(19.dp),
                                    tint = LocalContentColor.current.copy(alpha = 0.75f)
                                )
                            }
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false }
                            ) {
                                if (msg.text.isNotBlank()) DropdownMenuItem(
                                    text = { Text("Copiar mensagem") },
                                    onClick = {
                                        menuOpen = false
                                        clipboard.setText(
                                            androidx.compose.ui.text.AnnotatedString(msg.text)
                                        )
                                    }
                                )
                                if (onReactionChange != null) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (msg.reaction.isBlank()) "Reagir com coração"
                                                else "Tirar coração"
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                if (msg.reaction.isBlank())
                                                    Icons.Filled.FavoriteBorder
                                                else Icons.Filled.Favorite,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onReactionChange(
                                                msg,
                                                if (msg.reaction.isBlank()) "❤️" else ""
                                            )
                                        }
                                    )
                                }
                                if (canQuote) {
                                    DropdownMenuItem(
                                        text = { Text("Responder citando") },
                                        onClick = {
                                            menuOpen = false
                                            onQuoteMessage(msg)
                                        }
                                    )
                                }
                                if (isUser && onEditMessage != null && msg.text.isNotBlank()) {
                                    DropdownMenuItem(
                                        text = { Text("Editar e reenviar") },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Edit, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onEditMessage(msg)
                                        }
                                    )
                                }
                                if (!isUser && onRegenerateMessage != null) {
                                    DropdownMenuItem(
                                        text = { Text("Regenerar resposta") },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Refresh, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onRegenerateMessage(msg)
                                        }
                                    )
                                }
                                if (onBranchMessage != null) {
                                    DropdownMenuItem(
                                        text = {
                                            Text("Refazer daqui")
                                        },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled
                                                    .CompareArrows,
                                                contentDescription =
                                                    null
                                            )
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onBranchMessage(msg)
                                        }
                                    )
                                }
                                if (!isUser && onSpeakMessage != null && msg.text.isNotBlank()) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (speaking) "Parar de ouvir"
                                                else "Ouvir resposta"
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                if (speaking) Icons.Filled.Stop
                                                else Icons.Filled.VolumeUp,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onSpeakMessage(msg)
                                        }
                                    )
                                }
                                if (onSaveToFolder != null && msg.role == "assistant" &&
                                    msg.text.isNotBlank()
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Salvar na pasta") },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Save, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onSaveToFolder(msg)
                                        }
                                    )
                                }
                                if (onDeleteMessage != null) {
                                    DropdownMenuItem(
                                        text = { Text("Apagar mensagem") },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Delete, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            onDeleteMessage(msg)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
            if (showAvatars && isUser && !isError) {
                Spacer(Modifier.width(8.dp))
                MessageAvatar(userAvatarUri, isUser = true)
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
        Box(Modifier.padding(horizontal = 14.dp)) {
            LinkPreviewCard(link, Modifier.fillMaxWidth())
        }
    }

        // Menu flutuante da seleção PERTO da palavra selecionada (pedido do
        // usuário), ancorado no retângulo da seleção; não rouba o foco,
        // para não desfazer a seleção.
        if (toolbar.visible) {
            val rect = toolbar.selectionRect
            val popupOffset = if (rect != null && rect.width > 0f) {
                val approxHalfWidth = with(density) { 150.dp.roundToPx() }
                val above = with(density) { 58.dp.roundToPx() }
                IntOffset(
                    x = (rect.center.x.toInt() - containerPos.x - approxHalfWidth)
                        .coerceAtLeast(0),
                    y = rect.top.toInt() - containerPos.y - above
                )
            } else {
                IntOffset(0, with(density) { (-54).dp.roundToPx() })
            }
            Popup(
                alignment = Alignment.TopStart,
                offset = popupOffset,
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
                                                val trecho = toolbar.textForHighlight()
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
                                    val trecho = toolbar.textForHighlight()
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


/**
 * Player da mensagem de voz dentro da conversa (estilo WhatsApp/Telegram):
 * play/pausa, barrinhas de onda e duração. O arquivo fica em
 * filesDir/voice_messages, então sobrevive a fechar e abrir o app.
 * A transcrição é oculta e nunca aparece aqui.
 */
@Composable
private fun VoiceMessagePlayer(
    fileName: String,
    durationMs: Long,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val file = remember(fileName) {
        java.io.File(java.io.File(context.filesDir, "voice_messages"), fileName)
    }
    var playing by remember(fileName) { mutableStateOf(false) }
    var positionMs by remember(fileName) { mutableStateOf(0L) }
    val mediaPlayer = remember(fileName) { android.media.MediaPlayer() }
    DisposableEffect(fileName) {
        onDispose {
            try { mediaPlayer.release() } catch (_: Exception) {}
        }
    }
    LaunchedEffect(playing) {
        while (playing) {
            try {
                positionMs = mediaPlayer.currentPosition.toLong()
            } catch (_: Exception) {
            }
            kotlinx.coroutines.delay(200)
        }
    }
    fun formatTime(ms: Long): String {
        val secs = (ms / 1000).coerceAtLeast(0)
        return (secs / 60).toString() + ":" +
            String.format(java.util.Locale.US, "%02d", secs % 60)
    }
    val totalMs = durationMs.coerceAtLeast(1)
    val fraction = (positionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    val contentColor = LocalContentColor.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.width(238.dp).padding(end = 7.dp, bottom = 2.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(contentColor.copy(alpha = 0.18f))
                .clickable {
                    if (playing) {
                        try { mediaPlayer.pause() } catch (_: Exception) {}
                        playing = false
                    } else if (!file.exists()) {
                        Toast.makeText(
                            context,
                            "Este áudio não está mais neste aparelho.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        try {
                            mediaPlayer.reset()
                            mediaPlayer.setDataSource(file.absolutePath)
                            mediaPlayer.setOnCompletionListener {
                                playing = false
                                positionMs = 0
                            }
                            mediaPlayer.prepare()
                            if (positionMs > 0 && positionMs < totalMs - 300) {
                                mediaPlayer.seekTo(positionMs.toInt())
                            }
                            mediaPlayer.start()
                            playing = true
                        } catch (_: Exception) {
                            playing = false
                            Toast.makeText(
                                context,
                                "Não consegui tocar este áudio.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
        ) {
            Icon(
                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (playing) {
                    "Pausar mensagem de voz"
                } else {
                    "Ouvir mensagem de voz"
                },
                modifier = Modifier.size(26.dp),
                tint = contentColor
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            // Barrinhas de onda (desenho fixo) que acendem conforme toca.
            val bars = remember {
                listOf(
                    10, 16, 22, 14, 26, 18, 12, 24, 28, 16, 20, 12,
                    24, 18, 28, 14, 22, 16, 26, 12, 20, 24, 15, 10
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                modifier = Modifier.height(30.dp)
            ) {
                bars.forEachIndexed { index, height ->
                    val lit = (index + 1).toFloat() / bars.size <= fraction ||
                        (playing && index == 0)
                    Box(
                        Modifier
                            .width(3.dp)
                            .height(height.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                contentColor.copy(alpha = if (lit) 0.95f else 0.35f)
                            )
                    )
                }
            }
            Text(
                if (playing || positionMs > 0) {
                    formatTime(positionMs) + " / " + formatTime(totalMs)
                } else {
                    formatTime(totalMs)
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                color = contentColor.copy(alpha = 0.75f)
            )
        }
        Icon(
            Icons.Filled.Mic,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = contentColor.copy(alpha = 0.65f)
        )
    }
}

/** Avatar redondo ao lado da mensagem (foto escolhida ou ícone padrão). */
@Composable
private fun MessageAvatar(uriString: String, isUser: Boolean) {
    val context = LocalContext.current
    val bitmap = remember(uriString) {
        if (uriString.isBlank()) null else try {
            context.contentResolver.openInputStream(Uri.parse(uriString))?.use {
                android.graphics.BitmapFactory.decodeStream(it)
            }
        } catch (_: Exception) {
            null
        }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = if (isUser) "Seu avatar" else "Avatar da IA",
                modifier = Modifier.size(34.dp).clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                if (isUser) Icons.Filled.Person else Icons.Filled.SmartToy,
                contentDescription = if (isUser) "Seu avatar" else "Avatar da IA",
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Papel de parede atrás das mensagens: imagem escolhida ou cor. */
@Composable
private fun WallpaperBackground(colorHex: String, uriString: String) {
    val context = LocalContext.current
    val bitmap = remember(uriString) {
        if (uriString.isBlank()) null else try {
            context.contentResolver.openInputStream(Uri.parse(uriString))?.use {
                android.graphics.BitmapFactory.decodeStream(it)
            }
        } catch (_: Exception) {
            null
        }
    }
    val color = remember(colorHex) {
        try {
            if (colorHex.isBlank()) null
            else Color(android.graphics.Color.parseColor(colorHex))
        } catch (_: Exception) {
            null
        }
    }
    when {
        bitmap != null -> Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alpha = 0.55f
        )
        color != null -> Box(Modifier.fillMaxSize().background(color))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AttachSheet(
    webSearch: Boolean = false,
    onWebSearchChange: (Boolean) -> Unit = {},
    quickPrompts: List<QuickPrompt> = emptyList(),
    onPromptPick: (QuickPrompt) -> Unit = {},
    compareEnabled: Boolean = false,
    onCompareClick: () -> Unit = {},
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
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                "Anexar e mais",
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
            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            // Raio (prompts), comparar modelos e internet moram aqui dentro
            // do "+" (pedido do usuário), não mais embaixo do composer.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onWebSearchChange(!webSearch) }
                    .padding(horizontal = 2.dp, vertical = 12.dp)
            ) {
                Icon(
                    Icons.Filled.Language, contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = if (webSearch) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Busca na internet",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.SemiBold, fontSize = 16.sp
                        )
                    )
                    Text(
                        if (webSearch) "Ligada — vale para qualquer modelo"
                        else "Desligada",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = webSearch, onCheckedChange = onWebSearchChange)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onCompareClick() }
                    .padding(horizontal = 2.dp, vertical = 12.dp)
            ) {
                Icon(
                    Icons.Filled.CompareArrows, contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = if (compareEnabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Comparar modelos",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.SemiBold, fontSize = 16.sp
                        )
                    )
                    Text(
                        if (compareEnabled) "Ligado" else "Desligado",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    Icons.Filled.ChevronRight, contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            var promptsExpanded by remember { mutableStateOf(false) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { promptsExpanded = !promptsExpanded }
                    .padding(horizontal = 2.dp, vertical = 12.dp)
            ) {
                Icon(
                    Icons.Filled.Bolt, contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(13.dp))
                Text(
                    "Prompts prontos",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold, fontSize = 16.sp
                    ),
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (promptsExpanded) Icons.Filled.KeyboardArrowUp
                    else Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (promptsExpanded) {
                if (quickPrompts.isEmpty()) {
                    Text(
                        "Nenhum prompt ainda. Crie em Configurações → Prompts prontos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 39.dp, bottom = 12.dp)
                    )
                }
                quickPrompts.forEach { prompt ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPromptPick(prompt) }
                            .padding(start = 39.dp, end = 2.dp, top = 9.dp, bottom = 9.dp)
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                prompt.title.ifBlank { prompt.text.take(40) },
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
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
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            Spacer(Modifier.height(12.dp))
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
    hasAttachments: Boolean,
    sending: Boolean,
    voiceRecording: Boolean = false,
    voiceRecordingStartedAt: Long = 0L,
    dictationTranscribing: Boolean = false,
    onAttach: () -> Unit,
    onMic: () -> Unit,
    onCancelVoice: () -> Unit = {},
    onSendVoice: () -> Unit = {},
    onSend: () -> Unit,
    onStop: () -> Unit,
    activeSkillCount: Int = 0,
    onBrainClick: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                // Linha de cima: +, campo de texto, microfone e enviar/parar.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (voiceRecording) {
                        // Ditando (v2.9): cancelar, tempo, converter
                        // em texto na caixa (sem áudio na conversa).
                        var nowMs by remember(voiceRecordingStartedAt) {
                            mutableStateOf(System.currentTimeMillis())
                        }
                        LaunchedEffect(voiceRecordingStartedAt) {
                            while (true) {
                                nowMs = System.currentTimeMillis()
                                kotlinx.coroutines.delay(250)
                            }
                        }
                        val elapsedSecs =
                            ((nowMs - voiceRecordingStartedAt) / 1000)
                                .coerceAtLeast(0)
                        IconButton(onClick = onCancelVoice) {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Cancelar gravação",
                                modifier = Modifier.size(26.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                        Box(
                            Modifier
                                .size(11.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error)
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            "Ditando  " +
                                (elapsedSecs / 60) + ":" +
                                String.format(
                                    java.util.Locale.US, "%02d", elapsedSecs % 60
                                ),
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(42.dp).clickable { onSendVoice() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = "Converter em texto",
                                    modifier = Modifier.size(25.dp)
                                )
                            }
                        }
                    } else {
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
                    if (dictationTranscribing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(10.dp))
                    } else {
                        IconButton(onClick = onMic) {
                            Icon(
                                Icons.Filled.Mic,
                                contentDescription = "Ditar pelo microfone",
                                modifier = Modifier.size(27.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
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
                }
                // Linha de baixo: SÓ três seletores, esquerda para direita —
                // Modelos, Agentes e Cérebro (pedido do usuário), bem
                // organizados e sem espremer: o modelo fica com o espaço
                // maior e o nome trunca com reticências, nunca colapsa.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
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
                        modifier = Modifier.weight(1.3f),
                        trailingIcon = if (webSearch) Icons.Filled.Language else null
                    )
                    SelectorChip(
                        icon = null,
                        label = agents.firstOrNull { it.id == agentId }?.name ?: "Agente",
                        marked = agents.any { it.id == agentId },
                        options = agents.map { it.id to it.name },
                        selectedId = agentId,
                        onSelect = onAgentChange,
                        onExpand = onAgentSelectorOpen,
                        modifier = Modifier.weight(1f),
                        optionAgents = agents
                    )
                    // Cérebro: Memória, Instruções, Habilidades, Tom etc.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            // Largura fixa: "Cérebro" cabe inteiro, sem
                            // cortar para "Cére..." (bug da v1.9).
                            .width(if (activeSkillCount > 0) 120.dp else 102.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (activeSkillCount > 0) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .border(
                                if (activeSkillCount > 0) 1.5.dp else 1.dp,
                                if (activeSkillCount > 0) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { onBrainClick() }
                            .padding(start = 9.dp, end = 9.dp, top = 8.dp, bottom = 8.dp)
                    ) {
                        Icon(
                            Icons.Filled.Psychology,
                            contentDescription = "Cérebro",
                            modifier = Modifier.size(19.dp),
                            tint = if (activeSkillCount > 0)
                                MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (activeSkillCount > 0) "Cérebro · $activeSkillCount"
                            else "Cérebro",
                            color = if (activeSkillCount > 0)
                                MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold, fontSize = 13.sp
                            ),
                            maxLines = 1,
                            softWrap = false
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
    onExpand: () -> Unit = {},
    trailingIcon: ImageVector? = null,
    // Lista 6: avatar de cada agente no seletor.
    optionAgents: List<AgentType> = emptyList()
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
                .padding(start = 9.dp, end = 5.dp, top = 8.dp, bottom = 8.dp)
        ) {
            val selectedAgent = optionAgents
                .firstOrNull { it.id == selectedId }
            if (selectedAgent != null) {
                AgentAvatarView(selectedAgent, 22)
                Spacer(Modifier.width(5.dp))
            } else if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp),
                    tint = if (marked) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(5.dp))
            }
            Text(
                label,
                color = if (marked) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).widthIn(min = 38.dp)
            )
            if (trailingIcon != null) {
                // Globinho pequeno: internet ligada (liga/desliga fica no "+").
                Icon(
                    trailingIcon,
                    contentDescription = "Busca na internet ligada",
                    modifier = Modifier.size(15.dp),
                    tint = if (marked) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(2.dp))
            }
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp),
                tint = if (marked) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (id, text) ->
                val optionAgent = optionAgents
                    .firstOrNull { it.id == id }
                DropdownMenuItem(
                    leadingIcon = if (optionAgent != null) {
                        { AgentAvatarView(optionAgent, 30) }
                    } else null,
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
    inPip: Boolean = false,
    providerName: String,
    status: String,
    transcript: String,
    listening: Boolean,
    liveModel: String? = null,
    onLiveModelChange: ((String) -> Unit)? = null,
    callLinks: List<Pair<String, String>> = emptyList(),
    controlling: Boolean = false,
    controlAction: String = "",
    understanding: String = "",
    modeLabel: String = "",
    liveError: String? = null,
    onRetryLive: (() -> Unit)? = null,
    onUseCommonCall: (() -> Unit)? = null,
    onBack: () -> Unit = {},
    onEnd: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        if (inPip) {
            // Janelinha flutuante compacta: título, estado e transcrição
            // curta, sem carinha de robô. Tocar volta para o app; o
            // Encerrar fica nos controles do PiP/notificação.
            Column(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                if (listening) Color(0xFF4ADE80)
                                else MaterialTheme.colorScheme.outline
                            )
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        providerName,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (controlling) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        controlAction.ifBlank { "Controlando o celular..." },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color(0xFF4ADE80),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (transcript.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        transcript,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            return@Surface
        }

        // Tela da chamada organizada (v2.4): título centralizado no
        // topo, desligar em cima no canto do botão de chamar, modelos
        // num seletor só e área rolável com texto e links (player do
        // YouTube/cartão de site) aparecendo durante a chamada.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    providerName,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 60.dp)
                )
                // Voltar (v2.9): retorna à conversa com a chamada
                // continuando, sem sair do aplicativo.
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(42.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar para a conversa",
                        modifier = Modifier.size(26.dp)
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFE03131),
                    contentColor = Color.White,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(42.dp)
                        .clickable { onEnd() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.CallEnd,
                            contentDescription = "Encerrar chamada",
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            if (listening) Color(0xFF4ADE80)
                            else MaterialTheme.colorScheme.outline
                        )
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    status,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            if (understanding.isNotBlank()) {
                // Linha do que ela está fazendo AGORA (v3.3):
                // uma linha só, atualizada a cada passo, para
                // ele corrigir falando ("não, o outro").
                Spacer(Modifier.height(6.dp))
                Text(
                    understanding,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                )
            }
            if (modeLabel.isNotBlank()) {
                // Modo ativo visível, com o comando de saída (v2.8).
                Spacer(Modifier.height(6.dp))
                Text(
                    modeLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color(0xFFC084FC),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                )
            }
            if (controlling) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.TouchApp,
                        contentDescription = null,
                        tint = Color(0xFF4ADE80),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        controlAction.ifBlank { "Controlando o celular..." },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color(0xFF4ADE80),
                        textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            val listState = rememberLazyListState()
            LaunchedEffect(callLinks.size) {
                if (callLinks.isNotEmpty()) {
                    listState.animateScrollToItem(
                        listState.layoutInfo.totalItemsCount - 1
                    )
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (transcript.isNotBlank()) {
                    item(key = "transcript") {
                        Text(
                            transcript,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        )
                    }
                }
                if (liveError != null) {
                    item(key = "live-error") {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 20.dp)
                        ) {
                            Text(
                                liveError,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (onRetryLive != null) {
                                    Button(onClick = onRetryLive) {
                                        Text("Tentar de novo")
                                    }
                                }
                                if (onUseCommonCall != null) {
                                    OutlinedButton(onClick = onUseCommonCall) {
                                        Text("Usar chamada comum")
                                    }
                                }
                            }
                        }
                    }
                }
                items(callLinks, key = { it.second }) { (title, url) ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val videos = extractYouTubeVideos(url)
                        // Vídeo já mostra o título uma vez (embaixo do
                        // player); site mostra o título aqui em cima.
                        if (title.isNotBlank() && videos.isEmpty()) {
                            Text(
                                title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                        if (videos.isNotEmpty()) {
                            videos.forEach { video ->
                                YouTubeEmbed(video, Modifier.fillMaxWidth())
                            }
                        } else {
                            Box(Modifier.padding(horizontal = 20.dp)) {
                                LinkPreviewCard(url, Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }
            if (liveModel != null && onLiveModelChange != null) {
                Spacer(Modifier.height(8.dp))
                var modelMenuOpen by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(999.dp)
                            )
                            .clickable { modelMenuOpen = true }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            liveModel,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold, fontSize = 13.sp
                            ),
                            maxLines = 1
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Escolher modelo de voz ao vivo",
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = modelMenuOpen,
                        onDismissRequest = { modelMenuOpen = false }
                    ) {
                        GEMINI_LIVE_MODELS.forEach { model ->
                            DropdownMenuItem(
                                text = { Text(model) },
                                trailingIcon = if (model == liveModel) {
                                    {
                                        Icon(
                                            Icons.Filled.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                } else null,
                                onClick = {
                                    modelMenuOpen = false
                                    if (model != liveModel) {
                                        onLiveModelChange(model)
                                    }
                                }
                            )
                        }
                    }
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
    onRestoreBackup: (String) -> Boolean = { false },
    brainSection: @Composable () -> Unit = {},
    accentColor: String = "",
    onAccentColorChange: (String) -> Unit = {},
    wallpaperColor: String = "",
    onWallpaperColorChange: (String) -> Unit = {},
    wallpaperUri: String = "",
    onWallpaperUriChange: (String) -> Unit = {},
    bubbleStyle: String = "arredondado",
    onBubbleStyleChange: (String) -> Unit = {},
    showAvatars: Boolean = false,
    onShowAvatarsChange: (Boolean) -> Unit = {},
    userAvatarUri: String = "",
    onUserAvatarUriChange: (String) -> Unit = {},
    aiAvatarUri: String = "",
    onAiAvatarUriChange: (String) -> Unit = {},
    messageSpacing: String = "normal",
    onMessageSpacingChange: (String) -> Unit = {},
    geminiVoice: String = "Kore",
    onGeminiVoiceChange: (String) -> Unit = {},
    callAttendant: String = "gemini_live",
    onCallAttendantChange: (String) -> Unit = {},
    onPreviewVoice: (String, () -> Unit) -> Unit = { _, done -> done() },
    themeExtras: ThemeExtras = ThemeExtras(),
    onThemeExtrasChange: (ThemeExtras) -> Unit = {},
    onConversationThemeChange: (String, String) -> Unit = { _, _ -> },
    agents: List<AgentType> = emptyList(),
    onDailySummaryNow: () -> Unit = {},
    toolNames: List<String> = emptyList()
) {
    Column(Modifier.fillMaxHeight()) {
        // TV (v3.17): controle em tela cheia, só ele;
        // voltar pelo botão do aparelho ou pelo menu
        // do controle (opções, Voltar).
        if (tab != "tv") Row(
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

        if (tab != "conversas" && tab != "tv") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    when {
                        tab == "configuracoes" -> onClose()
                        tab in setOf(
                            "equipe", "grupos", "topicos"
                        ) -> onClose()
                        tab == "personalizacao" && personalizacaoTab != "menu" ->
                            onPersonalizacaoTabChange("menu")
                        tab == "ideias" -> onTabChange("projetos")
                        tab in setOf(
                            "controle", "notebook", "tv"
                        ) -> onTabChange("dispositivos")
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
                            "cor" -> "Cor de destaque"
                            "papel" -> "Papel de parede"
                            "balao" -> "Formato do balão"
                            "avatares" -> "Avatares"
                            "espacamento" -> "Espaçamento das mensagens"
                            else -> "Personalização"
                        }
                        "busca" -> "Busca no histórico"
                        "avisos" -> "Avisos"
                        "pasta" -> "Salvar conversas numa pasta"
                        "atualizacao" -> "Atualização"
                        "cerebro" -> "Cérebro"
                        "prompts" -> "Prompts prontos"
                        "uso" -> "Uso de hoje"
                        "backup" -> "Backup e restauração"
                        "respostas" -> "Respostas"
                        "voz" -> "Voz"
                        "dispositivos" -> "Dispositivos"
                        "controle" -> "Controlar o celular"
                        "notebook" -> "Notebook"
                        "tv" -> "TV"
                        "comandos" -> "Comandos"
                        "comandos_ativos" -> "Comandos ativos"
                        "nao_consegui" -> "Não consegui"
                        "projetos" -> "Projetos futuros"
                        "equipe" -> "Equipe"
                        "grupos" -> "Grupos"
                        "topicos" -> "Tópicos"
                        "projetos_assunto" -> "Projetos"
                        "documentos" -> "Documentos"
                        "iniciativa" -> "Iniciativa"
                        "permissoes" -> "Permissões"
                        "ideias" -> "Ideias"
                        "seguranca" -> "Segurança"
                        else -> "Configurações"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        Column(
            modifier = if (tab == "tv") {
                // Altura limitada pro controle caber
                // inteiro, sem rolar (v3.17).
                Modifier.weight(1f).fillMaxWidth()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            } else {
                Modifier.weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .navigationBarsPadding()
            }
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
                    Spacer(Modifier.height(8.dp))
                    // Lista 6 (item 4): Equipe, Grupos e
                    // Tópicos na barra lateral, fora das
                    // Configurações, onde ficam as conversas.
                    SidebarTab(
                        label = "Equipe", icon = Icons.Filled.Groups,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("equipe") }
                    SidebarTab(
                        label = "Grupos", icon = Icons.Filled.Groups,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("grupos") }
                    SidebarTab(
                        label = "Tópicos",
                        icon = Icons.Filled.FormatListBulleted,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("topicos") }
                    Spacer(Modifier.height(8.dp))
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
                    var themingConv by remember { mutableStateOf<Conversation?>(null) }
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
                                        text = { Text("Tema desta conversa") },
                                        leadingIcon = {
                                            Icon(Icons.Filled.DarkMode, contentDescription = null)
                                        },
                                        onClick = {
                                            menuOpen = false
                                            themingConv = conv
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
                    themingConv?.let { conv ->
                        val allDefs = CHAT_THEMES +
                            themeExtras.customThemes.map { customThemeDef(it) }
                        AlertDialog(
                            onDismissRequest = { themingConv = null },
                            title = { Text("Tema desta conversa") },
                            text = {
                                Column(
                                    Modifier
                                        .heightIn(max = 420.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                            .clickable {
                                                onConversationThemeChange(conv.id, "")
                                                themingConv = null
                                            }
                                            .padding(vertical = 10.dp)
                                    ) {
                                        Text(
                                            "Tema geral",
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                        if (conv.themeId.isBlank()) {
                                            Icon(Icons.Filled.Check,
                                                contentDescription = "Atual",
                                                tint = Color(0xFF4ADE80))
                                        }
                                    }
                                    allDefs.forEach { def ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.fillMaxWidth()
                                                .clickable {
                                                    onConversationThemeChange(conv.id, def.id)
                                                    themingConv = null
                                                }
                                                .padding(vertical = 10.dp)
                                        ) {
                                            Box(
                                                Modifier.size(26.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(def.previewBg)
                                                    .border(1.dp, def.previewAccent,
                                                        RoundedCornerShape(8.dp))
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Text(
                                                def.label,
                                                modifier = Modifier.weight(1f),
                                                style = MaterialTheme.typography.bodyLarge
                                            )
                                            if (conv.themeId == def.id) {
                                                Icon(Icons.Filled.Check,
                                                    contentDescription = "Atual",
                                                    tint = Color(0xFF4ADE80))
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { themingConv = null }) {
                                    Text("Fechar")
                                }
                            }
                        )
                    }
                }

                "configuracoes" -> {
                    // Ordem de importância (pedido do usuário): mais
                    // principal em cima, Avisos por último. Sem bloco.
                    SidebarTab(
                        label = "Provedores", icon = Icons.Filled.VpnKey,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("provedores") }
                    SidebarTab(
                        label = "Personalização", icon = Icons.Filled.Tune,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("personalizacao") }
                    SidebarTab(
                        label = "Salvar conversas numa pasta", icon = Icons.Filled.Folder,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("pasta") }
                    SidebarTab(
                        label = "Cérebro", icon = Icons.Filled.Psychology,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("cerebro") }
                    SidebarTab(
                        label = "Projetos", icon = Icons.Filled.Folder,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("projetos_assunto") }
                    SidebarTab(
                        label = "Documentos",
                        icon = Icons.Filled.Description,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("documentos") }
                    SidebarTab(
                        label = "Iniciativa", icon = Icons.Filled.Bolt,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("iniciativa") }
                    SidebarTab(
                        label = "Permissões",
                        icon = Icons.Filled.Security,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("permissoes") }
                    SidebarTab(
                        label = "Voz", icon = Icons.Filled.VolumeUp,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("voz") }
                    SidebarTab(
                        label = "Dispositivos",
                        icon = Icons.Filled.Smartphone,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("dispositivos") }
                    SidebarTab(
                        label = "Comandos", icon = Icons.Filled.Terminal,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("comandos") }
                    SidebarTab(
                        label = "Comandos ativos", icon = Icons.Filled.Check,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("comandos_ativos") }
                    SidebarTab(
                        label = "Não consegui",
                        icon = Icons.Filled.HistoryToggleOff,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("nao_consegui") }
                    SidebarTab(
                        label = "Prompts prontos", icon = Icons.Filled.Bolt,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("prompts") }
                    SidebarTab(
                        label = "Respostas", icon = Icons.Filled.Thermostat,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("respostas") }
                    SidebarTab(
                        label = "Busca no histórico", icon = Icons.Filled.Search,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("busca") }
                    SidebarTab(
                        label = "Uso de hoje", icon = Icons.Filled.BarChart,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("uso") }
                    SidebarTab(
                        label = "Backup e restauração", icon = Icons.Filled.Backup,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("backup") }
                    SidebarTab(
                        label = "Segurança", icon = Icons.Filled.Fingerprint,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("seguranca") }
                    SidebarTab(
                        label = "Projetos futuros", icon = Icons.Filled.Lightbulb,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("projetos") }
                    SidebarTab(
                        label = "Atualização", icon = Icons.Filled.SystemUpdate,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("atualizacao") }
                    SidebarTab(
                        label = "Avisos", icon = Icons.Filled.Info,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("avisos") }
                }

                "cerebro" -> {
                    brainSection()
                }

                "equipe" -> {
                    EquipeSection(agents = agents)
                }

                "grupos" -> {
                    GruposSection(agents = agents)
                }

                "topicos" -> {
                    TopicosSection()
                }

                "projetos_assunto" -> {
                    ProjetosSection()
                }

                "documentos" -> {
                    DocumentosSection()
                }

                "iniciativa" -> {
                    IniciativaSection(
                        onDailySummaryNow = onDailySummaryNow
                    )
                }

                "permissoes" -> {
                    PermissoesSection(toolNames = toolNames)
                }

                "voz" -> {
                    VoiceSettingsSection(
                        geminiVoice = geminiVoice,
                        onGeminiVoiceChange = onGeminiVoiceChange,
                        onPreviewVoice = onPreviewVoice,
                        callAttendant = callAttendant,
                        onCallAttendantChange =
                            onCallAttendantChange
                    )
                }

                "dispositivos" -> {
                    SidebarTab(
                        label = "Controlar o celular",
                        icon = Icons.Filled.TouchApp,
                        selected = false, modifier = Modifier.fillMaxWidth(),
                        trailing = if (PhoneControlService.isEnabled(
                                LocalContext.current
                            )
                        ) "Ligado" else "Desligado"
                    ) { onTabChange("controle") }
                    SidebarTab(
                        label = "Notebook",
                        icon = Icons.Filled.Laptop,
                        selected = false, modifier = Modifier.fillMaxWidth(),
                        trailing = if (Notebook.isPaired(
                                LocalContext.current
                            )
                        ) "Conectado" else "Não conectado"
                    ) { onTabChange("notebook") }
                    SidebarTab(
                        label = "TV",
                        icon = Icons.Filled.Movie,
                        selected = false, modifier = Modifier.fillMaxWidth(),
                        trailing = if (TvControl.isPaired(
                                LocalContext.current
                            )
                        ) "Conectada" else "Não conectada"
                    ) { onTabChange("tv") }
                }

                "controle" -> {
                    PhoneControlSettingsSection()
                }

                "notebook" -> {
                    NotebookSection()
                }

                "tv" -> {
                    TvSection(
                        onBack = { onTabChange("dispositivos") }
                    )
                }

                "comandos" -> {
                    CommandsSection()
                }

                "comandos_ativos" -> {
                    ActiveCommandsSection()
                }

                "nao_consegui" -> {
                    FailureLogSection()
                }

                "projetos" -> {
                    SidebarTab(
                        label = "Ideias", icon = Icons.Filled.Lightbulb,
                        selected = false, modifier = Modifier.fillMaxWidth()
                    ) { onTabChange("ideias") }
                }

                "ideias" -> {
                    FutureIdeasSection()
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

                "avisos" -> {
                    AvisosSection(store = store, keyVersion = keyVersion)
                }

                "busca" -> {
                    SemanticSearchSection(
                        store = store,
                        conversations = conversations,
                        onOpenConversation = onOpenConversation
                    )
                }

                "provedores" -> {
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
                                "Escolha o tema do aplicativo. Vale na hora, " +
                                    "sem fechar, e fica guardado.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(12.dp))
                            // Todos os temas (v3.13: 37 de fábrica
                            // mais os criados por ele), dois por
                            // linha, com prévia.
                            (CHAT_THEMES + themeExtras.customThemes
                                .map { customThemeDef(it) }
                            ).chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    pair.forEach { def ->
                                        ThemeCard(
                                            def = def,
                                            selected = themeName == def.id,
                                            modifier = Modifier.weight(1f)
                                        ) { onThemeChange(def.id) }
                                    }
                                    if (pair.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                            }
                            ThemeExtrasSection(
                                extras = themeExtras,
                                onChange = onThemeExtrasChange,
                                currentThemeId = themeName,
                                onUseTheme = onThemeChange
                            )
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
                                    lineHeight = (20f * fontScale).sp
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
                        "cor" -> {
                            AccentColorSection(accentColor, onAccentColorChange)
                        }
                        "papel" -> {
                            WallpaperSection(
                                wallpaperColor, onWallpaperColorChange,
                                wallpaperUri, onWallpaperUriChange
                            )
                        }
                        "balao" -> {
                            BubbleStyleSection(bubbleStyle, onBubbleStyleChange)
                        }
                        "avatares" -> {
                            AvatarsSection(
                                showAvatars, onShowAvatarsChange,
                                userAvatarUri, onUserAvatarUriChange,
                                aiAvatarUri, onAiAvatarUriChange
                            )
                        }
                        "espacamento" -> {
                            SpacingSection(messageSpacing, onMessageSpacingChange)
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
                                label = "Cor de destaque", icon = Icons.Filled.Palette,
                                selected = false, modifier = Modifier.fillMaxWidth()
                            ) { onPersonalizacaoTabChange("cor") }
                            SidebarTab(
                                label = "Papel de parede", icon = Icons.Filled.Wallpaper,
                                selected = false, modifier = Modifier.fillMaxWidth()
                            ) { onPersonalizacaoTabChange("papel") }
                            SidebarTab(
                                label = "Formato do balão", icon = Icons.AutoMirrored.Filled.Chat,
                                selected = false, modifier = Modifier.fillMaxWidth()
                            ) { onPersonalizacaoTabChange("balao") }
                            SidebarTab(
                                label = "Avatares", icon = Icons.Filled.Person,
                                selected = false, modifier = Modifier.fillMaxWidth()
                            ) { onPersonalizacaoTabChange("avatares") }
                            SidebarTab(
                                label = "Espaçamento das mensagens", icon = Icons.Filled.FormatLineSpacing,
                                selected = false, modifier = Modifier.fillMaxWidth()
                            ) { onPersonalizacaoTabChange("espacamento") }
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

/**
 * Aba Comandos (v2.9): todos os comandos separados por tipo —
 * Android, YouTube, modos/chamada, aplicativo Chat e atalhos —
 * no padrão das Configurações: linhas limpas sem bloco/cartão,
 * categoria expansível ao tocar, sem texto sobrando.
 */
@Composable
private fun CommandsSection() {
    var query by remember { mutableStateOf("") }
    var expandedCategory by remember {
        mutableStateOf<String?>("Comandos do Android")
    }
    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("Pesquisar comando") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { query = "" }) {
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
    Spacer(Modifier.height(8.dp))
    val disabledNow = CommandToggles.disabledLabels(
        LocalContext.current
    )
    if (disabledNow.isNotEmpty()) {
        Text(
            "Desligados agora: " + disabledNow.joinToString(", ") +
                " (liga em Comandos ativos)",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        Spacer(Modifier.height(8.dp))
    }
    val normalizedQuery = normalizeForSearch(query.trim())
    val categories = CallModes.commandCategories()
        .map { (category, commands) ->
            category to commands.filter { (phrase, description) ->
                normalizedQuery.isBlank() ||
                    normalizeForSearch(phrase)
                        .contains(normalizedQuery) ||
                    normalizeForSearch(description)
                        .contains(normalizedQuery) ||
                    normalizeForSearch(category)
                        .contains(normalizedQuery)
            }
        }
        .filter { it.second.isNotEmpty() }
    if (categories.isEmpty()) {
        Text(
            "Nenhum comando encontrado para \"${query.trim()}\".",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)
        )
    }
    categories.forEach { (category, commands) ->
        val expanded = normalizedQuery.isNotBlank() ||
            expandedCategory == category
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    expandedCategory =
                        if (expandedCategory == category) null
                        else category
                }
                .padding(horizontal = 6.dp, vertical = 12.dp)
        ) {
            Text(
                category,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold, fontSize = 17.sp
                ),
                modifier = Modifier.weight(1f)
            )
            Icon(
                if (expanded) Icons.Filled.KeyboardArrowUp
                else Icons.Filled.KeyboardArrowDown,
                contentDescription = if (expanded) {
                    "Recolher $category"
                } else {
                    "Expandir $category"
                },
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (expanded) {
            commands.forEach { (phrase, description) ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 6.dp, end = 6.dp,
                            top = 5.dp, bottom = 5.dp
                        )
                ) {
                    Text(
                        "\"$phrase\"",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.5.sp
                        )
                    )
                    Text(
                        description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        )
    }
}

/**
 * Comandos ativos (v3.0): aba só para isso, separada da aba
 * Comandos — cada modo/capacidade com chavinha de liga/desliga
 * de verdade, no padrão das Configurações (linhas limpas, sem
 * bloco/cartão). Permissão do Android faltando aparece na linha
 * e ligar leva à tela de permissão, sem fingir que ligou.
 */
@Composable
private fun ActiveCommandsSection() {
    val context = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    // Permissões mudam fora do app: atualiza ao voltar.
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(1000)
            refresh++
        }
    }
    @Suppress("UNUSED_EXPRESSION") refresh
    fun permissionMissing(toggle: CommandToggles.Toggle): String =
        when (toggle.permission) {
            "acessibilidade" ->
                if (PhoneControlService.isEnabled(context)) ""
                else "Falta ligar a acessibilidade do Android"
            "sobreposicao" ->
                if (CallBubbleService.canShow(context)) ""
                else "Falta liberar exibir sobre outros aplicativos"
            "notificacoes" ->
                if (ChatNotificationListener.isAllowed(context)) ""
                else "Falta liberar o acesso a notificações"
            else -> ""
        }
    fun openPermission(toggle: CommandToggles.Toggle) {
        when (toggle.permission) {
            "acessibilidade" ->
                PhoneControlService.openSettings(context)
            "sobreposicao" ->
                CallBubbleService.openPermissionSettings(context)
            "notificacoes" ->
                ChatNotificationListener.openSettings(context)
        }
    }
    val groups = CommandToggles.toggles.groupBy { it.group }
    for ((group, toggles) in groups) {
        Text(
            group,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.SemiBold, fontSize = 17.sp
            ),
            modifier = Modifier.padding(
                start = 6.dp, top = 14.dp, bottom = 4.dp
            )
        )
        for (toggle in toggles) {
            val checked = if (toggle.id == "ei_chat") {
                WakeWordService.isEnabled(context)
            } else {
                CommandToggles.isOn(context, toggle.id)
            }
            val missing = if (checked) permissionMissing(toggle)
                else ""
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        toggle.label,
                        style = MaterialTheme.typography.bodyLarge
                            .copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.5.sp
                            )
                    )
                    Text(
                        toggle.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant
                    )
                    if (missing.isNotBlank()) {
                        Text(
                            missing,
                            style = MaterialTheme.typography
                                .bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Switch(
                    checked = checked,
                    onCheckedChange = { on ->
                        if (toggle.id == "ei_chat") {
                            WakeWordService.setEnabled(context, on)
                            CommandToggles.setOn(context, toggle.id, on)
                        } else {
                            CommandToggles.setOn(context, toggle.id, on)
                            if (!on) {
                                when (toggle.id) {
                                    "bolinha" ->
                                        CallBubbleService.hide(context)
                                    "visao_tela" ->
                                        ScreenVision.hideIndicator()
                                    "modo_ensinar" ->
                                        ScreenMarkers.hideHighlight()
                                    "autorrolagem",
                                    "controlar_celular" ->
                                        PhoneControl.stopAutoScroll()
                                    "cursor_sempre" ->
                                        ScreenMarkers
                                            .setPersistentCursor(
                                                context, false
                                            )
                                }
                            } else if (permissionMissing(toggle)
                                    .isNotBlank()
                            ) {
                                openPermission(toggle)
                            }
                        }
                        refresh++
                    }
                )
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline
                    .copy(alpha = 0.35f)
            )
        }
    }
}

/**
 * Não consegui (v3.0): registro, só neste aparelho, do que ele
 * pediu e ela não conseguiu fazer — pedido, data/hora e motivo.
 * Dá para apagar item, limpar tudo e mandar a lista para o
 * Trevor por e-mail preenchido (ele confirma o envio).
 */
@Composable
private fun FailureLogSection() {
    val context = LocalContext.current
    var items by remember {
        mutableStateOf(FailureLog.items(context))
    }
    var confirmClear by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    val format = remember {
        java.text.SimpleDateFormat(
            "dd/MM/yyyy HH:mm", java.util.Locale("pt", "BR")
        )
    }
    if (items.isEmpty()) {
        Text(
            "Nada registrado. Quando você pedir algo na chamada " +
                "e ela não conseguir fazer, aparece aqui.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp)
        )
    } else {
        for (item in items) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        item.request,
                        style = MaterialTheme.typography.bodyLarge
                            .copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp
                            )
                    )
                    Text(
                        item.reason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant
                    )
                    Text(
                        format.format(java.util.Date(item.at)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant
                    )
                }
                IconButton(onClick = {
                    FailureLog.delete(context, item.id)
                    items = FailureLog.items(context)
                }) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Apagar este registro",
                        tint = MaterialTheme.colorScheme
                            .onSurfaceVariant
                    )
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline
                    .copy(alpha = 0.35f)
            )
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                if (items.isEmpty()) {
                    status = "A lista está vazia, nada para mandar."
                } else {
                    val version = try {
                        context.packageManager.getPackageInfo(
                            context.packageName, 0
                        ).versionName ?: "?"
                    } catch (_: Exception) {
                        "?"
                    }
                    val opened = TrevorEmail.open(
                        context,
                        "Coisas que ela não conseguiu fazer " +
                            "(Chat v$version)",
                        FailureLog.emailBody(context, version)
                    )
                    status = if (opened) {
                        "Abri o e-mail preenchido para o Trevor. " +
                            "Confira e toque em enviar."
                    } else {
                        "Não consegui abrir o aplicativo de " +
                            "e-mail. Abra o Gmail e escreva para " +
                            "trevor56@muse.ai."
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Mandar pro Trevor")
        }
        Spacer(Modifier.height(10.dp))
        // Copiar todos os textos (v3.1): lista inteira para a
        // área de transferência, para colar no corpo do e-mail.
        OutlinedButton(
            onClick = {
                if (items.isEmpty()) {
                    status = "A lista está vazia, nada para copiar."
                } else {
                    val version = try {
                        context.packageManager.getPackageInfo(
                            context.packageName, 0
                        ).versionName ?: "?"
                    } catch (_: Exception) {
                        "?"
                    }
                    val clipboard = context.getSystemService(
                        android.content.ClipboardManager::class.java
                    )
                    if (clipboard == null) {
                        status = "Não consegui copiar agora."
                    } else {
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText(
                                "Não consegui",
                                FailureLog.copyText(context, version)
                            )
                        )
                        status = "Copiei todos os textos. " +
                            "Agora é só colar no corpo do e-mail."
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Text("Copiar todos os textos")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { confirmClear = true },
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Text("Limpar tudo")
        }
    }
    if (status != null) {
        Spacer(Modifier.height(12.dp))
        Text(
            status!!,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Limpar tudo?") },
            text = {
                Text(
                    "Apaga todos os registros do que ela não " +
                        "conseguiu fazer. Não tem como desfazer."
                )
            },
            confirmButton = {
                Button(onClick = {
                    FailureLog.clear(context)
                    items = FailureLog.items(context)
                    confirmClear = false
                    status = "Lista limpa."
                }) { Text("Limpar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Cancelar")
                }
            }
        )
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
            "Cada conversa vira uma nota .md na subpasta \"Conversas IA\". " +
                "Detalhes em Configurações → Avisos.",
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


/**
 * Controlar o celular por voz (v2.5): mostra ligado/desligado e abre a
 * tela de acessibilidade do Android, com o passo a passo simples.
 */
@Composable
private fun PhoneControlSettingsSection() {
    val context = LocalContext.current
    var enabled by remember {
        mutableStateOf(PhoneControlService.isEnabled(context))
    }
    // Atualiza sozinho ao voltar da tela do Android.
    LaunchedEffect(Unit) {
        while (true) {
            enabled = PhoneControlService.isEnabled(context)
            kotlinx.coroutines.delay(1000)
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.TouchApp,
                contentDescription = null,
                tint = if (enabled) Color(0xFF4ADE80)
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                if (enabled) "Ligado" else "Desligado",
                style = MaterialTheme.typography.titleMedium
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Com isso ligado, na chamada de voz você pode pedir falando " +
                "para a IA controlar o celular: abrir aplicativo pelo " +
                "nome, tocar em botão, rolar a tela, escrever em campo, " +
                "voltar, ir para a tela inicial e ver o que está na tela.",
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Para ligar (o Android pede a sua confirmação):\n" +
                "1. Toque no botão aqui embaixo.\n" +
                "2. Na tela que abrir, toque em \"Aplicativos instalados\" " +
                "(ou \"Serviços instalados\").\n" +
                "3. Toque em \"Controlar o celular (Chat)\".\n" +
                "4. Ligue a chavinha e toque em \"Permitir\".\n" +
                "5. Volte para cá: aqui em cima tem que aparecer \"Ligado\".",
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { PhoneControlService.openSettings(context) },
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text(
                if (enabled) "Abrir acessibilidade do Android"
                else "Ligar nas configurações do Android"
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "Para desligar, é o mesmo caminho: botão aqui em cima e " +
                "desligar a chavinha de \"Controlar o celular (Chat)\". " +
                "A tela só é lida e enviada ao Gemini durante o controle " +
                "que você pedir falando. Diga \"para\" na chamada para " +
                "parar na hora. Senha e código ela nunca digita; " +
                "pagamento, apagar e enviar só depois do seu sim.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Bolinha flutuante da chamada (v2.7).
        Spacer(Modifier.height(24.dp))
        Text(
            "Bolinha flutuante da chamada",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(8.dp))
        var bubbleAllowed by remember {
            mutableStateOf(CallBubbleService.canShow(context))
        }
        LaunchedEffect(Unit) {
            while (true) {
                bubbleAllowed = CallBubbleService.canShow(context)
                kotlinx.coroutines.delay(1000)
            }
        }
        Text(
            if (bubbleAllowed) {
                "Liberada: ao sair do aplicativo durante a chamada, " +
                    "aparece uma bolinha pequena com o ícone do Chat " +
                    "por cima dos outros aplicativos. Toque nela para " +
                    "voltar, arraste para mover e arraste para baixo " +
                    "até o X para encerrar."
            } else {
                "Não liberada: sem esta permissão, a chamada usa a " +
                    "janelinha quadrada de antes. Para a bolinha " +
                    "pequena com o ícone do aplicativo aparecer por " +
                    "cima dos outros aplicativos, libere " +
                    "\"exibir sobre outros aplicativos\" para o Chat."
            },
            style = MaterialTheme.typography.bodyLarge
        )
        if (!bubbleAllowed) {
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    CallBubbleService.openPermissionSettings(context)
                },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Liberar a bolinha flutuante")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Na tela que abrir, ligue a chavinha do Chat e volte " +
                    "para cá: aqui tem que aparecer \"Liberada\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Ela enxergar a tela (v3.4).
        Spacer(Modifier.height(24.dp))
        Text(
            "Ela enxergar a tela",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (enabled) {
                "Ligado junto com o controle: durante o controle " +
                    "que você pedir na chamada, ela enxerga a " +
                    "tela de verdade (miniaturas, imagens e " +
                    "vídeo como você vê), em quadros pequenos " +
                    "de cerca de um por segundo, junto da " +
                    "leitura numerada. Aparece o aviso " +
                    "\"Enxergando a tela\" por cima das outras " +
                    "telas enquanto ela captura (precisa da " +
                    "bolinha liberada aqui embaixo para o aviso " +
                    "aparecer fora do aplicativo). Ela para de " +
                    "capturar ao pausar ou encerrar, não captura " +
                    "a tela do próprio Chat e nada fica guardado " +
                    "no aparelho. Para desligar só a visão, use " +
                    "a chavinha \"Visão da tela\" em " +
                    "Configurações → Comandos ativos: aí ela " +
                    "continua só pela leitura numerada e avisa " +
                    "que está sem enxergar. Antes de tocar, o " +
                    "cursor dela aparece no alvo; no \"modo " +
                    "ensinar\" ela só mostra onde tocar e espera " +
                    "você; e se você tocar na tela durante o " +
                    "controle, ela pausa na hora e devolve o " +
                    "controle (fale \"continuar\" para ela voltar)."
            } else {
                "Para ela enxergar a tela (miniaturas, imagens " +
                    "e vídeo como você vê) durante o controle, " +
                    "ligue o controle do celular aqui em cima " +
                    "seguindo o passo a passo: é a mesma " +
                    "permissão de acessibilidade, sem uma " +
                    "permissão nova de gravação. Depois, a " +
                    "chavinha \"Visão da tela\" em " +
                    "Configurações → Comandos ativos liga e " +
                    "desliga a visão. Sem isso, ela continua " +
                    "pela leitura numerada da tela e avisa que " +
                    "está sem enxergar."
            },
            style = MaterialTheme.typography.bodyLarge
        )
        if (!enabled) {
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    PhoneControlService.openSettings(context)
                },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Ligar o controle e a visão da tela")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Na tela que abrir: Aplicativos instalados → " +
                    "\"Controlar o celular (Chat)\" → ligar a " +
                    "chavinha e Permitir. Volte para cá: tem " +
                    "que aparecer \"Ligado\" aqui em cima.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Notificações lidas falando (v2.8).
        Spacer(Modifier.height(24.dp))
        Text(
            "Notificações",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(8.dp))
        var notificationsAllowed by remember {
            mutableStateOf(
                ChatNotificationListener.isAllowed(context)
            )
        }
        LaunchedEffect(Unit) {
            while (true) {
                notificationsAllowed =
                    ChatNotificationListener.isAllowed(context)
                kotlinx.coroutines.delay(1000)
            }
        }
        Text(
            if (notificationsAllowed) {
                "Liberado: na chamada, peça \"lê as notificações\" " +
                    "e ela lê em voz alta; dá para responder ou " +
                    "dispensar falando (responder só depois do seu sim)."
            } else {
                "Não liberado: para ela ler suas notificações em " +
                    "voz alta na chamada, libere o acesso a " +
                    "notificações do Chat na tela do Android. Sem " +
                    "isso, ela não lê notificação nenhuma."
            },
            style = MaterialTheme.typography.bodyLarge
        )
        if (!notificationsAllowed) {
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    ChatNotificationListener.openSettings(context)
                },
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Liberar leitura de notificações")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Na tela que abrir, toque em \"Notificações do " +
                    "Chat\", ligue a chavinha e volte para cá.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // "Ei, Chat" (v2.8): assistente padrão + sempre ouvindo.
        Spacer(Modifier.height(24.dp))
        Text(
            "\"Ei, Chat\"",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Chamar ela por voz fora do aplicativo, tipo o " +
                "\"Hey Google\". Com a tela apagada, só o Google " +
                "consegue chamar assim (é do sistema). Aqui são " +
                "dois jeitos: virar a assistente padrão do celular " +
                "(segurar o botão ou deslizar o canto da tela abre " +
                "a chamada dela) e o modo sempre ouvindo, que com " +
                "a tela ligada escuta você falar \"Ei, Chat\" em " +
                "qualquer aplicativo e abre a chamada. O sempre " +
                "ouvindo gasta bateria, mostra uma notificação " +
                "fixa enquanto ouve e o celular pode desligar ele " +
                "em segundo plano; aí é só ligar de novo aqui.",
            style = MaterialTheme.typography.bodyLarge
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                try {
                    context.startActivity(
                        android.content.Intent(
                            android.provider.Settings
                                .ACTION_VOICE_INPUT_SETTINGS
                        )
                    )
                } catch (_: Exception) {
                    try {
                        context.startActivity(
                            android.content.Intent(
                                android.provider.Settings
                                    .ACTION_MANAGE_DEFAULT_APPS_SETTINGS
                            )
                        )
                    } catch (_: Exception) {
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Escolher o Chat como assistente padrão")
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Na tela que abrir, procure \"Assistente digital\" " +
                "(ou \"Aplicativo de assistência\") e escolha o " +
                "Chat. Depois, segurar o botão de início ou " +
                "deslizar o canto de baixo da tela abre a chamada.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        var wakeEnabled by remember {
            mutableStateOf(WakeWordService.isEnabled(context))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Sempre ouvindo \"Ei, Chat\"",
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    if (wakeEnabled) {
                        "Ligado: com a tela ligada, fale \"Ei, " +
                            "Chat\" para abrir a chamada."
                    } else {
                        "Desligado."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = wakeEnabled,
                onCheckedChange = { on ->
                    wakeEnabled = on
                    WakeWordService.setEnabled(context, on)
                    CommandToggles.setOn(context, "ei_chat", on)
                }
            )
        }

        // E-mail para o Trevor (v2.8).
        Spacer(Modifier.height(24.dp))
        Text(
            "E-mail para o Trevor",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Quando algo der errado, na chamada fale \"manda " +
                "isso pro Trevor\": ela monta o e-mail preenchido " +
                "para trevor56@muse.ai com o erro e o contexto, " +
                "mostra o texto na conversa e só abre no seu " +
                "e-mail depois do seu sim. Sai do seu e-mail, sem " +
                "guardar senha no aplicativo e sem envio " +
                "escondido; chave de API e senha nunca vão no e-mail.",
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

@Composable
private fun SidebarTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    trailing: String = "",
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
            // Ícone combinando com o tema (v3.13): cor e
            // forma do tema, discreto.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(34.dp)
                    .clip(
                        RoundedCornerShape(
                            LocalChatThemeStyle.current.iconCornerDp.dp
                        )
                    )
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant
                            .copy(alpha = 0.65f)
                    )
            ) {
                Icon(
                    icon, contentDescription = null,
                    modifier = Modifier.size(21.dp),
                    tint = LocalChatThemeStyle.current.iconColor
                )
            }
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
            if (trailing.isNotBlank()) {
                Text(
                    trailing,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(4.dp))
            }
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
    def: ChatThemeDef,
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
        // Prévia: fundo do tema (degradê quando tem), um balão
        // de cada lado e o nome na fonte do tema.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(12.dp))
                .then(
                    if (def.gradient != null) {
                        Modifier.background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                def.gradient
                            )
                        )
                    } else {
                        Modifier.background(def.previewBg)
                    }
                )
                .border(
                    if (selected) 2.dp else 1.dp,
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline,
                    RoundedCornerShape(12.dp)
                )
                .padding(10.dp)
        ) {
            Column(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .align(Alignment.Start)
                        .clip(RoundedCornerShape(def.bubbleCornerDp.dp))
                        .background(def.colors.surface.copy(alpha = 0.92f))
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(
                        "Olá!",
                        color = def.colors.onSurface,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = def.bodyFont
                                ?: MaterialTheme.typography.bodyMedium.fontFamily
                        )
                    )
                }
                Spacer(Modifier.height(7.dp))
                Box(
                    Modifier
                        .align(Alignment.End)
                        .clip(RoundedCornerShape(def.bubbleCornerDp.dp))
                        .background(def.previewAccent)
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(
                        "Oi!",
                        color = def.previewFg,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = def.bodyFont
                                ?: MaterialTheme.typography.bodyMedium.fontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                def.label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = def.titleFont ?: def.bodyFont
                        ?: MaterialTheme.typography.labelLarge.fontFamily,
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


/** Funções extras de tema (v3.13), para todos os temas. */
data class ThemeExtras(
    val animated: Boolean = false,
    val sound: Boolean = false,
    val touch: Boolean = false,
    val auto: Boolean = false,
    val dayTheme: String = "branco",
    val nightTheme: String = "preto",
    val dayHour: Int = 7,
    val nightHour: Int = 19,
    val customThemes: List<CustomThemeSpec> = emptyList()
)

fun themeExtrasToJson(extras: ThemeExtras): String {
    val obj = org.json.JSONObject()
    obj.put("animated", extras.animated)
    obj.put("sound", extras.sound)
    obj.put("touch", extras.touch)
    obj.put("auto", extras.auto)
    obj.put("dayTheme", extras.dayTheme)
    obj.put("nightTheme", extras.nightTheme)
    obj.put("dayHour", extras.dayHour)
    obj.put("nightHour", extras.nightHour)
    val arr = org.json.JSONArray()
    extras.customThemes.forEach { spec ->
        arr.put(
            org.json.JSONObject()
                .put("id", spec.id).put("label", spec.label)
                .put("bg", spec.backgroundHex)
                .put("primary", spec.primaryHex)
                .put("surface", spec.surfaceHex)
                .put("accent", spec.accentHex)
                .put("font", spec.font)
                .put("decoration", spec.decoration)
        )
    }
    obj.put("custom", arr)
    return obj.toString()
}

fun themeExtrasFromJson(json: String): ThemeExtras {
    if (json.isBlank()) return ThemeExtras()
    return try {
        val obj = org.json.JSONObject(json)
        val custom = mutableListOf<CustomThemeSpec>()
        val arr = obj.optJSONArray("custom") ?: org.json.JSONArray()
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            custom.add(
                CustomThemeSpec(
                    id = item.optString("id"),
                    label = item.optString("label", "Meu tema"),
                    backgroundHex = item.optString("bg", "#000000"),
                    primaryHex = item.optString("primary", "#FFFFFF"),
                    surfaceHex = item.optString("surface", "#17171A"),
                    accentHex = item.optString("accent", "#FFFFFF"),
                    font = item.optString("font", "padrao"),
                    decoration = item.optString("decoration", "pontos")
                )
            )
        }
        ThemeExtras(
            animated = obj.optBoolean("animated"),
            sound = obj.optBoolean("sound"),
            touch = obj.optBoolean("touch"),
            auto = obj.optBoolean("auto"),
            dayTheme = obj.optString("dayTheme", "branco"),
            nightTheme = obj.optString("nightTheme", "preto"),
            dayHour = obj.optInt("dayHour", 7).coerceIn(0, 23),
            nightHour = obj.optInt("nightHour", 19).coerceIn(0, 23),
            customThemes = custom.filter { it.id.isNotBlank() }
        )
    } catch (_: Exception) {
        ThemeExtras()
    }
}

private val THEME_COLOR_OPTIONS = listOf(
    "#000000", "#17171A", "#FFFFFF", "#F7F2E7", "#0A1220",
    "#0C1A10", "#2A1030", "#3A2410", "#F5EDE3", "#EEF7FD",
    "#22C55E", "#00B0FF", "#FF2E97", "#FF6D00", "#D4AF37",
    "#EC407A", "#8E5BD6", "#0E7C86", "#B5502A", "#E53935",
    "#1E88E5", "#66BB6A", "#F48FB1", "#7DD3FC"
)

private fun hexOf(colorInt: Int): String =
    String.format("#%06X", 0xFFFFFF and colorInt)

/** Extrai cores dominantes de uma foto, só no aparelho (v3.13). */
private fun themeSpecFromPhoto(
    context: Context, uri: Uri, label: String
): CustomThemeSpec? {
    return try {
        val input = context.contentResolver.openInputStream(uri)
            ?: return null
        val options = android.graphics.BitmapFactory.Options().apply {
            inSampleSize = 8
        }
        val bitmap = input.use {
            android.graphics.BitmapFactory.decodeStream(it, null, options)
        } ?: return null
        val buckets = mutableMapOf<Int, Int>()
        val stepX = (bitmap.width / 60).coerceAtLeast(1)
        val stepY = (bitmap.height / 60).coerceAtLeast(1)
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                val pixel = bitmap.getPixel(x, y)
                val key = android.graphics.Color.rgb(
                    android.graphics.Color.red(pixel) / 32 * 32,
                    android.graphics.Color.green(pixel) / 32 * 32,
                    android.graphics.Color.blue(pixel) / 32 * 32
                )
                buckets[key] = (buckets[key] ?: 0) + 1
                x += stepX
            }
            y += stepY
        }
        if (buckets.isEmpty()) return null
        val sorted = buckets.entries.sortedByDescending { it.value }
        val background = sorted.first().key
        fun saturation(c: Int): Int {
            val r = android.graphics.Color.red(c)
            val g = android.graphics.Color.green(c)
            val b = android.graphics.Color.blue(c)
            return maxOf(r, g, b) - minOf(r, g, b)
        }
        val colorful = sorted.map { it.key }
            .filter { saturation(it) > 60 }
        val primary = colorful.firstOrNull() ?: sorted
            .getOrNull(1)?.key ?: background
        val accent = colorful.firstOrNull { it != primary }
            ?: primary
        val bgLuminance = 0.299 * android.graphics.Color.red(background) +
            0.587 * android.graphics.Color.green(background) +
            0.114 * android.graphics.Color.blue(background)
        val surface = if (bgLuminance > 140) {
            android.graphics.Color.rgb(255, 255, 255)
        } else {
            android.graphics.Color.rgb(
                (android.graphics.Color.red(background) + 28)
                    .coerceAtMost(255),
                (android.graphics.Color.green(background) + 28)
                    .coerceAtMost(255),
                (android.graphics.Color.blue(background) + 28)
                    .coerceAtMost(255)
            )
        }
        CustomThemeSpec(
            id = "meu_" + System.currentTimeMillis(),
            label = label,
            backgroundHex = hexOf(background),
            primaryHex = hexOf(primary),
            surfaceHex = hexOf(surface),
            accentHex = hexOf(accent),
            decoration = "pontos"
        )
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun ThemeExtrasSection(
    extras: ThemeExtras,
    onChange: (ThemeExtras) -> Unit,
    currentThemeId: String,
    onUseTheme: (String) -> Unit
) {
    val context = LocalContext.current
    val allDefs = CHAT_THEMES +
        extras.customThemes.map { customThemeDef(it) }

    @Composable
    fun ToggleRow(
        label: String, checked: Boolean,
        onChecked: (Boolean) -> Unit
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold, fontSize = 16.sp
                ),
                modifier = Modifier.weight(1f)
            )
            Switch(checked = checked, onCheckedChange = onChecked)
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        )
    }

    Spacer(Modifier.height(8.dp))
    Text(
        "Funções dos temas",
        style = MaterialTheme.typography.titleMedium
    )
    Spacer(Modifier.height(4.dp))
    ToggleRow("Fundo animado", extras.animated) {
        onChange(extras.copy(animated = it))
    }
    ToggleRow("Som do tema", extras.sound) {
        onChange(extras.copy(sound = it))
    }
    ToggleRow("Efeito ao tocar", extras.touch) {
        onChange(extras.copy(touch = it))
    }
    ToggleRow("Troca automática dia/noite", extras.auto) {
        onChange(extras.copy(auto = it))
    }
    if (extras.auto) {
        @Composable
        fun ThemePickerRow(
            label: String, themeId: String,
            onPick: (String) -> Unit
        ) {
            var open by remember { mutableStateOf(false) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .clickable { open = true }
                    .padding(horizontal = 6.dp, vertical = 11.dp)
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    allDefs.firstOrNull { it.id == themeId }?.label
                        ?: themeId,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(
                expanded = open, onDismissRequest = { open = false }
            ) {
                allDefs.forEach { def ->
                    DropdownMenuItem(
                        text = { Text(def.label) },
                        onClick = { open = false; onPick(def.id) }
                    )
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline
                    .copy(alpha = 0.35f)
            )
        }

        @Composable
        fun HourRow(
            label: String, hour: Int, onHour: (Int) -> Unit
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onHour((hour + 23) % 24) }) {
                    Text("−", style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    String.format("%02d:00", hour),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold
                    )
                )
                IconButton(onClick = { onHour((hour + 1) % 24) }) {
                    Icon(Icons.Filled.Add, contentDescription = "Mais")
                }
            }
        }
        ThemePickerRow("Tema do dia", extras.dayTheme) {
            onChange(extras.copy(dayTheme = it))
        }
        HourRow("Começa o dia", extras.dayHour) {
            onChange(extras.copy(dayHour = it))
        }
        ThemePickerRow("Tema da noite", extras.nightTheme) {
            onChange(extras.copy(nightTheme = it))
        }
        HourRow("Começa a noite", extras.nightHour) {
            onChange(extras.copy(nightHour = it))
        }
    }

    // Criar tema / tema de uma foto / editar e apagar os dele.
    var editing by remember { mutableStateOf<CustomThemeSpec?>(null) }
    var creating by remember { mutableStateOf(false) }
    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val label = "Tema da foto " +
                (extras.customThemes.count {
                    it.label.startsWith("Tema da foto")
                } + 1)
            val spec = themeSpecFromPhoto(context, uri, label)
            if (spec != null) {
                onChange(
                    extras.copy(
                        customThemes = extras.customThemes + spec
                    )
                )
                onUseTheme(spec.id)
                Toast.makeText(
                    context, "Tema criado da foto: ${spec.label}",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    context, "Não consegui ler as cores dessa foto.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
            onClick = { creating = true },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Filled.Add, contentDescription = null,
                modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Criar meu tema")
        }
        OutlinedButton(
            onClick = { photoLauncher.launch("image/*") },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Filled.PhotoLibrary, contentDescription = null,
                modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Tema de uma foto")
        }
    }
    if (extras.customThemes.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        extras.customThemes.forEach { spec ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Text(
                    spec.label,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { editing = spec }) {
                    Icon(Icons.Filled.Edit, contentDescription = "Editar tema")
                }
                IconButton(onClick = {
                    onChange(
                        extras.copy(
                            customThemes = extras.customThemes
                                .filter { it.id != spec.id }
                        )
                    )
                    if (currentThemeId == spec.id) onUseTheme("preto")
                }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Apagar tema")
                }
            }
        }
    }
    val editorSpec = editing ?: if (creating) {
        remember {
            CustomThemeSpec(
                id = "meu_" + System.currentTimeMillis(),
                label = "Meu tema",
                backgroundHex = "#101018",
                primaryHex = "#7C6CF0",
                surfaceHex = "#1D1D2B",
                accentHex = "#2DD4BF"
            )
        }
    } else null
    if (editorSpec != null) {
        ThemeEditorDialog(
            initial = editorSpec,
            onDismiss = { editing = null; creating = false },
            onSave = { spec ->
                val exists = extras.customThemes.any { it.id == spec.id }
                onChange(
                    extras.copy(
                        customThemes = if (exists) {
                            extras.customThemes.map {
                                if (it.id == spec.id) spec else it
                            }
                        } else {
                            extras.customThemes + spec
                        }
                    )
                )
                editing = null
                creating = false
                onUseTheme(spec.id)
            }
        )
    }
}

@Composable
private fun ThemeEditorDialog(
    initial: CustomThemeSpec,
    onDismiss: () -> Unit,
    onSave: (CustomThemeSpec) -> Unit
) {
    var label by remember(initial.id) { mutableStateOf(initial.label) }
    var bg by remember(initial.id) { mutableStateOf(initial.backgroundHex) }
    var primary by remember(initial.id) {
        mutableStateOf(initial.primaryHex)
    }
    var surface by remember(initial.id) {
        mutableStateOf(initial.surfaceHex)
    }
    var accent by remember(initial.id) {
        mutableStateOf(initial.accentHex)
    }
    var font by remember(initial.id) { mutableStateOf(initial.font) }
    var decoration by remember(initial.id) {
        mutableStateOf(initial.decoration)
    }
    var colorTarget by remember { mutableStateOf("fundo") }

    @Composable
    fun TargetChip(id: String, text: String, hex: String) {
        val selected = colorTarget == id
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(
                    if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant
                )
                .clickable { colorTarget = id }
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Box(
                Modifier.size(16.dp).clip(CircleShape)
                    .background(
                        try {
                            Color(android.graphics.Color.parseColor(hex))
                        } catch (_: Exception) {
                            Color.Gray
                        }
                    )
                    .border(1.dp, MaterialTheme.colorScheme.outline,
                        CircleShape)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Meu tema") },
        text = {
            Column(
                Modifier.heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Nome do tema") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TargetChip("fundo", "Fundo", bg)
                    TargetChip("balao", "Balão", primary)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TargetChip("superficie", "Blocos", surface)
                    TargetChip("destaque", "Destaque", accent)
                }
                Spacer(Modifier.height(12.dp))
                THEME_COLOR_OPTIONS.chunked(6).forEach { rowColors ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowColors.forEach { hex ->
                            Box(
                                Modifier.size(34.dp).clip(CircleShape)
                                    .background(
                                        Color(
                                            android.graphics.Color
                                                .parseColor(hex)
                                        )
                                    )
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline,
                                        CircleShape
                                    )
                                    .clickable {
                                        when (colorTarget) {
                                            "fundo" -> bg = hex
                                            "balao" -> primary = hex
                                            "superficie" -> surface = hex
                                            else -> accent = hex
                                        }
                                    }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Fonte",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(
                        rememberScrollState()
                    )
                ) {
                    listOf(
                        "padrao" to "Padrão", "mono" to "Terminal",
                        "serifada" to "Elegante", "mao" to "De mão"
                    ).forEach { (id, text) ->
                        FilterChip(
                            selected = font == id,
                            onClick = { font = id },
                            label = { Text(text) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Desenho do fundo",
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(
                        rememberScrollState()
                    )
                ) {
                    listOf(
                        "pontos" to "Pontinhos", "estrelas" to "Estrelas",
                        "bolhas" to "Bolhas", "folhas" to "Folhas",
                        "chuva" to "Chuva", "brilhos" to "Brilhos",
                        "peixes" to "Peixes", "nenhuma" to "Nenhum"
                    ).forEach { (id, text) ->
                        FilterChip(
                            selected = decoration == id,
                            onClick = { decoration = id },
                            label = { Text(text) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            label = label.ifBlank { "Meu tema" },
                            backgroundHex = bg,
                            primaryHex = primary,
                            surfaceHex = surface,
                            accentHex = accent,
                            font = font,
                            decoration = decoration
                        )
                    )
                }
            ) { Text("Salvar tema") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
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
    val savedExtra = store.getExtra(provider.id)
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
                val saved = if (provider.needsKey) {
                    !savedKey.isNullOrBlank()
                } else {
                    true // sem chave: pronto para usar
                }
                val badgeText = when {
                    provider.needsKey ->
                        if (saved) "Chave salva" else "Sem chave"
                    else -> "Não precisa de chave"
                }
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
                        badgeText,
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
            if (provider.keyUrl.isNotBlank()) {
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
            }

            if (provider.needsKey) {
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
            }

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
                if (provider.needsKey) {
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
                }

                if (provider.needsKey && !savedKey.isNullOrBlank()) {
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

    Column(modifier = Modifier.fillMaxWidth()) {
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
private fun PromptsSection(
    quickPrompts: List<QuickPrompt>,
    onPromptsChange: (List<QuickPrompt>) -> Unit
) {
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    Text(
        "Atalhos que você cria (ex.: \"Resume isso\", \"Traduz para inglês\"). " +
            "Na conversa, eles ficam dentro do botão + (Prompts prontos).",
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


/**
 * Configurações -> Voz (v2.0): escolher a voz do Gemini usada para ouvir
 * as mensagens e na chamada ao vivo. Toque numa voz para escolher; no
 * play, ouve uma prévia. Sem chave do Gemini, vale a voz do aparelho.
 * Padrão sem bloco, igual ao resto das Configurações.
 */
@Composable
private fun VoiceSettingsSection(
    geminiVoice: String,
    onGeminiVoiceChange: (String) -> Unit,
    onPreviewVoice: (String, () -> Unit) -> Unit,
    callAttendant: String = "gemini_live",
    onCallAttendantChange: (String) -> Unit = {}
) {
    var previewing by remember { mutableStateOf<String?>(null) }
    // Quem atende a chamada (v3.23): escolha dele, visível.
    Text(
        "Quem atende a chamada",
        style = MaterialTheme.typography.bodyLarge.copy(
            fontWeight = FontWeight.SemiBold
        )
    )
    Spacer(Modifier.height(4.dp))
    listOf(
        "gemini_live" to
            ("Voz ao vivo do Gemini" to
                "Rápida, feita para ligação. Precisa da " +
                    "chave do Gemini salva; o texto continua " +
                    "no provedor que você escolheu."),
        "chosen_model" to
            ("Modelo escolhido" to
                "Quem atende é o provedor e o modelo da " +
                    "tela. Modelo de texto pode demorar " +
                    "mais para responder na ligação.")
    ).forEach { (id, labelDesc) ->
        val selected = id == callAttendant
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCallAttendantChange(id) }
                .padding(horizontal = 2.dp, vertical = 9.dp)
        ) {
            Icon(
                Icons.Filled.Phone,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    labelDesc.first,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (selected) {
                            FontWeight.Bold
                        } else {
                            FontWeight.SemiBold
                        },
                        fontSize = 17.sp
                    )
                )
                Text(
                    labelDesc.second,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme
                        .colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = "Escolha atual",
                    tint = Color(0xFF4ADE80),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline
                .copy(alpha = 0.35f)
        )
    }
    Spacer(Modifier.height(12.dp))
    Text(
        "Voz do Gemini para ouvir as mensagens e para a chamada de voz.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(8.dp))
    GEMINI_VOICES.forEach { (name, description) ->
        val selected = name == geminiVoice
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onGeminiVoiceChange(name) }
                .padding(horizontal = 2.dp, vertical = 9.dp)
        ) {
            Icon(
                Icons.Filled.VolumeUp,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (selected) FontWeight.Bold
                        else FontWeight.SemiBold,
                        fontSize = 17.sp
                    )
                )
                Text(
                    description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = "Voz escolhida",
                    tint = Color(0xFF4ADE80),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            IconButton(
                onClick = {
                    if (previewing == null) {
                        previewing = name
                        onPreviewVoice(name) { previewing = null }
                    }
                },
                modifier = Modifier.size(40.dp)
            ) {
                if (previewing == name) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(19.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = "Ouvir prévia da voz $name",
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    }
}

/**
 * Configurações -> Projetos futuros -> Ideias (v2.0): sugestões guardadas
 * para depois, ainda NÃO implementadas nos três pontinhos da mensagem.
 */
@Composable
private fun FutureIdeasSection() {
    val ideas = listOf(
        "Compartilhar mensagem" to
            "Mandar a mensagem para outro aplicativo, direto dos três pontinhos.",
        "Traduzir" to "Traduzir aquela mensagem para outro idioma.",
        "Resumir" to "Um resumo curto de uma mensagem longa.",
        "Explicar" to "A IA explica o que aquela mensagem quis dizer.",
        "Continuar escrevendo" to
            "A IA continua escrevendo a partir daquela mensagem.",
        "Fixar mensagem" to "Deixar a mensagem fixada no topo da conversa.",
        "Salvar como prompt" to
            "Transformar a mensagem num prompt pronto, para usar de novo.",
        "Adicionar à memória" to
            "Guardar aquela mensagem na memória do Cérebro."
    )
    Text(
        "Ideias guardadas para os três pontinhos das mensagens, para fazer depois.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(8.dp))
    ideas.forEach { (title, description) ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 11.dp)
        ) {
            Icon(
                Icons.Filled.Lightbulb,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold, fontSize = 17.sp
                    )
                )
                Text(
                    description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    }
}


// ---- Notebook (v3.8): conectar no notebook dele ----

/**
 * Página "Notebook": endereço + código de 6 dígitos do
 * programinha no notebook, conectar (ele aceita lá na
 * primeira vez), estado, desconectar e revogar. Mesmo
 * padrão compacto das Configurações, sem bloco.
 */
@Composable
private fun TvSection(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf(TvControl.host(context)) }
    var code by remember { mutableStateOf("") }
    var paired by remember {
        mutableStateOf(TvControl.isPaired(context))
    }
    var found by remember {
        mutableStateOf<List<TvControl.FoundTv>>(emptyList())
    }
    var statusText by remember {
        mutableStateOf(
            if (paired) {
                "Pareada pela rota " +
                    TvControl.routeLabel(context) + ". " +
                    "Conectada" + TvControl.tvName(context)
                    .takeIf { it.isNotBlank() }
                    ?.let { " em $it" }.orEmpty() +
                    " ($host)."
            } else if (host.isNotBlank()) {
                "Endereço salvo ($host), falta parear."
            } else {
                "Não conectada ainda."
            }
        )
    }
    var busy by remember { mutableStateOf(false) }
    var pairing by remember { mutableStateOf(false) }

    // Controle remoto visual igual ao do repositório
    // teclado, em tela cheia e compacto (v3.17):
    // só o controle na tela, cabendo inteiro sem
    // rolar. Mesmas ferramentas tv_*; nada removido.
    val remoteEnabled = paired && !busy
    fun tvSend(
        name: String,
        args: org.json.JSONObject =
            org.json.JSONObject()
    ) {
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                TvControl.execute(context, name, args)
            }
            busy = false
            statusText = result.optString("mensagem")
                .ifBlank {
                    result.optString("erro").ifBlank {
                        "A TV não respondeu."
                    }
                }
        }
    }
    fun tvKey(tecla: String) = tvSend(
        "tv_tecla",
        org.json.JSONObject().put("tecla", tecla)
    )
    // Cores do controle do teclado.
    val tvInk = Color.White
    val tvMuted = Color(0xFFA7AEBA)
    val tvBtnBg = Color(0xFF26282E)
    val tvPanelBg = Color(0xFF1B1C20)
    val tvAccent = Color(0xFF7FD4FF)
    var showOptions by remember { mutableStateOf(!paired) }
    var showExtra by remember { mutableStateOf(false) }

    @Composable
    fun TvBtn(
        label: String,
        modifier: Modifier = Modifier,
        heightDp: Int = 46,
        bg: Color = tvBtnBg,
        fg: Color = tvInk,
        radiusDp: Int = 14,
        fontSp: Int = 15,
        onClick: () -> Unit
    ) {
        Button(
            onClick = onClick,
            enabled = remoteEnabled,
            modifier = modifier.height(heightDp.dp),
            shape = RoundedCornerShape(radiusDp.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = bg,
                contentColor = fg,
                disabledContainerColor = bg.copy(alpha = 0.45f),
                disabledContentColor = fg.copy(alpha = 0.45f)
            ),
            contentPadding = androidx.compose.foundation.layout
                .PaddingValues(horizontal = 4.dp, vertical = 0.dp)
        ) {
            Text(label, maxLines = 1, fontSize = fontSp.sp)
        }
    }
    @Composable
    fun TvIconBtn(
        icon: ImageVector,
        description: String,
        modifier: Modifier = Modifier,
        heightDp: Int = 46,
        bg: Color = tvBtnBg,
        fg: Color = tvInk,
        radiusDp: Int = 14,
        onClick: () -> Unit
    ) {
        Button(
            onClick = onClick,
            enabled = remoteEnabled,
            modifier = modifier.height(heightDp.dp),
            shape = RoundedCornerShape(radiusDp.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = bg,
                contentColor = fg,
                disabledContainerColor = bg.copy(alpha = 0.45f),
                disabledContentColor = fg.copy(alpha = 0.45f)
            ),
            contentPadding = androidx.compose.foundation.layout
                .PaddingValues(horizontal = 4.dp, vertical = 0.dp)
        ) {
            Icon(icon, contentDescription = description,
                modifier = Modifier.size(24.dp))
        }
    }
    @Composable
    fun TvRow(content: @Composable RowScope.() -> Unit) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) { content() }
        Spacer(Modifier.height(6.dp))
    }

    Box(Modifier.fillMaxSize()) {
    BoxWithConstraints(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // Escala proporcional à altura (e largura)
        // disponível: o desenho tem ~830dp de altura
        // (~934dp com o painel extra aberto) e 340dp
        // de largura; encolhe pra caber inteiro.
        val designHeight = if (showExtra) 934f else 830f
        val scale = minOf(
            1f,
            maxHeight.value / designHeight,
            maxWidth.value / 352f
        ).coerceAtLeast(0.5f)
        val baseDensity = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(
                baseDensity.density * scale,
                baseDensity.fontScale
            )
        ) {
    Column(
        Modifier.width(340.dp)
            .background(tvPanelBg, RoundedCornerShape(20.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        // Topo: menu | PHILIPS / AMBILIGHT | power vermelho.
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TvIconBtn(
                Icons.Filled.Menu, "Opções do controle",
                Modifier.size(52.dp), heightDp = 52,
                bg = Color.Transparent
            ) { showOptions = !showOptions }
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("PHILIPS", color = tvInk, fontSize = 20.sp,
                    fontWeight = FontWeight.Bold)
                Text("AMBILIGHT", color = tvAccent, fontSize = 13.sp,
                    fontWeight = FontWeight.Bold)
            }
            TvIconBtn(
                Icons.Filled.PowerSettingsNew, "Ligar/Desligar",
                Modifier.size(52.dp), heightDp = 52,
                fg = Color(0xFFFF5252), radiusDp = 26
            ) {
                tvSend(
                    "tv_ligar_desligar",
                    org.json.JSONObject().put("acao", "alternar")
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        // Fonte, play/pause, pesquisar, configurações da TV.
        TvRow {
            TvIconBtn(Icons.Filled.Input, "Fonte",
                Modifier.weight(1f)) {
                tvSend(
                    "tv_entrada",
                    org.json.JSONObject().put("entrada", "entradas")
                )
            }
            TvIconBtn(Icons.Filled.PlayArrow, "Play/Pause",
                Modifier.weight(1f)) { tvKey("play_pause") }
            TvIconBtn(Icons.Filled.Search, "Pesquisar",
                Modifier.weight(1f), fg = tvAccent) {
                tvKey("pesquisar")
            }
            TvIconBtn(Icons.Filled.Settings, "Configurações da TV",
                Modifier.weight(1f)) { tvKey("configuracoes") }
        }
        // Barrinhas coloridas, como no teclado. O Chat ainda
        // não tem essas teclas: tocar só avisa, sem mandar nada.
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                Color(0xFFE53935), Color(0xFF43A047),
                Color(0xFFFDD835), Color(0xFF1E88E5)
            ).forEach { barColor ->
                Box(
                    Modifier.weight(1f).height(24.dp)
                        .background(barColor, RoundedCornerShape(8.dp))
                        .clickable(enabled = remoteEnabled) {
                            statusText = "Os botões coloridos ainda " +
                                "não funcionam no Chat."
                        }
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        // Atalhos brancos grandes, 2 por fileira.
        TvRow {
            TvBtn("NETFLIX", Modifier.weight(1f), heightDp = 56,
                bg = Color.White, fg = Color(0xFFE50914),
                radiusDp = 12, fontSp = 17) {
                tvSend("tv_abrir_aplicativo",
                    org.json.JSONObject().put("aplicativo", "Netflix"))
            }
            TvBtn("YouTube", Modifier.weight(1f), heightDp = 56,
                bg = Color.White, fg = Color(0xFF202124),
                radiusDp = 12, fontSp = 17) {
                tvSend("tv_abrir_aplicativo",
                    org.json.JSONObject().put("aplicativo", "YouTube"))
            }
        }
        TvRow {
            TvBtn("prime video", Modifier.weight(1f), heightDp = 56,
                bg = Color.White, fg = Color(0xFF00A8E1),
                radiusDp = 12, fontSp = 17) {
                tvSend("tv_abrir_aplicativo",
                    org.json.JSONObject()
                        .put("aplicativo", "Prime Video"))
            }
            TvIconBtn(Icons.Filled.Apps, "Menu de aplicativos",
                Modifier.weight(1f), heightDp = 56,
                bg = Color.White, fg = Color(0xFF202124),
                radiusDp = 12) { tvKey("menu") }
        }
        // Balancins verticais: volume e canal, 123 no centro.
        @Composable
        fun Rocker(
            modifier: Modifier = Modifier,
            upLabel: String, midIcon: ImageVector,
            midDescription: String, downLabel: String,
            onUp: () -> Unit, onMid: () -> Unit,
            onDown: () -> Unit
        ) {
            Column(
                modifier.height(132.dp)
                    .background(tvBtnBg, RoundedCornerShape(18.dp))
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TvBtn(upLabel, Modifier.fillMaxWidth().weight(1f),
                    heightDp = 40, bg = Color.Transparent,
                    fontSp = 22, onClick = onUp)
                TvIconBtn(midIcon, midDescription,
                    Modifier.fillMaxWidth().weight(1f),
                    heightDp = 40, bg = Color.Transparent,
                    fg = tvMuted, onClick = onMid)
                TvBtn(downLabel, Modifier.fillMaxWidth().weight(1f),
                    heightDp = 40, bg = Color.Transparent,
                    fontSp = 22, onClick = onDown)
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Rocker(
                Modifier.weight(1f),
                "+", Icons.Filled.VolumeOff, "Mudo", "−",
                onUp = {
                    tvSend("tv_volume",
                        org.json.JSONObject().put("acao", "subir"))
                },
                onMid = {
                    tvSend("tv_volume",
                        org.json.JSONObject().put("acao", "mudo"))
                },
                onDown = {
                    tvSend("tv_volume",
                        org.json.JSONObject().put("acao", "descer"))
                }
            )
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TvBtn("123", Modifier.size(76.dp), heightDp = 76,
                    radiusDp = 38, fontSp = 17) {
                    showExtra = !showExtra
                }
                Spacer(Modifier.height(4.dp))
                TvIconBtn(Icons.Filled.Pause, "Play/Pause",
                    Modifier.size(width = 64.dp, height = 48.dp),
                    heightDp = 48, bg = Color.Transparent) {
                    tvKey("play_pause")
                }
            }
            Rocker(
                Modifier.weight(1f),
                "+", Icons.Filled.FormatListBulleted,
                "Informações / lista", "−",
                onUp = { tvKey("canal_mais") },
                onMid = { tvKey("info") },
                onDown = { tvKey("canal_menos") }
            )
        }
        Spacer(Modifier.height(6.dp))
        if (showExtra) {
            // O que já existia no Chat e não cabe no desenho do
            // teclado: Globoplay e entradas HDMI.
            TvRow {
                TvBtn("Globoplay", Modifier.weight(1f),
                    heightDp = 46, bg = Color.White,
                    fg = Color(0xFF202124), radiusDp = 12) {
                    tvSend("tv_abrir_aplicativo",
                        org.json.JSONObject()
                            .put("aplicativo", "Globoplay"))
                }
            }
            TvRow {
                listOf("hdmi1", "hdmi2", "hdmi3", "hdmi4")
                    .forEach { entrada ->
                        TvBtn(entrada.uppercase(),
                            Modifier.weight(1f)) {
                            tvSend("tv_entrada",
                                org.json.JSONObject()
                                    .put("entrada", entrada))
                        }
                    }
            }
        }
        // Voltar / TV-EXIT / Home.
        TvRow {
            TvIconBtn(Icons.AutoMirrored.Filled.ArrowBack, "Voltar",
                Modifier.weight(1f)) { tvKey("voltar") }
            TvBtn("TV / EXIT", Modifier.weight(1f),
                fontSp = 14) { tvKey("voltar") }
            TvIconBtn(Icons.Filled.Home, "Home",
                Modifier.weight(1f)) { tvKey("home") }
        }
        // Direcional em losango com OK circular no centro,
        // cantos TV GUIDE / MENU / OPTIONS / CC.
        Box(
            Modifier.fillMaxWidth().height(252.dp)
                .background(tvPanelBg, RoundedCornerShape(20.dp))
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = minOf(size.width, size.height) * 0.44f
                val diamond = androidx.compose.ui.graphics.Path()
                    .apply {
                        moveTo(cx, cy - r)
                        lineTo(cx + r, cy)
                        lineTo(cx, cy + r)
                        lineTo(cx - r, cy)
                        close()
                    }
                drawPath(diamond, Color(0xFF26282E))
                drawPath(
                    diamond, Color(0xFF3A3D44),
                    style = androidx.compose.ui.graphics.drawscope
                        .Stroke(width = 1.dp.toPx())
                )
            }
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    Box(Modifier.weight(1f).fillMaxHeight()
                        .clickable(enabled = remoteEnabled) {
                            tvKey("guia")
                        }) {
                        Text("TV GUIDE", color = tvMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(10.dp))
                    }
                    Box(Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center) {
                        TvIconBtn(Icons.Filled.KeyboardArrowUp,
                            "Cima", Modifier.size(56.dp),
                            heightDp = 56, bg = Color.Transparent) {
                            tvKey("cima")
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight()
                        .clickable(enabled = remoteEnabled) {
                            tvKey("menu")
                        }) {
                        Text("MENU", color = tvMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(
                                Alignment.TopEnd).padding(10.dp))
                    }
                }
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    Box(Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center) {
                        TvIconBtn(Icons.Filled.KeyboardArrowLeft,
                            "Esquerda", Modifier.size(56.dp),
                            heightDp = 56, bg = Color.Transparent) {
                            tvKey("esquerda")
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center) {
                        TvBtn("OK", Modifier.size(64.dp),
                            heightDp = 64, bg = Color(0xFF33363E),
                            radiusDp = 32, fontSp = 17) {
                            tvKey("ok")
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center) {
                        TvIconBtn(Icons.Filled.KeyboardArrowRight,
                            "Direita", Modifier.size(56.dp),
                            heightDp = 56, bg = Color.Transparent) {
                            tvKey("direita")
                        }
                    }
                }
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    Box(Modifier.weight(1f).fillMaxHeight()
                        .clickable(enabled = remoteEnabled) {
                            tvKey("menu")
                        }) {
                        Text("OPTIONS", color = tvMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(
                                Alignment.BottomStart).padding(10.dp))
                    }
                    Box(Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center) {
                        TvIconBtn(Icons.Filled.KeyboardArrowDown,
                            "Baixo", Modifier.size(56.dp),
                            heightDp = 56, bg = Color.Transparent) {
                            tvKey("baixo")
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxHeight()
                        .clickable(enabled = remoteEnabled) {
                            tvKey("info")
                        }) {
                        Text("CC", color = tvMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(
                                Alignment.BottomEnd).padding(10.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        // Mídia: anterior, pause, teclado (abre o painel extra),
        // play, próxima.
        TvRow {
            TvIconBtn(Icons.Filled.SkipPrevious, "Anterior",
                Modifier.weight(1f)) { tvKey("anterior") }
            TvIconBtn(Icons.Filled.Pause, "Pause",
                Modifier.weight(1f)) { tvKey("pause") }
            TvIconBtn(Icons.Filled.Keyboard,
                "Entradas HDMI e Globoplay",
                Modifier.weight(1f),
                fg = if (showExtra) tvAccent else tvInk) {
                showExtra = !showExtra
            }
            TvIconBtn(Icons.Filled.PlayArrow, "Play",
                Modifier.weight(1f)) { tvKey("play") }
            TvIconBtn(Icons.Filled.SkipNext, "Próxima",
                Modifier.weight(1f)) { tvKey("proximo") }
        }
        // Rodapé igual ao teclado.
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("PHILIPS", color = tvInk, fontSize = 15.sp,
                fontWeight = FontWeight.Bold)
            Text(
                "●  " + if (paired) {
                    "Pareada" + TvControl.tvName(context)
                        .takeIf { it.isNotBlank() }
                        ?.let { " · $it" }.orEmpty() +
                        if (host.isNotBlank()) " · $host" else ""
                } else {
                    "Não pareada"
                } + "  ●",
                color = tvAccent, fontSize = 11.sp
            )
            Text(
                statusText,
                color = tvMuted, fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
        }
    }
    if (showOptions || !paired) {
    // Opções por cima da parte de baixo do controle,
    // roláveis; o controle continua inteiro atrás.
    Surface(
        modifier = Modifier.align(Alignment.BottomCenter)
            .fillMaxWidth().fillMaxHeight(0.58f),
        color = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(
            topStart = 18.dp, topEnd = 18.dp
        )
    ) {
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text("Voltar")
        }
        Spacer(Modifier.weight(1f))
        if (paired) {
            TextButton(onClick = { showOptions = false }) {
                Text("Fechar opções")
            }
        }
    }
    Text(
        statusText,
        style = MaterialTheme.typography.bodyLarge.copy(
            fontWeight = FontWeight.SemiBold
        )
    )
    if (!paired) {
        Spacer(Modifier.height(4.dp))
        Text(
            "Pareie a TV abaixo para usar o controle.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    Spacer(Modifier.height(10.dp))
    Button(
        onClick = {
            busy = true
            statusText = "Procurando a TV na rede..."
            scope.launch {
                val list = withContext(Dispatchers.IO) {
                    TvControl.discover(context)
                }
                busy = false
                found = list
                statusText = if (list.isEmpty()) {
                    "Não achei a TV. Ela precisa estar " +
                        "ligada e no mesmo Wi-Fi do celular."
                } else {
                    "Achei ${list.size} TV(s). Toque numa " +
                        "para parear."
                }
            }
        },
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    ) {
        Text("Procurar TV na rede")
    }
    found.forEach { tv ->
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                host = tv.host
                TvControl.saveAddress(context, tv.host, tv.name)
                statusText = "TV escolhida: ${tv.name} " +
                    "(${tv.host}). Toque em Parear."
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
        ) {
            Text("${tv.name} · ${tv.host}")
        }
    }
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = host,
        onValueChange = { host = it.trim() },
        label = {
            Text("Endereço da TV (ex.: 192.168.0.20)")
        },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(13.dp)
    )
    Spacer(Modifier.height(8.dp))
    Button(
        onClick = {
            busy = true
            statusText = "Pedindo pareamento... a TV vai " +
                "mostrar um código."
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    TvControl.startPairing(context, host)
                }
                busy = false
                pairing = result.optBoolean("ok", false)
                statusText = result.optString("mensagem")
                    .ifBlank {
                        result.optString("erro").ifBlank {
                            "Não consegui parear."
                        }
                    }
            }
        },
        enabled = !busy && host.isNotBlank(),
        modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    ) {
        Text(if (paired) "Parear de novo" else "Parear")
    }
    if (pairing) {
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = code,
            onValueChange = {
                code = it.filter { c -> c.isLetterOrDigit() }
                    .uppercase().take(6)
            },
            label = { Text("Código/PIN que a TV mostra") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(13.dp)
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                busy = true
                scope.launch {
                    val result = withContext(Dispatchers.IO) {
                        TvControl.finishPairing(context, code)
                    }
                    busy = false
                    paired = TvControl.isPaired(context)
                    if (paired) {
                        pairing = false
                        code = ""
                    }
                    statusText = result.optString("mensagem")
                        .ifBlank {
                            result.optString("erro").ifBlank {
                                "Código não aceito."
                            }
                        }
                }
            },
            enabled = !busy && code.length in 3..6,
            modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
        ) {
            Text("Confirmar código/PIN")
        }
    }
    Spacer(Modifier.height(10.dp))
    OutlinedButton(
        onClick = {
            busy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    if (host.isNotBlank()) {
                        TvControl.saveAddress(context, host)
                    }
                    TvControl.execute(
                        context, "tv_status",
                        org.json.JSONObject()
                    )
                }
                busy = false
                statusText = result.optString("mensagem")
                    .ifBlank {
                        result.optString("erro").ifBlank {
                            "A TV não respondeu."
                        }
                    }
            }
        },
        enabled = !busy && host.isNotBlank(),
        modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    ) {
        Text("Testar conexão")
    }
    if (paired || host.isNotBlank()) {
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                TvControl.disconnect(context)
                paired = false
                pairing = false
                statusText = "Desconectada neste aparelho."
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
        ) {
            Text("Desconectar")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                TvControl.revoke(context)
                paired = false
                pairing = false
                host = ""
                found = emptyList()
                statusText = "Pareamento revogado neste " +
                    "aparelho. Para usar de novo, pareie " +
                    "outra vez."
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
        ) {
            Text("Revogar pareamento")
        }
    }
    Spacer(Modifier.height(8.dp))
    val clipboard = LocalClipboardManager.current
    OutlinedButton(
        onClick = {
            clipboard.setText(
                androidx.compose.ui.text.AnnotatedString(
                    TvControl.diagnostic(context)
                )
            )
            statusText = "Diagnóstico copiado. Cole na " +
                "conversa com o Trevor."
        },
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().height(36.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    ) {
        Text("Copiar diagnóstico")
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "Como conectar, uma vez só:\n" +
            "1. Ligue a TV Philips (sistema do Google) e " +
            "deixe no mesmo Wi-Fi do celular.\n" +
            "2. Toque em Procurar TV na rede e escolha a " +
            "sua TV (ou digite o endereço dela).\n" +
            "3. Toque em Parear: o aplicativo tenta o " +
            "Google TV e, se a TV não responder, a " +
            "Philips sozinho. A TV mostra um código " +
            "ou PIN; digite aqui rapidinho e " +
            "confirme.\n" +
            "Pronto: ela pode ligar/desligar, mexer no " +
            "volume, usar as setinhas/OK, abrir " +
            "aplicativos como YouTube e trocar a " +
            "entrada, quando você pedir na conversa ou " +
            "na chamada. Só rede local. Se a TV estiver " +
            "em descanso profundo e a rede dela " +
            "desligar, ela pode não acordar pelo " +
            "aplicativo.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    }
    }
    }
    }

}

@Composable
private fun NotebookSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf(Notebook.host(context)) }
    var port by remember {
        mutableStateOf(Notebook.port(context).toString())
    }
    var code by remember { mutableStateOf("") }
    var paired by remember {
        mutableStateOf(Notebook.isPaired(context))
    }
    var computer by remember {
        mutableStateOf(Notebook.computerName(context))
    }
    var statusText by remember {
        mutableStateOf(
            if (paired) {
                "Conectado" + if (computer.isNotBlank()) {
                    " em $computer"
                } else ""
            } else {
                "Não conectado ainda."
            }
        )
    }
    var busy by remember { mutableStateOf(false) }

    Text(
        statusText,
        style = MaterialTheme.typography.bodyLarge.copy(
            fontWeight = FontWeight.SemiBold
        )
    )
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = host,
        onValueChange = { host = it.trim() },
        label = { Text("Endereço do notebook (ex.: 192.168.0.10)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(13.dp)
    )
    Spacer(Modifier.height(10.dp))
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = port,
            onValueChange = {
                port = it.filter { c -> c.isDigit() }.take(5)
            },
            label = { Text("Porta") },
            singleLine = true,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(13.dp)
        )
        OutlinedTextField(
            value = code,
            onValueChange = {
                code = it.filter { c -> c.isDigit() }.take(6)
            },
            label = { Text("Código de 6 dígitos") },
            singleLine = true,
            modifier = Modifier.weight(1.4f),
            shape = RoundedCornerShape(13.dp)
        )
    }
    Spacer(Modifier.height(12.dp))
    Button(
        onClick = {
            busy = true
            statusText = "Conectando... aceite no notebook " +
                "quando ele perguntar."
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    Notebook.pair(
                        context, host,
                        port.toIntOrNull()
                            ?: Notebook.DEFAULT_PORT,
                        code
                    )
                }
                busy = false
                paired = Notebook.isPaired(context)
                computer = Notebook.computerName(context)
                statusText = if (result.optBoolean(
                        "ok", false
                    )
                ) {
                    code = ""
                    "Conectado" + if (computer.isNotBlank()) {
                        " em $computer"
                    } else {
                        ""
                    } + ". Agora ela pode mexer no " +
                        "notebook quando você pedir, na " +
                        "conversa e na chamada."
                } else {
                    result.optString("erro").ifBlank {
                        "Não consegui conectar. Confira o " +
                            "endereço, o código e se aceitou " +
                            "no notebook."
                    }
                }
            }
        },
        enabled = !busy && host.isNotBlank() &&
            code.length == 6,
        modifier = Modifier.fillMaxWidth().height(48.dp)
    ) {
        Text(if (paired) "Conectar de novo" else "Conectar")
    }
    Spacer(Modifier.height(10.dp))
    OutlinedButton(
        onClick = {
            busy = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    Notebook.saveAddress(
                        context, host,
                        port.toIntOrNull()
                            ?: Notebook.DEFAULT_PORT
                    )
                    Notebook.status(context)
                }
                busy = false
                statusText = if (result.optBoolean(
                        "ok", false
                    )
                ) {
                    val name = result.optString("computador")
                    "O notebook respondeu" +
                        if (name.isNotBlank()) {
                            " ($name)"
                        } else {
                            ""
                        } + if (paired) {
                            " e está conectado."
                        } else {
                            ", mas ainda falta parear com o " +
                                "código."
                        }
                } else {
                    result.optString("erro").ifBlank {
                        "O notebook não respondeu."
                    }
                }
            }
        },
        enabled = !busy && host.isNotBlank(),
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) {
        Text("Testar conexão")
    }
    if (paired) {
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                Notebook.disconnect(context)
                paired = false
                computer = ""
                statusText = "Desconectado neste aparelho. " +
                    "Para conectar de novo, use um código " +
                    "novo do programinha."
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Text("Desconectar")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                busy = true
                scope.launch {
                    withContext(Dispatchers.IO) {
                        Notebook.revoke(context)
                    }
                    busy = false
                    paired = false
                    computer = ""
                    statusText = "Acesso revogado no " +
                        "notebook e neste aparelho."
                }
            },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Text("Revogar acesso")
        }
    }
    Spacer(Modifier.height(16.dp))
    Text(
        "Como conectar, uma vez só:\n" +
            "1. No notebook, baixe o chat-notebook.zip da " +
            "página de atualizações do aplicativo " +
            "(github.com/Cysarnujon/Chat, em Releases), " +
            "extraia e abra o chat-notebook.bat.\n" +
            "2. A janela mostra o endereço e um código de " +
            "6 dígitos. Deixe a janela aberta.\n" +
            "3. Aqui, coloque o endereço e o código e " +
            "toque em Conectar.\n" +
            "4. No notebook, aceite o pedido (S). Pronto: " +
            "fica conectado, sem código nas próximas " +
            "vezes.\n" +
            "Celular e notebook precisam estar no mesmo " +
            "Wi-Fi. Fechar a janela no notebook para a " +
            "conexão na hora.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

// ---- Avisos (v1.9): explicações num lugar só ----

/**
 * Página "Avisos": reúne as explicações que antes ficavam espalhadas
 * pelas telas (pedido do usuário), incluindo "Modelos gratuitos do
 * Gemini", que saiu da lista de Configurações e veio para cá.
 */
@Composable
private fun AvisosSection(store: Store, keyVersion: Int) {
    @Composable
    fun Aviso(titulo: String, texto: String) {
        Text(
            titulo,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            texto,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        Spacer(Modifier.height(16.dp))
    }

    Aviso(
        "Responder citando arrumado (v3.23.2)",
        "Arrastar a mensagem dela para o lado, " +
            "para qualquer lado, agora cita de " +
            "verdade: o bloquinho Respondendo a " +
            "aparece acima da caixa, a citação vai " +
            "junto dentro do seu balão quando você " +
            "envia e ela recebe a referência do que " +
            "você está respondendo. Vale digitando " +
            "na conversa e também digitando durante " +
            "a chamada, na voz ao vivo e na chamada " +
            "comum, onde a citação antes se perdia " +
            "no envio. Nada mais foi removido."
    )
    Aviso(
        "Sem chips de sugestão (v3.23.1)",
        "A fileira de chips acima do campo de " +
            "mensagem (Continua, Resume isso, Explica " +
            "mais simples e os de foco de pesquisa) " +
            "saiu, a seu pedido. A conversa fica limpa, " +
            "só com as mensagens e a caixa de digitar. " +
            "O foco de pesquisa continua existindo: é " +
            "só pedir falando ou escrevendo (só vídeos, " +
            "comparar preços, notícias) que ela ajusta. " +
            "Nada mais foi removido: conversa, chamada, " +
            "agentes, TV, celular, notebook, memória e " +
            "a opção Quem atende a chamada continuam."
    )
    Aviso(
        "Quem atende a chamada é escolha sua (v3.23.0)",
        "A voz ao vivo do Gemini voltou a atender a " +
            "chamada, agora como escolha sua, sem ficar " +
            "escondida: em Configurações, Voz, Quem " +
            "atende a chamada, você escolhe entre voz ao " +
            "vivo do Gemini (rápida, com a chave do " +
            "Gemini salva) e modelo escolhido (quem " +
            "atende é o provedor e o modelo da tela). O " +
            "padrão é a voz ao vivo do Gemini. A tela da " +
            "chamada mostra quem está atendendo de " +
            "verdade, mesmo com outro provedor no texto. " +
            "Sem chave do Gemini salva, quem atende é o " +
            "modelo escolhido e ela avisa o motivo. " +
            "Trocar a opção durante a chamada troca quem " +
            "atende mantendo a conversa e o modo. Nada " +
            "foi removido: instrução curta, espera você " +
            "terminar, desligar falando, histórico na " +
            "chamada, erro no Não consegui, volume no " +
            "seu botão, organizador pausando na chamada " +
            "e todos os controles continuam."
    )
    Aviso(
        "Organizador de tópicos arrumado (v3.22.1)",
        "O organizador de tópicos agora roda um por vez, " +
            "com estado guardado: perguntar \"já organizou?\" " +
            "só consulta e responde o estado real (rodando " +
            "desde quando, terminou, falhou e por quê, " +
            "quantas mensagens faltam), sem lançar a " +
            "organização de novo. Ele pausa durante a " +
            "chamada para não disputar o provedor com a " +
            "ligação e continua depois que você desliga. " +
            "Se falhar ou o modelo responder fora do " +
            "formato, o erro aparece na conversa e entra " +
            "no Não consegui, com espera antes de tentar " +
            "de novo em vez de redisparar a cada mensagem. " +
            "Quando termina, avisa na conversa. Na chamada " +
            "comum, limite do provedor (429) agora troca " +
            "automaticamente para o próximo provedor " +
            "pronto, igual à conversa por texto, com o " +
            "status mostrando quem está respondendo; cada " +
            "resposta tem teto de espera e o turno inteiro " +
            "tem teto de tempo, com o erro aparecendo com " +
            "a causa. Nada foi removido: tópicos, chamada, " +
            "celular, TV, notebook, pesquisa, memória, " +
            "agentes e modos continuam."
    )
    Aviso(
        "Chamada simplificada (v3.22.0)",
        "Quem atende a chamada agora é o provedor e o " +
            "modelo que você escolheu: Gemini escolhido usa " +
            "a voz ao vivo do Gemini; outro provedor atende " +
            "pelo reconhecedor do celular, com o modelo dele, " +
            "as ferramentas e a voz do aparelho, sem forçar " +
            "Gemini escondido. Trocar de provedor ou de modelo " +
            "ao vivo durante a chamada troca quem atende. A " +
            "instrução ficou curta e sem repetição, e só o " +
            "modelo interpreta: modos, pesquisa, mídia, " +
            "atualização, e-mail e catálogo de comandos " +
            "passaram a ser ferramentas dele, sem detector de " +
            "palavra executando em paralelo. Ela espera você " +
            "terminar de falar, sua fala inteira entra na " +
            "conversa sem duplicar, desligar falando é direto " +
            "sem confirmação extra, e a chamada recebe o " +
            "histórico recente da conversa aberta. Erro de " +
            "conexão, provedor, pesquisa ou voz aparece com a " +
            "causa real e entra no Não consegui com o detalhe. " +
            "O volume voltou ao nível normal, sem ganho " +
            "artificial nem volume forçado no máximo: quem " +
            "manda é o botão do celular. Interromper falando " +
            "normal ficou mais fácil, com proteção contra ela " +
            "se responder pelo eco. Nada do que já existia foi " +
            "removido: celular, TV, notebook, pesquisa, " +
            "memória, agentes, Equipe, grupos, modos e listas " +
            "4 e 6 continuam."
    )
    Aviso(
        "Avatar de cada agente, grupos e mais agentes (v3.21.0)",
        "Cada agente agora tem seu avatar: na Equipe, " +
            "na conversa com ele, no grupo e no seletor " +
            "de agentes. Eles nascem com os avatares da " +
            "galeria do Espaço dos Três Muses (Pikachu, " +
            "Agumon e evoluções, Suezo, Jibak, Inuyasha, " +
            "Appa, raposinha e dragão sombrio). Para " +
            "trocar, toque no lápis do agente: outro " +
            "pronto, imagem da galeria do celular ou " +
            "gerar pelo Pollinations (grátis, sem chave; " +
            "uma imagem por vez, ~45s entre elas, com " +
            "logozinha no canto). Você também pode pedir " +
            "pra ela gerar falando ou escrevendo. A " +
            "conversa com um agente abre igual à conversa " +
            "principal, com balões e avatar. Dá para criar " +
            "vários grupos seus de agentes, com nome e os " +
            "agentes que você quiser, cada grupo com sua " +
            "conversa; o grupo geral continua. Equipe, " +
            "Grupos e Tópicos agora ficam na barra " +
            "lateral, onde aparecem as conversas, fora " +
            "das Configurações. E entraram agentes para " +
            "cada coisa: Celular, TV, Notebook, Pesquisa, " +
            "Memória, Tópicos, Chamada, Arquivos e " +
            "Rotina, junto dos que já tinha (Conversa, " +
            "Código, Escrita, Análise e Estudos). Ela pode " +
            "chamar qualquer um deles na equipe e você " +
            "pode conversar direto com cada um. Os agentes " +
            "de Celular, TV, Notebook e Chamada orientam " +
            "e conferem; quem executa continua sendo a " +
            "assistente principal. Nada do que já existia " +
            "foi removido."
    )
    Aviso(
        "Iniciativa, Equipe, Tópicos e mais (v3.20.0)",
        "Lista 4 inteira: ela toma iniciativa em coisa " +
            "combinada e tarefa parada, trabalha em " +
            "segundo plano avisando quando termina e " +
            "entrega o resumo do dia na hora escolhida " +
            "(Configurações, Iniciativa). Tela Equipe " +
            "nova: conversa com cada agente e grupo com " +
            "todos, com as passagens da equipe. Ela " +
            "propõe guardar a sequência que acertou como " +
            "habilidade e corrigir a que falhou, só com " +
            "o seu Sim. Modelo certo pra cada tarefa e " +
            "pensar mais, sempre nos provedores " +
            "gratuitos. Pesquisa profunda com plano e " +
            "fontes numeradas. Projetos por assunto com " +
            "instruções e memória próprias. Plano " +
            "numerado antes de tarefa longa e refazer " +
            "daqui sem apagar a conversa original. " +
            "Memória aposenta o fato velho quando você " +
            "corrige, com desfazer no Cérebro. Permissão " +
            "livre, perguntar ou bloqueado por " +
            "ferramenta. Documentos editáveis com " +
            "versões. Câmera ao vivo na chamada: toque " +
            "na câmera, aponte pro ambiente e ela " +
            "enxerga, sem gravar. Conversa longa " +
            "compactada sem perder o fio. Pesquisa por " +
            "tipo e próximos passos tocáveis. Ela busca " +
            "nas conversas antigas respondendo com data. " +
            "E a aba Tópicos: um agente organizador em " +
            "segundo plano guarda cada mensagem por " +
            "assunto e subassunto, sempre em ordem. " +
            "Nada do que já existia foi removido."
    )
    Aviso(
        "Equipe de agentes e criar agente falando (v3.19.0)",
        "Ela agora trabalha com uma equipe de agentes: " +
            "quando uma parte da tarefa pede outra " +
            "especialidade (revisar um código, escrever " +
            "um texto, analisar, estudar), ela mesma " +
            "chama o agente certo, sem você trocar de " +
            "agente na mão, junta o que voltou e conta " +
            "qual agente chamou. A passagem entre eles " +
            "fica registrada nos passos da conversa e " +
            "na tela do que ela está fazendo, com o " +
            "pedido e o que voltou, para você conferir. " +
            "Vale na conversa por texto e na chamada, " +
            "ao vivo e comum. O agente chamado só pensa " +
            "e responde: não controla celular, notebook " +
            "nem TV, não pesquisa na internet e não " +
            "chama outro agente; quem executa continua " +
            "sendo ela, e ação sensível continua " +
            "precisando da sua confirmação. No máximo " +
            "4 chamadas de agente por tarefa, para não " +
            "estourar a cota dos provedores gratuitos. " +
            "E dá para criar agente falando: descreva " +
            "numa frase o que ele faz (na chamada ou " +
            "por texto), ela monta nome, descrição e " +
            "instruções, você confere e só salva com o " +
            "seu Sim. O agente novo aparece junto dos " +
            "outros, pode ser escolhido no seletor e " +
            "chamado pela equipe, fica guardado entre " +
            "aberturas do aplicativo e pode ser editado " +
            "ou apagado em Cérebro, aba Agentes, onde " +
            "também dá para criar na mão. Nome igual ao " +
            "de agente existente nunca sobrescreve sem " +
            "avisar e confirmar, e senha, código ou PIN " +
            "nunca entram nas instruções. Nada do que " +
            "já existia foi removido: agentes atuais, " +
            "seletor manual, Habilidades e Cérebro " +
            "continuam como estavam."
    )
    Aviso(
        "Ela desliga a chamada e sua fala aparece (v3.18.1)",
        "Correções: ela volta a encerrar a própria " +
            "chamada quando você pede para desligar ou " +
            "se despede com o assunto acabado, inclusive " +
            "em segundo plano, sem precisar abrir o " +
            "aplicativo. E o que você fala na chamada " +
            "volta a aparecer na conversa do Chat, " +
            "antes da resposta dela. Nada do que já " +
            "existia foi removido."
    )
    Aviso(
        "Ela aprende, entende melhor e fala mais alto (v3.18.0)",
        "Ela agora guarda aprendizados das conversas " +
            "num diário no Cérebro, na aba Aprendizados: " +
            "quando você corrige, ensina um jeito, diz " +
            "uma preferência ou uma ação falha e ela " +
            "descobre o jeito certo, ela anota com data, " +
            "avisa rapidinho que anotou e lê o diário " +
            "antes da próxima conversa ou chamada, " +
            "conferindo o que já aprendeu antes de agir. " +
            "Na aba Aprendizados você vê, edita e apaga " +
            "cada anotação; senha, código e PIN nunca " +
            "são guardados. Na chamada, ela foi " +
            "instruída a entender a frase inteira e " +
            "associar ao contexto antes de executar, sem " +
            "confundir escrever na TV com ver a tela da " +
            "TV, e a conferir o resultado antes de dizer " +
            "que fez. A busca no YouTube da TV foi " +
            "corrigida: ela abre a busca, limpa o termo " +
            "anterior, digita, confere o que entrou e " +
            "confirma com Enter, sem apertar OK no " +
            "teclado da TV. E o volume da voz dela na " +
            "chamada voltou alto, com a proteção contra " +
            "eco e autorresposta mantida."
    )
    Aviso(
        "Controle de TV em tela cheia e Dispositivos (v3.17.0)",
        "O controle da TV agora abre em tela cheia, " +
            "mais estreito e compacto, cabendo inteiro " +
            "numa tela só, sem rolar: ao abrir, você vê " +
            "só o controle. O botão de menu dele abre " +
            "as opções de sempre (procurar, parear, " +
            "testar, desconectar, revogar, diagnóstico " +
            "e ajuda) por cima da parte de baixo, e lá " +
            "também fica o Voltar. Nas Configurações, " +
            "Controlar o celular, Notebook e TV agora " +
            "ficam juntos na aba Dispositivos. O " +
            "direcional flutuante da chamada ficou " +
            "fluido: segurar empurrado anda contínuo, " +
            "sem precisar empurrar várias vezes, e tem " +
            "opção clara de esconder e de fazer ele " +
            "voltar a aparecer na mesma chamada. Na " +
            "tela do que ela está fazendo entrou o " +
            "painel da TV com o estado dela (ligada, " +
            "aplicativo, volume, entrada), atualizado " +
            "enquanto a tela estiver aberta; a TV não " +
            "entrega imagem, então ali é estado, não " +
            "prévia. Controlando a TV, ela confere o " +
            "estado antes e depois de cada comando, " +
            "espera a TV responder entre os passos, " +
            "reconecta e tenta acordar a TV sozinha " +
            "sem parear de novo, digita o texto direto " +
            "na busca da TV (nunca senhas, códigos ou " +
            "PIN) e faz atalhos em sequência só, como " +
            "ligar, abrir o aplicativo, esperar, buscar " +
            "e dar play numa chamada só."
    )
    Aviso(
        "Ela controla a TV na chamada + controle remoto (v3.16.4)",
        "Corrigido o motivo de ela reconhecer a TV " +
            "ligada mas dizer que não controlava: as " +
            "ferramentas da TV existiam, mas não eram " +
            "executadas na chamada. Agora pedido " +
            "explícito na chamada ou na conversa " +
            "(abrir YouTube na TV, volume, pausar, " +
            "setinhas, ligar/desligar) ela executa de " +
            "verdade. E a página Configurações, TV " +
            "ganhou um controle remoto compacto: " +
            "ligar/desligar, setinhas com OK no meio, " +
            "voltar, home, menu, play/pause, volume, " +
            "mudo, canal, YouTube/Netflix/Prime/" +
            "Globoplay e entradas HDMI. O pareamento " +
            "que já funcionou continua valendo, sem " +
            "parear de novo."
    )
    Aviso(
        "TV do jeito do teclado (v3.16.3)",
        "A conexão com a TV foi refeita seguindo o " +
            "teclado que já conecta nela: descoberta " +
            "com a trava de rede, identidade própria " +
            "guardada em arquivo e a ordem certa das " +
            "mensagens de pareamento, que era o que " +
            "faltava para o código aparecer. Como a " +
            "identidade mudou, pareie de novo uma vez: " +
            "TV ligada no mesmo Wi-Fi, Configurações, " +
            "TV, Procurar, toque na sua TV, Parear e " +
            "digite o código de 6 caracteres que ela " +
            "mostrar. Depois disso ela controla volume, " +
            "setinhas, aplicativos e ligar/desligar. " +
            "A rota Philips continua como reserva e o " +
            "Copiar diagnóstico continua sem código " +
            "nem PIN."
    )
    Aviso(
        "TV Philips: duas rotas de pareamento (v3.16.2)",
        "No reteste a TV foi achada, mas o código do " +
            "Google não apareceu. Agora o Parear tenta " +
            "o Google TV do jeito certo, passo a passo, " +
            "e se a TV não responder por ali tenta a " +
            "Philips (JointSpace) sozinho: a TV mostra " +
            "um PIN, você digita no aplicativo e fica " +
            "pareada pela rota que funcionar. Volume, " +
            "setinhas, aplicativos, entrada HDMI e " +
            "ligar/desligar usam a rota pareada. O " +
            "texto de ajuda da página TV não mostra " +
            "mais barra-ene, os botões ficaram " +
            "compactos e há um botão Copiar " +
            "diagnóstico (portas e resultados, sem " +
            "código nem PIN) para mandar ao Trevor se " +
            "ainda falhar."
    )
    Aviso(
        "Pareamento da TV corrigido (v3.16.1)",
        "No primeiro teste a TV foi achada na rede, " +
            "mas o pareamento falhava com um erro " +
            "técnico gigante na tela. A causa era a " +
            "forma de assinar a conexão segura com a " +
            "TV; agora a conexão usa o modo que a TV " +
            "espera, o erro (se acontecer) é curto e " +
            "em português, e os botões da página TV " +
            "ficaram compactos. Para parear: TV ligada " +
            "no mesmo Wi-Fi, Configurações, TV, " +
            "Procurar TV na rede, escolha a sua, " +
            "Parear e digite o código de 6 caracteres " +
            "que a TV mostrar."
    )
    Aviso(
        "TV, direcional, confirmação e voz normal (v3.16)",
        "Na tela do que ela está fazendo, a prévia do " +
            "Celular ficou alta em retrato, sem espremer, " +
            "dá para ver direito; o toque curto do " +
            "touchpad do notebook (e da prévia e da tela " +
            "cheia) agora clica onde o cursor está. " +
            "Conversa não é comando: falar a palavra " +
            "pesquisa no papo não executa nada, só pedido " +
            "de verdade. E a regra de confirmar antes de " +
            "pesquisar vale de verdade no aplicativo: " +
            "antes de qualquer pesquisa aparece Sim/Não " +
            "na tela (também dá para falar sim/não), e " +
            "só pesquisa depois do Sim; a chavinha " +
            "\"Confirmar antes de pesquisar\" fica em " +
            "Comandos ativos. A mãozinha ficou mais " +
            "bonita, menor, com contorno, sombra e cor " +
            "do tema, e se mexe fluida na tela, sem " +
            "travar. Na chamada aparece um direcional " +
            "flutuante redondo, tipo jogo: empurrar move " +
            "a mãozinha dela, tocar clica onde ela está, " +
            "arrastar pela borda move a janelinha e " +
            "segurar esconde; desliga em Comandos ativos, " +
            "em \"Direcional flutuante\" (precisa da " +
            "permissão de exibir sobre outros " +
            "aplicativos). Ela agora controla sua TV " +
            "Philips com sistema do Google na rede " +
            "local: pareie uma vez em Configurações, " +
            "TV, com o código que a TV mostra, e peça " +
            "na conversa ou na chamada para ligar/" +
            "desligar, volume, setinhas/OK, abrir o " +
            "YouTube e trocar de entrada; só rede " +
            "local, e se a TV estiver em descanso " +
            "profundo ela pode não acordar pelo " +
            "aplicativo. A voz da chamada voltou ao " +
            "volume normal, mantendo a correção de eco. " +
            "Fechar aplicativo agora é direto em " +
            "segundo plano, sem abrir a tela dele (o " +
            "Android não deixa forçar parada de outro " +
            "aplicativo; se só der para tirar dos " +
            "recentes, ela diz). Ela desliga a própria " +
            "chamada quando você pedir ou o assunto " +
            "acabar, e ao começar a chamada ela fala " +
            "\"oi, pode falar\"."
    )
    Aviso(
        "Sem se autorresponder, sem números e cursor do tema (v3.15)",
        "Na chamada ela não se autorresponde mais: a " +
            "voz dela sai em modo de comunicação com " +
            "cancelador de eco, o microfone fica " +
            "atenuado enquanto ela fala e o que volta " +
            "igual ao que ela acabou de falar é tratado " +
            "como eco, não como você — vale na chamada " +
            "ao vivo e na comum. Os números sobre os " +
            "botões da tela ficam desativados por " +
            "padrão: é só visual para você, ela continua " +
            "tocando normalmente; se quiser ver, ligue " +
            "\"Números na tela\" em Configurações, em " +
            "Comandos ativos. Na tela do que ela está " +
            "fazendo, a parte Celular captura a tela " +
            "atual ao abrir e mostra a idade do quadro " +
            "(agora, há tantos segundos ou última " +
            "captura), sem mostrar tela velha como se " +
            "fosse a atual. E o cursor acompanha o tema " +
            "de verdade, cor e detalhe de cada tema, " +
            "mãozinha no celular e setinha no notebook, " +
            "mudando na hora ao trocar de tema."
    )
    Aviso(
        "Correções e uso compartilhado (v3.14)",
        "O efeito ao tocar não quebra mais os botões: ele " +
            "é só desenho por cima, sem roubar o toque — " +
            "botão, rolagem, seleção e digitar funcionam " +
            "com ele ligado. Na tela do que ela está " +
            "fazendo agora aparece TUDO que ela executa, " +
            "em tempo real e no lado certo (Obsidian, " +
            "celular e internet pelo aparelho na parte " +
            "Celular; só o notebook na parte Notebook), " +
            "mostrando o que ela está fazendo e como ela " +
            "viu a informação: por exemplo, \"Lendo a " +
            "nota X — veio da nota X, da sua pasta do " +
            "Obsidian\", e tocando no passo abre o trecho " +
            "lido, o site, a tela ou a saída do comando. " +
            "Pedindo \"atualiza o aplicativo\" (ou o " +
            "telefone, nesse sentido) no texto ou falando, " +
            "ela usa a atualização do próprio Chat até o " +
            "fim: verifica, baixa, confere e abre a " +
            "instalação para você só confirmar, dizendo a " +
            "versão; se já estiver atualizado, ela diz a " +
            "versão. Ela também não leva você só até o " +
            "caminho: executa até o fim e confere. E tocar " +
            "na tela não pausa mais ela: vocês usam o " +
            "espaço juntos, ela se adapta ao que você " +
            "mexeu e continua, sem atrapalhar — só " +
            "\"espere\"/\"para!\" curto para na hora. No " +
            "modo ensinar, seu toque continua avançando " +
            "o passo. O cursor ficou menor: mãozinha no " +
            "celular e setinha no notebook, com cor e " +
            "detalhe de cada tema; na prévia do celular " +
            "e do notebook (e na tela cheia), toque curto " +
            "clica onde você tocou, e o touchpad clica " +
            "onde o cursor está."
    )
    Aviso(
        "Mais 10 temas e funções dos temas (v3.13)",
        "Em Configurações, Personalização, Temas, " +
            "entraram mais 10 temas: Aquário, Vulcão, " +
            "Candy, Cowboy, Pirata, Robô, Fada, Egito, " +
            "Grafite e Outono — 37 temas no total, sem " +
            "tirar nenhum. E os temas ganharam funções, " +
            "valendo para TODOS eles, os novos e os que " +
            "já tinha: fundo animado, som do tema ao " +
            "enviar e receber, efeito ao tocar e troca " +
            "automática dia/noite com os horários que " +
            "você escolher (chavinhas no fim da página " +
            "Temas; som e animação vêm desligados, você " +
            "liga se quiser, e o som respeita o modo " +
            "silencioso e nunca toca durante a chamada). " +
            "Cada tema tem seu formato de balão (HQ no " +
            "Quadrinhos, quadrado no Terminal, folha no " +
            "Natureza viva...), o cursor dela e os ícones " +
            "combinam com o tema. Nos três pontinhos de " +
            "uma conversa dá para escolher um tema só " +
            "para ela, sem mudar o geral. E dá para " +
            "criar seu tema (cores, fonte e desenho, com " +
            "nome, podendo editar e apagar) ou criar um " +
            "tema das cores de uma foto — a foto não sai " +
            "do aparelho. O tema que você já estava " +
            "usando continua o mesmo."
    )
    Aviso(
        "Mais 10 temas novos (v3.12)",
        "Em Configurações, Personalização, Temas, " +
            "entraram mais 10 temas, além dos 17 que já " +
            "tinha: Matrix (chuva de códigos verdes no " +
            "preto), Cinema (preto e vermelho), Japão " +
            "(branco, vermelho e cerejeira), Deserto " +
            "(areia e terracota), Gelo (branco azulado), " +
            "Café (café com leite e chocolate), Chuva " +
            "(cinza azulado com gotas na janela), " +
            "Quadrinhos (cores fortes com contorno preto " +
            "de HQ), Anos 80 (grade neon e sol listrado) " +
            "e Natureza viva (folhas e flores nas bordas). " +
            "Cada um muda o aplicativo inteiro na hora, " +
            "sem fechar, e fica guardado. O tema que você " +
            "já estava usando continua o mesmo."
    )
    Aviso(
        "12 temas novos (v3.11)",
        "Em Configurações, Personalização, Temas, " +
            "entraram 12 temas novos, além dos de antes " +
            "(preto, branco, azul, verde e roxo escuros " +
            "continuam): Terminal (verde no preto, letra " +
            "de tela de comando), Antigo (creme papel, " +
            "letra elegante, verde escuro e coral), Papel " +
            "(caderno pautado, letra de mão), Neon (preto " +
            "com rosa e ciano brilhando), Preto e ouro, " +
            "Oceano, Floresta, Pôr do sol, Game retrô " +
            "(quadrado, cores de fliperama), Biblioteca " +
            "(couro e dourado velho), Espaço (estrelas) " +
            "e Vidro (fosco translúcido). Cada um muda o " +
            "aplicativo inteiro na hora, sem fechar, e " +
            "fica guardado ao fechar, abrir e atualizar. " +
            "A cor de destaque e o papel de parede que " +
            "você escolheu continuam valendo por cima."
    )
    Aviso(
        "Celular e notebook na mesma tela (v3.10)",
        "A tela do que ela está fazendo agora é dividida: " +
            "em cima o celular e embaixo o notebook, cada " +
            "um com a tela, os passos daquele aparelho e um " +
            "touchpad discreto do lado para você controlar " +
            "o cursor com o dedo (arrastar move, tocar " +
            "clica). No notebook o cursor aparece como uma " +
            "seta grande por cima da imagem, e dá para " +
            "arrastar direto na imagem também. O botão no " +
            "canto de cada tela abre em tela cheia na " +
            "horizontal. E ela agora ENXERGA a tela do " +
            "notebook de verdade: a captura entra na visão " +
            "dela, então ela acha o item, move o cursor, " +
            "clica e confere sozinha, sem você precisar " +
            "guiar. Se o modelo escolhido não aceitar " +
            "imagem, ela avisa curto que está sem enxergar. " +
            "Para a seta acompanhar o cursor real do " +
            "notebook, baixe o chat-notebook.zip novo desta " +
            "versão e rode o programinha atualizado lá."
    )
    Aviso(
        "Tela do que ela está fazendo (v3.9)",
        "Tocando na bolinha, dentro ou fora do " +
            "aplicativo, abre uma tela mostrando o que " +
            "ela está fazendo agora, os passos que ela " +
            "já fez na sequência, onde o cursor está e " +
            "o botão de desligar. Se o notebook estiver " +
            "conectado, a tela dele aparece ali também, " +
            "atualizando sozinha. O X ou o voltar fecha " +
            "essa tela e volta para onde você estava, " +
            "sem encerrar a chamada. O telefone do topo " +
            "continua abrindo o painel mínimo de antes. " +
            "O endereço do notebook agora aceita ser " +
            "digitado com http:// e a porta junto, e a " +
            "bolinha fica inteira dentro da tela, sem " +
            "cortar na borda."
    )
    Aviso(
        "Cursor sempre ativo, sincronização e notebook (v3.8)",
        "Durante a chamada, o cursor dela fica sempre " +
            "visível na tela, deslizando até onde ela está " +
            "mexendo, para você acompanhar; dá para pedir " +
            "para ela movimentar/apontar o cursor sem tocar. " +
            "Ele some quando a chamada termina e pode ser " +
            "desligado em Configurações, em Comandos ativos " +
            "(Cursor dela sempre visível). Trocou Modelos, " +
            "Agentes ou Cérebro no meio da chamada, vale " +
            "dentro dela na hora, sem desligar e ligar de " +
            "novo: ela relê a nota do agente novo e responde " +
            "com a seleção atual. E agora ela conecta no " +
            "seu notebook: em Configurações, em Notebook, " +
            "você coloca o endereço e o código do " +
            "programinha aberto lá e aceita no notebook uma " +
            "vez; depois ela pode usar o terminal, instalar " +
            "programas, mexer em arquivos, mouse e teclado " +
            "e mostrar a tela do notebook na conversa, " +
            "pedindo seu sim antes de apagar, formatar, " +
            "desligar ou desinstalar. Só no mesmo Wi-Fi, e " +
            "dá para desconectar ou revogar quando quiser."
    )
    Aviso(
        "Chamada sem barra, só a bolinha (v3.7)",
        "Durante a chamada não tem mais barra ocupando a " +
            "conversa: fica só a bolinha com o ícone do " +
            "aplicativo, igual à janela flutuante. Você pode " +
            "arrastar a bolinha para cima, para baixo e para " +
            "os lados, dentro e fora do aplicativo, e ela " +
            "fica onde você soltar, inteira na tela, sem " +
            "ficar cortada na borda. Dá para mexer no " +
            "aplicativo normalmente enquanto ela está ali. " +
            "Tocando na bolinha (ou no telefone do topo) abre " +
            "um painel mínimo com status, modelo, links e o " +
            "botão de desligar; o X fecha o painel e volta " +
            "só a bolinha. Arrastar a bolinha para baixo, " +
            "fora do aplicativo, também encerra. E ela sabe " +
            "que tem acesso à pasta escolhida do Obsidian " +
            "pelo aplicativo: perguntando da pasta ou de uma " +
            "nota, ela lista e lê as notas (Agentes, " +
            "Habilidades, Conversas IA) e responde com o que " +
            "está escrito, sem dizer que não tem permissão."
    )
    Aviso(
        "Uma coisa só: conversa e chamada juntas (v3.6)",
        "A chamada agora vive na própria conversa: o telefone " +
            "continua onde estava, e ao ligar você continua vendo " +
            "e usando a conversa — pode escrever no meio da " +
            "chamada e falar no meio da conversa, sem trocar de " +
            "tela. O que ela executa aparece na conversa como " +
            "\"Executou N ações\", recolhido, abrindo para ver. " +
            "Quando ela pergunta algo, aparecem botões Sim/Não " +
            "além de responder falando; confirmação sensível " +
            "continua conferida pelo aplicativo, uma vez só. " +
            "A bolinha flutuante fica livre: arraste para " +
            "qualquer lado, em qualquer tela, e ela lembra onde " +
            "você deixou; tocar volta para a conversa e " +
            "arrastar para baixo encerra. Dá para reagir com " +
            "coração nas mensagens (três pontinhos). Se ela " +
            "terminar algo ou der erro com o aplicativo em " +
            "segundo plano, ela te avisa por notificação — " +
            "silenciosa nos modos quieta/vídeo/espera. Fechar e " +
            "reabrir volta para a mesma conversa; uma chamada " +
            "que estava aberta não sobrevive ao fechamento do " +
            "aplicativo, e o app diz isso em vez de fingir. " +
            "Nada do que já existia foi removido. A chamada " +
            "(ao vivo e comum) tem o mesmo acesso às pastas do " +
            "Obsidian: ao ligar, ela relê as notas das " +
            "subpastas Agentes e Habilidades da pasta escolhida " +
            "— nome do arquivo é o nome, conteúdo atual da nota " +
            "é a instrução do agente selecionado e das " +
            "habilidades ativas."
    )
    Aviso(
        "Suas chaves de API",
        "Suas chaves ficam criptografadas só neste aparelho. Elas nunca são " +
            "enviadas para nenhum servidor além do próprio provedor escolhido, " +
            "e não ficam no código do aplicativo."
    )
    Aviso(
        "Pasta de trabalho (botão + → Pasta)",
        "A IA lê o material da pasta anexada e pode salvar arquivos gerados " +
            "ali dentro (opção \"Salvar na pasta\" nos três pontinhos da " +
            "resposta). Dá para anexar várias pastas na mesma conversa."
    )
    Aviso(
        "Salvar conversas numa pasta",
        "Ligado, cada conversa vira uma nota .md na subpasta \"Conversas IA\" " +
            "(uma por conversa, com resumo, propriedades e tag #conversa-ia), " +
            "atualizada a cada mensagem — funciona com o cofre do Obsidian ou " +
            "qualquer pasta, e a IA lê a pasta como contexto. Apagar a conversa " +
            "no app apaga a nota junto. Desligar só para de salvar; as notas ficam."
    )
    Aviso(
        "Agentes e Habilidades por notas",
        "Crie notas .md na subpasta \"Agentes\" da pasta escolhida: cada nota " +
            "vira um agente no seletor (o nome do arquivo é o nome do agente e " +
            "o conteúdo é a instrução). Na subpasta \"Habilidades\", cada nota " +
            "vira uma habilidade do Cérebro, que você liga e desliga — pode " +
            "ligar várias de uma vez."
    )
    Aviso(
        "Conversa temporária",
        "O ícone de relógio no topo liga a conversa temporária: ela não é " +
            "salva no histórico nem na pasta. Toque de novo para desligar."
    )
    Aviso(
        "Busca na internet",
        "Fica dentro do botão + (\"Busca na internet\") e vale para qualquer " +
            "provedor e modelo. Ligada, aparece um globinho pequeno ao lado " +
            "do nome do modelo. A lista de fontes só aparece se você pedir. " +
            "Na chamada de voz, pedir falando para pesquisar também " +
            "funciona e os links aparecem na conversa."
    )
    Aviso(
        "Backup",
        "O arquivo de backup contém suas chaves de API. Guarde num lugar " +
            "seguro e não compartilhe com ninguém. Restaurar substitui as " +
            "conversas e preferências atuais pelas do arquivo."
    )
    Aviso(
        "Marca-texto",
        "Selecione um trecho da mensagem, toque em \"Marcar\" e escolha a cor. " +
            "A marcação fica salva até você desmarcar (selecionar o trecho de " +
            "novo → Marcar → Desmarcar) e aparece como ==destaque== na nota da pasta."
    )
    Aviso(
        "Voz e ditado pelo microfone",
        "Em Configurações → Voz você escolhe a voz do Gemini para ouvir " +
            "as mensagens e para a chamada de voz; sem chave do Gemini, o " +
            "app usa a voz do aparelho. O microfone da caixa de digitar " +
            "agora é ditado: ele converte o que você fala em palavra " +
            "escrita na caixa de digitar, para você revisar e enviar — " +
            "não aparece áudio na conversa. Para transcrever, o app usa " +
            "a chave salva do Gemini ou a da Groq; sem nenhuma das duas, " +
            "usa o reconhecimento de voz do aparelho. Mensagens de voz " +
            "antigas, de antes desta mudança, continuam na conversa " +
            "tocando normalmente, e o arquivo de backup não inclui os " +
            "áudios delas."
    )
    Aviso(
        "Projetos futuros",
        "Em Configurações → Projetos futuros → Ideias ficam guardadas as " +
            "ideias para os três pontinhos das mensagens (compartilhar, " +
            "traduzir, resumir, explicar, continuar escrevendo, fixar " +
            "mensagem, salvar como prompt e adicionar à memória), para " +
            "fazer depois."
    )
    Aviso(
        "Provedores gratuitos sem cartão",
        "A lista de Provedores só tem gratuitos de verdade, sem cartão " +
            "de crédito e sem assinatura. Com chave gratuita: Google " +
            "Gemini (AI Studio), NVIDIA, Cloudflare, Groq, OpenRouter " +
            "(modelos :free), Zhipu/GLM na z.ai (modelos Flash, chave " +
            "Standard), Requesty e Routeway (200 pedidos/dia nos " +
            "modelos gratuitos). Em cada cartão há o link de onde pegar " +
            "a chave. OpenAI, Cohere, ModelScope, LLM7.io, SambaNova e " +
            "OpenCode saíram da lista porque pediam assinatura/cartão " +
            "ou só funcionavam dentro do próprio serviço. O llama.cpp " +
            "também saiu, a seu pedido, depois de testado."
    )
    Aviso(
        "Provedores sem chave",
        "Kilo, Pollinations e OVHcloud funcionam sem chave e sem " +
            "conta: é só tocar em \"Usar este\", escolher o modelo e " +
            "conversar. Os limites são por aparelho/internet (Kilo: " +
            "cerca de 200 pedidos/hora; Pollinations: cerca de 100 " +
            "respostas/dia com pausa entre elas; OVHcloud: cerca de 2 " +
            "pedidos/minuto por modelo) e os catálogos gratuitos mudam " +
            "com frequência."
    )
    Aviso(
        "Gateways gratuitos e seus dados",
        "Nos provedores gratuitos de gateway (Kilo, Requesty, " +
            "Routeway, Pollinations, OVHcloud e os modelos :free em " +
            "geral), o serviço pode registrar as conversas e usar os " +
            "prompts para treinamento em troca do acesso gratuito. Não " +
            "mande senhas, dados bancários nem informações sensíveis " +
            "por esses provedores."
    )
    Aviso(
        "Links na chamada de voz",
        "Na chamada (ao vivo ou comum), peça falando para pesquisar " +
            "algo, procurar um vídeo ou mandar um link: o aplicativo " +
            "pesquisa na internet e mostra os links na tela da " +
            "chamada e na conversa igual ao chat (vídeo do YouTube " +
            "vira player no tamanho do YouTube e site vira cartão " +
            "de prévia) e a IA responde falando sobre o que achou, " +
            "sem ler os endereços em voz alta. Na tela da chamada, o " +
            "botão de desligar fica em cima, no canto onde fica o " +
            "botão de chamar, e os modelos da voz ao vivo ficam num " +
            "seletor compacto embaixo. Vídeo do YouTube toca no " +
            "player ocupando a largura inteira da tela; vídeo que o " +
            "dono bloqueou para tocar fora do YouTube (comum no " +
            "YouTube Music) é evitado na pesquisa e, se só houver " +
            "ele, aparece uma vez só com o botão de abrir no YouTube."
    )
    Aviso(
        "Novo ícone do aplicativo (v2.7)",
        "O ícone do Chat agora é o balãozinho branco de conversa " +
            "com olhinhos e sorrisinho no fundo preto. Ele aparece " +
            "na tela inicial, na gaveta de aplicativos e na " +
            "bolinha flutuante da chamada."
    )
    Aviso(
        "Bolinha flutuante da chamada (v2.7)",
        "Ao sair do aplicativo durante a chamada, aparece uma " +
            "bolinha pequena e redonda com o ícone do Chat por cima " +
            "dos outros aplicativos, no lugar da janelinha " +
            "quadrada. Toque nela para voltar para a chamada, " +
            "arraste para mover para o canto que quiser e arraste " +
            "para baixo até o X vermelho para encerrar sem abrir o " +
            "aplicativo (segurar a bolinha também mostra o X). O " +
            "anel em volta mostra, sem texto: verde ouvindo, azul " +
            "falando e laranja controlando o celular. Para a " +
            "bolinha aparecer, libere \"exibir sobre outros " +
            "aplicativos\" em Configurações → Controlar o celular, " +
            "no botão \"Liberar a bolinha flutuante\". Sem essa " +
            "permissão, a chamada usa a janelinha quadrada de " +
            "antes. A notificação da chamada continua com o botão " +
            "Encerrar."
    )
    Aviso(
        "Navegação completa e autorrolagem (v2.7)",
        "Na chamada, com o controle ligado, dá para pedir: abrir " +
            "configurações rápidas, trocar de aplicativo, fechar o " +
            "aplicativo, rolar para cima, baixo, esquerda e " +
            "direita com distância, arrastar item, dar zoom com " +
            "pinça, apagar texto, selecionar tudo, copiar, colar e " +
            "cortar, abrir links e voltar, e \"volta para a " +
            "chamada\". Autorrolagem lenta: peça \"rola " +
            "devagarzinho\", \"mais devagar\", \"mais rápido\", " +
            "\"para!\" ou \"espere\" para pausar, \"rola até " +
            "aparecer\" tal texto, \"volta ao topo\", \"vai até o " +
            "fim\" e \"modo leitura\" (rola devagar lendo em voz " +
            "alta, sem repetir). Tocar na tela não pausa ela " +
            "(uso compartilhado desde a v3.14). Formulário é preenchido campo por campo, " +
            "conferindo antes de enviar. Dá para tirar captura da " +
            "tela falando (a imagem aparece na conversa; se o " +
            "aplicativo bloquear a captura, ela avisa) e bloquear " +
            "a tela falando. Se algo não der numa tela, ela diz e " +
            "oferece outro jeito."
    )
    Aviso(
        "Ela espera você concluir e é mais direta (v2.7)",
        "Na chamada, ela espera você terminar o raciocínio antes " +
            "de responder, sem interromper numa pausa curta no " +
            "meio da frase. Se você disser \"espere\", ela para de " +
            "falar na hora e aguarda quieta até você continuar, " +
            "sem retomar sozinha. As respostas ficaram mais curtas " +
            "e diretas; peça \"explica\" se quiser detalhe. As " +
            "confirmações de segurança continuam (pagar, apagar, " +
            "enviar e fechar aplicativo só depois do seu sim)."
    )
    Aviso(
        "Atalhos prontos para pedir falando (v2.7)",
        "Na chamada, pode pedir direto, que ela pede só o que " +
            "faltar: mandar mensagem no WhatsApp ditando (confirma " +
            "antes de enviar); pesquisar e abrir vídeo, música ou " +
            "notícia e deixar tocando; ler artigo ou página com " +
            "autorrolagem lenta (\"modo leitura\"); abrir " +
            "configurações e mudar brilho, Wi-Fi, Bluetooth e modo " +
            "avião (confirma antes de desligar conexão ou ligar o " +
            "modo avião); criar alarme, lembrete e anotação; abrir " +
            "a câmera, tirar foto, abrir a galeria e mostrar foto; " +
            "pesquisar endereço e abrir no mapa com rota; comparar " +
            "preço em aplicativo de compra, sem finalizar compra; " +
            "fechar os aplicativos abertos e limpar as " +
            "notificações (confirma antes); traduzir o texto da " +
            "tela e ler em voz alta."
    )
    Aviso(
        "Só a bolinha, sem janela quadrada junto (v2.8)",
        "Com a bolinha liberada, ao sair do aplicativo durante a " +
            "chamada aparece só a bolinha redonda, quase do " +
            "tamanho do ícone do aplicativo, inteira na tela — a " +
            "janela quadrada não aparece junto. Ela só volta como " +
            "reserva se a permissão de exibir sobre outros " +
            "aplicativos não estiver liberada. O anel roxo na " +
            "bolinha indica modo quieta, vídeo ou espera."
    )
    Aviso(
        "Modos sem bloqueio e comando atual (v2.8)",
        "Ao ativar um modo (espera, quieta, vídeo, leitura, " +
            "tradutor, treino, estudo, receita, companhia, " +
            "comparar, fila de vídeos), ela avisa o que está " +
            "ativado e diz o comando para desativar. Falar " +
            "\"continuar\" ou \"prosseguir\" cancela a espera, a " +
            "pausa ou o modo na hora: o que você fala agora vale " +
            "mais que qualquer comando anterior, sem bloqueio. " +
            "No modo quieta e no modo vídeo ela não fala, mas " +
            "continua fazendo as coisas; só o comando curto " +
            "\"para!\" para as ações. Os modos são por momento: " +
            "assistindo vídeo ela fica quieta, querendo " +
            "explicação ela fala mais, e mesmo no YouTube, se " +
            "você pedir para ela falar algo, ela fala. O modo " +
            "ativo aparece na tela da chamada com o comando de " +
            "saída. Pergunte \"quais comandos estão ativos\" e " +
            "ela diz os ativos, como desativar cada um e qual " +
            "comando resolve o que você quer."
    )
    Aviso(
        "E-mail para o Trevor (v2.8)",
        "Se algo der errado, na chamada fale \"manda isso pro " +
            "Trevor\": ela monta um e-mail preenchido para " +
            "trevor56@muse.ai com o erro, a versão do aplicativo, " +
            "o provedor/modelo e o que você estava fazendo, " +
            "mostra o texto na conversa e só abre no seu " +
            "aplicativo de e-mail depois do seu sim. O e-mail sai " +
            "do seu e-mail, sem guardar sua senha no aplicativo " +
            "e sem envio escondido. Chave de API, senha e dados " +
            "sensíveis nunca vão no e-mail."
    )
    Aviso(
        "YouTube e as doze possibilidades (v2.8)",
        "Ela conhece os controles do YouTube Brasil: pausar e " +
            "continuar, voltar e avançar dez segundos, tela " +
            "cheia, legendas, qualidade, velocidade, próximo, " +
            "pesquisar, Shorts, inscrições, biblioteca, gostei, " +
            "inscrever-se, sininho, comentar, compartilhar, " +
            "salvar em playlist, Assistir mais tarde, baixar " +
            "quando tiver, live, chat ao vivo e fila. Comentar, " +
            "inscrever-se e gostei só depois do seu sim. Também " +
            "dá para pedir: modo vídeo com comandos curtos, " +
            "resumir o vídeo (título, descrição e legenda quando " +
            "houver), fila de vídeos ditada, ler notificações " +
            "(com o acesso liberado em Controlar o celular; " +
            "responder só com o seu sim), tradutor ao vivo, " +
            "treinar conversa em outro idioma, estudar com prova " +
            "oral, receita guiada passo a passo, anotar ideia " +
            "rápido nas suas notas, lembrete por hora (por lugar " +
            "só com permissão de localização; sem ela, ela diz e " +
            "oferece por hora), comparar e decidir sem decidir " +
            "por você e modo companhia."
    )
    Aviso(
        "\"Ei, Chat\" (v2.8)",
        "Chamar ela por voz fora do aplicativo: em " +
            "Configurações → Controlar o celular você pode " +
            "escolher o Chat como assistente padrão do celular " +
            "(segurar o botão ou deslizar o canto abre a chamada) " +
            "e ligar o sempre ouvindo, que com a tela ligada " +
            "escuta \"Ei, Chat\" em qualquer aplicativo. O sempre " +
            "ouvindo vem desligado, mostra notificação fixa " +
            "enquanto ouve, gasta bateria e o celular pode " +
            "desligar ele em segundo plano. Com a tela apagada, " +
            "chamar por voz igual ao Google não dá: isso é só do " +
            "sistema. Durante uma chamada, o \"Ei, Chat\" pausa " +
            "para nunca duplicar a voz."
    )
    Aviso(
        "Correção do \"entendido, parei\" (v2.9)",
        "Ela falava \"entendido, parei\" e não executava porque o " +
            "\"para\" de \"abre o YouTube para mim\" era entendido " +
            "como comando de parar. Corrigido: parar é só o comando " +
            "curto \"para!\" ou \"cancela isso\"; \"para mim\" é " +
            "só preposição e o pedido executa. Pedido novo sempre " +
            "destrava, \"continuar\" sai do modo e destrava junto, " +
            "\"espera\" no meio da frase não consome o pedido, e " +
            "pedido falado junto com um modo é executado, não " +
            "descartado."
    )
    Aviso(
        "Voltar sem sair do aplicativo e aba Comandos (v2.9)",
        "Na chamada tem um botão de voltar: ele retorna para a " +
            "conversa com a chamada continuando (bolinha na tela para " +
            "voltar para a chamada), sem desligar e sem sair do " +
            "aplicativo. O botão voltar do celular agora desce uma " +
            "etapa por vez em todo o aplicativo: subpágina volta para " +
            "Configurações, Configurações volta para a conversa e a " +
            "barra lateral fecha. Em Configurações → Comandos ficam " +
            "todos os comandos separados por tipo: Android, YouTube, " +
            "modos e chamada, aplicativo Chat e atalhos. Ela também " +
            "controla o próprio Chat falando: abrir a barra lateral, " +
            "Configurações e cada item, Comandos, trocar modelo, " +
            "agente e provedor, nova conversa e voltar para a " +
            "conversa ou para a chamada."
    )
    Aviso(
        "Comandos ativos com chavinha (v3.0)",
        "Em Configurações → Comandos ativos fica uma aba só para " +
            "isso: cada modo (espera, quieta, leitura, vídeo, " +
            "tradutor, treino, estudo, receita, companhia, " +
            "comparar, fila de vídeos) e cada capacidade " +
            "(controlar o celular, autorrolagem, notificações, " +
            "controlar o aplicativo Chat, busca na internet na " +
            "chamada, atalhos, lembretes e ideias, e-mail para o " +
            "Trevor, bolinha flutuante e o \"Ei, Chat\") tem uma " +
            "chavinha de liga e desliga de verdade. Desligado, " +
            "ela não executa: se você pedir falando, ela diz " +
            "curto que está desligado e como ligar. Onde depende " +
            "de permissão do Android (acessibilidade, exibir " +
            "sobre outros aplicativos, notificações), a linha " +
            "mostra se falta liberar e ligar a chavinha abre a " +
            "tela de permissão. Desligar na chavinha impede o " +
            "uso mesmo com a permissão concedida. As chavinhas " +
            "ficam salvas e entram no backup."
    )
    Aviso(
        "Não consegui: registro de falhas (v3.0)",
        "Em Configurações → Não consegui fica registrado, só " +
            "neste aparelho, o que você pediu na chamada e ela " +
            "não conseguiu fazer: o pedido, a data e hora e o " +
            "motivo curto (item não encontrado, sem permissão, " +
            "comando desligado, erro de rede ou do provedor). " +
            "Senha, chave e código nunca entram no registro. " +
            "Dá para apagar um item ou limpar tudo. O botão " +
            "\"Mandar pro Trevor\" monta um e-mail preenchido " +
            "com a lista para trevor56@muse.ai e abre no seu " +
            "aplicativo de e-mail para você conferir e enviar — " +
            "sem envio escondido. O Trevor não vê essa lista " +
            "sozinho: ela só chega nele se você mandar."
    )
    Aviso(
        "Alarme, pausar vídeo e lista do Não consegui (v3.1)",
        "Criar alarme falando agora cria direto no relógio do " +
            "celular (a permissão que faltava foi declarada); se " +
            "o relógio recusar, ela cria um lembrete do Chat na " +
            "mesma hora, abre a tela de alarmes e avisa que o " +
            "alarme do relógio não foi criado. \"Pausa\" e " +
            "\"continua o vídeo\" pausam e retomam pelo comando " +
            "de mídia do Android, sem procurar botão escrito na " +
            "tela; sem nada tocando, ela diz que não há vídeo " +
            "tocando. No Não consegui, o motivo agora é curto e " +
            "em linguagem normal (também nos registros antigos), " +
            "sem texto técnico. Falando \"manda a lista pro " +
            "Trevor\", ela abre o Não consegui e o e-mail " +
            "preenchido para você confirmar o envio — nunca " +
            "envia escondido. E o botão \"Copiar todos os " +
            "textos\" copia a lista inteira para colar no corpo " +
            "do e-mail."
    )
    Aviso(
        "Ela não se pausa mais com o próprio toque (v3.5)",
        "Correção do teste da v3.4: quando ela enxergava a " +
            "tela e você pedia para tocar em alguma coisa, os " +
            "toques dela mesma eram confundidos com toque seu, " +
            "ela pausava achando que você tinha assumido o " +
            "controle e não terminava o pedido. Agora cada " +
            "ação dela fica marcada com o alvo. Desde a " +
            "v3.14, tocar na tela não pausa mais ela de " +
            "jeito nenhum: vocês usam o espaço juntos e " +
            "ela se adapta e continua; no modo ensinar, " +
            "seu toque continua avançando o passo."
    )
    Aviso(
        "Igual ao Skydive: enxerga, cursor, ensina e pausa (v3.4)",
        "Durante o controle que você pedir na chamada, ela " +
            "agora enxerga a tela de verdade: quadros pequenos " +
            "(cerca de um por segundo, imagem reduzida) vão " +
            "para o modelo — na chamada ao vivo do Gemini como " +
            "vídeo em tempo real e na chamada comum como " +
            "imagem de cada passo, quando o modelo aceita " +
            "imagem — para ela ver miniaturas, imagens e " +
            "vídeo como você vê, junto da leitura numerada " +
            "(visão para entender, número para agir no item " +
            "certo). Só captura durante o controle pedido, " +
            "com o aviso \"Enxergando a tela\" visível por " +
            "cima das outras telas (com a bolinha liberada), " +
            "para ao pausar ou encerrar, não captura a tela " +
            "do próprio Chat e nada fica guardado no " +
            "aparelho. A permissão é a mesma do controle " +
            "(acessibilidade, em Controlar o celular, com o " +
            "passo a passo lá) e a chavinha \"Visão da tela\" " +
            "em Comandos ativos desliga de verdade; sem " +
            "permissão ou com modelo que não aceita imagem, " +
            "ela diz curto que está sem enxergar e continua " +
            "pela leitura numerada, sem inventar o que não " +
            "viu. Quadros gastam um pouco de internet e " +
            "bateria enquanto o controle dura e contam no " +
            "limite gratuito do provedor: por isso são " +
            "pequenos e só durante o controle. Antes de " +
            "tocar, o cursor dela (anel pequeno e meio " +
            "transparente) se move até o alvo junto dos " +
            "balõezinhos numerados, sem bloquear seu toque. " +
            "Pedido já claro no meio da frase ela pode " +
            "começar o primeiro passo seguro sem esperar " +
            "você terminar, mas espera seu raciocínio quando " +
            "você está pensando, \"espere\" curto para na " +
            "hora, comando negado não executa e ação " +
            "sensível nunca começa sem seu sim; se a " +
            "continuação mudar o pedido, o comando atual " +
            "vence. \"Modo ensinar\" (ou \"me ensina\"): ela " +
            "não toca por você, mostra onde tocar com cursor " +
            "e destaque, fala o passo curto e espera você " +
            "tocar ou dizer pronto para mostrar o próximo; " +
            "\"continuar\" sai do modo. E se você tocar na " +
            "tela durante o controle, ela pausa na hora e " +
            "devolve o controle, avisando curto; fale " +
            "\"continuar\" para ela voltar. Enviar, apagar e " +
            "outras ações sensíveis continuam só depois do " +
            "seu sim, e desfazer continua quando dá."
    )
    Aviso(
        "Balõezinhos numerados e sequência em silêncio (v3.3)",
        "Quando ela está controlando outra tela (YouTube e " +
            "outros aplicativos), aparecem balõezinhos pequenos " +
            "e meio transparentes com números sobre os itens " +
            "que ela identificou — os mesmos números da lista " +
            "dela. Você pode comandar pelo número, tipo " +
            "\"salva o 3 pra assistir mais tarde\", e os dois " +
            "falam do mesmo item. Os balõezinhos não bloqueiam " +
            "seu toque nem o vídeo e somem quando o controle " +
            "para ou a tela muda sem dar para acompanhar. Para " +
            "aparecerem, precisa da permissão de exibir sobre " +
            "outros aplicativos liberada (Configurações → " +
            "Controlar o celular → Liberar a bolinha " +
            "flutuante) e das chavinhas Controlar o celular e " +
            "Bolinha flutuante ligadas em Comandos ativos. Na " +
            "tela da chamada, uma linha mostra o que ela está " +
            "fazendo agora, a cada passo. Sequência que você " +
            "ditar ela executa na ordem, sem narrar cada passo " +
            "e só o que você pediu. Comando negado não " +
            "executa: \"não pesquise isso\" não pesquisa " +
            "\"isso\". Apagar conversa falando ela confirma " +
            "qual é uma vez só, apaga e para de perguntar. A " +
            "bolinha laranja de telefone de cima do microfone " +
            "saiu: voltar para a chamada minimizada é pelo " +
            "botão de telefone lá em cima. E a barra dos " +
            "botões do Android acompanha o tema do aplicativo " +
            "(branca no tema branco)."
    )
    Aviso(
        "Entender e associar comandos (v3.2)",
        "Ela agora junta o que você fala, o que está na tela " +
            "e a ação certa antes de agir: os itens da tela são " +
            "numerados com as ações de cada um, botão genérico " +
            "(três pontinhos, Salvar, Assistir mais tarde) só " +
            "toca no item que você nomeou, e com vários itens " +
            "iguais ela pergunta qual em vez de chutar. Depois " +
            "de cada ação ela confere o resultado e só diz que " +
            "fez se confirmar; se você corrigir falando " +
            "\"não, o outro\" ou \"não foi esse\", ela aceita, " +
            "desfaz o errado quando dá e tenta de novo no item " +
            "certo, sem insistir — e o erro entra no Não " +
            "consegui. Nota com título e tópicos embaixo vai " +
            "cada parte no seu campo (título no título, " +
            "tópicos no corpo). Pedido com várias etapas ela " +
            "segue a sequência conferindo cada passo e tenta " +
            "outro caminho se um não der certo. Na tela da " +
            "chamada aparece uma linha com o que ela entendeu/" +
            "vai fazer, para você corrigir falando."
    )
    Aviso(
        "Autorrolagem sem ler (v3.0)",
        "Autorrolagem agora rola SEM ler por padrão: peça " +
            "\"autorrolagem pra baixo\", \"rola devagar sem ler\" " +
            "ou \"só rola\" e ela rola a tela devagarzinho, tipo " +
            "o feed do YouTube, sem ler em voz alta e sem modo " +
            "leitura. \"Mais devagar\" e \"mais rápido\" mudam a " +
            "velocidade, \"para!\" pausa, tocar na tela não " +
            "pausa ela (uso compartilhado), e ela " +
            "para sozinha no fim da página. Ler junto só no " +
            "\"modo leitura\" ou pedindo para ler. Ela não pode " +
            "mais dizer que autorrolagem precisa estar lendo."
    )
    Aviso(
        "Controlar o celular por voz",
        "Em Configurações → Controlar o celular você liga a permissão " +
            "de acessibilidade do Android (o passo a passo está lá). " +
            "Com ela ligada, na chamada de voz você pode pedir falando " +
            "para a IA controlar o celular, dentro de outros " +
            "aplicativos também: abrir aplicativo pelo nome (direto, " +
            "sem passar pela gaveta; a gaveta de aplicativos ela abre " +
            "quando você pedir a gaveta), tocar em " +
            "botão ou item pelo nome, rolar e deslizar, escrever em " +
            "campo, voltar, ir para a tela inicial, ver os recentes e " +
            "as notificações, esperar e ler o que está na tela para " +
            "decidir o próximo passo. O conteúdo da tela (textos e " +
            "botões) é enviado ao Gemini só durante o controle que " +
            "você pedir falando — fora disso, a tela não é lida. Para " +
            "desligar, Configurações → Controlar o celular → abrir a " +
            "acessibilidade do Android e desligar a chavinha. " +
            "Segurança: diga o comando curto \"para!\" na chamada e ela " +
            "para na hora; senha e código ela nunca digita; pagar, " +
            "comprar, apagar e enviar mensagem ou e-mail só depois de " +
            "perguntar e você confirmar falando; se não achar o item " +
            "na tela, ela diz o que viu e pede orientação em vez de " +
            "tocar aleatório. Telas protegidas, como banco e senha, " +
            "podem bloquear a leitura e o toque. Enquanto ela " +
            "controla, aparece o aviso verde na tela da chamada, na " +
            "janelinha e na notificação."
    )
    Aviso(
        "Janelinha flutuante da chamada",
        "Durante a chamada, sair do aplicativo (botão Início ou " +
            "trocar de app) deixa a chamada numa janelinha flutuante " +
            "por cima dos outros aplicativos, igual à chamada do " +
            "Muse. Toque na janelinha para voltar e use o botão " +
            "Encerrar dela ou o da notificação da chamada para " +
            "desligar. Só existe uma chamada por vez: desligar, " +
            "fechar o aplicativo ou tirar dos recentes encerra a voz " +
            "de verdade, sem ficar falando escondido. Se a janelinha " +
            "não aparecer, confira nas " +
            "configurações do Android, em Aplicativos → Chat, se a " +
            "opção de janela flutuante/Picture-in-Picture está " +
            "permitida; sem ela, a chamada continua pela notificação."
    )
    Aviso(
        "Voz da chamada mais alta",
        "A voz da IA na chamada e ao ouvir mensagens sai bem mais " +
            "alta por padrão; se ficar alto demais, abaixe no volume " +
            "do aparelho."
    )
    // Modelos gratuitos do Gemini: explicação, mora aqui nos Avisos.
    GeminiFreeModelsSection(store = store, keyVersion = keyVersion)
    Spacer(Modifier.height(8.dp))
}

// ---- Personalização (v1.9) ----

private val ACCENT_OPTIONS = listOf(
    "" to "Padrão do tema",
    "#4ADE80" to "Verde",
    "#38BDF8" to "Azul",
    "#BA68C8" to "Roxo",
    "#F48FB1" to "Rosa",
    "#FFB74D" to "Laranja",
    "#FFD54F" to "Amarelo",
    "#FF6B6B" to "Vermelho",
    "#2DD4BF" to "Turquesa"
)

@Composable
private fun ColorChoiceRow(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Column {
        options.chunked(3).forEach { rowOptions ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
            ) {
                rowOptions.forEach { (hex, label) ->
                    val isSelected = selected.equals(hex, ignoreCase = true)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelect(hex) }
                            .padding(vertical = 8.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(
                                    if (hex.isBlank()) MaterialTheme.colorScheme.surfaceVariant
                                    else Color(android.graphics.Color.parseColor(hex))
                                )
                                .border(
                                    if (isSelected) 2.5.dp else 1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline,
                                    CircleShape
                                )
                        ) {
                            if (isSelected) {
                                Icon(
                                    Icons.Filled.Check,
                                    contentDescription = "Selecionado",
                                    modifier = Modifier.size(20.dp),
                                    tint = if (hex.isBlank()) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else Color.Black
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            label,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold
                                else FontWeight.Normal,
                                fontSize = 13.sp
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 2
                        )
                    }
                }
                repeat(3 - rowOptions.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun AccentColorSection(accentColor: String, onChange: (String) -> Unit) {
    Text(
        "Cor dos botões, dos seletores marcados e do balão das suas mensagens.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(10.dp))
    ColorChoiceRow(ACCENT_OPTIONS, accentColor, onChange)
    Spacer(Modifier.height(12.dp))
    // Prévia
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            shape = RoundedCornerShape(22.dp, 22.dp, 7.dp, 22.dp),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ) {
            Text(
                "Assim fica a sua mensagem",
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

private val WALLPAPER_COLOR_OPTIONS = listOf(
    "" to "Sem papel de parede",
    "#101418" to "Cinza escuro",
    "#0E1A2B" to "Azul noite",
    "#12241A" to "Verde escuro",
    "#211631" to "Roxo escuro",
    "#2B1A12" to "Marrom escuro",
    "#F2EFE9" to "Creme claro",
    "#E8F0E9" to "Verde claro",
    "#E9EEF7" to "Azul claro"
)

@Composable
private fun WallpaperSection(
    wallpaperColor: String,
    onColorChange: (String) -> Unit,
    wallpaperUri: String,
    onUriChange: (String) -> Unit
) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            Folders.takePersistable(context, uri)
            onUriChange(uri.toString())
        }
    }
    Text(
        "Fundo atrás das mensagens da conversa: uma cor ou uma imagem sua.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(10.dp))
    ColorChoiceRow(WALLPAPER_COLOR_OPTIONS, wallpaperColor) { hex ->
        onColorChange(hex)
        if (hex.isNotBlank()) onUriChange("")
    }
    Spacer(Modifier.height(14.dp))
    Button(
        onClick = { picker.launch(arrayOf("image/*")) },
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) {
        Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(if (wallpaperUri.isBlank()) "Escolher imagem" else "Trocar imagem")
    }
    if (wallpaperUri.isNotBlank()) {
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { onUriChange("") },
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) { Text("Remover imagem") }
    }
}

@Composable
private fun ChoiceListSection(
    description: String,
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Text(
        description,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(10.dp))
    options.forEach { (id, label) ->
        val isSelected = selected == id
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelect(id) }
                .padding(horizontal = 6.dp, vertical = 13.dp)
        ) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                ),
                modifier = Modifier.weight(1f)
            )
            if (isSelected) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = "Selecionado",
                    tint = Color(0xFF4ADE80)
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    }
}

@Composable
private fun BubbleStyleSection(bubbleStyle: String, onChange: (String) -> Unit) {
    ChoiceListSection(
        description = "Formato do bloco das mensagens.",
        options = listOf(
            "arredondado" to "Arredondado (padrão)",
            "quadrado" to "Quadrado",
            "sem" to "Sem balão (só o texto)"
        ),
        selected = bubbleStyle,
        onSelect = onChange
    )
    Spacer(Modifier.height(16.dp))
    // Prévia dos dois lados
    Row(Modifier.fillMaxWidth()) {
        Surface(
            shape = when (bubbleStyle) {
                "quadrado" -> RoundedCornerShape(6.dp)
                "sem" -> RoundedCornerShape(0.dp)
                else -> RoundedCornerShape(22.dp, 22.dp, 22.dp, 7.dp)
            },
            color = if (bubbleStyle == "sem") Color.Transparent
            else MaterialTheme.colorScheme.surface,
            contentColor = if (bubbleStyle == "sem") {
                MaterialTheme.colorScheme.onBackground
            } else MaterialTheme.colorScheme.onSurface
        ) {
            Text(
                "Resposta da IA",
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            shape = when (bubbleStyle) {
                "quadrado" -> RoundedCornerShape(6.dp)
                "sem" -> RoundedCornerShape(0.dp)
                else -> RoundedCornerShape(22.dp, 22.dp, 7.dp, 22.dp)
            },
            color = if (bubbleStyle == "sem") Color.Transparent
            else MaterialTheme.colorScheme.primary,
            contentColor = if (bubbleStyle == "sem") {
                MaterialTheme.colorScheme.onBackground
            } else MaterialTheme.colorScheme.onPrimary
        ) {
            Text(
                "Sua mensagem",
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp),
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
private fun AvatarsSection(
    showAvatars: Boolean,
    onShowAvatarsChange: (Boolean) -> Unit,
    userAvatarUri: String,
    onUserAvatarUriChange: (String) -> Unit,
    aiAvatarUri: String,
    onAiAvatarUriChange: (String) -> Unit
) {
    val context = LocalContext.current
    var pickingForUser by remember { mutableStateOf(true) }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            Folders.takePersistable(context, uri)
            if (pickingForUser) onUserAvatarUriChange(uri.toString())
            else onAiAvatarUriChange(uri.toString())
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "Mostrar avatares nas mensagens",
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                "Uma fotinha redonda ao lado de cada mensagem, sua e da IA.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = showAvatars, onCheckedChange = onShowAvatarsChange)
    }
    Spacer(Modifier.height(16.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        MessageAvatar(userAvatarUri, isUser = true)
        Spacer(Modifier.width(12.dp))
        Text("Seu avatar", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = {
            pickingForUser = true
            picker.launch(arrayOf("image/*"))
        }) { Text(if (userAvatarUri.isBlank()) "Escolher foto" else "Trocar") }
        if (userAvatarUri.isNotBlank()) {
            IconButton(onClick = { onUserAvatarUriChange("") }) {
                Icon(Icons.Filled.Delete, contentDescription = "Remover seu avatar")
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        MessageAvatar(aiAvatarUri, isUser = false)
        Spacer(Modifier.width(12.dp))
        Text("Avatar da IA", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        OutlinedButton(onClick = {
            pickingForUser = false
            picker.launch(arrayOf("image/*"))
        }) { Text(if (aiAvatarUri.isBlank()) "Escolher foto" else "Trocar") }
        if (aiAvatarUri.isNotBlank()) {
            IconButton(onClick = { onAiAvatarUriChange("") }) {
                Icon(Icons.Filled.Delete, contentDescription = "Remover avatar da IA")
            }
        }
    }
}

@Composable
private fun SpacingSection(messageSpacing: String, onChange: (String) -> Unit) {
    ChoiceListSection(
        description = "Distância entre uma mensagem e outra na conversa.",
        options = listOf(
            "juntinhas" to "Juntinhas",
            "normal" to "Normal",
            "separadas" to "Separadas"
        ),
        selected = messageSpacing,
        onSelect = onChange
    )
}
