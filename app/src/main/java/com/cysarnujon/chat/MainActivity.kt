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
import androidx.compose.runtime.snapshotFlow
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
import com.cysarnujon.chat.net.ChatRetry
import com.cysarnujon.chat.net.StreamOutcome
import com.cysarnujon.chat.net.ToolCall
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
import com.cysarnujon.chat.ui.ConversationScroll
import com.cysarnujon.chat.ui.extractPreviewLinks
import com.cysarnujon.chat.ui.applyHighlights
import com.cysarnujon.chat.ui.extractYouTubeVideos
import com.cysarnujon.chat.ui.markdownToAnnotated
import com.cysarnujon.chat.ui.rememberFontFamily
import com.cysarnujon.chat.control.ActionSteps
import com.cysarnujon.chat.control.AgentContext
import com.cysarnujon.chat.control.AgentFailures
import com.cysarnujon.chat.control.FailureCore
import com.cysarnujon.chat.control.AgentTeam
import com.cysarnujon.chat.control.AgentWork
import com.cysarnujon.chat.control.Orchestrator
import com.cysarnujon.chat.control.ChatNotificationListener
import com.cysarnujon.chat.control.CommandToggles
import com.cysarnujon.chat.control.FailureLog
import com.cysarnujon.chat.control.GithubTools
import com.cysarnujon.chat.control.Notebook
import com.cysarnujon.chat.control.PhoneControl
import com.cysarnujon.chat.control.PhoneControlService
import com.cysarnujon.chat.control.ScreenMarkers
import com.cysarnujon.chat.control.JoystickOverlay
import com.cysarnujon.chat.control.Lista4
import com.cysarnujon.chat.ui.AvisosSection
import com.cysarnujon.chat.ui.CommandsSection
import com.cysarnujon.chat.ui.FailureLogSection
import com.cysarnujon.chat.ui.ActionPageItem
import com.cysarnujon.chat.ui.ActionPageState
import com.cysarnujon.chat.ui.ActionsPage
import com.cysarnujon.chat.ui.SaveFolderSection
import com.cysarnujon.chat.ui.UpdateSection
import com.cysarnujon.chat.ui.PromptsSection
import com.cysarnujon.chat.ui.UsageSection
import com.cysarnujon.chat.ui.AnswersSection
import com.cysarnujon.chat.ui.BackupSection
import com.cysarnujon.chat.ui.SecuritySection
import com.cysarnujon.chat.ui.VoiceSettingsSection
import com.cysarnujon.chat.ui.FutureIdeasSection
import com.cysarnujon.chat.ui.ProviderCard
import com.cysarnujon.chat.ui.ThemeCard
import com.cysarnujon.chat.ui.ThemeExtras
import com.cysarnujon.chat.ui.ThemeExtrasSection
import com.cysarnujon.chat.ui.themeExtrasFromJson
import com.cysarnujon.chat.ui.themeExtrasToJson
import com.cysarnujon.chat.ui.AccentColorSection
import com.cysarnujon.chat.ui.WallpaperSection
import com.cysarnujon.chat.ui.BubbleStyleSection
import com.cysarnujon.chat.ui.AvatarsSection
import com.cysarnujon.chat.ui.SpacingSection
import com.cysarnujon.chat.ui.AgentAvatarView
import com.cysarnujon.chat.ui.EquipeSection
import com.cysarnujon.chat.ui.GruposSection
import com.cysarnujon.chat.ui.IniciativaSection
import com.cysarnujon.chat.ui.TopicosSection
import com.cysarnujon.chat.ui.SidebarContent
import com.cysarnujon.chat.control.ScreenVision
import com.cysarnujon.chat.control.TaskResume
import com.cysarnujon.chat.control.TvControl
import com.cysarnujon.chat.control.TrevorEmail
import com.cysarnujon.chat.voice.CallBubbleService
import com.cysarnujon.chat.voice.CallModes
import com.cysarnujon.chat.voice.WakeWordService
import com.cysarnujon.chat.voice.CallForegroundService
import com.cysarnujon.chat.voice.GeminiLiveCall
import com.cysarnujon.chat.voice.LiveCamera
import com.cysarnujon.chat.voice.PcmPlayer
import com.cysarnujon.chat.voice.CallAudioRoute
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


// Resgate do JSON de ação (v3.23.26): na conversa por texto a
// chamada de ferramenta vem como JSON escrito pelo modelo.
// Modelo fraco erra a pontuação do fim (aspa/chave a mais ou a
// menos) e antes o aplicativo desistia em silêncio e mostrava o
// texto cru na conversa. Agora: leitura tolerante, conserto só
// de pontuação do fim, nunca inventando conteúdo.

/** Tira cerca de markdown (```json ... ```) em volta do JSON. */
private fun stripJsonFence(text: String): String {
    var t = text.trim()
    if (t.startsWith("```")) {
        t = t.substringAfter("\n", "").trim()
        if (t.endsWith("```")) t = t.dropLast(3).trim()
    }
    return t
}

/** Separador título/detalhe da ação guardada (v3.23.27). */
private const val ACTION_DETAIL_SEP = "\u0001DETALHE\u0001"

/** Título da ação guardada, sem o detalhe. */
private fun actionTitleOf(entry: String): String =
    entry.substringBefore(ACTION_DETAIL_SEP)

/** Detalhe guardado da ação, para abrir ao tocar. */
private fun actionDetailOf(entry: String): String =
    entry.substringAfter(ACTION_DETAIL_SEP, "")
/**
 * Título e detalhe de um passo ao vivo (v3.23.36), os mesmos do
 * bloco da conversa, agora usados também na página própria das
 * ações.
 */
private fun liveStepTitle(step: ActionSteps.Step): String = when (step.status) {
    ActionSteps.Status.FAZENDO -> "Fazendo: " + step.title
    ActionSteps.Status.NAO_CONSEGUI ->
        "Não consegui: " + step.title.removeSuffix("...")
    ActionSteps.Status.CONFIRMACAO ->
        "Esperando sua confirmação: " + step.title.removeSuffix("...")
    ActionSteps.Status.FEITO -> step.title.removeSuffix("...")
}
private fun liveStepDetail(step: ActionSteps.Step): String =
    listOf(step.origin, step.detail)
        .filter { it.isNotBlank() }
        .joinToString("\n\n")
        .ifBlank {
            when (step.status) {
                ActionSteps.Status.FAZENDO ->
                    "Executando agora: " + step.title
                ActionSteps.Status.CONFIRMACAO ->
                    "Parou esperando sua confirmação."
                else -> "Sem detalhe guardado desta ação."
            }
        }

/** Ferramentas conhecidas no formato solto nome {args} (v3.23.28). */
private val LOOSE_TOOL_NAMES = setOf(
    "atualizar_aplicativo", "chamar_agente", "criar_agente",
    "gerar_avatar_agente", "tarefa_segundo_plano",
    "registrar_iniciativa", "resumo_do_dia",
    "propor_habilidade", "propor_correcao_habilidade",
    "plano_tarefa", "pesquisa_profunda", "buscar_conversas",
    "foco_pesquisa", "organizar_topicos", "github_ler",
    "github_propor_correcao", "github_enviar_correcao",
    "github_criar_branch", "github_escrever_arquivo",
    "github_editar_arquivo", "github_abrir_pr",
    "github_status_pr", "github_aguardar_actions",
    "github_mesclar_pr",
    "abrir_aplicativo", "tocar", "tocar_longo", "escrever",
    "deslizar", "voltar", "captura_tela", "ver_tela",
    "listar_pasta", "ler_nota", "pesquisar_internet",
    "encerrar_chamada", "notebook_status",
    "notebook_executar", "notebook_listar", "notebook_ler",
    "notebook_escrever", "notebook_mouse", "notebook_teclas",
    "notebook_tela", "tv_status", "tv_tecla", "tv_volume",
    "tv_ligar_desligar", "tv_abrir_aplicativo", "tv_entrada",
    "tv_texto", "tv_sequencia"
)

private val LOOSE_ACTION_REGEX = Regex(
    "^([a-z][a-z0-9_]*)\\s*\\{([\\s\\S]*)\\}\\.?$"
)

/** O texto tenta ser uma ação, em JSON ou solta (v3.23.28)? */
private fun attemptedActionJson(text: String): Boolean {
    val t = stripJsonFence(text)
    if (t.contains("\"agente_acao\"") ||
        t.contains("\"notebook_acao\"") ||
        t.contains("\"tv_acao\"")
    ) return true
    val m = LOOSE_ACTION_REGEX.matchEntire(t.trim())
        ?: return false
    return m.groupValues[1] in LOOSE_TOOL_NAMES
}

/**
 * O pedido parece tarefa para executar (criar, editar,
 * corrigir, fazer...) em vez de pergunta para responder?
 * Usado pelo loop nativo: se ela respondeu só texto sem
 * chamar ferramenta nenhuma num pedido assim, o app
 * cobra a execução em vez de aceitar a conversa como fim.
 */
/**
 * Dica de modelo quando o modelo escolhido não chamou ferramenta
 * nenhuma (v3.23.46). Roteadores automáticos trocam de modelo a
 * cada pedido, o que quebra uma tarefa de vários passos.
 */
private fun toolModelHint(model: String): String {
    val m = model.lowercase()
    val router = m == "openrouter/free" || m.startsWith("kilo-auto")
    return if (router) {
        " O modelo escolhido ($model) é um roteador automático: " +
            "ele troca de modelo a cada pedido e muitos não aceitam " +
            "ferramentas. Para tarefa no GitHub escolha um modelo " +
            "fixo e grande, como gpt-oss-120b (Groq, Cloudflare ou " +
            "OVHcloud)."
    } else {
        " Para tarefa no GitHub prefira um modelo grande e fixo, " +
            "como gpt-oss-120b (Groq, Cloudflare ou OVHcloud); " +
            "modelos pequenos (lite, lightning, nano, 20b) " +
            "costumam falhar em tarefas de vários passos."
    }
}

/**
 * Tarefa guardada que o app pode continuar sozinho (v3.23.50): a que
 * estava rodando quando o app foi fechado, ou a que parou por queda de
 * rede/cota/sobrecarga. A que espera o Sim dele não continua sozinha.
 */
private fun autoResumable(snap: TaskResume.Snapshot): Boolean {
    if (snap.status == "rodando") return true
    if (snap.status != "interrompida") return false
    return isConnectionError(snap.note) ||
        snap.note.contains("(429)") || snap.note.contains("(503)") ||
        snap.note.contains("(502)") || snap.note.contains("(504)")
}

/** Erro de conexão (rede caiu, resposta interrompida). */
private fun isConnectionError(text: String): Boolean {
    val t = text.lowercase()
    return "não consegui conectar" in t || "interrompida" in t ||
        "verifique sua internet" in t || "verifique a internet" in t
}

/** Texto curto da notificação "Chat trabalhando" (v3.23.50). */
private fun workNoteFor(streamingText: String): String {
    val t = streamingText.trim()
    return when {
        t.isEmpty() -> "Pensando..."
        t.startsWith("⏳") -> t.removePrefix("⏳").trim().lines().first().take(120)
        else -> "Escrevendo a resposta..."
    }
}

private fun looksLikeTaskRequest(text: String): Boolean {
    val t = text.lowercase()
    if (t.isBlank()) return false
    val verbs = listOf(
        "criar", "crie", "cria ", "editar", "edite", "edita ",
        "corrigir", "corrija", "corrige ", "alterar", "altere",
        "alterar ", "mudar", "mude", "adicionar", "adicione",
        "remover", "remova", "apagar", "apague", "implementar",
        "implemente", "construir", "construa", "desenvolver",
        "desenvolva", "montar", "monte", "fazer", "faça ",
        "atualizar", "atualize", "ajustar", "ajuste",
        "refatorar", "incluir", "inclua", "trocar", "troque",
        "instalar", "executar", "execute", "organizar",
        "organize", "planejar", "planeje"
    )
    if (verbs.any { it in t }) return true
    val nouns = listOf(
        "projeto", "tela", "aba", "botão", "botao", "recurso",
        "funcionalidade", "arquivo", "página", "pagina"
    )
    return nouns.any { it in t } &&
        Regex("\\b(cria|criar|edita|editar|corrige|corrigir|faz|fazer|monta|montar|adiciona|adicionar|muda|mudar|altera|alterar)\\b")
            .containsMatchIn(t)
}

/**
 * Resgate do formato solto (v3.23.28): o modelo respondeu
 * "atualizar_aplicativo {confirmado=true}" em texto, sem a
 * chave agente_acao. Vira ação de verdade, com os argumentos
 * lidos sem inventar conteúdo; null se não der para ler.
 */
private fun extractLooseAction(
    text: String
): org.json.JSONObject? {
    val t = stripJsonFence(text).trim()
    val m = LOOSE_ACTION_REGEX.matchEntire(t) ?: return null
    val name = m.groupValues[1]
    if (name !in LOOSE_TOOL_NAMES) return null
    val inside = m.groupValues[2].trim()
    val args = org.json.JSONObject()
    if (inside.isNotBlank()) {
        val asJson = try {
            org.json.JSONObject("{$inside}")
        } catch (_: Exception) {
            null
        }
        if (asJson != null) {
            val keys = asJson.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                args.put(k, asJson.opt(k))
            }
        } else {
            // chave=valor separados por vírgula, sem vírgula
            // dentro de aspas nem de colchetes/chaves.
            val parts = mutableListOf<String>()
            var depth = 0
            var inString = false
            var start = 0
            for (i in inside.indices) {
                val c = inside[i]
                when {
                    c == '"' -> inString = !inString
                    !inString && (c == '{' || c == '[') ->
                        depth++
                    !inString && (c == '}' || c == ']') ->
                        depth--
                    !inString && depth == 0 && c == ',' -> {
                        parts.add(inside.substring(start, i))
                        start = i + 1
                    }
                }
            }
            parts.add(inside.substring(start))
            for (part in parts) {
                val eq = part.indexOf('=')
                val colon = part.indexOf(':')
                val sep = when {
                    eq > 0 && (colon < 0 || eq < colon) -> eq
                    colon > 0 -> colon
                    else -> return null
                }
                val key = part.substring(0, sep).trim()
                    .trim('"', '\'')
                if (!Regex("[a-zA-Z_][a-zA-Z0-9_]*")
                        .matches(key)
                ) return null
                val raw = part.substring(sep + 1).trim()
                val value: Any = when {
                    raw == "true" -> true
                    raw == "false" -> false
                    raw.toLongOrNull() != null ->
                        raw.toLong()
                    raw.toDoubleOrNull() != null ->
                        raw.toDouble()
                    raw.length >= 2 &&
                        raw.first() == '"' &&
                        raw.last() == '"' ->
                        raw.substring(1, raw.length - 1)
                    raw.length >= 2 &&
                        raw.first() == '\'' &&
                        raw.last() == '\'' ->
                        raw.substring(1, raw.length - 1)
                    raw.startsWith("{") ||
                        raw.startsWith("[") -> try {
                        org.json.JSONTokener(raw).nextValue()
                    } catch (_: Exception) {
                        return null
                    }
                    raw.isNotBlank() -> raw
                    else -> return null
                }
                args.put(key, value)
            }
        }
    }
    return org.json.JSONObject()
        .put("nome", name)
        .put("argumentos", args)
}

/**
 * Texto chegando no streaming já parece JSON de ação? Nesse
 * caso ele fica escondido e aparece o cartão de execução, em
 * vez do JSON cru ao vivo (v3.23.26).
 */
private fun looksLikeActionJson(text: String): Boolean {
    val t = stripJsonFence(text).trimStart()
    // Formato solto chegando: nome_da_ferramenta {...
    val looseHead = Regex("^([a-z][a-z0-9_]*)\\s*\\{")
        .find(t)
    if (looseHead != null &&
        looseHead.groupValues[1] in LOOSE_TOOL_NAMES
    ) return true
    if (!t.startsWith("{")) return false
    if (attemptedActionJson(t)) return true
    // Começo parcial, ainda chegando: {"agente... ou {"tv...
    val head = t.replace(" ", "").replace("\n", "")
    return listOf(
        "{\"agente_acao\"", "{\"notebook_acao\"", "{\"tv_acao\""
    ).any { it.startsWith(head) && head.length >= 3 }
}

/**
 * Objeto JSON balanceado a partir de [start], contando chaves
 * e colchetes fora das aspas. Devolve null se não fechar.
 * É isto que salva o caso da captura: JSON certo seguido de
 * aspa e chave a mais — o objeto fecha antes do lixo do fim.
 */
private fun balancedJsonObject(
    text: String, start: Int
): String? {
    val stack = mutableListOf<Char>()
    var inString = false
    var escaped = false
    var i = start
    while (i < text.length) {
        val c = text[i]
        if (inString) {
            when {
                escaped -> escaped = false
                c == '\\' -> escaped = true
                c == '"' -> inString = false
            }
        } else when (c) {
            '"' -> inString = true
            '{', '[' -> stack.add(c)
            '}', ']' -> {
                val open = stack.lastOrNull() ?: return null
                if ((c == '}' && open != '{') ||
                    (c == ']' && open != '[')
                ) return null
                stack.removeAt(stack.lastIndex)
                if (stack.isEmpty()) {
                    return text.substring(start, i + 1)
                }
            }
        }
        i++
    }
    return null
}

/**
 * Fechamentos que faltam no fim, ou null se o texto cortou no
 * meio de uma string ou tem fechamento trocado. Cortou no
 * meio do conteúdo: não executa, nunca inventa o resto.
 */
private fun jsonClosers(text: String): String? {
    val stack = mutableListOf<Char>()
    var inString = false
    var escaped = false
    for (c in text) {
        if (inString) {
            when {
                escaped -> escaped = false
                c == '\\' -> escaped = true
                c == '"' -> inString = false
            }
        } else when (c) {
            '"' -> inString = true
            '{', '[' -> stack.add(c)
            '}', ']' -> {
                val open = stack.lastOrNull() ?: return null
                if ((c == '}' && open != '{') ||
                    (c == ']' && open != '[')
                ) return null
                stack.removeAt(stack.lastIndex)
            }
        }
    }
    if (inString) return null
    return stack.reversed().joinToString("") {
        if (it == '{') "}" else "]"
    }
}

/** Lê e valida: ação presente, nome preenchido, argumentos objeto. */
private fun parseActionObject(candidate: String): org.json.JSONObject? {
    val root = try {
        org.json.JSONObject(candidate)
    } catch (_: Exception) {
        return null
    }
    val action = root.optJSONObject("notebook_acao")
        ?: root.optJSONObject("tv_acao")
        ?: root.optJSONObject("agente_acao")
        ?: return null
    if (action.optString("nome").isBlank()) return null
    if (action.has("argumentos") &&
        action.optJSONObject("argumentos") == null
    ) return null
    return action
}

/**
 * Acha a ação no texto do modelo, com resgate (v3.23.26):
 * cerca de markdown fora, objeto balanceado, vírgula sobrando
 * antes de fechar fora, e conserto só da pontuação do fim
 * (tirar aspa/chave/vírgula sobrando, fechar o que faltou).
 * Null se não der sem inventar conteúdo.
 */
private fun extractActionJson(
    text: String
): org.json.JSONObject? {
    val cleaned = stripJsonFence(text)
    if (!attemptedActionJson(cleaned)) return null
    val candidates = mutableListOf<String>()
    var from = 0
    var starts = 0
    while (starts < 5) {
        val idx = cleaned.indexOf('{', from)
        if (idx < 0) break
        starts++
        from = idx + 1
        // Só começo de objeto que traz a chave da ação perto.
        val ahead = cleaned.substring(
            idx, minOf(cleaned.length, idx + 60)
        )
        if (!attemptedActionJson(ahead)) continue
        balancedJsonObject(cleaned, idx)?.let {
            candidates.add(it)
        }
        candidates.add(cleaned.substring(idx))
    }
    candidates.add(cleaned)
    for (base in candidates) {
        // Vírgula sobrando antes de } ou ] é pontuação, não
        // conteúdo: pode tirar.
        val noTrailingComma = base.replace(
            Regex(",\\s*([}\\]])"), "$1"
        )
        for (seed in listOf(base, noTrailingComma)) {
            var cur = seed.trim()
            repeat(17) {
                parseActionObject(cur)?.let { return it }
                jsonClosers(cur)?.let { closers ->
                    if (closers.isNotEmpty()) {
                        parseActionObject(cur + closers)
                            ?.let { return it }
                    }
                }
                val last = cur.lastOrNull() ?: return@repeat
                if (last !in ",}]\"") return@repeat
                cur = cur.dropLast(1).trimEnd()
            }
        }
    }
    return null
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

    // Fluidez (v3.23.7): o texto da caixa fica num estado próprio,
    // lido só pelo Composer. Antes cada letra digitada recompunha a
    // tela inteira da conversa, balões incluídos.
    val inputState = remember { mutableStateOf("") }
    // Citação pendente (trecho selecionado ou mensagem arrastada), mostrada acima da caixa de digitar.
    var pendingQuote by remember { mutableStateOf<Pair<String, String>?>(null) } // autor to trecho
    val pendingAttachments = remember { mutableStateListOf<Attachment>() }
    var attachSheetOpen by remember { mutableStateOf(false) }
    var cameraPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var sending by remember { mutableStateOf(false) }
    // Execuções ao vivo (v3.23.24): quando a resposta atual
    // começou, para o cartão mostrar só os processos dela.
    var sendingStartedAt by remember { mutableStateOf(0L) }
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
    // v3.23.21: aba inicial do Cérebro e de Avisos, para ela abrir
    // direto em Iniciativa/Prompts prontos e em Não consegui/
    // Projetos futuros/Comandos, que mudaram de lugar.
    var brainInitialTab by remember { mutableStateOf("Memória") }
    var avisosInitialTab by remember { mutableStateOf("avisos") }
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
    // Página própria das ações (v3.23.36): tocar em "Ver todas
    // as ações" abre esta tela cheia, em vez de crescer o
    // bloco dentro da conversa (o que fechava o aplicativo).
    // "live" = bloco ao vivo; outro valor = id da mensagem.
    var actionsPageSource by remember {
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
    // Pesquisa não pede permissão (v3.23.31, pedido
    // dele): sem confirmação pendente de pesquisa.
    var resumeNote by remember { mutableStateOf("") }
    // Autonomia (v3.23.38): tarefa guardada para continuar de onde
    // parou, e de onde veio a resposta quando houve nova tentativa
    // ou troca automática de provedor.
    var taskResume by remember {
        mutableStateOf<TaskResume.Snapshot?>(null)
    }
    // v3.23.49: agente que fala com o modelo nesta rodada quando o
    // Principal passa a tarefa a um especialista.
    var agentOverrideForStream by remember {
        mutableStateOf<AgentType?>(null)
    }
    // v3.23.50: retomada automática ao abrir/voltar ao app, sem
    // precisar tocar em Continuar.
    var autoResumeSnap by remember {
        mutableStateOf<TaskResume.Snapshot?>(null)
    }
    var autoReplyConvId by remember { mutableStateOf<String?>(null) }
    var foregroundReturns by remember { mutableStateOf(0) }
    var lastAutoRetryMessageId by remember { mutableStateOf("") }
    var streamViaNote by remember { mutableStateOf("") }
    var streamFallbackTried by remember { mutableStateOf(false) }
    var streamUsedProviderId by remember { mutableStateOf("") }
    var streamUsedModel by remember { mutableStateOf("") }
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
    // Lista 4: proposta genérica por texto (habilidade)
    // aguardando Sim/Não: nome + args. Pesquisa não
    // entra aqui: roda direto (v3.23.31).
    var pendingLista4Text by remember {
        mutableStateOf<Pair<String, String>?>(null)
    }
    // Permissão por ferramenta e ação genérica aguardando
    // Sim/Não (v3.23.28): nome + argumentos guardados, para
    // botão, sim digitado e sim falado executarem a mesma
    // ação 1 vez. Sem isto, o texto interno da trava vazava
    // para a conversa e o sim digitado não destravava.
    var pendingToolText by remember {
        mutableStateOf<Pair<String, String>?>(null)
    }
    // Ponte para answerChoice, declarada mais abaixo:
    // o sim digitado em sendMessage chama por aqui.
    var answerChoiceRef by remember {
        mutableStateOf<((Boolean) -> Unit)?>(null)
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
        // v3.23.41: ao abrir o app, verifica se saiu versão
        // nova (no máximo 1x a cada 12h) e avisa por
        // notificação, sem ele precisar caçar o botão.
        // v3.23.45: agenda também a verificação
        // periódica em segundo plano (1h, com rede),
        // que roda mesmo com o app fechado.
        Updater.enqueuePeriodicCheck(context)
        scope.launch(Dispatchers.IO) {
            Updater.maybeNotifyUpdate(context)
        }
        PhoneControl.onUnderstandingChange = { line ->
            scope.launch { understandingLine = line }
        }
        PhoneControl.onActionLog = { entry, detail ->
            scope.launch {
                // Detalhe guardado junto da ação
                // (v3.23.27), separado por marcador
                // raro; a tela abre ao tocar. Sem
                // segredo: limpo e cortado aqui.
                val cleanDetail = ActionSteps
                    .sanitizeDetail(detail).take(1400)
                pendingCallActions.add(
                    if (cleanDetail.isBlank()) entry
                    else entry + ACTION_DETAIL_SEP +
                        cleanDetail
                )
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
                // Controlar celular desativado (v3.23.30):
                // o indicador de controle não liga mais.
                controllingPhone = false
                controlAction = action
                if (callActive) {
                    CallForegroundService.start(
                        context,
                        callStatus.ifBlank {
                            "Chamada de voz em andamento"
                        }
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
        return listOf(base, diary, aprender)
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

    /**
     * Próxima proposta da fila do GitHub (v3.23.29):
     * apresenta para o Sim/Não dele, 1 por vez.
     */
    fun presentNextGithubProposal(): Boolean {
        GithubTools.touch(context)
        val text = GithubTools.nextProposalText()
            ?: return false
        PhoneControl.armGithubProposal()
        pendingLista4Text =
            "github_propor_correcao" to "{}"
        pendingChoiceLabel = "Confirmar?"
        val conv = ensureConversation()
        conv.messages.add(
            ChatMessage(
                role = "assistant",
                text = "Próxima proposta da fila, " +
                    "guardada neste aparelho:\n\n" +
                    text +
                    "\n\nToque em Sim ou Não " +
                    "aqui embaixo.",
                execStatus = "Esperando sua confirmação"
            )
        )
        conv.updatedAt = System.currentTimeMillis()
        messagesVersion++
        persistConversations()
        return true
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
     * aviso ao terminar/falhar só na aba Tópicos (v3.23.32,
     * nunca na conversa), erro no Não consegui e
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
                Lista4.addTopicNotice(
                    context,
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
                Lista4.addTopicNotice(
                    context,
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
            "O resultado fica na aba Tópicos, sem aviso " +
            "aqui na conversa; perguntar se já organizou " +
            "só consulta, sem lançar de novo."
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
        // v3.23.49: o agente Principal vira o padrão uma vez, ao
        // atualizar. Depois disso a escolha no seletor é dele.
        val principalPrefs = context.getSharedPreferences(
            "agente_principal", Context.MODE_PRIVATE
        )
        if (!principalPrefs.getBoolean("padrao_aplicado", false)) {
            agentId = Orchestrator.PRINCIPAL_ID
            store.setAgent(Orchestrator.PRINCIPAL_ID)
            principalPrefs.edit().putBoolean("padrao_aplicado", true).apply()
        }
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
        // Tarefa em andamento (v3.23.38): se o aplicativo fechou ou a
        // internet caiu no meio de uma tarefa, oferece continuar.
        taskResume = TaskResume.load(context)?.takeIf {
            it.resumable()
        }
        // v3.23.50: tarefa cortada (app fechado ou rede caída)
        // continua sozinha; só a que espera o Sim dele fica no
        // aviso com o botão Continuar.
        taskResume?.takeIf { autoResumable(it) }?.let { snap ->
            autoResumeSnap = snap
            taskResume = null
        }
        if (autoResumeSnap == null) {
            autoReplyConvId = AgentWork.pendingConversation(context)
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
     * Ação sensível (v3.23.34): quando a ferramenta pede
     * confirmação, guarda a pendência (Sim/Não) e devolve o texto
     * que pergunta. Devolve null quando pode seguir sem perguntar.
     */
    fun handleConfirmationNeeded(
        name: String,
        args: org.json.JSONObject,
        result: org.json.JSONObject
    ): String? {
        if (!result.optBoolean("precisa_confirmacao", false)) return null
        // Atualizar já executado (instalação aberta no Android ou tela
        // de permissão aberta) não pede Sim aqui: a confirmação é o
        // toque em Instalar, na tela do sistema.
        if (name == "atualizar_aplicativo" &&
            !result.optBoolean("permissao_pergunta", false)
        ) return null
        if (name == "criar_agente") {
            // Proposta conferida + Sim dele na tela (Lista 3, item 6).
            pendingAgentCreate = args.toString()
            pendingChoiceLabel = "Salvar o agente " +
                args.optString("nome") + "?"
            return "Montei o agente novo para você conferir:\n\n" +
                result.optString("proposta") +
                "\n\nSalvar esse agente? Toque em Sim ou Não aqui " +
                "embaixo. Se quiser mudar algo, toque Não e me diga " +
                "o que ajustar."
        }
        if (name in setOf(
                "propor_habilidade",
                "propor_correcao_habilidade",
                "github_propor_correcao",
                "github_enviar_correcao"
            )
        ) {
            pendingLista4Text = name to args.toString()
            pendingChoiceLabel = "Confirmar?"
            return result.optString("proposta")
                .ifBlank { result.optString("falar") }
                .ifBlank { result.optString("mensagem") } +
                "\n\nToque em Sim ou Não aqui embaixo."
        }
        if (name in Notebook.toolNames) {
            pendingNotebookText = name to args.toString()
            pendingChoiceLabel = "Confirmar no notebook?"
            return "Isso é uma ação sensível no notebook. Você " +
                "confirma? Toque em Sim ou Não aqui embaixo."
        }
        // Permissão por ferramenta e ação genérica (v3.23.28):
        // pergunta própria para mostrar, botões Sim/Não e ação
        // guardada. O texto interno da trava nunca entra na conversa.
        pendingToolText = name to args.toString()
        val question = result.optString("falar")
            .ifBlank { result.optString("proposta") }
            .ifBlank { "Posso fazer isso?" }
        pendingChoiceLabel = question
        return question + "\n\nToque em Sim ou Não aqui embaixo, " +
            "ou responda sim ou não."
    }

    /**
     * Uma chamada de chat sem novas tentativas (v3.23.38). O contador
     * de uso soma uma vez por chamada de verdade.
     */
    suspend fun streamOnceRaw(
        p: Provider,
        m: String,
        history: List<ChatMessage>,
        folderContext: String,
        extraWebContext: String,
        tools: org.json.JSONArray?,
        wireTail: List<org.json.JSONObject>?,
        onDelta: (String) -> Unit
    ): StreamOutcome {
        val key = store.getKey(p.id).orEmpty()
        countUsage(p.id)
        var text = ""
        var calls: List<ToolCall> = emptyList()
        var errorText: String? = null
        var errorCode = 0
        try {
            ChatApi.streamChat(
                provider = p,
                apiKey = key,
                accountId = store.getExtra(p.id),
                model = m,
                agent = agentOverrideForStream ?: freshAgent(),
                history = history,
                webSearch = webSearch,
                folderContext = folderContext,
                temperature = temperature,
                memoryText = memoryText,
                brainText = brainText(),
                extraWebContext = extraWebContext,
                tools = tools,
                wireTail = wireTail ?: emptyList()
            ).collect { event ->
                when (event) {
                    is StreamEvent.Delta -> onDelta(event.text)
                    is StreamEvent.ToolCalls -> calls = event.calls
                    is StreamEvent.Done -> text = event.fullText
                    is StreamEvent.Error -> {
                        errorText = event.messagePt
                        errorCode = event.code
                    }
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            errorText = "Não consegui conectar com o ${p.name}. " +
                "Verifique a internet e tente de novo."
            errorCode = 0
        }
        return StreamOutcome(text, calls, errorText, errorCode, p, m)
    }

    /**
     * Nova tentativa automática (v3.23.38): 503, 429, outros 5xx e
     * queda de rede tentam de novo com espera crescente (2s, 5s,
     * 10s, 20s) mostrando na tela que está tentando. Se continuar
     * falhando, troca para outro provedor pronto (com chave salva)
     * antes de mostrar erro.
     */
    suspend fun streamWithRetry(
        baseProvider: Provider,
        baseModel: String,
        history: List<ChatMessage>,
        folderContext: String,
        extraWebContext: String,
        tools: org.json.JSONArray?,
        wireTail: List<org.json.JSONObject>?,
        onDelta: (String) -> Unit,
        onReset: () -> Unit
    ): StreamOutcome {
        streamViaNote = ""
        streamFallbackTried = false
        streamUsedProviderId = baseProvider.id
        streamUsedModel = baseModel
        val waits = ChatRetry.waitsMs
        suspend fun tryProvider(
            p: Provider,
            m: String,
            tries: Int
        ): StreamOutcome {
            var last = StreamOutcome(
                "", emptyList(),
                "Algo deu errado ao falar com o ${p.name}. Tente de novo.",
                0, p, m
            )
            for (i in 0 until tries) {
                if (i > 0) {
                    val waitMs = waits[(i - 1).coerceAtMost(waits.size - 1)]
                    val secs = (waitMs / 1000L).toInt()
                    val why = when (last.errorCode) {
                        429 -> "sem cota agora (429)"
                        503 -> "sobrecarregado (503)"
                        in 500..599 -> "instável (${last.errorCode})"
                        else -> "sem conexão"
                    }
                    onReset()
                    // v3.23.50: sem internet, espera a conexão voltar
                    // (até 10 min) e continua do mesmo ponto.
                    if (!com.cysarnujon.chat.net.NetworkWait.isOnline(context)) {
                        streamingText = "⏳ Sem internet. Esperando a " +
                            "conexão voltar para continuar..."
                        AgentWork.update(context, "Sem internet. Esperando a conexão voltar...")
                        if (!com.cysarnujon.chat.net.NetworkWait.awaitOnline(
                                context, ChatRetry.OFFLINE_WAIT_MS
                            )
                        ) return last
                    }
                    streamingText = "⏳ O ${p.name} está $why. " +
                        "Tentando de novo em ${secs}s " +
                        "(tentativa ${i + 1} de $tries)..."
                    AgentWork.update(context, "Reconectando ao ${p.name} (tentativa ${i + 1})...")
                    kotlinx.coroutines.delay(waitMs)
                    onReset()
                }
                val out = streamOnceRaw(
                    p, m, history, folderContext, extraWebContext,
                    tools, wireTail
                ) { chunk ->
                    if (streamingText.startsWith("⏳")) streamingText = ""
                    onDelta(chunk)
                }
                last = out
                if (out.errorText == null) return out
                if (!ChatRetry.isTransient(out.errorCode, out.errorText)) {
                    return out
                }
            }
            return last
        }
        val outcome = tryProvider(baseProvider, baseModel, 1 + waits.size)
        if (outcome.errorText == null) return outcome
        if (!ChatRetry.isTransient(outcome.errorCode, outcome.errorText) ||
            !autoFallback
        ) {
            streamingText = ""
            return outcome
        }
        // Troca automática: outro provedor pronto (com chave salva).
        val baseCode = outcome.errorCode
        val reason = when (baseCode) {
            429 -> "sem cota (429)"
            503 -> "sobrecarregado (503)"
            in 500..599 -> "instável ($baseCode)"
            else -> "sem conexão"
        }
        val candidates = PROVIDERS.filter { c ->
            c.id != baseProvider.id &&
                c.isReady(store.getKey(c.id), store.getExtra(c.id)) &&
                // Gemini exige a assinatura de raciocínio das chamadas
                // já feitas; trocar no meio do loop com ferramentas
                // quebraria a rodada.
                !(tools != null && !wireTail.isNullOrEmpty() &&
                    c.id == "gemini")
        }
        for (candidate in candidates) {
            val candidateModel = modelByProvider[candidate.id]
                .orEmpty().let {
                    if (it == CUSTOM_MODEL) {
                        customModelByProvider[candidate.id]
                            .orEmpty().trim()
                    } else it
                }.ifBlank { candidate.models.firstOrNull().orEmpty() }
                .let { chosen ->
                    // v3.23.46: no modo agente, roteador automático
                    // (openrouter/free, kilo-auto) troca de modelo a
                    // cada pedido e quebra a tarefa: usa o primeiro
                    // modelo fixo do provedor.
                    val router = chosen == "openrouter/free" ||
                        chosen.startsWith("kilo-auto")
                    if (tools != null && router) {
                        candidate.models.firstOrNull {
                            it != "openrouter/free" &&
                                !it.startsWith("kilo-auto")
                        } ?: chosen
                    } else chosen
                }
            if (candidateModel.isBlank()) continue
            streamFallbackTried = true
            onReset()
            streamingText = "⏳ O ${baseProvider.name} está $reason. " +
                "Trocando automaticamente para ${candidate.name}..."
            val attempt = tryProvider(candidate, candidateModel, 2)
            if (attempt.errorText == null) {
                streamUsedProviderId = candidate.id
                streamUsedModel = candidateModel
                streamViaNote = "${candidate.name} · $candidateModel " +
                    "(troca automática: ${baseProvider.name} $reason)"
                return StreamOutcome(
                    attempt.text, attempt.calls, null, 0,
                    candidate, candidateModel, streamViaNote
                )
            }
        }
        streamingText = ""
        return outcome
    }

    /**
     * Modo agente nativo (v3.23.34): function calling de verdade,
     * como Cue/Muse/OpenCode. O modelo pede a ferramenta pelo nome,
     * o app executa de verdade, devolve o resultado real e repete
     * até ele responder ou pedir confirmação. Devolve null quando o
     * provedor/modelo não aceitou ferramentas (aí o chat segue no
     * modo antigo por JSON, que funciona em qualquer modelo).
     *
     * v3.23.38: sem limite de 40 passos. O agente só para quando
     * termina, quando precisa de decisão do usuário, quando a mesma
     * chamada se repete 3 vezes com o mesmo resultado (laço) ou
     * quando o limite de 5 correções de compilação acaba. Cada passo
     * é guardado em TaskResume para continuar de onde parou.
     */
    suspend fun runToolAttempt(
        attemptProvider: Provider,
        attemptModel: String,
        history: List<ChatMessage>,
        folderContext: String,
        extraWebContext: String,
        tools: org.json.JSONArray,
        convId: String = "",
        userRequest: String = "",
        resume: TaskResume.Snapshot? = null
    ): Triple<String, String?, Int>? {
        var curProvider = attemptProvider
        var curModel = attemptModel
        val wireTail = mutableListOf<org.json.JSONObject>()
        if (resume != null) {
            wireTail.addAll(
                TaskResume.sanitizedWireTail(resume.wireTailList())
            )
        }
        var steps = resume?.steps ?: 0
        var fixPending = resume?.fixPending ?: false
        var branch = resume?.branch.orEmpty()
        var prNumber = resume?.prNumber ?: 0
        var watchBranch = ""
        if (branch.isNotBlank() && prNumber > 0) watchBranch = branch
        var nudges = 0
        var taskNudges = 0
        var overflowRetries = 0
        val recentResults = mutableListOf<String>()
        // v3.23.48: trilha das ferramentas e registro de falha
        // (issue no GitHub + lição para as próximas tarefas).
        val toolTrail = mutableListOf<FailureCore.ToolStep>()
        val badArgsByTool = mutableMapOf<String, Int>()
        var buildLimitHit = false
        val recordedKinds = mutableSetOf<String>()
        suspend fun noteFailure(
            kind: String,
            error: String,
            code: Int = 0,
            tool: String = ""
        ): String {
            if (!recordedKinds.add(kind + "|" + tool)) return ""
            val report = FailureCore.Report(
                kind = kind,
                request = userRequest.ifBlank {
                    history.lastOrNull { it.role == "user" }?.text.orEmpty()
                },
                providerId = curProvider.id,
                providerName = curProvider.name,
                model = curModel,
                appVersion = "",
                steps = steps,
                tools = toolTrail.toList(),
                error = error,
                errorCode = code,
                failedTool = tool
            )
            return try {
                withContext(Dispatchers.IO) {
                    kotlinx.coroutines.withTimeoutOrNull(20_000L) {
                        AgentFailures.record(context, report)
                    }
                }.orEmpty()
            } catch (_: Exception) {
                ""
            }
        }
        fun withNote(text: String, note: String): String =
            if (note.isBlank()) text else text + "\n\n📝 " + note
        // v3.23.46: repositório pedido na conversa vale só para
        // esta tarefa; uma tarefa nova começa no de Configurações.
        if (resume == null) {
            GithubTools.clearRepoOverride()
        } else {
            // Retomada: volta ao repositório que a tarefa usava.
            for (item in wireTail) {
                val tc = item.optJSONArray("tool_calls") ?: continue
                for (k in 0 until tc.length()) {
                    val raw = tc.optJSONObject(k)
                        ?.optJSONObject("function")
                        ?.optString("arguments").orEmpty()
                    AgentContext.parseArgs(raw)?.let {
                        GithubTools.applyRepoArg(it)
                    }
                }
            }
        }

        fun saveSnapshot(status: String, note: String = "") {
            if (convId.isBlank()) return
            val arr = org.json.JSONArray()
            for (item in TaskResume.trimForStorage(wireTail)) {
                arr.put(item)
            }
            TaskResume.save(
                context,
                TaskResume.Snapshot(
                    convId = convId,
                    userRequest = userRequest,
                    providerId = curProvider.id,
                    model = curModel,
                    wireTail = arr.toString(),
                    steps = steps,
                    fixPending = fixPending,
                    branch = branch,
                    prNumber = prNumber,
                    status = status,
                    note = note,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

        fun clearSnapshot() {
            if (convId.isNotBlank()) TaskResume.clear(context)
            // Tarefa terminou: o repositório pedido na conversa
            // não fica valendo para a chamada de voz ou outra
            // conversa. Ação à espera do Sim já guardou o
            // repositório nos próprios argumentos.
            GithubTools.clearRepoOverride()
        }

        saveSnapshot("rodando")
        while (true) {
            streamingText = ""
            // v3.23.46: resultados antigos de ferramenta são
            // resumidos antes de cada rodada, para o pedido
            // caber no limite dos provedores gratuitos.
            AgentContext.compactWireTail(wireTail)
            val pendingDelta = StringBuilder()
            var lastFlushMs = 0L
            val outcome = streamWithRetry(
                baseProvider = curProvider,
                baseModel = curModel,
                history = history,
                folderContext = folderContext,
                extraWebContext = extraWebContext,
                tools = tools,
                wireTail = wireTail,
                onDelta = { chunk ->
                    pendingDelta.append(chunk)
                    val nowMs = System.currentTimeMillis()
                    if (nowMs - lastFlushMs >= 60L) {
                        lastFlushMs = nowMs
                        streamingText += pendingDelta.toString()
                        pendingDelta.clear()
                    }
                },
                onReset = {
                    pendingDelta.clear()
                    streamingText = ""
                }
            )
            if (pendingDelta.isNotEmpty()) {
                streamingText += pendingDelta.toString()
                pendingDelta.clear()
            }
            if (outcome.provider.id != curProvider.id ||
                outcome.model != curModel
            ) {
                curProvider = outcome.provider
                curModel = outcome.model
                saveSnapshot("rodando")
            }
            val text = outcome.text
            val calls = outcome.calls
            val errorText = outcome.errorText
            val errorCode = outcome.errorCode
            // v3.23.46: estouro de contexto no meio da tarefa
            // (pedido grande demais ou tokens demais) não cai
            // mais no modo antigo por JSON, que perdia tudo o
            // que já tinha sido feito: o histórico é resumido
            // com força e a mesma rodada é repetida.
            if (errorText != null && wireTail.isNotEmpty() &&
                overflowRetries < 2 &&
                AgentContext.isContextOverflow(errorCode, errorText)
            ) {
                overflowRetries++
                AgentContext.compactWireTail(
                    wireTail,
                    keepRecent = if (overflowRetries == 1) 1 else 0,
                    oldLimit = if (overflowRetries == 1) 1_500 else 600,
                    budget = if (overflowRetries == 1) 24_000 else 8_000
                )
                streamingText = "⏳ O pedido ficou grande demais " +
                    "para o ${curProvider.name}. Resumindo o " +
                    "histórico e tentando de novo..."
                saveSnapshot("rodando")
                continue
            }
            if (errorText != null && wireTail.isNotEmpty() &&
                AgentContext.isContextOverflow(errorCode, errorText)
            ) {
                streamingText = ""
                saveSnapshot("interrompida", errorText.take(300))
                val note = noteFailure(
                    FailureCore.CONTEXTO, errorText, errorCode
                )
                return Triple(
                    "",
                    withNote(
                        errorText + "\n\nO pedido passou do limite de " +
                            "tamanho do modelo ${curModel}. Escolha " +
                            "um modelo com contexto maior (por exemplo " +
                            "gpt-oss-120b) e digite \"continuar\".",
                        note
                    ),
                    errorCode
                )
            }
            if (errorText != null) {
                // Modelo que não aceita ferramentas: cai para o modo
                // antigo (JSON) em vez de dar erro. Falha de rede não
                // cai: já tentou de novo e trocou de provedor.
                if (steps == 0 && text.isBlank() &&
                    (errorCode == 400 || errorCode == 404 ||
                        errorCode == 422 || errorCode == 405 ||
                        errorCode == 501 ||
                        (errorCode == 0 &&
                            !ChatRetry.isNetworkish(errorText)))
                ) {
                    clearSnapshot()
                    return null
                }
                // Erro de formato no meio da tarefa (v3.23.40):
                // o provedor rejeitou as ferramentas depois de
                // algumas execuções. Em vez de a tarefa morrer
                // com erro seco, volta ao caminho de texto/JSON
                // para ela continuar de onde o histórico está.
                if (steps > 0 && text.isBlank() &&
                    (errorCode == 400 || errorCode == 404 ||
                        errorCode == 422 || errorCode == 405 ||
                        errorCode == 501)
                ) {
                    clearSnapshot()
                    return null
                }
                streamingText = ""
                saveSnapshot("interrompida", errorText.take(300))
                val note = noteFailure(
                    FailureCore.ERRO_PROVEDOR, errorText, errorCode
                )
                return Triple("", withNote(errorText, note), errorCode)
            }
            if (calls.isEmpty()) {
                streamingText = ""
                val mustContinue =
                    (fixPending || watchBranch.isNotBlank()) &&
                        nudges < 5 && !attemptedActionJson(text)
                // v3.23.40: pedido de tarefa sem nenhuma
                // ferramenta executada não encerra na primeira
                // resposta em texto. O app cobra a execução
                // chamando a ferramenta pelo nome, até 3 vezes.
                val taskLike = looksLikeTaskRequest(userRequest)
                // v3.23.50: resposta com opções numeradas ou com
                // pergunta é a escolha dele antes de mudar: não cobra.
                val offersChoice = Orchestrator.parseOptions(text).isNotEmpty() ||
                    text.trimEnd().endsWith("?")
                val mustExecute =
                    steps == 0 && taskLike && !offersChoice &&
                        taskNudges < 3 && !attemptedActionJson(text)
                if (mustContinue || mustExecute) {
                    if (mustExecute && !mustContinue) {
                        taskNudges++
                    } else {
                        nudges++
                    }
                    val nudge = if (mustExecute && !mustContinue) {
                        "[Mensagem do aplicativo] Você ainda " +
                            "não executou NADA do pedido. Não " +
                            "responda só com texto, plano ou " +
                            "trecho de código: chame a " +
                            "ferramenta pelo nome agora. Para " +
                            "criar ou editar projeto no " +
                            "GitHub, comece com github_ler " +
                            "(listar a raiz e ler README e " +
                            "configuração); antes de mudar, " +
                            "mostre as opções numeradas para " +
                            "ele escolher, e depois da escolha " +
                            "github_criar_branch, " +
                            "github_escrever_arquivo ou " +
                            "github_editar_arquivo na branch, " +
                            "github_abrir_pr e " +
                            "github_aguardar_actions; se a " +
                            "compilação falhar, corrija na " +
                            "mesma branch. Só termine quando " +
                            "estiver feito e conferido, ou se " +
                            "precisar mesmo de uma decisão " +
                            "dele. Se o pedido não precisar " +
                            "de ferramenta, responda normal."
                    } else if (fixPending) {
                        "[Mensagem do aplicativo] A compilação falhou e " +
                            "o erro com arquivo e linha está no resultado " +
                            "acima. Não pare: leia o arquivo na linha " +
                            "indicada, corrija na mesma branch, envie de " +
                            "novo e aguarde a compilação com " +
                            "github_aguardar_actions. Só pare se precisar " +
                            "do usuário ou se o limite de 5 tentativas " +
                            "foi atingido."
                    } else {
                        "[Mensagem do aplicativo] O PR #$prNumber da " +
                            "branch $watchBranch ainda está em " +
                            "andamento. Não pare: acompanhe com " +
                            "github_aguardar_actions branch=$watchBranch " +
                            "e, se a compilação falhar, corrija sozinho " +
                            "na mesma branch."
                    }
                    if (text.isNotBlank()) {
                        wireTail.add(
                            org.json.JSONObject()
                                .put("role", "assistant")
                                .put("content", text)
                        )
                    }
                    wireTail.add(
                        org.json.JSONObject()
                            .put("role", "user")
                            .put("content", nudge)
                    )
                    saveSnapshot("rodando")
                    continue
                }
                clearSnapshot()
                // Se mesmo cobrando ela não executou nada,
                // o fim não pode parecer sucesso: avisa claro.
                val finalText = if (steps == 0 && taskNudges > 0 &&
                    taskLike
                ) {
                    val note = noteFailure(
                        FailureCore.SEM_FERRAMENTA,
                        "Pedido de tarefa sem nenhuma ferramenta " +
                            "executada, mesmo cobrando " + taskNudges +
                            " vezes. Resposta do modelo: " + text.take(300)
                    )
                    withNote(
                        text + "\n\n⚠️ O aplicativo não executou " +
                            "nenhuma ferramenta nesta tarefa: esse " +
                            "modelo respondeu só com texto. Troque " +
                            "para um modelo que aceita ferramentas " +
                            "em Provedores e tente de novo." +
                            toolModelHint(curModel),
                        note
                    )
                } else if (buildLimitHit) {
                    val note = noteFailure(
                        FailureCore.LIMITE_COMPILACAO,
                        "Limite de " + GithubTools.BUILD_FIX_LIMIT +
                            " correções automáticas de compilação " +
                            "atingido. Último erro: " +
                            toolTrail.lastOrNull { !it.ok }?.message.orEmpty(),
                        tool = "github_aguardar_actions"
                    )
                    withNote(text, note)
                } else {
                    text
                }
                return Triple(finalText, null, 0)
            }
            steps++
            // Guarda a fala + os pedidos de ferramenta no formato
            // do provedor, para a próxima rodada ter contexto.
            val toolCallsJson = org.json.JSONArray()
            for (c in calls) {
                val item = org.json.JSONObject()
                    .put("id", c.id)
                    .put("type", "function")
                    .put(
                        "function",
                        org.json.JSONObject()
                            .put("name", c.name)
                            .put(
                                "arguments",
                                c.arguments.ifBlank { "{}" }
                            )
                    )
                // v3.23.35: devolve a assinatura de raciocínio do
                // Gemini (thought_signature) exatamente como veio, no
                // mesmo campo do provedor. O Gemini exige isso a cada
                // rodada com ferramenta; se o provedor não mandou,
                // não inventa nada.
                if (c.thoughtSignature.isNotBlank()) {
                    when (c.signatureField) {
                        "extra_content" -> item.put(
                            "extra_content",
                            org.json.JSONObject().put(
                                "google",
                                org.json.JSONObject().put(
                                    "thought_signature",
                                    c.thoughtSignature
                                )
                            )
                        )
                        "thought_signature" ->
                            item.put("thought_signature", c.thoughtSignature)
                        else -> item.put(
                            "thoughtSignature", c.thoughtSignature
                        )
                    }
                }
                toolCallsJson.put(item)
            }
            wireTail.add(
                org.json.JSONObject()
                    .put("role", "assistant")
                    .put(
                        "content",
                        if (text.isBlank()) org.json.JSONObject.NULL
                        else text
                    )
                    .put("tool_calls", toolCallsJson)
            )
            streamingText = ""
            var repeatStop = ""
            // v3.23.40: confirmação no meio do lote não descarta
            // o resto do lote; o pedido de Sim sai depois que
            // as outras chamadas do turno executam.
            var deferredConfirm: String? = null
            for (c in calls) {
                // v3.23.46: argumento que não é JSON não executa
                // a ferramenta com campos vazios (dava "faltou o
                // caminho" e confundia o modelo): volta um erro
                // claro para ele mandar de novo.
                val parsedArgs = AgentContext.parseArgs(c.arguments)
                val args = parsedArgs ?: org.json.JSONObject()
                val result = if (parsedArgs == null) {
                    AgentContext.badArgsResult(c.name, c.arguments)
                } else if (c.name == "registrar_falha") {
                    // v3.23.48: o próprio agente avisa que não
                    // conseguiu; o app registra e abre a issue.
                    val motivo = args.optString("motivo").take(500)
                    val faltou = args.optString("o_que_faltou").take(200)
                    val note = noteFailure(
                        FailureCore.DECLARADA,
                        motivo + if (faltou.isNotBlank()) {
                            " | Faltou: $faltou"
                        } else "",
                        tool = faltou.take(60)
                    )
                    org.json.JSONObject()
                        .put("ok", true)
                        .put(
                            "mensagem",
                            note.ifBlank { "Falha registrada." } +
                                " Agora diga a ele, com honestidade, " +
                                "o que não deu certo."
                        )
                } else {
                    withContext(Dispatchers.IO) {
                        PhoneControl.execute(context, c.name, args)
                    }
                }
                // v3.23.48: trilha para o registro de falha.
                toolTrail.add(
                    FailureCore.ToolStep(
                        c.name,
                        result.optBoolean("ok", true) &&
                            !result.optBoolean("compilacao_falhou", false),
                        result.optString("mensagem").take(200)
                    )
                )
                while (toolTrail.size > 20) toolTrail.removeAt(0)
                if (result.optBoolean("limite_atingido", false)) {
                    buildLimitHit = true
                }
                if (parsedArgs == null) {
                    val n = (badArgsByTool[c.name] ?: 0) + 1
                    badArgsByTool[c.name] = n
                    if (n == 3) {
                        noteFailure(
                            FailureCore.ARGUMENTO_INVALIDO,
                            "A ferramenta ${c.name} recebeu argumento " +
                                "que não é JSON válido 3 vezes. Último: " +
                                c.arguments.take(200),
                            tool = c.name
                        )
                    }
                }
                val confirmText = handleConfirmationNeeded(
                    c.name, args, result
                )
                if (confirmText != null && deferredConfirm == null) {
                    deferredConfirm = confirmText
                }
                // ---- Estado da tarefa a partir do resultado ----
                val resBranch = result.optString("branch").trim()
                when (c.name) {
                    "github_criar_branch" -> if (resBranch.isNotBlank()) {
                        branch = resBranch
                        prNumber = 0
                        watchBranch = ""
                        fixPending = false
                    }
                    "github_escrever_arquivo", "github_editar_arquivo" -> {
                        val b = resBranch.ifBlank {
                            args.optString("branch").ifBlank {
                                args.optString("ref")
                            }.trim()
                        }
                        if (b.isNotBlank()) branch = b
                        if (result.optBoolean("ok", false) &&
                            prNumber > 0 && branch.isNotBlank()
                        ) {
                            watchBranch = branch
                        }
                    }
                    "github_abrir_pr" -> if (result.optBoolean("ok", false)) {
                        val n = result.optInt("numero", 0)
                        if (n > 0) prNumber = n
                        if (resBranch.isNotBlank()) branch = resBranch
                        if (branch.isNotBlank()) watchBranch = branch
                    }
                    "github_aguardar_actions", "github_status_pr" -> {
                        if (!result.optBoolean("aguardando", false)) {
                            if (c.name == "github_aguardar_actions") {
                                watchBranch = ""
                            }
                            if (result.optBoolean("compilacao_ok", false)) {
                                fixPending = false
                                watchBranch = ""
                            } else if (result.optBoolean(
                                    "compilacao_falhou", false
                                )
                            ) {
                                fixPending =
                                    result.optBoolean("pode_corrigir", false) &&
                                        !result.optBoolean(
                                            "limite_atingido", false
                                        )
                            }
                        }
                    }
                    "github_mesclar_pr" -> if (result.optBoolean("ok", false)) {
                        fixPending = false
                        watchBranch = ""
                        branch = ""
                        prNumber = 0
                    }
                }
                // ---- Aviso extra para o modelo sobre a compilação ----
                // v3.23.46: resultado enxuto (sem o texto do
                // arquivo repetido em "detalhe") e com teto.
                var content = AgentContext.modelContent(result)
                if (result.optBoolean("compilacao_falhou", false)) {
                    if (result.optBoolean("limite_atingido", false)) {
                        content += "\n\n[Aplicativo] Limite de " +
                            GithubTools.BUILD_FIX_LIMIT + " tentativas " +
                            "automáticas de correção atingido. Pare de " +
                            "corrigir sozinho e avise claramente o usuário " +
                            "do erro que sobrou."
                    } else if (result.optBoolean("pode_corrigir", false)) {
                        content += "\n\n[Aplicativo] A compilação falhou " +
                            "(tentativa " + result.optInt("tentativa", 0) +
                            " de " + GithubTools.BUILD_FIX_LIMIT + "). " +
                            "Corrija agora o erro com arquivo e linha acima " +
                            "na mesma branch, envie e chame " +
                            "github_aguardar_actions. Não pare para pedir " +
                            "permissão: ele já autorizou a correção."
                    }
                } else if (result.optBoolean("compilacao_ok", false)) {
                    content += "\n\n[Aplicativo] Compilação verde. " +
                        "Siga para o próximo passo combinado."
                }
                wireTail.add(
                    org.json.JSONObject()
                        .put("role", "tool")
                        .put("tool_call_id", c.id)
                        .put("content", content)
                )
                // ---- Trava contra laço: mesma chamada e mesmo
                // resultado 3 vezes (resultados de "ainda rodando"
                // não contam). ----
                if (!result.optBoolean("aguardando", false)) {
                    val sig = c.name + "|" + args.toString() +
                        "|" + result.toString()
                    recentResults.add(sig)
                    while (recentResults.size > 8) {
                        recentResults.removeAt(0)
                    }
                    if (recentResults.count { it == sig } >= 3) {
                        repeatStop = "Parei para não ficar em laço: " +
                            "repeti a mesma ação (${c.name}) 3 vezes com " +
                            "o mesmo resultado. " +
                            result.optString("mensagem").take(300) +
                            "\nNada mudou desde a primeira vez. " +
                            "Me diga como quer continuar."
                        break
                    }
                }
                saveSnapshot("rodando")
            }
            if (deferredConfirm != null) {
                saveSnapshot("aguardando_você", deferredConfirm)
                return Triple(deferredConfirm, null, 0)
            }
            if (repeatStop.isNotBlank()) {
                clearSnapshot()
                val loopTool = toolTrail.lastOrNull()?.name.orEmpty()
                val note = noteFailure(
                    FailureCore.LACO, repeatStop, tool = loopTool
                )
                return Triple(withNote(repeatStop, note), null, 0)
            }
        }
    }

    /**
     * Uma tentativa com um provedor/modelo. Devolve (texto final, erro, código).
     * Texto parcial com erro volta como final + erro (comportamento da v1.7).
     *
     * v3.23.38: usa streamWithRetry (novas tentativas com espera crescente
     * em 429/503/5xx/rede e troca automática de provedor) e repassa os
     * dados da tarefa para o loop nativo guardar e retomar.
     */
    suspend fun runAttempt(
        attemptProvider: Provider,
        attemptModel: String,
        history: List<ChatMessage>,
        folderContext: String,
        extraWebContext: String = "",
        allowTools: Boolean = true,
        convId: String = "",
        userRequest: String = "",
        resume: TaskResume.Snapshot? = null,
        /** Contexto do modo nativo, sem a instrução JSON-only. */
        nativeWebContext: String = ""
    ): Triple<String, String?, Int> {
        // v3.23.49: agente Principal. Ele conversa e passa cada
        // pedido ao especialista certo; mudança só depois da
        // escolha dele entre as opções.
        if (allowTools && freshAgent()?.id == Orchestrator.PRINCIPAL_ID) {
            val pendingPrefs = context.getSharedPreferences(
                "principal_pendente", Context.MODE_PRIVATE
            )
            val pendingStore = object : Orchestrator.PendingStore {
                override fun load(convId: String): Orchestrator.Pending? {
                    val raw = pendingPrefs.getString("pendente", null)
                        ?: return null
                    return try {
                        Orchestrator.Pending.fromJson(org.json.JSONObject(raw))
                            ?.takeIf { it.convId == convId }
                    } catch (_: Exception) {
                        null
                    }
                }
                override fun save(p: Orchestrator.Pending) {
                    pendingPrefs.edit()
                        .putString("pendente", p.toJson().toString()).apply()
                }
                override fun clear() {
                    pendingPrefs.edit().remove("pendente").apply()
                }
            }
            val principalEnv = object : Orchestrator.Env {
                override suspend fun complete(
                    agent: AgentType,
                    history: List<ChatMessage>,
                    tools: org.json.JSONArray?,
                    wireTail: List<org.json.JSONObject>
                ): Orchestrator.Reply {
                    agentOverrideForStream = agent
                    val live = StringBuilder()
                    var liveFlushAt = 0L
                    try {
                        val out = streamWithRetry(
                            baseProvider = attemptProvider,
                            baseModel = attemptModel,
                            history = history,
                            folderContext = folderContext,
                            extraWebContext = "",
                            tools = tools,
                            wireTail = wireTail,
                            // v3.23.50 (motor do chatcode): a resposta
                            // aparece sendo escrita, também no Principal
                            // e nos especialistas.
                            onDelta = { chunk ->
                                if (streamingText.startsWith("⏳")) streamingText = ""
                                // Pedaços agrupados a cada 60ms, como no
                                // resto do chat (fluidez).
                                live.append(chunk)
                                val now = System.currentTimeMillis()
                                if (now - liveFlushAt >= 60L) {
                                    streamingText += live.toString()
                                    live.clear()
                                    liveFlushAt = now
                                }
                            },
                            onReset = { live.clear(); streamingText = "" }
                        )
                        if (live.isNotEmpty()) {
                            streamingText += live.toString()
                            live.clear()
                        }
                        return Orchestrator.Reply(
                            out.text, out.calls, out.errorText, out.errorCode
                        )
                    } finally {
                        agentOverrideForStream = null
                    }
                }
                override fun declarations(
                    names: Set<String>
                ): org.json.JSONArray {
                    val picked = org.json.JSONArray()
                    val all = PhoneControl.toolDeclarations(context)
                    for (i in 0 until all.length()) {
                        val d = all.optJSONObject(i) ?: continue
                        if (d.optString("name") in names) picked.put(d)
                    }
                    return ChatApi.openAiTools(picked)
                }
                override suspend fun execute(
                    name: String,
                    args: org.json.JSONObject
                ): org.json.JSONObject {
                    val result = withContext(Dispatchers.IO) {
                        PhoneControl.execute(context, name, args)
                    }
                    // Ação sensível (mesclar) continua pedindo o Sim
                    // dele na tela, como antes.
                    handleConfirmationNeeded(name, args, result)
                    return result
                }
                override fun status(text: String) {
                    streamingText = text
                }
            }
            val turn = Orchestrator.runPrincipalTurn(
                principalEnv, pendingStore, convId, history
            )
            streamingText = ""
            return Triple(turn.text, turn.error, turn.code)
        }
        // Modo agente nativo (v3.23.34): primeiro tenta com as
        // ferramentas declaradas (function calling). Só as mesmas
        // ações permitidas no chat; as desativadas nem entram.
        if (allowTools) {
            val nativeAllowed = setOf(
                "chamar_agente", "criar_agente", "gerar_avatar_agente",
                "tarefa_segundo_plano", "registrar_iniciativa",
                "resumo_do_dia", "propor_habilidade",
                "propor_correcao_habilidade", "plano_tarefa",
                "pesquisa_profunda", "buscar_conversas",
                "foco_pesquisa", "organizar_topicos",
                "registrar_falha",
                "github_ler",
                "atualizar_aplicativo",
                "github_criar_branch", "github_escrever_arquivo",
                "github_editar_arquivo", "github_abrir_pr",
                "github_status_pr", "github_aguardar_actions",
                "github_mesclar_pr"
            )
            // v3.23.46: pedido de código/GitHub recebe só as
            // ferramentas do GitHub e o plano. Com 20+ ferramentas
            // que não servem para a tarefa, modelo pequeno se perde
            // (chama a errada ou não chama nenhuma).
            val codeTask = AgentContext.looksLikeCodeTask(
                userRequest.ifBlank {
                    history.lastOrNull { it.role == "user" }
                        ?.text.orEmpty()
                }
            )
            val decls = org.json.JSONArray()
            val allDecl = PhoneControl.toolDeclarations(context)
            for (i in 0 until allDecl.length()) {
                val decl = allDecl.optJSONObject(i) ?: continue
                val n = decl.optString("name")
                val wanted = if (codeTask) {
                    n.startsWith("github_") || n == "plano_tarefa" ||
                        n == "registrar_falha"
                } else {
                    n in nativeAllowed ||
                        n in Notebook.toolNames ||
                        n in TvControl.toolNames
                }
                if (wanted && (n in nativeAllowed ||
                        n in Notebook.toolNames ||
                        n in TvControl.toolNames)
                ) decls.put(decl)
            }
            if (decls.length() > 0) {
                // v3.23.48: lições aprendidas com falhas
                // anteriores entram nas instruções.
                val lessons = withContext(Dispatchers.IO) {
                    AgentFailures.promptBlock(context, attemptModel)
                }
                val baseCtx = nativeWebContext.ifBlank { extraWebContext }
                val native = runToolAttempt(
                    attemptProvider, attemptModel, history,
                    folderContext,
                    if (lessons.isBlank()) baseCtx
                    else if (baseCtx.isBlank()) lessons
                    else baseCtx + "\n\n" + lessons,
                    ChatApi.openAiTools(decls),
                    convId, userRequest, resume
                )
                if (native != null) return native
            }
        }
        var finalText = ""
        var errorText: String? = null
        var errorCode = 0
        // Fluidez (v3.23.7): pedaços do streaming agrupados e
        // mostrados no máximo a cada 60ms, em vez de redesenhar a
        // conversa a cada pedacinho que chega.
        val pendingDelta = StringBuilder()
        var lastDeltaFlushMs = 0L
        fun flushDelta() {
            if (pendingDelta.isNotEmpty()) {
                streamingText += pendingDelta.toString()
                pendingDelta.clear()
            }
        }
        val outcome = streamWithRetry(
            baseProvider = attemptProvider,
            baseModel = attemptModel,
            history = history,
            folderContext = folderContext,
            extraWebContext = extraWebContext,
            tools = null,
            wireTail = null,
            onDelta = { chunk ->
                pendingDelta.append(chunk)
                val nowMs = System.currentTimeMillis()
                if (nowMs - lastDeltaFlushMs >= 60L) {
                    lastDeltaFlushMs = nowMs
                    flushDelta()
                }
            },
            onReset = {
                pendingDelta.clear()
                streamingText = ""
            }
        )
        flushDelta()
        finalText = outcome.text
        errorText = outcome.errorText
        errorCode = outcome.errorCode
        if (finalText.isEmpty() && streamingText.isNotEmpty() && errorText != null) {
            finalText = streamingText
        }
        if (errorText != null && finalText.isEmpty()) streamingText = ""
        return Triple(finalText, errorText, errorCode)
    }

    /** Gera a resposta da conversa (com troca automática e comparar modelos). */
    fun generateResponse(
        conv: Conversation,
        onAssistantDone: ((String) -> Unit)? = null,
        extraWebContext: String = "",
        /** Retomada (v3.23.38): tarefa guardada para continuar de onde parou. */
        resume: TaskResume.Snapshot? = null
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
        sendingStartedAt = System.currentTimeMillis()
        streamingText = ""
        // v3.23.50: enquanto responde, o serviço "Chat trabalhando"
        // segura o app vivo atrás de outro app ou com a tela
        // desligada, e a conversa fica marcada como pendente até a
        // resposta terminar (se o app fechar, responde ao abrir).
        AgentWork.start(context, "Pensando...")
        if (!conv.temporary) AgentWork.markPending(context, conv.id)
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
            val appCtx = context.applicationContext
            this.coroutineContext[Job]?.invokeOnCompletion { cause ->
                AgentWork.stop(appCtx)
                // Terminou normal ou ele tocou em Parar: nada
                // pendente. Cortada porque a tela fechou: fica
                // pendente para responder sozinha ao abrir.
                if (cause == null || AgentWork.consumeUserStop()) {
                    AgentWork.clearPending(appCtx)
                }
            }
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
                lastUserForOrigin.isNotBlank() &&
                CallSearch.needsWebSearch(lastUserForOrigin)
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
                actions: List<String> = emptyList(),
                execStatus: String = ""
            ) {
                conv.messages.add(
                    ChatMessage(
                        role = "assistant",
                        text = extractLearnings(text),
                        via = via, actions = actions,
                        execStatus = execStatus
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
                "pesquisa_profunda {consulta} (pesquisa " +
                "direto, sem pedir permissão nem sim ou " +
                "não; pergunta que você sabe responder, " +
                "responda normal sem JSON e sem " +
                "pesquisar; só pesquise fato atual, " +
                "preço, notícia ou link, ou quando ele " +
                "pedir para pesquisar, e responda com " +
                "o que achou e as fontes), " +
                "buscar_conversas {consulta}, " +
                "foco_pesquisa {foco}, " +
                "organizar_topicos {acao} (acao=organizar " +
                "para organizar; acao=consultar quando ele " +
                "perguntar se já organizou/falta muito — " +
                "consultar NÃO lança de novo; os avisos do " +
                "organizador ficam na aba Tópicos, nunca " +
                "avise erro, término ou quantas faltam na " +
                "conversa sem ele perguntar), " +
                "github_ler {acao, caminho, consulta, " +
                "linha_inicio, quantidade_linhas} " +
                "(acao=listar|ler|buscar|status; " +
                "arquivo grande: buscar devolve as " +
                "linhas com número e contexto, ler " +
                "por partes com linha_inicio e " +
                "quantidade_linhas; nunca invente " +
                "trecho que não viu), " +
                "github_criar_branch {nome,de,tarefa}, " +
                "github_escrever_arquivo {caminho," +
                "conteudo,branch,mensagem_commit}, " +
                "github_editar_arquivo {caminho,branch," +
                "alteracoes,mensagem_commit} (alteracoes " +
                "é lista JSON [{antigo,novo,todas?}] com o " +
                "trecho exato lido), github_abrir_pr " +
                "{branch,titulo,corpo,base}, " +
                "github_status_pr {numero,branch}, " +
                "github_aguardar_actions {branch,sha," +
                "segundos}, github_mesclar_pr " +
                "{numero,metodo,confirmado}, " +
                "atualizar_aplicativo {} (só baixa a " +
                "versão já publicada; gerar outra " +
                "versão é correção pelo GitHub com " +
                "subida de número). " +
                "GitHub do próprio Chat: você TEM acesso " +
                "pelo aplicativo ao repositório " +
                "escolhido em Configurações, GitHub " +
                "(padrão Cysarnujon/Chat) quando o " +
                "token está salvo " +
                "em Configurações, na seção GitHub; nunca " +
                "diga que não tem acesso sem antes usar " +
                "github_ler. Em qualquer repositório " +
                "escolhido, monte o mapa na hora: 1. " +
                "antes de falar qualquer coisa sobre o " +
                "repositório, liste a raiz e as pastas " +
                "relevantes com github_ler; 2. leia o " +
                "README e os arquivos de configuração " +
                "para entender a estrutura antes de " +
                "executar; 3. busque pelo nome da tela, " +
                "função ou texto com a busca que " +
                "devolve linhas e contexto, em vez de " +
                "inventar caminho, e nunca afirme que " +
                "pasta ou arquivo não existe sem ter " +
                "listado e buscado; 4. leia arquivo " +
                "grande por partes, com linha_inicio e " +
                "quantidade_linhas, até achar o trecho " +
                "exato, nunca invente trecho; 5. execute " +
                "o pedido de verdade na branch " +
                "(github_criar_branch, escrever/editar " +
                "copiando o trecho exato lido, " +
                "github_abrir_pr, github_aguardar_actions " +
                "até ficar verde) em vez de só propor " +
                "texto, e confira se fez todos os pontos " +
                "juntos do pedido (no Chat: botão na " +
                "lista que abre, título no cabeçalho, " +
                "tela que abre ao tocar, subir versão " +
                "e registrar em Avisos e Versões na " +
                "mesma branch); 6. errou, deu 404 ou " +
                "bateu em limitação: identifique o " +
                "motivo, tente outro caminho sozinho e " +
                "continue até o fim, sem parar " +
                "perguntando qual ele prefere, sem " +
                "oferecer lista de opções no fim e sem " +
                "misturar erro velho da conversa com " +
                "leitura que acabou de dar certo; se a " +
                "leitura deu certo, o token está " +
                "funcionando, não sugira conferir " +
                "token nem mexer em workflow. Resposta " +
                "direta com o resultado do que ele " +
                "pediu, sem resumo confuso e sem " +
                "próximo passo inventado. Corrigir o " +
                "aplicativo: leia o código e execute na " +
                "branch (github_criar_branch; correção " +
                "com github_editar_arquivo e alteracoes " +
                "[{antigo,novo}] copiando o trecho exato " +
                "lido; arquivo novo com " +
                "github_escrever_arquivo e o conteudo " +
                "inteiro; github_abrir_pr; " +
                "github_aguardar_actions e, se a " +
                "compilação falhar, corrija na mesma " +
                "branch até ficar verde; versão nova " +
                "nessa branch inclui subir " +
                "versionCode/versionName e Avisos/" +
                "Versões). Nunca monte proposta " +
                "(github_propor_correcao foi aposentado) " +
                "e nunca escreva direto na main. Aba, " +
                "seção, tela ou botão que ele pedir é " +
                "mudança no código da tela: leia com " +
                "github_ler onde as Configurações são " +
                "montadas (ui/Sidebar.kt e as seções) e " +
                "crie na branch o botão, o título e a " +
                "tela de verdade, com subida de versão " +
                "na mesma branch. Arquivo novo .md só " +
                "quando ele pedir arquivo ou documento; " +
                "arquivo na raiz não cria aba nenhuma. " +
                "Mesclar na main só depois do sim dele " +
                "(github_mesclar_pr); o aplicativo " +
                "acompanha a compilação sozinho até " +
                "terminar, avisando por notificação; " +
                "github_ler acao=status mostra sucesso " +
                "com a versão ou a falha com o trecho " +
                "do erro. " +
                "Nunca .github/workflows, nunca apagar " +
                "função, nunca pedir/mostrar token. Tarefa " +
                "longa: segundo plano e avisar; antes de tarefa " +
                "longa de vários passos: plano_tarefa e " +
                "esperar aprovação, menos pesquisa, que " +
                "roda direto sem aprovação; sequência " +
                "que acertou: " +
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
                agentContext, focusContext,
                PhoneControl.appMapInstruction(),
                PhoneControl.disabledInstruction(context)
            ).filter { it.isNotBlank() }.joinToString("\n\n")
            // v3.23.40: contexto do modo nativo, separado do
            // JSON-only acima. A instrução antiga mandava
            // responder SOMENTE com {"agente_acao":...} (só
            // github_ler/propor/enviar) e ia junto na chamada
            // com function calling: o modelo obedecia o texto
            // e nunca chamava a ferramenta, ou só conhecia o
            // caminho da proposta com Sim. Aqui ela só manda
            // executar pelas ferramentas, até o fim.
            val nativeContext = listOf(
                extraWebContext,
                AgentTeam.instruction(context),
                "FERRAMENTAS: você tem ferramentas pelo " +
                    "nome (function calling). O aplicativo " +
                    "executa de verdade e te devolve o " +
                    "resultado real; você continua até " +
                    "terminar. Nunca diga que fez algo sem " +
                    "o resultado da ferramenta. Pedido de " +
                    "criar, editar ou corrigir projeto: " +
                    "leia e mapeie sozinho; antes da primeira " +
                    "mudança (branch, escrever, editar, PR), " +
                    "mostre em 2 a 4 opções numeradas o que vai " +
                    "mudar e espere ele escolher. Depois da " +
                    "escolha, faça até o fim. Fluxo completo: " +
                    "1) github_ler para mapear (listar raiz " +
                    "e pastas, ler README e configuração, " +
                    "buscar nome/trecho com linha e " +
                    "contexto, ler arquivo grande por " +
                    "partes; nunca invente caminho nem " +
                    "trecho); 2) github_criar_branch; " +
                    "3) github_escrever_arquivo ou " +
                    "github_editar_arquivo na branch " +
                    "copiando o trecho exato lido (branch " +
                    "pode ser omitida: vale a criada nesta " +
                    "tarefa); 4) github_abrir_pr; " +
                    "5) github_aguardar_actions; se a " +
                    "compilação falhar, corrija na mesma " +
                    "branch e aguarde de novo até ficar " +
                    "verde; 6) github_mesclar_pr só depois " +
                    "do Sim dele, que o aplicativo pede na " +
                    "tela. Errou ou deu 404: ache o motivo, " +
                    "tente outro caminho sozinho e continue; " +
                    "se não der, diga o passo exato que falta " +
                    "e dê as opções. Tarefa sem ferramenta " +
                    "GitHub: use as ferramentas oferecidas " +
                    "(chamar_agente, plano_tarefa, " +
                    "pesquisa_profunda, buscar_conversas) " +
                    "do mesmo jeito: execute até o fim e " +
                    "só então responda com o resultado. " +
                    "Pergunta que não pede ação: responda " +
                    "normal, sem chamar ferramenta. Nunca " +
                    ".github/workflows, nunca segredo no " +
                    "código, nunca peça token na conversa.",
                focusContext,
                PhoneControl.appMapInstruction(),
                PhoneControl.disabledInstruction(context)
            ).filter { it.isNotBlank() }.joinToString("\n\n")
            // Retomada (v3.23.38): continua com o mesmo provedor/modelo
            // guardado quando ele ainda está pronto; senão usa o atual.
            val resumeSnap = resume
            val resumeProvider = resumeSnap?.let { snap ->
                PROVIDERS.firstOrNull { it.id == snap.providerId }
            }?.takeIf {
                it.isReady(
                    store.getKey(it.id), store.getExtra(it.id)
                )
            }
            val startProvider = resumeProvider ?: provider
            val startModel = if (resumeProvider != null &&
                !resumeSnap?.model.isNullOrBlank()
            ) {
                resumeSnap?.model.orEmpty()
            } else {
                effectiveModel
            }
            val userRequest = resumeSnap?.userRequest?.takeIf {
                it.isNotBlank()
            } ?: history.lastOrNull { it.role == "user" }?.text.orEmpty()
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
                // Modelo do seletor é escolha dele e fica
                // (v3.23.28): mensagem curta como "sim" não
                // rebaixa mais para modelo leve, que trocava
                // o modelo de código escolhido por ele bem
                // na hora de confirmar e continuar. Trocas
                // que continuam: imagem anexada com modelo
                // escolhido que não enxerga vai para modelo
                // que enxerga; "pensar mais", que ele ligou
                // de propósito, sobe para modelo forte.
                // Cota estourada troca de provedor abaixo,
                // como sempre.
                val hasImage = textHistory.any { msg ->
                    msg.attachments.any { it.isImage }
                }
                val models = startProvider.models
                when {
                    hasImage && !textModelSeesImage ->
                        models.firstOrNull {
                            Regex(
                                "vision|-vl|vl-|gemini|gpt-4o|" +
                                    "pixtral|llava"
                            ).containsMatchIn(it.lowercase())
                        } ?: startModel
                    Lista4.thinkMore(context) ->
                        models.firstOrNull {
                            Regex(
                                "ultra|pro|reason|think|kimi|" +
                                    "deepseek|qwen.*max|550b|120b"
                            ).containsMatchIn(it.lowercase())
                        } ?: startModel
                    else -> startModel
                }
            }
            streamViaNote = ""
            var (finalText, errorText, errorCode) =
                runAttempt(
                    startProvider, routedModel, textHistory,
                    folderContext, attemptContext,
                    convId = conv.id, userRequest = userRequest,
                    resume = resumeSnap,
                    nativeWebContext = nativeContext
                )
            var via: String? = if (streamViaNote.isNotBlank()) {
                streamViaNote
            } else if (routedModel != startModel) {
                startProvider.name + " · " + routedModel +
                    " (modelo certo pra tarefa)"
            } else if (resumeSnap != null) {
                startProvider.name + " · " + routedModel +
                    " (continuando de onde parou)"
            } else null
            var activeProvider = startProvider
            var activeModel = routedModel
            if (streamUsedProviderId.isNotBlank() &&
                streamUsedProviderId != startProvider.id
            ) {
                PROVIDERS.firstOrNull {
                    it.id == streamUsedProviderId
                }?.let { activeProvider = it }
                if (streamUsedModel.isNotBlank()) {
                    activeModel = streamUsedModel
                }
            }
            val notebookActions = mutableListOf<String>()
            // Ações feitas pelo modo nativo (v3.23.34) entram
            // aqui para aparecerem junto da mensagem.
            notebookActions.addAll(pendingCallActions.toList())
            pendingCallActions.clear()
            // Troca automática: cota estourada (429) tenta o próximo provedor com chave.
            if (finalText.isEmpty() && errorCode == 429 && autoFallback &&
                !streamFallbackTried
            ) {
                val candidates = PROVIDERS.filter { candidate ->
                    candidate.id != startProvider.id &&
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
                        folderContext, attemptContext,
                        nativeWebContext = nativeContext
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

            // v3.23.47: modelo que não existe ou não está liberado
            // para a chave dele (404) não termina em erro: o
            // aplicativo tenta os outros modelos do mesmo provedor
            // e depois os outros provedores prontos, fica com o
            // primeiro que responder e guarda a troca no seletor.
            if (finalText.isEmpty() && errorCode == 404) {
                val failedModel = routedModel
                val sameProvider = startProvider.models
                    .filter { it != failedModel }
                    .map { startProvider to it }
                val otherProviders = PROVIDERS.filter { c ->
                    c.id != startProvider.id &&
                        c.isReady(store.getKey(c.id), store.getExtra(c.id))
                }.mapNotNull { c ->
                    val m = modelByProvider[c.id].orEmpty().let {
                        if (it == CUSTOM_MODEL) {
                            customModelByProvider[c.id].orEmpty().trim()
                        } else it
                    }.ifBlank { c.models.firstOrNull().orEmpty() }
                    if (m.isBlank()) null else c to m
                }
                for ((cand, candModel) in (sameProvider + otherProviders).take(10)) {
                    streamingText = "⏳ O modelo $failedModel não está " +
                        "disponível no ${startProvider.name} para a sua " +
                        "chave (404). Tentando ${cand.name} · $candModel..."
                    val attempt = runAttempt(
                        cand, candModel, textHistory,
                        folderContext, attemptContext,
                        convId = conv.id, userRequest = userRequest,
                        nativeWebContext = nativeContext
                    )
                    if (attempt.first.isNotEmpty()) {
                        finalText = attempt.first
                        errorText = null
                        errorCode = 0
                        activeProvider = cand
                        activeModel = candModel
                        via = "${cand.name} · $candModel (o modelo " +
                            "$failedModel deu 404 no ${startProvider.name}; " +
                            "troquei sozinho)"
                        if (cand.id == startProvider.id &&
                            modelByProvider[cand.id] != CUSTOM_MODEL
                        ) {
                            modelByProvider = modelByProvider +
                                (cand.id to candModel)
                            withContext(Dispatchers.IO) {
                                store.setModel(cand.id, candModel)
                            }
                        }
                        break
                    }
                }
                if (finalText.isEmpty()) {
                    errorText = "O modelo $failedModel não está disponível " +
                        "no ${startProvider.name} para a sua chave (404), e " +
                        "nenhum outro modelo pronto respondeu agora. " +
                        "Confira as chaves em Provedores."
                }
            }

            var loopStoppedReason = ""
            if (errorText == null) {
                var loopHistory = textHistory
                var steps = 0
                // Resgate do JSON de ação (v3.23.26): JSON
                // inválido ou nome fora da lista não vai cru
                // para a conversa. Ela tenta de novo sozinha
                // 1 vez pedindo só o JSON válido; falhando de
                // novo, aviso claro e registro no Não
                // consegui.
                var actionRetryUsed = false
                // Sem limite de ações (v3.23.27, pedido
                // dele): continua até terminar. Trava
                // contra volta: mesma proposta recusada
                // 2 vezes seguidas para com aviso claro.
                var refusedProposalStreak = 0
                var lastRefusedProposal = ""
                while (true) {
                    val action = extractActionJson(finalText)
                        ?: extractLooseAction(finalText)
                    if (action == null) {
                        if (!attemptedActionJson(finalText)) {
                            break
                        }
                        if (!actionRetryUsed) {
                            actionRetryUsed = true
                            streamingText = ""
                            val retry = runAttempt(
                                activeProvider, activeModel,
                                loopHistory + ChatMessage(
                                    role = "user",
                                    text = "[Aviso do " +
                                        "aplicativo] Sua " +
                                        "resposta anterior " +
                                        "era uma ação em " +
                                        "JSON, mas o JSON " +
                                        "veio inválido ou " +
                                        "com nome fora da " +
                                        "lista e não foi " +
                                        "executada. Responda " +
                                        "de novo SOMENTE com " +
                                        "o JSON válido da " +
                                        "mesma ação, sem " +
                                        "texto fora dele, " +
                                        "conferindo as aspas " +
                                        "e as chaves do fim."
                                ),
                                folderContext, attemptContext,
                                allowTools = false
                            )
                            if (retry.first.isNotBlank()) {
                                finalText = retry.first
                                continue
                            }
                        }
                        FailureLog.record(
                            context,
                            history.lastOrNull {
                                it.role == "user"
                            }?.text.orEmpty(),
                            "Não consegui montar a ação " +
                                "em JSON válido, mesmo " +
                                "tentando de novo."
                        )
                        finalText = "Não consegui montar " +
                            "a ação, pede de novo."
                        break
                    }
                    val name = action.optString("nome")
                    // v3.23.50: o modo antigo por JSON (modelo que não
                    // aceita ferramentas) não muda nada no GitHub sem a
                    // escolha dele. Para antes, sem executar.
                    if (name in Orchestrator.WRITE_TOOLS ||
                        name == "github_enviar_correcao"
                    ) {
                        finalText = "Parei antes de mudar o GitHub: este " +
                            "modelo não aceita ferramentas, então não " +
                            "consigo mostrar as opções antes da mudança. " +
                            "Nada foi mudado. Escolha um modelo com " +
                            "ferramentas (por exemplo o Kilo " +
                            "nvidia/nemotron-3.5-super-vl:free ou o " +
                            "gpt-oss-120b) e o agente Principal, e peça " +
                            "de novo."
                        break
                    }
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
                                "foco_pesquisa",
                                "organizar_topicos",
                                "github_ler",
                                "github_propor_correcao",
                                "github_enviar_correcao",
                                "github_criar_branch",
                                "github_escrever_arquivo",
                                "github_editar_arquivo",
                                "github_abrir_pr",
                                "github_status_pr",
                                "github_aguardar_actions",
                                "github_mesclar_pr",
                                "atualizar_aplicativo"
                            )
                    if (!allowedHere) {
                        // Nome fora da lista também é ação
                        // que não executou: mesmo resgate,
                        // nunca JSON cru na conversa.
                        if (!actionRetryUsed) {
                            actionRetryUsed = true
                            streamingText = ""
                            val retry = runAttempt(
                                activeProvider, activeModel,
                                loopHistory + ChatMessage(
                                    role = "user",
                                    text = "[Aviso do " +
                                        "aplicativo] A ação " +
                                        name + " não está na " +
                                        "lista permitida " +
                                        "desta conversa e " +
                                        "não foi executada. " +
                                        "Responda de novo " +
                                        "SOMENTE com o JSON " +
                                        "válido de uma ação " +
                                        "da lista, ou " +
                                        "responda normal, " +
                                        "sem JSON."
                                ),
                                folderContext, attemptContext,
                                allowTools = false
                            )
                            if (retry.first.isNotBlank()) {
                                finalText = retry.first
                                continue
                            }
                        }
                        FailureLog.record(
                            context,
                            history.lastOrNull {
                                it.role == "user"
                            }?.text.orEmpty(),
                            "Não consegui montar a ação " +
                                "em JSON válido, mesmo " +
                                "tentando de novo."
                        )
                        finalText = "Não consegui montar " +
                            "a ação, pede de novo."
                        break
                    }
                    actionRetryUsed = false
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
                    if (name == "github_propor_correcao" &&
                        !result.optBoolean(
                            "precisa_confirmacao", false
                        )
                    ) {
                        val proposalKey = args.toString()
                        if (proposalKey ==
                            lastRefusedProposal
                        ) {
                            refusedProposalStreak++
                        } else {
                            lastRefusedProposal =
                                proposalKey
                            refusedProposalStreak = 1
                        }
                        if (refusedProposalStreak >= 2) {
                            loopStoppedReason =
                                "a mesma proposta foi " +
                                    "recusada 2 vezes " +
                                    "seguidas: " +
                                    result.optString(
                                        "mensagem"
                                    ).take(220)
                            finalText = "Parei: " +
                                loopStoppedReason +
                                "\nNada foi enviado. " +
                                "Me diga como quer " +
                                "continuar."
                            break
                        }
                    } else if (
                        name == "github_propor_correcao"
                    ) {
                        refusedProposalStreak = 0
                        lastRefusedProposal = ""
                    }
                    val confirmText = handleConfirmationNeeded(
                        name, args, result
                    )
                    if (confirmText != null) {
                        finalText = confirmText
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
                        folderContext, attemptContext,
                        allowTools = false
                    )
                    if (next.first.isBlank()) {
                        errorText = next.second
                        break
                    }
                    finalText = next.first
                }
            }

            // JSON de ação nunca vira texto salvo
            // (v3.23.27): se sobrou ação não executada,
            // a conversa mostra aviso claro.
            if (attemptedActionJson(finalText)) {
                finalText = "Ação não executada."
                if (loopStoppedReason.isBlank()) {
                    loopStoppedReason =
                        "a ação não foi executada"
                }
            }
            val execStatus = when {
                pendingChoiceLabel.isNotBlank() ||
                    pendingLista4Text != null ||
                    pendingAgentCreate != null ||
                    pendingToolText != null ||
                    pendingNotebookText != null ->
                    "Esperando sua confirmação"
                loopStoppedReason.isNotBlank() ->
                    "Parou por erro: " + loopStoppedReason
                errorText != null &&
                    notebookActions.isNotEmpty() ->
                    "Parou por erro: " +
                        errorText.take(220)
                notebookActions.isNotEmpty() -> "Terminou"
                else -> ""
            }
            when {
                finalText.isNotEmpty() -> {
                    appendAssistant(
                        finalText, via, notebookActions,
                        execStatus
                    )
                    if (errorText != null) addErrorMessage(errorText)
                    finish(finalText)
                }
                errorText != null -> {
                    sending = false
                    streamingText = ""
                    if (notebookActions.isNotEmpty()) {
                        appendAssistant(
                            "Parou por erro: " +
                                errorText.take(220),
                            via, notebookActions,
                            "Parou por erro: " +
                                errorText.take(220)
                        )
                    }
                    addErrorMessage(errorText)
                    onAssistantDone?.invoke("")
                }
                else -> {
                    if (notebookActions.isNotEmpty()) {
                        appendAssistant(
                            "Terminou.", via,
                            notebookActions, "Terminou"
                        )
                    }
                    finish("")
                }
            }
        }
    }

    /**
     * Retomada (v3.23.38): continua a tarefa guardada de onde parou,
     * na mesma conversa e com o mesmo histórico de chamadas.
     */
    fun resumeTask(snap: TaskResume.Snapshot) {
        if (sending) return
        // v3.23.39: retomar é pedido novo — a trava de parada de
        // uma tarefa anterior não vale mais.
        PhoneControl.clearStopped()
        taskResume = null
        val conv = conversations.firstOrNull {
            it.id == snap.convId
        } ?: Conversation(
            title = snap.userRequest.take(42)
                .ifBlank { "Tarefa retomada" }
        ).also { conversations.add(0, it) }
        activeConversationId = conv.id
        // Garante que o pedido original aparece na conversa.
        if (snap.userRequest.isNotBlank() &&
            conv.messages.none {
                it.role == "user" &&
                    it.text.trim() == snap.userRequest.trim()
            }
        ) {
            conv.messages.add(
                ChatMessage(role = "user", text = snap.userRequest)
            )
        }
        conv.updatedAt = System.currentTimeMillis()
        messagesVersion++
        persistConversations()
        TaskResume.clear(context)
        generateResponse(conv, resume = snap)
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
        // v3.23.39: pedido novo digitado no chat sempre executa. A
        // trava de parada (vinda do fim de uma chamada ou de uma
        // tarefa anterior) não pode barrar esta mensagem. O "para"
        // dito na chamada continua valendo lá, porque o caminho da
        // fala retorna antes de chegar aqui.
        PhoneControl.clearStopped()
        // Retomada (v3.23.38): "continuar" com tarefa guardada retoma
        // de onde parou em vez de virar mensagem nova.
        val pendingResume = taskResume
        if (pendingResume != null && attachments.isEmpty() &&
            Regex(
                "(?i)^(continuar|continua|pode continuar|" +
                    "retomar|retoma|segue|continue)\\b"
            ).containsMatchIn(trimmed)
        ) {
            resumeTask(pendingResume)
            return
        }
        // Mensagem nova normal: a tarefa antiga guardada não vale mais.
        if (taskResume != null) {
            taskResume = null
            TaskResume.clear(context)
        }
        // Binário para o GitHub só de anexo dele
        // (v3.23.29): registra os anexos desta
        // mensagem para a proposta usar exatamente
        // o que ele mandou, nunca binário inventado.
        if (attachments.isNotEmpty()) {
            GithubTools.registerAttachments(
                attachments.mapNotNull { att ->
                    val b64 = att.dataUrl
                        ?.substringAfter("base64,", "")
                        ?.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null
                    val size = try {
                        Base64.decode(b64, Base64.DEFAULT)
                            .size.toLong()
                    } catch (_: Exception) {
                        return@mapNotNull null
                    }
                    GithubTools.RegisteredAttachment(
                        att.name, att.mimeType, b64, size
                    )
                }
            )
        }

        // Sim/Não digitado destrava a pendência (v3.23.28):
        // vale igual ao botão e à fala. A mensagem dele
        // entra na conversa e a ação guardada executa
        // 1 vez, conferida pelo aplicativo; Não cancela.
        if (attachments.isEmpty() &&
            (pendingToolText != null ||
                pendingLista4Text != null ||
                pendingNotebookText != null ||
                pendingAgentCreate != null ||
                pendingChoiceLabel.isNotBlank())
        ) {
            val yes = PhoneControl.isShortConfirm(trimmed)
            val no = PhoneControl.isShortRefusal(trimmed)
            if (yes || no) {
                val conv = ensureConversation()
                conv.messages.add(
                    ChatMessage(
                        role = "user", text = trimmed,
                        quotedText = quote?.second,
                        quotedAuthor = quote?.first
                    )
                )
                conv.updatedAt = System.currentTimeMillis()
                messagesVersion++
                persistConversations()
                answerChoiceRef?.invoke(yes)
                return
            }
        }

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
            sendingStartedAt = System.currentTimeMillis()
            callStatus = "Atualizando o aplicativo..."
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    PhoneControl.execute(
                        context, "atualizar_aplicativo",
                        JSONObject()
                    )
                }
                PhoneControl.finishTask()
                // Permissão "perguntar" (v3.23.28): vira
                // pergunta com Sim/Não e ação guardada;
                // o texto interno da trava nunca é
                // gravado na conversa.
                val asking = result.optBoolean(
                    "permissao_pergunta", false
                )
                if (asking) {
                    pendingToolText =
                        "atualizar_aplicativo" to "{}"
                }
                val reply = result.optString("falar")
                    .ifBlank {
                        if (asking) {
                            "Posso atualizar o " +
                                "aplicativo Chat?"
                        } else {
                            result.optString("mensagem")
                        }
                    } + if (asking) {
                        "\n\nToque em Sim ou Não " +
                            "aqui embaixo, ou responda " +
                            "sim ou não."
                    } else {
                        ""
                    }
                if (asking) {
                    pendingChoiceLabel =
                        "Posso atualizar o aplicativo Chat?"
                }
                val actions = pendingCallActions.toList()
                pendingCallActions.clear()
                conv.messages.add(
                    ChatMessage(
                        role = "assistant", text = reply,
                        actions = actions,
                        execStatus = if (asking) {
                            "Esperando sua confirmação"
                        } else {
                            ""
                        }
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

        // Pesquisa no texto roda direto (v3.23.31):
        // nenhuma pergunta de permissão de sim ou não
        // antes de pesquisar, nem por chavinha nem por
        // regra do Cérebro.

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
        AgentWork.markUserStop()
        sendJob?.cancel()
        sendJob = null
        // v3.23.39: o botão Parar do chat encerra o controle do
        // celular na hora, mas não deixa a trava de parada armada:
        // o próximo pedido digitado tem que executar normalmente.
        try {
            PhoneControl.stop(armLock = false)
        } catch (_: Exception) {
        }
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

    // v3.23.50: texto da notificação "Chat trabalhando" segue o que
    // a IA está fazendo (pensando, ferramenta, nova tentativa).
    val workNote = if (sending) workNoteFor(streamingText) else ""
    LaunchedEffect(workNote) {
        if (workNote.isNotBlank()) AgentWork.update(context, workNote)
    }

    // v3.23.50: retomada automática. Ao abrir, a tarefa cortada
    // continua e a mensagem que ficou sem resposta é respondida. Ao
    // voltar ao app, um erro de conexão que aconteceu com o app em
    // segundo plano é tentado de novo uma vez.
    LaunchedEffect(loaded, autoResumeSnap, autoReplyConvId, foregroundReturns) {
        if (!loaded || sending) return@LaunchedEffect
        val snap = autoResumeSnap
        if (snap != null) {
            autoResumeSnap = null
            autoReplyConvId = null
            AgentWork.clearPending(context)
            resumeTask(snap)
            return@LaunchedEffect
        }
        val pendingId = autoReplyConvId
        if (pendingId != null) {
            autoReplyConvId = null
            AgentWork.clearPending(context)
            val conv = conversations.firstOrNull { it.id == pendingId }
            if (conv != null && conv.messages.lastOrNull()?.role == "user") {
                activeConversationId = conv.id
                generateResponse(conv)
            }
            return@LaunchedEffect
        }
        if (foregroundReturns > 0) {
            val conv = activeConversation() ?: return@LaunchedEffect
            val last = conv.messages.lastOrNull() ?: return@LaunchedEffect
            val before = conv.messages.getOrNull(conv.messages.size - 2)
            if (last.role == "error" && before?.role == "user" &&
                last.id != lastAutoRetryMessageId &&
                isConnectionError(last.text)
            ) {
                lastAutoRetryMessageId = last.id
                conv.messages.removeAt(conv.messages.size - 1)
                messagesVersion++
                persistConversations()
                generateResponse(conv)
            }
        }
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
            speaker.speak(text, 1f, inCall = callActive) { finishOnce() }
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
                val player = PcmPlayer(24000, communication = callActive, volume = 1f)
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
                    speaker.speak(text, 1f, inCall = callActive) { finishOnce() }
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
        inputState.value = if (base.isBlank()) clean else "$base $clean"
    }

    // Reserva sem chave Gemini/Groq: reconhecedor do aparelho,
    // escrevendo na caixa enquanto ele fala.
    val dictationRecognizer = remember {
        VoiceRecognizer(
            context = context,
            onPartial = { partial ->
                val base = dictationBaseInput.trimEnd()
                inputState.value = if (base.isBlank()) partial.trim()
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
            dictationBaseInput = inputState.value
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
            inputState.value = dictationBaseInput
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
                                        is StreamEvent.ToolCalls ->
                                            Unit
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
            if (pendingCommonControl == null) {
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
        avisosInitialTab = "nao_consegui"
        sidebarTab = "avisos"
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
    fun handleCommonCallSpeech(
        spoken: String,
        quote: Pair<String, String>? = null
    ) {
        callTranscript = spoken
        lastCallSpeech = spoken
        PhoneControl.noteRequest(spoken)
        // Sim/Não falado destrava a ação guardada
        // (v3.23.28), igual ao botão e ao sim digitado.
        if (pendingToolText != null) {
            when {
                PhoneControl.isShortConfirm(spoken) -> {
                    answerChoiceRef?.invoke(true)
                    return
                }
                PhoneControl.isShortRefusal(spoken) -> {
                    answerChoiceRef?.invoke(false)
                    return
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
                                "confirmado=true."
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
        // Retomada (v3.23.38): ele respondeu; a tarefa guardada que
        // esperava por isso deixa de valer (a ação segue pelo caminho
        // normal da confirmação).
        if (taskResume?.status == "aguardando_você") {
            taskResume = null
            TaskResume.clear(context)
        }
        // Ação genérica guardada (v3.23.28): permissão por
        // ferramenta e afins. Sim executa 1 vez com o sim
        // dele registrado; se a própria ação pedir outra
        // confirmação, a pergunta volta com Sim/Não. Não
        // cancela e limpa a pendência.
        val pendingTool = pendingToolText
        if (pendingTool != null) {
            pendingToolText = null
            if (!yes) {
                PhoneControl.cancelPendingConfirmation()
                postAssistantNote(
                    "Não fiz. A ação foi cancelada."
                )
                return
            }
            PhoneControl.noteUserSpeech("sim")
            scope.launch {
                val args = try {
                    org.json.JSONObject(pendingTool.second)
                        .put("confirmado", true)
                } catch (_: Exception) {
                    org.json.JSONObject()
                        .put("confirmado", true)
                }
                val result = withContext(Dispatchers.IO) {
                    PhoneControl.execute(
                        context, pendingTool.first, args
                    )
                }
                PhoneControl.finishTask()
                val actions = pendingCallActions.toList()
                pendingCallActions.clear()
                val askingAgain = result.optBoolean(
                    "precisa_confirmacao", false
                ) && !(pendingTool.first ==
                    "atualizar_aplicativo" &&
                    !result.optBoolean(
                        "permissao_pergunta", false
                    ))
                if (askingAgain) {
                    pendingToolText =
                        pendingTool.first to args.toString()
                    val question = result
                        .optString("falar")
                        .ifBlank {
                            result.optString("proposta")
                        }
                        .ifBlank { "Posso fazer isso?" }
                    pendingChoiceLabel = question
                    val conv = ensureConversation()
                    conv.messages.add(
                        ChatMessage(
                            role = "assistant",
                            text = question +
                                "\n\nToque em Sim ou Não " +
                                "aqui embaixo, ou " +
                                "responda sim ou não.",
                            actions = actions,
                            execStatus =
                                "Esperando sua confirmação"
                        )
                    )
                    conv.updatedAt =
                        System.currentTimeMillis()
                    messagesVersion++
                    persistConversations()
                    return@launch
                }
                val conv = ensureConversation()
                conv.messages.add(
                    ChatMessage(
                        role = "assistant",
                        text = result.optString("falar")
                            .ifBlank {
                                result.optString("mensagem")
                            }
                            .ifBlank {
                                if (result.optBoolean(
                                        "ok", false
                                    )
                                ) {
                                    "Feito, com a sua " +
                                        "confirmação."
                                } else {
                                    "Não consegui fazer."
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
        // Lista 4 por texto: proposta aguardando Sim/Não.
        val pendingL4 = pendingLista4Text
        if (pendingL4 != null && !callActive) {
            pendingLista4Text = null
            if (!yes) {
                PhoneControl.cancelSkillProposal()
                PhoneControl.cancelGithubProposal()
                if (pendingL4.first ==
                    "github_propor_correcao" &&
                    presentNextGithubProposal()
                ) {
                    return
                }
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
                        context,
                        // Lista 5: o Sim dele na proposta
                        // envia exatamente o que foi
                        // guardado/mostrado.
                        if (pendingL4.first ==
                            "github_propor_correcao"
                        ) {
                            "github_enviar_correcao"
                        } else {
                            pendingL4.first
                        },
                        args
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
                if (pendingL4.first ==
                    "github_propor_correcao"
                ) {
                    presentNextGithubProposal()
                }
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

    answerChoiceRef = { answerChoice(it) }

    fun startCallInner() {
        // v2.6: chamada nova só nasce depois de matar qualquer
        // sessão anterior (inclusive órfã de tela recriada).
        VoiceSessions.stopAll(context)
        liveCall = null
        liveSearchJob?.cancel(); liveSearchJob = null
        commonControlJob?.cancel(); commonControlJob = null
        speakGeneration++
        val gen = ++callGeneration
        // v3.23.19: chamada no fone de ouvido do aparelho
        // (fone/Bluetooth conectado continua respeitado).
        CallAudioRoute.enter(context, "call")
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
        stopScreenVision()
        stopNotebookVision()
        // v3.23.39: desligar a chamada encerra o controle do celular
        // mas NÃO arma a trava de "para" — ela é do chat, e o
        // próximo pedido digitado tem que executar normalmente.
        PhoneControl.stop(armLock = false)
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
        CallAudioRoute.exit(context, "call")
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
            // Lista 5: token do GitHub nunca via backup,
            // nos 2 sentidos (exportar já não inclui, pois
            // allKeys só percorre os provedores).
            for (id in keys.keys()) {
                if (id != "github") {
                    store.setKey(id, keys.optString(id))
                }
            }
            val extras = root.optJSONObject("extras") ?: JSONObject()
            for (id in extras.keys()) {
                if (id != "github") {
                    store.setExtra(id, extras.optString(id))
                }
            }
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
                    val wasInBackground = appInBackground
                    appInBackground = false
                    CallBubbleService.hide(context)
                    // v3.23.50: voltou ao app: confere se algo foi
                    // cortado enquanto estava atrás e retoma.
                    if (wasInBackground && !sending) {
                        TaskResume.load(context)
                            ?.takeIf { it.resumable() && autoResumable(it) }
                            ?.let { snap ->
                                autoResumeSnap = snap
                                taskResume = null
                            }
                        foregroundReturns++
                    }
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
        PhoneControl.onWebSearch = { rawQuery, wantsVideo, _ ->
            val query = rawQuery.trim().take(200)
            when {
                query.isBlank() -> JSONObject()
                    .put("ok", false)
                    .put("mensagem", "Faltou o assunto da pesquisa.")
                else -> {
                    // Pesquisa roda direto (v3.23.31):
                    // sem permissão de sim ou não, nem
                    // por chavinha nem por regra do
                    // Cérebro. O confirmado antigo não
                    // trava nem destrava pesquisa.
                    try {
                        val results = CallSearch.searchForCall(
                            query, wantsVideo
                        )
                        scope.launch {
                            pendingChoiceLabel = ""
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
            if (!sharedText.isNullOrBlank()) inputState.value = sharedText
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
            onAgentsChanged = { refreshUserAgents() },
            iniciativaSection = {
                IniciativaSection(
                    onDailySummaryNow = {
                        postAssistantNote(dailySummaryText())
                    }
                )
            },
            promptsSection = {
                PromptsSection(
                    quickPrompts,
                    onPromptsChange = { list ->
                        quickPrompts = list
                        scope.launch {
                            store.setPrompts(promptsToJson(list))
                        }
                    }
                )
            },
            initialTab = brainInitialTab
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
            actionsPageSource != null -> {
                // Página das ações (v3.23.36): voltar fecha
                // a página e devolve a conversa.
                actionsPageSource = null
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
                "github" ->
                    openSettings("github", "o GitHub")
                "personalizacao" -> {
                    personalizacaoTab = "menu"
                    openSettings("personalizacao", "a Personalização")
                }
                "pasta" -> openSettings(
                    "pasta", "Salvar conversas numa pasta"
                )
                "cerebro" -> {
                    brainInitialTab = "Memória"
                    openSettings("cerebro", "o Cérebro")
                }
                "voz" -> openSettings("voz", "a Voz")
                "controle" ->
                    "Controlar celular está desativado no " +
                        "aplicativo, a pedido dele; o " +
                        "registro está em Avisos."
                "comandos" -> {
                    avisosInitialTab = "comandos"
                    openSettings("avisos", "os Comandos, dentro de Avisos")
                }
                "comandos_ativos" ->
                    "Comandos ativos está desativado no " +
                        "aplicativo, a pedido dele; o " +
                        "registro está em Avisos."
                "nao_consegui" -> {
                    avisosInitialTab = "nao_consegui"
                    openSettings(
                        "avisos", "o Não consegui, dentro de Avisos"
                    )
                }
                // v3.1: ela toca em "Mandar pro Trevor" de
                // verdade — abre a página e o e-mail preenchido
                // para ele confirmar o envio.
                "mandar_lista_trevor", "mandar_pro_trevor" ->
                    sendFailureListToTrevor()
                "copiar_lista_nao_consegui", "copiar_lista" -> {
                    avisosInitialTab = "nao_consegui"
                    sidebarTab = "avisos"
                    settingsOpen = true
                    callScreenVisible = false
                    copyFailureList()
                }
                "prompts" -> {
                    brainInitialTab = "Prompts prontos"
                    openSettings(
                        "cerebro",
                        "os Prompts prontos, dentro do Cérebro"
                    )
                }
                "iniciativa" -> {
                    brainInitialTab = "Iniciativa"
                    openSettings(
                        "cerebro", "a Iniciativa, dentro do Cérebro"
                    )
                }
                "respostas" ->
                    openSettings("respostas", "as Respostas")
                "busca" -> {
                    avisosInitialTab = "busca"
                    openSettings(
                        "avisos",
                        "a Busca no histórico, dentro de Avisos"
                    )
                }
                "uso" -> openSettings("uso", "o Uso de hoje")
                "backup" -> openSettings(
                    "backup", "o Backup e restauração"
                )
                "seguranca" ->
                    openSettings("seguranca", "a Segurança")
                "projetos", "ideias" -> {
                    avisosInitialTab = "projetos"
                    openSettings(
                        "avisos",
                        "os Projetos futuros, dentro de Avisos"
                    )
                }
                "atualizacao" ->
                    openSettings("atualizacao", "a Atualização")
                "avisos" -> {
                    avisosInitialTab = "avisos"
                    openSettings("avisos", "os Avisos")
                }
                "dispositivos" ->
                    "Dispositivos saiu das Configurações: " +
                        "Controlar celular, Notebook e TV " +
                        "estão desativados, com registro " +
                        "em Avisos."
                "notebook" ->
                    "Notebook está desativado no " +
                        "aplicativo, a pedido dele; o " +
                        "registro está em Avisos."
                "tv" ->
                    "TV está desativada no aplicativo, " +
                        "a pedido dele; o registro está " +
                        "em Avisos."
                "permissoes" ->
                    "Permissões está desativado no " +
                        "aplicativo, a pedido dele; o " +
                        "registro está em Avisos."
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
                    "nao_consegui, " +
                    "mandar_lista_trevor, " +
                    "copiar_lista_nao_consegui, " +
                    "provedores, personalizacao, cerebro, voz, " +
                    "avisos, atualizacao, chamada, " +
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
                settingsOpen || drawerState.isOpen ||
                actionsPageSource != null
        ) {
            handleAppBack()
        }
        // v3.23.50: Voltar na conversa enquanto ela responde só manda
        // o app para trás, sem fechar a tela. Fechar a tela cancelava
        // a resposta.
        BackHandler(
            enabled = sending && !(locked || voiceRecording ||
                (callActive && callScreenVisible) ||
                settingsOpen || drawerState.isOpen ||
                actionsPageSource != null)
        ) {
            (context as? android.app.Activity)?.moveTaskToBack(true)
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
                    // Cópia memorizada da lista (lista 8, v3.23.6): antes
                    // era cópia nova a cada recomposição e os balões
                    // redesenhavam à toa. A chave inclui messagesVersion,
                    // que sobe em toda troca dentro da lista (marca-texto
                    // e reação inclusive, o bug da v1.9), o tamanho
                    // (mensagem nova/removida) e a conversa aberta.
                    val messages = remember(
                        conv?.id, messagesVersion, conv?.messages?.size
                    ) { conv?.messages?.toList().orEmpty() }
                    // Callbacks estáveis (fluidez, v3.23.7): antes eram
                    // lambdas novas a cada recomposição e a lista de
                    // balões redesenhava junto com qualquer mudança da
                    // tela. rememberUpdatedState garante que o callback
                    // guardado sempre chama a versão mais nova.
                    val onQuoteMessageLatest = rememberUpdatedState<(ChatMessage) -> Unit> { msg ->
                        pendingQuote =
                            (if (msg.role == "user") "Você" else "IA") to msg.text
                    }
                    val onQuoteMessageStable = remember {
                        { msg: ChatMessage -> onQuoteMessageLatest.value(msg) }
                    }
                    val onQuoteTextLatest = rememberUpdatedState<(String, String) -> Unit> { author, trecho ->
                        pendingQuote = author to trecho
                    }
                    val onQuoteTextStable = remember {
                        { author: String, trecho: String ->
                            onQuoteTextLatest.value(author, trecho)
                        }
                    }
                    val onSaveToFolderLatest = rememberUpdatedState<(ChatMessage) -> Unit> { msg ->
                        saveToFolderMsg = msg
                    }
                    val onSaveToFolderStable = remember {
                        { msg: ChatMessage -> onSaveToFolderLatest.value(msg) }
                    }
                    val onEditMessageLatest = rememberUpdatedState<(ChatMessage) -> Unit> { msg ->
                        editingMsg = msg
                    }
                    val onEditMessageStable = remember {
                        { msg: ChatMessage -> onEditMessageLatest.value(msg) }
                    }
                    val onRegenerateLatest = rememberUpdatedState<(ChatMessage) -> Unit> { msg ->
                        regenerateMessage(msg)
                    }
                    val onRegenerateStable = remember {
                        { msg: ChatMessage -> onRegenerateLatest.value(msg) }
                    }
                    val onBranchLatest = rememberUpdatedState<(ChatMessage) -> Unit> { msg ->
                        branchFromMessage(msg)
                    }
                    val onBranchStable = remember {
                        { msg: ChatMessage -> onBranchLatest.value(msg) }
                    }
                    val onDeleteMessageLatest = rememberUpdatedState<(ChatMessage) -> Unit> { msg ->
                        deletingMsg = msg
                    }
                    val onDeleteMessageStable = remember {
                        { msg: ChatMessage -> onDeleteMessageLatest.value(msg) }
                    }
                    val onSpeakMessageLatest = rememberUpdatedState<(ChatMessage) -> Unit> { msg ->
                        toggleSpeak(msg)
                    }
                    val onSpeakMessageStable = remember {
                        { msg: ChatMessage -> onSpeakMessageLatest.value(msg) }
                    }
                    val onReactionLatest =
                        rememberUpdatedState<(ChatMessage, String) -> Unit> { msg, reaction ->
                            val convNow = activeConversation()
                            val idx = convNow?.messages
                                ?.indexOfFirst { it.id == msg.id } ?: -1
                            if (convNow != null && idx >= 0) {
                                convNow.messages[idx] =
                                    convNow.messages[idx].copy(reaction = reaction)
                                messagesVersion++
                                persistConversations()
                            }
                        }
                    val onReactionStable = remember {
                        { msg: ChatMessage, reaction: String ->
                            onReactionLatest.value(msg, reaction)
                        }
                    }
                    val onHighlightsLatest =
                        rememberUpdatedState<(ChatMessage, List<TextHighlight>) -> Unit> { msg, highlights ->
                            val convNow = activeConversation()
                            val idx = convNow?.messages
                                ?.indexOfFirst { it.id == msg.id } ?: -1
                            if (convNow != null && idx >= 0) {
                                convNow.messages[idx] =
                                    convNow.messages[idx].copy(highlights = highlights)
                                messagesVersion++
                                persistConversations()
                            }
                        }
                    val onHighlightsStable = remember {
                        { msg: ChatMessage, highlights: List<TextHighlight> ->
                            onHighlightsLatest.value(msg, highlights)
                        }
                    }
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
                            sending = sending ||
                                pendingChoiceLabel.isNotBlank(),
                            waitingConfirmation = !sending &&
                                pendingChoiceLabel.isNotBlank(),
                            liveSteps = if (
                                sending ||
                                pendingChoiceLabel.isNotBlank()
                            ) {
                                actionSteps.filter {
                                    it.atMs >= sendingStartedAt
                                }
                            } else {
                                emptyList()
                            },
                            scrollKey = messages.size to streamingText.length,
                            onQuoteMessage = onQuoteMessageStable,
                            onQuoteText = onQuoteTextStable,
                            onSaveToFolder = if (activeConversation()?.folders.isNullOrEmpty()) null
                            else onSaveToFolderStable,
                            fontScale = fontScale,
                            onEditMessage = onEditMessageStable,
                            onRegenerateMessage = onRegenerateStable,
                            onBranchMessage = onBranchStable,
                            onDeleteMessage = onDeleteMessageStable,
                            bubbleStyle = bubbleStyle,
                            showAvatars = showAvatars,
                            userAvatarUri = userAvatarUri,
                            aiAvatarUri = aiAvatarUri,
                            messageSpacing = messageSpacing,
                            onSpeakMessage = onSpeakMessageStable,
                            onReactionChange = onReactionStable,
                            speakingMsgId = speakingMsgId,
                            onHighlightsChange = onHighlightsStable,
                            // Página própria das ações (v3.23.36).
                            onOpenLiveActions = {
                                actionsPageSource = "live"
                            },
                            onOpenMessageActions = { msg ->
                                actionsPageSource = msg.id
                            },
                            onPickOption = { n ->
                                sendMessage(n.toString(), emptyList())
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

                    // Retomada (v3.23.38): tarefa guardada no aparelho,
                    // oferece continuar de onde parou.
                    val pendingTask = taskResume
                    if (pendingTask != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Tarefa em andamento",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    when {
                                        pendingTask.status == "aguardando_você" ->
                                            "Parei esperando sua resposta: " +
                                                pendingTask.note.take(160)
                                        pendingTask.status == "interrompida" ->
                                            "A conexão caiu no meio de: " +
                                                pendingTask.userRequest.take(120)
                                        else ->
                                            "Parei no meio de: " +
                                                pendingTask.userRequest.take(120)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (pendingTask.status != "aguardando_você") {
                                TextButton(onClick = { resumeTask(pendingTask) }) {
                                    Text("Continuar")
                                }
                            }
                            IconButton(onClick = {
                                taskResume = null
                                TaskResume.clear(context)
                            }) {
                                Icon(Icons.Filled.Close, contentDescription = "Descartar tarefa")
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
                                    Row(
                                        verticalAlignment =
                                            Alignment.CenterVertically
                                    ) {
                                    // Execuções ao vivo
                                    // (v3.23.24): a mesma
                                    // rodinha da conversa ao
                                    // lado da linha do que ela
                                    // está fazendo agora.
                                    if (actionSteps.lastOrNull()
                                            ?.let {
                                                it.status ==
                                                    ActionSteps.Status
                                                        .FAZENDO &&
                                                    it.atMs >=
                                                    callStartedAt
                                            } == true
                                    ) {
                                        CircularProgressIndicator(
                                            modifier =
                                                Modifier.size(14.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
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
                        pendingToolText != null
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
                        inputState = inputState,
                        onInputChange = { inputState.value = it },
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
                            val text = inputState.value
                            val atts = pendingAttachments.toList()
                            val quote = pendingQuote
                            inputState.value = ""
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
                    inputState.value = if (inputState.value.isBlank()) prompt.text
                    else inputState.value.trimEnd() + " " + prompt.text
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
                    avisosInitialTab = avisosInitialTab,
                    agents = allAgents(),
                    onDailySummaryNow = {
                        postAssistantNote(dailySummaryText())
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

        // Página própria das ações (v3.23.36): lista completa em
        // tela cheia, com título, botão de voltar e detalhe de
        // cada ação ao tocar. Vale para o bloco ao vivo e para
        // o bloco de uma resposta já concluída.
        val actionsPageKey = actionsPageSource
        if (actionsPageKey != null) {
            val livePage = actionsPageKey == "live"
            // Bloco ao vivo aberto enquanto ela trabalha: os passos
            // chegam em tempo real. Terminando a resposta, a página
            // passa a mostrar as ações guardadas na resposta final.
            val liveActive = livePage &&
                (sending || pendingChoiceLabel.isNotBlank())
            val liveNow = if (liveActive) {
                actionSteps.filter { it.atMs >= sendingStartedAt }
            } else {
                emptyList()
            }
            val msgNow = when {
                !livePage -> activeConversation()?.messages
                    ?.firstOrNull { it.id == actionsPageKey }
                liveNow.isEmpty() && !liveActive ->
                    activeConversation()?.messages
                    ?.lastOrNull {
                        it.role == "assistant" &&
                            it.actions.isNotEmpty()
                    }
                else -> null
            }
            val pageItems = if (liveNow.isNotEmpty()) {
                liveNow.map { step ->
                    ActionPageItem(
                        title = liveStepTitle(step),
                        detail = liveStepDetail(step),
                        state = when (step.status) {
                            ActionSteps.Status.FAZENDO ->
                                ActionPageState.FAZENDO
                            ActionSteps.Status.FEITO ->
                                ActionPageState.FEITO
                            ActionSteps.Status.NAO_CONSEGUI ->
                                ActionPageState.ERRO
                            ActionSteps.Status.CONFIRMACAO ->
                                ActionPageState.CONFIRMACAO
                        }
                    )
                }
            } else {
                msgNow?.actions.orEmpty().map { entry ->
                    ActionPageItem(
                        title = actionTitleOf(entry),
                        detail = actionDetailOf(entry)
                    )
                }
            }
            val pageSubtitle = buildString {
                append(
                    if (pageItems.size == 1) "1 ação"
                    else "${pageItems.size} ações"
                )
                if (liveActive) {
                    append(" · em andamento")
                } else if (!msgNow?.execStatus.isNullOrBlank()) {
                    append(" · ")
                    append(msgNow?.execStatus)
                }
            }
            ActionsPage(
                title = if (liveActive) {
                    "O que ela está fazendo"
                } else {
                    "Ações desta resposta"
                },
                subtitle = pageSubtitle,
                items = pageItems,
                onBack = { actionsPageSource = null }
            )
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
                // Desativado (v3.23.30): não controla.
                return
                phoneFx = fx.coerceIn(0f, 1f)
                phoneFy = fy.coerceIn(0f, 1f)
                userMovedPhoneAt = System.currentTimeMillis()
                PhoneControl.userTookControl()
                ScreenMarkers.moveCursorDirect(
                    context, phoneFx, phoneFy
                )
            }
            fun moveNotebookCursor(fx: Float, fy: Float) {
                // Desativado (v3.23.30): não controla.
                return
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
                // Desativado (v3.23.30): não controla.
                return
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
                // Desativado (v3.23.30): não controla.
                return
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

            // Prévia em tela cheia desativada junto com
            // Controlar celular/Notebook (v3.23.30).
            if (false) {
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
                            pendingNotebookText != null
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
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Ações nesta chamada",
                                style = MaterialTheme
                                    .typography.titleMedium
                                    .copy(
                                        fontWeight =
                                            FontWeight.Bold
                                    )
                            )
                            Spacer(Modifier.height(6.dp))
                            StepsBox(
                                phoneSteps,
                                "Nada ainda nesta chamada."
                            )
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
    waitingConfirmation: Boolean = false,
    liveSteps: List<ActionSteps.Step> = emptyList(),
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
    messageSpacing: String = "normal",
    // Página própria das ações (v3.23.36): o bloco ao vivo e o
    // bloco da resposta concluída abrem a lista completa lá.
    onOpenLiveActions: (() -> Unit)? = null,
    onOpenMessageActions: ((ChatMessage) -> Unit)? = null,
    // v3.23.50 (motor do chatcode): opções do Principal viram botões.
    onPickOption: ((Int) -> Unit)? = null
) {
    val listState = rememberLazyListState()
    val extra = if (sending) 1 else 0
    // Avisa o fundo do tema que a conversa está rolando, para a
    // animação dele congelar durante a rolagem (fluidez, v3.23.7).
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
            ConversationScroll.scrolling = scrolling
        }
    }
    // Rolagem automática (fluidez, v3.23.7): mensagem nova leva ao
    // fim como antes; já o crescimento da resposta chegando só puxa
    // se ele já estiver perto do fim — rolando para cima no meio da
    // resposta, a tela não briga mais com ele.
    val lastMessageCount = remember { object { var value = -1 } }
    LaunchedEffect(scrollKey, extra) {
        val total = messages.size + extra
        if (total > 0) {
            val newMessage = messages.size != lastMessageCount.value
            lastMessageCount.value = messages.size
            val lastVisible = listState.layoutInfo.visibleItemsInfo
                .lastOrNull()?.index ?: -1
            val nearBottom = lastVisible >= total - 3
            if (newMessage || nearBottom) {
                listState.animateScrollToItem(total - 1)
            }
        }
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
        items(messages, key = { it.id }, contentType = { it.role }) { msg ->
            MessageBubble(
                msg, onQuoteMessage = onQuoteMessage, onQuoteText = onQuoteText,
                onSaveToFolder = onSaveToFolder, onHighlightsChange = onHighlightsChange,
                fontScale = fontScale, onEditMessage = onEditMessage,
                onRegenerateMessage = onRegenerateMessage, onBranchMessage = onBranchMessage, onDeleteMessage = onDeleteMessage,
                onSpeakMessage = onSpeakMessage, onReactionChange = onReactionChange,
                speaking = speakingMsgId == msg.id,
                bubbleStyle = bubbleStyle, showAvatars = showAvatars,
                userAvatarUri = userAvatarUri, aiAvatarUri = aiAvatarUri,
                onOpenActionsPage = onOpenMessageActions?.let { open ->
                    { open(msg) }
                }
            )
        }
        // v3.23.50: quando o Principal para antes de mudar algo e
        // mostra as opções, cada opção vira um botão. Tocar manda o
        // número, igual a digitar.
        val lastMsg = messages.lastOrNull()
        val choiceOptions = if (!sending && onPickOption != null &&
            lastMsg != null && lastMsg.role == "assistant"
        ) Orchestrator.choiceButtons(lastMsg.text, lastMsg.createdAt) else emptyList()
        if (choiceOptions.isNotEmpty()) {
            item(key = "opcoes_" + lastMsg!!.id, contentType = "opcoes") {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    choiceOptions.forEachIndexed { i, label ->
                        if (i == 0) {
                            Button(
                                onClick = { onPickOption?.invoke(i + 1) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("${i + 1}. $label", maxLines = 2) }
                        } else {
                            OutlinedButton(
                                onClick = { onPickOption?.invoke(i + 1) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("${i + 1}. $label", maxLines = 2) }
                        }
                    }
                }
            }
        }
        if (sending) {
            item(key = "streaming", contentType = "streaming") {
              Column {
                // JSON de ação chegando fica escondido
                // (v3.23.26): aparecem os pontinhos e o
                // cartão de execução, não o JSON cru.
                val hideStreamingJson =
                    looksLikeActionJson(streamingText)
                if ((streamingText.isEmpty() ||
                        hideStreamingJson) &&
                    !waitingConfirmation
                ) {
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
                } else if (streamingText.isNotEmpty() &&
                    !hideStreamingJson
                ) {
                    MessageBubble(
                        // Id fixo: o balão da resposta chegando é o
                        // mesmo a cada pedaço, sem remontar do zero.
                        ChatMessage(
                            id = "streaming",
                            role = "assistant", text = streamingText
                        ),
                        onQuoteMessage = null,
                        onQuoteText = null,
                        bubbleStyle = bubbleStyle, showAvatars = showAvatars,
                        userAvatarUri = userAvatarUri, aiAvatarUri = aiAvatarUri
                    )
                }
                // Execuções ao vivo (v3.23.24/27): todos
                // os processos desta resposta, geral para
                // qualquer execução. Bloco compacto:
                // cerca de 5 itens, rolagem dentro dele,
                // "Ver todas as ações" abre a página
                // própria (v3.23.36), item atual sempre
                // visível e detalhe aberto na hora;
                // tocar em outro item abre o dele.
                if (liveSteps.isNotEmpty()) {
                    var liveOpenStep by remember {
                        mutableStateOf(-1L)
                    }
                    val liveScroll = rememberScrollState()
                    val lastStep = liveSteps.lastOrNull()
                    LaunchedEffect(
                        lastStep?.id, liveSteps.size,
                        lastStep?.status
                    ) {
                        if (lastStep != null) {
                            liveOpenStep = lastStep.id
                        }
                        liveScroll.animateScrollTo(100000)
                    }
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp)
                    ) {
                        Column(
                            Modifier.padding(
                                horizontal = 12.dp, vertical = 8.dp
                            )
                        ) {
                            Column(
                                Modifier
                                    .heightIn(max = 190.dp)
                                    .verticalScroll(liveScroll),
                                verticalArrangement =
                                    Arrangement.spacedBy(5.dp)
                            ) {
                                liveSteps.forEach { step ->
                                    Column {
                                        Row(
                                            verticalAlignment =
                                                Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(
                                                    RoundedCornerShape(8.dp)
                                                )
                                                .clickable {
                                                    liveOpenStep =
                                                        if (liveOpenStep == step.id) -1L
                                                        else step.id
                                                }
                                                .padding(vertical = 2.dp)
                                        ) {
                                            when (step.status) {
                                                ActionSteps.Status.FAZENDO ->
                                                    CircularProgressIndicator(
                                                        modifier =
                                                            Modifier.size(15.dp),
                                                        strokeWidth = 2.dp
                                                    )
                                                ActionSteps.Status.FEITO ->
                                                    Icon(
                                                        Icons.Filled.Check,
                                                        contentDescription =
                                                            "Feito",
                                                        tint = Color(0xFF4ADE80),
                                                        modifier =
                                                            Modifier.size(16.dp)
                                                    )
                                                ActionSteps.Status
                                                    .NAO_CONSEGUI ->
                                                    Icon(
                                                        Icons.Filled.Close,
                                                        contentDescription =
                                                            "Não consegui",
                                                        tint = MaterialTheme
                                                            .colorScheme.error,
                                                        modifier =
                                                            Modifier.size(16.dp)
                                                    )
                                                ActionSteps.Status
                                                    .CONFIRMACAO ->
                                                    Box(
                                                        Modifier
                                                            .size(15.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                MaterialTheme
                                                                    .colorScheme
                                                                    .primary
                                                            )
                                                    )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                liveStepTitle(step),
                                                style = MaterialTheme
                                                    .typography.bodyMedium
                                                    .copy(fontSize = 13.sp),
                                                color = MaterialTheme
                                                    .colorScheme
                                                    .onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                if (liveOpenStep == step.id) {
                                                    Icons.Filled.KeyboardArrowUp
                                                } else {
                                                    Icons.Filled.KeyboardArrowDown
                                                },
                                                contentDescription =
                                                    "Ver detalhe da ação",
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme
                                                    .colorScheme
                                                    .onSurfaceVariant
                                            )
                                        }
                                        if (liveOpenStep == step.id) {
                                            val detailText =
                                                liveStepDetail(step)
                                            Text(
                                                detailText,
                                                style = MaterialTheme
                                                    .typography.bodyMedium
                                                    .copy(fontSize = 12.sp),
                                                color = MaterialTheme
                                                    .colorScheme
                                                    .onSurfaceVariant,
                                                modifier = Modifier
                                                    .padding(
                                                        start = 23.dp,
                                                        top = 2.dp,
                                                        bottom = 4.dp
                                                    )
                                            )
                                        }
                                    }
                                }
                                if (liveSteps.none {
                                        it.status ==
                                            ActionSteps.Status.FAZENDO ||
                                            it.status ==
                                            ActionSteps.Status.CONFIRMACAO
                                    }
                                ) {
                                    Row(
                                        verticalAlignment =
                                            Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(15.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "Pensando no próximo passo...",
                                            style = MaterialTheme
                                                .typography.bodyMedium
                                                .copy(fontSize = 13.sp),
                                            color = MaterialTheme
                                                .colorScheme
                                                .onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            if (liveSteps.size > 5) {
                                Text(
                                    "Ver todas as ações " +
                                        "(${liveSteps.size} itens)",
                                    style = MaterialTheme
                                        .typography.bodyMedium
                                        .copy(fontSize = 13.sp),
                                    color = MaterialTheme
                                        .colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            onOpenLiveActions?.invoke()
                                        }
                                        .padding(
                                            vertical = 4.dp,
                                            horizontal = 2.dp
                                        )
                                )
                            }
                        }
                    }
                }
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
    aiAvatarUri: String = "",
    // Abre a página própria com todas as ações (v3.23.36).
    onOpenActionsPage: (() -> Unit)? = null
) {
    val isUser = msg.role == "user"
    val isError = msg.role == "error"
    // JSON de ação salvo antigo (v3.23.27): nunca cru na
    // tela; o dado guardado não é apagado.
    val displayText = if (!isUser && !isError &&
        attemptedActionJson(msg.text)
    ) {
        "Ação não executada."
    } else {
        msg.text
    }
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
    // Balão pronto guardado (fluidez, v3.23.7): a varredura de
    // vídeo/link do texto fica em cache por mensagem; rolar de volta
    // não varre o texto de novo. No streaming (sem callbacks) não
    // mostra, para não piscar com link ainda incompleto.
    val scanned = remember(msg.id, msg.text, isError, onQuoteMessage) {
        if (!isError && onQuoteMessage != null) {
            cachedBubbleScan(msg.id, msg.text)
        } else {
            emptyList<com.cysarnujon.chat.ui.YouTubeVideo>() to emptyList<String>()
        }
    }
    val youTubeVideos = scanned.first
    // Links de site (fora o YouTube) viram cartão de prévia abaixo do balão.
    val previewLinks = scanned.second

    // Posição do balão guardada FORA do estado do Compose (lista 8,
    // v3.23.6): antes era mutableState e cada quadro da rolagem escrevia
    // nela, redesenhando todos os balões visíveis sem parar. A posição só
    // serve para ancorar o menu flutuante de seleção de texto; o menu lê
    // o valor guardado quando abre (a abertura já redesenha pelo estado
    // do próprio menu), então seleção e marca-texto funcionam igual.
    val containerPos = remember(msg.id) {
        object { var value = IntOffset.Zero }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                containerPos.value = IntOffset(pos.x.toInt(), pos.y.toInt())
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
                    if (displayText.isNotEmpty()) {
                        val codeBg = MaterialTheme.colorScheme.surfaceVariant
                        // Texto selecionável: segurar e selecionar abre o menu
                        // Copiar / Citar trecho / Selecionar tudo.
                        CompositionLocalProvider(LocalTextToolbar provides toolbar) {
                            SelectionContainer(
                                modifier = Modifier.align(Alignment.Start)
                            ) {
                                Text(
                                    // Texto formatado + marca-texto
                                    // guardados por mensagem (fluidez,
                                    // v3.23.7): remontar o balão ao
                                    // rolar não reformata o texto. A
                                    // chave inclui texto e marcações,
                                    // então editar ou marcar refaz só
                                    // este balão. No streaming (sem
                                    // callbacks) formata direto.
                                    text = remember(
                                        msg.id, displayText, msg.highlights, codeBg
                                    ) {
                                        if (onQuoteMessage != null) {
                                            cachedBubbleText(
                                                msg.id, displayText,
                                                msg.highlights, codeBg
                                            )
                                        } else {
                                            applyHighlights(
                                                markdownToAnnotated(
                                                    displayText, codeBg
                                                ),
                                                msg.highlights
                                            )
                                        }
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
                    // Ações na conversa (v3.6/3.23.27):
                    // recolhidas; abrindo, bloco compacto
                    // com cerca de 5 itens, rolagem dentro
                    // dele e detalhe de cada ação ao tocar.
                    // "Ver todas as ações" abre a página
                    // própria (v3.23.36): antes o expandir
                    // crescia o bloco dentro da lista e
                    // fechava o aplicativo.
                    if (msg.actions.isNotEmpty() ||
                        msg.execStatus.isNotBlank()
                    ) {
                        var actionsOpen by remember(msg.id) {
                            mutableStateOf(false)
                        }
                        var openActionIndex by remember(msg.id) {
                            mutableStateOf(-1)
                        }
                        val actionsScroll = rememberScrollState()
                        Spacer(Modifier.height(4.dp))
                        if (msg.actions.isNotEmpty()) {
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
                        }
                        if (actionsOpen && msg.actions.isNotEmpty()) {
                            Column(
                                Modifier
                                    .align(Alignment.Start)
                                    .fillMaxWidth()
                                    .heightIn(max = 190.dp)
                                    .verticalScroll(actionsScroll)
                                    .padding(start = 8.dp, top = 2.dp)
                            ) {
                                msg.actions.forEachIndexed { index, action ->
                                    val detail = actionDetailOf(action)
                                    Column {
                                        Row(
                                            verticalAlignment =
                                                Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    openActionIndex =
                                                        if (openActionIndex == index) -1
                                                        else index
                                                }
                                                .padding(vertical = 2.dp)
                                        ) {
                                            Text(
                                                "• " + actionTitleOf(action),
                                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                                color = LocalContentColor.current.copy(alpha = 0.85f),
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                if (openActionIndex == index) {
                                                    Icons.Filled.KeyboardArrowUp
                                                } else {
                                                    Icons.Filled.KeyboardArrowDown
                                                },
                                                contentDescription =
                                                    "Ver detalhe da ação",
                                                modifier = Modifier.size(16.dp),
                                                tint = LocalContentColor.current.copy(alpha = 0.7f)
                                            )
                                        }
                                        if (openActionIndex == index) {
                                            Text(
                                                detail.ifBlank {
                                                    "Sem detalhe guardado " +
                                                        "desta ação."
                                                },
                                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                                color = LocalContentColor.current.copy(alpha = 0.75f),
                                                modifier = Modifier.padding(
                                                    start = 14.dp,
                                                    top = 2.dp,
                                                    bottom = 4.dp
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                            if (msg.actions.size > 5) {
                                Text(
                                    "Ver todas as ações " +
                                        "(${msg.actions.size} itens)",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .align(Alignment.Start)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            onOpenActionsPage?.invoke()
                                        }
                                        .padding(
                                            vertical = 4.dp,
                                            horizontal = 2.dp
                                        )
                                )
                            }
                        }
                        // Linha de estado final (v3.23.27):
                        // sempre claro se terminou, parou
                        // por erro ou espera confirmação.
                        if (msg.execStatus.isNotBlank()) {
                            val statusColor = when {
                                msg.execStatus.startsWith(
                                    "Parou por erro"
                                ) -> MaterialTheme.colorScheme.error
                                msg.execStatus.startsWith(
                                    "Esperando"
                                ) -> MaterialTheme.colorScheme.primary
                                else -> Color(0xFF4ADE80)
                            }
                            Row(
                                verticalAlignment =
                                    Alignment.CenterVertically,
                                modifier = Modifier
                                    .align(Alignment.Start)
                                    .padding(top = 2.dp)
                            ) {
                                Icon(
                                    when {
                                        msg.execStatus.startsWith(
                                            "Parou por erro"
                                        ) -> Icons.Filled.Close
                                        msg.execStatus.startsWith(
                                            "Esperando"
                                        ) -> Icons.Filled.MoreVert
                                        else -> Icons.Filled.Check
                                    },
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    msg.execStatus,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                    color = statusColor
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
                    x = (rect.center.x.toInt() - containerPos.value.x - approxHalfWidth)
                        .coerceAtLeast(0),
                    y = rect.top.toInt() - containerPos.value.y - above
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
/**
 * Cache pequeno de imagens dos balões (lista 8, v3.23.6): avatar e anexo
 * eram decodificados em tamanho cheio na thread principal toda vez que o
 * balão reentrava na tela durante a rolagem. Agora decodifica reduzido
 * uma vez e guarda; rolar de volta reaproveita.
 */
private val bubbleBitmapCache =
    object : LinkedHashMap<String, android.graphics.Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, android.graphics.Bitmap>?
        ): Boolean = size > 24
    }

/**
 * Cache do balão pronto (fluidez, v3.23.7): texto já formatado com
 * marca-texto e varredura de vídeo/link, por mensagem. Antes tudo
 * era refeito cada vez que o balão reentrava na tela rolando.
 */
private val bubbleTextCache =
    object : LinkedHashMap<String, androidx.compose.ui.text.AnnotatedString>(
        32, 0.75f, true
    ) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<
                String, androidx.compose.ui.text.AnnotatedString>?
        ): Boolean = size > 160
    }

private fun cachedBubbleText(
    msgId: String,
    text: String,
    highlights: List<TextHighlight>,
    codeBg: Color
): androidx.compose.ui.text.AnnotatedString {
    val key = msgId + "|" + text.length + "|" + text.hashCode() +
        "|" + highlights.hashCode() + "|" + codeBg.value
    synchronized(bubbleTextCache) { bubbleTextCache[key]?.let { return it } }
    val formatted = applyHighlights(markdownToAnnotated(text, codeBg), highlights)
    synchronized(bubbleTextCache) { bubbleTextCache[key] = formatted }
    return formatted
}

private val bubbleScanCache =
    object : LinkedHashMap<
        String,
        Pair<List<com.cysarnujon.chat.ui.YouTubeVideo>, List<String>>
    >(32, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<
                String,
                Pair<List<com.cysarnujon.chat.ui.YouTubeVideo>, List<String>>>?
        ): Boolean = size > 160
    }

private fun cachedBubbleScan(
    msgId: String,
    text: String
): Pair<List<com.cysarnujon.chat.ui.YouTubeVideo>, List<String>> {
    val key = msgId + "|" + text.length + "|" + text.hashCode()
    synchronized(bubbleScanCache) { bubbleScanCache[key]?.let { return it } }
    val scanned = extractYouTubeVideos(text) to extractPreviewLinks(text)
    synchronized(bubbleScanCache) { bubbleScanCache[key] = scanned }
    return scanned
}

private fun cachedBubbleBitmap(
    key: String,
    decode: () -> android.graphics.Bitmap?
): android.graphics.Bitmap? {
    synchronized(bubbleBitmapCache) { bubbleBitmapCache[key]?.let { return it } }
    val bitmap = decode() ?: return null
    synchronized(bubbleBitmapCache) { bubbleBitmapCache[key] = bitmap }
    return bitmap
}

/** Maior potência de 2 que mantém a imagem >= [target] no maior lado. */
private fun bitmapSampleSize(width: Int, height: Int, target: Int): Int {
    var sample = 1
    while (maxOf(width, height) / (sample * 2) >= target) sample *= 2
    return sample
}

@Composable
fun MessageAvatar(uriString: String, isUser: Boolean) {
    val context = LocalContext.current
    val bitmap = remember(uriString) {
        if (uriString.isBlank()) null else cachedBubbleBitmap("avatar:$uriString") {
            try {
                val bounds = android.graphics.BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                context.contentResolver.openInputStream(Uri.parse(uriString))?.use {
                    android.graphics.BitmapFactory.decodeStream(it, null, bounds)
                }
                val options = android.graphics.BitmapFactory.Options().apply {
                    inSampleSize = bitmapSampleSize(bounds.outWidth, bounds.outHeight, 128)
                }
                context.contentResolver.openInputStream(Uri.parse(uriString))?.use {
                    android.graphics.BitmapFactory.decodeStream(it, null, options)
                }
            } catch (_: Exception) {
                null
            }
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
    // Papel de parede reduzido e guardado (fluidez, v3.23.7): antes
    // decodificava em tamanho cheio na thread principal atrás da
    // conversa inteira. Agora reduz para no máximo ~1600px no maior
    // lado, uma vez, igual ao avatar.
    val bitmap = remember(uriString) {
        if (uriString.isBlank()) null else cachedBubbleBitmap(
            "wallpaper:$uriString"
        ) {
            try {
                val bounds = android.graphics.BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                context.contentResolver.openInputStream(
                    Uri.parse(uriString)
                )?.use {
                    android.graphics.BitmapFactory.decodeStream(it, null, bounds)
                }
                val options = android.graphics.BitmapFactory.Options().apply {
                    inSampleSize = bitmapSampleSize(
                        bounds.outWidth, bounds.outHeight, 1600
                    )
                }
                context.contentResolver.openInputStream(
                    Uri.parse(uriString)
                )?.use {
                    android.graphics.BitmapFactory.decodeStream(it, null, options)
                }
            } catch (_: Exception) {
                null
            }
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
    inputState: androidx.compose.runtime.State<String>,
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
    // Lido aqui dentro (fluidez, v3.23.7): digitar recompõe só o
    // Composer, não a conversa inteira.
    val input = inputState.value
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



/** Minúsculas e sem acentos, para pesquisar sem se preocupar com isso. */
fun normalizeForSearch(text: String): String =
    java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")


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
            // Binário (v3.23.29): guarda os bytes
            // para ele poder mandar como arquivo
            // novo pelo GitHub, exatamente o anexo.
            else -> if (bytes.size > 20_000_000) {
                null
            } else {
                Attachment(
                    name = name,
                    mimeType = mime,
                    dataUrl = "data:$mime;base64," +
                        Base64.encodeToString(
                            bytes, Base64.NO_WRAP
                        )
                )
            }
        }
    } catch (_: Exception) {
        null
    }
}

private fun decodeDataUrl(dataUrl: String): android.graphics.Bitmap? {
    return cachedBubbleBitmap("anexo:${dataUrl.length}:${dataUrl.hashCode()}") {
        try {
            val b64 = dataUrl.substringAfter("base64,", "")
            if (b64.isBlank()) return@cachedBubbleBitmap null
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            val bounds = android.graphics.BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val options = android.graphics.BitmapFactory.Options().apply {
                inSampleSize = bitmapSampleSize(bounds.outWidth, bounds.outHeight, 1024)
            }
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        } catch (_: Exception) {
            null
        }
    }
}



// ---- Notebook (v3.8): conectar no notebook dele ----

/**
 * Página "Notebook": endereço + código de 6 dígitos do
 * programinha no notebook, conectar (ele aceita lá na
 * primeira vez), estado, desconectar e revogar. Mesmo
 * padrão compacto das Configurações, sem bloco.
 */
