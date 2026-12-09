package com.zoombutton;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityService.MagnificationController;
import android.graphics.PixelFormat;
import android.util.DisplayMetrics;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.*;

public class ZoomService extends AccessibilityService {
    private WindowManager wm;
    private View panel, rotView;
    private int rotMode = 0;

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}

    @Override protected void onServiceConnected() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xCC222222);
        box.setPadding(8, 8, 8, 8);

        TextView handle = btn("⠿");
        box.addView(handle);
        box.addView(row(btn("+", v -> zoom(0.5f)), btn("−", v -> zoom(-0.5f))));
        box.addView(row(btn("◀", v -> pan(-1, 0)), btn("▶", v -> pan(1, 0))));
        box.addView(row(btn("▲", v -> pan(0, -1)), btn("▼", v -> pan(0, 1))));
        box.addView(btn("⟲", v -> reset()));
        final TextView rot = btn("A");
        rot.setOnClickListener(v -> rotate(rot));
        box.addView(rot);

        final WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.x = 20; lp.y = 400;

        handle.setOnTouchListener(new View.OnTouchListener() {
            float sx, sy; int ox, oy;
            @Override public boolean onTouch(View v, MotionEvent ev) {
                switch (ev.getAction()) {
                    case MotionEvent.ACTION_DOWN: sx = ev.getRawX(); sy = ev.getRawY(); ox = lp.x; oy = lp.y; return true;
                    case MotionEvent.ACTION_MOVE:
                        lp.x = ox + (int) (ev.getRawX() - sx); lp.y = oy + (int) (ev.getRawY() - sy);
                        wm.updateViewLayout(panel, lp); return true;
                }
                return false;
            }
        });
        panel = box;
        wm.addView(panel, lp);
    }

    private TextView btn(String t) {
        TextView b = new TextView(this);
        b.setText(t); b.setTextColor(0xFFFFFFFF); b.setTextSize(22);
        b.setGravity(Gravity.CENTER); b.setMinWidth(110); b.setMinHeight(110);
        return b;
    }
    private TextView btn(String t, View.OnClickListener l) { TextView b = btn(t); b.setOnClickListener(l); return b; }
    private LinearLayout row(View a, View b) {
        LinearLayout r = new LinearLayout(this);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        r.addView(a); r.addView(b); return r;
    }

    private void zoom(float d) {
        MagnificationController mc = getMagnificationController();
        float old = mc.getScale();
        float s = Math.max(1f, Math.min(6f, old + d));
        mc.setScale(s, true);
        if (old <= 1.01f && s > 1f) {
            DisplayMetrics dm = getResources().getDisplayMetrics();
            mc.setCenter(dm.widthPixels / 2f, dm.heightPixels / 2f, true);
        }
    }
    private void pan(int dx, int dy) {
        MagnificationController mc = getMagnificationController();
        if (mc.getScale() <= 1.01f) return;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float step = dm.widthPixels / mc.getScale() / 3f;
        mc.setCenter(mc.getCenterX() + dx * step, mc.getCenterY() + dy * step, true);
    }
    // סיבוב מסך: חלון שקוף קטן שמכריח כיוון (אוטומטי / לאורך / לרוחב)
    private void rotate(TextView b) {
        rotMode = (rotMode + 1) % 3;
        if (rotView != null) { wm.removeView(rotView); rotView = null; }
        b.setText(rotMode == 0 ? "A" : rotMode == 1 ? "▯" : "▭");
        if (rotMode == 0) return;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(1, 1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT);
        lp.screenOrientation = rotMode == 1
            ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
        rotView = new View(this);
        wm.addView(rotView, lp);
    }
    private void reset() { getMagnificationController().reset(true); }

    @Override public boolean onUnbind(android.content.Intent i) {
        if (rotView != null) { wm.removeView(rotView); rotView = null; }
        if (panel != null) { wm.removeView(panel); panel = null; }
        return super.onUnbind(i);
    }
}
