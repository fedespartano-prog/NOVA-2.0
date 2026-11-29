package com.novatwo.assistant.ai;

import com.novatwo.assistant.ai.providers.GeminiProvider;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class GeminiProviderTransportTest {

    private static final class FakeConnection extends HttpURLConnection {
        private final int responseCode;
        private final String responseBody;
        private final ByteArrayOutputStream requestBody = new ByteArrayOutputStream();

        FakeConnection(URL url, int responseCode, String responseBody) {
            super(url);
            this.responseCode = responseCode;
            this.responseBody = responseBody;
        }

        @Override public void connect() { }
        @Override public void disconnect() { }
        @Override public boolean usingProxy() { return false; }
        @Override public OutputStream getOutputStream() { return requestBody; }
        @Override public int getResponseCode() { return responseCode; }

        @Override public InputStream getInputStream() {
            return new ByteArrayInputStream(responseBody.getBytes(StandardCharsets.UTF_8));
        }

        @Override public InputStream getErrorStream() {
            return new ByteArrayInputStream(responseBody.getBytes(StandardCharsets.UTF_8));
        }

        String requestText() {
            return new String(requestBody.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    @Test
    public void automaticFactoryPrefersGeminiThenUsesGroqOnlyWhenGeminiIsMissing() {
        AIManager both = AIProviderFactory.createManager(
                "AUTO", null, null, "fake-gemini-key", "fake-groq-key", null);
        AIManager groqOnly = AIProviderFactory.createManager(
                "AUTO", null, null, null, "fake-groq-key", null);

        assertEquals("GEMINI", both.getProvider().getProviderId());
        assertEquals("GROQ", groqOnly.getProvider().getProviderId());
    }

    @Test
    public void geminiRequestUsesExpectedEndpointHeaderAndPayload() throws Exception {
        AtomicReference<FakeConnection> captured = new AtomicReference<>();
        String json = "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Risposta di prova\"}]}}]}";
        GeminiProvider provider = new GeminiProvider("fake-key-not-real",
                "gemini-3.1-flash-lite", "Gemini", url -> {
                    FakeConnection connection = new FakeConnection(url, 200, json);
                    captured.set(connection);
                    return connection;
                });

        CountDownLatch finished = new CountDownLatch(1);
        AtomicReference<String> answer = new AtomicReference<>();
        AtomicReference<String> error = new AtomicReference<>();
        provider.generateResponse("Ciao NOVA", new AIProvider.ResponseCallback() {
            @Override public void onSuccess(String response) {
                answer.set(response);
                finished.countDown();
            }
            @Override public void onError(String message) {
                error.set(message);
                finished.countDown();
            }
        });

        assertTrue("Gemini mock request timed out", finished.await(10, TimeUnit.SECONDS));
        assertNull(error.get());
        assertEquals("Risposta di prova", answer.get());

        FakeConnection connection = captured.get();
        assertNotNull(connection);
        assertEquals("POST", connection.getRequestMethod());
        assertEquals("/v1beta/models/gemini-3.1-flash-lite:generateContent",
                connection.getURL().getPath());
        assertEquals("fake-key-not-real", connection.getRequestProperty("x-goog-api-key"));
        assertTrue(connection.getRequestProperty("Content-Type").startsWith("application/json"));

        JSONObject payload = new JSONObject(connection.requestText());
        String prompt = payload.getJSONArray("contents").getJSONObject(0)
                .getJSONArray("parts").getJSONObject(0).getString("text");
        assertEquals("Ciao NOVA", prompt);
        assertEquals(2048, payload.getJSONObject("generationConfig").getInt("maxOutputTokens"));
        assertFalse("API key must not be copied into the JSON body",
                connection.requestText().contains("fake-key-not-real"));
    }

    @Test
    public void quotaErrorIsReturnedWithoutRetryOrFallback() throws Exception {
        AtomicReference<FakeConnection> captured = new AtomicReference<>();
        GeminiProvider provider = new GeminiProvider("fake-key-not-real",
                "gemini-3.1-flash-lite", "Gemini", url -> {
                    FakeConnection connection = new FakeConnection(url, 429,
                            "{\"error\":{\"message\":\"quota exceeded\"}}");
                    captured.set(connection);
                    return connection;
                });

        CountDownLatch finished = new CountDownLatch(1);
        AtomicReference<String> error = new AtomicReference<>();
        provider.generateResponse("Ciao", new AIProvider.ResponseCallback() {
            @Override public void onSuccess(String response) { fail("Unexpected success"); }
            @Override public void onError(String message) {
                error.set(message);
                finished.countDown();
            }
        });

        assertTrue("Gemini quota response timed out", finished.await(10, TimeUnit.SECONDS));
        assertNotNull(error.get());
        assertTrue(error.get().contains("HTTP 429"));
        assertTrue(error.get().contains("quota"));
        assertNotNull(captured.get());
    }
}
