package com.f4hwn.k5viewer;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * Beta testers have no adb: an uncaught exception is saved with the phone and app
 * versions, and shown at the next launch, ready to share.
 */
final class CrashReport {

    private static final String FILE = "crash.txt";
    private static boolean installed;

    private CrashReport() {}

    static void install(Context context) {
        if (installed) return;
        installed = true;
        Context app = context.getApplicationContext();
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            try {
                save(app, thread, error);
            } catch (Throwable ignored) {
                // never hide the original crash
            }
            if (previous != null) previous.uncaughtException(thread, error);
        });
    }

    /** The report of the last crash, or null. */
    static String pending(Context context) {
        File f = file(context);
        if (!f.exists()) return null;
        try {
            return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        } catch (Exception e) {
            f.delete();
            return null;
        }
    }

    static void clear(Context context) {
        file(context).delete();
    }

    private static File file(Context context) {
        return new File(context.getFilesDir(), FILE);
    }

    private static void save(Context context, Thread thread, Throwable error) throws Exception {
        StringWriter trace = new StringWriter();
        error.printStackTrace(new PrintWriter(trace));
        String version = "?";
        try {
            version = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (Exception ignored) {
        }
        String report = "K5 Viewer " + version + "\n"
                + Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE
                + " (API " + Build.VERSION.SDK_INT + ")\n"
                + "Thread: " + thread.getName() + "\n"
                + new java.util.Date() + "\n\n"
                + trace;
        try (FileOutputStream out = new FileOutputStream(file(context))) {
            out.write(report.getBytes(StandardCharsets.UTF_8));
        }
    }

    /** Shows the saved report, with Share and Restart. */
    public static final class ReportActivity extends Activity {

        @Override
        protected void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            String report = pending(this);
            if (report == null) {
                restart();
                return;
            }
            int pad = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 16, getResources().getDisplayMetrics());

            LinearLayout root = new LinearLayout(this);
            root.setOrientation(LinearLayout.VERTICAL);
            root.setPadding(pad, pad * 2, pad, pad);
            root.setFitsSystemWindows(true);

            TextView title = new TextView(this);
            title.setText("K5 Viewer crashed. Please share this report with the developer.");
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            title.setPadding(0, 0, 0, pad);
            root.addView(title);

            TextView body = new TextView(this);
            body.setText(report);
            body.setTypeface(Typeface.MONOSPACE);
            body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            body.setTextIsSelectable(true);
            ScrollView scroll = new ScrollView(this);
            scroll.addView(body);
            root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

            LinearLayout buttons = new LinearLayout(this);
            Button share = new Button(this);
            share.setText("Share");
            share.setOnClickListener(v -> {
                Intent send = new Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, "K5 Viewer crash report")
                        .putExtra(Intent.EXTRA_TEXT, report);
                startActivity(Intent.createChooser(send, "Share the crash report"));
            });
            Button restart = new Button(this);
            restart.setText("Restart");
            restart.setOnClickListener(v -> {
                clear(this);
                restart();
            });
            buttons.addView(share, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            buttons.addView(restart, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            root.addView(buttons);

            setContentView(root);
        }

        private void restart() {
            startActivity(new Intent(this, MainActivity.class));
            finish();
        }
    }
}
