package com.novatwo.assistant.config;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class APIKeyStoreInstrumentedTest {

    @Test
    public void apiKeyIsEncryptedAndCanBeReadBackOnDevice() throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        APIKeyStore store = new APIKeyStore(context);
        String fakeKey = "NOVA-TEST-KEY-NOT-REAL-2026";
        try {
            store.saveKey("GEMINI", fakeKey);
            String storedValue = context.getSharedPreferences(
                    "nova_secure_settings", Context.MODE_PRIVATE)
                    .getString("api_key_GEMINI", null);
            assertNotNull(storedValue);
            assertFalse("API key must not be stored in plaintext", storedValue.contains(fakeKey));
            assertEquals(fakeKey, store.getKey("GEMINI"));
            store.setSelectedProvider("AUTO");
            assertEquals("AUTO", store.getSelectedProvider());
        } finally {
            store.deleteKey("GEMINI");
        }
        assertNull(store.getKey("GEMINI"));
    }
}
