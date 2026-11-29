package com.novatwo.assistant.ai;

public final class AIProviderRouter {
    private AIProviderRouter() { }

    /** Free-only routing: the legacy paid API providers are never returned. */
    public static AIProvider selectProvider(
            String preferredProvider,
            AIProvider openAI,
            AIProvider deepSeek,
            AIProvider gemini) {

        if ("GEMINI".equalsIgnoreCase(preferredProvider == null ? "" : preferredProvider.trim())) {
            return gemini;
        }
        return null;
    }
}
