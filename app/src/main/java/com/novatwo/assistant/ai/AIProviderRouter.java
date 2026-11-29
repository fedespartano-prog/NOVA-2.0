package com.novatwo.assistant.ai;

import java.util.LinkedHashMap;
import java.util.Map;

public final class AIProviderRouter {
    private AIProviderRouter() { }

    /** Returns only the requested provider. Missing/unknown choices never fall back. */
    public static AIProvider selectProvider(
            String preferredProvider,
            AIProvider openAI,
            AIProvider deepSeek,
            AIProvider gemini) {

        if (preferredProvider == null || preferredProvider.trim().isEmpty()
                || "AUTO".equalsIgnoreCase(preferredProvider.trim())) {
            return null;
        }

        Map<String, AIProvider> providers = new LinkedHashMap<>();
        providers.put("OPENAI", openAI);
        providers.put("DEEPSEEK", deepSeek);
        providers.put("GEMINI", gemini);
        return providers.get(preferredProvider.trim().toUpperCase(java.util.Locale.ROOT));
    }
}
