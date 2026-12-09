package com.zoombutton;

import android.app.*;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.*;
import android.util.DisplayMetrics;
import android.view.*;
import android.widget.*;
import java.nio.ByteBuffer;

public class LensService extends Service {
    private MediaProjection projection;
    private VirtualDisplay vd;
    private ImageReader reader;
    private HandlerThread ht;
    private Handler bg, ui;
    private WindowManager wm;
    private volatile Bitmap bmp;
    private volatile boolean pending, stopping;
    private int sw, sh, dpi, panelH, fx, fy, fw, fh;
    private float zoom = 2.5f;
    private FrameLayout panel;
    private LensView lensView;
    private View frame;
    private WindowManager.LayoutParams panelLp, frameLp;

    @Override public IBinder onBind(Intent i) { return null; }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override public int onStartCommand(Intent in, int flags, int id) {
        if (in == null || panel != null) return START_NOT_STICKY;
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("lens", "עדשה", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "lens")
            .setContentTitle("עדשת הגדלה פעילה")
            .setContentText("לחץ לפתיחת האפליקציה ולכיבוי העדשה")
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
            .build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        else startForeground(1, n);

        ui = new Handler(Looper.getMainLooper());
        ht = new HandlerThread("lens"); ht.start(); bg = new Handler(ht.getLooper());
        MediaProjectionManager m = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        projection = m.getMediaProjection(in.getIntExtra("code", 0), (Intent) in.getParcelableExtra("data"));
        if (projection == null) { stopSelf(); return START_NOT_STICKY; }
        projection.registerCallback(new MediaProjection.Callback() {
            @Override public void onStop() { if (!stopping) ui.post(() -> stopSelf()); }
        }, ui);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        measure();
        startCapture();
        buildUi();
        return START_NOT_STICKY;
    }

    private void measure() {
        DisplayMetrics dm = new DisplayMetrics();
        wm.getDefaultDisplay().getRealMetrics(dm);
        sw = dm.widthPixels; sh = dm.heightPixels; dpi = dm.densityDpi;
        panelH = (int) (sh * 0.26f);
    }

    private void startCapture() {
        reader = ImageReader.newInstance(sw, sh, PixelFormat.RGBA_8888, 2);
        reader.setOnImageAvailableListener(r -> {
            Image img = null;
            try {
                img = r.acquireLatestImage();
                if (img == null) return;
                Image.Plane p = img.getPlanes()[0];
                int pw = p.getRowStride() / p.getPixelStride();
                Bitmap b = bmp;
                if (b == null || b.getWidth() != pw || b.getHeight() != sh) {
                    b = Bitmap.createBitmap(pw, sh, Bitmap.Config.ARGB_8888);
                    bmp = b;
                }
                ByteBuffer buf = p.getBuffer(); buf.rewind();
                b.copyPixelsFromBuffer(buf);
                if (!pending) {
                    pending = true;
                    ui.post(() -> { pending = false; if (lensView != null) lensView.invalidate(); });
                }
            } catch (Exception ignored) {
            } finally { if (img != null) img.close(); }
        }, bg);
        vd = projection.createVirtualDisplay("lens", sw, sh, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(), null, null);
    }

    private void buildUi() {
        int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;

        // מסגרת אדומה דקה שמסמנת את האזור המוגדל (לא נוגעת במגע)
        frame = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setStroke(dp(2), 0xFFFF3B30); g.setColor(0x00000000);
        frame.setBackground(g);
        frameLp = new WindowManager.LayoutParams(10, 10, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.TRANSLUCENT);
        frameLp.gravity = Gravity.TOP | Gravity.START;

        panel = new FrameLayout(this);
        panel.setBackgroundColor(0xFF000000);
        lensView = new LensView();
        panel.addView(lensView, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout bar = new LinearLayout(this);
        bar.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        bar.addView(ctl("−", v -> { zoom = Math.max(1.5f, zoom - 0.5f); layoutAll(); }));
        bar.addView(ctl("+", v -> { zoom = Math.min(6f, zoom + 0.5f); layoutAll(); }));
        bar.addView(ctl("✕", v -> stopSelf()));
        panel.addView(bar, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END));
        panelLp = new WindowManager.LayoutParams(sw, panelH, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags, PixelFormat.TRANSLUCENT);
        panelLp.gravity = Gravity.TOP | Gravity.START;

        fw = (int) (sw / zoom); fh = (int) (panelH / zoom);
        fx = (sw - fw) / 2; fy = sh / 2;
        computeFrame();
        wm.addView(frame, frameLp);
        wm.addView(panel, panelLp);
    }

    private TextView ctl(String t, View.OnClickListener l) {
        TextView b = new TextView(this);
        b.setText(t); b.setTextColor(0xFFFFFFFF); b.setTextSize(16); b.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL); g.setColor(0xCC333333);
        b.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(34), dp(34));
        p.setMargins(dp(3), dp(3), dp(3), dp(3));
        b.setLayoutParams(p);
        b.setOnClickListener(l);
        return b;
    }

    private void computeFrame() {
        fw = Math.max(dp(40), (int) (sw / zoom)); fh = Math.max(dp(30), (int) (panelH / zoom));
        fx = Math.max(0, Math.min(sw - fw, fx));
        fy = Math.max(0, Math.min(sh - fh, fy));
        frameLp.width = fw; frameLp.height = fh; frameLp.x = fx; frameLp.y = fy;
        boolean top = fy + fh / 2 > panelH + dp(8);
        panelLp.width = sw; panelLp.height = panelH; panelLp.x = 0;
        panelLp.y = top ? 0 : sh - panelH;
    }

    private void layoutAll() {
        computeFrame();
        if (frame != null && frame.isAttachedToWindow()) wm.updateViewLayout(frame, frameLp);
        if (panel != null && panel.isAttachedToWindow()) wm.updateViewLayout(panel, panelLp);
        if (lensView != null) lensView.invalidate();
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        if (panel == null) return;
        if (vd != null) vd.release();
        if (reader != null) reader.close();
        bmp = null;
        measure();
        startCapture();
        fx = Math.min(fx, sw); fy = Math.min(fy, sh);
        layoutAll();
    }

    private class LensView extends View {
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private float lx, ly;
        LensView() { super(LensService.this); }

        @Override protected void onDraw(Canvas canvas) {
            Bitmap b = bmp;
            if (b == null) return;
            int in = dp(2);
            Rect src = new Rect(fx + in, fy + in, fx + fw - in, fy + fh - in);
            canvas.drawBitmap(b, src, new Rect(0, 0, getWidth(), getHeight()), paint);
        }

        // גרירה בעדשה מזיזה את אזור ההגדלה, כמו גלילה של התוכן
        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: lx = e.getX(); ly = e.getY(); return true;
                case MotionEvent.ACTION_MOVE:
                    fx -= (int) ((e.getX() - lx) / zoom); fy -= (int) ((e.getY() - ly) / zoom);
                    lx = e.getX(); ly = e.getY();
                    layoutAll();
                    return true;
            }
            return true;
        }
    }

    @Override public void onDestroy() {
        stopping = true;
        try { if (frame != null) wm.removeView(frame); } catch (Exception ignored) {}
        try { if (panel != null) wm.removeView(panel); } catch (Exception ignored) {}
        if (vd != null) vd.release();
        if (reader != null) reader.close();
        if (projection != null) projection.stop();
        if (ht != null) ht.quitSafely();
        super.onDestroy();
    }
}
