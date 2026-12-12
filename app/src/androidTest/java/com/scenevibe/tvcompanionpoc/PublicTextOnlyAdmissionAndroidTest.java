package com.scenevibe.tvcompanionpoc;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/**
 * Bout en bout du clic Bibliothèque à la vraie fenêtre Android TV. Seuls le
 * serveur de test et la session d'un lecteur maîtrisé sont synthétiques.
 * Les deux calendriers imitent des publications publiques sans AUDIO à départ
 * zéro et fenêtres consécutives, sans incorporer leurs textes éditoriaux.
 */
@RunWith(AndroidJUnit4.class)
public final class PublicTextOnlyAdmissionAndroidTest {
    private final Instrumentation instrument=InstrumentationRegistry.getInstrumentation();
    private final Context target=instrument.getTargetContext();

    /** Trois interventions personnalisées téléchargées depuis un envoi public. */
    @Test public void showsThreeConsecutiveStyledCues() throws Exception {exercise(3,10_000L);}

    /** Deux interventions personnalisées, même contrat sans aucune dépendance au Space. */
    @Test public void showsTwoConsecutiveStyledCues() throws Exception {exercise(2,30_000L);}

    /** Une seule fenêtre TEXT d’une heure, depuis le paquet téléchargé jusqu’au renderer. */
    @Test public void showsOneHourTextAndExpiresAtExactMediaEnd() throws Exception {exercise(1,3_600_000L);}

    /** Vérifie le transfert réel, le reçu, l'ouverture de service puis la reprise locale sans réseau. */
    private void exercise(int count,long duration) throws Exception {
        assertTrue(BuildConfig.DEBUG && BuildConfig.PUBLIC_ADMISSION_NATIVE_FIXTURE && BuildConfig.STABILIZATION_005A);
        UiDevice remote=UiDevice.getInstance(instrument);
        assertEquals("1",remote.executeShellCommand("getprop ro.kernel.qemu").trim());
        assertEquals("1",remote.executeShellCommand("settings get global airplane_mode_on").trim());
        PublicNativeFixture fixture=new PublicNativeFixture();
        Activity activity=null;
        try {
            fixture.profile=SubtitleQualificationFixture.publicConsecutiveText(fixture.profile,count,duration);
            fixture.state.claimed(new JSONObject().put("profile",TvFirst008Wire.PROFILE).put("deviceId",fixture.device)
                    .put("generation",fixture.generation).put("deviceToken",fixture.token)
                    .put("consentExpiresAt",fixture.grantExpires));
            fixture.claimed=true;
            fixture.select();
            String command=fixture.command.getString("commandId");
            String title="Recette sans AUDIO "+count;
            JSONObject offers=new JSONObject().put("items",new JSONArray().put(new JSONObject()
                    .put("command",new JSONObject(fixture.command.toString())).put("title",title)));
            instrument.runOnMainSync(()->{
                PublicCompanionService.useOwnedFixture(fixture.owner());
                CloudMultimediaAdmission.useOwnedMediaSessionFixture(true);
            });
            activity=instrument.startActivitySync(new Intent(target,MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            Activity screen=activity;
            instrument.runOnMainSync(()->{
                assertTrue(screen.findViewById(android.R.id.content).findViewWithTag("nav-TRACKS").performClick());
                PublicCompanionService.openManualLibrary(screen,false);
            });
            await(()->PublicCompanionService.current()==fixture.owner() && NotificationAccess.isGranted(target),"Service bibliothèque et accès MEDIA indisponibles");
            assertTrue(android.provider.Settings.canDrawOverlays(target));
            instrument.runOnMainSync(()->PublicCompanionService.offerOwnedManualInboxFixture(offers));
            assertFalse(TvFirst009TextServiceOwner.controlBusy());
            assertEquals(0,fixture.totalRequests);
            report(count,"1_OFFER_VISIBLE_NO_AUTO_ACTIVATION");
            click(screen,"Télécharger · "+title);
            await(()->PublicCompanionService.library().stream().anyMatch(x->command.equals(x.command)
                    && x.state==PublicLibraryEntry.State.VERIFIED),"Reçu de cache absent");
            assertEquals(1,fixture.selectionRequests);
            assertEquals(1,fixture.packageRequests);
            assertTrue(fixture.validationRequests>=1);
            assertEquals(1,fixture.cacheReceipts);
            assertEquals(0,fixture.audioRequests);
            var acquisition=new PublicLocalAcquisition(target);
            var receipt=acquisition.read();
            assertNotNull(receipt);
            assertEquals(command,receipt.binding.command);
            var ready=new PublicMultimediaCache(target,fixture.generation,acquisition).readAcquired(receipt);
            assertNotNull(ready);
            assertEquals(count,ready.track.calendar.events().size());
            assertEquals(count,ready.track.originalManifest.scenes.size());
            assertTrue(ready.track.calendar.events().stream().allMatch(event->event.durationMs()==duration));
            assertTrue(ready.track.originalManifest.scenes.stream().allMatch(s->s.elements.get(0).subtitle!=null));
            assertTrue(ready.track.audio.isEmpty());
            assertTrue(ready.profile.resources.isEmpty());
            report(count,"2_VERIFIED_AND_RECEIPT audioRequests=0");
            await(()->command.equals(TvFirst009TextServiceOwner.publicCommand())
                    && TvFirst009TextServiceOwner.multimediaActive(),"Pas d’admission publique ou de service Android");
            assertFalse(TvFirst009TextServiceOwner.multimediaTextAttached());
            report(count,"3_PUBLIC_OVERLAY_SERVICE_WAITING_MEDIA");
            playToExpiry(count,duration,"4");
            instrument.runOnMainSync(()->TvFirst009TextServiceOwner.requestStop(screen));
            await(()->!TvFirst009TextServiceOwner.controlBusy(),"L’arrêt explicite n’a pas libéré la session");
            int calls=fixture.totalRequests;
            fixture.revoked=true;
            click(screen,"Jouer · ");
            await(()->command.equals(TvFirst009TextServiceOwner.publicCommand())
                    && TvFirst009TextServiceOwner.multimediaActive(),"Le clic sur la copie locale n’a pas admis la Track");
            report(count,"5_LOCAL_SERVICE_WAITING_MEDIA");
            playToExpiry(count,duration,"6");
            assertEquals(calls,fixture.totalRequests);
            assertEquals(1,fixture.cacheReceipts);
            report(count,"7_OFFLINE_REPLAY_COMPLETE cloudDelta=0 audioPreparations=0 audioStarts=0");
        } finally {
            Activity screen=activity;
            instrument.runOnMainSync(()->{
                TvFirst009TextServiceOwner.requestStop(target);
                target.stopService(new Intent(target,PublicCompanionService.class));
                PublicCompanionService.useOwnedFixture(null);
                CloudMultimediaAdmission.useOwnedMediaSessionFixture(false);
                if(screen!=null)screen.finish();
            });
            instrument.waitForIdleSync();
            fixture.close(true);
        }
    }

    /** Observe une vraie MediaSession Android, le calendrier, le renderer et le détachement avant tout arrêt. */
    private void playToExpiry(int count,long duration,String phase) throws Exception {
        MediaSession[] media={null};
        long end=count*duration;
        boolean longWindow=duration==3_600_000L;
        instrument.runOnMainSync(()->{
            MediaSession session=new MediaSession(target,"Banc local TEXT only");
            media[0]=session;
            session.setMetadata(new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_MEDIA_ID,"amzn1.dv.gti.baecadcc-c3ef-42a3-bce0-c241adaa992e")
                    .putLong(MediaMetadata.METADATA_KEY_DURATION,longWindow?5_884_768L:120_000L).build());
            playback(session,false);
            session.setActive(true);
        });
        try {
            await(()->TvFirst009TextServiceOwner.status().positionMs==0,"Pas d’horloge de session Android au départ");
            assertEquals(0,TvFirst009TextServiceOwner.multimediaTextRequested());
            report(count,phase+"_MEDIA_COMPATIBLE_AT_ZERO");
            instrument.runOnMainSync(()->playback(media[0],true));
            for(int index=1;index<=count;index++){
                int expected=index;
                await(()->TvFirst009TextServiceOwner.multimediaTextRequested()==expected
                        && TvFirst009TextServiceOwner.multimediaTextAttached(),"Fenêtre TEXT native non attachée au repère "+index);
                assertTrue(TvFirst009TextServiceOwner.multimediaAvailability().contains("Restitution en cours"));
                report(count,phase+"_SCENE_RENDERER_WINDOW_ATTACHED ordinal="+index);
            }
            if(longWindow){
                // Conserve la fenêtre en cours et accélère seulement l'horloge de la MediaSession synthétique.
                instrument.runOnMainSync(()->media[0].setPlaybackState(new PlaybackState.Builder()
                        .setState(PlaybackState.STATE_PLAYING,end-4_000L,1f,SystemClock.elapsedRealtime()).build()));
                await(()->TvFirst009TextServiceOwner.status().positionMs>=end-4_000L
                        && TvFirst009TextServiceOwner.status().positionMs<end
                        && TvFirst009TextServiceOwner.multimediaTextAttached(),"Fenêtre TEXT disparue avant la fin d’une heure");
                report(count,phase+"_LONG_WINDOW_PRESENT_NEAR_END");
            }
            await(()->!TvFirst009TextServiceOwner.multimediaTextAttached() && TvFirst009TextServiceOwner.status().positionMs>=end,
                    "La dernière fenêtre subsiste après l’échéance MEDIA");
            assertTrue(TvFirst009TextServiceOwner.multimediaActive());
            long observed=TvFirst009TextServiceOwner.status().positionMs;
            assertTrue("Retrait tardif "+observed,observed<end+3500L);
            assertEquals(0,TvFirst009TextServiceOwner.multimediaAudioPreparations());
            assertEquals(0,TvFirst009TextServiceOwner.multimediaAudioPlaybackStarts());
            assertEquals("IDLE",TvFirst009TextServiceOwner.multimediaAudioState());
            assertFalse(TvFirst009TextServiceOwner.multimediaAvailability().contains("Restitution en cours"));
            report(count,phase+"_WINDOW_EXPIRED endMs="+end+" observedMs="+observed);
        } finally {instrument.runOnMainSync(()->media[0].release());}
    }

    /** Joue le média muet du banc à 3× pour garder les durées MEDIA d'origine sans rallonger la CI. */
    private static void playback(MediaSession session,boolean playing){
        session.setPlaybackState(new PlaybackState.Builder().setState(playing?PlaybackState.STATE_PLAYING:PlaybackState.STATE_PAUSED,
                0L,playing?3f:0f,SystemClock.elapsedRealtime()).build());
    }

    /** Active réellement le bouton natif de la Bibliothèque, sans accès direct au moteur. */
    private void click(Activity screen,String prefix) throws Exception {
        View root=screen.findViewById(android.R.id.content);
        await(()->button(root,prefix)!=null,"Le bouton natif n’est pas affiché : "+prefix);
        instrument.runOnMainSync(()->assertTrue(button(root,prefix).performClick()));
    }

    /** Retourne la première commande visible de la surface existante. */
    private static Button button(View view,String prefix){
        if(view instanceof Button button && view.isShown() && button.getText().toString().startsWith(prefix))return button;
        if(view instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){
            Button result=button(group.getChildAt(i),prefix);if(result!=null)return result;
        }
        return null;
    }

    /** Attend une preuve mesurée sur le Looper, sans jamais écrire un signal de réussite fictif. */
    private void await(BooleanSupplier predicate,String failure) throws Exception {
        long deadline=SystemClock.elapsedRealtime()+18_000L;
        AtomicBoolean met=new AtomicBoolean();
        do {
            instrument.runOnMainSync(()->met.set(predicate.getAsBoolean()));
            if(met.get())return;
            Thread.sleep(60L);
        }while(SystemClock.elapsedRealtime()<deadline);
        fail(failure+" · "+TvFirst009TextServiceOwner.status().code+" · "+PublicCompanionService.manualStatus());
    }

    /** Exporte des jalons sans texte éditorial, identifiant ni donnée d'association. */
    private void report(int count,String state){
        HistoricalM5ContinuityTest.report(instrument,"SV51 cues="+count+" phase="+state);
    }
}
