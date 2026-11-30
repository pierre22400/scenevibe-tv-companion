package com.scenevibe.tvcompanionpoc;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongConsumer;
import org.junit.Test;
import static org.junit.Assert.*;

/** Runs the real service scheduler with a deterministic clock and a loopback HTTP counter. */
public final class TvCloudPollSchedulerTest {
    /** Le réveil 004 laisse les trois slots garés jusqu'à une vraie boîte groupée. */
    @Test public void groupedWakeDoesNotScheduleThreeLegacyReads() {
        Clock clock = new Clock();
        AtomicInteger invocations = new AtomicInteger();
        try (TvCloudPollScheduler schedule = new TvCloudPollScheduler(clock)) {
            for (int source = 0; source < 3; source++)
                schedule.registerRequested((requested, done) -> {
                    invocations.incrementAndGet();
                    done.accept(TvCloudPollScheduler.WAIT_FOR_EVENT);
                }, false);
            schedule.setStandby(true, false);
            clock.advance(86_400_000);
            schedule.setStandby(false, false);
            clock.advance(86_400_000);
            assertEquals(0, invocations.get());
            assertTrue(schedule.gate().permitsNetwork());
        }
    }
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
        Clock clock = new Clock();
        try (ServerSocket server = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
             TvCloudPollScheduler schedule = new TvCloudPollScheduler(clock)) {
            Thread receiver = new Thread(() -> servePolls(server, requests), "resource001b-loopback");
            receiver.setDaemon(true);
            receiver.start();
            URI endpoint = URI.create("http://127.0.0.1:" + server.getLocalPort() + "/poll");
            for (int i = 0; i < 3; i++) schedule.register(done -> {
                try {
                    schedule.gate().requireNetwork();
                    java.net.URLConnection connection = endpoint.toURL().openConnection();
                    connection.setConnectTimeout(2_000);
                    connection.setReadTimeout(2_000);
                    try (java.io.InputStream reply = connection.getInputStream()) {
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
        }
    }

    /** Uses the common Java/Android networking surface, without JDK-specific HTTP modules. */
    private static void servePolls(ServerSocket server, AtomicInteger requests) {
        while (!server.isClosed()) {
            try (Socket socket = server.accept()) {
                socket.setSoTimeout(2_000);
                BufferedReader read = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
                if (!"GET /poll HTTP/1.1".equals(read.readLine())) return;
                String line;
                while ((line = read.readLine()) != null && !line.isEmpty()) { /* Discard fixture headers. */ }
                requests.incrementAndGet();
                socket.getOutputStream().write("HTTP/1.1 204 No Content\r\nConnection: close\r\n\r\n"
                        .getBytes(StandardCharsets.US_ASCII));
            } catch (IOException stopped) {
                if (!server.isClosed()) throw new AssertionError(stopped);
            }
        }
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

    /** Un cycle à la demande reste garé pendant un jour et reprend à chaque signal utile. */
    @Test public void eventReceiverParksAndCoalescesSignals() {
        Clock clock = new Clock();
        AtomicInteger requests = new AtomicInteger();
        try (TvCloudPollScheduler schedule = new TvCloudPollScheduler(clock)) {
            TvCloudPollScheduler.Slot slot = schedule.registerRequested((requested, done) -> {
                assertTrue(requested);
                requests.incrementAndGet();
                done.accept(TvCloudPollScheduler.WAIT_FOR_EVENT);
            });
            clock.advance(86_400_000L);
            assertEquals(1, requests.get());
            slot.requestNow();
            slot.requestNow();
            clock.advance(0);
            assertEquals(2, requests.get());
            schedule.setStandby(true);
            slot.requestNow();
            clock.advance(86_400_000L);
            assertEquals(2, requests.get());
            schedule.setStandby(false);
            clock.advance(0);
            assertEquals(3, requests.get());
        }
    }

    /** Les échéances de sécurité ne sont pas des demandes de nouvelles commandes. */
    @Test public void eventReceiverKeepsTimedAuthorizationSeparate() {
        Clock clock = new Clock();
        AtomicInteger discovery = new AtomicInteger();
        AtomicInteger validation = new AtomicInteger();
        try (TvCloudPollScheduler schedule = new TvCloudPollScheduler(clock)) {
            schedule.registerRequested((requested, done) -> {
                if (requested) discovery.incrementAndGet();
                else validation.incrementAndGet();
                done.accept(TvCloudPollingPolicy.ACTIVE_MS);
            });
            clock.advance(60_000L);
            assertEquals(1, discovery.get());
            assertEquals(6, validation.get());
        }
    }

    /** Une reprise explicitement locale n'inscrit aucune lecture avant le prochain événement. */
    @Test public void localPlaybackAtStartupKeepsNetworkSlotParked() {
        Clock clock = new Clock();
        AtomicInteger requests = new AtomicInteger();
        try (TvCloudPollScheduler schedule = new TvCloudPollScheduler(clock)) {
            var slot=schedule.registerRequested((requested,done)->{
                assertTrue(requested);
                requests.incrementAndGet();
                done.accept(TvCloudPollScheduler.WAIT_FOR_EVENT);
            }, false);
            clock.advance(24L*60*60*1000);
            assertEquals(0,requests.get());
            slot.requestNow();
            clock.advance(0);
            assertEquals(1,requests.get());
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
