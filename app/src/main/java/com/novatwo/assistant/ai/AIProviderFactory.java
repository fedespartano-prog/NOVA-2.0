package com.novatwo.assistant.ai;

import com.novatwo.assistant.ai.providers.GeminiProvider;
import com.novatwo.assistant.ai.providers.GroqProvider;

import java.util.ArrayList;
import java.util.List;

public final class AIProviderFactory {
    private AIProviderFactory() { }

    /**
     * Creates only the explicitly selected free-tier-capable provider.
     * AUTO prefers Gemini, then Groq. It never routes to DeepSeek/OpenAI/Grok,
     * because those API routes are not guaranteed to be zero-cost.
     */
    public static AIManager createManager(
            String preferredProvider,
            String openAIKey,
            String deepSeekKey,
            String geminiKey,
            String groqKey,
            String grokKey) {

        String selected = preferredProvider == null || preferredProvider.trim().isEmpty()
                ? "AUTO" : preferredProvider.trim().toUpperCase(java.util.Locale.ROOT);

        List<AIProvider> available = new ArrayList<>();
        boolean hasGemini = geminiKey != null && !geminiKey.trim().isEmpty();
        boolean hasGroq = groqKey != null && !groqKey.trim().isEmpty();

        if ("AUTO".equals(selected)) {
            if (hasGemini) available.add(new GeminiProvider(geminiKey.trim()));
            if (hasGroq) available.add(new GroqProvider(groqKey.trim()));
        } else if ("GEMINI".equals(selected) && hasGemini) {
            available.add(new GeminiProvider(geminiKey.trim()));
        } else if ("GROQ".equals(selected) && hasGroq) {
            available.add(new GroqProvider(groqKey.trim()));
        }

        AIManager manager = new AIManager();
        manager.setProviders(available, selected);
        return manager;
    }
}
