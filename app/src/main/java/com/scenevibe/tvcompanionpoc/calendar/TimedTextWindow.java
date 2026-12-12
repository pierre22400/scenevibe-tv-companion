package com.scenevibe.tvcompanionpoc.calendar;

/**
 * Inclusive ceiling for a synchronized TEXT window in the TV wire format.
 * The AUDIO decoder and resource profile retain their separate, shorter limit.
 */
public final class TimedTextWindow {
    public static final long MAX_DURATION_MS = 3_600_000L;

    /** This namespace holds only the shared temporal limit. */
    private TimedTextWindow() {}
}
