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
        id = "gemini",
        name = "Google Gemini",
        description = "Modelos Gemini com cota gratuita generosa no Google AI Studio.",
        keyUrl = "https://aistudio.google.com/apikey",
        keyLabel = "Pegar chave gratuita no AI Studio",
        baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
        supportsVision = true,
        models = listOf(
            "gemini-helium", "gemini-4-hydrogen", "gemini-3.8-flash",
            "gemini-3.6-flash", "gemini-3.5-flash-lite", "gemini-3.1-flash-lite",
            "gemma-4-31b-it", "gemma-4-26b-a4b-it"
        )
    ),
    Provider(
        id = "groq",
        name = "Groq",
        description = "Inferência ultrarrápida de modelos abertos (Llama, Qwen e outros).",
        keyUrl = "https://console.groq.com/keys",
        keyLabel = "Pegar chave gratuita na Groq",
        baseUrl = "https://api.groq.com/openai/v1",
        supportsVision = true,
        models = listOf(
            "llama-3.3-70b-versatile", "llama-3.1-8b-instant", "qwen/qwen3-32b",
            "meta-llama/llama-4-scout-17b-16e-instruct"
        )
    ),
    Provider(
        id = "openrouter",
        name = "OpenRouter",
        description = "Um só cadastro para vários modelos, incluindo opções gratuitas (sufixo :free).",
        keyUrl = "https://openrouter.ai/keys",
        keyLabel = "Pegar chave no OpenRouter",
        baseUrl = "https://openrouter.ai/api/v1",
        supportsVision = true,
        models = listOf(
            "deepseek/deepseek-chat-v3-0324:free",
            "meta-llama/llama-3.3-70b-instruct:free",
            "google/gemini-2.0-flash-exp:free",
            "qwen/qwen3-235b-a22b:free"
        )
    ),
    Provider(
        id = "cerebras",
        name = "Cerebras",
        description = "Modelos abertos rodando muito rápido, com plano gratuito.",
        keyUrl = "https://cloud.cerebras.ai/platform/",
        keyLabel = "Pegar chave gratuita na Cerebras",
        baseUrl = "https://api.cerebras.ai/v1",
        supportsVision = false,
        models = listOf("llama-3.3-70b", "llama3.1-8b", "qwen-3-32b")
    ),
    Provider(
        id = "mistral",
        name = "Mistral AI",
        description = "Modelos Mistral com plano gratuito (La Plateforme).",
        keyUrl = "https://console.mistral.ai/api-keys/",
        keyLabel = "Pegar chave na Mistral",
        baseUrl = "https://api.mistral.ai/v1",
        supportsVision = true,
        models = listOf("mistral-small-latest", "mistral-medium-latest", "codestral-latest", "open-mistral-nemo")
    ),
    Provider(
        id = "github-models",
        name = "GitHub Models",
        description = "Modelos da OpenAI, Meta e outros usando um token do GitHub (PAT).",
        keyUrl = "https://github.com/settings/tokens",
        keyLabel = "Criar token no GitHub",
        baseUrl = "https://models.github.ai/inference",
        supportsVision = true,
        models = listOf(
            "openai/gpt-4o-mini", "openai/gpt-4o",
            "meta/Llama-3.3-70B-Instruct", "deepseek/DeepSeek-V3-0324"
        )
    ),
    Provider(
        id = "huggingface",
        name = "Hugging Face",
        description = "Roteador de inferência com créditos gratuitos mensais.",
        keyUrl = "https://huggingface.co/settings/tokens",
        keyLabel = "Pegar token no Hugging Face",
        baseUrl = "https://router.huggingface.co/v1",
        supportsVision = false,
        models = listOf(
            "meta-llama/Llama-3.3-70B-Instruct", "Qwen/Qwen3-32B",
            "deepseek-ai/DeepSeek-V3-0324"
        )
    ),
    Provider(
        id = "sambanova",
        name = "SambaNova",
        description = "Modelos abertos rápidos com camada gratuita.",
        keyUrl = "https://cloud.sambanova.ai/apis",
        keyLabel = "Pegar chave gratuita na SambaNova",
        baseUrl = "https://api.sambanova.ai/v1",
        supportsVision = true,
        models = listOf("Meta-Llama-3.3-70B-Instruct", "Meta-Llama-3.1-8B-Instruct", "Qwen3-32B")
    ),
    Provider(
        id = "cloudflare",
        name = "Cloudflare Workers AI",
        description = "Cota gratuita diária. Precisa do token e do ID da conta Cloudflare.",
        keyUrl = "https://dash.cloudflare.com/profile/api-tokens",
        keyLabel = "Criar token na Cloudflare",
        baseUrl = "https://api.cloudflare.com/client/v4/accounts/{accountId}/ai/v1",
        supportsVision = false,
        models = listOf(
            "@cf/meta/llama-3.3-70b-instruct-fp8-fast",
            "@cf/meta/llama-3.1-8b-instruct",
            "@cf/qwen/qwen2.5-coder-32b-instruct"
        ),
        extraFieldLabel = "ID da conta Cloudflare",
        extraFieldPlaceholder = "Cole o ID da conta"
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
val GEMINI_LIVE_MODELS = listOf(
    "gemini-live-1", "gemini-live-duplex-1", "gemini-4-live",
    "gemini-3.8-live", "gemini-4-live-translate"
)
val GEMINI_TTS_MODELS = listOf("gemini-3.8-flash-tts", "gemini-3.8-flash-lite-tts")
val GEMINI_TRANSCRIBE_MODELS = listOf(
    "gemini-transcribe-1", "gemini-transcribe-live-1", "gemini-3.5-transcribe"
)
val GEMINI_EMBEDDING_MODELS = listOf("gemini-embedding-2", "gemini-embedding-001")
val GEMINI_DECISION_MODELS = listOf("gemini-decision-1", "gemini-decision-2")
