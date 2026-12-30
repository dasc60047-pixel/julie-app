package com.shrinu.julie;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.ContactsContract;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import java.util.ArrayList;
import java.util.Locale;

public class JulieService extends Service {
    SpeechRecognizer sr;
    TextToSpeech tts;
    Handler h = new Handler(Looper.getMainLooper());
    boolean awake = false;
    long muteUntil = 0;

    @Override
    public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent i, int f, int id) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("julie", "Julie", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "julie")
            .setContentTitle("Julie sun rahi hai")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } else {
            startForeground(1, n);
        }
        if (tts == null) {
            tts = new TextToSpeech(this, s -> tts.setLanguage(new Locale("hi", "IN")));
        }
        h.post(() -> listen());
        return START_STICKY;
    }

    void listen() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return;
        if (sr != null) sr.destroy();
        sr = SpeechRecognizer.createSpeechRecognizer(this);
        sr.setRecognitionListener(new RecognitionListener() {
            public void onResults(Bundle b) {
                ArrayList<String> a = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (a != null && !a.isEmpty()) handle(a.get(0));
                h.postDelayed(() -> listen(), 1000);
            }
            public void onError(int e) { h.postDelayed(() -> listen(), 1500); }
            public void onReadyForSpeech(Bundle b) {}
            public void onBeginningOfSpeech() {}
            public void onRmsChanged(float v) {}
            public void onBufferReceived(byte[] b) {}
            public void onEndOfSpeech() {}
            public void onPartialResults(Bundle b) {}
            public void onEvent(int t, Bundle b) {}
        });
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN");
        sr.startListening(i);
    }

    void say(String s) {
        muteUntil = System.currentTimeMillis() + 4000;
        tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, "j");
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

    void handle(String x) {
        if (System.currentTimeMillis() < muteUntil) return;
        String low = x.toLowerCase(Locale.ROOT);
        String rest;
        if (low.contains("julie")) {
            rest = low.replace("julie", " ").trim();
        } else if (awake) {
            rest = low.trim();
        } else {
            return;
        }
        awake = false;
        if (rest.isEmpty() || rest.equals("hello")) {
            awake = true;
            say("जी श्रीनू, बोलिए");
        } else if (rest.contains("call")) {
            String name = rest.replaceAll("\\b(call|ko|lagao|lagaao|karo|phone|to|please)\\b", "")
                              .replaceAll("\\s+", " ").trim();
            String[] f = name.isEmpty() ? null : findContact(name);
            if (f == null) { say("कॉन्टैक्ट नहीं मिला"); return; }
            if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
                say("कॉल की इजाज़त चाहिए");
                return;
            }
            say(f[0] + " को कॉल लगा रही हूँ");
            Intent c = new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(f[1])));
            c.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(c);
        } else {
            say("आपने कहा: " + rest);
        }
    }

    @Override
    public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        if (sr != null) sr.destroy();
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }
}
