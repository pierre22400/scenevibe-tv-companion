package com.scenevibe.tvcompanionpoc;

import android.content.Context;
import com.scenevibe.tvcompanionpoc.installation.AndroidInstallationBackend;
import com.scenevibe.tvcompanionpoc.installation.InstallationStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/**
 * Reopens the unchanged v42 disk codec under v43 without network or Sony access.
 * Disk integrity, command validity and account presentation remain separate facts.
 * The audio duration seam is synthetic; these cases are not a MediaCodec proof.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=31, manifest=Config.NONE)
public final class Resource001dCacheMigrationTest {
    /** Writes the historical codec through its unchanged production commit, then recreates its backend. */
    @Test public void unchangedV42CodecReopensUnderV43WithoutLosingPointerOrAudio() throws Exception {
        verifyReopen(Instant.now().plusSeconds(900).toString(), false);
    }

    /** An expired command leaves verifiable files but cannot authorize a new installation. */
    @Test public void expiredCommandDoesNotMeanTheDiskFormatWasLost() throws Exception {
        verifyReopen("2001-01-01T00:00:00Z", true);
    }

    /** Distinguishes absent legacy endpoints, expired private grants and server unavailability. */
    @Test public void genericAccountMessagesDoNotProveLossOfTheIndependentPublicCache() throws Exception {
        Context context=RuntimeEnvironment.getApplication();
        TvFirst008State state=new TvFirst008State(context.getSharedPreferences("migration001d-identity",0),
                new SecretStore.InMemorySecretStore());
        JSONObject identity=new JSONObject().put("deviceId",UUID.randomUUID().toString())
                .put("generation",UUID.randomUUID().toString());
        state.write("identity",identity);
        TvFirst008Source source=new TvFirst008Source(context,state,(method,path,token,body)->{
            throw new AssertionError("No network belongs to presentation qualification");
        },"https://qualification.invalid",Executors.newSingleThreadExecutor());
        var failure=TvFirst008Source.class.getDeclaredMethod("failure",Exception.class);
        failure.setAccessible(true);
        try {
            for(int status:new int[]{404,422,401,403,503}) {
                failure.invoke(source,new TvFirst008Http.Failure(status));
                String message=source.accountMessage();
                if(status==404 || status==422)assertTrue(message.contains("format accepté"));
                else if(status==401 || status==403)assertTrue(message.contains("consentement indisponible"));
                else assertTrue(message.contains("Service indisponible"));
                assertEquals(identity.toString(),state.read("identity").toString());
            }
        } finally {source.close();}
    }

    /** Compares actual package/MP3 bytes and preferences across two cache-owner instances. */
    private void verifyReopen(String expires,boolean expired) throws Exception {
        Context context=RuntimeEnvironment.getApplication();
        Path directory=Files.createTempDirectory("scenevibe-migration001d-");
        String namespace="public001b_cache_"+UUID.randomUUID().toString().replace("-", "");
        byte[] bytes=Files.readAllBytes(Path.of("src/androidTest/assets/public001b/package.json"));
        JSONObject id=new JSONObject(TvFirst008Wire.utf8(bytes)).getJSONObject("identity");
        String device=UUID.randomUUID().toString(),generation=UUID.randomUUID().toString();
        JSONObject command=new JSONObject().put("profile","scenevibe.public-tv-command.v1")
                .put("commandId",UUID.randomUUID().toString()).put("deviceId",device).put("generation",generation)
                .put("trackId",id.get("trackId")).put("revisionId",id.get("revisionId"))
                .put("packageSha256",MultimediaDeliveryProfile.hash(bytes)).put("state","armed")
                .put("text",true).put("audio",true).put("expiresAt",expires);
        var binding=new PublicCatalogueCandidate.Binding(command,device,generation,0);
        var profile=PublicCatalogueCandidate.profile(bytes,binding);
        Map<String,byte[]> audio=new HashMap<>();
        for(var resource:profile.resources)audio.put(resource.sha256,Files.readAllBytes(
                Path.of("src/androidTest/assets/realtrack001/"+resource.sha256+".mp3")));
        var track=profile.prepare(audio, data->3000);
        var store=new InstallationStore(new AndroidInstallationBackend(context,namespace));
        var writer=new PublicMultimediaCache(directory.toFile(),store,data->3000);
        var install=PublicMultimediaCache.class.getDeclaredMethod("install",PublicCatalogueCandidate.Binding.class,
                byte[].class,StudioMultimediaPackage.class);
        install.setAccessible(true);install.invoke(writer,binding,bytes,track);
        Map<String,?> before=new HashMap<>(context.getSharedPreferences(namespace,0).getAll());
        var reopened=new PublicMultimediaCache(directory.toFile(),
                new InstallationStore(new AndroidInstallationBackend(context,namespace)),data->3000).read();
        assertNotNull(reopened);assertTrue(binding.same(reopened.binding));
        assertEquals("scenevibe.public-multimedia-cache.v1",PublicMultimediaCache.CODEC);
        assertEquals(3,reopened.track.audio.size());
        for(var resource:profile.resources)assertArrayEquals(audio.get(resource.sha256),
                Files.readAllBytes(reopened.resource(resource.id).toPath()));
        assertEquals(before,context.getSharedPreferences(namespace,0).getAll());
        assertEquals(0,store.read().acknowledgedRevision());
        if(expired)assertThrows(IllegalArgumentException.class,()->new PublicCatalogueCandidate.Binding(
                command,device,generation,System.currentTimeMillis()));
    }
}
