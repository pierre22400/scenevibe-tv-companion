package com.scenevibe.tvcompanionpoc;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.os.Build;
import android.os.Handler;
import android.os.PowerManager;
import android.util.Log;
import android.view.Display;
import java.util.List;
import java.util.function.Consumer;

/** Observes native state changes. It owns no timer, wakelock or network access. */
final class TvCloudPowerMonitor implements DisplayManager.DisplayListener, AutoCloseable {
    private static final String TAG = "SceneVibeCloudPower";
    private final Context context;
    private final Consumer<Boolean> onStandby;
    private final PowerManager power;
    private final DisplayManager displays;
    private final AudioManager audio;
    private final boolean audioRegistered;
    private boolean closed;
    private Boolean standby;
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        /** Re-reads power and display state after a native screen event. */
        @Override public void onReceive(Context context, Intent intent) { sample(); }
    };
    private final AudioManager.AudioPlaybackCallback playback = new AudioManager.AudioPlaybackCallback() {
        /** Re-evaluates ambiguous display state when active audio changes. */
        @Override public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> configurations) { sample(); }
    };

    /** Registers local observers on the same Looper as discovery. */
    TvCloudPowerMonitor(Context context, Handler handler, Consumer<Boolean> onStandby) {
        this.context = context;
        this.onStandby = onStandby;
        power = context.getSystemService(PowerManager.class);
        displays = context.getSystemService(DisplayManager.class);
        audio = context.getSystemService(AudioManager.class);
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(screen, filter, null, handler, Context.RECEIVER_NOT_EXPORTED);
        else context.registerReceiver(screen, filter, null, handler);
        if (displays != null) displays.registerDisplayListener(this, handler);
        boolean observing = false;
        if (audio != null) {
            try {
                audio.registerAudioPlaybackCallback(playback, handler);
                observing = true;
            } catch (RuntimeException unavailable) {
                Log.w(TAG, "AUDIO_OBSERVATION_UNAVAILABLE");
            }
        }
        audioRegistered = observing;
        sample();
    }

    /** Publishes a transition only after sampling all independent signals. */
    private void sample() {
        if (closed) return;
        Display display = displays == null ? null : displays.getDisplay(Display.DEFAULT_DISPLAY);
        TvCloudPowerPolicy.DisplayPower displayPower = switch (display == null ? Display.STATE_UNKNOWN : display.getState()) {
            case Display.STATE_OFF, Display.STATE_DOZE, Display.STATE_DOZE_SUSPEND -> TvCloudPowerPolicy.DisplayPower.INACTIVE;
            case Display.STATE_ON -> TvCloudPowerPolicy.DisplayPower.ON;
            default -> TvCloudPowerPolicy.DisplayPower.UNKNOWN;
        };
        boolean interactive = power == null || power.isInteractive();
        boolean audioMayBePlaying = !audioRegistered || audio.isMusicActive();
        boolean next = TvCloudPowerPolicy.confirmedStandby(interactive, displayPower, audioMayBePlaying);
        if (standby != null && standby == next) return;
        standby = next;
        Log.i(TAG, "standby=" + next + " interactive=" + interactive + " display=" + displayPower
                + " audioMayBePlaying=" + audioMayBePlaying);
        onStandby.accept(next);
    }

    /** Samples when the primary display appears. */
    @Override public void onDisplayAdded(int id) { onDisplayChanged(id); }
    /** Re-evaluates uncertainty when the primary display disappears. */
    @Override public void onDisplayRemoved(int id) { onDisplayChanged(id); }
    /** Secondary display changes cannot infer TV standby. */
    @Override public void onDisplayChanged(int id) { if (id == Display.DEFAULT_DISPLAY) sample(); }

    /** Removes every observer during service teardown. */
    @Override public void close() {
        if (closed) return;
        closed = true;
        context.unregisterReceiver(screen);
        if (displays != null) displays.unregisterDisplayListener(this);
        if (audioRegistered) audio.unregisterAudioPlaybackCallback(playback);
    }
}
