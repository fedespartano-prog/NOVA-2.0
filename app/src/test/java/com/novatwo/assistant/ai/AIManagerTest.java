package com.novatwo.assistant.ai;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

public class AIManagerTest {

    private static final class FakeProvider implements AIProvider {
        private final String id;
        private final AtomicInteger calls = new AtomicInteger();

        FakeProvider(String id) { this.id = id; }

        @Override public String getProviderName() { return id; }
        @Override public String getProviderId() { return id; }

        @Override public void generateResponse(String prompt, ResponseCallback callback) {
            calls.incrementAndGet();
            callback.onSuccess("ok:" + prompt);
        }
    }

    @Test public void explicitProviderDoesNotFallbackWhenMissing() {
        FakeProvider gemini = new FakeProvider("GEMINI");
        AIManager manager = new AIManager();
        manager.setProviders(Collections.singletonList(gemini), "GROQ");

        assertFalse(manager.isProviderAvailable());
        assertNull(manager.getProvider());
        assertEquals(0, gemini.calls.get());
    }

    @Test public void autoUsesFirstAllowedProviderInConfiguredOrder() {
        FakeProvider gemini = new FakeProvider("GEMINI");
        FakeProvider groq = new FakeProvider("GROQ");
        AIManager manager = new AIManager();
        manager.setProviders(Arrays.asList(gemini, groq), "AUTO");

        assertSame(gemini, manager.getProvider());
    }

    @Test public void requestGoesOnlyToTheExplicitlySelectedProvider() {
        FakeProvider gemini = new FakeProvider("GEMINI");
        FakeProvider groq = new FakeProvider("GROQ");
        AIManager manager = new AIManager();
        manager.setProviders(Arrays.asList(gemini, groq), "GROQ");

        final String[] response = new String[1];
        manager.sendMessage("ciao", new AIProvider.ResponseCallback() {
            @Override public void onSuccess(String value) { response[0] = value; }
            @Override public void onError(String error) { fail(error); }
        });

        assertEquals("ok:ciao", response[0]);
        assertEquals(0, gemini.calls.get());
        assertEquals(1, groq.calls.get());
    }

    @Test public void emptyPromptNeverCallsProvider() {
        FakeProvider gemini = new FakeProvider("GEMINI");
        AIManager manager = new AIManager();
        manager.setProviders(Collections.singletonList(gemini), "GEMINI");
        final String[] error = new String[1];

        manager.sendMessage("  ", new AIProvider.ResponseCallback() {
            @Override public void onSuccess(String value) { fail("Unexpected success"); }
            @Override public void onError(String value) { error[0] = value; }
        });

        assertNotNull(error[0]);
        assertEquals(0, gemini.calls.get());
    }
}
