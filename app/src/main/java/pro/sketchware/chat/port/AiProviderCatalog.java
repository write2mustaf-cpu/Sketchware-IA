package pro.sketchware.chat.port;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Real provider endpoints that the generic OpenAI-compatible, Anthropic, and Gemini clients can reach. */
public final class AiProviderCatalog {
    public static final class Definition {
        public final String id;
        public final String name;
        public final String type;
        public final String baseUrl;
        public final String helpUrl;
        public final String group;
        public final boolean local;

        Definition(String id, String name, String type, String baseUrl, String helpUrl,
                   String group, boolean local) {
            this.id = id;
            this.name = name;
            this.type = type;
            this.baseUrl = baseUrl;
            this.helpUrl = helpUrl;
            this.group = group;
            this.local = local;
        }
    }

    private static final List<Definition> PROVIDERS;

    static {
        List<Definition> list = new ArrayList<>();
        list.add(new Definition("openai", "OpenAI", "openai",
                "https://api.openai.com/v1", "https://platform.openai.com/api-keys", "global", false));
        list.add(new Definition("anthropic", "Anthropic", "anthropic",
                "https://api.anthropic.com/v1", "https://console.anthropic.com/settings/keys", "global", false));
        list.add(new Definition("gemini", "Google Gemini", "gemini",
                "https://generativelanguage.googleapis.com/v1beta", "https://aistudio.google.com/apikey", "global", false));
        list.add(new Definition("deepseek", "DeepSeek", "openai",
                "https://api.deepseek.com/v1", "https://platform.deepseek.com/api_keys", "global", false));
        list.add(new Definition("grok_xai", "xAI Grok", "openai",
                "https://api.x.ai/v1", "https://console.x.ai", "global", false));
        list.add(new Definition("mistral", "Mistral AI", "openai",
                "https://api.mistral.ai/v1", "https://console.mistral.ai/api-keys", "global", false));
        list.add(new Definition("groq", "Groq", "openai",
                "https://api.groq.com/openai/v1", "https://console.groq.com/keys", "global", false));
        list.add(new Definition("together", "Together AI", "openai",
                "https://api.together.xyz/v1", "https://api.together.ai/settings/api-keys", "global", false));
        list.add(new Definition("fireworks", "Fireworks AI", "openai",
                "https://api.fireworks.ai/inference/v1", "https://fireworks.ai/account/api-keys", "global", false));
        list.add(new Definition("cerebras", "Cerebras", "openai",
                "https://api.cerebras.ai/v1", "https://cloud.cerebras.ai", "global", false));
        list.add(new Definition("sambanova", "SambaNova", "openai",
                "https://api.sambanova.ai/v1", "https://cloud.sambanova.ai/apis", "global", false));
        list.add(new Definition("perplexity", "Perplexity", "openai",
                "https://api.perplexity.ai", "https://www.perplexity.ai/settings/api", "global", false));
        list.add(new Definition("openrouter", "OpenRouter", "openai",
                "https://openrouter.ai/api/v1", "https://openrouter.ai/keys", "global", false));
        list.add(new Definition("huggingface", "Hugging Face", "openai",
                "https://router.huggingface.co/v1", "https://huggingface.co/settings/tokens", "global", false));
        list.add(new Definition("nvidia", "NVIDIA NIM", "openai",
                "https://integrate.api.nvidia.com/v1", "https://build.nvidia.com", "global", false));
        list.add(new Definition("qwen", "Qwen (DashScope)", "openai",
                "https://dashscope.aliyuncs.com/compatible-mode/v1", "https://bailian.console.aliyun.com", "china", false));
        list.add(new Definition("zhipu", "Zhipu AI / GLM", "openai",
                "https://open.bigmodel.cn/api/paas/v4", "https://open.bigmodel.cn/usercenter/apikeys", "china", false));
        list.add(new Definition("moonshot", "Moonshot AI / Kimi", "openai",
                "https://api.moonshot.cn/v1", "https://platform.moonshot.cn/console/api-keys", "china", false));
        list.add(new Definition("minimax", "MiniMax", "openai",
                "https://api.minimax.io/v1", "https://platform.minimaxi.com/user-center/basic-information", "china", false));
        list.add(new Definition("siliconflow", "SiliconFlow", "openai",
                "https://api.siliconflow.cn/v1", "https://cloud.siliconflow.cn/account/ak", "china", false));
        list.add(new Definition("novita", "Novita AI", "openai",
                "https://api.novita.ai/v3/openai", "https://novita.ai/settings/key-management", "global", false));
        list.add(new Definition("ai21", "AI21 Labs", "openai",
                "https://api.ai21.com/studio/v1", "https://studio.ai21.com/account/api-key", "global", false));
        list.add(new Definition("ollama", "Ollama (local)", "ollama",
                "http://127.0.0.1:11434", "https://ollama.com/download", "local", true));
        list.add(new Definition("lm_studio", "LM Studio (local)", "lm_studio",
                "http://127.0.0.1:1234/v1", "https://lmstudio.ai", "local", true));
        PROVIDERS = Collections.unmodifiableList(list);
    }

    private AiProviderCatalog() {
    }

    public static List<Definition> all() {
        return PROVIDERS;
    }

    public static Definition find(String providerId) {
        if (providerId == null) return null;
        String normalized = providerId.trim().toLowerCase(Locale.US);
        for (Definition definition : PROVIDERS) {
            if (definition.id.equals(normalized)) return definition;
        }
        return null;
    }

    public static boolean contains(String providerId) {
        return find(providerId) != null;
    }

    public static String typeForId(String providerId) {
        Definition definition = find(providerId);
        return definition == null ? null : definition.type;
    }

    public static String baseUrlForId(String providerId) {
        Definition definition = find(providerId);
        return definition == null ? null : definition.baseUrl;
    }

    public static String nameForId(String providerId) {
        Definition definition = find(providerId);
        return definition == null ? providerId : definition.name;
    }

    public static String helpUrlForId(String providerId) {
        Definition definition = find(providerId);
        return definition == null ? "" : definition.helpUrl;
    }
}
