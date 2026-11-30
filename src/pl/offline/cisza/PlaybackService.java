package pl.offline.cisza;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.widget.Toast;
import java.io.IOException;

public class PlaybackService extends Service {
    private static final String CHANNEL = "playback";
    private static final int MIN_BRIGHTNESS = 0;
    static boolean active;
    static boolean starting;
    static long sessionStart;
    private MediaPlayer player;

    @Override public IBinder onBind(Intent intent) {
        return null;
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "stop".equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (active || starting) return START_NOT_STICKY;
        starting = true;
        startForeground(1, notification());
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            player.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK);
            try (AssetFileDescriptor audio = getAssets().openFd("kolysanka.ogg")) {
                player.setDataSource(audio.getFileDescriptor(), audio.getStartOffset(), audio.getLength());
            }
            player.setLooping(true);
            player.setOnErrorListener((media, what, extra) -> {
                showError();
                stopSelf();
                return true;
            });
            player.setOnPreparedListener(media -> {
                try {
                    applySettings();
                    media.start();
                    sessionStart = SystemClock.elapsedRealtime();
                    active = true;
                    starting = false;
                    getSystemService(NotificationManager.class).notify(1, notification());
                } catch (RuntimeException error) {
                    showError();
                    stopSelf();
                }
            });
            player.prepareAsync();
        } catch (IOException | RuntimeException error) {
            showError();
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private Notification notification() {
        getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel(CHANNEL, "Odtwarzanie muzyki", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
            PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 0,
            new Intent(this, PlaybackService.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, CHANNEL)
            .setContentTitle("Cicha pora")
            .setContentText("Odtwarzanie muzyki offline")
            .setSmallIcon(R.drawable.ic_notification)
            .setShowWhen(active)
            .setUsesChronometer(active)
            .setWhen(System.currentTimeMillis())
            .setContentIntent(open)
            .addAction(new Notification.Action.Builder(null, "Zakończ", stop).build())
            .setOngoing(true)
            .build();
    }

    private void applySettings() {
        AudioManager audio = getSystemService(AudioManager.class);
        SharedPreferences state = settings(this);
        if (!state.edit()
                .putInt("ringer", audio.getRingerMode())
                .putInt("brightness", read(this, Settings.System.SCREEN_BRIGHTNESS, 128))
                .putInt("mode", read(this, Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL))
                .putBoolean("restore", true).commit()) {
            throw new IllegalStateException("Cannot save previous settings");
        }
        audio.setRingerMode(AudioManager.RINGER_MODE_VIBRATE);
        if (audio.getRingerMode() != AudioManager.RINGER_MODE_VIBRATE ||
                !write(this, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL) ||
                !write(this, Settings.System.SCREEN_BRIGHTNESS, MIN_BRIGHTNESS)) {
            throw new IllegalStateException("Cannot apply quiet settings");
        }
    }

    static void restoreSettings(Context context) {
        SharedPreferences state = settings(context);
        if (!state.getBoolean("restore", false)) return;
        AudioManager audio = context.getSystemService(AudioManager.class);
        boolean restored = true;
        try {
            if (audio.getRingerMode() == AudioManager.RINGER_MODE_VIBRATE) {
                audio.setRingerMode(state.getInt("ringer", AudioManager.RINGER_MODE_NORMAL));
            }
        } catch (SecurityException error) {
            restored = false;
        }
        try {
            if (read(context, Settings.System.SCREEN_BRIGHTNESS_MODE, -1) ==
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL) {
                if (read(context, Settings.System.SCREEN_BRIGHTNESS, -1) == MIN_BRIGHTNESS) {
                    restored &= write(context, Settings.System.SCREEN_BRIGHTNESS, state.getInt("brightness", 128));
                }
                restored &= write(context, Settings.System.SCREEN_BRIGHTNESS_MODE,
                    state.getInt("mode", Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL));
            }
        } catch (SecurityException error) {
            restored = false;
        }
        if (restored) state.edit().clear().apply();
    }

    private static SharedPreferences settings(Context context) {
        return context.getSharedPreferences("previous_settings", MODE_PRIVATE);
    }

    private static int read(Context context, String key, int fallback) {
        return Settings.System.getInt(context.getContentResolver(), key, fallback);
    }

    private static boolean write(Context context, String key, int value) {
        return Settings.System.putInt(context.getContentResolver(), key, value);
    }

    private void showError() {
        Toast.makeText(this, "Nie udało się włączyć cichej pory. Sprawdź uprawnienia aplikacji.",
            Toast.LENGTH_LONG).show();
    }

    static long lastSessionDuration(Context context) {
        return context.getSharedPreferences("session", MODE_PRIVATE).getLong("duration", -1);
    }

    @Override public void onDestroy() {
        if (active) {
            getSharedPreferences("session", MODE_PRIVATE).edit()
                .putLong("duration", SystemClock.elapsedRealtime() - sessionStart).apply();
        }
        if (player != null) player.release();
        restoreSettings(this);
        active = false;
        starting = false;
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }
}
