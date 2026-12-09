package com.zoombutton;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityService.MagnificationController;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.TextView;
import android.widget.Toast;

public class ZoomService extends AccessibilityService {
    private WindowManager wm;
    private TextView bubble;
    private WindowManager.LayoutParams blp;
    private View pinchView;
    private boolean pinchOn = false;
    private ScaleGestureDetector sgd;
    private float lastX, lastY;
    private int lastCount = 0;
    private SharedPreferences prefs;
    private SharedPreferences.OnSharedPreferenceChangeListener prefL;
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean longFired = false;
    private final Runnable longRun = new Runnable() {
        @Override public void run() {
            longFired = true;
            getMagnificationController().reset(true);
            bubble.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        }
    };

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override protected void onServiceConnected() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        prefs = getSharedPreferences("zb", MODE_PRIVATE);

        sgd = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                MagnificationController mc = getMagnificationController();
                float old = mc.getScale();
                float s = Math.max(1f, Math.min(8f, old * d.getScaleFactor()));
                mc.setScale(s, false);
                if (old <= 1.01f && s > 1.01f) mc.setCenter(d.getFocusX(), d.getFocusY(), false);
                return true;
            }
        });

        bubble = new TextView(this);
        bubble.setText("🔍");
        bubble.setTextColor(0xFFFFFFFF);
        bubble.setGravity(Gravity.CENTER);

        blp = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        blp.gravity = Gravity.TOP | Gravity.START;
        blp.x = dp(4); blp.y = dp(200);

        // לחיצה = הפעלה/כיבוי, לחיצה ארוכה = איפוס זום, גרירה = הזזת הבועה
        bubble.setOnTouchListener(new View.OnTouchListener() {
            float sx, sy; int ox, oy; boolean moved;
            @Override public boolean onTouch(View v, MotionEvent ev) {
                switch (ev.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        sx = ev.getRawX(); sy = ev.getRawY(); ox = blp.x; oy = blp.y;
                        moved = false; longFired = false;
                        h.postDelayed(longRun, 700);
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.abs(ev.getRawX() - sx) > dp(8) || Math.abs(ev.getRawY() - sy) > dp(8)) {
                            moved = true; h.removeCallbacks(longRun);
                        }
                        if (moved) {
                            blp.x = ox + (int) (ev.getRawX() - sx); blp.y = oy + (int) (ev.getRawY() - sy);
                            wm.updateViewLayout(bubble, blp);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        h.removeCallbacks(longRun);
                        if (!moved && !longFired) h.post(() -> tap());
                        return true;
                    case MotionEvent.ACTION_CANCEL:
                        h.removeCallbacks(longRun);
                        return true;
                }
                return false;
            }
        });

        applyStyle();
        wm.addView(bubble, blp);

        prefL = (sp, k) -> {
            boolean lens = "lens".equals(prefs.getString("mode", "lens"));
            if (lens && pinchOn) setPinch(false);
            applyStyle();
        };
        prefs.registerOnSharedPreferenceChangeListener(prefL);
        LensService.onChange = () -> applyStyle();
    }

    private void applyStyle() {
        if (bubble == null) return;
        float sc = prefs.getFloat("scale2", 0.7f);
        blp.width = dp((int) (36 * sc)); blp.height = blp.width;
        bubble.setTextSize(Math.min(34f, 15f * sc));
        boolean lens = "lens".equals(prefs.getString("mode", "lens"));
        if (!lens && LensService.running) stopService(new Intent(this, LensService.class));
        boolean active = lens ? LensService.shown : pinchOn;
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(active ? 0xCC1B8F4A : 0x99000000);
        bubble.setBackground(g);
        bubble.setAlpha(active ? 0.9f : 0.35f);
        if (bubble.isAttachedToWindow()) wm.updateViewLayout(bubble, blp);
    }

    private void tap() {
        boolean lens = "lens".equals(prefs.getString("mode", "lens"));
        if (!lens) { setPinch(!pinchOn); return; }
        if (pinchOn) setPinch(false);
        if (LensService.running) {
            startService(new Intent(this, LensService.class).setAction("TOGGLE"));
        } else if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "צריך לאשר 'הצגה מעל אפליקציות אחרות' באפליקציית כפתור זום", Toast.LENGTH_LONG).show();
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else {
            startActivity(new Intent(this, LensLaunchActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }

    private void setPinch(boolean on) {
        pinchOn = on;
        if (on) {
            pinchView = new View(this);
            pinchView.setOnTouchListener((v, e) -> handleTouch(e));
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
            wm.addView(pinchView, lp);
            wm.removeView(bubble);
            wm.addView(bubble, blp);
        } else if (pinchView != null) {
            wm.removeView(pinchView);
            pinchView = null;
        }
        applyStyle();
    }

    private boolean handleTouch(MotionEvent e) {
        sgd.onTouchEvent(e);
        int n = e.getPointerCount();
        float cx = 0, cy = 0;
        for (int i = 0; i < n; i++) { cx += e.getX(i); cy += e.getY(i); }
        cx /= n; cy /= n;
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { lastCount = 0; return true; }
        if (n != lastCount || a == MotionEvent.ACTION_DOWN) {
            lastCount = n; lastX = cx; lastY = cy;
        } else if (a == MotionEvent.ACTION_MOVE) {
            MagnificationController mc = getMagnificationController();
            float sc = mc.getScale();
            if (sc > 1.01f) {
                mc.setCenter(mc.getCenterX() - (cx - lastX) / sc, mc.getCenterY() - (cy - lastY) / sc, false);
            }
            lastX = cx; lastY = cy;
        }
        return true;
    }

    @Override public boolean onUnbind(Intent i) {
        LensService.onChange = null;
        if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(prefL);
        h.removeCallbacks(longRun);
        if (pinchView != null) { wm.removeView(pinchView); pinchView = null; }
        if (bubble != null) { wm.removeView(bubble); bubble = null; }
        if (LensService.running) stopService(new Intent(this, LensService.class));
        return super.onUnbind(i);
    }
}
