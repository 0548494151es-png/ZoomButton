package com.zoombutton;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setPadding(48, 48, 48, 48);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        TextView info = new TextView(this);
        info.setTextSize(18);
        info.setText("כפתור זום\nגרסה " + BuildConfig.VERSION_NAME +
            "\n\nהפעל את השירות בהגדרות נגישות, ואז יופיע כפתור צף על המסך.");
        l.addView(info);

        Button acc = new Button(this);
        acc.setText("פתח הגדרות נגישות");
        acc.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        l.addView(acc);

        final TextView status = new TextView(this);
        Button upd = new Button(this);
        upd.setText("בדוק עדכון גרסה");
        upd.setOnClickListener(v -> Updater.check(this, s -> status.setText(s)));
        l.addView(upd);
        l.addView(status);
        setContentView(l);
    }
}
