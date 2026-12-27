package com.cysarnujon.chat.ui

import android.content.ClipData
import android.graphics.drawable.Icon
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipboardManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cysarnujon.chat.data.Folders
import com.cysarnujon.chat.update.Updater
import com.cysarnujon.chat.control.ChatNotificationListener
import com.cysarnujon.chat.control.CommandToggles
import com.cysarnujon.chat.control.FailureLog
import com.cysarnujon.chat.control.PhoneControl
import com.cysarnujon.chat.control.PhoneControlService
import com.cysarnujon.chat.control.ScreenMarkers
import com.cysarnujon.chat.control.ScreenVision
import com.cysarnujon.chat.control.TrevorEmail
import com.cysarnujon.chat.voice.CallBubbleService
import com.cysarnujon.chat.voice.CallModes
import com.cysarnujon.chat.voice.WakeWordService
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.cysarnujon.chat.normalizeForSearch

// Etapa 3 da separação em módulos (v3.23.5): as seções de Configurações
// Comandos, Comandos ativos, Não consegui, Pasta de salvamento e
// Atualizações saíram do MainActivity.kt sem mudar comportamento nem visual.

/**
 * Aba Comandos (v2.9): todos os comandos separados por tipo —
 * Android, YouTube, modos/chamada, aplicativo Chat e atalhos —
 * no padrão das Configurações: linhas limpas sem bloco/cartão,
 * categoria expansível ao tocar, sem texto sobrando.
 */
@Composable
fun CommandsSection() {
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
                " (registro em Avisos)",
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
fun ActiveCommandsSection() {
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
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            Text(
                "Oi",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.5.sp
                )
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
fun FailureLogSection() {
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
fun SaveFolderSection(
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
fun UpdateSection() {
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
