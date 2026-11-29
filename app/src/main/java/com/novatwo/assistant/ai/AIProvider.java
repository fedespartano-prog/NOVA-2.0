
package com.novatwo.assistant.ai;

public interface AIProvider {

    String getProviderName();

    /** Stable machine identifier, independent from the display label. */
    default String getProviderId() {
        String name = getProviderName();
        return name == null ? "" : name.trim().toUpperCase(java.util.Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "_");
    }

    void generateResponse(
            String prompt,
            ResponseCallback callback
    );

    interface ResponseCallback {

        void onSuccess(String response);

        void onError(String error);
    }
}
