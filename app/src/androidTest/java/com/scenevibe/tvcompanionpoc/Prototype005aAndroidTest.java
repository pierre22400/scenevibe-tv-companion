package com.scenevibe.tvcompanionpoc;

import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.TrafficStats;
import android.os.Process;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;
import java.io.File;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/**
 * Banc AVD 005-A sous une clé de test : cache réel, mise à niveau sans effacement
 * et événements locaux de veille injectés. Prime est représenté par une session
 * MEDIA appartenant au banc ; la Sony physique demeure une recette distincte.
 */
@RunWith(AndroidJUnit4.class)
public final class Prototype005aAndroidTest {
    private final Instrumentation instrument=InstrumentationRegistry.getInstrumentation();
    private final Context target=instrument.getTargetContext();

    /** Vérifie le même Keystore et les mêmes médias entre installations successives sur l'AVD. */
    @Test public void inPlaceUpgradeAndLocalChoice() throws Exception {
        UiDevice remote=HistoricalM5ContinuityTest.device(instrument);
        assertEquals("1",remote.executeShellCommand("settings get global airplane_mode_on").trim());
        int phase=Integer.parseInt(InstrumentationRegistry.getArguments().getString("phase",""));
        assertEquals(phase,target.getPackageManager().getPackageInfo(target.getPackageName(),0).getLongVersionCode());
        assertTrue(BuildConfig.PROTOTYPE_005 && BuildConfig.MANUAL_INBOX_004C);
        assertEquals(phase == 46 || phase == 48, target.getClassLoader().loadClass(target.getPackageName() + ".BuildConfig")
                .getField("STABILIZATION_005A").getBoolean(null));
        var state=PublicCompanionOwner.identityState(target);
        var acquisition=new PublicLocalAcquisition(target);
        var proof=target.getSharedPreferences("sv005a-upgrade-test",0);
        boolean seed="true".equals(InstrumentationRegistry.getArguments().getString("seed"));
        if(phase==44 || seed) {
            PublicNativeFixture fixture=new PublicNativeFixture("prototype005a-upgrade-fixture");
            try {
                state.claimed(new JSONObject().put("profile",TvFirst008Wire.PROFILE).put("deviceId",fixture.device)
                        .put("generation",fixture.generation).put("deviceToken",fixture.token)
                        .put("consentExpiresAt",fixture.grantExpires));
                fixture.claimed=true;
                fixture.select();
                var binding=new PublicCatalogueCandidate.Binding(fixture.command,fixture.device,fixture.generation,System.currentTimeMillis());
                var ready=new PublicMultimediaCache(target,fixture.generation,acquisition)
                        .download(new PublicCloudClient(state,fixture),binding,()->false);
                assertNotNull(ready);
                assertEquals(1,fixture.cacheReceipts);
                assertTrue(proof.edit().putString("generation",fixture.generation).putString("digest",binding.digest)
                        .putString("command",binding.command).commit());
            } finally {fixture.close(false);}
        } else {
            var receipt=acquisition.read();
            assertNotNull(receipt);
            assertEquals(proof.getString("generation",""),state.read("identity").getString("generation"));
            assertEquals(proof.getString("generation",""),receipt.binding.generation);
            assertEquals(proof.getString("digest",""),receipt.binding.digest);
            assertEquals(proof.getString("command",""),receipt.binding.command);
            var ready=new PublicMultimediaCache(target,receipt.binding.generation).readAcquired(receipt);
            assertNotNull(ready);
            assertEquals(6,ready.track.calendar.events().size());
            assertEquals(3,ready.track.audio.size());
            if(phase==46) exerciseLocalChoice(remote,ready);
        }
        HistoricalM5ContinuityTest.report(instrument,"SV005A_UPGRADE_PASS "+phase);
    }

    /** Exerce deux vrais démarrages du moteur, séparés par un événement de veille déterministe. */
    private void exerciseLocalChoice(UiDevice remote,PublicMultimediaCache.Prepared ready) throws Exception {
        var activity=(MainActivity)instrument.startActivitySync(new Intent(target,MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));
        MediaSession[] media={null};
        long tx=TrafficStats.getUidTxBytes(Process.myUid());
        assertTrue("Compteur UID indisponible",tx>=0);
        try {
            await(()->PublicCompanionService.library().stream().anyMatch(entry->ready.binding.command.equals(entry.command)));
            assertFalse(TvFirst009TextServiceOwner.controlBusy());
            instrument.runOnMainSync(()->{
                CloudMultimediaAdmission.useOwnedMediaSessionFixture(true);
                media[0]=player();
                PublicCompanionService.chooseAcquired(activity,ready.binding.command);
            });
            await(()->TvFirst009TextServiceOwner.multimediaActive() && TvFirst009TextServiceOwner.status().positionMs==0);
            instrument.runOnMainSync(()->{
                TvFirst009TextServiceOwner.manualPowerChanged(true);
                media[0].release();
            });
            await(()->!TvFirst009TextServiceOwner.controlBusy());
            SystemClock.sleep(900);
            instrument.runOnMainSync(()->{
                TvFirst009TextServiceOwner.manualPowerChanged(false);
                media[0]=player();
            });
            SystemClock.sleep(600);
            assertFalse("La veille n'autorise aucun nouveau démarrage",TvFirst009TextServiceOwner.controlBusy());
            assertEquals(tx,TrafficStats.getUidTxBytes(Process.myUid()));
            instrument.runOnMainSync(()->PublicCompanionService.chooseAcquired(activity,ready.binding.command));
            await(()->TvFirst009TextServiceOwner.multimediaActive() && TvFirst009TextServiceOwner.status().positionMs==0);
            instrument.runOnMainSync(()->TvFirst009TextServiceOwner.requestStop(activity));
            await(()->!TvFirst009TextServiceOwner.controlBusy() && !TvFirst009TextServiceOwner.manualDeactivatedTitle().isEmpty());
            assertEquals(tx,TrafficStats.getUidTxBytes(Process.myUid()));
            HistoricalM5ContinuityTest.report(instrument,"SV005A_RESELECT_PASS fixture=owned nativeService=true uidTxDelta=0");

            instrument.runOnMainSync(()->{
                var library=activity.findViewById(android.R.id.content).findViewWithTag("nav-TRACKS");
                assertNotNull("Navigation Bibliothèque absente",library);
                library.performClick();
                var progress=ManualTrackDownload005a.begin("Exemple de Track de qualification");
                assertNotNull(progress);
                progress.downloading();
                progress.received(8192);
            });
            SystemClock.sleep(1500);
            assertTrue(remote.takeScreenshot(new File(target.getFilesDir(),"sv005a-android-fixture.png")));
        } finally {
            instrument.runOnMainSync(()->{
                TvFirst009TextServiceOwner.requestStop(activity);
                if(media[0]!=null)media[0].release();
                CloudMultimediaAdmission.useOwnedMediaSessionFixture(false);
                TvFirst009TextServiceOwner.manualPowerChanged(false);
                activity.finish();
            });
        }
    }

    /** Crée un nouveau jeton d'une application de test sans piloter Prime Video. */
    private MediaSession player() {
        MediaSession media=new MediaSession(target,"SceneVibe banc 005-A");
        media.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_MEDIA_ID,"amzn1.dv.gti.baecadcc-c3ef-42a3-bce0-c241adaa992e")
                .putString(MediaMetadata.METADATA_KEY_TITLE,"Columbo — Eaux troubles")
                .putLong(MediaMetadata.METADATA_KEY_DURATION,5884768L).build());
        media.setPlaybackState(new PlaybackState.Builder()
                .setState(PlaybackState.STATE_PAUSED,0,0f,SystemClock.elapsedRealtime()).build());
        media.setActive(true);
        return media;
    }

    /** Attend un état du Looper propriétaire avec une borne de durée native. */
    private void await(BooleanSupplier condition) throws Exception {
        long deadline=SystemClock.elapsedRealtime()+15_000;
        AtomicBoolean met=new AtomicBoolean();
        while(SystemClock.elapsedRealtime()<deadline){
            instrument.runOnMainSync(()->met.set(condition.getAsBoolean()));
            if(met.get())return;
            Thread.sleep(100);
        }
        fail("État natif indisponible : "+TvFirst009TextServiceOwner.status().code);
    }
}
