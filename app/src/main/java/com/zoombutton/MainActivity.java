package com.zoombutton;

import android.app.Activity;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView sv = new ScrollView(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setPadding(48, 48, 48, 48);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        sv.addView(l);

        TextView info = new TextView(this);
        info.setTextSize(20);
        info.setText("כפתור זום\nגרסה " + BuildConfig.VERSION_NAME);
        l.addView(info);

        TextView lensInfo = new TextView(this);
        lensInfo.setTextSize(16);
        lensInfo.setText("\nעדשה מגדלת: חלונית שמגדילה את האזור המסומן במסגרת אדומה. גוררים עם האצבע בתוך העדשה כדי להזיז את האזור. הכפתורים + ו- משנים את רמת ההגדלה.");
        l.addView(lensInfo);

        Button lensOn = new Button(this);
        lensOn.setText("הפעל עדשה מגדלת");
        lensOn.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "אשר 'הצגה מעל אפליקציות אחרות' ואז חזור והפעל שוב", Toast.LENGTH_LONG).show();
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
                return;
            }
            MediaProjectionManager m = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
            startActivityForResult(m.createScreenCaptureIntent(), 1);
        });
        l.addView(lensOn);

        Button lensOff = new Button(this);
        lensOff.setText("כבה עדשה");
        lensOff.setOnClickListener(v -> stopService(new Intent(this, LensService.class)));
        l.addView(lensOff);

        TextView zoomInfo = new TextView(this);
        zoomInfo.setTextSize(16);
        zoomInfo.setText("\nזום מסך מלא: מפעילים את השירות בהגדרות נגישות, ואז לוחצים על הבועה 🔍 כדי להפעיל צביטה בשתי אצבעות.");
        l.addView(zoomInfo);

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
        setContentView(sv);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == 1 && res == RESULT_OK && data != null) {
            startForegroundService(new Intent(this, LensService.class).putExtra("code", res).putExtra("data", data));
        }
    }
}
