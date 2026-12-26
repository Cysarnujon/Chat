package com.cysarnujon.chat.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cysarnujon.chat.control.AgentTeam
import com.cysarnujon.chat.control.Lista4
import com.cysarnujon.chat.data.AgentType
import com.cysarnujon.chat.data.ChatMessage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Telas da Lista 4 (v3.20): Equipe, Tópicos, Projetos,
// Documentos, Iniciativa e Permissões. Compactas, no
// padrão da barra lateral; dados no Lista4 (aparelho).

private fun fmtTime(millis: Long): String =
    SimpleDateFormat("dd/MM HH:mm", Locale("pt", "BR"))
        .format(Date(millis))

@Composable
private fun SectionRow(
    title: String,
    subtitle: String = "",
    trailing: String = "",
    onClick: (() -> Unit)? = null
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
                .then(
                    if (onClick != null) {
                        Modifier.clickable { onClick() }
                    } else Modifier
                )
                .padding(horizontal = 6.dp, vertical = 11.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge
                        .copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailing.isNotBlank()) {
                Text(
                    trailing,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline
                .copy(alpha = 0.35f)
        )
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 8.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

// ---------- Equipe (item 4) ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EquipeSection(agents: List<AgentType>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var thread by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableStateOf(0) }
    var input by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var groupPick by remember {
        mutableStateOf<List<String>>(emptyList())
    }
    var showHandoffs by remember { mutableStateOf(false) }
    @Suppress("UNUSED_EXPRESSION") refresh
    val working = Lista4.workingAgents(context)

    val currentThread = thread
    if (currentThread == null) {
        SectionRow(
            title = "Grupo",
            subtitle = "Todos juntos numa conversa",
            trailing = if (working.isNotEmpty()) {
                "trabalhando"
            } else ""
        ) { thread = "grupo" }
        agents.forEach { agent ->
            SectionRow(
                title = agent.name,
                subtitle = agent.description,
                trailing = if (agent.name in working) {
                    "trabalhando"
                } else ""
            ) { thread = agent.id }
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
                SectionRow(
                    title = h.agentName + " · " +
                        fmtTime(h.createdAt),
                    subtitle = h.request.take(120) +
                        if (h.result.isNotBlank()) {
                            "\n→ " + h.result.take(160)
                        } else ""
                )
            }
        }
        return
    }

    val isGroup = currentThread == "grupo"
    val agent = agents.firstOrNull { it.id == currentThread }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { thread = null }) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Voltar"
            )
        }
        Icon(
            Icons.Filled.Groups, contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            if (isGroup) "Grupo" else agent?.name ?: "Agente",
            style = MaterialTheme.typography.titleMedium
        )
    }
    if (isGroup) {
        Text(
            "Quem responde (até 3):",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
                .padding(vertical = 6.dp)
        ) {
            agents.take(6).forEach { a ->
                val selected = a.id in groupPick ||
                    (groupPick.isEmpty() &&
                        agents.take(3).any { it.id == a.id })
                FilterChip(
                    selected = selected,
                    onClick = {
                        val base = if (groupPick.isEmpty()) {
                            agents.take(3).map { it.id }
                        } else groupPick
                        groupPick = if (a.id in base) {
                            base - a.id
                        } else if (base.size < 3) {
                            base + a.id
                        } else base
                    },
                    label = { Text(a.name) }
                )
            }
        }
    }
    val messages = Lista4.teamMessages(context, currentThread)
    Column(
        Modifier.heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState())
    ) {
        if (messages.isEmpty()) {
            Text(
                "Manda a primeira mensagem.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        }
        messages.forEach { msg ->
            Column(
                Modifier.fillMaxWidth()
                    .padding(vertical = 5.dp, horizontal = 6.dp)
            ) {
                Text(
                    msg.author + " · " + fmtTime(msg.createdAt),
                    style = MaterialTheme.typography.bodyMedium
                        .copy(fontWeight = FontWeight.SemiBold),
                    color = if (msg.author == "Você") {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                Text(
                    msg.text,
                    style = MaterialTheme.typography.bodyLarge
                )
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
            .padding(top = 8.dp)
    ) {
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            placeholder = { Text("Mensagem") },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        IconButton(
            enabled = input.isNotBlank() && !sending,
            onClick = {
                val text = input.trim()
                input = ""
                sending = true
                Lista4.addTeamMessage(
                    context, currentThread, "Você", text
                )
                refresh++
                scope.launch {
                    val targets = if (isGroup) {
                        val ids = if (groupPick.isEmpty()) {
                            agents.take(3).map { it.id }
                        } else groupPick
                        agents.filter { it.id in ids }
                    } else listOfNotNull(agent)
                    for (target in targets) {
                        val history = Lista4
                            .teamMessages(context, currentThread)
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
                            context, currentThread,
                            target.name,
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
            Icon(Icons.Filled.Send, contentDescription = "Enviar")
        }
    }
}

// ---------- Tópicos (item 17) ----------

@Composable
fun TopicosSection() {
    val context = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    var expanded by remember {
        mutableStateOf<Set<String>>(emptySet())
    }
    @Suppress("UNUSED_EXPRESSION") refresh
    val topics = Lista4.topics(context)
        .sortedBy { it.path.lowercase() }
    if (topics.isEmpty()) {
        Text(
            "Nada organizado ainda. Conforme você conversa, " +
                "o agente organizador guarda aqui por assunto.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 12.dp)
        )
        return
    }
    val roots = topics.groupBy {
        it.path.substringBefore("/")
    }
    roots.forEach { (root, nodes) ->
        val open = root in expanded
        SectionRow(
            title = root,
            subtitle = nodes.size.toString() +
                if (nodes.size == 1) " tópico" else " tópicos",
            trailing = if (open) "−" else "+"
        ) {
            expanded = if (open) expanded - root
            else expanded + root
        }
        if (open) {
            nodes.forEach { node ->
                Column(
                    Modifier.fillMaxWidth()
                        .padding(start = 18.dp, top = 6.dp,
                            bottom = 6.dp)
                ) {
                    Row(
                        verticalAlignment =
                            Alignment.CenterVertically
                    ) {
                        Text(
                            node.path.substringAfter("/", node.path),
                            style = MaterialTheme.typography
                                .bodyLarge.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                Lista4.deleteTopic(
                                    context, node.path
                                )
                                refresh++
                            },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Apagar tópico",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (node.summary.isNotBlank()) {
                        Text(
                            node.summary,
                            style = MaterialTheme.typography
                                .bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                    }
                    node.messageRefs.takeLast(8).forEach { ref ->
                        Text(
                            "• " + ref,
                            style = MaterialTheme.typography
                                .bodyMedium
                        )
                    }
                }
            }
        }
    }
}

// ---------- Projetos (item 8) ----------

@Composable
fun ProjetosSection() {
    val context = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    var editing by remember {
        mutableStateOf<Lista4.Project?>(null)
    }
    var creating by remember { mutableStateOf(false) }
    @Suppress("UNUSED_EXPRESSION") refresh
    val projects = Lista4.projects(context)
    val activeId = Lista4.activeProjectId(context)

    Button(
        onClick = { creating = true },
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) {
        Icon(
            Icons.Filled.Add, contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text("Novo projeto")
    }
    Spacer(Modifier.height(8.dp))
    if (projects.isEmpty()) {
        Text(
            "Nenhum projeto ainda.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    projects.forEach { project ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionRow(
                    title = project.name,
                    subtitle = project.instructions.take(100),
                    trailing = if (project.id == activeId) {
                        "ativo"
                    } else ""
                ) { editing = project }
            }
            if (project.id == activeId) {
                IconButton(onClick = {
                    Lista4.setActiveProjectId(context, "")
                    refresh++
                }) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = "Desativar"
                    )
                }
            } else {
                TextButton(onClick = {
                    Lista4.setActiveProjectId(
                        context, project.id
                    )
                    refresh++
                }) { Text("Ativar") }
            }
        }
    }
    if (creating || editing != null) {
        val base = editing
        var name by remember(base?.id, creating) {
            mutableStateOf(base?.name ?: "")
        }
        var instructions by remember(base?.id, creating) {
            mutableStateOf(base?.instructions ?: "")
        }
        var memory by remember(base?.id, creating) {
            mutableStateOf(base?.memory ?: "")
        }
        AlertDialog(
            onDismissRequest = {
                creating = false
                editing = null
            },
            title = {
                Text(
                    if (base == null) "Novo projeto"
                    else "Projeto"
                )
            },
            text = {
                Column(
                    Modifier.verticalScroll(
                        rememberScrollState()
                    )
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nome") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = instructions,
                        onValueChange = { instructions = it },
                        label = { Text("Instruções do projeto") },
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = 90.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = memory,
                        onValueChange = { memory = it },
                        label = { Text("Memória do projeto") },
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = 90.dp)
                    )
                    if (base != null) {
                        TextButton(onClick = {
                            Lista4.deleteProject(
                                context, base.id
                            )
                            creating = false
                            editing = null
                            refresh++
                        }) { Text("Apagar projeto") }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        Lista4.saveProject(
                            context, name.trim(),
                            instructions.trim(), memory.trim(),
                            base?.id ?: ""
                        )
                        creating = false
                        editing = null
                        refresh++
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

// ---------- Documentos (item 12) ----------

@Composable
fun DocumentosSection() {
    val context = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    var openId by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    @Suppress("UNUSED_EXPRESSION") refresh
    val docs = Lista4.docs(context)
    val open = docs.firstOrNull { it.id == openId }

    if (open == null && !creating) {
        Button(
            onClick = { creating = true },
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Icon(
                Icons.Filled.Add, contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Novo documento")
        }
        Spacer(Modifier.height(8.dp))
        if (docs.isEmpty()) {
            Text(
                "Nenhum documento ainda.",
                color = MaterialTheme.colorScheme
                    .onSurfaceVariant
            )
        }
        docs.forEach { doc ->
            SectionRow(
                title = doc.title,
                subtitle = doc.currentContent.take(100),
                trailing = doc.versions.size.toString() +
                    if (doc.versions.size == 1) {
                        " versão"
                    } else " versões"
            ) { openId = doc.id }
        }
        return
    }

    var title by remember(open?.id, creating) {
        mutableStateOf(open?.title ?: "")
    }
    var content by remember(open?.id, creating) {
        mutableStateOf(open?.currentContent ?: "")
    }
    var showVersions by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = {
            openId = null
            creating = false
        }) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Voltar"
            )
        }
        Text(
            if (creating) "Novo documento" else "Documento",
            style = MaterialTheme.typography.titleMedium
        )
    }
    OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text("Título") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(
        value = content,
        onValueChange = { content = it },
        label = { Text("Conteúdo") },
        modifier = Modifier.fillMaxWidth()
            .heightIn(min = 220.dp)
    )
    Spacer(Modifier.height(10.dp))
    Row {
        Button(
            enabled = title.isNotBlank(),
            onClick = {
                val saved = Lista4.saveDoc(
                    context, title.trim(), content,
                    open?.id ?: ""
                )
                openId = saved?.id
                creating = false
                refresh++
            }
        ) { Text("Salvar") }
        Spacer(Modifier.width(8.dp))
        if (open != null) {
            OutlinedButton(
                onClick = { showVersions = !showVersions }
            ) {
                Text(
                    "Versões (" + open.versions.size + ")"
                )
            }
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = {
                Lista4.deleteDoc(context, open.id)
                openId = null
                refresh++
            }) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Apagar documento"
                )
            }
        }
    }
    if (showVersions && open != null) {
        open.versions.asReversed()
            .forEachIndexed { index, version ->
                val number = open.versions.size - index
                SectionRow(
                    title = "Versão " + number,
                    subtitle = version.take(160)
                ) {
                    content = version
                    showVersions = false
                }
            }
    }
}

// ---------- Iniciativa (itens 1, 2, 3, 6) ----------

@Composable
fun IniciativaSection(onDailySummaryNow: () -> Unit) {
    val context = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    @Suppress("UNUSED_EXPRESSION") refresh

    SwitchRow(
        "Ela tomar iniciativa",
        Lista4.initiativeEnabled(context)
    ) {
        Lista4.setInitiativeEnabled(context, it)
        refresh++
    }
    SwitchRow(
        "Resumo do dia",
        Lista4.dailySummaryEnabled(context)
    ) {
        Lista4.setDailySummaryEnabled(context, it)
        refresh++
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Text(
            "Hora do resumo",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = {
            Lista4.setDailySummaryHour(
                context,
                (Lista4.dailySummaryHour(context) + 23) % 24
            )
            refresh++
        }) { Text("−") }
        Text(
            Lista4.dailySummaryHour(context)
                .toString().padStart(2, '0') + ":00",
            style = MaterialTheme.typography.bodyLarge
                .copy(fontWeight = FontWeight.SemiBold)
        )
        TextButton(onClick = {
            Lista4.setDailySummaryHour(
                context,
                (Lista4.dailySummaryHour(context) + 1) % 24
            )
            refresh++
        }) { Text("+") }
    }
    SwitchRow(
        "Modelo certo pra cada tarefa",
        Lista4.modelRouting(context)
    ) {
        Lista4.setModelRouting(context, it)
        refresh++
    }
    SwitchRow(
        "Pensar mais",
        Lista4.thinkMore(context)
    ) {
        Lista4.setThinkMore(context, it)
        refresh++
    }
    Spacer(Modifier.height(8.dp))
    OutlinedButton(
        onClick = onDailySummaryNow,
        modifier = Modifier.fillMaxWidth()
    ) { Text("Resumo de agora") }
    Spacer(Modifier.height(14.dp))
    Text(
        "Em segundo plano",
        style = MaterialTheme.typography.titleMedium
    )
    val tasks = Lista4.bgTasks(context)
    if (tasks.isEmpty()) {
        Text(
            "Nada em segundo plano agora.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp)
        )
    }
    tasks.forEach { task ->
        var open by remember(task.id) {
            mutableStateOf(false)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SectionRow(
                    title = task.title,
                    subtitle = if (open) {
                        task.detail + if (
                            task.result.isNotBlank()
                        ) "\n" + task.result else ""
                    } else task.detail.take(100),
                    trailing = task.status
                ) { open = !open }
            }
            IconButton(onClick = {
                Lista4.deleteBgTask(context, task.id)
                refresh++
            }) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Apagar tarefa",
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
    val plan = Lista4.plan(context)
    if (plan.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        Text(
            "Plano atual",
            style = MaterialTheme.typography.titleMedium
        )
        plan.forEachIndexed { index, step ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .clickable {
                        Lista4.togglePlanStep(context, index)
                        refresh++
                    }
                    .padding(vertical = 7.dp, horizontal = 6.dp)
            ) {
                Text(
                    (index + 1).toString() + ".",
                    modifier = Modifier.width(30.dp)
                )
                Text(
                    step.text,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                if (step.done) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = "Feito",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

// ---------- Permissões (item 11) ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissoesSection(toolNames: List<String>) {
    val context = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    @Suppress("UNUSED_EXPRESSION") refresh
    toolNames.forEach { tool ->
        val current = Lista4.toolPermission(context, tool)
        Column(
            Modifier.fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            Text(
                tool.replace('_', ' '),
                style = MaterialTheme.typography.bodyLarge
                    .copy(fontWeight = FontWeight.SemiBold)
            )
            Row(
                horizontalArrangement =
                    Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 5.dp)
            ) {
                listOf(
                    "livre" to "Livre",
                    "perguntar" to "Perguntar",
                    "bloqueado" to "Bloqueado"
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = current == value,
                        onClick = {
                            Lista4.setToolPermission(
                                context, tool, value
                            )
                            refresh++
                        },
                        label = { Text(label) }
                    )
                }
            }
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline
                .copy(alpha = 0.35f)
        )
    }
}
