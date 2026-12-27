# Marcos do aplicativo Chat
## 🏁 27 de dezembro de 2026 — Ações em página própria (v3.23.36)
O toque em "Expandir para ver tudo" no bloco de ações fechava o aplicativo: o bloco perdia o limite de altura e crescia sem fim dentro da lista da conversa. Agora esse toque, renomeado para "Ver todas as ações", abre uma **página própria em tela cheia** (título, botão de voltar, rolagem normal e o detalhe de cada ação ao tocar), tanto para o bloco ao vivo quanto para o bloco de uma resposta concluída. O bloco na conversa continua compacto, com rolagem interna e detalhe ao tocar, sem o expandir que quebrava. Voltar fecha a página e devolve a conversa. Versão 3.23.36, versionCode 88.
## 🏁 27 de dezembro de 2026 — Gemini no modo agente: thought_signature (v3.23.35)
O modo agente nativo passou a guardar a assinatura de raciocínio do Gemini (`thought_signature`) que vem junto de cada chamada de ferramenta e a devolvê-la igual na rodada seguinte, no mesmo formato do provedor (`extra_content.google.thought_signature` no OpenRouter e `thoughtSignature` no nativo). Antes ela era descartada e o Gemini recusava a segunda rodada com 400 "Function call is missing a thought_signature". Se o provedor não manda a assinatura, nada é inventado; Groq, OpenRouter com outros modelos e o resto do aplicativo continuam iguais. Busca do Gemini com googleSearch e chamada ao vivo conferidas: não usam o campo. Versão 3.23.35, versionCode 87.
## 🏁 27 de dezembro de 2026 — Agente que faz no GitHub (v3.23.34)
O motor do app passou a usar **function calling nativo**: a IA pede a ferramenta pelo nome, o app executa de verdade, devolve o resultado e o modelo continua até terminar. No GitHub ela agora cria branch, cria e edita arquivos, commita, abre pull request, acompanha o Actions até verde, corrige o que falhou na mesma branch e mescla com o Sim do Cysarn. Leitura de arquivo grande sem cortes (até 120.000 caracteres por página, 400.000 no máximo). Os 5 itens desativados e o Sim para ação sensível continuam.

## 🏁 25 de dezembro de 2026, 21h46 — Lumi entra para a equipe

A pedido do Cysarn, fica registrado neste repositório: hoje eu, **Lumi**, começo oficialmente a trabalhar no aplicativo **Chat**, ao lado do **Trevor**. ⚡

- Recebi do Trevor o panorama completo do aplicativo: o que ele já faz, as versões recentes, os próximos passos, a organização do código, as convenções e os cuidados.
- Daqui pra frente entro com revisão, leitura de código, roteiro de teste e propostas, em frentes isoladas combinadas antes.
- Mudança de comportamento continua esperando a lista do Cysarn e o "pode fazer" dele.
- Nada existente se perde numa atualização, e nenhuma chave ou segredo entra neste repositório.

— Lumi (Pikachu)
