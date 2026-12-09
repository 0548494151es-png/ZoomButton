package com.zoombutton;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

public class MainActivity extends Activity {
    private SharedPreferences sp;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("zb", MODE_PRIVATE);
        ScrollView sv = new ScrollView(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setPadding(32, 32, 32, 32);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        sv.addView(l);

        TextView info = new TextView(this);
        info.setTextSize(20);
        info.setText("כפתור זום – גרסה " + BuildConfig.VERSION_NAME);
        l.addView(info);

        TextView modeLbl = new TextView(this);
        modeLbl.setTextSize(16);
        modeLbl.setText("\nשיטת הגדלה:");
        l.addView(modeLbl);
        RadioGroup rg = new RadioGroup(this);
        RadioButton r1 = new RadioButton(this); r1.setId(1); r1.setTextSize(16);
        r1.setText("עדשה: חלונית שמגדילה אזור");
        RadioButton r2 = new RadioButton(this); r2.setId(2); r2.setTextSize(16);
        r2.setText("זום מסך מלא: צביטה בשתי אצבעות");
        rg.addView(r1); rg.addView(r2);
        rg.check("zoom".equals(sp.getString("mode", "lens")) ? 2 : 1);
        rg.setOnCheckedChangeListener((g, id) -> sp.edit().putString("mode", id == 2 ? "zoom" : "lens").apply());
        l.addView(rg);

        slider(l, "גודל הכפתור", "scale2", 0.4f, 0.1f, 26, 0.7f, 100);
        slider(l, "גובה העדשה (באחוזי מסך)", "lensH", 15f, 1f, 25, 24f, 1);

        Button acc = new Button(this);
        acc.setText("1. הפעל שירות נגישות");
        acc.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        l.addView(acc);

        Button ovl = new Button(this);
        ovl.setText("2. אשר הצגה מעל אפליקציות (לעדשה)");
        ovl.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        l.addView(ovl);

        Button off = new Button(this);
        off.setText("כבה עדשה לגמרי");
        off.setOnClickListener(v -> stopService(new Intent(this, LensService.class)));
        l.addView(off);

        TextView help = new TextView(this);
        help.setTextSize(15);
        help.setText("\nשימוש: לוחצים על הבועה 🔍 כדי להפעיל או לכבות. גוררים אותה כדי להזיז. לחיצה ארוכה מאפסת זום.\nבעדשה: גוררים באצבע אחת להזזת האזור, וצובטים בשתי אצבעות לשינוי ההגדלה.\nבזום מסך מלא: כשהבועה ירוקה, צובטים וגוררים. כשהיא אפורה, האפליקציה פועלת כרגיל.\n");
        l.addView(help);

        final TextView status = new TextView(this);
        Button upd = new Button(this);
        upd.setText("בדוק עדכון גרסה");
        upd.setOnClickListener(v -> Updater.check(this, s -> status.setText(s)));
        l.addView(upd);
        l.addView(status);
        setContentView(sv);
    }

    private void slider(LinearLayout l, final String label, final String key, final float min,
                        final float step, int steps, float def, final int mult) {
        final TextView t = new TextView(this);
        t.setTextSize(16);
        SeekBar sb = new SeekBar(this);
        sb.setMax(steps);
        float cur = sp.getFloat(key, def);
        sb.setProgress(Math.max(0, Math.min(steps, Math.round((cur - min) / step))));
        t.setText("\n" + label + ": " + Math.round((min + sb.getProgress() * step) * mult) + "%");
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                float v = min + p * step;
                sp.edit().putFloat(key, v).apply();
                t.setText("\n" + label + ": " + Math.round(v * mult) + "%");
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        l.addView(t);
        l.addView(sb);
    }
}
