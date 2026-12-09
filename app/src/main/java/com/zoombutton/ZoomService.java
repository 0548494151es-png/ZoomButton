package com.zoombutton;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityService.MagnificationController;
import android.content.pm.ActivityInfo;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.*;

public class ZoomService extends AccessibilityService {
    private WindowManager wm;
    private LinearLayout panel;
    private WindowManager.LayoutParams plp;
    private View pinchView, rotView;
    private TextView bubble, resetB, rotB;
    private int rotMode = 0;
    private boolean pinchOn = false;
    private ScaleGestureDetector sgd;
    private float lastX, lastY;
    private int lastCount = 0;

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    private TextView circle(String t, int size, int color) {
        TextView b = new TextView(this);
        b.setText(t); b.setTextColor(0xFFFFFFFF); b.setTextSize(15);
        b.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(size), dp(size));
        p.setMargins(dp(2), 0, dp(2), 0);
        b.setLayoutParams(p);
        paint(b, color);
        return b;
    }
    private void paint(TextView b, int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL); g.setColor(color);
        b.setBackground(g);
    }

    @Override protected void onServiceConnected() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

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

        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.HORIZONTAL);
        panel.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        bubble = circle("🔍", 36, 0x88000000);
        resetB = circle("⟲", 32, 0xAA000000);
        rotB = circle("A", 32, 0xAA000000);
        resetB.setVisibility(View.GONE);
        rotB.setVisibility(View.GONE);
        panel.addView(bubble); panel.addView(resetB); panel.addView(rotB);

        resetB.setOnClickListener(v -> getMagnificationController().reset(true));
        rotB.setOnClickListener(v -> rotate());

        plp = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        plp.gravity = Gravity.TOP | Gravity.START;
        plp.x = dp(4); plp.y = dp(200);

        // לחיצה על הבועה = הפעלה/כיבוי מצב צביטה, גרירה = הזזת הבועה
        bubble.setOnTouchListener(new View.OnTouchListener() {
            float sx, sy; int ox, oy; boolean moved;
            @Override public boolean onTouch(View v, MotionEvent ev) {
                switch (ev.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        sx = ev.getRawX(); sy = ev.getRawY(); ox = plp.x; oy = plp.y; moved = false; return true;
                    case MotionEvent.ACTION_MOVE:
                        if (Math.abs(ev.getRawX() - sx) > dp(8) || Math.abs(ev.getRawY() - sy) > dp(8)) moved = true;
                        if (moved) {
                            plp.x = ox + (int) (ev.getRawX() - sx); plp.y = oy + (int) (ev.getRawY() - sy);
                            wm.updateViewLayout(panel, plp);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) setPinch(!pinchOn);
                        return true;
                }
                return false;
            }
        });
        wm.addView(panel, plp);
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
            // להחזיר את הבועה מעל שכבת הצביטה
            wm.removeView(panel);
            wm.addView(panel, plp);
        } else if (pinchView != null) {
            wm.removeView(pinchView);
            pinchView = null;
        }
        paint(bubble, on ? 0xCC1B8F4A : 0x88000000);
        resetB.setVisibility(on ? View.VISIBLE : View.GONE);
        rotB.setVisibility(on ? View.VISIBLE : View.GONE);
        wm.updateViewLayout(panel, plp);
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

    private void rotate() {
        rotMode = (rotMode + 1) % 3;
        if (rotView != null) { wm.removeView(rotView); rotView = null; }
        rotB.setText(rotMode == 0 ? "A" : rotMode == 1 ? "▯" : "▭");
        if (rotMode == 0) return;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(1, 1,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT);
        lp.screenOrientation = rotMode == 1
            ? ActivityInfo.SCREEN_ORIENTATION_PORTRAIT : ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE;
        rotView = new View(this);
        wm.addView(rotView, lp);
    }

    @Override public boolean onUnbind(android.content.Intent i) {
        if (pinchView != null) { wm.removeView(pinchView); pinchView = null; }
        if (rotView != null) { wm.removeView(rotView); rotView = null; }
        if (panel != null) { wm.removeView(panel); panel = null; }
        return super.onUnbind(i);
    }
}
