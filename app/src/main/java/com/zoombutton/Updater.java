package com.zoombutton;

import android.content.*;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;

public class Updater {
    // שנה אם שם המשתמש או שם הריפו שונים
    static final String REPO = "0548494151es-png/ZoomButton";

    public interface Cb { void msg(String s); }

    public static void check(final Context c, final Cb cb) {
        final Handler h = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            try {
                HttpURLConnection con = (HttpURLConnection) new URL("https://api.github.com/repos/" + REPO + "/releases/latest").openConnection();
                con.setRequestProperty("Accept", "application/vnd.github+json");
                if (con.getResponseCode() != 200) { h.post(() -> cb.msg("לא נמצא עדכון (הריפו חייב להיות ציבורי)")); return; }
                JSONObject j = new JSONObject(read(con.getInputStream()));
                int remote = Integer.parseInt(j.getString("tag_name").replaceAll("\\D", ""));
                if (remote <= BuildConfig.VERSION_CODE) { h.post(() -> cb.msg("יש לך את הגרסה האחרונה")); return; }
                String url = j.getJSONArray("assets").getJSONObject(0).getString("browser_download_url");
                h.post(() -> cb.msg("מוריד גרסה " + remote + "..."));
                File dir = new File(c.getCacheDir(), "updates"); dir.mkdirs();
                File apk = new File(dir, "update.apk");
                HttpURLConnection d = (HttpURLConnection) new URL(url).openConnection();
                d.setInstanceFollowRedirects(true);
                try (InputStream in = d.getInputStream(); FileOutputStream out = new FileOutputStream(apk)) {
                    byte[] b = new byte[16384]; int n;
                    while ((n = in.read(b)) > 0) out.write(b, 0, n);
                }
                h.post(() -> install(c, apk));
            } catch (Exception e) { h.post(() -> cb.msg("שגיאה: " + e.getMessage())); }
        }).start();
    }

    private static void install(Context c, File apk) {
        if (!c.getPackageManager().canRequestPackageInstalls()) {
            c.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + c.getPackageName())).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return;
        }
        Uri u = FileProvider.getUriForFile(c, "com.zoombutton.fileprovider", apk);
        c.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int n;
        while ((n = in.read(b)) > 0) o.write(b, 0, n);
        return o.toString("UTF-8");
    }
}
