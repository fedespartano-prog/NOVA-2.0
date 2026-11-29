package com.novatwo.assistant.ai;

import org.junit.Test;

import static org.junit.Assert.*;

public class AIProviderFactoryTest {

    @Test
    public void paidApiProvidersRemainDisabledEvenWhenKeysArePresent() {
        AIManager openAi = AIProviderFactory.createManager(
                "OPENAI", "fake-openai-key", "fake-deepseek-key",
                "fake-gemini-key", "fake-groq-key", "fake-grok-key");
        AIManager deepSeek = AIProviderFactory.createManager(
                "DEEPSEEK", "fake-openai-key", "fake-deepseek-key",
                "fake-gemini-key", "fake-groq-key", "fake-grok-key");
        AIManager grok = AIProviderFactory.createManager(
                "GROK", "fake-openai-key", "fake-deepseek-key",
                "fake-gemini-key", "fake-groq-key", "fake-grok-key");

        assertFalse(openAi.isProviderAvailable());
        assertFalse(deepSeek.isProviderAvailable());
        assertFalse(grok.isProviderAvailable());
    }

    @Test
    public void explicitProviderWithMissingKeyDoesNotUseAnotherKey() {
        AIManager manager = AIProviderFactory.createManager(
                "GEMINI", null, null, null, "fake-groq-key", null);

        assertFalse(manager.isProviderAvailable());
        assertNull(manager.getProvider());
    }

    @Test
    public void routerNeverFallsBackToAProviderDifferentFromTheSelection() {
        AIProvider openAi = new StubProvider("OPENAI");
        AIProvider deepSeek = new StubProvider("DEEPSEEK");
        AIProvider gemini = new StubProvider("GEMINI");

        assertNull(AIProviderRouter.selectProvider("AUTO", openAi, deepSeek, gemini));
        assertNull(AIProviderRouter.selectProvider("UNKNOWN", openAi, deepSeek, gemini));
        assertNull(AIProviderRouter.selectProvider("OPENAI", openAi, deepSeek, gemini));
        assertNull(AIProviderRouter.selectProvider("DEEPSEEK", openAi, deepSeek, gemini));
        assertSame(gemini, AIProviderRouter.selectProvider("GEMINI", openAi, deepSeek, gemini));
    }

    private static final class StubProvider implements AIProvider {
        private final String id;
        StubProvider(String id) { this.id = id; }
        @Override public String getProviderName() { return id; }
        @Override public String getProviderId() { return id; }
        @Override public void generateResponse(String prompt, ResponseCallback callback) {
            callback.onSuccess("ok");
        }
    }
}
