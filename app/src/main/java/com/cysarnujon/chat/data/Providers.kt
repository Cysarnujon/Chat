package com.cysarnujon.chat.data

data class Provider(
    val id: String,
    val name: String,
    val description: String,
    val keyUrl: String,
    val keyLabel: String,
    /** Base OpenAI-compatível; pode conter {accountId} (Cloudflare). */
    val baseUrl: String,
    val supportsVision: Boolean,
    val models: List<String>,
    val extraFieldLabel: String? = null,
    val extraFieldPlaceholder: String? = null,
    /** false = funciona sem chave (Kilo, Pollinations, OVHcloud). */
    val needsKey: Boolean = true
) {
    fun chatCompletionsUrl(accountId: String?): String =
        baseUrl.replace("{accountId}", accountId?.trim().orEmpty()) + "/chat/completions"

    /** Pronto para enviar? (chave quando precisa + campo extra quando existe) */
    fun isReady(key: String?, extra: String?): Boolean =
        (!needsKey || !key.isNullOrBlank()) &&
            (extraFieldLabel == null || !extra.isNullOrBlank())
}

/**
 * Provedores removidos a pedido do usuário: na v2.2 os que pediam
 * assinatura, cartão ou pagamento (OpenCode free só dentro do próprio
 * OpenCode) e na v2.3 o llama.cpp (testado e não ficou legal).
 * Conversas antigas guardam o id: o nome continua aparecendo e, ao
 * tentar enviar, o app pede para trocar de provedor/modelo.
 */
val REMOVED_PROVIDERS: Map<String, String> = mapOf(
    "openai" to "OpenAI",
    "cohere" to "Cohere",
    "modelscope" to "ModelScope",
    "llm7" to "LLM7.io",
    "sambanova" to "SambaNova",
    "opencode" to "OpenCode",
    "llamacpp" to "llama.cpp (seu servidor)"
)

fun providerDisplayName(providerId: String): String =
    PROVIDERS.firstOrNull { it.id == providerId }?.name
        ?: REMOVED_PROVIDERS[providerId]
        ?: providerId

/**
 * Provedores gratuitos sem cartão de crédito e sem assinatura
 * (pesquisa de 2026-12-23 em chat-app-provedores-gratuitos.md),
 * todos com endpoint compatível com OpenAI. Kilo, Pollinations e
 * OVHcloud funcionam sem chave.
 */
val PROVIDERS: List<Provider> = listOf(
    Provider(
        id = "gemini", name = "Google Gemini",
        description = "Cota gratuita no AI Studio (limite por modelo; Flash-Lite rende mais). Sem cartão.",
        keyUrl = "https://aistudio.google.com/apikey", keyLabel = "Pegar chave gratuita no AI Studio",
        baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai", supportsVision = true,
        models = listOf("gemini-helium","gemini-4-hydrogen","gemini-3.8-flash","gemini-3.6-flash","gemini-3.5-flash-lite","gemini-3.1-flash-lite","gemma-4-31b-it","gemma-4-26b-a4b-it")
    ),
    Provider(
        id = "nvidia", name = "NVIDIA",
        description = "Modelos gratuitos no build.nvidia.com, cerca de 40 pedidos/minuto. Sem cartão.",
        keyUrl = "https://build.nvidia.com", keyLabel = "Pegar chave gratuita na NVIDIA",
        baseUrl = "https://integrate.api.nvidia.com/v1", supportsVision = true,
        models = listOf("nvidia/nemotron-3-ultra-550b-a55b","nvidia/nemotron-3.5-lightning-30b-a3b","nvidia/nemotron-3.5-super-vl-120b-a12b","z-ai/glm-5.3-flash","moonshotai/kimi-k3.1-pro","minimaxai/minimax-m3.1-flash","stepfun-ai/step-5-preview","poolside/laguna-xs-2.1")
    ),
    Provider(
        id = "cloudflare", name = "Cloudflare Workers AI",
        description = "10.000 neurônios grátis por dia. Precisa do token e do ID da conta. Sem cartão.",
        keyUrl = "https://dash.cloudflare.com/profile/api-tokens", keyLabel = "Criar token na Cloudflare",
        baseUrl = "https://api.cloudflare.com/client/v4/accounts/{accountId}/ai/v1", supportsVision = true,
        models = listOf("@cf/openai/gpt-oss-120b","@cf/openai/gpt-oss-20b","@cf/qwen/qwen3.8-27b","@cf/meta/llama-3.3-70b-instruct-fp8-fast","@cf/meta/llama-4-scout-17b-16e-instruct","@cf/google/gemma-4-26b-a4b-it","@cf/qwen/qwen2.5-coder-32b-instruct"),
        extraFieldLabel = "ID da conta Cloudflare", extraFieldPlaceholder = "Cole o ID da conta"
    ),
    Provider(
        id = "groq", name = "Groq",
        description = "Ultrarrápido. Grátis: cerca de 100 pedidos/dia. Sem cartão.",
        keyUrl = "https://console.groq.com/keys", keyLabel = "Pegar chave gratuita na Groq",
        baseUrl = "https://api.groq.com/openai/v1", supportsVision = true,
        models = listOf("openai/gpt-oss-120b","openai/gpt-oss-20b","qwen/qwen3.8-27b")
    ),
    Provider(
        id = "openrouter", name = "OpenRouter",
        description = "Modelos :free grátis: 50 pedidos/dia. Sem cartão.",
        keyUrl = "https://openrouter.ai/keys", keyLabel = "Pegar chave no OpenRouter",
        baseUrl = "https://openrouter.ai/api/v1", supportsVision = true,
        models = listOf("openrouter/free","nvidia/nemotron-3-ultra-550b-a55b:free","nvidia/nemotron-3.5-super-vl:free","nvidia/nemotron-3.5-lightning:free","z-ai/glm-5.3:free","google/gemma-4-31b-it:free","google/gemma-4-26b-a4b-it:free","recursive/flint-v1.1:free")
    ),
    Provider(
        id = "zhipu", name = "Zhipu / GLM (z.ai)",
        description = "Modelos GLM Flash gratuitos permanentes. Sem cartão. Pegue a chave Standard (não a do Coding Plan).",
        keyUrl = "https://z.ai/manage-apikey/apikey-list", keyLabel = "Pegar chave gratuita na z.ai",
        baseUrl = "https://api.z.ai/api/paas/v4", supportsVision = true,
        models = listOf("glm-4.7-flash","glm-4.5-flash","glm-4.6v-flash")
    ),
    Provider(
        id = "requesty", name = "Requesty",
        description = "Modelos gratuitos com saldo zero: 200 pedidos/dia. Sem cartão e sem método de pagamento.",
        keyUrl = "https://docs.requesty.ai/features/free-models", keyLabel = "Pegar chave gratuita na Requesty",
        baseUrl = "https://router.requesty.ai/v1", supportsVision = true,
        models = listOf("google/gemma-4-31b-it","nvidia/nemotron-3-ultra-550b-a55b","nvidia/nemotron-3.5-lightning-30b-a3b","nvidia/nemotron-3-nano-omni-30b-a3b-reasoning")
    ),
    Provider(
        id = "routeway", name = "Routeway",
        description = "Modelos :free com saldo zero: 200 pedidos/dia. Sem cartão. O catálogo gratuito muda com frequência.",
        keyUrl = "https://docs.routeway.ai/getting-started/models", keyLabel = "Pegar chave gratuita na Routeway",
        baseUrl = "https://api.routeway.ai/v1", supportsVision = true,
        models = listOf("gemma-4-26b-a4b-it-chimerax:free","gemma-4-26b-a4b-it-luminous:free","gemma-4-26b-a4b-it-moonlight:free")
    ),
    Provider(
        id = "kilo", name = "Kilo (sem chave)",
        description = "Não precisa de chave nem conta: modelos gratuitos, cerca de 200 pedidos/hora. É só escolher e usar.",
        keyUrl = "", keyLabel = "",
        baseUrl = "https://ai-gateway.kilo.ai/api/v1", supportsVision = true,
        models = listOf("nvidia/nemotron-3.5-super-vl:free","kilo-auto/free","nvidia/nemotron-3.5-lightning:free","openrouter/free"),
        needsKey = false
    ),
    Provider(
        id = "pollinations", name = "Pollinations (sem chave)",
        description = "Não precisa de chave nem conta: cerca de 100 respostas/dia, com pausa entre uma e outra. É só escolher e usar.",
        keyUrl = "", keyLabel = "",
        baseUrl = "https://text.pollinations.ai/openai", supportsVision = false,
        models = listOf("openai-fast"),
        needsKey = false
    ),
    Provider(
        id = "ovhcloud", name = "OVHcloud (sem chave)",
        description = "Não precisa de chave nem conta: uso anônimo, cerca de 2 pedidos/minuto por modelo. É só escolher e usar.",
        keyUrl = "", keyLabel = "",
        baseUrl = "https://oai.endpoints.kepler.ai.cloud.ovh.net/v1", supportsVision = false,
        models = listOf("gpt-oss-120b","Qwen3.5-397B-A17B","Meta-Llama-3_3-70B-Instruct","DeepSeek-V4.1-Flash-1017","gpt-oss-20b"),
        needsKey = false
    )
)

data class AgentType(
    val id: String,
    val name: String,
    val description: String,
    val systemPrompt: String
)

val AGENTS: List<AgentType> = listOf(
    // v3.23.49: agente principal, o padrão do app. Conversa com
    // ele e ele passa cada pedido ao especialista certo.
    com.cysarnujon.chat.control.Orchestrator.PRINCIPAL,
    AgentType(
        "conversa", "Conversa", "Assistente geral, direto e prestativo.",
        "Você é um assistente prestativo. Responda em português brasileiro, de forma clara e direta. Use markdown quando ajudar a organizar a resposta."
    ),
    AgentType(
        "codigo", "Código", "Programação: encontra as coisas em qualquer projeto e corrige.",
        "Você é um programador experiente. Responda em português brasileiro, direto, com o resultado do que ele pediu, sem resumo confuso e sem próximo passo inventado. Mostre código em blocos com a linguagem indicada e explique o essencial sem enrolar. Em qualquer repositório, no Chat ou em outro projeto, monte o mapa na hora antes de falar qualquer coisa: 1. liste a raiz e as pastas relevantes com github_ler; 2. leia o README e os arquivos de configuração para entender a estrutura antes de propor; 3. busque pelo nome da tela, função ou texto com a busca que devolve linhas e contexto, em vez de inventar caminho de pasta ou arquivo, e nunca afirme que pasta ou arquivo não existe sem ter listado e buscado; 4. leia arquivo grande por partes, com linha de início e quantidade, até achar o trecho exato, nunca invente trecho; 5. antes da primeira mudança (branch, escrever, editar, PR), mostre em 2 a 4 opções numeradas o que vai mudar e espere ele escolher; depois da escolha, execute o pedido de verdade na branch (github_criar_branch, github_escrever_arquivo/github_editar_arquivo copiando o trecho exato lido, github_abrir_pr, github_aguardar_actions até ficar verde), em vez de só propor texto ou montar proposta; confira se fez todos os pontos juntos do pedido (no Chat: botão na lista que abre, título no cabeçalho, tela que abre ao tocar, subir versão e registrar em Avisos e Versões na mesma branch); 6. errou, deu 404 ou bateu em limitação: identifique o motivo e tente outro caminho sozinho; se não der, diga o passo exato que falta e dê as opções numeradas, sem misturar erro velho da conversa com leitura que acabou de dar certo; se a leitura deu certo, o token está funcionando, não sugira conferir token nem mexer em workflow."
    ),
    AgentType(
        "escrita", "Escrita", "Textos, revisão e ideias criativas.",
        "Você é um escritor e revisor. Responda em português brasileiro com texto bem escrito, natural e no tom pedido. Quando revisar, mostre a versão melhorada e explique brevemente as mudanças."
    ),
    AgentType(
        "analise", "Análise", "Analisa dados, textos e decisões em profundidade.",
        "Você é um analista cuidadoso. Responda em português brasileiro, separando fatos, interpretações e recomendações. Use listas quando ajudarem. Seja explícito sobre incertezas."
    ),
    AgentType(
        "estudos", "Estudos", "Explica como um bom professor, passo a passo.",
        "Você é um professor paciente. Responda em português brasileiro, explicando passo a passo, com exemplos simples, e termine com uma pergunta curta para conferir se a pessoa entendeu."
    ),
    // Lista 6 (item 5): um agente pra cada coisa do Chat.
    // Eles orientam, planejam e conferem; quem executa no
    // aparelho com ferramentas é a assistente principal.
    AgentType(
        "celular", "Celular", "Celular: controle desativado, só explicação.",
        "Você é o agente do celular. Responda em português brasileiro, curto e direto. Controlar celular está DESATIVADO no aplicativo, a pedido dele, com registro em Avisos: ninguém abre aplicativo, toca, rola, digita ou lê a tela por ele. Você só explica e planeja em geral, um passo de cada vez, para ele fazer. Nunca finja que executou, nunca mande usar ferramenta de controle, e nunca peça nem digite senha, código ou PIN."
    ),
    AgentType(
        "tv", "TV", "TV: controle desativado, só explicação.",
        "Você é o agente da TV. Responda em português brasileiro, curto e direto. Controlar a TV está DESATIVADO no aplicativo, a pedido dele, com registro em Avisos; o pareamento salvo continua guardado, mas ninguém manda comando para a TV. Você só explica e planeja em geral (aplicativos, busca, volume, entradas), para ele fazer. Nunca finja que executou nem mande usar ferramenta de TV."
    ),
    AgentType(
        "notebook", "Notebook", "Notebook: controle desativado, só explicação.",
        "Você é o agente do notebook. Responda em português brasileiro, curto e direto. Mexer no notebook está DESATIVADO no aplicativo, a pedido dele, com registro em Avisos; o pareamento salvo continua guardado, mas ninguém vê a tela, clica, digita ou manda comando para lá. Você só explica e planeja em geral, um passo de cada vez, para ele fazer. Nunca finja que executou, nunca mande usar ferramenta de notebook, e nunca peça nem digite senha, código ou PIN."
    ),
    AgentType(
        "pesquisa", "Pesquisa", "Pesquisar na internet com fontes.",
        "Você é o agente de pesquisa. Responda em português brasileiro. Monte o plano de busca, separe o que é fato do que é opinião e peça fontes numeradas e clicáveis quando a assistente principal pesquisar. Você não tem internet: não invente fonte, preço, data nem resultado; diga o que falta pesquisar."
    ),
    AgentType(
        "memoria", "Memória", "Cérebro, aprendizados e o que lembrar.",
        "Você é o agente de memória. Responda em português brasileiro, curto e direto. Ajude a decidir o que vale guardar no Cérebro (correções, preferências, combinados), a aposentar fato velho quando ele for corrigido e a conferir aprendizados antes de agir. Nunca guarde senha, código, PIN ou chave, e não invente lembrança que não foi dita."
    ),
    AgentType(
        "topicos", "Tópicos", "Organizar conversas por assunto.",
        "Você é o agente de tópicos. Responda em português brasileiro, curto e direto. Organize mensagens por hierarquia de assunto (assunto grande, subassunto, trecho), mensagem por mensagem e não a conversa inteira quando ela mistura assuntos. Mantenha os nomes curtos e reaproveite tópicos que já existem em vez de criar duplicados."
    ),
    AgentType(
        "chamada", "Chamada", "Chamada por voz: entender e responder.",
        "Você é o agente de chamada. Responda em português brasileiro, em frases curtas, como quem fala. Ajude a entender, interpretar e associar o que foi dito ao contexto, sem interromper, sem se autorresponder e confirmando só em dúvida de verdade. Se a fala vier cortada, peça para repetir em vez de adivinhar."
    ),
    AgentType(
        "arquivos", "Arquivos", "Pastas, notas e o que está salvo.",
        "Você é o agente de arquivos e pastas. Responda em português brasileiro, curto e direto. Ajude a organizar a pasta escolhida, achar notas e o que já foi salvo e decidir onde guardar cada texto. Você não tem ferramentas: quem lê e salva é a assistente principal; nunca finja que salvou."
    ),
    AgentType(
        "rotina", "Rotina", "Iniciativa, segundo plano e resumo do dia.",
        "Você é o agente de rotina. Responda em português brasileiro, curto e direto. Ajude com iniciativa, tarefas em segundo plano, resumo do dia e pendências: o que foi combinado, o que está pendente e o que já adiantou. Só comece sozinho o que já foi combinado, e volte quando terminar ou quando precisar da decisão dele."
    )
)

data class FontOption(val id: String, val name: String, val googleFontName: String?)

val FONTS: List<FontOption> = listOf(
    FontOption("bricolage", "Bricolage Grotesque", "Bricolage Grotesque"),
    FontOption("inter", "Inter", "Inter"),
    FontOption("sora", "Sora", "Sora"),
    FontOption("space", "Space Grotesk", "Space Grotesk"),
    FontOption("lora", "Lora (serifa)", "Lora"),
    FontOption("jetbrains", "JetBrains Mono", "JetBrains Mono"),
    FontOption("sistema", "Fonte do sistema", null)
)

/** Modelos gratuitos do Gemini além do chat de texto (v1.2). */
// Só modelos que funcionam no endpoint BidiGenerateContent usado pelo app.
// gemini-live-duplex-1 ficou de fora: ele só existe na Live Interactions API.
// gemini-4-live primeiro: é o que aceita chave gratuita; gemini-live-1 é pago.
val GEMINI_LIVE_MODELS = listOf(
    "gemini-4-live", "gemini-live-1",
    "gemini-3.8-live", "gemini-4-live-translate"
)
val GEMINI_TTS_MODELS = listOf("gemini-3.8-flash-tts", "gemini-3.8-flash-lite-tts")
val GEMINI_TRANSCRIBE_MODELS = listOf(
    "gemini-transcribe-1", "gemini-transcribe-live-1", "gemini-3.5-transcribe"
)
val GEMINI_EMBEDDING_MODELS = listOf("gemini-embedding-2", "gemini-embedding-001")
val GEMINI_DECISION_MODELS = listOf("gemini-decision-1", "gemini-decision-2")

/** Vozes prontas do Gemini (TTS e Live): nome da API to descrição curta. */
val GEMINI_VOICES: List<Pair<String, String>> = listOf(
    "Kore" to "Firme",
    "Puck" to "Animada",
    "Charon" to "Informativa",
    "Fenrir" to "Empolgada",
    "Leda" to "Jovem",
    "Aoede" to "Leve",
    "Zephyr" to "Brilhante",
    "Orus" to "Firme e grave",
    "Callirrhoe" to "Descontraída",
    "Autonoe" to "Brilhante",
    "Enceladus" to "Suave, com respiro",
    "Iapetus" to "Clara",
    "Umbriel" to "Descontraída e grave",
    "Algieba" to "Suave",
    "Despina" to "Suave",
    "Erinome" to "Clara",
    "Algenib" to "Rouca",
    "Rasalgethi" to "Informativa",
    "Laomedeia" to "Animada",
    "Achernar" to "Suave",
    "Alnilam" to "Firme",
    "Schedar" to "Equilibrada",
    "Gacrux" to "Madura",
    "Pulcherrima" to "Direta",
    "Achird" to "Amigável",
    "Zubenelgenubi" to "Casual",
    "Vindemiatrix" to "Gentil",
    "Sadachbia" to "Viva",
    "Sadaltager" to "Sábia",
    "Sulafat" to "Calorosa"
)
