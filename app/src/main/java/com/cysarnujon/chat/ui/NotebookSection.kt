package com.cysarnujon.chat.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cysarnujon.chat.control.Notebook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Separação em módulos, etapa 6 (v3.23.11): a seção do
// Notebook, dentro de Dispositivos, saiu do arquivo
// principal para cá. Só movimento de código.

@Composable
fun NotebookSection() {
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
