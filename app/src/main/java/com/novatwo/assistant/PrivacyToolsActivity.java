package com.novatwo.assistant;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class PrivacyToolsActivity extends Activity {
    private static final int BG = Color.rgb(3, 7, 13);
    private static final int PANEL = Color.rgb(8, 16, 25);
    private static final int CYAN = Color.rgb(0, 190, 255);
    private static final int MUTED = Color.rgb(150, 164, 178);

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(20), dp(20), dp(28));
        scroll.addView(root);

        TextView title = text("N O V A  /  PRIVACY", 20, Color.WHITE, true);
        root.addView(title, params());
        TextView subtitle = text("STRUMENTI PERSONALI · PRIVACY E SICUREZZA", 10, CYAN, true);
        LinearLayout.LayoutParams sp = params(); sp.topMargin = dp(8);
        root.addView(subtitle, sp);

        addSection(root, "EMAIL TEMPORANEE",
                "Una casella temporanea deve essere fornita da un servizio email esterno: NOVA non può creare da sola un indirizzo che riceva messaggi. Non colleghiamo servizi a pagamento o non verificati e non mostriamo indirizzi finti.",
                "GESTISCI EMAIL TEMPORANEA", v -> new AlertDialog.Builder(this)
                        .setTitle("Email temporanea")
                        .setMessage("Per ricevere email serve un provider esterno. Prima di collegarne uno verificheremo che sia utilizzabile gratuitamente, quali dati raccoglie e se richiede registrazione. Nessun servizio viene attivato automaticamente.")
                        .setPositiveButton("OK", null).show());

        addSection(root, "SCRIVI UN'EMAIL",
                "Prepara un messaggio e apri l'app email installata. L'indirizzo mittente sarà quello dell'account scelto nell'app email, non può essere falsificato da NOVA.",
                "COMPONI EMAIL", v -> composeEmail());

        addSection(root, "WHATSAPP",
                "Prepara un messaggio e apri WhatsApp. Il messaggio parte dal tuo account: il destinatario può vedere il numero associato. NOVA non maschera il mittente.",
                "PREPARA MESSAGGIO", v -> composeWhatsApp());

        addSection(root, "CONNESSIONE E IP",
                "Puoi aprire le impostazioni di rete e controllare la connessione. Senza VPN o proxy non è possibile cambiare l'IP pubblico o simulare un'altra località. Questa sezione non attiva tunnel o server nascosti.",
                "IMPOSTAZIONI DI RETE", v -> openNetworkSettings());

        addSection(root, "SICUREZZA DEL DISPOSITIVO",
                "Gestisci i permessi di NOVA dalle impostazioni Android. Le funzioni di sicurezza non disattivano protezioni del sistema e non modificano altre app senza autorizzazione.",
                "PERMESSI DI NOVA", v -> openAppSettings());

        Button back = new Button(this);
        back.setText("TORNA A NOVA");
        style(back, true);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(48));
        bp.topMargin = dp(18);
        root.addView(back, bp);
        back.setOnClickListener(v -> finish());
        setContentView(scroll);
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

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
