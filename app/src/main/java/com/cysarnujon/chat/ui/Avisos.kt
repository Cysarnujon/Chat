package com.cysarnujon.chat.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cysarnujon.chat.data.GEMINI_DECISION_MODELS
import com.cysarnujon.chat.data.GEMINI_EMBEDDING_MODELS
import com.cysarnujon.chat.data.GEMINI_LIVE_MODELS
import com.cysarnujon.chat.data.GEMINI_TRANSCRIBE_MODELS
import com.cysarnujon.chat.data.GEMINI_TTS_MODELS
import com.cysarnujon.chat.data.Conversation
import com.cysarnujon.chat.data.Store
import com.cysarnujon.chat.net.GeminiApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Etapa 1 da separação em módulos (v3.23.3): a tela de Avisos saiu do
// MainActivity.kt para este arquivo, sem mudar comportamento.

// ---- Avisos (v1.9): explicações num lugar só ----

/**
 * Página "Avisos": reúne as explicações que antes ficavam espalhadas
 * pelas telas (pedido do usuário), incluindo "Modelos gratuitos do
 * Gemini", que saiu da lista de Configurações e veio para cá.
 */
@Composable
fun AvisosSection(
    store: Store,
    keyVersion: Int,
    initialTab: String = "avisos",
    conversations: List<Conversation> = emptyList(),
    onOpenConversation: (String) -> Unit = {}
) {
    @Composable
    fun Aviso(titulo: String, texto: String) {
        Text(
            titulo,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            texto,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        Spacer(Modifier.height(16.dp))
    }


    // Aba de versões (lista 8, v3.23.6): cada versão e o que foi feito
    // nela, montada dos avisos desta página e do histórico do repositório.
    var abaAvisos by remember(initialTab) { mutableStateOf(initialTab) }
    // v3.23.21: Não consegui, Projetos futuros e Comandos entraram
    // aqui dentro de Avisos (pedido do usuário), saindo da tela
    // principal de Configurações. Avisos e Versões ficam iguais.
    // v3.23.22: Busca no histórico entrou aqui também, do mesmo
    // jeito, a pedido do usuário.
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = abaAvisos == "avisos",
            onClick = { abaAvisos = "avisos" },
            label = { Text("Avisos") }
        )
        FilterChip(
            selected = abaAvisos == "versoes",
            onClick = { abaAvisos = "versoes" },
            label = { Text("Versões") }
        )
        FilterChip(
            selected = abaAvisos == "nao_consegui",
            onClick = { abaAvisos = "nao_consegui" },
            label = { Text("Não consegui") }
        )
        FilterChip(
            selected = abaAvisos == "projetos",
            onClick = { abaAvisos = "projetos" },
            label = { Text("Projetos futuros") }
        )
        FilterChip(
            selected = abaAvisos == "comandos",
            onClick = { abaAvisos = "comandos" },
            label = { Text("Comandos") }
        )
        FilterChip(
            selected = abaAvisos == "busca",
            onClick = { abaAvisos = "busca" },
            label = { Text("Busca no histórico") }
        )
    }
    Spacer(Modifier.height(16.dp))
    when (abaAvisos) {
        "nao_consegui" -> { FailureLogSection(); return }
        "projetos" -> { FutureIdeasSection(); return }
        "comandos" -> { CommandsSection(); return }
        "busca" -> {
            SemanticSearchSection(
                store = store,
                conversations = conversations,
                onOpenConversation = onOpenConversation
            )
            return
        }
    }
    if (abaAvisos == "versoes") {
        val versoes = listOf(
        "v3.23.38" to "Autonomia de verdade: 1. O agente não para mais no passo 40; continua até terminar ou até precisar de você, e só para se a mesma ação se repetir 3 vezes com o mesmo resultado, com aviso claro. 2. Sobrecarga (503), cota (429), outros erros 5xx e queda de internet tentam de novo sozinhos com espera crescente (2s, 5s, 10s, 20s), mostrando na tela que está tentando; se continuar, troca para outro provedor pronto com chave salva antes de mostrar erro. 3. GitHub: quando a compilação falha, o aplicativo lê o registro do trabalho que falhou, tira o erro de compilação com arquivo e linha, corrige e envia de novo na mesma branch sozinho até ficar verde, com limite de 5 tentativas e aviso claro se não conseguir. 4. O progresso da tarefa (último pedido, chamadas e resultados, branch e PR) fica guardado no aparelho; se o aplicativo fechar ou a internet cair, ao reabrir aparece o aviso Tarefa em andamento com o botão Continuar (ou digite continuar). Os 5 itens desativados continuam desativados e o seu Sim para ação sensível e para mesclar continua. Versão 3.23.38, versionCode 90.",
        "v3.23.37" to "Pedido em linguagem natural: a IA entende o que você pede como numa conversa e faz a coisa inteira, não só uma linha de título. Ela ganhou um mapa curto do próprio Chat (abas em ui/Sidebar.kt: botão SidebarTab/onTabChange na lista, título no when (tab) do cabeçalho e tela no when (tab) do corpo; sidebarTab em MainActivity.kt; telas em ui/ e lógica em control/; versão e registro em app/build.gradle.kts, ui/Avisos.kt, README.md e MARCOS.md; ferramentas em PhoneControl.kt e MainActivity.kt). O mapa é atalho só quando o repositório é o Chat; em outro repositório ela monta o mapa na hora, listando a raiz e as pastas e lendo o README e a configuração. Antes de propor, entende o que você quer ver e usar, busca como uma funcionalidade parecida já foi feita, copia o padrão inteiro e confere todos os pontos juntos. Se a proposta vier só com o título da aba (ou sem botão, ou sem tela), o aplicativo recusa antes de mostrar e ensina o padrão para ela refazer, sem enviar nada. Vale no texto e na chamada de voz. Versão 3.23.37, versionCode 89.",
        "v3.23.36" to "Ações em página própria: o toque em Expandir para ver tudo, agora Ver todas as ações, não expande mais o bloco dentro da conversa (era isso que fechava o aplicativo) e abre uma página em tela cheia com título, botão de voltar, rolagem normal e o detalhe de cada ação ao tocar. Vale para o bloco ao vivo e para o bloco de uma resposta já concluída; o bloco na conversa continua compacto, com rolagem dentro dele. Versão 3.23.36, versionCode 88.",
        "v3.23.35" to "Gemini no modo agente: a assinatura de raciocínio (thought_signature) das chamadas de ferramenta agora é guardada e devolvida igual em cada rodada, no mesmo formato do provedor (extra_content.google.thought_signature no OpenRouter e thoughtSignature no formato nativo). Sem ela o Gemini recusava a rodada seguinte com 400 (Function call is missing a thought_signature). Quando o provedor não manda a assinatura, nada é inventado, e os outros modelos (Groq, OpenRouter com outros modelos etc.) continuam iguais. Busca do Gemini com googleSearch e chamada ao vivo conferidas: não precisam do campo. Versão 3.23.35, versionCode 87.",
        "v3.23.34" to "Agente que faz no GitHub: o aplicativo agora fala com a IA do jeito que os agentes de verdade falam (function calling nativo): ela pede a ferramenta pelo nome, o aplicativo executa, devolve o resultado real e ela continua até terminar, em vez de escrever JSON no texto. Com isso ela cria branch, cria e edita arquivos de verdade (lendo antes o trecho exato, sem cortes: 120.000 caracteres por página, até 400.000), commita, abre o pull request, acompanha a compilação até ficar verde, lê o erro e corrige na mesma branch quando falha, e mescla quando você toca em Sim. Só a mesclagem pede o seu Sim. Se o modelo não aceitar ferramentas, o chat continua no modo antigo. Os 5 desativados e o resto do aplicativo iguais.",
        "v3.23.33" to "Agente Código aprendeu a encontrar as coisas em qualquer projeto, no Chat ou em outro repositório: antes de falar qualquer coisa, lista a raiz e as pastas, lê o README e os arquivos de configuração, busca pelo nome da tela, função ou texto com as linhas que voltam em vez de inventar caminho, lê arquivo grande por partes até achar o trecho exato, só propõe depois de conferir o trecho de verdade e todos os pontos juntos do pedido, e se der erro ou 404 identifica o motivo e tenta outro caminho até o fim, sem parar perguntando e sem misturar erro velho com leitura que deu certo. Vale no texto, na chamada comum e na chamada ao vivo. Memória, Cérebro e o seu Sim para ação sensível e para enviar correção pelo GitHub iguais.",
        "v3.23.32" to "Avisos do agente Tópicos fora da conversa: erro ao organizar, quantas mensagens faltam, quando tenta de novo e terminei de organizar com quantos assuntos não entram mais na conversa, nem na organização automática nem na pedida por você, no texto e nas chamadas. Esses avisos ficam guardados no aparelho e aparecem na aba Tópicos da barra lateral, mais novo primeiro, com data e hora. O erro continua registrado no Não consegui também, a organização continua por trás do mesmo jeito, e perguntar se já organizou continua respondendo o estado. Conversa, chamada, GitHub com o seu Sim, pesquisa sem pedir permissão e os 5 desativados iguais.",
        "v3.23.31" to "Pesquisa sem pedir permissão: com o navegador ativado, pesquisa comum e pesquisa profunda rodam direto, sem pergunta de sim ou não, sem botão Sim e Não e sem confirmação pendente; saiu a confirmação por chavinha, por regra do Cérebro e o plano com aprovação da pesquisa profunda, que agora mostra o plano no detalhe da execução e já pesquisa. Quando pesquisar: pergunta que ela sabe responder, responde direto sem pesquisar; só pesquisa fato atual, preço, notícia ou link, ou quando você pede para pesquisar, e responde com o que achou e as fontes. Vale no texto, na chamada comum e na chamada ao vivo. O seu Sim para ação sensível e para enviar correção pelo GitHub continua, e os 5 desativados continuam desativados.",
        "v3.23.30" to "5 itens desativados a seu pedido, parando de valer de verdade e registrados aqui em Avisos: 1. Comandos ativos desativado, as chavinhas não bloqueiam mais nada. 2. Permissões desativado, livre, perguntar e bloqueado por ferramenta não valem mais; o seu Sim para ação sensível e para enviar correção pelo GitHub continua. 3. Controlar celular desativado, ela não toca, não escreve, não abre aplicativo e não vê a tela. 4. Notebook desativado, ela não manda comando para o notebook; pareamento salvo continua guardado. 5. TV desativada, ela não controla a TV; pareamento salvo continua guardado. Dispositivos saiu das Configurações por ficar vazio. Bolinha da chamada, notificações, Ei Chat e e-mail para o Trevor continuam, agora em Configurações, Voz. Conversa, chamada, GitHub com o seu Sim, agentes, Cérebro, Avisos e atualização iguais.",
        "v3.23.29" to "Limitações do grupo 1 tiradas: sem teto de alterações nem de arquivos novos por proposta, arquivo novo até 200.000 caracteres, texto e código em geral, binário novo só de anexo seu, substituir arquivo inteiro, renomear e mover, repositório escolhível em Configurações, GitHub, proposta salva no aparelho em fila sem o sim expirar, o que sai e o que entra inteiro no detalhe, listar e buscar com continuação, compilação acompanhada sozinha com aviso e trecho do erro, rede com mais espera e nova tentativa, arquivo grande lido pelo caminho certo. Proteções iguais: sim antes de enviar, nunca sobrescrever como novo, nunca apagar função, workflows e segredo bloqueados.",
        "v3.23.28" to "Sim que destrava: botão, sim digitado e sim falado executam a ação guardada 1 vez; texto interno de permissão nunca aparece na conversa, vira pergunta com Sim e Não. Ação em texto solto é resgatada. Modelo escolhido no seletor é respeitado, sem rebaixar para modelo leve. Pedir gerar outra versão vai para correção pelo GitHub, não para o atalho de atualizar.",
        "v3.23.27" to "Execuções claras e sem limite: ela continua até terminar, sem teto de 12 ações; bloco com cerca de 5 itens, rolagem dentro dele e opção de expandir; detalhe de cada execução ao tocar, em tempo real e depois; sinal de Terminou, Parou por erro ou Esperando sua confirmação. GitHub: leitura por partes, busca com trecho e recusa que ensina o trecho certo.",
        "v3.23.26" to "Resgate do JSON de ação: aspa ou chave a mais ou a menos no fim não quebra mais a ação nem aparece cru na conversa; ela conserta a pontuação, tenta de novo sozinha 1 vez e só então avisa. Aba nas Configurações é código da tela, não arquivo .md.",
        "v3.23.25" to "Ela cria arquivo novo pelo GitHub: na mesma proposta, marcado como novo, conteúdo inteiro para você conferir antes do Sim; no máximo 4 por proposta, nunca sobrescreve arquivo que já existe.",
        "v3.23.24" to "Execuções ao vivo na conversa: todos os processos dela um embaixo do outro, fazendo, feito, não consegui e esperando sua confirmação; rodinha também na chamada.",
        "v3.23.23" to "Lista 5: ela trabalha no próprio aplicativo pelo GitHub, com token criptografado no aparelho, proposta mostrada e envio só com o seu Sim; a Actions compila e publica.",
        "v3.23.22" to "Projetos e Documentos apagados de vez, a seu pedido; Busca no histórico dentro de Avisos. Configurações com 14 seções.",
        "v3.23.21" to "Configurações mais curta: Iniciativa e Prompts prontos dentro do Cérebro; Não consegui, Projetos futuros e Comandos dentro de Avisos.",
        "v3.23.20" to "Ganho da chamada em 1,5 na voz ao vivo; voz do aparelho já estava no máximo do Android (1,0). Ouvir mensagem também em 1,5.",
        "v3.23.19" to "Chamada no fone de ouvido, volume só no botão: multiplicador e ganho em 1,0.",
        "v3.23.18" to "Voz do aparelho na chamada mais baixa: metade do volume anterior.",
        "v3.23.17" to "Ganho da voz pela metade nos dois caminhos, na chamada e ao ouvir mensagem.",
        "v3.23.16" to "Volume da chamada em 0,25 nos dois caminhos.",
        "v3.23.15" to "Volume da chamada em 0,50 nos dois caminhos.",
        "v3.23.14" to "Volume da chamada mais baixo: teto do app em 0,70 nos dois caminhos.",
        "v3.23.13" to "Separação em módulos, etapa 8: barra lateral e menu em arquivo próprio.",
        "v3.23.12" to "Separação em módulos, etapa 7: seção da TV em arquivo próprio.",
        "v3.23.11" to "Separação em módulos, etapa 6: seção do Notebook em arquivo próprio.",
        "v3.23.10" to "Separação em módulos, etapa 5: cartão de provedor e controle do celular em arquivo próprio.",
        "v3.23.9" to "Separação em módulos, etapa 4: seções restantes de Configurações em arquivo próprio.",
        "v3.23.8" to "Aba Versões ajustada: cada versão expande e recolhe, com o APK da versão para baixar.",
        "v3.23.7" to "Conversa fluida sem tirar função: balão pronto guardado, redesenho só do que mudou e fundo do tema desenhado uma vez.",
        "v3.23.6" to "Rolagem dos balões arrumada e esta aba de Versões nos Avisos.",
        "v3.23.5" to "Separação em módulos, etapa 3: seções de Configurações em arquivo próprio.",
        "v3.23.4" to "Separação em módulos, etapa 2: temas e aparência em arquivo próprio.",
        "v3.23.3" to "Separação em módulos, etapa 1: tela de Avisos em arquivo próprio.",
        "v3.23.2" to "Responder citando arrumado, arrastando para qualquer lado e digitando na chamada.",
        "v3.23.1" to "Sem chips de sugestão acima do campo de mensagem.",
        "v3.23.0" to "Quem atende a chamada é escolha sua: voz ao vivo do Gemini ou modelo escolhido.",
        "v3.22.1" to "Organizador de tópicos arrumado: um por vez, com estado, pausa na chamada e erro visível.",
        "v3.22.0" to "Chamada simplificada: um caminho só, instrução curta, só o modelo interpreta, volume no botão.",
        "v3.21.0" to "Avatar de cada agente, grupos de agentes, Equipe/Grupos/Tópicos na barra lateral e agente para cada função.",
        "v3.20.1" to "Tarefa em segundo plano sem duplicar na fila.",
        "v3.20.0" to "Iniciativa, trabalho em segundo plano, resumo do dia, Equipe, Tópicos, projetos e mais.",
        "v3.19.0" to "Equipe de agentes e criar agente falando.",
        "v3.18.1" to "Ela desliga a chamada em segundo plano e sua fala aparece na conversa.",
        "v3.18.0" to "Diário de aprendizados, entender e associar melhor na chamada, busca no YouTube da TV e volume.",
        "v3.17.0" to "Controle de TV em tela cheia, aba Dispositivos e direcional flutuante fluido.",
        "v3.16.5" to "Controle de TV igual ao teclado, no protocolo e no visual.",
        "v3.16.4" to "Ela controla a TV na chamada e controle remoto na página TV.",
        "v3.16.3" to "TV do jeito do teclado: pareamento refeito.",
        "v3.16.2" to "TV Philips: duas rotas de pareamento, Google e Philips.",
        "v3.16.1" to "Pareamento da TV corrigido.",
        "v3.16" to "TV, direcional flutuante, confirmação antes de pesquisar e voz em volume normal.",
        "v3.15" to "Sem se autorresponder na chamada, sem números na tela e cursor do tema.",
        "v3.14" to "Correções e uso compartilhado: efeito ao tocar, passos com origem e atualização até o fim.",
        "v3.13" to "Mais 10 temas e funções dos temas para todos eles.",
        "v3.12" to "Mais 10 temas novos.",
        "v3.11" to "12 temas novos.",
        "v3.10" to "Celular e notebook na mesma tela do que ela está fazendo.",
        "v3.9" to "Tela do que ela está fazendo ao tocar na bolinha.",
        "v3.8" to "Cursor sempre ativo, sincronização na chamada e conexão com o notebook.",
        "v3.7" to "Chamada sem barra, só a bolinha do ícone.",
        "v3.6" to "Uma coisa só: conversa e chamada juntas.",
        "v3.5" to "Ela não se pausa mais com o próprio toque.",
        "v3.4" to "Igual ao Skydive: enxerga a tela, cursor, ensina e pausa.",
        "v3.3" to "Balõezinhos numerados e sequência em silêncio.",
        "v3.2" to "Entender e associar comandos na chamada.",
        "v3.1" to "Alarme de verdade, pausar vídeo e lista do Não consegui.",
        "v3.0" to "Comandos ativos com chavinha, registro Não consegui e autorrolagem sem ler.",
        "v2.9" to "Voltar sem sair do aplicativo, aba Comandos e correção do \"entendido, parei\".",
        "v2.8" to "Só a bolinha sem janela quadrada, modos sem bloqueio, \"Ei, Chat\" e e-mail para o Trevor.",
        "v2.7" to "Novo ícone, bolinha flutuante, navegação completa, autorrolagem e atalhos prontos.",
        "v2.6" to "Correção das vozes duplicadas na chamada e gaveta de aplicativos.",
        "v2.5" to "Controlar o celular por voz na chamada.",
        "v2.4" to "Links da pesquisa na tela da chamada, com player do YouTube no tamanho certo.",
        "v2.3" to "Sem llama.cpp, balões compactos e chamada em janelinha.",
        "v2.2" to "Voz da chamada mais alta e provedores gratuitos sem cartão.",
        "v2.1" to "Chamada de voz ao vivo corrigida, sem ficar presa em Conectando.",
        "v2.0" to "Balão do tamanho do texto, marca-texto na hora, Voz, Projetos futuros e mensagem de voz.",
        "v1.9" to "Três pontinhos, Cérebro, Avisos num lugar só e personalização.",
        "v1.8" to "Configurações sem bloco e 22 novidades.",
        "v1.7" to "Player do YouTube corrigido, fontes só se pedir, atualização com diagnóstico e agentes por notas.",
        "v1.6" to "Player do YouTube embutido, cartão de prévia de links e copiar link.",
        "v1.5" to "Marca-texto colorido, conversas salvas em pasta/Obsidian e provedores compactos com pesquisa.",
        "v1.4" to "Provedores gratuitos atualizados e novo layout da caixa de digitar.",
        "v1.3" to "Busca na internet para todos os modelos e seletor de modelo corrigido.",
        "v1.2" to "Modelos gratuitos do Gemini, voz ao vivo, busca na internet e pastas.",
        "v1.1" to "Configurações, citação, anexos e atualização dentro do aplicativo."
        )
        // Cada versão expande e recolhe (v3.23.8): fechada mostra só
        // o número; aberta mostra o que foi feito e o APK daquela
        // versão para baixar. A v1.5 nunca teve APK publicado (a
        // v1.6 incluiu o restante dela), então ela mostra isso.
        val contexto = LocalContext.current
        val expandidas = remember { mutableStateMapOf<String, Boolean>() }
        versoes.forEach { (versao, oQueFoiFeito) ->
            val expandida = expandidas[versao] == true
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expandidas[versao] = !expandida },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    versao.removePrefix("v"),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (expandida) Icons.Filled.ExpandLess
                    else Icons.Filled.ExpandMore,
                    contentDescription = if (expandida) "Recolher" else "Expandir"
                )
            }
            if (expandida) {
                Spacer(Modifier.height(4.dp))
                Text(
                    oQueFoiFeito,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                if (versao == "v1.5") {
                    Text(
                        "Sem APK publicado desta versão.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    OutlinedButton(onClick = {
                        contexto.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse(
                                    "https://github.com/Cysarnujon/Chat" +
                                        "/releases/download/$versao" +
                                        "/chat-$versao.apk"
                                )
                            )
                        )
                    }) {
                        Text("Baixar APK")
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
            )
            Spacer(Modifier.height(16.dp))
        }
        return
    }

    Aviso(
        "Motor do chatcode no Chat (v3.23.50)",
        "Enquanto a IA responde, aparece a notificação Chat " +
            "trabalhando, e a resposta continua com o app atrás de " +
            "outro, com a tela desligada ou depois de tocar em " +
            "Voltar. Se a internet cair, o app espera ela voltar e " +
            "continua do mesmo ponto; resposta cortada não aparece " +
            "mais como pronta. Se o app for fechado no meio, a " +
            "pergunta é respondida sozinha quando você abre de novo. " +
            "A resposta do Principal aparece sendo escrita, as opções " +
            "antes de mudar algo viram botões, chamada que já falhou " +
            "não é repetida igual, e o raciocínio do modelo fica fora " +
            "da resposta. Instalação nova abre no Kilo, sem chave. " +
            "Versão 3.23.50, versionCode 102."
    )
    Aviso(
        "Agente Principal com especialistas (v3.23.49)",
        "Agora você conversa com um agente só, o Principal. " +
            "Ele responde a conversa normal e passa cada pedido " +
            "ao especialista certo: Código (GitHub), Pesquisa, " +
            "Memória, Escrita, Análise ou Estudos. Ele entrega o " +
            "resultado numa resposta só, dizendo quem fez. Ler e " +
            "buscar seguem direto; qualquer mudança no GitHub " +
            "espera você escolher uma das opções numeradas. " +
            "Versão 3.23.49, versionCode 101."
    )
    Aviso(
        "O app registra as falhas e prepara a correção (v3.23.48)",
        "Quando uma tarefa não dá certo, o aplicativo registra o " +
            "que aconteceu, sem chave nem token, e abre uma issue no " +
            "GitHub. Uma automação prepara a correção, compila e " +
            "abre um pedido de mudança, que só vira versão nova " +
            "depois que você aprova em Configurações, Falhas e " +
            "correções. O agente também lê lições curtas das " +
            "falhas antes de cada tarefa. " +
            "Versão 3.23.48, versionCode 100."
    )
    Aviso(
        "Modelo indisponível troca sozinho (v3.23.47)",
        "Quando o modelo escolhido não está disponível para a " +
            "sua chave (erro 404), o aplicativo tenta sozinho os " +
            "outros modelos do mesmo provedor e depois os outros " +
            "provedores prontos, responde com o primeiro que " +
            "funcionar, mostra qual usou e já deixa ele escolhido. " +
            "A lista de modelos foi conferida com a de cada " +
            "provedor, e o Kilo (sem chave) abre no Nemotron Super " +
            "VL, testado lendo o GitHub em vários passos. " +
            "Versão 3.23.47, versionCode 99."
    )
    Aviso(
        "Agente não trava mais no limite dos modelos grátis (v3.23.46)",
        "As tarefas no GitHub paravam no meio com provedores " +
            "gratuitos: cada leitura de arquivo mandava texto " +
            "demais ao modelo e tudo era reenviado a cada passo, " +
            "até estourar o limite. Agora a leitura vem em " +
            "páginas menores, os resultados antigos são resumidos " +
            "e, se o pedido ainda ficar grande, o aplicativo " +
            "resume e tenta de novo. A edição usa lista de " +
            "verdade, argumento inválido volta como erro claro " +
            "para ela corrigir e dá para pedir outro repositório " +
            "na conversa. Versão 3.23.46, versionCode 98."
    )
    Aviso(
        "Verificação periódica de atualização em segundo plano (v3.23.45)",
        "Agora a checagem de atualização roda em segundo plano " +
            "também, com o app fechado: a cada 1 hora com rede " +
            "o WorkManager chama o app, que consulta a última " +
            "Release do GitHub e mostra a notificação de " +
            "versão nova quando houver uma. Assim uma atualização " +
            "sempre aparece a notificação, não só na abertura do " +
            "aplicativo. A verificação na abertura e a de cada " +
            "hora mantêm a mesma regra: uma notificação por " +
            "versão. Versão 3.23.45, versionCode 97."
    )
    Aviso(
        "Aviso de atualização aparece na próxima abertura (v3.23.44)",
        "Corrigido o atraso do aviso de versão nova: com " +
            "o intervalo de 12 horas entre verificações, " +
            "uma versão saindo logo depois de você abrir " +
            "o aplicativo só avisaria na abertura seguinte, " +
            "até 12 horas depois. Agora a verificação roda " +
            "toda vez que o aplicativo abre, e cada versão " +
            "continua avisando uma vez só. O botão manual " +
            "em Configurações > Atualização continua igual. " +
            "Versão 3.23.44, versionCode 96."
    )
    Aviso(
        "Edição não trava mais na lista de alterações (v3.23.43)",
        "Corrigido o caso de a IA acertar a branch e a " +
            "edição, mas o aplicativo recusar tudo com " +
            "\"faltou a lista alteracoes\" e repetir o " +
            "mesmo erro até parar: a lista vinha como " +
            "texto JSON dentro de JSON e qualquer aspas " +
            "escapada errada fazia o aplicativo desistir. " +
            "Agora a lista é aceita como lista de verdade, " +
            "como texto JSON simples ou como texto com " +
            "escape trocado — o aplicativo lê os pares " +
            "antigo/novo mesmo com a escrita imperfeita e " +
            "segue para a edição (com a tolerância a " +
            "espaços da versão anterior). Versão 3.23.43, " +
            "versionCode 95."
    )
    Aviso(
        "Sem proposta: ela executa na branch (v3.23.42)",
        "Corrigido o caso de pedir algo simples, como " +
            "criar uma aba, e a IA gastar dezenas de " +
            "ações tentando montar uma proposta com o " +
            "trecho errado até parar, sem criar nada. " +
            "As ferramentas de proposta foram aposentadas: " +
            "elas não são mais oferecidas e, se vierem " +
            "por texto, o aplicativo devolve o caminho " +
            "certo. Agora ela sempre executa de verdade " +
            "no GitHub: cria a branch, escreve ou edita " +
            "os arquivos, abre o PR, acompanha a " +
            "compilação e corrige sozinha se falhar; " +
            "mesclar na main continua só com o seu Sim. " +
            "A edição de arquivos também ficou tolerante " +
            "a erro de cópia: se o trecho vier com a " +
            "indentação errada, o aplicativo acha o " +
            "lugar certo pelas linhas; se não achar, a " +
            "recusa mostra as linhas mais parecidas, " +
            "numeradas, para ela copiar o exato na " +
            "tentativa seguinte. Versão 3.23.42, " +
            "versionCode 94."
    )
    Aviso(
        "Aviso de versão nova por notificação (v3.23.41)",
        "Agora o Chat avisa sozinho quando sai uma " +
            "versão nova: ao abrir o aplicativo, ele " +
            "verifica no GitHub (no máximo uma vez a " +
            "cada 12 horas) e, se houver atualização, " +
            "mostra uma notificação \"Nova versão do " +
            "Chat disponível\". Toque nela para abrir " +
            "o aplicativo e instalar em Configurações " +
            "> Atualização. Cada versão avisa uma vez " +
            "só. Sem permissão de notificação no " +
            "Android, nada é mostrado e a verificação " +
            "manual continua igual. Versão 3.23.41, " +
            "versionCode 93."
    )
    Aviso(
        "A IA executa a tarefa até o fim (v3.23.40)",
        "Corrigido o caso de pedir para criar ou " +
            "editar algo e a IA só responder com texto, " +
            "sem fazer nada. A instrução que mandava " +
            "responder só com um JSON antigo ia junto " +
            "na chamada com ferramentas e ensinava só " +
            "o caminho da proposta: ela obedecia o " +
            "texto e nunca chamava a ferramenta. Agora " +
            "o modo com ferramentas tem instrução " +
            "própria de executar até o fim (mapear, " +
            "criar a branch, escrever ou editar, abrir " +
            "o PR, acompanhar a compilação, corrigir " +
            "sozinha se falhar e mesclar só com o seu " +
            "Sim), e se ela responder só texto num " +
            "pedido de tarefa, o aplicativo cobra a " +
            "execução até 3 vezes e avisa claro se o " +
            "modelo não aceitar ferramentas. As " +
            "ferramentas do GitHub saíram do limite " +
            "escondido de 30 passos, que cortava o " +
            "trabalho no meio; criar aba arquivo a " +
            "arquivo não é mais recusado a cada passo " +
            "(a conferência da aba inteira agora trava " +
            "na abertura do PR); o Sim para mesclar " +
            "não expira mais em 120 segundos; uma " +
            "confirmação no meio de várias ações não " +
            "descarta as outras; proposta que falha " +
            "ao enviar volta para a fila em vez de sumir; " +
            "listar e buscar no GitHub aceitam a branch " +
            "da tarefa, escrever e editar sem dizer a " +
            "branch usam a branch criada, e ver PR sem " +
            "número lista os abertos. Tela e aparência " +
            "não mudaram. Os 5 itens desativados " +
            "continuam desativados. Versão 3.23.40, " +
            "versionCode 92."
    )
    Aviso(
        "Parar da chamada não trava mais o chat (v3.23.39)",
        "Corrigido o caso em que você pedia algo " +
            "no chat digitado e a IA respondia " +
            "\"o comando de parada foi recebido\" " +
            "sem fazer nada. A trava de parada " +
            "era armada quando uma chamada de voz " +
            "terminava e continuava valendo depois, " +
            "então o primeiro pedido digitado no " +
            "chat já nascia barrado. Agora " +
            "desligar a chamada encerra o controle " +
            "do celular sem armar essa trava, e " +
            "cada mensagem nova digitada (ou tarefa " +
            "retomada) sempre executa, mesmo que " +
            "tenha sobrado trava de antes. O botão " +
            "Parar do chat também encerra o que " +
            "está rodando sem atrapalhar o próximo " +
            "pedido. O comando curto de parar " +
            "continua valendo igual quando você diz " +
            "\"para\" na chamada ou com uma tarefa " +
            "rodando naquele momento. Os 5 itens " +
            "desativados continuam desativados e o " +
            "seu Sim para ação sensível e para " +
            "mesclar continua. Versão 3.23.39, " +
            "versionCode 91."
    )
    Aviso(
        "Autonomia de verdade (v3.23.38)",
        "O agente agora trabalha até o fim. " +
            "Primeiro, saiu o limite de 40 " +
            "passos: ele continua até terminar " +
            "ou até precisar da sua decisão, e " +
            "só para sozinho se repetir a mesma " +
            "ação 3 vezes com o mesmo resultado, " +
            "avisando que parou para não ficar em " +
            "laço. Segundo, quando o provedor " +
            "está sobrecarregado (503), sem cota " +
            "(429), com outro erro 5xx ou a " +
            "internet cai, o aplicativo tenta de " +
            "novo sozinho com espera crescente " +
            "(2s, 5s, 10s, 20s) e mostra na tela " +
            "que está tentando; se continuar " +
            "falhando, troca para outro provedor " +
            "pronto com chave salva antes de " +
            "mostrar erro. Terceiro, no GitHub: " +
            "quando a compilação falha, ele lê o " +
            "registro do trabalho que falhou, tira " +
            "o erro de compilação com arquivo e " +
            "linha, corrige e envia de novo na " +
            "mesma branch sozinho até ficar verde, " +
            "com limite de 5 tentativas e aviso " +
            "claro se não conseguir. Quarto, o " +
            "progresso da tarefa (último pedido, " +
            "histórico de chamadas e resultados, " +
            "branch e PR) fica guardado no " +
            "aparelho; se o aplicativo fechar ou a " +
            "internet cair, ao reabrir aparece o " +
            "aviso Tarefa em andamento com o botão " +
            "Continuar, e digitar continuar também " +
            "retoma. Os 5 itens desativados " +
            "continuam desativados e o seu Sim para " +
            "ação sensível e para mesclar continua. " +
            "Versão 3.23.38, versionCode 90."
    )
    Aviso(
        "Pedido em linguagem natural e aba inteira (v3.23.37)",
        "Agora a IA entende o pedido como numa " +
            "conversa e faz a coisa inteira. Ela " +
            "ganhou um mapa curto do próprio Chat: " +
            "onde ficam as abas da barra lateral " +
            "(o botão na lista, o título no " +
            "cabeçalho e a tela que abre ao tocar), " +
            "onde ficam as versões e Avisos, as " +
            "ferramentas e o que cada arquivo grande " +
            "faz. Esse mapa é atalho só quando o " +
            "repositório é o Chat; em qualquer outro " +
            "projeto ela monta o mapa na hora, " +
            "listando as pastas, lendo o README e a " +
            "configuração. Antes de propor, ela " +
            "entende o que você quer ver e usar, " +
            "procura como algo parecido já foi " +
            "feito, copia o padrão inteiro e confere " +
            "todos os pontos juntos (numa aba: botão " +
            "que abre, título e tela). Uma linha de " +
            "título ou um arquivo .md não valem como " +
            "a funcionalidade pronta. E se a proposta " +
            "vier só com o título (ou sem botão, ou " +
            "sem tela), o aplicativo recusa antes de " +
            "mostrar e ensina o padrão inteiro para " +
            "ela refazer; nada é enviado. Vale no " +
            "texto e na chamada de voz. O resto do " +
            "aplicativo continua igual. Versão " +
            "3.23.37, versionCode 89."
    )
    Aviso(
        "Ações em página própria (v3.23.36)",
        "Corrigido o fechamento do aplicativo " +
            "ao tocar em Expandir para ver tudo " +
            "no bloco de ações. O bloco crescia " +
            "sem limite dentro da lista da " +
            "conversa e derrubava o aplicativo. " +
            "Agora esse toque, que virou Ver " +
            "todas as ações, abre uma página " +
            "própria em tela cheia, com título, " +
            "botão de voltar, rolagem normal e o " +
            "detalhe de cada ação ao tocar. Vale " +
            "para o bloco ao vivo (Executou N " +
            "ações enquanto ela trabalha) e para " +
            "o bloco de uma resposta já " +
            "concluída.\n" +
            "O bloco na conversa continua " +
            "compacto como estava, com rolagem " +
            "dentro dele e o detalhe de cada ação " +
            "ao tocar, só que sem o expandir que " +
            "fechava o aplicativo. Voltar fecha a " +
            "página e devolve a conversa. O resto " +
            "do aplicativo continua igual. Versão " +
            "3.23.36, versionCode 88."
    )
    Aviso(
        "Gemini no modo agente (v3.23.35)",
        "Corrigido o erro do Gemini no modo " +
            "agente (o do thought_signature). " +
            "Quando a IA pedia uma ferramenta, o " +
            "Gemini manda junto uma assinatura " +
            "de raciocínio (thought_signature) e " +
            "exige que ela volte igual na rodada " +
            "seguinte. O aplicativo não guardava " +
            "essa assinatura, então a primeira " +
            "resposta funcionava e a rodada " +
            "seguinte, com ferramenta no " +
            "histórico, quebrava com 400 " +
            "(Function call is missing a " +
            "thought_signature).\n" +
            "Agora a assinatura é guardada em " +
            "cada chamada de ferramenta e " +
            "devolvida no mesmo formato em que " +
            "veio: extra_content.google." +
            "thought_signature no OpenRouter e " +
            "thoughtSignature no formato nativo. " +
            "Se o provedor não mandar a " +
            "assinatura, nada é inventado, e os " +
            "outros modelos (Groq, OpenRouter " +
            "com outros modelos etc.) continuam " +
            "iguais.\n" +
            "A busca do Gemini com googleSearch " +
            "e a chamada ao vivo foram conferidas: " +
            "elas não usam esse campo e continuam " +
            "como estavam. Versão 3.23.35, " +
            "versionCode 87."
    )
    Aviso(
        "Agente que faz no GitHub (v3.23.34)",
        "Agora o aplicativo conversa com a IA " +
            "do jeito que os agentes de verdade " +
            "conversam (function calling): ela " +
            "pede a ferramenta pelo nome, o " +
            "aplicativo executa, devolve o " +
            "resultado real e ela continua até " +
            "terminar, em vez de escrever JSON no " +
            "texto e torcer para o aplicativo " +
            "entender.\n" +
            "Com isso ela faz o que você pedir no " +
            "GitHub: cria uma branch, cria e edita " +
            "arquivos de verdade (lendo antes o " +
            "trecho exato, sem cortes: 120.000 " +
            "caracteres por página e até 400.000 " +
            "no máximo), commita, abre o pull " +
            "request, acompanha a compilação até " +
            "ficar verde, lê o erro e corrige na " +
            "mesma branch quando falha, e mescla " +
            "quando você toca em Sim. Só a " +
            "mesclagem pede o seu Sim.\n" +
            "Se o modelo escolhido não aceitar " +
            "ferramentas, o chat continua no modo " +
            "antigo, sem erro. Os 5 itens " +
            "desativados, o seu Sim para ação " +
            "sensível e o resto do aplicativo " +
            "continuam iguais."
    )

    Aviso(
        "Agente Código encontra as coisas (v3.23.33)",
        "O agente Código aprendeu a encontrar as " +
            "coisas em qualquer projeto, no Chat ou " +
            "em outro repositório escolhido em " +
            "Configurações, GitHub, a seu pedido. " +
            "Ele monta o mapa do projeto na hora: " +
            "1. lista a raiz e as pastas antes de " +
            "falar qualquer coisa; 2. lê o README e " +
            "os arquivos de configuração; 3. busca " +
            "pelo nome da tela, função ou texto com " +
            "as linhas que voltam, em vez de " +
            "inventar caminho; 4. lê arquivo grande " +
            "por partes até achar o trecho exato; " +
            "5. só propõe depois de conferir o " +
            "trecho de verdade e todos os pontos " +
            "juntos do pedido; 6. se der erro ou " +
            "404, identifica o motivo e tenta outro " +
            "caminho até o fim, sem parar " +
            "perguntando e sem misturar erro velho " +
            "com leitura que deu certo.\n" +
            "Vale no texto, na chamada comum e na " +
            "chamada ao vivo. Resposta direta com o " +
            "resultado, sem resumo confuso.\n" +
            "O que continua igual: memória, " +
            "Cérebro, o seu Sim para ação sensível " +
            "e para enviar correção pelo GitHub, " +
            "pesquisa sem pedir permissão, os 5 " +
            "itens desativados e os avisos do " +
            "Tópicos na aba Tópicos."
    )

    Aviso(
        "Avisos do Tópicos na aba Tópicos (v3.23.32)",
        "Os avisos do agente Tópicos saíram da " +
            "conversa e ficam na aba Tópicos da barra " +
            "lateral, ao lado de Equipe e Grupos, a seu " +
            "pedido. Erro ao organizar, quantas " +
            "mensagens faltam, quando tenta de novo e " +
            "terminei de organizar com quantos " +
            "assuntos não entram mais na conversa, nem " +
            "na organização automática em segundo " +
            "plano nem na pedida por você, no texto, " +
            "na chamada comum e na chamada ao vivo.\n" +
            "Na aba Tópicos, no topo, em Avisos do " +
            "organizador, eles ficam guardados no " +
            "aparelho, mais novo primeiro, com data e " +
            "hora, para você ver ali o que antes caía " +
            "na conversa. O erro continua registrado " +
            "no Não consegui também. A organização " +
            "continua acontecendo por trás do mesmo " +
            "jeito, e perguntar se já organizou " +
            "continua respondendo o estado.\n" +
            "O que continua igual: conversa, chamada, " +
            "GitHub com o seu Sim, pesquisa sem pedir " +
            "permissão e os 5 itens desativados."
    )

    Aviso(
        "Pesquisa sem pedir permissão (v3.23.31)",
        "Pesquisa não pede mais permissão: com o " +
            "navegador ativado, a pesquisa comum e a " +
            "pesquisa profunda rodam direto, sem " +
            "pergunta de sim ou não, sem botão Sim e " +
            "Não e sem confirmação pendente. Saiu a " +
            "confirmação antes de pesquisar por " +
            "chavinha, por regra do Cérebro e o plano " +
            "com aprovação da pesquisa profunda; o " +
            "plano aparece no detalhe da execução e " +
            "ela já pesquisa.\n" +
            "Quando pesquisar e quando responder: " +
            "pergunta que ela sabe responder, ela " +
            "responde direto, sem pesquisar. Ela só " +
            "pesquisa quando precisa de fato atual, " +
            "preço, notícia ou link, ou quando você " +
            "pede para pesquisar; pesquisando, " +
            "responde com o que achou e as fontes. " +
            "Vale no texto, na chamada comum e na " +
            "chamada ao vivo.\n" +
            "O que continua igual: o seu Sim para " +
            "ação sensível e para enviar correção " +
            "pelo GitHub, e os 5 itens desativados " +
            "continuam desativados."
    )

    Aviso(
        "Desativados a seu pedido (v3.23.30)",
        "Estes 5 itens foram desativados a seu pedido " +
            "e pararam de valer de verdade, não só " +
            "saíram da tela. Fica registrado aqui, item " +
            "por item:\n" +
            "1. Comandos ativos: desativado. A seção " +
            "saiu das Configurações e as chavinhas não " +
            "bloqueiam mais nada; nenhum comando fica " +
            "bloqueado por ali.\n" +
            "2. Permissões: desativado. A seção saiu " +
            "das Configurações e livre, perguntar e " +
            "bloqueado por ferramenta não valem mais, " +
            "nem o que estava guardado. O seu Sim para " +
            "ação sensível e para enviar correção pelo " +
            "GitHub continua valendo, esse é outro " +
            "portão.\n" +
            "3. Controlar celular: desativado. Ela não " +
            "controla o celular, não toca, não escreve, " +
            "não abre aplicativo e não vê a tela; as " +
            "ferramentas de controle não são mais " +
            "oferecidas nem executadas.\n" +
            "4. Notebook: desativado. Ela não manda " +
            "comando para o notebook; as ferramentas " +
            "de notebook não são mais oferecidas nem " +
            "executadas. O pareamento salvo continua " +
            "guardado, nada foi apagado.\n" +
            "5. TV: desativada. Ela não controla a TV; " +
            "as ferramentas de TV não são mais " +
            "oferecidas nem executadas. O pareamento " +
            "salvo continua guardado, nada foi " +
            "apagado.\n" +
            "Dispositivos saiu junto das Configurações " +
            "porque ficou vazio. Bolinha flutuante da " +
            "chamada, notificações, \"Ei, Chat\" e " +
            "e-mail para o Trevor continuam, agora em " +
            "Configurações, Voz. Conversa, chamada, " +
            "GitHub com o seu Sim antes de enviar, " +
            "agentes, Cérebro, Avisos e atualização " +
            "continuam iguais."
    )

    Aviso(
        "Limitações tiradas (v3.23.29)",
        "Do jeito que você pediu: sem teto " +
            "de alterações nem de arquivos novos " +
            "por proposta; arquivo novo de texto " +
            "até 200.000 caracteres, com o " +
            "conteúdo inteiro para você conferir; " +
            "texto e código em geral, não só 11 " +
            "tipos; arquivo binário novo só vindo " +
            "de anexo seu, com nome e tamanho " +
            "mostrados antes do Sim, nunca " +
            "inventado; substituir arquivo " +
            "inteiro e renomear ou mover arquivo " +
            "entram na proposta; repositório " +
            "escolhível em Configurações, " +
            "GitHub, padrão Cysarnujon/Chat, " +
            "branch main; proposta salva no " +
            "aparelho, em fila aguardando o seu " +
            "Sim, sem expirar e sobrevivendo a " +
            "fechar e abrir; o que sai e o que " +
            "entra inteiro no detalhe, sem corte " +
            "de 1.200 caracteres; listar, buscar " +
            "e detalhe com continuação, sem " +
            "corte silencioso; compilação " +
            "acompanhada sozinha até terminar, " +
            "com aviso do resultado e trecho do " +
            "registro onde falhou; espera de " +
            "rede de 30 e 120 segundos, com 1 " +
            "nova tentativa automática; arquivo " +
            "grande lido pelo caminho de " +
            "arquivos grandes do GitHub. " +
            "Proteções iguais: envio só com o " +
            "seu Sim, nunca sobrescrever arquivo " +
            "existente como novo, nunca apagar " +
            "função, trecho ou arquivo, " +
            ".github/workflows bloqueado, " +
            "segredo ou token no conteúdo " +
            "bloqueado, token só no aparelho e " +
            "fora do backup, conferência de que " +
            "o arquivo não mudou entre a " +
            "proposta e o envio, envio direto " +
            "na main em 1 commit."
    )

    Aviso(
        "Sim que destrava e modelo respeitado (v3.23.28)",
        "Quando uma ferramenta está em " +
            "perguntar, aparece a pergunta com " +
            "botões Sim e Não, e o texto " +
            "interno da permissão nunca entra " +
            "na conversa. Botão Sim, sim " +
            "digitado e sim falado executam a " +
            "ação guardada 1 vez; Não cancela. " +
            "Se ela responder a ação em texto " +
            "solto, o aplicativo resgata e " +
            "executa ou avisa claro, sem gravar " +
            "o texto cru. O modelo que você " +
            "escolheu no seletor fica: mensagem " +
            "curta como sim não troca mais para " +
            "modelo leve; imagem com modelo que " +
            "não enxerga continua indo para " +
            "modelo que enxerga, e cota " +
            "estourada continua trocando de " +
            "provedor. Pedir para gerar ou " +
            "fazer outra versão vai para " +
            "correção pelo GitHub; o atalho de " +
            "atualizar só baixa a versão já " +
            "publicada e, se já estiver " +
            "atualizado, diz a versão instalada " +
            "e a última publicada, sem pedir " +
            "sim à toa."
    )

    Aviso(
        "Execuções claras e sem limite (v3.23.27)",
        "Sem teto de 12 ações por resposta: " +
            "ela continua até terminar, e o " +
            "botão de parar continua valendo. " +
            "Se a mesma proposta for recusada " +
            "2 vezes seguidas, ela para com " +
            "aviso claro em vez de ficar em " +
            "volta. O bloco de execuções não " +
            "fica grande: mostra cerca de 5 " +
            "itens por vez, com rolagem dentro " +
            "dele e opção de expandir para ver " +
            "tudo; o item que está fazendo " +
            "fica sempre visível. Vale para o " +
            "cartão ao vivo e para a lista " +
            "Executou N ações. Qualquer " +
            "execução, GitHub, celular, TV, " +
            "notebook, busca, agentes ou " +
            "memória, mostra em tempo real o " +
            "que ela está pensando, buscando e " +
            "lendo; tocando em cada ação, abre " +
            "o detalhe guardado, sem segredo. " +
            "Quando acaba, fica a linha de " +
            "estado: Terminou, Parou por erro " +
            "com o motivo, ou Esperando sua " +
            "confirmação. JSON cru não " +
            "aparece, nem o antigo salvo. No " +
            "GitHub, ela lê arquivo grande por " +
            "partes, a busca devolve as linhas " +
            "achadas com contexto e número da " +
            "linha, e a recusa da proposta " +
            "mostra as linhas mais parecidas " +
            "para ela copiar o trecho certo. " +
            "Envio continua só com o seu Sim, " +
            "travas iguais."
    )
    Aviso(
        "Resgate do JSON de ação (v3.23.26)",
        "Na conversa por texto, a ação dela " +
            "vem como um JSON escrito pelo " +
            "modelo. Quando o modelo errava a " +
            "pontuação do fim, 1 aspa ou 1 chave " +
            "a mais ou a menos, a ação não " +
            "executava e o JSON cru aparecia na " +
            "conversa, igual na sua captura. " +
            "Agora o aplicativo lê o JSON com " +
            "tolerância, conserta só a pontuação " +
            "do fim sem inventar conteúdo e " +
            "executa a ação de verdade, com a " +
            "proposta e o Sim/Não como sempre. " +
            "Se mesmo assim não der, ela tenta " +
            "de novo sozinha 1 vez; falhando de " +
            "novo, aparece aviso claro, pede de " +
            "novo, e o erro entra no Não " +
            "consegui. JSON cru não aparece mais " +
            "na conversa, nem chegando ao vivo: " +
            "aparece o cartão de execução. Vale " +
            "para todas as ferramentas do texto, " +
            "agentes, notebook e TV; a chamada " +
            "não muda. E ela aprendeu a " +
            "diferença: aba, seção, tela ou " +
            "botão nas Configurações é mudança " +
            "no código da tela, arquivo .md novo " +
            "só quando você pedir arquivo ou " +
            "documento. Envio continua só com o " +
            "seu Sim, travas iguais."
    )
    Aviso(
        "Ela cria arquivo novo pelo GitHub (v3.23.25)",
        "Antes ela só corrigia arquivo que já " +
            "existia no repositório; criar um " +
            "arquivo novo, como o oi.md que você " +
            "testou, era bloqueado. Agora o " +
            "arquivo novo entra na mesma proposta " +
            "de correção, marcado como novo, e " +
            "você confere antes do Sim: aparece " +
            "Arquivo NOVO, o nome, quantos " +
            "caracteres e quantas linhas, com o " +
            "conteúdo inteiro embaixo, nada " +
            "resumido nem cortado. Limites: até 8 " +
            "alterações por proposta, no máximo 4 " +
            "arquivos novos, cada um até 20.000 " +
            "caracteres; acima disso ela quebra " +
            "em propostas menores. Se já existir " +
            "arquivo com o mesmo nome, a proposta " +
            "é recusada na hora e ela nunca " +
            "sobrescreve; se o arquivo aparecer " +
            "no GitHub depois da proposta, o " +
            "envio aborta sem enviar. Continua " +
            "bloqueado: .github/workflows, " +
            "segredo ou token no conteúdo, " +
            "arquivo vazio e apagar função. O " +
            "envio continua igual: só com o seu " +
            "Sim, 1 commit, a Actions compila e " +
            "publica."
    )
    Aviso(
        "Execuções ao vivo na conversa (v3.23.24)",
        "Do jeito que você pediu: enquanto ela " +
            "responde, embaixo dos 3 pontinhos ou " +
            "do texto chegando, aparece 1 cartão " +
            "com todos os processos dela, um " +
            "embaixo do outro. O que já fez fica " +
            "com sinal verde, o que está fazendo " +
            "gira com Fazendo, erro aparece na " +
            "hora com sinal vermelho e Não " +
            "consegui, e se parar esperando você " +
            "aparece Esperando sua confirmação, " +
            "sem girar. Entre uma ação e outra " +
            "aparece Pensando no próximo passo, " +
            "para não parecer que terminou nem " +
            "que travou. Quando termina tudo, o " +
            "cartão some e vira o Executou N " +
            "ações de sempre. Na chamada, a linha " +
            "do que ela está fazendo agora ganhou " +
            "a mesma rodinha girando. Nenhuma " +
            "função foi removida e nenhuma " +
            "ferramenta mudou de comportamento; " +
            "é só visualização."
    )
    Aviso(
        "Ela corrige o Chat pelo GitHub (v3.23.23)",
        "Lista 5, do jeito que você pediu: em " +
            "Configurações ganhou a seção GitHub, " +
            "logo depois de Provedores. Cole lá, " +
            "1 vez, o token com permissão só no " +
            "repositório Chat. Ele fica guardado " +
            "criptografado só neste aparelho, no " +
            "mesmo cofre das chaves de provedor, " +
            "nunca aparece na conversa e não " +
            "entra no backup. Com o token salvo, " +
            "ela lê o código, propõe a correção " +
            "mostrando o que muda e só envia " +
            "depois do seu Sim. A compilação roda " +
            "no GitHub Actions, que assina e " +
            "publica a versão para você testar; " +
            "ela avisa sucesso com a versão ou a " +
            "falha com o erro resumido. Ela nunca " +
            "mexe em .github/workflows nem apaga " +
            "função. Configurações ficou com 15 " +
            "seções; o resto continua igual."
    )
    Aviso(
        "Projetos e Documentos apagados (v3.23.22)",
        "Do jeito que você pediu: Projetos e " +
            "Documentos foram apagados de vez do " +
            "aplicativo, não só escondidos das " +
            "Configurações. As telas, as " +
            "ferramentas dela e os atalhos que " +
            "abriam essas telas saíram junto. A " +
            "Busca no histórico entrou aqui " +
            "dentro de Avisos, nas abas aí em " +
            "cima, do mesmo jeito que Não " +
            "consegui, Projetos futuros e " +
            "Comandos. A tela principal de " +
            "Configurações caiu de 17 para 14 " +
            "seções. Conversas, chaves, Cérebro " +
            "e o resto continuam iguais."
    )
    Aviso(
        "Configurações mais curta (v3.23.21)",
        "Do jeito que você pediu: Iniciativa e " +
            "Prompts prontos entraram na barra do " +
            "Cérebro, junto de Memória, Instruções, " +
            "Habilidades e Tom. Não consegui, " +
            "Projetos futuros e Comandos entraram " +
            "aqui dentro de Avisos, nas abas aí em " +
            "cima. A tela principal de " +
            "Configurações caiu de 22 para 17 " +
            "seções. Nada foi removido: cada uma " +
            "continua inteira, só mudou de lugar."
    )
    Aviso(
        "Ganho da chamada em 1,5 (v3.23.20)",
        "Teste pedido por você: no fone de " +
            "ouvido o volume ficou baixo, então o " +
            "ganho subiu de 1,0 para 1,5 na voz " +
            "ao vivo do Gemini, e ouvir mensagem " +
            "também ficou em 1,5. A voz do " +
            "aparelho já estava em 1,0, que é o " +
            "máximo que o Android aceita nela, " +
            "então nela quem manda continua sendo " +
            "só o botão do celular. Multiplicador " +
            "continua 1,0 e a chamada continua no " +
            "fone de ouvido."
    )
    Aviso(
        "Chamada no fone de ouvido, volume só no botão (v3.23.19)",
        "Teste pedido por você: a chamada sai " +
            "no fone de ouvido do aparelho, igual " +
            "ligação comum, sem alto-falante " +
            "forçado. Fone ou Bluetooth conectado " +
            "continua respeitado. Multiplicador e " +
            "ganho em 1,0 nos dois caminhos, sem " +
            "corte nenhum: o volume é só o botão " +
            "do celular."
    )
    Aviso(
        "Voz do aparelho na chamada mais baixa (v3.23.18)",
        "Quem fala na chamada comum é a voz " +
            "do aparelho, e ela baixou pela " +
            "metade: de 0,25 para 0,125. A voz " +
            "ao vivo do Gemini e ouvir mensagem " +
            "fora da chamada não mudaram, e o " +
            "botão do celular continua mandando."
    )
    Aviso(
        "Ganho da voz pela metade (v3.23.17)",
        "O ganho da voz baixou de 1,0 para 0,5 " +
            "nos dois caminhos: na chamada ao vivo " +
            "e fora dela, então ouvir mensagem " +
            "também ficou pela metade. O teto da " +
            "chamada continua 0,25 e o botão do " +
            "celular continua mandando."
    )
    Aviso(
        "Volume da chamada em 0,25 (v3.23.16)",
        "O teto do volume do aplicativo na " +
            "chamada baixou de 0,50 para 0,25, na " +
            "voz ao vivo do Gemini e na chamada " +
            "comum. O botão do celular continua " +
            "mandando, e ouvir mensagem fora da " +
            "chamada não mudou."
    )
    Aviso(
        "Volume da chamada em 0,50 (v3.23.15)",
        "O teto do volume do aplicativo na " +
            "chamada baixou de 0,70 para 0,50, na " +
            "voz ao vivo do Gemini e na chamada " +
            "comum. O botão do celular continua " +
            "mandando, e ouvir mensagem fora da " +
            "chamada não mudou."
    )
    Aviso(
        "Volume da chamada mais baixo (v3.23.14)",
        "A voz da chamada estava alta. O teto do " +
            "volume do aplicativo na chamada baixou " +
            "para 0,70, na voz ao vivo do Gemini e " +
            "na chamada comum. O botão do celular " +
            "continua mandando, e ouvir mensagem " +
            "fora da chamada não mudou."
    )
    Aviso(
        "Separação em módulos, etapa 8 (v3.23.13)",
        "Continuou a separação do código em partes " +
            "menores. Nesta etapa a barra lateral e " +
            "o menu saíram do arquivo principal para " +
            "um arquivo próprio. Nada muda no uso: " +
            "mesmas telas, mesmos botões. Se algo " +
            "parecer diferente, avise."
    )
    Aviso(
        "Separação em módulos, etapa 7 (v3.23.12)",
        "Continuou a separação do código em partes " +
            "menores. Nesta etapa a seção da TV, " +
            "dentro de Dispositivos, saiu do arquivo " +
            "principal para um arquivo próprio. " +
            "Nada muda no uso: mesmas telas, mesmos " +
            "botões. Se algo parecer diferente, avise."
    )
    Aviso(
        "Separação em módulos, etapa 6 (v3.23.11)",
        "Continuou a separação do código em partes " +
            "menores. Nesta etapa a seção do " +
            "Notebook, dentro de Dispositivos, saiu " +
            "do arquivo principal para um arquivo " +
            "próprio. Nada muda no uso: mesmas " +
            "telas, mesmos botões. Se algo parecer " +
            "diferente, avise."
    )
    Aviso(
        "Separação em módulos, etapa 5 (v3.23.10)",
        "Continuou a separação do código em partes " +
            "menores. Nesta etapa o que sobrou das " +
            "Configurações, o cartão de provedor e a " +
            "seção de controle do celular, saiu do " +
            "arquivo principal para um arquivo " +
            "próprio. Nada muda no uso: mesmas " +
            "telas, mesmos botões. Se algo parecer " +
            "diferente, avise."
    )
    Aviso(
        "Separação em módulos, etapa 4 (v3.23.9)",
        "Continuou a separação do código em partes " +
            "menores. Nesta etapa as seções de " +
            "Configurações Busca semântica, Prompts " +
            "prontos, Uso, Respostas, Backup e " +
            "restauração, Segurança, Voz e Ideias " +
            "futuras saíram do arquivo principal " +
            "para um arquivo próprio. Nada muda no " +
            "uso: mesmas telas, mesmos botões. Se " +
            "algo parecer diferente, avise."
    )
    Aviso(
        "Versões que expandem, com APK para baixar (v3.23.8)",
        "Na aba Versões aqui dos Avisos, cada " +
            "versão agora fica fechada mostrando só o " +
            "número dela. Tocando, ela expande e " +
            "mostra o que foi feito naquela versão e " +
            "o botão para baixar o APK dela; tocando " +
            "de novo, recolhe. Vale para todas as " +
            "versões da lista. A única sem APK para " +
            "baixar é a 1.5, que nunca teve arquivo " +
            "publicado: a 1.6 incluiu o restante dela. " +
            "Nada foi removido."
    )
    Aviso(
        "Conversa fluida, sem tirar função (v3.23.7)",
        "Comparando com as primeiras versões, o " +
            "balão de hoje monta muita coisa ao voltar " +
            "para a tela rolando. Agora o balão pronto " +
            "fica guardado (texto formatado, marca-" +
            "texto e procura de vídeo/link), digitar e " +
            "receber a resposta redesenham só o que " +
            "mudou, a resposta chegando não puxa mais a " +
            "tela se você rolar para cima no meio, e o " +
            "fundo do tema é desenhado uma vez e " +
            "guardado, com a animação pausada durante " +
            "a rolagem. Papel de parede também fica " +
            "reduzido e guardado. Seleção de texto, " +
            "marca-texto com cor, menu, citar " +
            "arrastando, reação, prévia de link e " +
            "vídeo e temas continuam iguais. Nada foi " +
            "removido."
    )
    Aviso(
        "Rolagem dos balões e aba de Versões (v3.23.6)",
        "A rolagem da conversa ficou leve: os balões " +
            "não ficam mais avisando onde estão a cada " +
            "quadro nem redesenhando todos de uma vez, " +
            "a lista de mensagens não é refeita à toa e " +
            "avatar e foto anexada são guardados " +
            "reduzidos em vez de decodificados de novo " +
            "ao rolar de volta. A seleção de texto e o " +
            "marca-texto com cor continuam iguais: " +
            "segurar, selecionar, Marcar e escolher a " +
            "cor. E aqui nos Avisos entrou a aba " +
            "Versões, com cada versão do aplicativo e " +
            "o que foi feito nela, da v1.1 até esta. " +
            "Nada foi removido."
    )
    Aviso(
        "Separação em módulos, etapa 3 (v3.23.5)",
        "Continuou a separação do código em partes " +
            "menores. Nesta etapa as seções de " +
            "Configurações Comandos, Comandos ativos, " +
            "Não consegui, Pasta de salvamento e " +
            "Atualizações saíram do arquivo principal " +
            "para um arquivo próprio. Nada muda no " +
            "uso: mesmas telas, mesmos botões. Se " +
            "algo parecer diferente, avise."
    )
    Aviso(
        "Separação em módulos, etapa 2 (v3.23.4)",
        "Continuou a separação do código em partes " +
            "menores. Nesta etapa os temas e a " +
            "aparência saíram do arquivo principal " +
            "para um arquivo próprio. Nada muda no " +
            "uso: mesmas telas, mesmos botões. Se " +
            "algo parecer diferente, avise."
    )
    Aviso(
        "Separação em módulos, etapa 1 (v3.23.3)",
        "Começou a separação do código em partes " +
            "menores, dos mais pequenos para os " +
            "maiores. Nesta etapa só a tela de Avisos " +
            "saiu do arquivo principal para um arquivo " +
            "próprio. Nada muda no uso: mesmas telas, " +
            "mesmos botões. Se algo parecer diferente, " +
            "avise."
    )
    Aviso(
        "Responder citando arrumado (v3.23.2)",
        "Arrastar a mensagem dela para o lado, " +
            "para qualquer lado, agora cita de " +
            "verdade: o bloquinho Respondendo a " +
            "aparece acima da caixa, a citação vai " +
            "junto dentro do seu balão quando você " +
            "envia e ela recebe a referência do que " +
            "você está respondendo. Vale digitando " +
            "na conversa e também digitando durante " +
            "a chamada, na voz ao vivo e na chamada " +
            "comum, onde a citação antes se perdia " +
            "no envio. Nada mais foi removido."
    )
    Aviso(
        "Sem chips de sugestão (v3.23.1)",
        "A fileira de chips acima do campo de " +
            "mensagem (Continua, Resume isso, Explica " +
            "mais simples e os de foco de pesquisa) " +
            "saiu, a seu pedido. A conversa fica limpa, " +
            "só com as mensagens e a caixa de digitar. " +
            "O foco de pesquisa continua existindo: é " +
            "só pedir falando ou escrevendo (só vídeos, " +
            "comparar preços, notícias) que ela ajusta. " +
            "Nada mais foi removido: conversa, chamada, " +
            "agentes, TV, celular, notebook, memória e " +
            "a opção Quem atende a chamada continuam."
    )
    Aviso(
        "Quem atende a chamada é escolha sua (v3.23.0)",
        "A voz ao vivo do Gemini voltou a atender a " +
            "chamada, agora como escolha sua, sem ficar " +
            "escondida: em Configurações, Voz, Quem " +
            "atende a chamada, você escolhe entre voz ao " +
            "vivo do Gemini (rápida, com a chave do " +
            "Gemini salva) e modelo escolhido (quem " +
            "atende é o provedor e o modelo da tela). O " +
            "padrão é a voz ao vivo do Gemini. A tela da " +
            "chamada mostra quem está atendendo de " +
            "verdade, mesmo com outro provedor no texto. " +
            "Sem chave do Gemini salva, quem atende é o " +
            "modelo escolhido e ela avisa o motivo. " +
            "Trocar a opção durante a chamada troca quem " +
            "atende mantendo a conversa e o modo. Nada " +
            "foi removido: instrução curta, espera você " +
            "terminar, desligar falando, histórico na " +
            "chamada, erro no Não consegui, volume no " +
            "seu botão, organizador pausando na chamada " +
            "e todos os controles continuam."
    )
    Aviso(
        "Organizador de tópicos arrumado (v3.22.1)",
        "O organizador de tópicos agora roda um por vez, " +
            "com estado guardado: perguntar \"já organizou?\" " +
            "só consulta e responde o estado real (rodando " +
            "desde quando, terminou, falhou e por quê, " +
            "quantas mensagens faltam), sem lançar a " +
            "organização de novo. Ele pausa durante a " +
            "chamada para não disputar o provedor com a " +
            "ligação e continua depois que você desliga. " +
            "Se falhar ou o modelo responder fora do " +
            "formato, o erro aparece na conversa e entra " +
            "no Não consegui, com espera antes de tentar " +
            "de novo em vez de redisparar a cada mensagem. " +
            "Quando termina, avisa na conversa. Na chamada " +
            "comum, limite do provedor (429) agora troca " +
            "automaticamente para o próximo provedor " +
            "pronto, igual à conversa por texto, com o " +
            "status mostrando quem está respondendo; cada " +
            "resposta tem teto de espera e o turno inteiro " +
            "tem teto de tempo, com o erro aparecendo com " +
            "a causa. Nada foi removido: tópicos, chamada, " +
            "celular, TV, notebook, pesquisa, memória, " +
            "agentes e modos continuam."
    )
    Aviso(
        "Chamada simplificada (v3.22.0)",
        "Quem atende a chamada agora é o provedor e o " +
            "modelo que você escolheu: Gemini escolhido usa " +
            "a voz ao vivo do Gemini; outro provedor atende " +
            "pelo reconhecedor do celular, com o modelo dele, " +
            "as ferramentas e a voz do aparelho, sem forçar " +
            "Gemini escondido. Trocar de provedor ou de modelo " +
            "ao vivo durante a chamada troca quem atende. A " +
            "instrução ficou curta e sem repetição, e só o " +
            "modelo interpreta: modos, pesquisa, mídia, " +
            "atualização, e-mail e catálogo de comandos " +
            "passaram a ser ferramentas dele, sem detector de " +
            "palavra executando em paralelo. Ela espera você " +
            "terminar de falar, sua fala inteira entra na " +
            "conversa sem duplicar, desligar falando é direto " +
            "sem confirmação extra, e a chamada recebe o " +
            "histórico recente da conversa aberta. Erro de " +
            "conexão, provedor, pesquisa ou voz aparece com a " +
            "causa real e entra no Não consegui com o detalhe. " +
            "O volume voltou ao nível normal, sem ganho " +
            "artificial nem volume forçado no máximo: quem " +
            "manda é o botão do celular. Interromper falando " +
            "normal ficou mais fácil, com proteção contra ela " +
            "se responder pelo eco. Nada do que já existia foi " +
            "removido: celular, TV, notebook, pesquisa, " +
            "memória, agentes, Equipe, grupos, modos e listas " +
            "4 e 6 continuam."
    )
    Aviso(
        "Avatar de cada agente, grupos e mais agentes (v3.21.0)",
        "Cada agente agora tem seu avatar: na Equipe, " +
            "na conversa com ele, no grupo e no seletor " +
            "de agentes. Eles nascem com os avatares da " +
            "galeria do Espaço dos Três Muses (Pikachu, " +
            "Agumon e evoluções, Suezo, Jibak, Inuyasha, " +
            "Appa, raposinha e dragão sombrio). Para " +
            "trocar, toque no lápis do agente: outro " +
            "pronto, imagem da galeria do celular ou " +
            "gerar pelo Pollinations (grátis, sem chave; " +
            "uma imagem por vez, ~45s entre elas, com " +
            "logozinha no canto). Você também pode pedir " +
            "pra ela gerar falando ou escrevendo. A " +
            "conversa com um agente abre igual à conversa " +
            "principal, com balões e avatar. Dá para criar " +
            "vários grupos seus de agentes, com nome e os " +
            "agentes que você quiser, cada grupo com sua " +
            "conversa; o grupo geral continua. Equipe, " +
            "Grupos e Tópicos agora ficam na barra " +
            "lateral, onde aparecem as conversas, fora " +
            "das Configurações. E entraram agentes para " +
            "cada coisa: Celular, TV, Notebook, Pesquisa, " +
            "Memória, Tópicos, Chamada, Arquivos e " +
            "Rotina, junto dos que já tinha (Conversa, " +
            "Código, Escrita, Análise e Estudos). Ela pode " +
            "chamar qualquer um deles na equipe e você " +
            "pode conversar direto com cada um. Os agentes " +
            "de Celular, TV, Notebook e Chamada orientam " +
            "e conferem; quem executa continua sendo a " +
            "assistente principal. Nada do que já existia " +
            "foi removido."
    )
    Aviso(
        "Iniciativa, Equipe, Tópicos e mais (v3.20.0)",
        "Lista 4 inteira: ela toma iniciativa em coisa " +
            "combinada e tarefa parada, trabalha em " +
            "segundo plano avisando quando termina e " +
            "entrega o resumo do dia na hora escolhida " +
            "(Configurações, Cérebro, Iniciativa). Tela Equipe " +
            "nova: conversa com cada agente e grupo com " +
            "todos, com as passagens da equipe. Ela " +
            "propõe guardar a sequência que acertou como " +
            "habilidade e corrigir a que falhou, só com " +
            "o seu Sim. Modelo certo pra cada tarefa e " +
            "pensar mais, sempre nos provedores " +
            "gratuitos. Pesquisa profunda com plano e " +
            "fontes numeradas. Projetos por assunto com " +
            "instruções e memória próprias. Plano " +
            "numerado antes de tarefa longa e refazer " +
            "daqui sem apagar a conversa original. " +
            "Memória aposenta o fato velho quando você " +
            "corrige, com desfazer no Cérebro. Permissão " +
            "livre, perguntar ou bloqueado por " +
            "ferramenta. Documentos editáveis com " +
            "versões. Câmera ao vivo na chamada: toque " +
            "na câmera, aponte pro ambiente e ela " +
            "enxerga, sem gravar. Conversa longa " +
            "compactada sem perder o fio. Pesquisa por " +
            "tipo e próximos passos tocáveis. Ela busca " +
            "nas conversas antigas respondendo com data. " +
            "E a aba Tópicos: um agente organizador em " +
            "segundo plano guarda cada mensagem por " +
            "assunto e subassunto, sempre em ordem. " +
            "Nada do que já existia foi removido."
    )
    Aviso(
        "Equipe de agentes e criar agente falando (v3.19.0)",
        "Ela agora trabalha com uma equipe de agentes: " +
            "quando uma parte da tarefa pede outra " +
            "especialidade (revisar um código, escrever " +
            "um texto, analisar, estudar), ela mesma " +
            "chama o agente certo, sem você trocar de " +
            "agente na mão, junta o que voltou e conta " +
            "qual agente chamou. A passagem entre eles " +
            "fica registrada nos passos da conversa e " +
            "na tela do que ela está fazendo, com o " +
            "pedido e o que voltou, para você conferir. " +
            "Vale na conversa por texto e na chamada, " +
            "ao vivo e comum. O agente chamado só pensa " +
            "e responde: não controla celular, notebook " +
            "nem TV, não pesquisa na internet e não " +
            "chama outro agente; quem executa continua " +
            "sendo ela, e ação sensível continua " +
            "precisando da sua confirmação. No máximo " +
            "4 chamadas de agente por tarefa, para não " +
            "estourar a cota dos provedores gratuitos. " +
            "E dá para criar agente falando: descreva " +
            "numa frase o que ele faz (na chamada ou " +
            "por texto), ela monta nome, descrição e " +
            "instruções, você confere e só salva com o " +
            "seu Sim. O agente novo aparece junto dos " +
            "outros, pode ser escolhido no seletor e " +
            "chamado pela equipe, fica guardado entre " +
            "aberturas do aplicativo e pode ser editado " +
            "ou apagado em Cérebro, aba Agentes, onde " +
            "também dá para criar na mão. Nome igual ao " +
            "de agente existente nunca sobrescreve sem " +
            "avisar e confirmar, e senha, código ou PIN " +
            "nunca entram nas instruções. Nada do que " +
            "já existia foi removido: agentes atuais, " +
            "seletor manual, Habilidades e Cérebro " +
            "continuam como estavam."
    )
    Aviso(
        "Ela desliga a chamada e sua fala aparece (v3.18.1)",
        "Correções: ela volta a encerrar a própria " +
            "chamada quando você pede para desligar ou " +
            "se despede com o assunto acabado, inclusive " +
            "em segundo plano, sem precisar abrir o " +
            "aplicativo. E o que você fala na chamada " +
            "volta a aparecer na conversa do Chat, " +
            "antes da resposta dela. Nada do que já " +
            "existia foi removido."
    )
    Aviso(
        "Ela aprende, entende melhor e fala mais alto (v3.18.0)",
        "Ela agora guarda aprendizados das conversas " +
            "num diário no Cérebro, na aba Aprendizados: " +
            "quando você corrige, ensina um jeito, diz " +
            "uma preferência ou uma ação falha e ela " +
            "descobre o jeito certo, ela anota com data, " +
            "avisa rapidinho que anotou e lê o diário " +
            "antes da próxima conversa ou chamada, " +
            "conferindo o que já aprendeu antes de agir. " +
            "Na aba Aprendizados você vê, edita e apaga " +
            "cada anotação; senha, código e PIN nunca " +
            "são guardados. Na chamada, ela foi " +
            "instruída a entender a frase inteira e " +
            "associar ao contexto antes de executar, sem " +
            "confundir escrever na TV com ver a tela da " +
            "TV, e a conferir o resultado antes de dizer " +
            "que fez. A busca no YouTube da TV foi " +
            "corrigida: ela abre a busca, limpa o termo " +
            "anterior, digita, confere o que entrou e " +
            "confirma com Enter, sem apertar OK no " +
            "teclado da TV. E o volume da voz dela na " +
            "chamada voltou alto, com a proteção contra " +
            "eco e autorresposta mantida."
    )
    Aviso(
        "Controle de TV em tela cheia e Dispositivos (v3.17.0)",
        "O controle da TV agora abre em tela cheia, " +
            "mais estreito e compacto, cabendo inteiro " +
            "numa tela só, sem rolar: ao abrir, você vê " +
            "só o controle. O botão de menu dele abre " +
            "as opções de sempre (procurar, parear, " +
            "testar, desconectar, revogar, diagnóstico " +
            "e ajuda) por cima da parte de baixo, e lá " +
            "também fica o Voltar. Nas Configurações, " +
            "Controlar o celular, Notebook e TV agora " +
            "ficam juntos na aba Dispositivos. O " +
            "direcional flutuante da chamada ficou " +
            "fluido: segurar empurrado anda contínuo, " +
            "sem precisar empurrar várias vezes, e tem " +
            "opção clara de esconder e de fazer ele " +
            "voltar a aparecer na mesma chamada. Na " +
            "tela do que ela está fazendo entrou o " +
            "painel da TV com o estado dela (ligada, " +
            "aplicativo, volume, entrada), atualizado " +
            "enquanto a tela estiver aberta; a TV não " +
            "entrega imagem, então ali é estado, não " +
            "prévia. Controlando a TV, ela confere o " +
            "estado antes e depois de cada comando, " +
            "espera a TV responder entre os passos, " +
            "reconecta e tenta acordar a TV sozinha " +
            "sem parear de novo, digita o texto direto " +
            "na busca da TV (nunca senhas, códigos ou " +
            "PIN) e faz atalhos em sequência só, como " +
            "ligar, abrir o aplicativo, esperar, buscar " +
            "e dar play numa chamada só."
    )
    Aviso(
        "Ela controla a TV na chamada + controle remoto (v3.16.4)",
        "Corrigido o motivo de ela reconhecer a TV " +
            "ligada mas dizer que não controlava: as " +
            "ferramentas da TV existiam, mas não eram " +
            "executadas na chamada. Agora pedido " +
            "explícito na chamada ou na conversa " +
            "(abrir YouTube na TV, volume, pausar, " +
            "setinhas, ligar/desligar) ela executa de " +
            "verdade. E a página Configurações, TV " +
            "ganhou um controle remoto compacto: " +
            "ligar/desligar, setinhas com OK no meio, " +
            "voltar, home, menu, play/pause, volume, " +
            "mudo, canal, YouTube/Netflix/Prime/" +
            "Globoplay e entradas HDMI. O pareamento " +
            "que já funcionou continua valendo, sem " +
            "parear de novo."
    )
    Aviso(
        "TV do jeito do teclado (v3.16.3)",
        "A conexão com a TV foi refeita seguindo o " +
            "teclado que já conecta nela: descoberta " +
            "com a trava de rede, identidade própria " +
            "guardada em arquivo e a ordem certa das " +
            "mensagens de pareamento, que era o que " +
            "faltava para o código aparecer. Como a " +
            "identidade mudou, pareie de novo uma vez: " +
            "TV ligada no mesmo Wi-Fi, Configurações, " +
            "TV, Procurar, toque na sua TV, Parear e " +
            "digite o código de 6 caracteres que ela " +
            "mostrar. Depois disso ela controla volume, " +
            "setinhas, aplicativos e ligar/desligar. " +
            "A rota Philips continua como reserva e o " +
            "Copiar diagnóstico continua sem código " +
            "nem PIN."
    )
    Aviso(
        "TV Philips: duas rotas de pareamento (v3.16.2)",
        "No reteste a TV foi achada, mas o código do " +
            "Google não apareceu. Agora o Parear tenta " +
            "o Google TV do jeito certo, passo a passo, " +
            "e se a TV não responder por ali tenta a " +
            "Philips (JointSpace) sozinho: a TV mostra " +
            "um PIN, você digita no aplicativo e fica " +
            "pareada pela rota que funcionar. Volume, " +
            "setinhas, aplicativos, entrada HDMI e " +
            "ligar/desligar usam a rota pareada. O " +
            "texto de ajuda da página TV não mostra " +
            "mais barra-ene, os botões ficaram " +
            "compactos e há um botão Copiar " +
            "diagnóstico (portas e resultados, sem " +
            "código nem PIN) para mandar ao Trevor se " +
            "ainda falhar."
    )
    Aviso(
        "Pareamento da TV corrigido (v3.16.1)",
        "No primeiro teste a TV foi achada na rede, " +
            "mas o pareamento falhava com um erro " +
            "técnico gigante na tela. A causa era a " +
            "forma de assinar a conexão segura com a " +
            "TV; agora a conexão usa o modo que a TV " +
            "espera, o erro (se acontecer) é curto e " +
            "em português, e os botões da página TV " +
            "ficaram compactos. Para parear: TV ligada " +
            "no mesmo Wi-Fi, Configurações, TV, " +
            "Procurar TV na rede, escolha a sua, " +
            "Parear e digite o código de 6 caracteres " +
            "que a TV mostrar."
    )
    Aviso(
        "TV, direcional, confirmação e voz normal (v3.16)",
        "Na tela do que ela está fazendo, a prévia do " +
            "Celular ficou alta em retrato, sem espremer, " +
            "dá para ver direito; o toque curto do " +
            "touchpad do notebook (e da prévia e da tela " +
            "cheia) agora clica onde o cursor está. " +
            "Conversa não é comando: falar a palavra " +
            "pesquisa no papo não executa nada, só pedido " +
            "de verdade. E a regra de confirmar antes de " +
            "pesquisar vale de verdade no aplicativo: " +
            "antes de qualquer pesquisa aparece Sim/Não " +
            "na tela (também dá para falar sim/não), e " +
            "só pesquisa depois do Sim; a chavinha " +
            "\"Confirmar antes de pesquisar\" fica em " +
            "Comandos ativos. A mãozinha ficou mais " +
            "bonita, menor, com contorno, sombra e cor " +
            "do tema, e se mexe fluida na tela, sem " +
            "travar. Na chamada aparece um direcional " +
            "flutuante redondo, tipo jogo: empurrar move " +
            "a mãozinha dela, tocar clica onde ela está, " +
            "arrastar pela borda move a janelinha e " +
            "segurar esconde; desliga em Comandos ativos, " +
            "em \"Direcional flutuante\" (precisa da " +
            "permissão de exibir sobre outros " +
            "aplicativos). Ela agora controla sua TV " +
            "Philips com sistema do Google na rede " +
            "local: pareie uma vez em Configurações, " +
            "TV, com o código que a TV mostra, e peça " +
            "na conversa ou na chamada para ligar/" +
            "desligar, volume, setinhas/OK, abrir o " +
            "YouTube e trocar de entrada; só rede " +
            "local, e se a TV estiver em descanso " +
            "profundo ela pode não acordar pelo " +
            "aplicativo. A voz da chamada voltou ao " +
            "volume normal, mantendo a correção de eco. " +
            "Fechar aplicativo agora é direto em " +
            "segundo plano, sem abrir a tela dele (o " +
            "Android não deixa forçar parada de outro " +
            "aplicativo; se só der para tirar dos " +
            "recentes, ela diz). Ela desliga a própria " +
            "chamada quando você pedir ou o assunto " +
            "acabar, e ao começar a chamada ela fala " +
            "\"oi, pode falar\"."
    )
    Aviso(
        "Sem se autorresponder, sem números e cursor do tema (v3.15)",
        "Na chamada ela não se autorresponde mais: a " +
            "voz dela sai em modo de comunicação com " +
            "cancelador de eco, o microfone fica " +
            "atenuado enquanto ela fala e o que volta " +
            "igual ao que ela acabou de falar é tratado " +
            "como eco, não como você — vale na chamada " +
            "ao vivo e na comum. Os números sobre os " +
            "botões da tela ficam desativados por " +
            "padrão: é só visual para você, ela continua " +
            "tocando normalmente; se quiser ver, ligue " +
            "\"Números na tela\" em Configurações, em " +
            "Comandos ativos. Na tela do que ela está " +
            "fazendo, a parte Celular captura a tela " +
            "atual ao abrir e mostra a idade do quadro " +
            "(agora, há tantos segundos ou última " +
            "captura), sem mostrar tela velha como se " +
            "fosse a atual. E o cursor acompanha o tema " +
            "de verdade, cor e detalhe de cada tema, " +
            "mãozinha no celular e setinha no notebook, " +
            "mudando na hora ao trocar de tema."
    )
    Aviso(
        "Correções e uso compartilhado (v3.14)",
        "O efeito ao tocar não quebra mais os botões: ele " +
            "é só desenho por cima, sem roubar o toque — " +
            "botão, rolagem, seleção e digitar funcionam " +
            "com ele ligado. Na tela do que ela está " +
            "fazendo agora aparece TUDO que ela executa, " +
            "em tempo real e no lado certo (Obsidian, " +
            "celular e internet pelo aparelho na parte " +
            "Celular; só o notebook na parte Notebook), " +
            "mostrando o que ela está fazendo e como ela " +
            "viu a informação: por exemplo, \"Lendo a " +
            "nota X — veio da nota X, da sua pasta do " +
            "Obsidian\", e tocando no passo abre o trecho " +
            "lido, o site, a tela ou a saída do comando. " +
            "Pedindo \"atualiza o aplicativo\" (ou o " +
            "telefone, nesse sentido) no texto ou falando, " +
            "ela usa a atualização do próprio Chat até o " +
            "fim: verifica, baixa, confere e abre a " +
            "instalação para você só confirmar, dizendo a " +
            "versão; se já estiver atualizado, ela diz a " +
            "versão. Ela também não leva você só até o " +
            "caminho: executa até o fim e confere. E tocar " +
            "na tela não pausa mais ela: vocês usam o " +
            "espaço juntos, ela se adapta ao que você " +
            "mexeu e continua, sem atrapalhar — só " +
            "\"espere\"/\"para!\" curto para na hora. No " +
            "modo ensinar, seu toque continua avançando " +
            "o passo. O cursor ficou menor: mãozinha no " +
            "celular e setinha no notebook, com cor e " +
            "detalhe de cada tema; na prévia do celular " +
            "e do notebook (e na tela cheia), toque curto " +
            "clica onde você tocou, e o touchpad clica " +
            "onde o cursor está."
    )
    Aviso(
        "Mais 10 temas e funções dos temas (v3.13)",
        "Em Configurações, Personalização, Temas, " +
            "entraram mais 10 temas: Aquário, Vulcão, " +
            "Candy, Cowboy, Pirata, Robô, Fada, Egito, " +
            "Grafite e Outono — 37 temas no total, sem " +
            "tirar nenhum. E os temas ganharam funções, " +
            "valendo para TODOS eles, os novos e os que " +
            "já tinha: fundo animado, som do tema ao " +
            "enviar e receber, efeito ao tocar e troca " +
            "automática dia/noite com os horários que " +
            "você escolher (chavinhas no fim da página " +
            "Temas; som e animação vêm desligados, você " +
            "liga se quiser, e o som respeita o modo " +
            "silencioso e nunca toca durante a chamada). " +
            "Cada tema tem seu formato de balão (HQ no " +
            "Quadrinhos, quadrado no Terminal, folha no " +
            "Natureza viva...), o cursor dela e os ícones " +
            "combinam com o tema. Nos três pontinhos de " +
            "uma conversa dá para escolher um tema só " +
            "para ela, sem mudar o geral. E dá para " +
            "criar seu tema (cores, fonte e desenho, com " +
            "nome, podendo editar e apagar) ou criar um " +
            "tema das cores de uma foto — a foto não sai " +
            "do aparelho. O tema que você já estava " +
            "usando continua o mesmo."
    )
    Aviso(
        "Mais 10 temas novos (v3.12)",
        "Em Configurações, Personalização, Temas, " +
            "entraram mais 10 temas, além dos 17 que já " +
            "tinha: Matrix (chuva de códigos verdes no " +
            "preto), Cinema (preto e vermelho), Japão " +
            "(branco, vermelho e cerejeira), Deserto " +
            "(areia e terracota), Gelo (branco azulado), " +
            "Café (café com leite e chocolate), Chuva " +
            "(cinza azulado com gotas na janela), " +
            "Quadrinhos (cores fortes com contorno preto " +
            "de HQ), Anos 80 (grade neon e sol listrado) " +
            "e Natureza viva (folhas e flores nas bordas). " +
            "Cada um muda o aplicativo inteiro na hora, " +
            "sem fechar, e fica guardado. O tema que você " +
            "já estava usando continua o mesmo."
    )
    Aviso(
        "12 temas novos (v3.11)",
        "Em Configurações, Personalização, Temas, " +
            "entraram 12 temas novos, além dos de antes " +
            "(preto, branco, azul, verde e roxo escuros " +
            "continuam): Terminal (verde no preto, letra " +
            "de tela de comando), Antigo (creme papel, " +
            "letra elegante, verde escuro e coral), Papel " +
            "(caderno pautado, letra de mão), Neon (preto " +
            "com rosa e ciano brilhando), Preto e ouro, " +
            "Oceano, Floresta, Pôr do sol, Game retrô " +
            "(quadrado, cores de fliperama), Biblioteca " +
            "(couro e dourado velho), Espaço (estrelas) " +
            "e Vidro (fosco translúcido). Cada um muda o " +
            "aplicativo inteiro na hora, sem fechar, e " +
            "fica guardado ao fechar, abrir e atualizar. " +
            "A cor de destaque e o papel de parede que " +
            "você escolheu continuam valendo por cima."
    )
    Aviso(
        "Celular e notebook na mesma tela (v3.10)",
        "A tela do que ela está fazendo agora é dividida: " +
            "em cima o celular e embaixo o notebook, cada " +
            "um com a tela, os passos daquele aparelho e um " +
            "touchpad discreto do lado para você controlar " +
            "o cursor com o dedo (arrastar move, tocar " +
            "clica). No notebook o cursor aparece como uma " +
            "seta grande por cima da imagem, e dá para " +
            "arrastar direto na imagem também. O botão no " +
            "canto de cada tela abre em tela cheia na " +
            "horizontal. E ela agora ENXERGA a tela do " +
            "notebook de verdade: a captura entra na visão " +
            "dela, então ela acha o item, move o cursor, " +
            "clica e confere sozinha, sem você precisar " +
            "guiar. Se o modelo escolhido não aceitar " +
            "imagem, ela avisa curto que está sem enxergar. " +
            "Para a seta acompanhar o cursor real do " +
            "notebook, baixe o chat-notebook.zip novo desta " +
            "versão e rode o programinha atualizado lá."
    )
    Aviso(
        "Tela do que ela está fazendo (v3.9)",
        "Tocando na bolinha, dentro ou fora do " +
            "aplicativo, abre uma tela mostrando o que " +
            "ela está fazendo agora, os passos que ela " +
            "já fez na sequência, onde o cursor está e " +
            "o botão de desligar. Se o notebook estiver " +
            "conectado, a tela dele aparece ali também, " +
            "atualizando sozinha. O X ou o voltar fecha " +
            "essa tela e volta para onde você estava, " +
            "sem encerrar a chamada. O telefone do topo " +
            "continua abrindo o painel mínimo de antes. " +
            "O endereço do notebook agora aceita ser " +
            "digitado com http:// e a porta junto, e a " +
            "bolinha fica inteira dentro da tela, sem " +
            "cortar na borda."
    )
    Aviso(
        "Cursor sempre ativo, sincronização e notebook (v3.8)",
        "Durante a chamada, o cursor dela fica sempre " +
            "visível na tela, deslizando até onde ela está " +
            "mexendo, para você acompanhar; dá para pedir " +
            "para ela movimentar/apontar o cursor sem tocar. " +
            "Ele some quando a chamada termina e pode ser " +
            "desligado em Configurações, em Comandos ativos " +
            "(Cursor dela sempre visível). Trocou Modelos, " +
            "Agentes ou Cérebro no meio da chamada, vale " +
            "dentro dela na hora, sem desligar e ligar de " +
            "novo: ela relê a nota do agente novo e responde " +
            "com a seleção atual. E agora ela conecta no " +
            "seu notebook: em Configurações, em Notebook, " +
            "você coloca o endereço e o código do " +
            "programinha aberto lá e aceita no notebook uma " +
            "vez; depois ela pode usar o terminal, instalar " +
            "programas, mexer em arquivos, mouse e teclado " +
            "e mostrar a tela do notebook na conversa, " +
            "pedindo seu sim antes de apagar, formatar, " +
            "desligar ou desinstalar. Só no mesmo Wi-Fi, e " +
            "dá para desconectar ou revogar quando quiser."
    )
    Aviso(
        "Chamada sem barra, só a bolinha (v3.7)",
        "Durante a chamada não tem mais barra ocupando a " +
            "conversa: fica só a bolinha com o ícone do " +
            "aplicativo, igual à janela flutuante. Você pode " +
            "arrastar a bolinha para cima, para baixo e para " +
            "os lados, dentro e fora do aplicativo, e ela " +
            "fica onde você soltar, inteira na tela, sem " +
            "ficar cortada na borda. Dá para mexer no " +
            "aplicativo normalmente enquanto ela está ali. " +
            "Tocando na bolinha (ou no telefone do topo) abre " +
            "um painel mínimo com status, modelo, links e o " +
            "botão de desligar; o X fecha o painel e volta " +
            "só a bolinha. Arrastar a bolinha para baixo, " +
            "fora do aplicativo, também encerra. E ela sabe " +
            "que tem acesso à pasta escolhida do Obsidian " +
            "pelo aplicativo: perguntando da pasta ou de uma " +
            "nota, ela lista e lê as notas (Agentes, " +
            "Habilidades, Conversas IA) e responde com o que " +
            "está escrito, sem dizer que não tem permissão."
    )
    Aviso(
        "Uma coisa só: conversa e chamada juntas (v3.6)",
        "A chamada agora vive na própria conversa: o telefone " +
            "continua onde estava, e ao ligar você continua vendo " +
            "e usando a conversa — pode escrever no meio da " +
            "chamada e falar no meio da conversa, sem trocar de " +
            "tela. O que ela executa aparece na conversa como " +
            "\"Executou N ações\", recolhido, abrindo para ver. " +
            "Quando ela pergunta algo, aparecem botões Sim/Não " +
            "além de responder falando; confirmação sensível " +
            "continua conferida pelo aplicativo, uma vez só. " +
            "A bolinha flutuante fica livre: arraste para " +
            "qualquer lado, em qualquer tela, e ela lembra onde " +
            "você deixou; tocar volta para a conversa e " +
            "arrastar para baixo encerra. Dá para reagir com " +
            "coração nas mensagens (três pontinhos). Se ela " +
            "terminar algo ou der erro com o aplicativo em " +
            "segundo plano, ela te avisa por notificação — " +
            "silenciosa nos modos quieta/vídeo/espera. Fechar e " +
            "reabrir volta para a mesma conversa; uma chamada " +
            "que estava aberta não sobrevive ao fechamento do " +
            "aplicativo, e o app diz isso em vez de fingir. " +
            "Nada do que já existia foi removido. A chamada " +
            "(ao vivo e comum) tem o mesmo acesso às pastas do " +
            "Obsidian: ao ligar, ela relê as notas das " +
            "subpastas Agentes e Habilidades da pasta escolhida " +
            "— nome do arquivo é o nome, conteúdo atual da nota " +
            "é a instrução do agente selecionado e das " +
            "habilidades ativas."
    )
    Aviso(
        "Suas chaves de API",
        "Suas chaves ficam criptografadas só neste aparelho. Elas nunca são " +
            "enviadas para nenhum servidor além do próprio provedor escolhido, " +
            "e não ficam no código do aplicativo."
    )
    Aviso(
        "Pasta de trabalho (botão + → Pasta)",
        "A IA lê o material da pasta anexada e pode salvar arquivos gerados " +
            "ali dentro (opção \"Salvar na pasta\" nos três pontinhos da " +
            "resposta). Dá para anexar várias pastas na mesma conversa."
    )
    Aviso(
        "Salvar conversas numa pasta",
        "Ligado, cada conversa vira uma nota .md na subpasta \"Conversas IA\" " +
            "(uma por conversa, com resumo, propriedades e tag #conversa-ia), " +
            "atualizada a cada mensagem — funciona com o cofre do Obsidian ou " +
            "qualquer pasta, e a IA lê a pasta como contexto. Apagar a conversa " +
            "no app apaga a nota junto. Desligar só para de salvar; as notas ficam."
    )
    Aviso(
        "Agentes e Habilidades por notas",
        "Crie notas .md na subpasta \"Agentes\" da pasta escolhida: cada nota " +
            "vira um agente no seletor (o nome do arquivo é o nome do agente e " +
            "o conteúdo é a instrução). Na subpasta \"Habilidades\", cada nota " +
            "vira uma habilidade do Cérebro, que você liga e desliga — pode " +
            "ligar várias de uma vez."
    )
    Aviso(
        "Conversa temporária",
        "O ícone de relógio no topo liga a conversa temporária: ela não é " +
            "salva no histórico nem na pasta. Toque de novo para desligar."
    )
    Aviso(
        "Busca na internet",
        "Fica dentro do botão + (\"Busca na internet\") e vale para qualquer " +
            "provedor e modelo. Ligada, aparece um globinho pequeno ao lado " +
            "do nome do modelo. A lista de fontes só aparece se você pedir. " +
            "Na chamada de voz, pedir falando para pesquisar também " +
            "funciona e os links aparecem na conversa."
    )
    Aviso(
        "Backup",
        "O arquivo de backup contém suas chaves de API. Guarde num lugar " +
            "seguro e não compartilhe com ninguém. Restaurar substitui as " +
            "conversas e preferências atuais pelas do arquivo."
    )
    Aviso(
        "Marca-texto",
        "Selecione um trecho da mensagem, toque em \"Marcar\" e escolha a cor. " +
            "A marcação fica salva até você desmarcar (selecionar o trecho de " +
            "novo → Marcar → Desmarcar) e aparece como ==destaque== na nota da pasta."
    )
    Aviso(
        "Voz e ditado pelo microfone",
        "Em Configurações → Voz você escolhe a voz do Gemini para ouvir " +
            "as mensagens e para a chamada de voz; sem chave do Gemini, o " +
            "app usa a voz do aparelho. O microfone da caixa de digitar " +
            "agora é ditado: ele converte o que você fala em palavra " +
            "escrita na caixa de digitar, para você revisar e enviar — " +
            "não aparece áudio na conversa. Para transcrever, o app usa " +
            "a chave salva do Gemini ou a da Groq; sem nenhuma das duas, " +
            "usa o reconhecimento de voz do aparelho. Mensagens de voz " +
            "antigas, de antes desta mudança, continuam na conversa " +
            "tocando normalmente, e o arquivo de backup não inclui os " +
            "áudios delas."
    )
    Aviso(
        "Projetos futuros",
        "Em Configurações → Avisos → Projetos futuros ficam guardadas as " +
            "ideias para os três pontinhos das mensagens (compartilhar, " +
            "traduzir, resumir, explicar, continuar escrevendo, fixar " +
            "mensagem, salvar como prompt e adicionar à memória), para " +
            "fazer depois."
    )
    Aviso(
        "Provedores gratuitos sem cartão",
        "A lista de Provedores só tem gratuitos de verdade, sem cartão " +
            "de crédito e sem assinatura. Com chave gratuita: Google " +
            "Gemini (AI Studio), NVIDIA, Cloudflare, Groq, OpenRouter " +
            "(modelos :free), Zhipu/GLM na z.ai (modelos Flash, chave " +
            "Standard), Requesty e Routeway (200 pedidos/dia nos " +
            "modelos gratuitos). Em cada cartão há o link de onde pegar " +
            "a chave. OpenAI, Cohere, ModelScope, LLM7.io, SambaNova e " +
            "OpenCode saíram da lista porque pediam assinatura/cartão " +
            "ou só funcionavam dentro do próprio serviço. O llama.cpp " +
            "também saiu, a seu pedido, depois de testado."
    )
    Aviso(
        "Provedores sem chave",
        "Kilo, Pollinations e OVHcloud funcionam sem chave e sem " +
            "conta: é só tocar em \"Usar este\", escolher o modelo e " +
            "conversar. Os limites são por aparelho/internet (Kilo: " +
            "cerca de 200 pedidos/hora; Pollinations: cerca de 100 " +
            "respostas/dia com pausa entre elas; OVHcloud: cerca de 2 " +
            "pedidos/minuto por modelo) e os catálogos gratuitos mudam " +
            "com frequência."
    )
    Aviso(
        "Gateways gratuitos e seus dados",
        "Nos provedores gratuitos de gateway (Kilo, Requesty, " +
            "Routeway, Pollinations, OVHcloud e os modelos :free em " +
            "geral), o serviço pode registrar as conversas e usar os " +
            "prompts para treinamento em troca do acesso gratuito. Não " +
            "mande senhas, dados bancários nem informações sensíveis " +
            "por esses provedores."
    )
    Aviso(
        "Links na chamada de voz",
        "Na chamada (ao vivo ou comum), peça falando para pesquisar " +
            "algo, procurar um vídeo ou mandar um link: o aplicativo " +
            "pesquisa na internet e mostra os links na tela da " +
            "chamada e na conversa igual ao chat (vídeo do YouTube " +
            "vira player no tamanho do YouTube e site vira cartão " +
            "de prévia) e a IA responde falando sobre o que achou, " +
            "sem ler os endereços em voz alta. Na tela da chamada, o " +
            "botão de desligar fica em cima, no canto onde fica o " +
            "botão de chamar, e os modelos da voz ao vivo ficam num " +
            "seletor compacto embaixo. Vídeo do YouTube toca no " +
            "player ocupando a largura inteira da tela; vídeo que o " +
            "dono bloqueou para tocar fora do YouTube (comum no " +
            "YouTube Music) é evitado na pesquisa e, se só houver " +
            "ele, aparece uma vez só com o botão de abrir no YouTube."
    )
    Aviso(
        "Novo ícone do aplicativo (v2.7)",
        "O ícone do Chat agora é o balãozinho branco de conversa " +
            "com olhinhos e sorrisinho no fundo preto. Ele aparece " +
            "na tela inicial, na gaveta de aplicativos e na " +
            "bolinha flutuante da chamada."
    )
    Aviso(
        "Bolinha flutuante da chamada (v2.7)",
        "Ao sair do aplicativo durante a chamada, aparece uma " +
            "bolinha pequena e redonda com o ícone do Chat por cima " +
            "dos outros aplicativos, no lugar da janelinha " +
            "quadrada. Toque nela para voltar para a chamada, " +
            "arraste para mover para o canto que quiser e arraste " +
            "para baixo até o X vermelho para encerrar sem abrir o " +
            "aplicativo (segurar a bolinha também mostra o X). O " +
            "anel em volta mostra, sem texto: verde ouvindo, azul " +
            "falando e laranja controlando o celular. Para a " +
            "bolinha aparecer, libere \"exibir sobre outros " +
            "aplicativos\" em Configurações → Controlar o celular, " +
            "no botão \"Liberar a bolinha flutuante\". Sem essa " +
            "permissão, a chamada usa a janelinha quadrada de " +
            "antes. A notificação da chamada continua com o botão " +
            "Encerrar."
    )
    Aviso(
        "Navegação completa e autorrolagem (v2.7)",
        "Na chamada, com o controle ligado, dá para pedir: abrir " +
            "configurações rápidas, trocar de aplicativo, fechar o " +
            "aplicativo, rolar para cima, baixo, esquerda e " +
            "direita com distância, arrastar item, dar zoom com " +
            "pinça, apagar texto, selecionar tudo, copiar, colar e " +
            "cortar, abrir links e voltar, e \"volta para a " +
            "chamada\". Autorrolagem lenta: peça \"rola " +
            "devagarzinho\", \"mais devagar\", \"mais rápido\", " +
            "\"para!\" ou \"espere\" para pausar, \"rola até " +
            "aparecer\" tal texto, \"volta ao topo\", \"vai até o " +
            "fim\" e \"modo leitura\" (rola devagar lendo em voz " +
            "alta, sem repetir). Tocar na tela não pausa ela " +
            "(uso compartilhado desde a v3.14). Formulário é preenchido campo por campo, " +
            "conferindo antes de enviar. Dá para tirar captura da " +
            "tela falando (a imagem aparece na conversa; se o " +
            "aplicativo bloquear a captura, ela avisa) e bloquear " +
            "a tela falando. Se algo não der numa tela, ela diz e " +
            "oferece outro jeito."
    )
    Aviso(
        "Ela espera você concluir e é mais direta (v2.7)",
        "Na chamada, ela espera você terminar o raciocínio antes " +
            "de responder, sem interromper numa pausa curta no " +
            "meio da frase. Se você disser \"espere\", ela para de " +
            "falar na hora e aguarda quieta até você continuar, " +
            "sem retomar sozinha. As respostas ficaram mais curtas " +
            "e diretas; peça \"explica\" se quiser detalhe. As " +
            "confirmações de segurança continuam (pagar, apagar, " +
            "enviar e fechar aplicativo só depois do seu sim)."
    )
    Aviso(
        "Atalhos prontos para pedir falando (v2.7)",
        "Na chamada, pode pedir direto, que ela pede só o que " +
            "faltar: mandar mensagem no WhatsApp ditando (confirma " +
            "antes de enviar); pesquisar e abrir vídeo, música ou " +
            "notícia e deixar tocando; ler artigo ou página com " +
            "autorrolagem lenta (\"modo leitura\"); abrir " +
            "configurações e mudar brilho, Wi-Fi, Bluetooth e modo " +
            "avião (confirma antes de desligar conexão ou ligar o " +
            "modo avião); criar alarme, lembrete e anotação; abrir " +
            "a câmera, tirar foto, abrir a galeria e mostrar foto; " +
            "pesquisar endereço e abrir no mapa com rota; comparar " +
            "preço em aplicativo de compra, sem finalizar compra; " +
            "fechar os aplicativos abertos e limpar as " +
            "notificações (confirma antes); traduzir o texto da " +
            "tela e ler em voz alta."
    )
    Aviso(
        "Só a bolinha, sem janela quadrada junto (v2.8)",
        "Com a bolinha liberada, ao sair do aplicativo durante a " +
            "chamada aparece só a bolinha redonda, quase do " +
            "tamanho do ícone do aplicativo, inteira na tela — a " +
            "janela quadrada não aparece junto. Ela só volta como " +
            "reserva se a permissão de exibir sobre outros " +
            "aplicativos não estiver liberada. O anel roxo na " +
            "bolinha indica modo quieta, vídeo ou espera."
    )
    Aviso(
        "Modos sem bloqueio e comando atual (v2.8)",
        "Ao ativar um modo (espera, quieta, vídeo, leitura, " +
            "tradutor, treino, estudo, receita, companhia, " +
            "comparar, fila de vídeos), ela avisa o que está " +
            "ativado e diz o comando para desativar. Falar " +
            "\"continuar\" ou \"prosseguir\" cancela a espera, a " +
            "pausa ou o modo na hora: o que você fala agora vale " +
            "mais que qualquer comando anterior, sem bloqueio. " +
            "No modo quieta e no modo vídeo ela não fala, mas " +
            "continua fazendo as coisas; só o comando curto " +
            "\"para!\" para as ações. Os modos são por momento: " +
            "assistindo vídeo ela fica quieta, querendo " +
            "explicação ela fala mais, e mesmo no YouTube, se " +
            "você pedir para ela falar algo, ela fala. O modo " +
            "ativo aparece na tela da chamada com o comando de " +
            "saída. Pergunte \"quais comandos estão ativos\" e " +
            "ela diz os ativos, como desativar cada um e qual " +
            "comando resolve o que você quer."
    )
    Aviso(
        "E-mail para o Trevor (v2.8)",
        "Se algo der errado, na chamada fale \"manda isso pro " +
            "Trevor\": ela monta um e-mail preenchido para " +
            "trevor56@muse.ai com o erro, a versão do aplicativo, " +
            "o provedor/modelo e o que você estava fazendo, " +
            "mostra o texto na conversa e só abre no seu " +
            "aplicativo de e-mail depois do seu sim. O e-mail sai " +
            "do seu e-mail, sem guardar sua senha no aplicativo " +
            "e sem envio escondido. Chave de API, senha e dados " +
            "sensíveis nunca vão no e-mail."
    )
    Aviso(
        "YouTube e as doze possibilidades (v2.8)",
        "Ela conhece os controles do YouTube Brasil: pausar e " +
            "continuar, voltar e avançar dez segundos, tela " +
            "cheia, legendas, qualidade, velocidade, próximo, " +
            "pesquisar, Shorts, inscrições, biblioteca, gostei, " +
            "inscrever-se, sininho, comentar, compartilhar, " +
            "salvar em playlist, Assistir mais tarde, baixar " +
            "quando tiver, live, chat ao vivo e fila. Comentar, " +
            "inscrever-se e gostei só depois do seu sim. Também " +
            "dá para pedir: modo vídeo com comandos curtos, " +
            "resumir o vídeo (título, descrição e legenda quando " +
            "houver), fila de vídeos ditada, ler notificações " +
            "(com o acesso liberado em Controlar o celular; " +
            "responder só com o seu sim), tradutor ao vivo, " +
            "treinar conversa em outro idioma, estudar com prova " +
            "oral, receita guiada passo a passo, anotar ideia " +
            "rápido nas suas notas, lembrete por hora (por lugar " +
            "só com permissão de localização; sem ela, ela diz e " +
            "oferece por hora), comparar e decidir sem decidir " +
            "por você e modo companhia."
    )
    Aviso(
        "\"Ei, Chat\" (v2.8)",
        "Chamar ela por voz fora do aplicativo: em " +
            "Configurações → Controlar o celular você pode " +
            "escolher o Chat como assistente padrão do celular " +
            "(segurar o botão ou deslizar o canto abre a chamada) " +
            "e ligar o sempre ouvindo, que com a tela ligada " +
            "escuta \"Ei, Chat\" em qualquer aplicativo. O sempre " +
            "ouvindo vem desligado, mostra notificação fixa " +
            "enquanto ouve, gasta bateria e o celular pode " +
            "desligar ele em segundo plano. Com a tela apagada, " +
            "chamar por voz igual ao Google não dá: isso é só do " +
            "sistema. Durante uma chamada, o \"Ei, Chat\" pausa " +
            "para nunca duplicar a voz."
    )
    Aviso(
        "Correção do \"entendido, parei\" (v2.9)",
        "Ela falava \"entendido, parei\" e não executava porque o " +
            "\"para\" de \"abre o YouTube para mim\" era entendido " +
            "como comando de parar. Corrigido: parar é só o comando " +
            "curto \"para!\" ou \"cancela isso\"; \"para mim\" é " +
            "só preposição e o pedido executa. Pedido novo sempre " +
            "destrava, \"continuar\" sai do modo e destrava junto, " +
            "\"espera\" no meio da frase não consome o pedido, e " +
            "pedido falado junto com um modo é executado, não " +
            "descartado."
    )
    Aviso(
        "Voltar sem sair do aplicativo e aba Comandos (v2.9)",
        "Na chamada tem um botão de voltar: ele retorna para a " +
            "conversa com a chamada continuando (bolinha na tela para " +
            "voltar para a chamada), sem desligar e sem sair do " +
            "aplicativo. O botão voltar do celular agora desce uma " +
            "etapa por vez em todo o aplicativo: subpágina volta para " +
            "Configurações, Configurações volta para a conversa e a " +
            "barra lateral fecha. Em Configurações → Comandos ficam " +
            "todos os comandos separados por tipo: Android, YouTube, " +
            "modos e chamada, aplicativo Chat e atalhos. Ela também " +
            "controla o próprio Chat falando: abrir a barra lateral, " +
            "Configurações e cada item, Comandos, trocar modelo, " +
            "agente e provedor, nova conversa e voltar para a " +
            "conversa ou para a chamada."
    )
    Aviso(
        "Comandos ativos com chavinha (v3.0)",
        "Em Configurações → Comandos ativos fica uma aba só para " +
            "isso: cada modo (espera, quieta, leitura, vídeo, " +
            "tradutor, treino, estudo, receita, companhia, " +
            "comparar, fila de vídeos) e cada capacidade " +
            "(controlar o celular, autorrolagem, notificações, " +
            "controlar o aplicativo Chat, busca na internet na " +
            "chamada, atalhos, lembretes e ideias, e-mail para o " +
            "Trevor, bolinha flutuante e o \"Ei, Chat\") tem uma " +
            "chavinha de liga e desliga de verdade. Desligado, " +
            "ela não executa: se você pedir falando, ela diz " +
            "curto que está desligado e como ligar. Onde depende " +
            "de permissão do Android (acessibilidade, exibir " +
            "sobre outros aplicativos, notificações), a linha " +
            "mostra se falta liberar e ligar a chavinha abre a " +
            "tela de permissão. Desligar na chavinha impede o " +
            "uso mesmo com a permissão concedida. As chavinhas " +
            "ficam salvas e entram no backup."
    )
    Aviso(
        "Não consegui: registro de falhas (v3.0)",
        "Em Configurações → Avisos → Não consegui fica registrado, só " +
            "neste aparelho, o que você pediu na chamada e ela " +
            "não conseguiu fazer: o pedido, a data e hora e o " +
            "motivo curto (item não encontrado, sem permissão, " +
            "comando desligado, erro de rede ou do provedor). " +
            "Senha, chave e código nunca entram no registro. " +
            "Dá para apagar um item ou limpar tudo. O botão " +
            "\"Mandar pro Trevor\" monta um e-mail preenchido " +
            "com a lista para trevor56@muse.ai e abre no seu " +
            "aplicativo de e-mail para você conferir e enviar — " +
            "sem envio escondido. O Trevor não vê essa lista " +
            "sozinho: ela só chega nele se você mandar."
    )
    Aviso(
        "Alarme, pausar vídeo e lista do Não consegui (v3.1)",
        "Criar alarme falando agora cria direto no relógio do " +
            "celular (a permissão que faltava foi declarada); se " +
            "o relógio recusar, ela cria um lembrete do Chat na " +
            "mesma hora, abre a tela de alarmes e avisa que o " +
            "alarme do relógio não foi criado. \"Pausa\" e " +
            "\"continua o vídeo\" pausam e retomam pelo comando " +
            "de mídia do Android, sem procurar botão escrito na " +
            "tela; sem nada tocando, ela diz que não há vídeo " +
            "tocando. No Não consegui, o motivo agora é curto e " +
            "em linguagem normal (também nos registros antigos), " +
            "sem texto técnico. Falando \"manda a lista pro " +
            "Trevor\", ela abre o Não consegui e o e-mail " +
            "preenchido para você confirmar o envio — nunca " +
            "envia escondido. E o botão \"Copiar todos os " +
            "textos\" copia a lista inteira para colar no corpo " +
            "do e-mail."
    )
    Aviso(
        "Ela não se pausa mais com o próprio toque (v3.5)",
        "Correção do teste da v3.4: quando ela enxergava a " +
            "tela e você pedia para tocar em alguma coisa, os " +
            "toques dela mesma eram confundidos com toque seu, " +
            "ela pausava achando que você tinha assumido o " +
            "controle e não terminava o pedido. Agora cada " +
            "ação dela fica marcada com o alvo. Desde a " +
            "v3.14, tocar na tela não pausa mais ela de " +
            "jeito nenhum: vocês usam o espaço juntos e " +
            "ela se adapta e continua; no modo ensinar, " +
            "seu toque continua avançando o passo."
    )
    Aviso(
        "Igual ao Skydive: enxerga, cursor, ensina e pausa (v3.4)",
        "Durante o controle que você pedir na chamada, ela " +
            "agora enxerga a tela de verdade: quadros pequenos " +
            "(cerca de um por segundo, imagem reduzida) vão " +
            "para o modelo — na chamada ao vivo do Gemini como " +
            "vídeo em tempo real e na chamada comum como " +
            "imagem de cada passo, quando o modelo aceita " +
            "imagem — para ela ver miniaturas, imagens e " +
            "vídeo como você vê, junto da leitura numerada " +
            "(visão para entender, número para agir no item " +
            "certo). Só captura durante o controle pedido, " +
            "com o aviso \"Enxergando a tela\" visível por " +
            "cima das outras telas (com a bolinha liberada), " +
            "para ao pausar ou encerrar, não captura a tela " +
            "do próprio Chat e nada fica guardado no " +
            "aparelho. A permissão é a mesma do controle " +
            "(acessibilidade, em Controlar o celular, com o " +
            "passo a passo lá) e a chavinha \"Visão da tela\" " +
            "em Comandos ativos desliga de verdade; sem " +
            "permissão ou com modelo que não aceita imagem, " +
            "ela diz curto que está sem enxergar e continua " +
            "pela leitura numerada, sem inventar o que não " +
            "viu. Quadros gastam um pouco de internet e " +
            "bateria enquanto o controle dura e contam no " +
            "limite gratuito do provedor: por isso são " +
            "pequenos e só durante o controle. Antes de " +
            "tocar, o cursor dela (anel pequeno e meio " +
            "transparente) se move até o alvo junto dos " +
            "balõezinhos numerados, sem bloquear seu toque. " +
            "Pedido já claro no meio da frase ela pode " +
            "começar o primeiro passo seguro sem esperar " +
            "você terminar, mas espera seu raciocínio quando " +
            "você está pensando, \"espere\" curto para na " +
            "hora, comando negado não executa e ação " +
            "sensível nunca começa sem seu sim; se a " +
            "continuação mudar o pedido, o comando atual " +
            "vence. \"Modo ensinar\" (ou \"me ensina\"): ela " +
            "não toca por você, mostra onde tocar com cursor " +
            "e destaque, fala o passo curto e espera você " +
            "tocar ou dizer pronto para mostrar o próximo; " +
            "\"continuar\" sai do modo. E se você tocar na " +
            "tela durante o controle, ela pausa na hora e " +
            "devolve o controle, avisando curto; fale " +
            "\"continuar\" para ela voltar. Enviar, apagar e " +
            "outras ações sensíveis continuam só depois do " +
            "seu sim, e desfazer continua quando dá."
    )
    Aviso(
        "Balõezinhos numerados e sequência em silêncio (v3.3)",
        "Quando ela está controlando outra tela (YouTube e " +
            "outros aplicativos), aparecem balõezinhos pequenos " +
            "e meio transparentes com números sobre os itens " +
            "que ela identificou — os mesmos números da lista " +
            "dela. Você pode comandar pelo número, tipo " +
            "\"salva o 3 pra assistir mais tarde\", e os dois " +
            "falam do mesmo item. Os balõezinhos não bloqueiam " +
            "seu toque nem o vídeo e somem quando o controle " +
            "para ou a tela muda sem dar para acompanhar. Para " +
            "aparecerem, precisa da permissão de exibir sobre " +
            "outros aplicativos liberada (Configurações → " +
            "Controlar o celular → Liberar a bolinha " +
            "flutuante) e das chavinhas Controlar o celular e " +
            "Bolinha flutuante ligadas em Comandos ativos. Na " +
            "tela da chamada, uma linha mostra o que ela está " +
            "fazendo agora, a cada passo. Sequência que você " +
            "ditar ela executa na ordem, sem narrar cada passo " +
            "e só o que você pediu. Comando negado não " +
            "executa: \"não pesquise isso\" não pesquisa " +
            "\"isso\". Apagar conversa falando ela confirma " +
            "qual é uma vez só, apaga e para de perguntar. A " +
            "bolinha laranja de telefone de cima do microfone " +
            "saiu: voltar para a chamada minimizada é pelo " +
            "botão de telefone lá em cima. E a barra dos " +
            "botões do Android acompanha o tema do aplicativo " +
            "(branca no tema branco)."
    )
    Aviso(
        "Entender e associar comandos (v3.2)",
        "Ela agora junta o que você fala, o que está na tela " +
            "e a ação certa antes de agir: os itens da tela são " +
            "numerados com as ações de cada um, botão genérico " +
            "(três pontinhos, Salvar, Assistir mais tarde) só " +
            "toca no item que você nomeou, e com vários itens " +
            "iguais ela pergunta qual em vez de chutar. Depois " +
            "de cada ação ela confere o resultado e só diz que " +
            "fez se confirmar; se você corrigir falando " +
            "\"não, o outro\" ou \"não foi esse\", ela aceita, " +
            "desfaz o errado quando dá e tenta de novo no item " +
            "certo, sem insistir — e o erro entra no Não " +
            "consegui. Nota com título e tópicos embaixo vai " +
            "cada parte no seu campo (título no título, " +
            "tópicos no corpo). Pedido com várias etapas ela " +
            "segue a sequência conferindo cada passo e tenta " +
            "outro caminho se um não der certo. Na tela da " +
            "chamada aparece uma linha com o que ela entendeu/" +
            "vai fazer, para você corrigir falando."
    )
    Aviso(
        "Autorrolagem sem ler (v3.0)",
        "Autorrolagem agora rola SEM ler por padrão: peça " +
            "\"autorrolagem pra baixo\", \"rola devagar sem ler\" " +
            "ou \"só rola\" e ela rola a tela devagarzinho, tipo " +
            "o feed do YouTube, sem ler em voz alta e sem modo " +
            "leitura. \"Mais devagar\" e \"mais rápido\" mudam a " +
            "velocidade, \"para!\" pausa, tocar na tela não " +
            "pausa ela (uso compartilhado), e ela " +
            "para sozinha no fim da página. Ler junto só no " +
            "\"modo leitura\" ou pedindo para ler. Ela não pode " +
            "mais dizer que autorrolagem precisa estar lendo."
    )
    Aviso(
        "Controlar o celular por voz",
        "Em Configurações → Controlar o celular você liga a permissão " +
            "de acessibilidade do Android (o passo a passo está lá). " +
            "Com ela ligada, na chamada de voz você pode pedir falando " +
            "para a IA controlar o celular, dentro de outros " +
            "aplicativos também: abrir aplicativo pelo nome (direto, " +
            "sem passar pela gaveta; a gaveta de aplicativos ela abre " +
            "quando você pedir a gaveta), tocar em " +
            "botão ou item pelo nome, rolar e deslizar, escrever em " +
            "campo, voltar, ir para a tela inicial, ver os recentes e " +
            "as notificações, esperar e ler o que está na tela para " +
            "decidir o próximo passo. O conteúdo da tela (textos e " +
            "botões) é enviado ao Gemini só durante o controle que " +
            "você pedir falando — fora disso, a tela não é lida. Para " +
            "desligar, Configurações → Controlar o celular → abrir a " +
            "acessibilidade do Android e desligar a chavinha. " +
            "Segurança: diga o comando curto \"para!\" na chamada e ela " +
            "para na hora; senha e código ela nunca digita; pagar, " +
            "comprar, apagar e enviar mensagem ou e-mail só depois de " +
            "perguntar e você confirmar falando; se não achar o item " +
            "na tela, ela diz o que viu e pede orientação em vez de " +
            "tocar aleatório. Telas protegidas, como banco e senha, " +
            "podem bloquear a leitura e o toque. Enquanto ela " +
            "controla, aparece o aviso verde na tela da chamada, na " +
            "janelinha e na notificação."
    )
    Aviso(
        "Janelinha flutuante da chamada",
        "Durante a chamada, sair do aplicativo (botão Início ou " +
            "trocar de app) deixa a chamada numa janelinha flutuante " +
            "por cima dos outros aplicativos, igual à chamada do " +
            "Muse. Toque na janelinha para voltar e use o botão " +
            "Encerrar dela ou o da notificação da chamada para " +
            "desligar. Só existe uma chamada por vez: desligar, " +
            "fechar o aplicativo ou tirar dos recentes encerra a voz " +
            "de verdade, sem ficar falando escondido. Se a janelinha " +
            "não aparecer, confira nas " +
            "configurações do Android, em Aplicativos → Chat, se a " +
            "opção de janela flutuante/Picture-in-Picture está " +
            "permitida; sem ela, a chamada continua pela notificação."
    )
    Aviso(
        "Voz da chamada mais alta",
        "A voz da IA na chamada e ao ouvir mensagens sai bem mais " +
            "alta por padrão; se ficar alto demais, abaixe no volume " +
            "do aparelho."
    )
    // Modelos gratuitos do Gemini: explicação, mora aqui nos Avisos.
    GeminiFreeModelsSection(store = store, keyVersion = keyVersion)
    Spacer(Modifier.height(8.dp))
}

/** Modelos gratuitos do Gemini além do texto + teste simples do Decision. */
@Composable
private fun GeminiFreeModelsSection(store: Store, keyVersion: Int) {
    val scope = rememberCoroutineScope()
    @Suppress("UNUSED_EXPRESSION") keyVersion
    val hasGeminiKey = !store.getKey("gemini").isNullOrBlank()
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                "Modelos gratuitos do Gemini",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.SemiBold, fontSize = 17.sp
                )
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Além dos modelos de texto do seletor Modelo, com a chave do Gemini o app usa:\n" +
                "• Voz ao vivo na chamada: ${GEMINI_LIVE_MODELS.joinToString(", ")}\n" +
                "• Texto pra fala: ${GEMINI_TTS_MODELS.joinToString(", ")}\n" +
                "• Transcrição do microfone: ${GEMINI_TRANSCRIBE_MODELS.joinToString(", ")}\n" +
                "• Embeddings na busca no histórico: ${GEMINI_EMBEDDING_MODELS.joinToString(", ")}\n" +
                "• Decision: ${GEMINI_DECISION_MODELS.joinToString(", ")}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!hasGeminiKey) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Salve a chave do Google Gemini em Provedores para usar esses modelos.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
        if (testResult != null) {
            Spacer(Modifier.height(10.dp))
            Text(testResult!!, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = {
                val key = store.getKey("gemini")
                if (key.isNullOrBlank()) {
                    testResult = "Salve a chave do Google Gemini em Provedores primeiro."
                } else {
                    testing = true
                    testResult = null
                    scope.launch {
                        testResult = try {
                            withContext(Dispatchers.IO) {
                                GeminiApi.decisionTest(key, "O céu é azul? Responda sim ou não.")
                            }
                        } catch (e: Exception) {
                            e.message ?: "Não consegui testar os modelos Decision."
                        }
                        testing = false
                    }
                }
            },
            enabled = !testing,
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            if (testing) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Testando...", fontSize = 16.sp)
            } else {
                Text("Testar modelo Decision", fontSize = 16.sp)
            }
        }
    }
}
