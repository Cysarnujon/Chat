# Lições do agente

Arquivo lido pelo app antes de cada tarefa com ferramentas. Só as linhas
que começam com "- " entram (até 12, cada uma com até 240 caracteres).
Ele muda pelos PRs de correção automática, que só entram com o ok do Fernando.

- Num pedido de tarefa, chame a ferramenta pelo nome já no primeiro passo; não responda só com o plano.
- Para mexer em código no GitHub: leia antes (github_ler), trabalhe numa branch, abra o PR e acompanhe a compilação com github_aguardar_actions.
- Leia arquivos grandes em trechos e procure a linha do erro antes de editar; não peça o arquivo inteiro de novo.
- Mande os argumentos das ferramentas como JSON válido, com os nomes exatos dos campos.
- Se a mesma ação der o mesmo resultado duas vezes, mude a abordagem em vez de repetir.
- Se não conseguir fazer o que ele pediu, chame registrar_falha e diga com honestidade o que não deu certo.
