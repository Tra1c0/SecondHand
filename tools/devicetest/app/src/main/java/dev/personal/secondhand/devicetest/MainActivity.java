package dev.personal.secondhand.devicetest;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.webkit.ValueCallback;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.activity.ComponentActivity;

/**
 * Four input fields (text, password, e-mail, number). Under them one mirror line per field shows the
 * field's real content, which is what the host script (devicetest.py) compares. The extra "scenario"
 * of the start intent is shown as a headline so the recording says which scenario is running.
 */
public class MainActivity extends ComponentActivity { // stage 124: a Compose field needs its life cycle
    /** What the three copy buttons put on the clipboard; devicetest.py knows the same texts. */
    static final String[] CLIP_TEXTS = {"Aus der Zwischenablage", "Noch ein kopierter Text", "Der dritte kopierte Text"};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.main);
        showScenario(getIntent());
        final int[] buttons = {R.id.copy_1, R.id.copy_2, R.id.copy_3};
        for (int i = 0; i < buttons.length; i++) {
            final String text = CLIP_TEXTS[i];
            findViewById(buttons[i]).setOnClickListener(view ->
                    ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                            .setPrimaryClip(ClipData.newPlainText("device test", text)));
        }
        mirror(R.id.field_text, R.id.mirror_text);
        mirror(R.id.field_password, R.id.mirror_password);
        mirror(R.id.field_email, R.id.mirror_email);
        mirror(R.id.field_number, R.id.mirror_number);
        mirror(R.id.field_login, R.id.mirror_login);
        mirror(R.id.field_secret, R.id.mirror_secret);
        mirror(R.id.field_chat, R.id.mirror_chat);
        showAutofillFields(getIntent());
        showChatField(getIntent());
        showOtherFields(getIntent());
    }

    /**
     * Stage 124: a text field of a web page and one of Jetpack Compose, each only in the scenarios that start with its name: they
     * talk to the keyboard differently from an EditText (other text around the cursor, other reports of the cursor).
     */
    private void showOtherFields(Intent intent) {
        final String name = intent == null ? null : intent.getStringExtra("scenario");
        if (name == null) return;
        final boolean web = name.startsWith("web_");
        if (!web && !name.startsWith("compose_")) return;
        final FrameLayout slot = findViewById(R.id.other_field);
        final TextView mirror = findViewById(web ? R.id.mirror_web : R.id.mirror_compose);
        final String field = web ? "web" : "compose";
        final ValueCallback<String> changed = text -> runOnUiThread(() -> {
            mirror.setText(field + "=[" + text + "]");
            StripWatch.onFieldChanged(field, text);
        });
        final View view = web ? WebField.create(this, changed) : ComposeFieldKt.composeField(this, changed);
        // a WebView describes itself to the accessibility service and leaves its id out: the frame around it, just as large, has it
        if (web) {
            slot.setId(R.id.field_web);
            slot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        } else {
            view.setId(R.id.field_compose);
        }
        slot.addView(view);
        slot.setVisibility(View.VISIBLE);
        mirror.setVisibility(View.VISIBLE);
        changed.onReceiveValue("");
        // room for it above the keyboard
        for (int id : new int[]{R.id.field_email, R.id.field_number, R.id.mirror_email, R.id.mirror_number}) {
            findViewById(id).setVisibility(View.GONE);
        }
    }

    /**
     * Stage 73c: in the autofill scenarios the user name and password fields with autofill hints appear
     * (and the e-mail and number fields make room). Every other scenario sees the same four fields as before.
     */
    private void showAutofillFields(Intent intent) {
        final String name = intent == null ? null : intent.getStringExtra("scenario");
        if (name == null || !name.startsWith("autofill")) return;
        for (int id : new int[]{R.id.field_email, R.id.field_number, R.id.mirror_email, R.id.mirror_number}) {
            findViewById(id).setVisibility(View.GONE);
        }
        for (int id : new int[]{R.id.field_login, R.id.field_secret, R.id.mirror_login, R.id.mirror_secret}) {
            findViewById(id).setVisibility(View.VISIBLE);
        }
        findViewById(R.id.field_login).setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_YES);
        findViewById(R.id.field_secret).setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_YES);
    }

    /** Stages 104/105: the one-line chat field that sends with Enter appears only in the scenarios that use it. */
    private void showChatField(Intent intent) {
        final String name = intent == null ? null : intent.getStringExtra("scenario");
        if (name == null || !name.startsWith("retro_send")) return;
        findViewById(R.id.field_chat).setVisibility(View.VISIBLE);
        findViewById(R.id.mirror_chat).setVisibility(View.VISIBLE);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        showScenario(intent);
    }

    private void showScenario(Intent intent) {
        final String name = intent == null ? null : intent.getStringExtra("scenario");
        ((TextView) findViewById(R.id.scenario)).setText(name == null ? "" : name);
    }

    private void mirror(int fieldId, int mirrorId) {
        final EditText field = findViewById(fieldId);
        final TextView mirror = findViewById(mirrorId);
        final String name = getResources().getResourceEntryName(fieldId).substring("field_".length());
        final TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                // brackets make leading and trailing spaces visible
                mirror.setText(name + "=[" + s + "]");
                InkProbe.onFieldChanged(name, s); // stage 100: when the field changed, for the drawn-symbol timing
                StripWatch.onFieldChanged(name, s); // stage 124: the same for the suggestion strip
            }
        };
        field.addTextChangedListener(watcher);
        watcher.afterTextChanged(field.getText());
    }
}
