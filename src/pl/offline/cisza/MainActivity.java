package pl.offline.cisza;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {
    private Button primary;
    private TextView status;
    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            render();
            ui.postDelayed(this, 500);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (!PlaybackService.active && !PlaybackService.starting) PlaybackService.restoreSettings(this);
        getWindow().setStatusBarColor(0xff141728);
        getWindow().setNavigationBarColor(0xff141728);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xff141728);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setPadding(dp(28), dp(28), dp(28), dp(28));
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            content.setPadding(dp(28) + insets.getSystemWindowInsetLeft(),
                dp(28) + insets.getSystemWindowInsetTop(), dp(28) + insets.getSystemWindowInsetRight(),
                dp(28) + insets.getSystemWindowInsetBottom());
            return insets;
        });
        scroll.addView(content);
        setContentView(scroll);
        TextView title = label("Cicha pora", 42, 0xfff5f2ff);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        content.addView(title);
        content.addView(label("Wibracje, przyciemniony ekran i muzyka w pętli.", 18, 0xffccc8e0));
        status = label("", 16, 0xffccc8e0);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(content, status, 24);
        primary = button(0xffd8cbff, 0xff241744);
        add(content, primary, 16);
        primary.setOnClickListener(view -> onPrimary());
        render();
    }

    @Override public void onResume() {
        super.onResume();
        ui.post(refresh);
    }

    @Override public void onPause() {
        ui.removeCallbacks(refresh);
        super.onPause();
    }

    private void render() {
        boolean running = PlaybackService.active;
        boolean starting = PlaybackService.starting;
        String message = running ? "Kołysanka gra w pętli." :
            starting ? "Uruchamianie muzyki…" : "Kołysanka gotowa do odtwarzania offline.";
        if (!message.contentEquals(status.getText())) status.setText(message);
        primary.setText(running ? "Zakończ" : "Włącz cichą porę");
        primary.setEnabled(!starting);
    }

    private void onPrimary() {
        if (PlaybackService.active) {
            stopService(new Intent(this, PlaybackService.class));
            return;
        }
        if (!Settings.System.canWrite(this)) {
            explain("Zezwól na zmianę ustawień systemowych, aby aplikacja mogła zmniejszyć jasność.",
                new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName())));
            return;
        }
        if (!getSystemService(NotificationManager.class).isNotificationPolicyAccessGranted()) {
            explain("Zezwól aplikacji Cicha pora na dostęp do ustawień trybu Nie przeszkadzać, aby mogła zmieniać tryb dzwonka.",
                new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                !getPreferences(MODE_PRIVATE).getBoolean("asked_notifications", false)) {
            getPreferences(MODE_PRIVATE).edit().putBoolean("asked_notifications", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 2);
            return;
        }
        startForegroundService(new Intent(this, PlaybackService.class));
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == 2 && !PlaybackService.active) onPrimary();
    }

    private void explain(String message, Intent intent) {
        new android.app.AlertDialog.Builder(this).setMessage(message)
            .setPositiveButton("Otwórz ustawienia", (dialog, button) -> startActivity(intent))
            .setNegativeButton("Anuluj", null).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private TextView label(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private Button button(int background, int foreground) {
        Button view = new Button(this);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(background);
        shape.setCornerRadius(dp(20));
        view.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x32ffffff), shape, null));
        view.setTextColor(foreground);
        view.setTextSize(17);
        view.setAllCaps(false);
        view.setMinHeight(dp(62));
        view.setPadding(dp(12), dp(8), dp(12), dp(8));
        return view;
    }

    private void add(LinearLayout parent, View view, int topMargin) {
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.topMargin = dp(topMargin);
        parent.addView(view, layout);
    }
}
