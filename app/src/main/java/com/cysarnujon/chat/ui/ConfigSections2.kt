package com.cysarnujon.chat.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cysarnujon.chat.MainActivity
import com.cysarnujon.chat.QuickPrompt
import com.cysarnujon.chat.data.Conversation
import com.cysarnujon.chat.data.GEMINI_EMBEDDING_MODELS
import com.cysarnujon.chat.data.GEMINI_VOICES
import com.cysarnujon.chat.data.PROVIDERS
import com.cysarnujon.chat.data.Store
import com.cysarnujon.chat.net.GeminiApi
import com.cysarnujon.chat.usageToday
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Etapa 4 da separação em módulos (v3.23.9): as seções restantes de
// Configurações Busca semântica, Prompts prontos, Uso, Respostas,
// Backup e restauração, Segurança, Voz e Ideias futuras saíram do
// MainActivity.kt sem mudar comportamento nem visual.

/**
 * Busca semântica no histórico usando embeddings gratuitos do Gemini:
 * compara o sentido da busca com o das conversas salvas.
 */
@Composable
fun SemanticSearchSection(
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
fun PromptsSection(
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
fun UsageSection(usageJson: String) {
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
fun AnswersSection(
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
                "Se o provedor ficar sobrecarregado (503), sem cota (429), " +
                    "com outro erro 5xx ou a internet cair, o aplicativo " +
                    "tenta de novo com espera crescente (2s, 5s, 10s, 20s) e, " +
                    "se continuar falhando, troca para o próximo provedor com " +
                    "chave salva, mostrando na conversa quem respondeu.",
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
fun BackupSection(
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
fun SecuritySection(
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
fun VoiceSettingsSection(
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
fun FutureIdeasSection() {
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
