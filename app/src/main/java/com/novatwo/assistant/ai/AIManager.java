package com.novatwo.assistant.ai;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AIManager {
    private final Map<String, AIProvider> providers = new LinkedHashMap<>();
    private String preferredProvider = "GROQ";

    public AIManager() { }

    public void setProvider(AIProvider provider) {
        providers.clear();
        if (provider != null) providers.put(canonical(provider.getProviderName()), provider);
    }

    public void setProviders(List<AIProvider> availableProviders, String preference) {
        providers.clear();
        if (availableProviders != null) {
            for (AIProvider provider : availableProviders) {
                if (provider != null && provider.getProviderName() != null) {
                    providers.put(canonical(provider.getProviderName()), provider);
                }
            }
        }
        setPreferredProvider(preference);
    }

    private String canonical(String name) {
        String value = name == null ? "" : name.trim().toUpperCase(java.util.Locale.ROOT);
        if (value.startsWith("GROQ")) return "GROQ";
        if (value.startsWith("DEEPSEEK")) return "DEEPSEEK";
        if (value.startsWith("GEMINI")) return "GEMINI";
        if (value.startsWith("OPENAI")) return "OPENAI";
        return value;
    }

    public void setPreferredProvider(String preference) {
        preferredProvider = preference == null || preference.trim().isEmpty()
                ? "GROQ" : preference.trim().toUpperCase(java.util.Locale.ROOT);
    }

    public String getPreferredProvider() { return preferredProvider; }

    public AIProvider getProvider() {
        if (!"AUTO".equals(preferredProvider)) return providers.get(canonical(preferredProvider));
        for (String name : new String[]{"GROQ", "DEEPSEEK", "GEMINI", "OPENAI"}) {
            AIProvider provider = providers.get(name);
            if (provider != null) return provider;
        }
        return null;
    }

    public boolean isProviderAvailable() { return getProvider() != null; }

    public void sendMessage(String prompt, AIProvider.ResponseCallback callback) {
        if (callback == null) return;
        if (prompt == null || prompt.trim().isEmpty()) {
            callback.onError("Il messaggio non può essere vuoto.");
            return;
        }
        AIProvider provider = getProvider();
        if (provider == null) {
            callback.onError("Il provider selezionato non è configurato. Inserisci la relativa chiave API nelle impostazioni.");
            return;
        }
        try {
            provider.generateResponse(prompt.trim(), callback);
        } catch (Exception e) {
            String detail = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            callback.onError("Errore " + provider.getProviderName() + ": " + detail);
        }
    }
}