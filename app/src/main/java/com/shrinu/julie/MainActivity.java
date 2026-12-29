package com.shrinu.julie;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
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
    }

    void listen() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
        try {
            startActivityForResult(i, 1);
        } catch (Exception e) {
            t.setText("Voice input nahi mila");
        }
    }

    @Override
    protected void onActivityResult(int r, int c, Intent d) {
        super.onActivityResult(r, c, d);
        if (r == 1 && c == RESULT_OK && d != null) {
            ArrayList<String> a = d.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (a != null && !a.isEmpty()) {
                String x = a.get(0);
                t.setText(x);
                boolean hi = x.toLowerCase().contains("julie") || x.contains("जूली");
                String reply = hi ? "जी श्रीनू, बोलिए" : "आपने कहा: " + x;
                tts.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "j");
            }
        }
    }
}
