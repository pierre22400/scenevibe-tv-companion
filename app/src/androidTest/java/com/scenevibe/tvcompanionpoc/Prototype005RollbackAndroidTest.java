package com.scenevibe.tvcompanionpoc;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

/** Vérifie la conservation des deux générations locales entre trois installations en place sur un AVD. */
@RunWith(AndroidJUnit4.class)
public final class Prototype005RollbackAndroidTest {
    private final android.app.Instrumentation instrument = InstrumentationRegistry.getInstrumentation();
    private final android.content.Context context = instrument.getTargetContext();

    /** Prépare la génération passée en argument à travers le vrai pipeline Android de vérification média. */
    private PublicMultimediaCache.Prepared acquire(PublicNativeFixture fixture, TvFirst008State state,
                                                    PublicLocalAcquisition acquisition) throws Exception {
        fixture.select();
        var binding = new PublicCatalogueCandidate.Binding(fixture.command, fixture.device, fixture.generation,
                System.currentTimeMillis());
        var cache = new PublicMultimediaCache(context, fixture.generation, acquisition);
        var prepared = cache.download(new PublicCloudClient(state, fixture), binding, () -> false);
        assertNotNull(prepared);
        assertEquals(6, prepared.track.calendar.events().size());
        assertEquals(3, prepared.track.audio.size());
        assertEquals(1, fixture.cacheReceipts);
        return prepared;
    }

    /** Le seul changement de binaire doit restaurer le pointeur v43 et garder les données du pilote. */
    @Test public void retainsBothTracksAcrossTheStandardUpdates() throws Exception {
        var device = HistoricalM5ContinuityTest.device(instrument);
        assertEquals("1", device.executeShellCommand("settings get global airplane_mode_on").trim());
        String phase = InstrumentationRegistry.getArguments().getString("phase", "");
        int version = Integer.parseInt(phase);
        assertEquals(version, context.getPackageManager().getPackageInfo(context.getPackageName(), 0).getLongVersionCode());
        var proof = context.getSharedPreferences("prototype005-rollback-test",0);
        var publicDomain = new MultimediaCacheDomain(context,true);
        if (version == 43) {
            var fixture = new PublicNativeFixture("public001b_identity");
            try {
                fixture.pair();
                var ready = acquire(fixture, fixture.state, null);
                assertEquals(fixture.generation, publicDomain.current());
                assertTrue(proof.edit().putString("legacy",fixture.generation).putString("legacyDigest",ready.binding.digest).commit());
            } finally { fixture.close(false); }
        } else if (version == 44) {
            assertFalse(new MultimediaCacheDomain(context, false, null, true).hasCurrent());
            assertNull(new com.scenevibe.tvcompanionpoc.installation.AndroidInstallationBackend(context,
                    "multimedia005_cache_00000000000000000000000000000000").get("runtime"));
            String legacy = proof.getString("legacy", "");
            assertEquals(legacy, publicDomain.current());
            assertEquals(proof.getString("legacyDigest",""), new PublicMultimediaCache(context,legacy).read().binding.digest);
            var fixture = new PublicNativeFixture("prototype005-rollback-pilot-fixture");
            try {
                TvFirst008State state = PublicCompanionOwner.identityState(context);
                state.claimed(new JSONObject().put("profile",TvFirst008Wire.PROFILE).put("deviceId",fixture.device)
                        .put("generation",fixture.generation).put("deviceToken",fixture.token)
                        .put("consentExpiresAt",fixture.grantExpires));
                // Le transport de test reconnaît le grant que Studio aurait déjà approuvé.
                fixture.claimed = true;
                var acquisition = new PublicLocalAcquisition(context);
                var ready=acquire(fixture,state,acquisition);
                assertEquals(fixture.generation, publicDomain.current());
                assertEquals(fixture.generation, acquisition.read().binding.generation);
                assertTrue(proof.edit().putString("pilot",fixture.generation).putString("pilotDigest",ready.binding.digest).commit());
            } finally { fixture.close(false); }
        } else {
            assertEquals(45, version);
            String legacy = proof.getString("legacy", "");
            assertEquals(legacy, publicDomain.current());
            var legacyTrack = new PublicMultimediaCache(context,legacy).read();
            assertNotNull(legacyTrack);
            assertEquals(proof.getString("legacyDigest",""), legacyTrack.binding.digest);
            assertNotNull(context.getSharedPreferences("public001b_identity",0).getString("identity",null));
            var receipt = new PublicLocalAcquisition(context).read();
            assertEquals(proof.getString("pilot",""),receipt.binding.generation);
            var pilotTrack = new PublicMultimediaCache(context,receipt.binding.generation).readAcquired(receipt);
            assertNotNull(pilotTrack);
            assertEquals(proof.getString("pilotDigest",""),pilotTrack.binding.digest);
            assertEquals(3,legacyTrack.track.audio.size());
            assertEquals(3,pilotTrack.track.audio.size());
        }
        HistoricalM5ContinuityTest.report(instrument,"SV005_ROLLBACK_LOCAL_PASS " + version);
    }
}
