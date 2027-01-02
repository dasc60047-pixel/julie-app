package com.shrinu.julie;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.ContactsContract;
import android.speech.*;
import android.speech.tts.TextToSpeech;
import java.net.URLEncoder;
import java.util.*;

public class JulieService extends Service implements TextToSpeech.OnInitListener {
    SpeechRecognizer sr;
    TextToSpeech tts;
    Handler h = new Handler(Looper.getMainLooper());
    boolean stopped = false;
    String[] wake = {"julie", "juli", "julia", "july", "jooli", "joli", "jully", "jule", "जूली", "जुली", "ज्यूली"};

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onInit(int s) { if (tts != null) tts.setLanguage(new Locale("hi", "IN")); }

    Notification note(String t) {
        String ch = "julie";
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(new NotificationChannel(ch, "Julie", NotificationManager.IMPORTANCE_LOW));
        Intent st = new Intent(this, JulieService.class).setAction("STOP");
        PendingIntent pi = PendingIntent.getService(this, 1, st, PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, ch) : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("Julie sun rahi hai")
         .setContentText(t).addAction(android.R.drawable.ic_delete, "Band karo", pi);
        return b.build();
    }

    void show(String t) {
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(1, note(t));
    }

    @Override public int onStartCommand(Intent in, int f, int id) {
        if (in != null && "STOP".equals(in.getAction())) { quit(); return START_NOT_STICKY; }
        if (Build.VERSION.SDK_INT >= 29)
            startForeground(1, note("Suna: -"), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        else startForeground(1, note("Suna: -"));
        if (tts == null) tts = new TextToSpeech(this, this);
        stopped = false;
        h.postDelayed(this::listen, 1000);
        return START_STICKY;
    }

    void quit() {
        stopped = true;
        if (sr != null) { sr.destroy(); sr = null; }
        if (tts != null) tts.shutdown();
        stopForeground(true);
        stopSelf();
    }

    void say(String t) { if (tts != null) tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "j"); }

    void listen() {
        if (stopped) return;
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (am.getMode() == AudioManager.MODE_IN_CALL || am.getMode() == AudioManager.MODE_IN_COMMUNICATION) {
            h.postDelayed(this::listen, 3000);
            return;
        }
        if (sr != null) sr.destroy();
        sr = SpeechRecognizer.createSpeechRecognizer(this);
        sr.setRecognitionListener(new RecognitionListener() {
            public void onResults(Bundle b) {
                ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                long delay = 300;
                if (r != null && !r.isEmpty()) delay = handleAll(r);
                h.postDelayed(JulieService.this::listen, delay);
            }
            public void onError(int e) { h.postDelayed(JulieService.this::listen, 700); }
            public void onReadyForSpeech(Bundle b) {}
            public void onBeginningOfSpeech() {}
            public void onRmsChanged(float v) {}
            public void onBufferReceived(byte[] b) {}
            public void onEndOfSpeech() {}
            public void onPartialResults(Bundle b) {}
            public void onEvent(int a, Bundle b) {}
        });
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN");
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
        sr.startListening(i);
    }

    long handleAll(ArrayList<String> r) {
        show("Suna: " + r.get(0));
        for (String s : r) {
            String t = s.toLowerCase();
            for (String w : wake) {
                if (t.contains(w)) return handle(t);
            }
        }
        return 300;
    }

    long handle(String t) {
        for (String w : wake) t = t.replace(w, " ");
        t = t.replace(",", " ").replace("'s", " ").trim();

        if (t.contains("band ho") || t.contains("stop listening") || t.contains("बंद हो")) {
            say("ठीक है, मैं बंद हो रही हूँ");
            h.postDelayed(this::quit, 2500);
            return 5000;
        }
        if (t.contains("play") || t.contains("चलाओ") || t.contains("gana") || t.contains("गाना")) {
            String q = t.replace("play", "").replace("चलाओ", "").replace("gana", "")
                    .replace("गाना", "").replace("song", "").replace("music", "").trim();
            if (q.isEmpty()) { say("कौन सा गाना?"); return 2500; }
            playSong(q);
            return 3000;
        }
        if (t.contains("call") || t.contains("कॉल") || t.contains("फोन")) {
            String n = t.replace("call", "").replace("कॉल", "").replace("फोन", "")
                    .replace("लगाओ", "").replace("लगा", "").replace("को", "").replace("karo", "")
                    .replace("kar do", "").trim();
            callContact(n);
            return 3000;
        }
        if (t.contains("open") || t.contains("खोलो") || t.contains("kholo")) {
            String n = t.replace("open", "").replace("खोलो", "").replace("kholo", "").trim();
            openApp(n);
            return 2500;
        }
        say("हाँ, बोलिए");
        return 1500;
    }

    void go(Intent i) {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    void playSong(String q) {
        try {
            say(q + " चला रही हूँ");
            JulieAccess.armedUntil = System.currentTimeMillis() + 25000;
            Intent i = new Intent(Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/results?search_query=" + URLEncoder.encode(q, "UTF-8")));
            i.setPackage("com.google.android.youtube");
            go(i);
        } catch (Exception e) { say("गाना नहीं चला पाई"); }
    }

    void callContact(String name) {
        if (name.isEmpty()) { say("किसको कॉल करूँ?"); return; }
        Cursor c = getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER},
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?",
                new String[]{"%" + name + "%"}, null);
        String num = null;
        if (c != null) { if (c.moveToFirst()) num = c.getString(0); c.close(); }
        if (num == null) { say(name + " नाम का कॉन्टैक्ट नहीं मिला"); return; }
        say(name + " को कॉल लगा रही हूँ");
        try { go(new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + num))); }
        catch (Exception e) { say("कॉल की अनुमति नहीं है"); }
    }

    void openApp(String name) {
        if (name.contains("व्हाट्सएप") || name.contains("whatsapp") || name.contains("whats app")) name = "whatsapp";
        if (name.contains("यूट्यूब") || name.contains("you tube")) name = "youtube";
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo r : pm.queryIntentActivities(main, 0)) {
            String label = r.loadLabel(pm).toString().toLowerCase();
            if (!name.isEmpty() && label.contains(name.trim())) {
                say(label + " खोल रही हूँ");
                go(pm.getLaunchIntentForPackage(r.activityInfo.packageName));
                return;
            }
        }
        say("वो ऐप नहीं मिला");
    }
}
