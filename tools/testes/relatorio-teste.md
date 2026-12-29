[falha-agente] O agente entrou em laço (nvidia/nemotron-3.5-lightning:free)

```json
{
 "tipo": "laco",
 "pedido": "Leia o README do repositório Chat e me diga a versão",
 "provedor": "nvidia",
 "provedor_nome": "NVIDIA",
 "modelo": "nvidia/nemotron-3.5-lightning:free",
 "versao_app": "3.23.48",
 "passos": 4,
 "ferramentas": [{"nome": "github_ler", "ok": true, "mensagem": "Conteúdo de /"}],
 "ferramenta_que_falhou": "github_ler",
 "erro": "O agente entrou em laço com github_ler e parou, mas o app NÃO abriu issue no GitHub: a mensagem foi 'é do provedor ou da rede, não do código, então não abri issue'. Laço é defeito do código e deveria abrir issue. A decisão fica em FailureCore.isCodeIssue (control/FailureCore.kt).",
 "codigo": 0
}
```
