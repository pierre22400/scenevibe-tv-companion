package com.scenevibe.tvcompanionpoc;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.Display;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;
import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

/** Exercises the production callbacks with Android API 31 system services. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=31, manifest=Config.NONE)
@LooperMode(LooperMode.Mode.PAUSED)
public final class TvCloudPowerMonitorTest {
    /** Confirms that only matching signals switch standby and that close removes observation. */
    @Test public void requiresBothNativeSignalsAndDoesNotEmitAfterClose() {
        Context context = RuntimeEnvironment.getApplication();
        PowerManager power = context.getSystemService(PowerManager.class);
        AudioManager audio = context.getSystemService(AudioManager.class);
        Display display = context.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        shadowOf(power).setIsInteractive(true);
        shadowOf(display).setState(Display.STATE_ON);
        List<Boolean> events = new ArrayList<>();
        TvCloudPowerMonitor monitor = new TvCloudPowerMonitor(context, new Handler(Looper.getMainLooper()), events::add);
        try {
            shadowOf(display).setState(Display.STATE_OFF);
            monitor.onDisplayChanged(Display.DEFAULT_DISPLAY);
            assertEquals(List.of(false), events);
            shadowOf(power).setIsInteractive(false);
            monitor.onDisplayChanged(Display.DEFAULT_DISPLAY);
            monitor.onDisplayChanged(Display.DEFAULT_DISPLAY);
            assertEquals(List.of(false, true), events);
            shadowOf(audio).setIsMusicActive(true);
            shadowOf(audio).setActivePlaybackConfigurationsFor(List.of(), true);
            assertEquals(List.of(false, true, false), events);
            shadowOf(audio).setIsMusicActive(false);
            shadowOf(audio).setActivePlaybackConfigurationsFor(List.of(), true);
            assertEquals(List.of(false, true, false, true), events);
            shadowOf(power).setIsInteractive(true);
            monitor.onDisplayChanged(Display.DEFAULT_DISPLAY);
            assertEquals(List.of(false, true, false, true, false), events);
        } finally { monitor.close(); }
        shadowOf(power).setIsInteractive(false);
        monitor.onDisplayChanged(Display.DEFAULT_DISPLAY);
        assertEquals(List.of(false, true, false, true, false), events);
    }
}
