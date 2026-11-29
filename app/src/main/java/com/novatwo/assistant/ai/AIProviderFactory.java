package com.novatwo.assistant.ai;

import com.novatwo.assistant.ai.providers.DeepSeekProvider;
import com.novatwo.assistant.ai.providers.GeminiProvider;
import com.novatwo.assistant.ai.providers.GrokProvider;
import com.novatwo.assistant.ai.providers.OpenAIProvider;

import java.util.ArrayList;
import java.util.List;

/** Creates only configured providers. AUTO order is Grok, DeepSeek, Gemini, OpenAI. */
public final class AIProviderFactory {
    private AIProviderFactory() { }

    public static AIManager createManager(
            String preferredProvider,
            String openAIKey,
            String deepSeekKey,
            String geminiKey,
            String groqKey,
            String grokKey) {

        List<AIProvider> available = new ArrayList<>();
        addIfPresent(available, grokKey, "GROK");
        addIfPresent(available, deepSeekKey, "DEEPSEEK");
        addIfPresent(available, geminiKey, "GEMINI");
        addIfPresent(available, openAIKey, "OPENAI");

        AIManager manager = new AIManager();
        manager.setProviders(available, preferredProvider);
        return manager;
    }

    private static void addIfPresent(List<AIProvider> providers, String key, String type) {
        if (key == null || key.trim().isEmpty()) return;
        switch (type) {
            case "GROK":
                providers.add(new GrokProvider(key.trim()));
                break;
            case "DEEPSEEK":
                providers.add(new DeepSeekProvider(key.trim()));
                break;
            case "GEMINI":
                providers.add(new GeminiProvider(key.trim()));
                break;
            case "OPENAI":
                providers.add(new OpenAIProvider(key.trim()));
                break;
        }
    }
}