package com.scenevibe.tvcompanionpoc;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/**
 * Qualifie sur Android TV de recette le téléchargement synthétique, les octets
 * MP3 natifs, la rellecture hors ligne et le vrai overlay du SceneRenderer.
 * L'horloge du film et les autorisations MEDIA ne sont pas simulées en production.
 */
@RunWith(AndroidJUnit4.class)
public final class SubtitleStyleAndroidTest {
    /** Installe, restaure depuis le disque sans transport puis affiche trois interventions. */
    @Test public void installsAndDrawsTheLocalTrack() throws Exception {
        var instrument=InstrumentationRegistry.getInstrumentation();
        var fixture=new PublicNativeFixture();
        try {
            fixture.profile=SubtitleQualificationFixture.build(fixture.profile,true);
            fixture.state.claimed(new JSONObject().put("profile",TvFirst008Wire.PROFILE).put("deviceId",fixture.device)
                    .put("generation",fixture.generation).put("deviceToken",fixture.token)
                    .put("consentExpiresAt",fixture.grantExpires));
            fixture.claimed=true;
            fixture.select();
            var binding=new PublicCatalogueCandidate.Binding(fixture.command,fixture.device,fixture.generation,System.currentTimeMillis());
            var client=new PublicCloudClient(fixture.state,fixture);
            var acquisition=new PublicLocalAcquisition(fixture.target);
            assertNotNull(new PublicMultimediaCache(fixture.target,fixture.generation,acquisition)
                    .download(client,binding,()->false));
            assertEquals(1,fixture.audioRequests);
            assertEquals(1,fixture.cacheReceipts);
            fixture.revoked=true;
            var restored=fixture.cache().readAcquired(acquisition.read());
            assertNotNull(restored);
            assertEquals(7,restored.track.calendar.events().size());
            assertEquals(1,restored.track.audio.size());
            assertTrue(restored.resource(restored.profile.resources.get(0).id).isFile());
            var scenes=restored.track.originalManifest.scenes;
            Context context=instrument.getTargetContext();
            SceneRenderer[] renderer={null};
            try {
                instrument.runOnMainSync(()->{
                    renderer[0]=new SceneRenderer(context,asset->null,()->fail("Overlay permission"));
                    renderer[0].render(scenes.get(0));
                });
                instrument.waitForIdleSync();
                instrument.runOnMainSync(()->{
                    SceneRenderer active=renderer[0];
                    assertTrue(active.isWindowAttached());
                    var baseline=frame(active);
                    active.render(scenes.get(1));
                    var moved=frame(active);
                    assertTrue(moved.leftMargin<baseline.leftMargin);
                    assertTrue(moved.topMargin<baseline.topMargin);
                    assertTrue(view(active).getTypeface().isItalic() || view(active).getPaint().getTextSkewX()<0);
                    assertEquals(Color.parseColor("#112233"),view(active).getCurrentTextColor());
                    active.render(scenes.get(2));
                    assertEquals(baseline.leftMargin,frame(active).leftMargin);
                    assertFalse(view(active).getTypeface().isItalic());
                    active.render(scenes.get(3));
                    assertEquals(Color.TRANSPARENT,((GradientDrawable)view(active).getBackground()).getColor().getDefaultColor());
                    active.render(scenes.get(4));
                    var edge=frame(active);
                    var metrics=context.getResources().getDisplayMetrics();
                    assertTrue(edge.leftMargin>=0 && edge.leftMargin+edge.width<=metrics.widthPixels);
                    assertTrue(edge.topMargin>=0 && edge.topMargin+edge.height<=metrics.heightPixels);
                });
            } finally {
                if(renderer[0]!=null)instrument.runOnMainSync(renderer[0]::dismissNow);
            }
            assertEquals(1,fixture.audioRequests);
            assertEquals(1,fixture.cacheReceipts);
        } finally {
            fixture.close(true);
        }
    }

    /** Observe le vrai TextView attaché sans exposer de port de test dans la production. */
    private static TextView view(SceneRenderer renderer) {
        try {
            var root=SceneRenderer.class.getDeclaredField("root");
            root.setAccessible(true);
            return (TextView)((FrameLayout)root.get(renderer)).getChildAt(0);
        } catch(ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** Lit les coordonnées finales calculées par WindowManager. */
    private static FrameLayout.LayoutParams frame(SceneRenderer renderer) {
        return (FrameLayout.LayoutParams)view(renderer).getLayoutParams();
    }
}
