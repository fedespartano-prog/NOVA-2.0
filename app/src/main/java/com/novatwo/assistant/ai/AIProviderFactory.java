package com.novatwo.assistant.ai;

import com.novatwo.assistant.ai.providers.GroqProvider;
import com.novatwo.assistant.ai.providers.GrokProvider;

public final class AIProviderFactory {
    private AIProviderFactory() { }

    /** Build NOVA with exactly one explicitly selected provider; no paid fallback. */
    public static AIManager createManager(
            String preferredProvider,
            String openAIKey,
            String deepSeekKey,
            String geminiKey,
            String groqKey,
            String grokKey) {

        AIManager manager = new AIManager();
        String selected = preferredProvider == null ? "" : preferredProvider.trim().toUpperCase();
        if ("GROK".equals(selected)) {
            manager.setProvider(grokKey == null || grokKey.trim().isEmpty()
                    ? null : new GrokProvider(grokKey.trim()));
        } else if ("GROQ".equals(selected)) {
            manager.setProvider(groqKey == null || groqKey.trim().isEmpty()
                    ? null : new GroqProvider(groqKey.trim()));
        } else {
            manager.setProvider(null);
        }
        manager.setPreferredProvider(selected);
        return manager;
    }
}
