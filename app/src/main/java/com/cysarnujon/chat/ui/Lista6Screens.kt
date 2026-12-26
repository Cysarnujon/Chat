package com.cysarnujon.chat.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cysarnujon.chat.control.AgentTeam
import com.cysarnujon.chat.control.Lista4
import com.cysarnujon.chat.control.Lista6
import com.cysarnujon.chat.data.AgentType
import com.cysarnujon.chat.data.ChatMessage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Telas da Lista 6 (v3.21): avatar de cada agente, conversa do
// agente igual à principal, vários grupos e Equipe/Grupos na
// barra lateral. Dados no Lista6/Lista4 (aparelho).

private fun fmtTime6(millis: Long): String =
    SimpleDateFormat("dd/MM HH:mm", Locale("pt", "BR"))
        .format(Date(millis))

private fun decodeReadyAsset(
    context: android.content.Context,
    assetPath: String
): Bitmap? = runCatching {
    val text = context.assets.open(assetPath)
        .bufferedReader().use { it.readText() }
    decodeScaled(Base64.decode(text, Base64.DEFAULT))
}.getOrNull()

private fun decodeScaled(bytes: ByteArray): Bitmap? {
    val bounds = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
    }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 256 &&
        bounds.outHeight / (sample * 2) >= 256
    ) {
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
    }
    return BitmapFactory.decodeByteArray(
        bytes, 0, bytes.size, opts
    )
}

/** Avatar redondo do agente (pronto, galeria ou gerado). */
@Composable
fun AgentAvatarView(
    agent: AgentType,
    sizeDp: Int = 40,
    refreshKey: Int = 0
) {
    val context = LocalContext.current
    val bitmap = remember(agent.id, refreshKey) {
        runCatching {
            val file = Lista6.avatarFile(context, agent.id)
            if (file != null) {
                decodeScaled(file.readBytes())
            } else {
                val ready = Lista6.readyAvatarFor(context, agent)
                if (ready == null) null
                else decodeReadyAsset(context, ready.assetPath)
            }
        }.getOrNull()
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                1.dp, MaterialTheme.colorScheme.outline,
                CircleShape
            )
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Avatar de ${agent.name}",
                modifier = Modifier.size(sizeDp.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
            Text(
                agent.name.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium
                    .copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/** Pilha de avatares dos primeiros agentes de um grupo. */
@Composable
private fun GroupAvatarView(
    members: List<AgentType>,
    refreshKey: Int = 0
) {
    if (members.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(40.dp).clip(CircleShape)
                .background(
                    MaterialTheme.colorScheme.surfaceVariant
                )
        ) {
            Icon(
                Icons.Filled.Groups, contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        }
        return
    }
    Row {
        members.take(3).forEachIndexed { index, member ->
            Box(
                Modifier.padding(
                    start = if (index == 0) 0.dp else 0.dp
                )
            ) {
                AgentAvatarView(member, 34, refreshKey)
            }
            if (index < members.take(3).size - 1) {
                Spacer(Modifier.width(2.dp))
            }
        }
    }
}

/** Trocar o avatar: pronto, galeria do celular ou gerar. */
@Composable
private fun AvatarPickerDialog(
    agent: AgentType,
    onDismiss: () -> Unit,
    onChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    var generating by remember { mutableStateOf(false) }
    var descricao by remember { mutableStateOf("") }
    var localRefresh by remember { mutableStateOf(0) }
    val gallery = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val error = withContext(Dispatchers.IO) {
                    Lista6.saveAvatarFromUri(
                        context, agent.id, uri
                    )
                }
                status = error ?: "Avatar trocado."
                localRefresh++
                onChanged()
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Avatar de ${agent.name}") },
        text = {
            Column(
                Modifier.heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AgentAvatarView(agent, 52, localRefresh)
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton(
                        onClick = {
                            gallery.launch(arrayOf("image/*"))
                        }
                    ) { Text("Da galeria do celular") }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    "Prontos do Espaço dos Três Muses",
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(Modifier.height(8.dp))
                Lista6.READY_AVATARS.chunked(4).forEach { row ->
                    Row(
                        horizontalArrangement =
                            Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(bottom = 10.dp)
                    ) {
                        row.forEach { ready ->
                            Column(
                                horizontalAlignment =
                                    Alignment.CenterHorizontally,
                                modifier = Modifier.width(62.dp)
                                    .clickable {
                                        Lista6.setAvatarChoice(
                                            context, agent.id,
                                            "pronto:" + ready.id
                                        )
                                        status =
                                            "Avatar: ${ready.name}."
                                        localRefresh++
                                        onChanged()
                                    }
                            ) {
                                val bmp = remember(ready.id) {
                                    decodeReadyAsset(
                                        context, ready.assetPath
                                    )
                                }
                                Box(
                                    contentAlignment =
                                        Alignment.Center,
                                    modifier = Modifier.size(52.dp)
                                        .clip(CircleShape)
                                        .background(
                                            MaterialTheme
                                                .colorScheme
                                                .surfaceVariant
                                        )
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap =
                                                bmp.asImageBitmap(),
                                            contentDescription =
                                                ready.name,
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(CircleShape),
                                            contentScale =
                                                ContentScale.Crop
                                        )
                                    }
                                }
                                Text(
                                    ready.name,
                                    style = MaterialTheme
                                        .typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Gerar um novo",
                    style = MaterialTheme.typography.titleSmall
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = descricao,
                    onValueChange = { descricao = it },
                    placeholder = {
                        Text("Ex.: robô simpático de TV")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    enabled = !generating,
                    onClick = {
                        generating = true
                        status = "Gerando..."
                        scope.launch {
                            val outcome = withContext(
                                Dispatchers.IO
                            ) {
                                Lista6.generateAvatar(
                                    context, agent, descricao
                                )
                            }
                            status = outcome.message
                            generating = false
                            localRefresh++
                            onChanged()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (generating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Gerar pelo Pollinations")
                }
                Text(
                    "Grátis, sem chave. Uma imagem por vez, " +
                        "~45s entre elas, com logozinha no canto.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme
                        .onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
                if (status.isNotBlank()) {
                    Text(
                        status,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fechar") }
        }
    )
}

// ---------- conversa igual à principal ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TeamConversation(
    agents: List<AgentType>,
    members: List<AgentType>,
    thread: String,
    title: String,
    isGroup: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember(thread) { mutableStateOf(0) }
    var input by remember(thread) { mutableStateOf("") }
    var sending by remember(thread) { mutableStateOf(false) }
    var responders by remember(thread) {
        mutableStateOf<List<String>>(emptyList())
    }
    var pickingAvatar by remember {
        mutableStateOf<AgentType?>(null)
    }
    @Suppress("UNUSED_EXPRESSION") refresh
    val working = Lista4.workingAgents(context)
    val messages = Lista4.teamMessages(context, thread)
    val scrollState = rememberScrollState()
    LaunchedEffect(messages.size, sending) {
        if (messages.isNotEmpty()) {
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }
    val headerAgent = if (isGroup) null
    else members.firstOrNull()

    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Voltar"
            )
        }
        if (headerAgent != null) {
            Box(
                Modifier.clickable {
                    pickingAvatar = headerAgent
                }
            ) {
                AgentAvatarView(headerAgent, 40, refresh)
            }
        } else {
            GroupAvatarView(members, refresh)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                when {
                    members.any { it.name in working } ->
                        "trabalhando..."
                    isGroup -> members.joinToString(", ") {
                        it.name
                    }
                    else -> headerAgent?.description ?: ""
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme
                    .onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (headerAgent != null) {
            IconButton(
                onClick = { pickingAvatar = headerAgent }
            ) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = "Trocar avatar"
                )
            }
        }
    }
    if (isGroup && members.size > 1) {
        Text(
            "Quem responde (até 3):",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 6.dp)
        ) {
            val effective = if (responders.isEmpty()) {
                members.take(3).map { it.id }
            } else responders
            members.forEach { member ->
                FilterChip(
                    selected = member.id in effective,
                    onClick = {
                        responders = if (member.id in effective) {
                            effective - member.id
                        } else if (effective.size < 3) {
                            effective + member.id
                        } else effective
                    },
                    leadingIcon = {
                        AgentAvatarView(member, 20, refresh)
                    },
                    label = { Text(member.name) }
                )
            }
        }
    }
    Column(
        Modifier.fillMaxWidth()
            .heightIn(min = 240.dp, max = 520.dp)
            .verticalScroll(scrollState)
            .padding(vertical = 8.dp)
    ) {
        if (messages.isEmpty()) {
            Text(
                "Manda a primeira mensagem.",
                color = MaterialTheme.colorScheme
                    .onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        }
        messages.forEach { msg ->
            val isUser = msg.author == "Você"
            val authorAgent = agents.firstOrNull {
                it.name == msg.author
            } ?: members.firstOrNull { it.name == msg.author }
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = if (isUser) {
                    Arrangement.End
                } else Arrangement.Start,
                verticalAlignment = Alignment.Bottom
            ) {
                if (!isUser) {
                    if (authorAgent != null) {
                        AgentAvatarView(
                            authorAgent, 34, refresh
                        )
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    MaterialTheme.colorScheme
                                        .surfaceVariant
                                )
                        ) {
                            Text(msg.author.take(1).uppercase())
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Surface(
                    modifier = Modifier.widthIn(max = 300.dp),
                    shape = if (isUser) {
                        RoundedCornerShape(
                            22.dp, 22.dp, 7.dp, 22.dp
                        )
                    } else {
                        RoundedCornerShape(
                            22.dp, 22.dp, 22.dp, 7.dp
                        )
                    },
                    color = if (isUser) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    contentColor = if (isUser) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    border = if (isUser) null else BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outline
                            .copy(alpha = 0.35f)
                    )
                ) {
                    Column(
                        Modifier.padding(
                            horizontal = 13.dp, vertical = 8.dp
                        )
                    ) {
                        if (!isUser && isGroup) {
                            Text(
                                msg.author,
                                style = MaterialTheme.typography
                                    .bodySmall.copy(
                                        fontWeight =
                                            FontWeight.SemiBold
                                    ),
                                color = MaterialTheme.colorScheme
                                    .primary
                            )
                        }
                        Text(
                            markdownToAnnotated(
                                msg.text,
                                MaterialTheme.colorScheme
                                    .surfaceVariant
                            ),
                            style = MaterialTheme.typography
                                .bodyLarge
                        )
                        Text(
                            fmtTime6(msg.createdAt),
                            style = MaterialTheme.typography
                                .bodySmall,
                            color = if (isUser) {
                                MaterialTheme.colorScheme
                                    .onPrimary.copy(alpha = 0.75f)
                            } else {
                                MaterialTheme.colorScheme
                                    .onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
        if (sending) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 6.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Respondendo...")
            }
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    ) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            placeholder = { Text("Mensagem") },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(24.dp)
        )
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = CircleShape,
            color = if (input.isNotBlank() && !sending) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            modifier = Modifier.size(48.dp).clickable(
                enabled = input.isNotBlank() && !sending
            ) {
                val text = input.trim()
                input = ""
                sending = true
                Lista4.addTeamMessage(
                    context, thread, "Você", text
                )
                refresh++
                scope.launch {
                    val targets = if (isGroup) {
                        val ids = if (responders.isEmpty()) {
                            members.take(3).map { it.id }
                        } else responders
                        members.filter { it.id in ids }
                    } else members.take(1)
                    for (target in targets) {
                        val history = Lista4
                            .teamMessages(context, thread)
                            .map { m ->
                                ChatMessage(
                                    role = if (
                                        m.author == "Você"
                                    ) "user" else "assistant",
                                    text = if (
                                        m.author == "Você"
                                    ) m.text
                                    else m.author + ": " + m.text
                                )
                            }
                        val outcome = withContext(
                            Dispatchers.IO
                        ) {
                            AgentTeam.chatWithAgent(
                                context, target.name, history
                            )
                        }
                        Lista4.addTeamMessage(
                            context, thread, target.name,
                            outcome.message.ifBlank {
                                "Não consegui responder agora."
                            }
                        )
                        refresh++
                    }
                    sending = false
                    refresh++
                }
            }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Filled.Send,
                    contentDescription = "Enviar",
                    tint = if (input.isNotBlank() && !sending) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme
                            .onSurfaceVariant
                    }
                )
            }
        }
    }
    pickingAvatar?.let { agent ->
        AvatarPickerDialog(
            agent = agent,
            onDismiss = { pickingAvatar = null },
            onChanged = { refresh++ }
        )
    }
}

// ---------- Equipe (agentes dentro dela) ----------

@Composable
fun EquipeSection(agents: List<AgentType>) {
    val context = LocalContext.current
    var thread by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableStateOf(0) }
    var showHandoffs by remember { mutableStateOf(false) }
    var pickingAvatar by remember {
        mutableStateOf<AgentType?>(null)
    }
    @Suppress("UNUSED_EXPRESSION") refresh
    val working = Lista4.workingAgents(context)

    val currentThread = thread
    if (currentThread != null) {
        val isGroup = currentThread == "grupo"
        val agent = agents.firstOrNull {
            it.id == currentThread
        }
        TeamConversation(
            agents = agents,
            members = if (isGroup) agents
            else listOfNotNull(agent),
            thread = currentThread,
            title = if (isGroup) "Grupo"
            else agent?.name ?: "Agente",
            isGroup = isGroup,
            onBack = { thread = null }
        )
        return
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
            .clickable { thread = "grupo" }
            .padding(horizontal = 6.dp, vertical = 11.dp)
    ) {
        GroupAvatarView(agents, refresh)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Grupo",
                style = MaterialTheme.typography.bodyLarge
                    .copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                "Todos juntos numa conversa",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme
                    .onSurfaceVariant
            )
        }
        if (working.isNotEmpty()) {
            Text(
                "trabalhando",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outline
            .copy(alpha = 0.35f)
    )
    agents.forEach { agent ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
                .clickable { thread = agent.id }
                .padding(horizontal = 6.dp, vertical = 9.dp)
        ) {
            Box(
                Modifier.clickable { pickingAvatar = agent }
            ) {
                AgentAvatarView(agent, 44, refresh)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    agent.name,
                    style = MaterialTheme.typography.bodyLarge
                        .copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    agent.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme
                        .onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (agent.name in working) {
                Text(
                    "trabalhando",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = { pickingAvatar = agent }
            ) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription =
                        "Trocar avatar de ${agent.name}",
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline
                .copy(alpha = 0.35f)
        )
    }
    Spacer(Modifier.height(10.dp))
    TextButton(onClick = { showHandoffs = !showHandoffs }) {
        Text(
            if (showHandoffs) "Esconder passagens"
            else "Passagens da equipe"
        )
    }
    if (showHandoffs) {
        val handoffs = Lista4.handoffs(context)
        if (handoffs.isEmpty()) {
            Text(
                "Nenhuma passagem ainda.",
                color = MaterialTheme.colorScheme
                    .onSurfaceVariant
            )
        }
        handoffs.take(20).forEach { h ->
            val hAgent = agents.firstOrNull {
                it.name == h.agentName
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 9.dp)
            ) {
                if (hAgent != null) {
                    AgentAvatarView(hAgent, 36, refresh)
                    Spacer(Modifier.width(10.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        h.agentName + " · " +
                            fmtTime6(h.createdAt),
                        style = MaterialTheme.typography
                            .bodyLarge.copy(
                                fontWeight = FontWeight.SemiBold
                            )
                    )
                    Text(
                        h.request.take(120) +
                            if (h.result.isNotBlank()) {
                                "\n→ " + h.result.take(160)
                            } else "",
                        style = MaterialTheme.typography
                            .bodyMedium,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant
                    )
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline
                    .copy(alpha = 0.35f)
            )
        }
    }
    pickingAvatar?.let { agent ->
        AvatarPickerDialog(
            agent = agent,
            onDismiss = { pickingAvatar = null },
            onChanged = { refresh++ }
        )
    }
}

// ---------- Grupos criados por ele ----------

@Composable
fun GruposSection(agents: List<AgentType>) {
    val context = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    var openThread by remember { mutableStateOf<String?>(null) }
    var editing by remember {
        mutableStateOf<Lista6.AgentGroup?>(null)
    }
    var creating by remember { mutableStateOf(false) }
    @Suppress("UNUSED_EXPRESSION") refresh
    val groups = Lista6.groups(context)
    val working = Lista4.workingAgents(context)

    val currentThread = openThread
    if (currentThread != null) {
        val group = groups.firstOrNull {
            it.thread == currentThread
        }
        val members = if (currentThread == "grupo") {
            agents
        } else {
            group?.agentIds.orEmpty().mapNotNull { id ->
                agents.firstOrNull { it.id == id }
            }
        }
        TeamConversation(
            agents = agents,
            members = members,
            thread = currentThread,
            title = if (currentThread == "grupo") "Grupo"
            else group?.name ?: "Grupo",
            isGroup = true,
            onBack = { openThread = null }
        )
        return
    }

    Button(
        onClick = { creating = true },
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) {
        Icon(
            Icons.Filled.Add, contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text("Novo grupo")
    }
    Spacer(Modifier.height(8.dp))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
            .clickable { openThread = "grupo" }
            .padding(horizontal = 6.dp, vertical = 11.dp)
    ) {
        GroupAvatarView(agents, refresh)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Grupo",
                style = MaterialTheme.typography.bodyLarge
                    .copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                "Todos juntos numa conversa",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme
                    .onSurfaceVariant
            )
        }
    }
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outline
            .copy(alpha = 0.35f)
    )
    if (groups.isEmpty()) {
        Text(
            "Nenhum grupo seu ainda. Cria um e coloca os " +
                "agentes que você quiser.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 12.dp)
        )
    }
    groups.forEach { group ->
        val members = group.agentIds.mapNotNull { id ->
            agents.firstOrNull { it.id == id }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
                .clickable { openThread = group.thread }
                .padding(horizontal = 6.dp, vertical = 9.dp)
        ) {
            GroupAvatarView(members, refresh)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    group.name,
                    style = MaterialTheme.typography.bodyLarge
                        .copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    if (members.isEmpty()) {
                        "Sem agentes (apagados?)"
                    } else {
                        members.joinToString(", ") { it.name }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme
                        .onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (members.any { it.name in working }) {
                Text(
                    "trabalhando",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = { editing = group }) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription =
                        "Editar grupo ${group.name}",
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline
                .copy(alpha = 0.35f)
        )
    }

    if (creating || editing != null) {
        val base = editing
        var name by remember(base?.id, creating) {
            mutableStateOf(base?.name ?: "")
        }
        var picked by remember(base?.id, creating) {
            mutableStateOf(
                base?.agentIds?.toSet() ?: emptySet()
            )
        }
        var error by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = {
                creating = false
                editing = null
            },
            title = {
                Text(
                    if (base == null) "Novo grupo"
                    else "Grupo"
                )
            },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nome do grupo") },
                        placeholder = {
                            Text(
                                "Ex.: Arrumar o aplicativo Chat"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Agentes no grupo",
                        style = MaterialTheme.typography
                            .titleSmall
                    )
                    Column(
                        Modifier.heightIn(max = 340.dp)
                            .verticalScroll(
                                rememberScrollState()
                            )
                    ) {
                        agents.forEach { agent ->
                            Row(
                                verticalAlignment =
                                    Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                                    .clickable {
                                        picked = if (
                                            agent.id in picked
                                        ) {
                                            picked - agent.id
                                        } else {
                                            picked + agent.id
                                        }
                                    }
                                    .padding(vertical = 5.dp)
                            ) {
                                Checkbox(
                                    checked = agent.id in picked,
                                    onCheckedChange = { checked ->
                                        picked = if (checked) {
                                            picked + agent.id
                                        } else {
                                            picked - agent.id
                                        }
                                    }
                                )
                                AgentAvatarView(agent, 34, refresh)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        agent.name,
                                        style = MaterialTheme
                                            .typography.bodyLarge
                                    )
                                    Text(
                                        agent.description,
                                        style = MaterialTheme
                                            .typography.bodySmall,
                                        color = MaterialTheme
                                            .colorScheme
                                            .onSurfaceVariant,
                                        maxLines = 1,
                                        overflow =
                                            TextOverflow.Ellipsis
                                    )
                                }
                                if (agent.id in picked) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme
                                            .colorScheme.primary,
                                        modifier =
                                            Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (error.isNotBlank()) {
                        Text(
                            error,
                            color = MaterialTheme.colorScheme
                                .error,
                            style = MaterialTheme.typography
                                .bodyMedium,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    if (base != null) {
                        TextButton(onClick = {
                            Lista6.deleteGroup(
                                context, base.id
                            )
                            creating = false
                            editing = null
                            refresh++
                        }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Apagar grupo")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank() &&
                        picked.isNotEmpty(),
                    onClick = {
                        val result = Lista6.saveGroup(
                            context, base?.id ?: "",
                            name, picked.toList()
                        )
                        if (result.error != null) {
                            error = result.error
                        } else {
                            creating = false
                            editing = null
                            refresh++
                        }
                    }
                ) { Text("Salvar") }
            },
            dismissButton = {
                TextButton(onClick = {
                    creating = false
                    editing = null
                }) { Text("Cancelar") }
            }
        )
    }
}
