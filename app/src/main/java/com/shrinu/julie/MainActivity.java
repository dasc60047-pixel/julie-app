package com.shrinu.julie;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
    TextToSpeech tts;
    TextView t;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        t = new TextView(this);
        t.setText("Julie yahan hai");
        t.setTextSize(24);
        t.setGravity(Gravity.CENTER);
        Button btn = new Button(this);
        btn.setText("Julie se baat karo");
        l.addView(t);
        l.addView(btn);
        setContentView(l);
        tts = new TextToSpeech(this, s -> tts.setLanguage(new Locale("hi", "IN")));
        btn.setOnClickListener(v -> listen());
        requestPermissions(new String[]{
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.POST_NOTIFICATIONS}, 1);
        startJulie();
    }

    @Override
    public void onRequestPermissionsResult(int rc, String[] p, int[] g) {
        super.onRequestPermissionsResult(rc, p, g);
        startJulie();
    }

    void startJulie() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startForegroundService(new Intent(this, JulieService.class));
        }
    }

    void listen() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN");
        try {
            startActivityForResult(i, 1);
        } catch (Exception e) {
            t.setText("Voice input nahi mila");
        }
    }

    String[] findContact(String name) {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null;
        Cursor c = getContentResolver().query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            new String[]{ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                         ContactsContract.CommonDataKinds.Phone.NUMBER},
            null, null, null);
        String[] partial = null;
        if (c != null) {
            while (c.moveToNext()) {
                String n = c.getString(0);
                String num = c.getString(1);
                String ln = n.toLowerCase(Locale.ROOT);
                if (ln.equals(name)) { c.close(); return new String[]{n, num}; }
                if (partial == null && ln.contains(name)) partial = new String[]{n, num};
            }
            c.close();
        }
        return partial;
    }

    void say(String s) {
        tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, "j");
    }

    @Override
    protected void onActivityResult(int r, int c, Intent d) {
        super.onActivityResult(r, c, d);
        if (r == 1 && c == RESULT_OK && d != null) {
            ArrayList<String> a = d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (a == null || a.isEmpty()) return;
            String x = a.get(0);
            String low = x.toLowerCase(Locale.ROOT);
            t.setText(x);
            if (low.contains("call")) {
                String name = low.replaceAll("\\b(call|ko|lagao|lagaao|karo|phone|to|julie|please)\\b", "")
                                 .replaceAll("\\s+", " ").trim();
                if (name.isEmpty()) { say("किसको कॉल करना है?"); return; }
                String[] f = findContact(name);
                if (f == null) { t.setText(x + "\nContact nahi mila: " + name); say("कॉन्टैक्ट नहीं मिला"); return; }
                if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
                    say("कॉल की इजाज़त चाहिए");
                    return;
                }
                t.setText("Calling " + f[0]);
                say(f[0] + " को कॉल लगा रही हूँ");
                startActivity(new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(f[1]))));
            } else if (low.contains("julie") || low.contains("hello")) {
                say("जी श्रीनू, बोलिए");
            } else {
                say("आपने कहा: " + x);
            }
        }
    }
}
