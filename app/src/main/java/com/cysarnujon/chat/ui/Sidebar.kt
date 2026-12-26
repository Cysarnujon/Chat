package com.cysarnujon.chat.ui

import android.graphics.drawable.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatLineSpacing
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HistoryToggleOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cysarnujon.chat.QuickPrompt
import com.cysarnujon.chat.control.Notebook
import com.cysarnujon.chat.control.PhoneControlService
import com.cysarnujon.chat.control.TvControl
import com.cysarnujon.chat.data.AgentType
import com.cysarnujon.chat.data.Conversation
import com.cysarnujon.chat.data.FONTS
import com.cysarnujon.chat.data.PROVIDERS
import com.cysarnujon.chat.data.Store
import com.cysarnujon.chat.normalizeForSearch
import com.cysarnujon.chat.ui.AccentColorSection
import com.cysarnujon.chat.ui.ActiveCommandsSection
import com.cysarnujon.chat.ui.AnswersSection
import com.cysarnujon.chat.ui.AvatarsSection
import com.cysarnujon.chat.ui.AvisosSection
import com.cysarnujon.chat.ui.BackupSection
import com.cysarnujon.chat.ui.BubbleStyleSection
import com.cysarnujon.chat.ui.CHAT_THEMES
import com.cysarnujon.chat.ui.CommandsSection
import com.cysarnujon.chat.ui.DocumentosSection
import com.cysarnujon.chat.ui.EquipeSection
import com.cysarnujon.chat.ui.FailureLogSection
import com.cysarnujon.chat.ui.FutureIdeasSection
import com.cysarnujon.chat.ui.GruposSection
import com.cysarnujon.chat.ui.IniciativaSection
import com.cysarnujon.chat.ui.LocalChatThemeStyle
import com.cysarnujon.chat.ui.NotebookSection
import com.cysarnujon.chat.ui.PermissoesSection
import com.cysarnujon.chat.ui.PhoneControlSettingsSection
import com.cysarnujon.chat.ui.ProjetosSection
import com.cysarnujon.chat.ui.PromptsSection
import com.cysarnujon.chat.ui.ProviderCard
import com.cysarnujon.chat.ui.SaveFolderSection
import com.cysarnujon.chat.ui.SecuritySection
import com.cysarnujon.chat.ui.SemanticSearchSection
import com.cysarnujon.chat.ui.SpacingSection
import com.cysarnujon.chat.ui.ThemeCard
import com.cysarnujon.chat.ui.ThemeExtras
import com.cysarnujon.chat.ui.ThemeExtrasSection
import com.cysarnujon.chat.ui.TopicosSection
import com.cysarnujon.chat.ui.TvSection
import com.cysarnujon.chat.ui.UpdateSection
import com.cysarnujon.chat.ui.UsageSection
import com.cysarnujon.chat.ui.VoiceSettingsSection
import com.cysarnujon.chat.ui.WallpaperSection
import com.cysarnujon.chat.ui.customThemeDef
import com.cysarnujon.chat.ui.rememberFontFamily

// Barra lateral e menu (separação em módulos, etapa 8):
// movido do MainActivity.kt sem mudar comportamento.

@Composable
fun SidebarContent(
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




@Composable
fun SidebarTab(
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
fun SubTab(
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
