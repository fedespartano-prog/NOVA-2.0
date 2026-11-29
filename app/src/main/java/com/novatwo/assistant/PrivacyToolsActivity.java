package com.novatwo.assistant;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.novatwo.assistant.TemporaryEmailClient.Inbox;
import com.novatwo.assistant.network.NetworkConnectionManager;

import org.json.JSONArray;
import org.json.JSONObject;

public class PrivacyToolsActivity extends Activity {
    private static final int BG = Color.rgb(3, 7, 13);
    private static final int PANEL = Color.rgb(8, 16, 25);
    private static final int CYAN = Color.rgb(0, 190, 255);
    private static final int MUTED = Color.rgb(150, 164, 178);
    private TemporaryEmailClient temporaryEmailClient;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        temporaryEmailClient = new TemporaryEmailClient(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(20), dp(20), dp(28));
        scroll.addView(root);

        root.addView(text("N O V A  /  PRIVACY", 20, Color.WHITE, true), params());
        TextView subtitle = text("STRUMENTI PERSONALI · PRIVACY E SICUREZZA", 10, CYAN, true);
        LinearLayout.LayoutParams sp = params(); sp.topMargin = dp(8);
        root.addView(subtitle, sp);

        addSection(root, "EMAIL TEMPORANEE",
                "Crea un nuovo indirizzo temporaneo reale, copia l'indirizzo e controlla i messaggi ricevuti direttamente qui. Servizio gratuito Mail.tm; la casella è temporanea e gestita da un provider esterno. Non usarla per dati sensibili o account importanti.",
                "CREA O APRI EMAIL TEMPORANEA", v -> openTemporaryEmail());

        addSection(root, "SCRIVI UN'EMAIL",
                "Prepara un messaggio e apri l'app email installata. Il mittente sarà l'account scelto nell'app email, non può essere falsificato da NOVA.",
                "COMPONI EMAIL", v -> composeEmail());

        addSection(root, "WHATSAPP",
                "Prepara un messaggio e apri WhatsApp. Il messaggio parte dal tuo account e il destinatario può vedere il numero associato. NOVA non maschera il mittente.",
                "PREPARA MESSAGGIO", v -> composeWhatsApp());

        addSection(root, "CONNESSIONE E IP",
                "Puoi aprire le impostazioni di rete. Per cambiare l'IP pubblico serve una VPN affidabile: questa schermata non finge di proteggere il traffico né attiva tunnel nascosti.",
                "IMPOSTAZIONI DI RETE", v -> openNetworkSettings());

        addSection(root, "SICUREZZA DEL DISPOSITIVO",
                "Gestisci i permessi di NOVA dalle impostazioni Android. Le funzioni di sicurezza non disattivano protezioni del sistema e non modificano altre app senza autorizzazione.",
                "PERMESSI DI NOVA", v -> openAppSettings());

        TextView attribution = text("Email temporanee fornite da Mail.tm · Tocca per consultare il servizio e le sue condizioni.", 11, MUTED, false);
        LinearLayout.LayoutParams attributionParams = params();
        attributionParams.topMargin = dp(16);
        root.addView(attribution, attributionParams);
        attribution.setOnClickListener(v -> openUrl("https://mail.tm"));

        Button back = new Button(this);
        back.setText("TORNA A NOVA");
        style(back, true);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(48));
        bp.topMargin = dp(18);
        root.addView(back, bp);
        back.setOnClickListener(v -> finish());
        setContentView(scroll);
    }

    private void openTemporaryEmail() {
        new Thread(() -> {
            try {
                Inbox inbox = temporaryEmailClient.loadInbox();
                runOnUiThread(() -> {
                    if (inbox == null) confirmCreateInbox(null);
                    else showInboxDialog(inbox);
                });
            } catch (Exception e) {
                runOnUiThread(() -> toast("Impossibile leggere la casella: " + safe(e)));
            }
        }, "NOVA-TempMail-Load").start();
    }

    private void confirmCreateInbox(Inbox oldInbox) {
        String message = oldInbox == null
                ? "NOVA creerà un indirizzo nuovo su Mail.tm. Non serve una chiave API o un abbonamento. L'indirizzo e la password della casella saranno salvati cifrati sul telefono."
                : "Vuoi eliminare la casella temporanea attuale e crearne una nuova? I messaggi della vecchia casella non saranno più recuperabili.";
        new AlertDialog.Builder(this)
                .setTitle(oldInbox == null ? "Crea email temporanea" : "Crea un nuovo indirizzo")
                .setMessage(message)
                .setNegativeButton("ANNULLA", null)
                .setPositiveButton(oldInbox == null ? "CREA INDIRIZZO" : "ELIMINA E CREA", (d, w) -> createInbox(oldInbox))
                .show();
    }

    private void createInbox(Inbox oldInbox) {
        runNetworkOperationWithMeteredWarning("creare una casella email temporanea", () -> {
            toast("Sto creando la casella temporanea...");
            new Thread(() -> {
                try {
                    if (oldInbox != null) temporaryEmailClient.deleteInbox(oldInbox);
                    Inbox created = temporaryEmailClient.createInbox();
                    runOnUiThread(() -> {
                        toast("Nuovo indirizzo creato.");
                        showInboxDialog(created);
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> toast("Creazione email non riuscita: " + safe(e)));
                }
            }, "NOVA-TempMail-Create").start();
        });
    }

    private void showInboxDialog(Inbox inbox) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(8), dp(8), dp(4));
        TextView address = text(inbox.address, 15, Color.WHITE, true);
        address.setTextIsSelectable(true);
        box.addView(address, params());
        TextView info = text("Casella temporanea attiva. Aggiorna per controllare i messaggi in arrivo.", 12, MUTED, false);
        LinearLayout.LayoutParams ip = params(); ip.topMargin = dp(8);
        box.addView(info, ip);

        Button copy = new Button(this); copy.setText("COPIA INDIRIZZO"); style(copy, false);
        Button refresh = new Button(this); refresh.setText("AGGIORNA MESSAGGI"); style(refresh, false);
        Button newAddress = new Button(this); newAddress.setText("CREA UN NUOVO INDIRIZZO"); style(newAddress, false);
        Button delete = new Button(this); delete.setText("ELIMINA CASELLA"); style(delete, false);
        box.addView(copy, buttonParams()); box.addView(refresh, buttonParams());
        box.addView(newAddress, buttonParams()); box.addView(delete, buttonParams());

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("EMAIL TEMPORANEA")
                .setView(box)
                .setNegativeButton("CHIUDI", null)
                .create();
        dialog.show();

        copy.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText("Email temporanea", inbox.address));
                toast("Indirizzo copiato.");
            }
        });
        refresh.setOnClickListener(v -> refreshMessages(inbox));
        newAddress.setOnClickListener(v -> {
            dialog.dismiss();
            confirmCreateInbox(inbox);
        });
        delete.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Eliminare la casella?")
                .setMessage("La casella e i messaggi saranno eliminati dal servizio, se disponibile.")
                .setNegativeButton("ANNULLA", null)
                .setPositiveButton("ELIMINA", (d, w) -> {
                    new Thread(() -> {
                        try {
                            temporaryEmailClient.deleteInbox(inbox);
                            runOnUiThread(() -> {
                                dialog.dismiss();
                                toast("Casella eliminata.");
                            });
                        } catch (Exception e) {
                            runOnUiThread(() -> toast("Eliminazione non riuscita: " + safe(e)));
                        }
                    }, "NOVA-TempMail-Delete").start();
                }).show());
    }

    private void refreshMessages(Inbox inbox) {
        runNetworkOperationWithMeteredWarning("controllare i messaggi email", () -> {
            toast("Controllo i messaggi...");
            new Thread(() -> {
                try {
                    JSONArray messages = temporaryEmailClient.listMessages(inbox);
                    runOnUiThread(() -> showMessages(inbox, messages));
                } catch (Exception e) {
                    runOnUiThread(() -> toast("Lettura messaggi non riuscita: " + safe(e)));
                }
            }, "NOVA-TempMail-Refresh").start();
        });
    }

    private void runNetworkOperationWithMeteredWarning(String action, Runnable operation) {
        if (NetworkConnectionManager.isConnectionMetered(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Connessione a consumo")
                    .setMessage("Per " + action + " NOVA userà Internet. Le richieste email sono leggere, ma consumano una piccola quantità di dati mobili. Vuoi continuare?")
                    .setNegativeButton("ANNULLA", null)
                    .setPositiveButton("CONTINUA", (d, w) -> operation.run())
                    .show();
        } else {
            operation.run();
        }
    }

    private void showMessages(Inbox inbox, JSONArray messages) {
        if (messages.length() == 0) {
            new AlertDialog.Builder(this).setTitle("Posta in arrivo")
                    .setMessage("Nessun messaggio ricevuto per ora. Riprova tra qualche istante.")
                    .setPositiveButton("OK", null).show();
            return;
        }
        String[] labels = new String[messages.length()];
        String[] ids = new String[messages.length()];
        for (int i = 0; i < messages.length(); i++) {
            JSONObject item = messages.optJSONObject(i);
            if (item == null) item = new JSONObject();
            ids[i] = item.optString("id", "");
            JSONObject from = item.optJSONObject("from");
            String sender = from == null ? "Mittente sconosciuto" : from.optString("address", "Mittente sconosciuto");
            String subject = item.optString("subject", "(senza oggetto)");
            labels[i] = sender + "\n" + subject + "\n" + item.optString("intro", "");
        }
        new AlertDialog.Builder(this).setTitle("MESSAGGI RICEVUTI · " + messages.length())
                .setItems(labels, (d, which) -> readMessage(inbox, ids[which]))
                .setNegativeButton("CHIUDI", null).show();
    }

    private void readMessage(Inbox inbox, String id) {
        new Thread(() -> {
            try {
                JSONObject message = temporaryEmailClient.readMessage(inbox, id);
                JSONObject from = message.optJSONObject("from");
                String sender = from == null ? "Sconosciuto" : from.optString("address", "Sconosciuto");
                String body = message.optString("text", "");
                if (body.trim().isEmpty()) body = message.optString("intro", "Il messaggio non contiene testo leggibile.");
                if (body.length() > 9000) body = body.substring(0, 9000) + "\n\n[Testo abbreviato]";
                String finalBody = body;
                String title = message.optString("subject", "Email ricevuta");
                runOnUiThread(() -> new AlertDialog.Builder(this)
                        .setTitle(title)
                        .setMessage("Da: " + sender + "\n\n" + finalBody)
                        .setPositiveButton("OK", null).show());
            } catch (Exception e) {
                runOnUiThread(() -> toast("Impossibile aprire il messaggio: " + safe(e)));
            }
        }, "NOVA-TempMail-Read").start();
    }

    private void addSection(LinearLayout root, String heading, String description,
                            String action, View.OnClickListener listener) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(14), dp(15), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(PANEL); bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), Color.rgb(30, 45, 58));
        card.setBackground(bg);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = dp(14);
        root.addView(card, cp);
        card.addView(text(heading, 13, CYAN, true), params());
        TextView detail = text(description, 13, Color.rgb(220, 226, 232), false);
        LinearLayout.LayoutParams dp = params(); dp.topMargin = dp(7);
        card.addView(detail, dp);
        Button button = new Button(this);
        button.setText(action); style(button, false);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, dp(44));
        ap.topMargin = dp(10);
        card.addView(button, ap);
        button.setOnClickListener(listener);
    }

    private void composeEmail() {
        LinearLayout form = form();
        EditText to = field("Destinatario", InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText subject = field("Oggetto", InputType.TYPE_CLASS_TEXT);
        EditText body = field("Messaggio", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        body.setMinLines(4);
        form.addView(to); form.addView(subject); form.addView(body);
        new AlertDialog.Builder(this).setTitle("Nuova email").setView(form)
                .setNegativeButton("ANNULLA", null)
                .setPositiveButton("APRI APP EMAIL", (d, w) -> {
                    String address = to.getText().toString().trim();
                    if (address.isEmpty()) { toast("Inserisci il destinatario"); return; }
                    Intent intent = new Intent(Intent.ACTION_SENDTO);
                    intent.setData(Uri.parse("mailto:" + Uri.encode(address)));
                    intent.putExtra(Intent.EXTRA_SUBJECT, subject.getText().toString());
                    intent.putExtra(Intent.EXTRA_TEXT, body.getText().toString());
                    try { startActivity(Intent.createChooser(intent, "Invia email con")); }
                    catch (Exception e) { toast("Nessuna app email disponibile"); }
                }).show();
    }

    private void composeWhatsApp() {
        LinearLayout form = form();
        EditText phone = field("Numero con prefisso internazionale (es. +39...)", InputType.TYPE_CLASS_PHONE);
        EditText message = field("Messaggio", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        message.setMinLines(4);
        form.addView(phone); form.addView(message);
        new AlertDialog.Builder(this).setTitle("Messaggio WhatsApp").setView(form)
                .setMessage("Il destinatario potrà vedere il numero collegato al tuo account WhatsApp.")
                .setNegativeButton("ANNULLA", null)
                .setPositiveButton("APRI WHATSAPP", (d, w) -> {
                    String number = phone.getText().toString().replaceAll("[^0-9]", "");
                    if (number.isEmpty()) { toast("Inserisci il numero con prefisso"); return; }
                    Uri uri = Uri.parse("https://wa.me/" + number + "?text="
                            + Uri.encode(message.getText().toString()));
                    try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
                    catch (Exception e) { toast("Impossibile aprire WhatsApp o il browser"); }
                }).show();
    }

    private void openNetworkSettings() {
        try { startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS)); }
        catch (Exception e) { toast("Impostazioni di rete non disponibili"); }
    }

    private void openAppSettings() {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName()));
        startActivity(intent);
    }

    private void openUrl(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }
        catch (Exception e) { toast("Impossibile aprire il collegamento."); }
    }

    private LinearLayout form() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(8), dp(8), dp(8), dp(4));
        return box;
    }

    private EditText field(String hint, int type) {
        EditText input = new EditText(this);
        input.setHint(hint); input.setTextColor(Color.WHITE);
        input.setHintTextColor(MUTED); input.setInputType(type);
        input.setSingleLine(false);
        return input;
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return t;
    }

    private void style(Button b, boolean primary) {
        b.setAllCaps(false); b.setTextSize(12); b.setTextColor(primary ? Color.WHITE : CYAN);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                primary ? Color.rgb(0, 115, 160) : Color.rgb(15, 35, 49)));
    }

    private LinearLayout.LayoutParams params() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private LinearLayout.LayoutParams buttonParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(44));
        p.topMargin = dp(7);
        return p;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private String safe(Exception e) {
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}