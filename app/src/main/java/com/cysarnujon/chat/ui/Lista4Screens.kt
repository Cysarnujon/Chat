package com.cysarnujon.chat.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cysarnujon.chat.control.Lista4
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Telas da Lista 4 (v3.20): Equipe, Tópicos, Iniciativa e
// Permissões. Compactas, no padrão da barra lateral; dados
// no Lista4 (aparelho). Projetos e Documentos foram
// apagados na v3.23.22, a pedido do usuário.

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

// ---------- Tópicos (item 17) ----------

@Composable
fun TopicosSection() {
    val context = LocalContext.current
    var refresh by remember { mutableStateOf(0) }
    var expanded by remember {
        mutableStateOf<Set<String>>(emptySet())
    }
    @Suppress("UNUSED_EXPRESSION") refresh
    // Avisos do organizador (v3.23.32, pedido dele): erro,
    // quantas faltam, quando tenta de novo e término ficam
    // aqui na aba Tópicos, mais novo primeiro, com data e
    // hora, e não entram mais na conversa.
    val notices = Lista4.topicNotices(context)
    if (notices.isNotEmpty()) {
        Text(
            "Avisos do organizador",
            style = MaterialTheme.typography.bodyLarge
                .copy(fontWeight = FontWeight.SemiBold),
            modifier = Modifier.padding(vertical = 8.dp)
        )
        notices.forEach { notice ->
            Column(
                Modifier.fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Text(
                    fmtTime(notice.createdAt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    notice.text,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline
                    .copy(alpha = 0.35f)
            )
        }
        Spacer(Modifier.height(12.dp))
    }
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
