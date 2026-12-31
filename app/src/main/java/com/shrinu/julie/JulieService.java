package com.shrinu.julie;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.SearchManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.database.Cursor;
import android.graphics.drawable.Icon;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.ContactsContract;
import android.provider.MediaStore;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class JulieService extends Service {
    SpeechRecognizer sr;
    TextToSpeech tts;
    NotificationManager nm;
    Handler h = new Handler(Looper.getMainLooper());
    boolean awake = false;
    boolean wantSong = false;
    long muteUntil = 0;
    String[] wakes = {"julie", "juli", "julia", "july", "jooli", "joli", "जूली"};

    @Override
    public IBinder onBind(Intent i) { return null; }

    Notification build(String text) {
        Intent stop = new Intent(this, JulieService.class).setAction("STOP");
        PendingIntent pi = PendingIntent.getService(this, 0, stop,
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Action act = new Notification.Action.Builder(
            Icon.createWithResource(this, android.R.drawable.ic_media_pause), "Band karo", pi).build();
        return new Notification.Builder(this, "julie")
            .setContentTitle("Julie sun rahi hai")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .addAction(act)
            .build();
    }

    void show(String text) {
        if (nm != null) nm.notify(1, build(text));
    }

    @Override
    public int onStartCommand(Intent i, int f, int id) {
        if (i != null && "STOP".equals(i.getAction())) {
            h.removeCallbacksAndMessages(null);
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("julie", "Julie", NotificationManager.IMPORTANCE_LOW));
        Notification n = build("shuru ho rahi hai");
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } else {
            startForeground(1, n);
        }
        if (tts == null) {
            tts = new TextToSpeech(this, s -> tts.setLanguage(new Locale("hi", "IN")));
        }
        h.removeCallbacksAndMessages(null);
        h.post(() -> listen());
        return START_STICKY;
    }

    void listen() {
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        int m = am.getMode();
        if (m == AudioManager.MODE_IN_CALL || m == AudioManager.MODE_IN_COMMUNICATION || m == AudioManager.MODE_RINGTONE) {
            if (sr != null) { sr.destroy(); sr = null; }
            show("Call chal raha hai, ruki hoon");
            h.postDelayed(() -> listen(), 3000);
            return;
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            show("Speech service nahi mili");
            return;
        }
        if (sr != null) sr.destroy();
        sr = SpeechRecognizer.createSpeechRecognizer(this);
        sr.setRecognitionListener(new RecognitionListener() {
            public void onResults(Bundle b) {
                ArrayList<String> a = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (a != null && !a.isEmpty()) {
                    show("Suna: " + a.get(0));
                    handle(a.get(0));
                }
                h.postDelayed(() -> listen(), 300);
            }
            public void onError(int e) {
                long wait = (e == 8) ? 2000 : 600;
                h.postDelayed(() -> listen(), wait);
            }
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
        i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L);
        i.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L);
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

    void openApp(String name) {
        if (name.isEmpty()) { say("कौन सा ऐप?"); return; }
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(main, 0);
        String n2 = name.replace(" ", "");
        String pkg = null;
        String label = null;
        for (ResolveInfo ri : list) {
            String l = ri.loadLabel(pm).toString();
            String l2 = l.toLowerCase(Locale.ROOT).replace(" ", "");
            if (l2.equals(n2)) { pkg = ri.activityInfo.packageName; label = l; break; }
            if (pkg == null && l2.contains(n2)) { pkg = ri.activityInfo.packageName; label = l; }
        }
        if (pkg == null) { say("वो ऐप नहीं मिला"); return; }
        Intent li = pm.getLaunchIntentForPackage(pkg);
        if (li == null) { say("वो ऐप नहीं खुल सका"); return; }
        li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        say(label + " खोल रही हूँ");
        startActivity(li);
    }

    void playSong(String q) {
        q = q.replaceAll("\\b(play|lagao|lagaao|laga|gana|gaana|song|songs|please)\\b", " ")
             .replaceAll("\\s+", " ").trim();
        if (q.isEmpty()) {
            wantSong = true;
            awake = true;
            say("कौन सा गाना?");
            return;
        }
        say(q + " चला रही हूँ");
        try {
            Intent i = new Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH);
            i.putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*");
            i.putExtra(SearchManager.QUERY, q);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            Intent v = new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q)));
            v.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(v);
        }
    }

    void handle(String x) {
        if (System.currentTimeMillis() < muteUntil) return;
        String low = x.toLowerCase(Locale.ROOT);
        String w = null;
        for (String k : wakes) {
            if (low.contains(k)) { w = k; break; }
        }
        String rest;
        if (w != null) {
            rest = low.replace(w, " ").trim();
        } else if (awake) {
            rest = low.trim();
        } else {
            return;
        }
        awake = false;
        rest = rest.replaceAll("\\s+", " ").trim();
        if (wantSong) {
            wantSong = false;
            playSong(rest);
            return;
        }
        if (rest.isEmpty() || rest.equals("hello")) {
            awake = true;
            say("जी श्रीनू, बोलिए");
        } else if (rest.contains("band ho") || rest.contains("stop listening")) {
            say("ठीक है, मैं बंद हो रही हूँ");
            h.postDelayed(() -> { stopForeground(true); stopSelf(); }, 2500);
        } else if (rest.contains("call")) {
            String name = rest.replaceAll("\\b(call|ko|lagao|lagaao|karo|phone|to|please)\\b", " ")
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
        } else if (rest.contains("open") || rest.contains("kholo") || rest.contains("khol")) {
            String app = rest.replaceAll("\\b(open|kholo|khol|karo|please|app|the)\\b", " ")
                             .replaceAll("\\s+", " ").trim();
            openApp(app);
        } else if (rest.contains("play") || rest.contains("gana") || rest.contains("gaana") || rest.contains("song")) {
            playSong(rest);
        } else {
            say("ये मुझे अभी नहीं आता");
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
