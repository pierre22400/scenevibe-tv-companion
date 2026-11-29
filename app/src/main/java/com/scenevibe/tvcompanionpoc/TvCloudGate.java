package com.scenevibe.tvcompanionpoc;

import java.io.IOException;

/** Shares standby admission across transports. An admitted request may finish. */
final class TvCloudGate {
    static final TvCloudGate UNRESTRICTED = new TvCloudGate();
    private volatile boolean suspended;
    private volatile long wakeCount;

    /** Called from the service Looper before rescheduling any transport. */
    void setSuspended(boolean value) {
        if (suspended && !value) wakeCount++;
        suspended = value;
    }

    /** Indicates a wake since the last successful association check. */
    long wakeCount() { return wakeCount; }

    /** Checks whether new Cloud I/O is currently allowed. */
    boolean permitsNetwork() { return !suspended; }

    /** Rejects the next network exchange without changing credentials or cache. */
    void requireNetwork() throws Suspended {
        if (suspended) throw new Suspended();
    }

    /** A standby deferral, distinct from server refusal or network failure. */
    static final class Suspended extends IOException {
        /** Uses a stable cause that does not expose any connection details. */
        Suspended() { super("TV_CLOUD_STANDBY"); }
    }
}
