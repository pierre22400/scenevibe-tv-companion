package com.scenevibe.tvcompanionpoc;

import java.util.concurrent.ThreadLocalRandom;

/** Timings from the 001-B reference, measured in monotonic milliseconds. */
final class TvCloudPollingPolicy {
    static final long ACTIVE_MS = 10_000L;
    static final long IDLE_MS = 130_000L;
    static final long PROGRESS_MS = 3_000L;
    static final long ASSOCIATION_RECHECK_MS = 900_000L;
    static final int MAX_FAILURES = 5;

    /** Forces a refresh after a wake, identity change or near the current deadline. */
    static boolean recheckAssociation(long now, long checked, long deadline, boolean sameIdentity, boolean sameWake) {
        return !sameIdentity || !sameWake || checked < 0 || now - checked >= ASSOCIATION_RECHECK_MS
                || deadline - now <= 2 * IDLE_MS;
    }

    /** Retries with bounded dispersion after network failure. */
    static long retryDelay(int failures) {
        return retryBase(failures) + ThreadLocalRandom.current().nextLong(1_000L);
    }

    /** Exposes the deterministic backoff part for the qualification clock. */
    static long retryBase(int failures) {
        return Math.min(299_000L, 20_000L << Math.max(0, Math.min(MAX_FAILURES, failures) - 1));
    }
}
