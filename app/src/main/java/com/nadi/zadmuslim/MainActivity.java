package com.nadi.zadmuslim;

import android.app.Activity;
import android.Manifest;
import android.content.pm.PackageManager;
import android.widget.Toast;
import android.app.AlarmManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.provider.Settings;
import android.os.Build;
import android.graphics.Color;
import android.view.Window;
import android.view.WindowManager;
import android.view.WindowInsets;
import android.webkit.WebView;
import android.webkit.WebSettings;
import android.webkit.WebViewClient;
import android.webkit.JavascriptInterface;
import java.io.InputStream;
import java.io.File;
import java.io.FileOutputStream;

public class MainActivity extends Activity {
    private WebView webView;
    private static final int PICK_ADHAN = 731;
    private static final int REQUEST_NOTIFICATIONS = 732;
    private File adhanFile;
    private MediaPlayer adhanPlayer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        adhanFile = new File(getFilesDir(), "adhan_audio");

        Window window = getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.setStatusBarColor(Color.parseColor("#173C2D"));
        window.setNavigationBarColor(Color.parseColor("#173C2D"));
        window.getDecorView().setSystemUiVisibility(0);

        if (Build.VERSION.SDK_INT >= 29) {
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        }

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#173C2D"));

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowFileAccessFromFileURLs(true);

        webView.setWebViewClient(new WebViewClient());
        webView.addJavascriptInterface(new AdhanBridge(), "AdhanBridge");
        webView.addJavascriptInterface(new AndroidRemindersBridge(), "AndroidReminders");

        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
        }

        webView.setOnApplyWindowInsetsListener((view, insets) -> {
            int top;
            int bottom;

            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars =
                    insets.getInsets(WindowInsets.Type.systemBars());
                top = bars.top;
                bottom = bars.bottom;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
            }

            view.setPadding(0, top, 0, bottom);
            return insets;
        });

        setContentView(webView);
        webView.requestApplyInsets();
        webView.loadUrl("file:///android_asset/index.html");
    }


    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATIONS) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                ReminderScheduler.scheduleAll(this);
                Toast.makeText(this, "تم تفعيل الإشعارات وجدولة التنبيهات",
                        Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "لم يتم منح إذن الإشعارات",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private class AndroidRemindersBridge {
        @JavascriptInterface
        public void saveSettings(String json) {
            boolean saved = getSharedPreferences("reminder_settings", MODE_PRIVATE)
                .edit()
                .putString("settings", json)
                .commit();

            if (saved) {
                ReminderScheduler.scheduleAll(MainActivity.this);
            }
        }

        @JavascriptInterface
        public void requestNotificationPermission() {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 33) {
                    if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                            != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(
                                new String[]{Manifest.permission.POST_NOTIFICATIONS},
                                REQUEST_NOTIFICATIONS
                        );
                    } else {
                        ReminderScheduler.scheduleAll(MainActivity.this);
                        Toast.makeText(MainActivity.this,
                                "الإشعارات مفعّلة بالفعل",
                                Toast.LENGTH_SHORT).show();
                    }
                } else {
                    ReminderScheduler.scheduleAll(MainActivity.this);
                    Toast.makeText(MainActivity.this,
                            "تم تحديث جدولة التنبيهات",
                            Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void requestExactAlarmPermission() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                AlarmManager alarmManager =
                    (AlarmManager) getSystemService(ALARM_SERVICE);
                if (alarmManager != null && !alarmManager.canScheduleExactAlarms()) {
                    Intent intent = new Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName())
                    );
                    startActivity(intent);
                }
            }
        }

        @JavascriptInterface
        public String loadSettings() {
            return getSharedPreferences("reminder_settings", MODE_PRIVATE)
                .getString("settings", "");
        }
    }

    private class AdhanBridge {
        @JavascriptInterface
        public void chooseAdhan() {
            runOnUiThread(() -> {
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("audio/*");
                startActivityForResult(intent, PICK_ADHAN);
            });
        }

        @JavascriptInterface
        public boolean hasAdhan() {
            return adhanFile.exists() && adhanFile.length() > 0;
        }

        @JavascriptInterface
        public String getAdhanUri() {
            if (!hasAdhan()) return "";
            return "file://" + adhanFile.getAbsolutePath();
        }

        @JavascriptInterface
        public void playAdhan() {
            runOnUiThread(() -> {
                try {
                    stopAdhanInternal();
                    adhanPlayer = new MediaPlayer();
                    adhanPlayer.setDataSource(adhanFile.getAbsolutePath());
                    adhanPlayer.setOnPreparedListener(MediaPlayer::start);
                    adhanPlayer.setOnCompletionListener(mp -> stopAdhanInternal());
                    adhanPlayer.setOnErrorListener((mp, what, extra) -> {
                        stopAdhanInternal();
                        webView.evaluateJavascript(
                            "alert('تعذر تشغيل ملف الأذان.')", null);
                        return true;
                    });
                    adhanPlayer.prepareAsync();
                } catch (Exception e) {
                    stopAdhanInternal();
                    webView.evaluateJavascript(
                        "alert('تعذر تشغيل ملف الأذان.')", null);
                }
            });
        }

        @JavascriptInterface
        public void stopAdhan() {
            runOnUiThread(() -> stopAdhanInternal());
        }

        @JavascriptInterface
        public void deleteAdhan() {
            runOnUiThread(() -> {
                if (adhanFile.exists()) adhanFile.delete();
                webView.evaluateJavascript(
                    "if(window.onAdhanDeleted)window.onAdhanDeleted()", null
                );
            });
        }
    }

    private void stopAdhanInternal() {
        if (adhanPlayer != null) {
            try {
                if (adhanPlayer.isPlaying()) adhanPlayer.stop();
            } catch (Exception ignored) {}
            adhanPlayer.release();
            adhanPlayer = null;
        }
    }

    @Override
    protected void onDestroy() {
        stopAdhanInternal();
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == PICK_ADHAN && resultCode == RESULT_OK &&
                data != null && data.getData() != null) {
            Uri uri = data.getData();

            try (InputStream input = getContentResolver().openInputStream(uri);
                 FileOutputStream output = new FileOutputStream(adhanFile)) {

                if (input == null) throw new Exception("تعذر فتح الملف");

                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                }

                String audioUri = "file://" + adhanFile.getAbsolutePath();
                webView.evaluateJavascript(
                    "if(window.onAdhanSelected)window.onAdhanSelected(" +
                    JSONObjectQuote(audioUri) + ")", null
                );

            } catch (Exception e) {
                if (adhanFile.exists()) adhanFile.delete();
                webView.evaluateJavascript(
                    "if(window.onAdhanError)window.onAdhanError()", null
                );
            }
        }
    }

    private String JSONObjectQuote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    @Override
    public void onBackPressed() {
        if (webView != null) {
            webView.evaluateJavascript(
                "(function(){if(typeof page!=='undefined' && page!=='home'){goBack();return true;}return false;})()",
                value -> {
                    if (!"true".equals(value)) {
                        MainActivity.super.onBackPressed();
                    }
                }
            );
        } else {
            super.onBackPressed();
        }
    }
}
