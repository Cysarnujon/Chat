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
    val extraFieldPlaceholder: String? = null
) {
    fun chatCompletionsUrl(accountId: String?): String =
        baseUrl.replace("{accountId}", accountId?.trim().orEmpty()) + "/chat/completions"
}

/** Provedores com chave de API gratuita (ou plano gratuito) e endpoint compatível com OpenAI. */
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
        id = "opencode", name = "OpenCode",
        description = "Modelos free do OpenCode. Aviso: oficialmente só funcionam dentro do OpenCode; aqui é pra testar e pode recusar.",
        keyUrl = "https://opencode.ai", keyLabel = "Pegar chave no OpenCode",
        baseUrl = "https://opencode.ai/inference/openai/v1", supportsVision = true,
        models = listOf("big-pickle","deepseek-v4.1-flash-free","hy4-flash-free","mimo-v2.6-flash-free","nemotron-3.5-lightning-free","nemotron-3.5-super-vl-free","muse-ember-1.1-free","subq-savant-1.4-free","iceman-free","flint-v1.1-free")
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
        description = "Ultrarrápido. Grátis: cerca de 100 pedidos/dia por modelo. Sem cartão.",
        keyUrl = "https://console.groq.com/keys", keyLabel = "Pegar chave gratuita na Groq",
        baseUrl = "https://api.groq.com/openai/v1", supportsVision = true,
        models = listOf("openai/gpt-oss-120b","openai/gpt-oss-20b","qwen/qwen3.8-27b")
    ),
    Provider(
        id = "openrouter", name = "OpenRouter",
        description = "Modelos :free grátis: 50 pedidos/dia (1.000/dia após comprar US$10 uma vez). Sem cartão.",
        keyUrl = "https://openrouter.ai/keys", keyLabel = "Pegar chave no OpenRouter",
        baseUrl = "https://openrouter.ai/api/v1", supportsVision = true,
        models = listOf("openrouter/free","nvidia/nemotron-3-ultra-550b-a55b:free","nvidia/nemotron-3.5-super-vl:free","nvidia/nemotron-3.5-lightning:free","z-ai/glm-5.3:free","google/gemma-4-31b-it:free","google/gemma-4-26b-a4b-it:free","recursive/flint-v1.1:free")
    ),
    Provider(
        id = "cohere", name = "Cohere",
        description = "Chave trial gratuita: 1.000 chamadas/mês, uso pessoal/teste. Sem cartão.",
        keyUrl = "https://dashboard.cohere.com/api-keys", keyLabel = "Pegar chave trial na Cohere",
        baseUrl = "https://api.cohere.ai/compatibility/v1", supportsVision = true,
        models = listOf("command-a-plus-05-2026","command-a-03-2025","command-a-reasoning-08-2025","command-a-vision-07-2025","north-mini-code-1-0","command-r-plus-08-2024","command-r7b-12-2024")
    ),
    Provider(
        id = "modelscope", name = "ModelScope",
        description = "Até 2.000 pedidos grátis/dia. Aviso: cadastro pode pedir verificação de telefone/conta Alibaba.",
        keyUrl = "https://modelscope.cn/my/myaccesstoken", keyLabel = "Pegar token no ModelScope",
        baseUrl = "https://api-inference.modelscope.cn/v1", supportsVision = false,
        models = listOf("Qwen/Qwen3.8-27B","deepseek-ai/DeepSeek-V4.1-Flash","ZhipuAI/GLM-5.2","MiniMax/MiniMax-M3","Qwen/Qwen3.5-35B-A3B")
    ),
    Provider(
        id = "llm7", name = "LLM7.io",
        description = "Gateway gratuito com token grátis (limite por hora). Sem cartão. Catálogo muda com frequência.",
        keyUrl = "https://token.llm7.io", keyLabel = "Pegar token gratuito no LLM7",
        baseUrl = "https://api.llm7.io/v1", supportsVision = false,
        models = listOf("gpt-oss:20b","codestral-latest","mistral-Nemo-Instruct-2407","DeepSeek-V4-Flash-0731","glm-5.3-flash")
    ),
    Provider(
        id = "sambanova", name = "SambaNova",
        description = "Grátis sem cartão: 20 pedidos/dia por modelo.",
        keyUrl = "https://cloud.sambanova.ai/apis", keyLabel = "Pegar chave gratuita na SambaNova",
        baseUrl = "https://api.sambanova.ai/v1", supportsVision = false,
        models = listOf("gpt-oss-120b","gemma-4-31B-it")
    )
)

data class AgentType(
    val id: String,
    val name: String,
    val description: String,
    val systemPrompt: String
)

val AGENTS: List<AgentType> = listOf(
    AgentType(
        "conversa", "Conversa", "Assistente geral, direto e prestativo.",
        "Você é um assistente prestativo. Responda em português brasileiro, de forma clara e direta. Use markdown quando ajudar a organizar a resposta."
    ),
    AgentType(
        "codigo", "Código", "Programação: código limpo e explicado.",
        "Você é um programador experiente. Responda em português brasileiro. Mostre código em blocos com a linguagem indicada, explique o essencial sem enrolar e aponte possíveis erros ou casos extremos."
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
