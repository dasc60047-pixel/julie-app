package com.shrinu.julie;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        TextView t = new TextView(this);
        t.setText("Julie yahan hai");
        t.setTextSize(28);
        setContentView(t);
    }
}
