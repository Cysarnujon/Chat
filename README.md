# Chat — aplicativo Android com suas chaves de API

Aplicativo Android (Kotlin + Jetpack Compose) para conversar com provedores de IA
usando **suas próprias chaves de API gratuitas**. Visual inspirado no Muse:
fundo preto, barra lateral pelos dois traços, telefone de chamada de voz no topo,
caixa de digitar com **+** para arquivos, seletor de agente, seletor de modelo,
microfone para ditar e botão de enviar que aparece quando você começa a escrever.

## Novidades da v3.23.50
O motor do chatcode chegou ao Chat. Enquanto a IA responde, o serviço "Chat trabalhando" (notificação discreta com o que ela está fazendo) segura o app vivo: a resposta termina com o app atrás de outro, com a tela desligada ou depois de tocar em Voltar, que agora só manda o app para trás enquanto ela responde. Se a internet cair, o app espera a conexão voltar (até 10 minutos) e tenta de novo do mesmo ponto, com até 6 novas tentativas; a resposta cortada no meio não aparece mais como se estivesse pronta, e o erro que o provedor manda dentro da resposta (por exemplo 429 ou 503) é lido e tratado como erro de verdade. Se o app for fechado no meio, a mensagem que ficou sem resposta é respondida sozinha ao abrir. No agente Principal a resposta aparece sendo escrita; quando ele para antes de mudar algo no GitHub, as opções viram botões (tocar manda o número); o especialista não repete uma chamada que já falhou igualzinha e recebe a lista das ferramentas certas quando erra o nome. O raciocínio entre `<think>` fica fora da resposta. As instruções não mandam mais "executar já, sem oferecer opções": antes da primeira mudança o agente mostra as opções, e o modo antigo por JSON (modelo sem ferramentas) não muda mais nada no GitHub. Instalação nova abre no Kilo, que não pede chave.

## Novidades da v3.23.49
Agente Principal: agora você conversa com um agente só. Ele responde a conversa normal sozinho e, quando o pedido precisa de um especialista, passa a tarefa explicada para quem sabe fazer: Código (com as ferramentas do GitHub), Pesquisa (busca na internet), Memória (conversas antigas), Escrita, Análise ou Estudos. O especialista trabalha de verdade e o Principal entrega o resultado numa resposta só, dizendo quem fez. Ler e buscar seguem direto; qualquer mudança no GitHub (criar branch, escrever ou editar arquivo, abrir PR, mesclar) fica travada pelo aplicativo até você escolher uma das opções numeradas, respondendo com o número. Ao atualizar, o Principal vira o agente escolhido uma vez; os outros agentes continuam no seletor.

## Novidades da v3.23.48
O app aprende com as falhas. Quando uma tarefa do agente não dá certo (o modelo responde só com texto, entra em laço, esgota as correções de compilação, passa do limite de tamanho, o provedor recusa o formato, ou o próprio agente avisa com a nova ferramenta `registrar_falha`), o aplicativo registra o pedido, o provedor, o modelo, as últimas ferramentas e o erro, sem chave nem token, e abre uma issue no repositório com o rótulo `falha-agente` (a mesma falha não abre outra issue, no máximo 3 por dia; falha de rede, limite de uso e chave recusada ficam só no aparelho). A automação `Correção automática de falha` lê a issue, pede a um modelo de IA a menor correção segura, compila o APK e deixa a correção pronta, com versão nova, na branch `correcao/falha-N` (ou num PR com o rótulo `correcao-automatica`, se a opção "Allow GitHub Actions to create and approve pull requests" estiver ligada). Nada é mesclado sozinho: a correção só vira versão quando você aprova em Configurações > Falhas e correções > Ver correções > Aprovar. O agente também lê, antes de cada tarefa, lições curtas montadas a partir das falhas e as fixas de `assets/licoes_agente.md`. Para escolher o modelo da automação, salve uma chave em Settings > Secrets and variables > Actions com o nome `GROQ_API_KEY`, `GEMINI_API_KEY`, `NVIDIA_API_KEY` ou `OPENROUTER_API_KEY`; sem chave ela usa o Kilo e o OVHcloud, que funcionam sem chave.

## Novidades da v3.23.47
Modelo que não está disponível para a sua chave não termina mais em erro. Quando o provedor responde 404 (por exemplo o Nemotron Ultra na NVIDIA, que aparece na lista mas não estava liberado), o aplicativo tenta sozinho os outros modelos do mesmo provedor e depois os outros provedores prontos, responde com o primeiro que funcionar, mostra qual usou e já deixa esse modelo escolhido. A lista de modelos foi conferida com a lista real de cada provedor: sai o Nemotron Ultra do Kilo e o "openai" do Pollinations, que não existem mais, e o Kilo passa a abrir no Nemotron Super VL, que foi testado lendo o repositório pelo GitHub em vários passos.

## Novidades da v3.23.46
O agente para de travar no meio das tarefas do GitHub com provedores gratuitos. Cada leitura de arquivo mandava ao modelo até 180.000 caracteres (com o texto do arquivo repetido duas vezes) e tudo era reenviado a cada passo, o que estourava o limite dos modelos grátis (erros 400, 413 ou 429) e jogava a tarefa no modo antigo, perdendo o que já tinha sido feito. Agora a leitura vem em páginas de 20.000 caracteres, o resultado vai sem repetição e com teto, os resultados antigos são resumidos antes de cada passo e, se o pedido ainda ficar grande demais, o aplicativo resume e tenta de novo em vez de desistir. Também: a lista de alterações da edição virou lista de verdade (sem erro de aspas), argumento inválido volta como erro claro para o modelo em vez de executar vazio, pedido de código recebe só as ferramentas do GitHub, e dá para trabalhar em outro repositório pela conversa ("no repositório dono/nome").

## Novidades da v3.23.45
A checagem de atualização agora roda em segundo plano também, com o app fechado: a cada 1 hora com rede o WorkManager chama o app, que consulta a última Release do GitHub e mostra a notificação de versão nova quando houver uma. Assim uma atualização sempre aparece a notificação, não só na abertura do aplicativo.
## Novidades da v3.23.44
O aviso de versão nova não espera mais 12 horas: o aplicativo verifica ao abrir e, se a versão nova saiu desde a última abertura, a notificação aparece já nessa abertura (uma vez por versão).

## Novidades da v3.23.43
A edição de arquivos não trava mais quando o modelo manda a lista de alterações com escape errado: o aplicativo aceita a lista como array de verdade, como texto JSON simples ou com as aspas escapadas de forma imperfeita, e segue para a troca do trecho em vez de desistir e repetir o mesmo erro.

## Novidades da v3.23.42
Sem proposta: a IA não monta mais proposta de correção — ela executa na branch (cria, escreve/edita, abre PR, acompanha os Actions, corrige sozinha se falhar e mescla só com o seu Sim). A edição de arquivos ficou tolerante a erro de cópia de indentação/espaços e, quando o trecho não é achado, a recusa mostra as linhas mais parecidas numeradas para ela copiar o exato e continuar.

## Novidades da v3.23.41
O Chat agora avisa por notificação quando sai uma versão nova: ao abrir o aplicativo ele verifica no GitHub (no máximo uma vez a cada 12 horas) e mostra a notificação "Nova versão do Chat disponível" uma vez por versão; tocar nela abre o aplicativo para instalar em Configurações → Atualização.

## Novidades da v3.23.40
A IA agora executa a tarefa até o fim em vez de só responder com texto. A instrução antiga de responder só com JSON ia junto na chamada com ferramentas e o modelo nunca chamava a ferramenta; o modo nativo ganhou instrução própria (mapear com `github_ler`, criar branch, escrever/editar, abrir PR, acompanhar o Actions, corrigir sozinha se falhar, mesclar só com o seu Sim), e pedido de tarefa sem nenhuma execução é cobrado de novo até 3 vezes, com aviso claro se o modelo não aceitar ferramentas. As ferramentas do GitHub saíram do limite escondido de 30 passos, a conferência de aba inteira passou a travar na abertura do PR (não mais arquivo a arquivo), o Sim para mesclar não expira em 120 segundos, uma confirmação não descarta as outras ações do mesmo turno, e proposta que falha ao enviar volta para a fila. Aparência não mudou; os 5 itens desativados continuam desativados.

## Novidades da v3.23.39
Corrigido o bug em que um pedido feito no **chat digitado** era respondido com
"o comando de parada foi recebido" e nada era executado. A **trava de parada**
(que impede o controle do celular de agir depois de você dizer "para") ficava
armada quando uma **chamada de voz terminava** e continuava valendo depois: o
primeiro pedido digitado no chat já nascia barrado. Agora desligar a chamada
encerra o controle do celular **sem armar** essa trava, e cada **mensagem nova
digitada** (ou tarefa retomada) sempre executa, mesmo que tenha sobrado trava de
antes. O botão **Parar** do chat também encerra o que está rodando sem
atrapalhar o próximo pedido. O comando curto de parar continua igual quando você
diz "para" na chamada ou com uma tarefa rodando naquele momento. Os 5 itens
desativados continuam desativados e o seu Sim para ação sensível e para mesclar
continua.
## Novidades da v3.23.38
O agente agora vai até o fim sozinho, do jeito que você pediu. **Saiu o limite de
40 passos** do modo agente: ele continua até terminar ou até precisar de uma
decisão sua, e só para sozinho se repetir a mesma ação 3 vezes com o mesmo
resultado, com aviso claro de que parou para não ficar em laço. Quando o provedor
está **sobrecarregado (503), sem cota (429), com outro erro 5xx ou a internet
cai**, o aplicativo tenta de novo com espera crescente (2s, 5s, 10s, 20s) e
mostra na tela que está tentando; se continuar falhando, troca para outro
provedor pronto (com chave salva) antes de mostrar erro. No GitHub, quando a
compilação falha, ele **lê o registro do trabalho que falhou, tira o erro de
compilação com arquivo e linha, corrige e envia de novo na mesma branch** até
ficar verde, com limite de 5 tentativas e aviso claro se não conseguir. E o
**progresso da tarefa** (último pedido, histórico de chamadas e resultados,
branch e PR) fica guardado no aparelho: se o aplicativo fechar ou a internet
cair, ao reabrir aparece o aviso "Tarefa em andamento" com o botão Continuar, e
digitar "continuar" também retoma. Os 5 itens desativados continuam desativados
e o seu Sim para ação sensível e para mesclar continua.
## Novidades da v3.23.37
O agente agora entende o pedido **como numa conversa** e faz a coisa inteira, não
só uma linha de título. A instrução dele ganhou um **mapa curto do próprio Chat**:
onde ficam as abas da barra lateral (`ui/Sidebar.kt`: o botão na lista com
`SidebarTab`/`onTabChange`, o título no `when (tab)` do cabeçalho e a tela no
`when (tab)` do corpo; o estado `sidebarTab` em `MainActivity.kt`), onde ficam as
versões e Avisos, as ferramentas e o que cada arquivo grande faz. Esse mapa é
atalho só quando o repositório é o Chat; em qualquer outro projeto ela monta o
mapa na hora, listando a raiz e as pastas e lendo o README e a configuração.
Antes de propor, ela entende o que você quer ver e usar, procura como uma
funcionalidade parecida já foi feita, copia o padrão inteiro e confere todos os
pontos juntos (numa aba: botão que abre, título no cabeçalho e tela que abre ao
tocar, mais a versão e o registro). Se a proposta vier só com o título da aba
(ou sem botão, ou sem tela), o aplicativo **recusa antes de mostrar** e ensina o
padrão inteiro para ela refazer; nada é enviado. Vale no texto e na chamada de voz.
## Novidades da v3.23.36
Corrigido o fechamento do aplicativo ao tocar em **Expandir para ver tudo** no
bloco de ações da resposta. O bloco crescia sem limite dentro da lista da
conversa e derrubava o aplicativo. Agora esse toque, que passou a se chamar
**Ver todas as ações**, abre uma **página própria em tela cheia**, com título,
botão de voltar, rolagem normal e o detalhe de cada ação ao tocar. Vale para o
bloco ao vivo (enquanto ela trabalha) e para o bloco de uma resposta já
concluída. O bloco na conversa continua compacto como estava, com rolagem dentro
dele e o detalhe de cada ação ao tocar, só que sem o expandir que quebrava.
## Novidades da v3.23.35
Corrigido o erro do Gemini no **modo agente** (function calling): o Gemini manda
junto de cada chamada de ferramenta uma assinatura de raciocínio
(`thought_signature`) e exige que ela volte igual na rodada seguinte. O aplicativo
não guardava essa assinatura, então a primeira resposta funcionava e a rodada
seguinte, com ferramenta no histórico, quebrava com **400 — Function call is
missing a thought_signature**. Agora a assinatura é guardada e devolvida no mesmo
formato do provedor (`extra_content.google.thought_signature` no OpenRouter,
`thoughtSignature` no nativo). Se o provedor não mandar, nada é inventado e os
outros modelos continuam iguais. A busca do Gemini com googleSearch e a chamada
ao vivo foram conferidas: não usam esse campo.
## Novidades da v3.23.34

O aplicativo agora usa **function calling nativo**: a IA pede a ferramenta pelo
nome, o aplicativo executa, devolve o resultado real e ela continua até terminar.
No GitHub ela consegue criar branch, criar e editar arquivos (lendo antes o trecho
exato, sem cortes), commitar, abrir pull request, acompanhar a compilação (Actions)
até ficar verde, corrigir quando falha e mesclar com o seu **Sim**.

## Como baixar e instalar o APK

O APK é compilado automaticamente pelo GitHub Actions a cada push:

1. Abra a aba **Actions** deste repositório no GitHub.
2. Clique na execução mais recente de **Build APK** (com o ✓ verde).
3. Role até **Artifacts** e baixe **chat-apk** (é um `.zip` com o `app-debug.apk` dentro).
4. No celular, abra o `app-debug.apk` e instale. O Android vai pedir permissão
   para "instalar aplicativos de fontes desconhecidas" — permita para o navegador/
   gerenciador de arquivos que você usou. É um APK *debug* (para uso pessoal),
   por isso esse aviso é normal.

> Requer Android 8.0 (API 26) ou mais novo.

## Como usar

1. Abra a barra lateral (botão de **dois traços**, no canto superior esquerdo).
2. Entre em **Provedores**. Cada provedor já vem arrumado com o link para pegar a
   chave gratuita. Toque no link, crie a chave no site do provedor, volte e **cole**
   no campo. Toque em **Salvar** e em **Usar este**.
3. Na caixa de digitar, escolha o **tipo de agente** (Conversa, Código, Escrita,
   Análise, Estudos) e o **tipo de modelo** do provedor. Também dá para digitar um
   modelo personalizado.
4. Escreva e envie, dite pelo **microfone**, anexe arquivos pelo **+** ou toque no
   **telefone** para uma chamada de voz (ele ouve, responde falando e ouve de novo).

### Provedores incluídos (chave gratuita)

| Provedor | Onde pegar a chave |
|---|---|
| Google Gemini | https://aistudio.google.com/apikey |
| Groq | https://console.groq.com/keys |
| OpenRouter | https://openrouter.ai/keys |
| Cerebras | https://cloud.cerebras.ai/platform/ |
| Mistral AI | https://console.mistral.ai/api-keys/ |
| GitHub Models | https://github.com/settings/tokens |
| Hugging Face | https://huggingface.co/settings/tokens |
| SambaNova | https://cloud.sambanova.ai/apis |
| Cloudflare Workers AI | https://dash.cloudflare.com/profile/api-tokens (precisa também do ID da conta) |

Os limites gratuitos mudam com o tempo — confira no site de cada provedor.
Se um modelo sair do ar, escolha outro ou digite um modelo personalizado.

## Personalização

Na barra lateral, aba **Personalização**:

- **Fontes**: Bricolage Grotesque, Inter, Sora, Space Grotesk, Lora,
  JetBrains Mono ou a fonte do sistema (downloadable fonts do Google Fonts).
- **Temas**: preto (padrão) e branco.

As preferências e o histórico de conversas ficam salvos no aparelho.

## Segurança das chaves

- As chaves ficam **criptografadas só neste aparelho**
  (`EncryptedSharedPreferences`), nunca no código do aplicativo nem neste repositório.
- Elas só são enviadas, via HTTPS, para o próprio provedor que você escolheu.
- **Nunca** cole suas chaves em arquivos do repositório, issues ou commits.
- Se desconfiar que uma chave vazou, revogue-a no site do provedor e crie outra.

## Desenvolvimento

Projeto Android padrão (Gradle Wrapper incluído):

```bash
./gradlew assembleDebug
# APK em app/build/outputs/apk/debug/app-debug.apk
```

Requer JDK 17 e Android SDK 35. O workflow em `.github/workflows/build.yml`
faz o mesmo no GitHub Actions e publica o APK como artifact **chat-apk**.
