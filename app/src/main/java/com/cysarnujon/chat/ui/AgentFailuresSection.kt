package com.cysarnujon.chat.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import com.cysarnujon.chat.control.AgentFailures
import com.cysarnujon.chat.control.FailureCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Falhas e correções automáticas (v3.23.48): opções do registro de
 * falhas, as correções esperando o ok dele (PRs com o rótulo
 * correcao-automatica), as lições aprendidas e as últimas falhas.
 */
@Composable
fun AgentFailuresSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(AgentFailures.isEnabled(context)) }
    var issues by remember { mutableStateOf(AgentFailures.opensIssues(context)) }
    var includeRequest by remember { mutableStateOf(AgentFailures.includesRequest(context)) }
    var fixes by remember { mutableStateOf<List<AgentFailures.PendingFix>?>(null) }
    var fixesMessage by remember { mutableStateOf("") }
    var loadingFixes by remember { mutableStateOf(false) }
    var confirmFix by remember { mutableStateOf<AgentFailures.PendingFix?>(null) }
    var lessons by remember { mutableStateOf(AgentFailures.lessons(context)) }
    var recent by remember { mutableStateOf(AgentFailures.recent(context)) }
    val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale("pt", "BR")) }

    fun loadFixes() {
        loadingFixes = true
        scope.launch {
            val (list, error) = withContext(Dispatchers.IO) {
                try {
                    AgentFailures.pendingFixes(context)
                } catch (e: Exception) {
                    emptyList<AgentFailures.PendingFix>() to
                        "Não consegui buscar as correções. Confira a internet."
                }
            }
            fixes = list
            fixesMessage = error ?: if (list.isEmpty()) {
                "Nenhuma correção esperando o seu ok agora."
            } else ""
            loadingFixes = false
        }
    }

    fun act(message: suspend () -> String) {
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                try { message() } catch (e: Exception) { "Não consegui falar com o GitHub agora." }
            }
            Toast.makeText(context, text, Toast.LENGTH_LONG).show()
            loadFixes()
        }
    }

    @Composable
    fun Toggle(title: String, subtitle: String, value: Boolean, onChange: (Boolean) -> Unit) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(checked = value, onCheckedChange = onChange)
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Text("Falhas e correções automáticas", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            "Quando uma tarefa não dá certo, o app registra o que aconteceu, " +
                "abre uma issue no GitHub e uma automação prepara a correção, " +
                "compila e testa. A correção só vira versão nova depois que " +
                "você aprova aqui embaixo.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        Toggle(
            "Registrar falhas",
            "Guarda as falhas no aparelho e anota lições para o agente.",
            enabled
        ) {
            enabled = it
            AgentFailures.setOption(context, AgentFailures.KEY_ENABLED, it)
        }
        Toggle(
            "Abrir issue no GitHub",
            "Usa o token salvo em GitHub. A mesma falha não abre outra issue.",
            issues
        ) {
            issues = it
            AgentFailures.setOption(context, AgentFailures.KEY_ISSUES, it)
        }
        Toggle(
            "Incluir o meu pedido na issue",
            "O repositório Chat é público: a issue fica visível para qualquer " +
                "pessoa. Chaves, token, e-mail e telefone saem antes de enviar.",
            includeRequest
        ) {
            includeRequest = it
            AgentFailures.setOption(context, AgentFailures.KEY_INCLUDE_REQUEST, it)
        }

        Spacer(Modifier.height(18.dp))
        Text("Correções esperando o seu ok", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Button(onClick = { loadFixes() }, enabled = !loadingFixes) {
            Text(if (loadingFixes) "Buscando..." else "Ver correções")
        }
        if (fixesMessage.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(fixesMessage, style = MaterialTheme.typography.bodyMedium)
        }
        for (fix in fixes.orEmpty()) {
            Spacer(Modifier.height(8.dp))
            Card(
                shape = RoundedCornerShape(13.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        if (fix.isBranchOnly) fix.title else "#${fix.number} ${fix.title}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { confirmFix = fix }) { Text("Aprovar") }
                        OutlinedButton(onClick = {
                            act { AgentFailures.rejectFix(context, fix) }
                        }) { Text("Recusar") }
                        TextButton(onClick = {
                            try {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(fix.url))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } catch (_: Exception) {
                            }
                        }) { Text("Ver") }
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text("Lições aprendidas", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        if (lessons.isEmpty()) {
            Text(
                "Nenhuma ainda. Elas aparecem quando uma tarefa falha.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            for (l in lessons) {
                Text(
                    "• ${l.text} (${l.count}x)",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 3.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = {
                AgentFailures.clearLessons(context)
                lessons = emptyList()
            }) { Text("Apagar lições") }
        }

        Spacer(Modifier.height(18.dp))
        Text("Falhas recentes", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        if (recent.isEmpty()) {
            Text(
                "Nenhuma falha registrada.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            for (r in recent.take(10)) {
                val label = FailureCore.KIND_LABELS[r.kind] ?: r.kind
                val issue = if (r.issueNumber > 0) " · issue #${r.issueNumber}" else ""
                Column(Modifier.padding(vertical = 4.dp)) {
                    Text(
                        dateFmt.format(Date(r.time)) + " · " + label + issue,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        r.model + if (r.issueNote.isNotBlank() && r.issueNumber == 0) {
                            " · " + r.issueNote
                        } else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = {
                AgentFailures.clearLog(context)
                recent = emptyList()
            }) { Text("Limpar registro") }
        }
    }

    confirmFix?.let { fix ->
        AlertDialog(
            onDismissRequest = { confirmFix = null },
            title = { Text("Aprovar esta correção?") },
            text = {
                Text(
                    "Ela entra na main e o GitHub publica uma versão nova do app, " +
                        "que aparece em Configurações > Atualização. " +
                        "Já foi compilada pela automação antes de chegar aqui."
                )
            },
            confirmButton = {
                Button(onClick = {
                    confirmFix = null
                    act { AgentFailures.approveFix(context, fix) }
                }) { Text("Aprovar e publicar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmFix = null }) { Text("Agora não") }
            }
        )
    }
}
