package com.scenevibe.tvcompanionpoc;

import android.content.Context;
import com.scenevibe.tvcompanionpoc.installation.AndroidInstallationBackend;
import com.scenevibe.tvcompanionpoc.installation.InstallationStore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/**
 * Prouve la frontière reçu/cache avec le vrai codec et les préférences Android du banc.
 * Le décodeur et le magasin de secrets injectés délimitent la preuve JVM hors ligne.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=31, manifest=Config.NONE)
public final class PublicLocalAcquisitionTest {
    private final String device=UUID.randomUUID().toString(), generation=UUID.randomUUID().toString();
    private final SecretStore.InMemorySecretStore secrets=new SecretStore.InMemorySecretStore();
    private Context context;
    private Path folder;
    private Path cacheRoot;
    private byte[] packageBytes;
    private JSONObject command;
    private Map<String,byte[]> resources;
    private TvFirst008State identity;
    private PublicLocalAcquisition acquisition;
    private PublicMultimediaCache cache;
    private int downloads, receipts;
    private boolean withdrawn, lostReceipt, corruptResource, fakeReceipt;

    /** L'inspection initiale ne collecte pas un ancien ensemble sans preuve. */
    @Test public void inspectionDoesNotCollectAmbiguousLegacyCache() throws Exception {
        Path legacy = cacheRoot.resolve("set-" + UUID.randomUUID().toString().replace("-", "") + ".partial");
        Files.createDirectory(legacy);
        Path original = legacy.resolve("package.json");
        Files.write(original, packageBytes);
        assertNull(cache.read());
        assertNull(acquisition.read());
        assertArrayEquals(packageBytes, Files.readAllBytes(original));
    }

    /** Installe une seule identité synthétique et réutilise les octets audio/textes existants. */
    @Before public void setup() throws Exception {
        context=RuntimeEnvironment.getApplication();
        folder=Files.createTempDirectory("acquisition003");
        cacheRoot=folder.resolve(generation);
        packageBytes=Files.readAllBytes(Path.of("src/androidTest/assets/public001b/package.json"));
        JSONObject release=new JSONObject(TvFirst008Wire.utf8(packageBytes)).getJSONObject("identity");
        command=new JSONObject().put("profile","scenevibe.public-tv-command.v1").put("commandId",UUID.randomUUID().toString())
                .put("deviceId",device).put("generation",generation).put("trackId",release.get("trackId"))
                .put("revisionId",release.get("revisionId")).put("packageSha256",MultimediaDeliveryProfile.hash(packageBytes))
                .put("state","requested").put("text",false).put("audio",false).put("expiresAt",Instant.now().plusSeconds(60).toString());
        resources=new HashMap<>();
        for (var resource:PublicCatalogueCandidate.profile(packageBytes,binding()).resources)
            resources.put(resource.id,Files.readAllBytes(Path.of("src/androidTest/assets/realtrack001/"+resource.sha256+".mp3")));
        identity=new TvFirst008State(context.getSharedPreferences("test003-identity",0),secrets);
        identity.claimed(new JSONObject().put("profile",TvFirst008Wire.PROFILE).put("deviceId",device)
                .put("generation",generation).put("deviceToken","q".repeat(43)));
        acquisition=new PublicLocalAcquisition(secrets);
        cache=open(acquisition);
    }

    /** Recrée les objets comme au prochain démarrage en conservant la persistance. */
    private PublicMultimediaCache open(PublicLocalAcquisition local) throws Exception {
        String namespace="public001b_cache_"+generation.replace("-","");
        return new PublicMultimediaCache(cacheRoot.toFile(),new InstallationStore(new AndroidInstallationBackend(context,namespace)),
                data->3000,(f,data)->Files.write(f.toPath(),data),null,local);
    }

    /** Produit la liaison exacte de cette seule commande synthétique. */
    private PublicCatalogueCandidate.Binding binding() throws Exception {
        return new PublicCatalogueCandidate.Binding(command,device,generation,System.currentTimeMillis());
    }

    /** Confirme les seules étapes exécutées par le pipeline de téléchargement. */
    private byte[] request(String action,JSONObject body,String token) throws Exception {
        assertEquals(device,body.getString("deviceId"));
        assertEquals(generation,body.getString("generation"));
        assertEquals("q".repeat(43),token);
        if (action.equals("validate-cache")) {
            if (withdrawn) throw new IllegalArgumentException("PUBLIC_HTTP_404");
            return new JSONObject(body.toString()).put("status","VALIDATED").toString()
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        }
        if (action.equals("package")) { downloads++; return packageBytes.clone(); }
        if (action.equals("resource")) {
            downloads++;
            byte[] bytes=resources.get(body.getString("resourceId")).clone();
            if (corruptResource) bytes[0]^=1;
            return bytes;
        }
        if (action.equals("receipt")) {
            if (lostReceipt) throw new IOException("Fixture receipt not returned");
            receipts++;
            JSONObject response=new JSONObject(command.toString()).put("state",fakeReceipt?"requested":"cached");
            return response.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        }
        if (action.equals("poll") && lostReceipt) {
            JSONObject authoritative=new JSONObject(command.toString()).put("state","cached");
            return new JSONObject().put("commands",new JSONArray().put(authoritative)).toString()
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        }
        throw new AssertionError(action);
    }

    /** Utilise le vrai client public et le cache atomique sans répéter son implémentation. */
    private PublicMultimediaCache.Prepared acquire() throws Exception {
        return cache.download(new PublicCloudClient(identity,this::request),binding(),()->false,false);
    }

    /** Le compteur du vrai pipeline du cache ne passe en confirmation qu'après le reçu. */
    @Test public void countsDownloadedBytesThenVerifiesBeforeReceipt() throws Exception {
        var progress=new ManualTrackDownload005a("Épreuve publique");
        var client=new PublicCloudClient(identity,(action,body,token)->{
            var snapshot=progress.snapshot();
            if(action.equals("package"))assertEquals(ManualTrackDownload005a.Stage.PREPARING,snapshot.stage());
            if(action.equals("resource")){
                assertEquals(ManualTrackDownload005a.Stage.DOWNLOADING,snapshot.stage());
                assertTrue(snapshot.percent()>=0 && snapshot.percent()<100);
            }
            if(action.equals("receipt"))assertEquals(ManualTrackDownload005a.Stage.VERIFYING,snapshot.stage());
            return request(action,body,token);
        });
        assertNotNull(cache.download(client,binding(),()->false,false,progress));
        progress.finish(true);
        assertEquals(ManualTrackDownload005a.Stage.READY,progress.snapshot().stage());
        assertEquals(4,downloads);
        assertEquals(1,receipts);
    }

    /** Un corps tronqué ou corrompu ne devient jamais une Track prête dans l'interface. */
    @Test public void failedVerificationNeverSignalsReady() throws Exception {
        var progress=new ManualTrackDownload005a("Épreuve publique");
        corruptResource=true;
        try {
            cache.download(new PublicCloudClient(identity,this::request),binding(),()->false,false,progress);
            fail("Corruption autorisée");
        } catch(IllegalArgumentException refused) {progress.finish(false);}
        assertEquals(ManualTrackDownload005a.Stage.FAILED,progress.snapshot().stage());
        assertFalse(progress.snapshot().busy());
        assertEquals(0,receipts);
        assertNull(acquisition.read());
    }

    /** Vérifie six événements, les trois ressources et l'admission locale sans aucun port réseau. */
    @Test public void restartWithoutIdentityOrCloudKeepsTextAndAudioAfterWithdrawal() throws Exception {
        var first=acquire();
        assertEquals(4,downloads);
        assertEquals(1,receipts);
        withdrawn=true;
        identity.write("identity",null);
        var restarted=new PublicLocalAcquisition(secrets);
        var opened=open(restarted).readAcquired(restarted.read());
        assertTrue(first.binding.same(opened.binding));
        assertEquals(6,opened.track.calendar.events().size());
        assertEquals(3,opened.track.audio.size());
        for (var resource:opened.profile.resources)
            assertArrayEquals(resources.get(resource.id),Files.readAllBytes(opened.resource(resource.id).toPath()));
        var runtime=new PublicRuntimeReference(opened,null,restarted);
        AtomicInteger effects=new AtomicInteger();
        assertTrue(runtime.whileCurrent(Long.MAX_VALUE-1,effects::incrementAndGet));
        assertEquals(1,effects.get());
        assertEquals(4,downloads);
        assertEquals(1,receipts);
    }

    /** Une dépublication interdit une nouvelle copie tout en gardant la précédente. */
    @Test public void withdrawnReleaseCannotBeAcquiredAgain() throws Exception {
        var first=acquire();
        withdrawn=true;
        command.put("commandId",UUID.randomUUID().toString());
        assertThrows(IllegalArgumentException.class,this::acquire);
        assertTrue(acquisition.selected(first));
        assertEquals(4,downloads);
    }

    /** Un même média réautorisé réutilise les fichiers et reçoit un nouveau reçu légitime. */
    @Test public void explicitNewSendOfSameRevisionUsesNoMediaDownload() throws Exception {
        var first=acquire();
        command.put("commandId",UUID.randomUUID().toString());
        var next=acquire();
        assertEquals(4,downloads);
        assertEquals(2,receipts);
        assertFalse(first.binding.same(next.binding));
        assertFalse(acquisition.selected(first));
        assertTrue(acquisition.selected(next));
    }

    /** Un échec de reçu, même après commit du pointeur technique, ne remplace pas l'acquis. */
    @Test public void missingReceiptPreservesOldAcquisitionAcrossRestart() throws Exception {
        var first=acquire();
        command.put("commandId",UUID.randomUUID().toString());
        lostReceipt=true;
        assertThrows(IOException.class,this::acquire);
        var restarted=new PublicLocalAcquisition(secrets);
        var opened=open(restarted).readAcquired(restarted.read());
        assertEquals(first.directory,opened.directory);
        assertTrue(restarted.selected(opened));
        assertEquals(1,receipts);

        // L'observation authentifiée d'un état cached permet de relire le nouveau pointeur sans renvoyer le reçu.
        var restoredCache=open(restarted);
        var authoritative=new PublicCloudClient(identity,this::request).json("poll",new JSONObject())
                .getJSONArray("commands").getJSONObject(0);
        assertEquals("cached",authoritative.getString("state"));
        var recovered=new PublicCatalogueCandidate.Binding(authoritative,device,generation,System.currentTimeMillis());
        var confirmed=restoredCache.confirmInstalled(recovered,false);
        assertEquals(command.getString("commandId"),confirmed.binding.command);
        assertTrue(restarted.selected(confirmed));
        assertFalse(restarted.selected(opened));
        assertEquals(1,receipts);
    }

    /** Un fichier incomplet et une réponse de reçu incohérente ne créent aucune preuve. */
    @Test public void incompleteDownloadOrFakeReceiptCannotCreateOwnership() throws Exception {
        corruptResource=true;
        assertThrows(IllegalArgumentException.class,this::acquire);
        assertNull(acquisition.read());
        corruptResource=false;
        fakeReceipt=true;
        assertThrows(IllegalArgumentException.class,this::acquire);
        assertNull(new PublicLocalAcquisition(secrets).read());
    }

    /** Refuse octets modifiés après réception et anciens caches sans marqueur qualifié. */
    @Test public void corruptionAndPlainCacheCannotStartPlayback() throws Exception {
        var first=acquire();
        assertFalse(PublicLocalAcquisition.legacyMatches(new JSONObject().put("commandId",first.binding.command)
                .put("text",true).put("audio",true),first.binding));
        assertTrue(PublicLocalAcquisition.legacyMatches(new JSONObject().put("commandId",first.binding.command)
                .put("viewer",true).put("text",true).put("audio",true),first.binding));
        Files.write(first.directory.toPath().resolve("package.json"), "corrupt".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertThrows(IllegalArgumentException.class,()->cache.readAcquired(acquisition.read()));
    }
}
