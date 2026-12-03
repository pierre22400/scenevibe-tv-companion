package com.scenevibe.tvcompanionpoc;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Process;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/**
 * Prouve la continuité d'une copie publique sur Android TV avec les vrais
 * moteurs, le Keystore et le cache. La seule acquisition utilise le transport
 * possédé de la fixture et chaque restauration refuse tout appel Cloud.
 */
@RunWith(AndroidJUnit4.class)
public final class PublicAcquisitionRestartAndroidTest {
    private final Instrumentation instrument = InstrumentationRegistry.getInstrumentation();
    private final AtomicInteger offlineCalls = new AtomicInteger();

    /** Exécute les trois phases sur l'émulateur possédé en gardant une seule identité persistée. */
    @Test public void persistsAndRestoresAcquiredTrackWithoutCloud() throws Exception {
        assertTrue(BuildConfig.DEBUG && BuildConfig.PUBLIC_ACQUISITION_003 && BuildConfig.PUBLIC_VIEWER_001);
        assertTrue(BuildConfig.CLOUD_ORIGIN.isEmpty() && BuildConfig.EVENT_004_GATEWAY.isEmpty());
        String phase = InstrumentationRegistry.getArguments().getString("acquisitionPhase", "");
        assertTrue(java.util.List.of("seed", "process", "reboot").contains(phase));
        UiDevice remote = UiDevice.getInstance(instrument);
        assertEquals("1", remote.executeShellCommand("getprop ro.kernel.qemu").trim());
        PublicNativeFixture fixture = new PublicNativeFixture("public004_restart");
        var stateFile = new java.io.File(fixture.target.getFilesDir(), "public004-native-seed.json").toPath();
        PublicLocalAcquisition local = new PublicLocalAcquisition(fixture.target);
        if ("seed".equals(phase)) {
            fixture.pair();
            fixture.select();
            var binding = new PublicCatalogueCandidate.Binding(fixture.command, fixture.device, fixture.generation,
                    System.currentTimeMillis());
            var cache = new PublicMultimediaCache(fixture.target, fixture.generation, local);
            cache.download(new PublicCloudClient(fixture.state, fixture), binding, () -> false, false);
            assertEquals(1, fixture.claims);
            assertEquals(1, fixture.cacheReceipts);
            assertEquals(3, fixture.audioRequests);
            Files.write(stateFile, new JSONObject().put("pid", Process.myPid())
                    .put("device", fixture.device).put("generation", fixture.generation)
                    .put("sha256", binding.digest).toString().getBytes(StandardCharsets.UTF_8));
        } else {
            assertEquals("1", remote.executeShellCommand("settings get global airplane_mode_on").trim());
            JSONObject seed = new JSONObject(new String(Files.readAllBytes(stateFile), StandardCharsets.UTF_8));
            assertNotEquals(seed.getInt("pid"), Process.myPid());
            assertEquals(seed.getString("device"), fixture.device);
            assertEquals(seed.getString("generation"), fixture.generation);
            assertEquals(seed.getString("sha256"), local.read().binding.digest);
            assertEquals(0, fixture.claims);
        }
        assertNotNull(local.read());
        try (PublicCompanionOwner owner = new PublicCompanionOwner(fixture.target, fixture.state, (action, body, token) -> {
            offlineCalls.incrementAndGet();
            throw new IllegalStateException("OFFLINE_QUALIFICATION_NO_CLOUD");
        })) {
            owner.useLocalAcquisition(local, false);
            renderAcquired(fixture, owner, "reboot".equals(phase));
            assertEquals(0, offlineCalls.get());
        } finally {
            fixture.close(false);
        }
        HistoricalM5ContinuityTest.report(instrument, "SV004_NATIVE " + phase + " text_window=true audio_playback=true cloud_calls=0"
                + ("reboot".equals(phase) ? " mute_and_recalage=true" : ""));
    }

    /** Réutilise l'autorité de restauration et le renderer, via une vraie session MEDIA possédée. */
    private void renderAcquired(PublicNativeFixture fixture, PublicCompanionOwner owner, boolean checkControls) throws Exception {
        Activity activity = instrument.startActivitySync(new Intent(fixture.target, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        MediaSession[] active = new MediaSession[1];
        try {
            instrument.runOnMainSync(() -> {
                CloudMultimediaAdmission.useOwnedMediaSessionFixture(true);
                MediaSession media = new MediaSession(fixture.target, "OWN PUBLIC 004");
                active[0] = media;
                media.setMetadata(new MediaMetadata.Builder()
                        .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, "amzn1.dv.gti.baecadcc-c3ef-42a3-bce0-c241adaa992e")
                        .putString(MediaMetadata.METADATA_KEY_TITLE, "Columbo — Eaux troubles")
                        .putLong(MediaMetadata.METADATA_KEY_DURATION, 5884768L).build());
                playback(media, false, 0);
                media.setActive(true);
            });
            await(() -> NotificationAccess.isGranted(fixture.target), "Notification listener unavailable");
            owner.resumeLocalAcquisition();
            await(TvFirst009TextServiceOwner::multimediaActive, "Acquired Track not restored");
            var prepared = new PublicMultimediaCache(fixture.target, fixture.generation).read();
            assertEquals(6, prepared.track.calendar.events().size());
            assertEquals(3, prepared.track.audio.size());
            for (var event : prepared.track.calendar.events()) {
                long before = event.startMs() - 1_000L;
                boolean audio = prepared.track.audio.containsKey(event.eventId());
                int count = audio ? TvFirst009TextServiceOwner.multimediaAudioPlaybackStarts()
                        : TvFirst009TextServiceOwner.multimediaTextRequested();
                instrument.runOnMainSync(() -> playback(active[0], false, before));
                await(() -> TvFirst009TextServiceOwner.status().positionMs == before, "MEDIA position unavailable");
                instrument.runOnMainSync(() -> playback(active[0], true, before));
                await(() -> (audio ? TvFirst009TextServiceOwner.multimediaAudioPlaybackStarts()
                        : TvFirst009TextServiceOwner.multimediaTextRequested()) > count, "Offline comment not rendered");
                if (!audio) await(TvFirst009TextServiceOwner::multimediaTextAttached, "Offline text window not attached");
            }
            if (checkControls) CompanionMuteNativeChecks.exercise(instrument, active[0], "public004-offline");
        } finally {
            instrument.runOnMainSync(() -> {
                TvFirst009TextServiceOwner.requestStop(fixture.target);
                if (active[0] != null) active[0].release();
                CloudMultimediaAdmission.useOwnedMediaSessionFixture(false);
                activity.finish();
            });
        }
    }

    /** Injecte la position depuis le lecteur fictif de l'émulateur, sans commande du Companion. */
    private static void playback(MediaSession media, boolean playing, long position) {
        media.setPlaybackState(new PlaybackState.Builder().setState(playing ? PlaybackState.STATE_PLAYING
                : PlaybackState.STATE_PAUSED, position, playing ? 1f : 0f, SystemClock.elapsedRealtime()).build());
    }

    /** Attend une observation native de durée bornée et remonte le code de refus. */
    private static void await(BooleanSupplier condition, String reason) throws InterruptedException {
        long deadline = SystemClock.elapsedRealtime() + 15_000;
        while (SystemClock.elapsedRealtime() < deadline) {
            if (condition.getAsBoolean()) return;
            Thread.sleep(50);
        }
        fail(reason + " " + TvFirst009TextServiceOwner.status().code);
    }
}
