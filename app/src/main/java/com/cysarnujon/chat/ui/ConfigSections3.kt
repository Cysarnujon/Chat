package com.cysarnujon.chat.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cysarnujon.chat.control.ChatNotificationListener
import com.cysarnujon.chat.control.CommandToggles
import com.cysarnujon.chat.control.PhoneControlService
import com.cysarnujon.chat.data.Provider
import com.cysarnujon.chat.data.Store
import com.cysarnujon.chat.voice.CallBubbleService
import com.cysarnujon.chat.voice.WakeWordService

// Etapa 5 da separação em módulos (v3.23.10): o que sobrou das
// Configurações, o cartão de provedor e a seção de controle do
// celular, saiu do MainActivity.kt sem mudar comportamento nem visual.

/**
 * Controlar o celular por voz (v2.5): mostra ligado/desligado e abre a
 * tela de acessibilidade do Android, com o passo a passo simples.
 */
@Composable
fun PhoneControlSettingsSection() {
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
fun ProviderCard(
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


/**
 * Lista 5 (v3.23.23): token do GitHub para ela trabalhar no
 * próprio aplicativo. Mesmo cofre criptografado das chaves de
 * provedor (Store, chave "github"); o valor nunca é exibido
 * depois de salvo, nunca entra em conversa nem no backup.
 */
@Composable
fun GithubSection(
    store: Store,
    keyVersion: Int,
    onKeyChanged: () -> Unit
) {
    val context = LocalContext.current
    @Suppress("UNUSED_EXPRESSION") keyVersion
    val saved = !store.getKey("github").isNullOrBlank()
    var tokenInput by remember(saved) { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }
    var repoInput by remember {
        mutableStateOf(
            store.getExtra("github_repo")
                ?.takeIf { it.isNotBlank() }
                ?: "Cysarnujon/Chat"
        )
    }

    Column(Modifier.fillMaxWidth()) {
        Text(
            "Ela corrigindo o próprio aplicativo",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Cole aqui, 1 vez, o token do GitHub com " +
                "permissão só no repositório Chat " +
                "(ler e escrever conteúdo e ler as " +
                "Actions). Ele fica guardado " +
                "criptografado só neste aparelho, no " +
                "mesmo cofre das chaves de provedor. " +
                "Nunca aparece na conversa e não entra " +
                "no backup.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Com o token salvo, ela lê o código, " +
                "propõe a correção mostrando o que " +
                "muda e só envia depois do seu Sim. " +
                "A compilação roda no GitHub Actions, " +
                "que assina e publica a versão para " +
                "você testar; ela avisa sucesso com a " +
                "versão ou a falha com o erro. Ela " +
                "nunca mexe em .github/workflows nem " +
                "apaga função.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(
                        if (saved) Color(0xFF4ADE80)
                        else MaterialTheme.colorScheme
                            .onSurfaceVariant
                    )
            )
            Spacer(Modifier.width(6.dp))
            Text(
                if (saved) "Token salvo" else "Sem token",
                style = MaterialTheme.typography.bodyMedium
                    .copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                color = if (saved) Color(0xFF4ADE80)
                else MaterialTheme.colorScheme
                    .onSurfaceVariant
            )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = tokenInput,
            onValueChange = { tokenInput = it },
            placeholder = {
                Text(
                    if (saved) {
                        "Cole um token novo para trocar"
                    } else {
                        "Cole o token do GitHub"
                    }
                )
            },
            singleLine = true,
            visualTransformation = if (showToken) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                IconButton(
                    onClick = { showToken = !showToken }
                ) {
                    Icon(
                        if (showToken) {
                            Icons.Filled.VisibilityOff
                        } else {
                            Icons.Filled.Visibility
                        },
                        contentDescription = if (showToken) {
                            "Esconder token"
                        } else {
                            "Mostrar token"
                        }
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(13.dp)
        )
        Spacer(Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    if (tokenInput.isBlank()) {
                        Toast.makeText(
                            context,
                            "Cole o token antes de salvar.",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        store.setKey("github", tokenInput)
                        tokenInput = ""
                        showToken = false
                        onKeyChanged()
                        Toast.makeText(
                            context,
                            "Token do GitHub salvo " +
                                "neste aparelho.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                colors = ButtonDefaults.buttonColors()
            ) { Text("Salvar") }
            if (saved) {
                OutlinedButton(onClick = {
                    store.removeKey("github")
                    tokenInput = ""
                    showToken = false
                    onKeyChanged()
                    Toast.makeText(
                        context,
                        "Token do GitHub removido.",
                        Toast.LENGTH_SHORT
                    ).show()
                }) { Text("Remover") }
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Repositório",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Onde ela lê e propõe correções, no " +
                "formato dono/repositorio. Padrão: " +
                "Cysarnujon/Chat. A branch continua " +
                "main. O token precisa alcançar o " +
                "repositório escolhido.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = repoInput,
            onValueChange = { repoInput = it },
            placeholder = { Text("Cysarnujon/Chat") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(13.dp)
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                val value = repoInput.trim()
                    .trim('/')
                    .removeSuffix(".git")
                if (value.isBlank() ||
                    value.contains(" ") ||
                    value.split("/")
                        .any { it.isBlank() }
                ) {
                    Toast.makeText(
                        context,
                        "Escreva dono/repositorio, " +
                            "ex.: Cysarnujon/Chat.",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    store.setExtra("github_repo", value)
                    repoInput = value
                    Toast.makeText(
                        context,
                        "Repositório salvo: $value",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            colors = ButtonDefaults.buttonColors()
        ) { Text("Salvar repositório") }

    }
}
