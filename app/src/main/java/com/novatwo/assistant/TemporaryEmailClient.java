package com.novatwo.assistant;

import android.content.Context;

import com.novatwo.assistant.config.APIKeyStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;

public final class TemporaryEmailClient {
    private static final String BASE = "https://api.mail.tm";
    private static final String STORE_KEY = "TEMPMAIL";
    private final APIKeyStore keyStore;

    public static final class Inbox {
        public final String id;
        public final String address;
        public final String password;
        public final String token;

        Inbox(String id, String address, String password, String token) {
            this.id = id;
            this.address = address;
            this.password = password;
            this.token = token;
        }
    }

    public TemporaryEmailClient(Context context) {
        keyStore = new APIKeyStore(context.getApplicationContext());
    }

    public Inbox loadInbox() throws Exception {
        String saved = keyStore.getKey(STORE_KEY);
        if (saved == null || saved.trim().isEmpty()) return null;
        JSONObject data = new JSONObject(saved);
        return new Inbox(data.getString("id"), data.getString("address"),
                data.getString("password"), data.getString("token"));
    }

    public Inbox createInbox() throws Exception {
        JSONObject domainsResponse = request("GET", "/domains", null, null);
        JSONArray domains = domainsResponse.optJSONArray("hydra:member");
        if (domains == null || domains.length() == 0) {
            throw new IllegalStateException("Il servizio non ha restituito domini disponibili.");
        }
        String domain = null;
        for (int i = 0; i < domains.length(); i++) {
            JSONObject item = domains.optJSONObject(i);
            if (item != null && item.optBoolean("isActive", false)
                    && !item.optBoolean("isPrivate", true)) {
                domain = item.optString("domain", "");
                if (!domain.isEmpty()) break;
            }
        }
        if (domain == null || domain.isEmpty()) {
            throw new IllegalStateException("Nessun dominio pubblico attivo disponibile.");
        }

        String address = "nova" + randomText(12) + "@" + domain;
        String password = randomText(32);
        JSONObject create = new JSONObject();
        create.put("address", address);
        create.put("password", password);
        JSONObject account = request("POST", "/accounts", create, null);
        String id = account.optString("id", "");
        if (id.isEmpty()) throw new IllegalStateException("Il servizio non ha confermato la creazione della casella.");

        JSONObject login = new JSONObject();
        login.put("address", address);
        login.put("password", password);
        JSONObject tokenResponse = request("POST", "/token", login, null);
        String token = tokenResponse.optString("token", "");
        if (token.isEmpty()) throw new IllegalStateException("Casella creata ma autenticazione non riuscita.");

        JSONObject saved = new JSONObject();
        saved.put("id", id);
        saved.put("address", address);
        saved.put("password", password);
        saved.put("token", token);
        keyStore.saveKey(STORE_KEY, saved.toString());
        return new Inbox(id, address, password, token);
    }

    public JSONArray listMessages(Inbox inbox) throws Exception {
        JSONObject response = request("GET", "/messages?page=1", null, inbox.token);
        JSONArray messages = response.optJSONArray("hydra:member");
        return messages == null ? new JSONArray() : messages;
    }

    public JSONObject readMessage(Inbox inbox, String messageId) throws Exception {
        if (messageId == null || !messageId.matches("[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException("Identificativo messaggio non valido.");
        }
        return request("GET", "/messages/" + messageId, null, inbox.token);
    }

    public void deleteInbox(Inbox inbox) throws Exception {
        request("DELETE", "/accounts/" + inbox.id, null, inbox.token);
        keyStore.deleteKey(STORE_KEY);
    }

    private JSONObject request(String method, String path, JSONObject body, String token)
            throws Exception {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(BASE + path).openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(20000);
            connection.setRequestProperty("Accept", "application/json");
            if (token != null && !token.isEmpty()) {
                connection.setRequestProperty("Authorization", "Bearer " + token);
            }
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json");
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(bytes);
                }
            }
            int status = connection.getResponseCode();
            if (status == 204) return new JSONObject();
            InputStream stream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            String response = stream == null ? "" : readAll(stream);
            if (status < 200 || status >= 300) {
                throw new IllegalStateException("Servizio email HTTP " + status
                        + (response.isEmpty() ? "" : ": " + response));
            }
            return response.trim().isEmpty() ? new JSONObject() : new JSONObject(response);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private String readAll(InputStream input) throws Exception {
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private String randomText(int length) {
        final String alphabet = "abcdefghijkmnopqrstuvwxyz23456789";
        SecureRandom random = new SecureRandom();
        StringBuilder value = new StringBuilder(length);
        for (int i = 0; i < length; i++) value.append(alphabet.charAt(random.nextInt(alphabet.length())));
        return value.toString();
    }
}
