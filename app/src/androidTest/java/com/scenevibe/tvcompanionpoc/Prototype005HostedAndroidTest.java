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
        verifyEmulator();
        var activity = launch();
        try {
            String scope = InstrumentationRegistry.getArguments().getString("scope", "VIEWER");
            var expected = TvEventChannel.Scope.valueOf(scope);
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
            }
            HistoricalM5ContinuityTest.report(instrument, "SV005_HOSTED_ANDROID_RECEIPT scope=" + scope);
        } finally {
            instrument.runOnMainSync(() -> {
                TvFirst009TextServiceOwner.requestStop(target);
                activity.finish();
            });
        }
    }
}
