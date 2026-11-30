package pl.offline.cisza;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.res.ColorStateList;
import android.os.SystemClock;
import android.widget.ImageView;
import java.util.Locale;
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
    private TextView timer;
    private TextView timerLabel;
    private int renderedState = -1;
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
        getWindow().setStatusBarColor(0xff15132b);
        getWindow().setNavigationBarColor(0xff101222);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{0xff282048, 0xff15172c, 0xff101222}));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER);
        content.setPadding(dp(28), dp(28), dp(28), dp(28));
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            content.setPadding(dp(28) + insets.getSystemWindowInsetLeft(),
                dp(28) + insets.getSystemWindowInsetTop(), dp(28) + insets.getSystemWindowInsetRight(),
                dp(28) + insets.getSystemWindowInsetBottom());
            return insets;
        });
        scroll.addView(content);
        setContentView(scroll);
        ImageView moon = new ImageView(this);
        moon.setImageResource(R.drawable.moon);
        moon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        moon.setBackground(panel(0xff352b59, 48));
        content.addView(moon, new LinearLayout.LayoutParams(dp(94), dp(94)));

        TextView title = label("Cicha pora", 40, 0xfffaf2ff);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        add(content, title, 14);
        status = label("", 16, 0xffd6cce7);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(content, status, 7);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(dp(12), dp(23), dp(12), dp(24));
        GradientDrawable cardBackground = panel(0xff292441, 25);
        cardBackground.setStroke(dp(1), 0xff504466);
        card.setBackground(cardBackground);
        timerLabel = label("", 15, 0xffd6cce7);
        card.addView(timerLabel);
        timer = label("00:00:00", 43, 0xfff9dcaa);
        timer.setTypeface(Typeface.MONOSPACE);
        timer.setSingleLine();
        timer.setAutoSizeTextTypeUniformWithConfiguration(20, 43, 1,
            android.util.TypedValue.COMPLEX_UNIT_SP);
        LinearLayout.LayoutParams timerLayout = new LinearLayout.LayoutParams(-1, dp(65));
        timerLayout.topMargin = dp(4);
        card.addView(timer, timerLayout);
        add(content, card, 32);

        primary = button(0xffe3d3ff, 0xff25183e);
        add(content, primary, 18);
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
        int state = running ? 2 : starting ? 1 : 0;
        long lastSession = PlaybackService.lastSessionDuration(this);
        if (renderedState != state) {
            renderedState = state;
            status.setText(running ? "Kołysanka gra w pętli" :
                starting ? "Uruchamianie kołysanki…" : "Kołysanka gotowa do odtwarzania offline");
            timerLabel.setText(running || lastSession < 0 ? "Czas sesji" : "Ostatnia sesja");
            primary.setText(running ? "Zakończ sesję" : "Włącz cichą porę");
            primary.setEnabled(!starting);
        }

        long elapsed = running ? SystemClock.elapsedRealtime() - PlaybackService.sessionStart :
            Math.max(0, lastSession);
        long seconds = elapsed / 1000;
        String time = String.format(Locale.ROOT, "%02d:%02d:%02d",
            seconds / 3600, seconds / 60 % 60, seconds % 60);
        if (!time.contentEquals(timer.getText())) timer.setText(time);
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
        view.setGravity(Gravity.CENTER);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private Button button(int background, int foreground) {
        Button view = new Button(this);
        GradientDrawable shape = panel(background, 22);
        view.setBackground(new android.graphics.drawable.RippleDrawable(
            ColorStateList.valueOf(0x32ffffff), shape, null));
        view.setTextColor(foreground);
        view.setTextSize(17);
        view.setAllCaps(false);
        view.setMinHeight(dp(62));
        view.setPadding(dp(12), dp(8), dp(12), dp(8));
        return view;
    }

    private GradientDrawable panel(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private void add(LinearLayout parent, View view, int topMargin) {
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.topMargin = dp(topMargin);
        parent.addView(view, layout);
    }
}
