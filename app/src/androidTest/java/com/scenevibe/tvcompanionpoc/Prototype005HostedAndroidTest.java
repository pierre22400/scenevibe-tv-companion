package com.scenevibe.tvcompanionpoc;

import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.net.TrafficStats;
import android.os.Process;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.scenevibe.tvcompanionpoc.presentation.TvAccountSource;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

/**
 * Exerce la qualification 005 sur l'instance HTTPS réelle, avec un émulateur isolé.
 * Le Companion conserve sa vraie identité dans le Keystore. Seuls les codes
 * de saisie éphémères sortent de l'émulateur et sont chiffrés par le workflow.
 */
@RunWith(AndroidJUnit4.class)
public final class Prototype005HostedAndroidTest {
    private final Instrumentation instrument = InstrumentationRegistry.getInstrumentation();
    private final Context target = instrument.getTargetContext();

    /** Atteste que ce banc ne fonctionne que sur l'émulateur et le profil 005. */
    private androidx.test.uiautomator.UiDevice verifyEmulator() throws Exception {
        assertTrue(BuildConfig.DEBUG && BuildConfig.PROTOTYPE_005 && BuildConfig.MANUAL_INBOX_004C);
        return HistoricalM5ContinuityTest.device(instrument);
    }

    /** Fait avancer une session MEDIA possédée par le banc sans ouvrir Prime ni Netflix. */
    private static void publishPlayback(android.media.session.MediaSession media, long position, boolean playing) {
        int state = playing ? android.media.session.PlaybackState.STATE_PLAYING
                : android.media.session.PlaybackState.STATE_PAUSED;
        media.setPlaybackState(new android.media.session.PlaybackState.Builder()
                .setState(state, position, playing ? 1f : 0f, SystemClock.elapsedRealtime()).build());
    }

    /** Vérifie le rendu natif de chaque TEXT et AUDIO en utilisant l'identité réellement reçue. */
    private void render(StudioMultimediaPackage track, MultimediaDeliveryProfile profile,
                        Runnable start, String scope) throws Exception {
        var identity = new org.json.JSONObject(TvFirst008Wire.utf8(profile.runtimeBytes))
                .getJSONObject("mediaIdentity");
        var media = new android.media.session.MediaSession(target, "Scène de qualification 005");
        try {
            instrument.runOnMainSync(() -> {
                CloudMultimediaAdmission.useOwnedMediaSessionFixture(true);
                media.setMetadata(new android.media.MediaMetadata.Builder()
                        .putString(android.media.MediaMetadata.METADATA_KEY_MEDIA_ID, identity.optString("videoId"))
                        .putString(android.media.MediaMetadata.METADATA_KEY_TITLE, identity.optString("title"))
                        .putLong(android.media.MediaMetadata.METADATA_KEY_DURATION, identity.optLong("durationMs")).build());
                publishPlayback(media, 0, false);
                media.setActive(true);
                start.run();
            });
            await(TvFirst009TextServiceOwner::multimediaActive, "Activation explicite " + scope, 30_000);
            int texts = 0;
            int audios = 0;
            for (var event : track.calendar.events()) {
                boolean audio = track.audio.containsKey(event.eventId());
                long before = Math.max(0, event.startMs() - 700);
                instrument.runOnMainSync(() -> publishPlayback(media, before, false));
                await(() -> TvFirst009TextServiceOwner.status().positionMs == before, "Position MEDIA non observée", 15_000);
                int initial = audio ? TvFirst009TextServiceOwner.multimediaAudioPlaybackStarts()
                        : TvFirst009TextServiceOwner.multimediaTextRequested();
                instrument.runOnMainSync(() -> publishPlayback(media, before, true));
                await(() -> (audio ? TvFirst009TextServiceOwner.multimediaAudioPlaybackStarts()
                        : TvFirst009TextServiceOwner.multimediaTextRequested()) > initial, "Commentaire non restitué", 15_000);
                if (audio) audios++;
                else {
                    await(TvFirst009TextServiceOwner::multimediaTextAttached, "Fenêtre TXT non attachée", 15_000);
                    texts++;
                }
            }
            assertEquals(track.originalManifest.scenes.size(), texts);
            assertEquals(track.audio.size(), audios);
            HistoricalM5ContinuityTest.report(instrument, "SV005_HOSTED_RENDER scope=" + scope
                    + " txt=" + texts + " audio=" + audios);
        } finally {
            instrument.runOnMainSync(() -> {
                TvFirst009TextServiceOwner.requestStop(target);
                media.release();
                CloudMultimediaAdmission.useOwnedMediaSessionFixture(false);
            });
        }
    }

    /** Applique une coupure réseau Android réelle dans l'émulateur possédé. */
    private static void disconnect(androidx.test.uiautomator.UiDevice remote) throws Exception {
        remote.executeShellCommand("cmd connectivity airplane-mode enable");
        remote.executeShellCommand("svc wifi disable");
        remote.executeShellCommand("svc data disable");
        assertEquals("1", remote.executeShellCommand("settings get global airplane_mode_on").trim());
    }

    /** Rétablit les interfaces usuelles du banc avant la demande explicite de rattrapage. */
    private static void reconnect(androidx.test.uiautomator.UiDevice remote) throws Exception {
        remote.executeShellCommand("cmd connectivity airplane-mode disable");
        remote.executeShellCommand("svc wifi enable");
        remote.executeShellCommand("svc data enable");
        assertEquals("0", remote.executeShellCommand("settings get global airplane_mode_on").trim());
    }

    /** Relit après redémarrage la Track réellement acquise sans restauration de session Cloud. */
    @Test public void offlinePublicPlayback() throws Exception {
        var remote = verifyEmulator();
        assertEquals("1", remote.executeShellCommand("settings get global airplane_mode_on").trim());
        var activity = (MainActivity) instrument.startActivitySync(new Intent(target, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        var receipt = new PublicLocalAcquisition(target).read();
        assertNotNull(receipt);
        var ready = new PublicMultimediaCache(target, receipt.binding.generation).readAcquired(receipt);
        assertNotNull(ready);
        await(() -> PublicCompanionService.current() != null, "Bibliothèque locale indisponible", 20_000);
        assertFalse("Activation automatique après redémarrage", TvFirst009TextServiceOwner.controlBusy());
        long before = TrafficStats.getUidTxBytes(Process.myUid());
        assertTrue("Compteurs UID Android indisponibles", before >= 0);
        render(ready.track, ready.profile, () -> PublicCompanionService.current().resumeLocalAcquisition(), "PUBLIC_OFFLINE");
        assertEquals("Appel réseau durant le rendu public local", before, TrafficStats.getUidTxBytes(Process.myUid()));
        HistoricalM5ContinuityTest.report(instrument, "SV005_HOSTED_OFFLINE_RESTART uid_tx_delta=0");
        instrument.runOnMainSync(activity::finish);
    }

    /** Ouvre la bibliothèque à partir du lanceur Android normal. */
    private MainActivity launch() {
        return (MainActivity) instrument.startActivitySync(new Intent(Intent.ACTION_MAIN)
                .setClass(target, MainActivity.class).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    /** Attend une preuve Android sur le Looper qui gère les récepteurs. */
    private void await(BooleanSupplier predicate, String evidence, long duration) throws Exception {
        long deadline = SystemClock.elapsedRealtime() + duration;
        while (SystemClock.elapsedRealtime() < deadline) {
            AtomicBoolean complete = new AtomicBoolean();
            instrument.runOnMainSync(() -> complete.set(predicate.getAsBoolean()));
            if (complete.get()) return;
            Thread.sleep(200);
        }
        fail(evidence);
    }

    /** Livre au seul script de l'émulateur le code court que l'interface affiche. */
    private void writeCode(String kind, String code) throws Exception {
        assertTrue("Format du code d'association", code.matches("[0-9]{6}"));
        Files.write(target.getFilesDir().toPath().resolve("sv005-" + kind + "-code"),
                code.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
    }

    /** Associe la vraie installation Android via l'interface Studio authentifiée. */
    @Test public void studioAssociation() throws Exception {
        verifyEmulator();
        var activity = launch();
        try {
            instrument.runOnMainSync(() -> PublicCompanionService.resumeStudio(activity, true));
            await(() -> PublicCompanionService.studio() != null
                    && !PublicCompanionService.studio().source.busy(), "Récepteur Studio indisponible", 40_000);
            var source = PublicCompanionService.studio().source;
            instrument.runOnMainSync(() -> source.beginPairing(false));
            await(() -> source.accountStage() == TvAccountSource.AccountStage.CODE
                    || source.accountStage() == TvAccountSource.AccountStage.ASSOCIATED, "Code Studio absent", 30_000);
            String display = source.verification();
            writeCode("studio", display.substring(display.lastIndexOf("Code : ") + 7).trim());
            await(() -> source.accountStage() == TvAccountSource.AccountStage.ASSOCIATED,
                    "Association Studio non constatée", 145_000);
            assertNotNull(PublicCompanionOwner.identityState(target).read("identity"));
            HistoricalM5ContinuityTest.report(instrument, "SV005_HOSTED_STUDIO_ASSOCIATION");
        } finally {
            instrument.runOnMainSync(activity::finish);
        }
    }

    /** Émet un code Viewer grâce à la possession TV issue de la vraie association Studio. */
    @Test public void viewerCode() throws Exception {
        verifyEmulator();
        var activity = (PublicPairingActivity) instrument.startActivitySync(new Intent(target, PublicPairingActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try {
            await(() -> PublicCompanionService.current() != null
                    && PublicCompanionService.current().canAddBrowser(), "Association Viewer commune indisponible", 25_000);
            var owner = PublicCompanionService.current();
            instrument.runOnMainSync(owner::requestBrowserPairing);
            await(() -> owner.code().matches("[0-9]{6}"), "Code Viewer absent", 25_000);
            writeCode("viewer", owner.code());
        } finally {
            instrument.runOnMainSync(activity::finish);
        }
    }

    /** Compare les octets transmis par l'application associée au réveil depuis le lanceur. */
    @Test public void silentWake() throws Exception {
        var remote = verifyEmulator();
        var activity = launch();
        assertNotNull(PublicCompanionOwner.identityState(target).read("identity"));
        await(() -> PublicCompanionService.current() != null
                && !PublicCompanionService.manualStatus().equals("Lecture des envois…"), "La lecture explicite n'est pas terminée", 45_000);
        remote.pressHome();
        Thread.sleep(2000);
        long before = TrafficStats.getUidTxBytes(Process.myUid());
        assertTrue("Compteurs UID Android indisponibles", before >= 0);
        remote.executeShellCommand("input keyevent KEYCODE_SLEEP");
        Thread.sleep(2500);
        remote.executeShellCommand("input keyevent KEYCODE_WAKEUP");
        Thread.sleep(6500);
        assertEquals("Un réveil a transmis des octets SceneVibe", before, TrafficStats.getUidTxBytes(Process.myUid()));
        assertFalse(TvFirst009TextServiceOwner.controlBusy());
        HistoricalM5ContinuityTest.report(instrument, "SV005_HOSTED_ASSOCIATED_WAKE uid_tx_delta=0");
        instrument.runOnMainSync(activity::finish);
    }

    /** Sélectionne une carte reçue depuis la boîte réelle et relit le reçu lié à cette commande. */
    @Test public void authenticatedReceipt() throws Exception {
        var remote = verifyEmulator();
        String scope = InstrumentationRegistry.getArguments().getString("scope", "VIEWER");
        var expected = TvEventChannel.Scope.valueOf(scope);
        if (expected == TvEventChannel.Scope.VIEWER) disconnect(remote);
        var activity = launch();
        try {
            if (expected == TvEventChannel.Scope.VIEWER) {
                Thread.sleep(9000);
                assertNull(new PublicLocalAcquisition(target).read());
                assertFalse(TvFirst009TextServiceOwner.controlBusy());
                reconnect(remote);
            }
            long deadline = SystemClock.elapsedRealtime() + 210_000;
            PublicCompanionService.ManualOffer selected = null;
            while (selected == null && SystemClock.elapsedRealtime() < deadline) {
                instrument.runOnMainSync(() -> PublicCompanionService.openManualLibrary(activity, true));
                Thread.sleep(4500);
                selected = PublicCompanionService.manualOffers().stream().filter(offer -> offer.scope() == expected)
                        .findFirst().orElse(null);
            }
            assertNotNull("Commande hébergée non reçue pour " + scope, selected);
            assertFalse("Une Track a été activée avant sélection", TvFirst009TextServiceOwner.controlBusy());
            final var choice = selected;
            instrument.runOnMainSync(() -> PublicCompanionService.chooseManual(choice));
            if (expected == TvEventChannel.Scope.STUDIO) {
                await(() -> {
                    var receiver = PublicCompanionService.studio();
                    var ready = receiver == null ? null : receiver.prepared();
                    return ready != null && choice.id().equals(ready.binding.intention)
                            && receiver.source.studioReceiptMatches(ready.binding)
                            && !ready.track.audio.isEmpty() && !ready.track.originalManifest.scenes.isEmpty();
                }, "Reçu Studio Android authentique absent", 120_000);
                var receiver = PublicCompanionService.studio();
                var ready = receiver.prepared();
                HistoricalM5ContinuityTest.report(instrument, "SV005_HOSTED_ANDROID_RECEIPT scope=STUDIO");
                render(ready.track, ready.profile, () -> assertTrue(TvFirst009TextServiceOwner
                        .requestMultimediaStart(activity, receiver.source, ready, true)), "STUDIO");
            } else {
                await(() -> {
                    try {
                        var receipt = new PublicLocalAcquisition(target).read();
                        return receipt != null && choice.id().equals(receipt.binding.command);
                    } catch (Exception unreadable) { return false; }
                }, "Reçu public Android authentique absent", 120_000);
                var receipt = new PublicLocalAcquisition(target).read();
                var ready = new PublicMultimediaCache(target, receipt.binding.generation).readAcquired(receipt);
                assertNotNull(ready);
                assertFalse(ready.track.audio.isEmpty());
                assertTrue(ready.track.calendar.events().size() > ready.track.audio.size());
                HistoricalM5ContinuityTest.report(instrument, "SV005_HOSTED_ANDROID_RECEIPT scope=VIEWER");
                HistoricalM5ContinuityTest.report(instrument, "SV005_HOSTED_NETWORK_RECOVERY");
            }
        } finally {
            instrument.runOnMainSync(() -> {
                TvFirst009TextServiceOwner.requestStop(target);
                activity.finish();
            });
        }
    }
}
