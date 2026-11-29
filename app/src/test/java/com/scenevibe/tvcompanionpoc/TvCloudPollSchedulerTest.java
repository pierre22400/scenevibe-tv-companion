package com.scenevibe.tvcompanionpoc;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongConsumer;
import org.junit.Test;
import static org.junit.Assert.*;

/** Runs the real service scheduler with a deterministic clock and a loopback HTTP counter. */
public final class TvCloudPollSchedulerTest {
    /** Single delayed task, matching ownership of an Android service Looper. */
    private static final class Clock implements TvCloudPollScheduler.Loop {
        private long time, due;
        private Runnable pending;

        /** Returns virtual milliseconds. */
        @Override public long now() { return time; }
        /** Fails if the scheduler leaves more than one future task. */
        @Override public void post(Runnable task, long delay) {
            assertNull(pending);
            pending = task;
            due = time + delay;
        }
        /** Cancels only the currently posted task. */
        @Override public void remove(Runnable task) { if (pending == task) pending = null; }
        /** Advances through all eligible tasks without sleeping. */
        void advance(long distance) {
            long stop = time + distance;
            while (pending != null && due <= stop) {
                time = due;
                Runnable task = pending;
                pending = null;
                task.run();
            }
            time = stop;
        }
    }

    /** Counts actual HTTP exchanges before standby, through a virtual day, and on wake. */
    @Test public void threeReceiversStaySilentForVirtualDayAndWakeExactlyOnce() throws Exception {
        AtomicInteger requests = new AtomicInteger();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/poll", exchange -> {
            requests.incrementAndGet();
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        server.start();
        Clock clock = new Clock();
        try (TvCloudPollScheduler schedule = new TvCloudPollScheduler(clock)) {
            URI endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/poll");
            for (int i = 0; i < 3; i++) schedule.register(done -> {
                try {
                    schedule.gate().requireNetwork();
                    try (java.io.InputStream reply = endpoint.toURL().openStream()) {
                        assertEquals(-1, reply.read());
                    }
                } catch (Exception failure) { throw new AssertionError(failure); }
                done.accept(TvCloudPollingPolicy.IDLE_MS);
            });
            clock.advance(0);
            assertEquals(3, requests.get());
            schedule.setStandby(true);
            schedule.setStandby(true);
            clock.advance(86_400_000);
            assertEquals(3, requests.get());
            schedule.setStandby(false);
            schedule.setStandby(false);
            clock.advance(0);
            assertEquals(6, requests.get());
            clock.advance(129_999);
            assertEquals(6, requests.get());
            clock.advance(1);
            assertEquals(9, requests.get());
        } finally { server.stop(0); }
    }

    /** Distinguishes late completion of an admitted request from a new exchange. */
    @Test public void admittedCycleCannotScheduleOrOpenAnotherExchangeInStandby() throws Exception {
        Clock clock = new Clock();
        LongConsumer[] callback = {null};
        try (TvCloudPollScheduler schedule = new TvCloudPollScheduler(clock)) {
            TvCloudPollScheduler.Slot slot = schedule.register(done -> callback[0] = done);
            clock.advance(0);
            assertTrue(schedule.gate().permitsNetwork());
            schedule.setStandby(true);
            slot.requestNow();
            assertThrows(TvCloudGate.Suspended.class, schedule.gate()::requireNetwork);
            callback[0].accept(1);
            callback[0].accept(1);
            clock.advance(1000);
            assertNull(clock.pending);
            schedule.setStandby(false);
            assertEquals(1, schedule.gate().wakeCount());
            clock.advance(0);
            assertTrue(schedule.gate().permitsNetwork());
        }
    }

    /** Guards the exact energy and backoff thresholds independently of Android OEM behavior. */
    @Test public void standbyAndBackoffRequireAllSignals() {
        assertTrue(TvCloudPowerPolicy.confirmedStandby(false, TvCloudPowerPolicy.DisplayPower.INACTIVE, false));
        assertFalse(TvCloudPowerPolicy.confirmedStandby(false, TvCloudPowerPolicy.DisplayPower.UNKNOWN, false));
        assertFalse(TvCloudPowerPolicy.confirmedStandby(false, TvCloudPowerPolicy.DisplayPower.INACTIVE, true));
        assertFalse(TvCloudPowerPolicy.confirmedStandby(true, TvCloudPowerPolicy.DisplayPower.INACTIVE, false));
        assertEquals(20_000, TvCloudPollingPolicy.retryBase(1));
        assertEquals(160_000, TvCloudPollingPolicy.retryBase(4));
        assertEquals(299_000, TvCloudPollingPolicy.retryBase(5));
        assertFalse(TvCloudPollingPolicy.recheckAssociation(10, 0, 1_000_000, true, true));
        assertTrue(TvCloudPollingPolicy.recheckAssociation(10, 0, 1_000_000, true, false));
        assertTrue(TvCloudPollingPolicy.recheckAssociation(10, 0, 260_010, true, true));
    }
}
