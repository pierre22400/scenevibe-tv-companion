package com.scenevibe.tvcompanionpoc;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.uiautomator.UiDevice;
import com.scenevibe.tvcompanionpoc.installation.AndroidInstallationBackend;
import com.scenevibe.tvcompanionpoc.installation.InstallationStore;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.util.Map;
import java.util.Base64;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

/**
 * Cache public et privé sur Android TV jetable. Les profils et MediaCodec
 * restent réels. Les pannes sont injectées à l'écriture et au pointeur durable.
 */
@RunWith(AndroidJUnit4.class)
public final class MultimediaCacheLifecycleAndroidTest {
    /** Accumule plusieurs commandes, conserve un MP3 épinglé et récupère après une panne. */
    @Test public void publicReplacementsAndDiskFailure() throws Exception {
        requireEmulator();
        PublicNativeFixture fixture=new PublicNativeFixture();
        try {
            fixture.pair();
            File root=new File(fixture.target.getFilesDir(),"public001b/"+fixture.generation);
            AndroidInstallationBackend backend=new AndroidInstallationBackend(fixture.target,
                    "public001b_cache_"+fixture.generation.replace("-",""));
            Fault fault=new Fault(backend,root);
            PublicMultimediaCache cache=new PublicMultimediaCache(root,new InstallationStore(fault),
                    new AndroidStudioAudioInspector(fixture.target),fault::write);
            PublicCloudClient client=new PublicCloudClient(fixture.state,fixture);
            ManualNativeFixture privateFixture=new ManualNativeFixture();
            try {
                MultimediaPrivateCache.Prepared privateBefore=privateFixture.download();
                long privateBytes=bytes(privateFixture.root);
                PublicMultimediaCache.Prepared first=nextPublic(fixture,cache,client);
                String resource=first.profile.resources.get(0).id;
                File pinned=first.resource(resource);
                long firstBytes=bytes(root);
                try(MultimediaCacheDirectories.Lease lease=first.pin()) {

                    for(int i=1;i<10;i++){
                        changeTrack(fixture,i);
                        PublicMultimediaCache.Prepared latest=nextPublic(fixture,cache,client);
                        assertEquals(fixture.publicIdentity.getString("trackId"),latest.binding.track);
                        assertEquals(2,sets(root));
                    }
                    assertTrue(bytes(root)>firstBytes);
                    assertEquals(privateBytes,bytes(privateFixture.root));
                    assertTrue(privateBefore.binding.same(privateFixture.reopen().read().binding));
                    assertEquals(2,sets(root));
                    assertEquals(first.profile.resources.get(0).sha256,MultimediaDeliveryProfile.hash(Files.readAllBytes(pinned.toPath())));
                }
                awaitRemoved(pinned);
                long lastBytes=bytes(root);
                assertTrue(lastBytes>firstBytes && lastBytes<2*firstBytes);
                PublicMultimediaCache.Prepared retained=cache.read();
                assertEquals(1,sets(root));
                assertEquals(0,stages(root));
                android.util.Log.i("SceneVibeCacheQ2","public tracks=10 residual=1 firstBytes="+firstBytes+" finalBytes="+lastBytes
                        +" preservedPrivateBytes="+privateBytes);
                abandoned(root,"set-00000000000000000000000000000001.partial");
                abandoned(root,"set-00000000000000000000000000000002");
                int receipts=fixture.cacheReceipts;
                fixture.corrupt=true;
                expectFailure(IllegalArgumentException.class,()->nextPublic(fixture,cache,client));
                assertEquals(receipts,fixture.cacheReceipts);
                assertTrue(retained.binding.same(cache.read().binding));
                fixture.corrupt=false;
                fault.full=true;
                expectFailure(FileSystemException.class,()->nextPublic(fixture,cache,client));
                assertEquals(receipts,fixture.cacheReceipts);
                assertTrue(retained.binding.same(cache.read().binding));
                assertEquals(1,sets(root));
                assertEquals(0,stages(root));
                fault.full=false;
                fault.rejectPointer=true;
                expectFailure(IllegalArgumentException.class,()->nextPublic(fixture,cache,client));
                assertTrue(fault.sawUnpublishedDirectory);
                assertEquals(receipts,fixture.cacheReceipts);
                assertTrue(retained.binding.same(cache.read().binding));
                fault.rejectPointer=false;
                assertFalse(retained.binding.same(nextPublic(fixture,cache,client).binding));
                assertEquals(receipts+1,fixture.cacheReceipts);
                assertEquals(1,sets(root));
            } finally {
                privateFixture.cleanup();
            }
        } finally {
            fixture.close(true);
        }
    }

    /** Traverse dix générations Android sur le même appareil et relit le pointeur après recréation. */
    @Test public void oneCachePerDomainAcrossGenerations() throws Exception {
        requireEmulator();
        ManualNativeFixture privateFixture=new ManualNativeFixture();
        java.util.List<PublicNativeFixture> viewers=new java.util.ArrayList<>();
        MultimediaCacheDirectories.Lease lease=null;
        try {
            File privateRoot=new File(privateFixture.target.getFilesDir(),
                    "multimedia003d/"+privateFixture.generation.replace("-",""));
            MultimediaPrivateCache privateCache=new MultimediaPrivateCache(privateFixture.target,privateRoot,
                    privateFixture.store,new AndroidStudioAudioInspector(privateFixture.target));
            MultimediaPrivateCache.Prepared privateBefore=privateCache.download(privateFixture.client,privateFixture.binding);
            long privateBytes=bytes(privateRoot);
            File publicRoot=new File(privateFixture.target.getFilesDir(),"public001b");
            File pinned=null;
            PublicMultimediaCache.Prepared newest=null;
            for(int n=0;n<10;n++) {
                PublicNativeFixture viewer=new PublicNativeFixture();
                viewers.add(viewer);
                // Établit la possession par le flux existant, puis installe par le vrai cache Android.
                viewer.pair();
                changeTrack(viewer,n);
                PublicCloudClient client=new PublicCloudClient(viewer.state,viewer);
                newest=nextPublic(viewer,viewer.cache(),client);
                if(n==0) {
                    pinned=newest.resource(newest.profile.resources.get(0).id);
                    lease=newest.pin();
                } else {
                    assertTrue(pinned.exists());
                    assertEquals(2,domainSets(publicRoot));
                }
            }
            lease.close();
            awaitRemoved(pinned);
            assertEquals(1,domainSets(publicRoot));
            assertEquals(1,domainSets(privateRoot.getParentFile()));
            assertEquals(privateBytes,bytes(privateRoot));
            assertTrue(privateBefore.binding.same(privateCache.read().binding));
            PublicNativeFixture last=viewers.get(9);
            assertTrue(newest.binding.same(last.cache().read().binding));
            assertNull(viewers.get(0).cache().read());
            android.util.Log.i("SceneVibeCacheQ3","publicGenerations=10 publicSets="+domainSets(publicRoot)
                    +" privateSets="+domainSets(privateRoot.getParentFile())+" publicBytes="+bytes(publicRoot));
        } finally {
            if(lease!=null)lease.close();
            for(PublicNativeFixture viewer:viewers)viewer.close(true);
            ManualNativeFixture.remove(new File(privateFixture.target.getFilesDir(),"multimedia003d/"+
                    privateFixture.generation.replace("-","")));
            privateFixture.cleanup();
        }
    }

    /** Compte les ensembles finaux dans tous les namespaces historiques du domaine. */
    private static long domainSets(File root) throws Exception {
        try(var files=Files.walk(root.toPath(),2)) {
            return files.filter(Files::isDirectory).filter(path->MultimediaCacheDirectories.isSet(path.getFileName().toString())).count();
        }
    }

    /** Réutilise le stockage privé historique et vérifie restauration, espace et empreintes. */
    @Test public void privateRevisionsAndDiskFailure() throws Exception {
        requireEmulator();
        ManualNativeFixture fixture=new ManualNativeFixture();
        try {
            Fault fault=new Fault(new AndroidInstallationBackend(fixture.target,fixture.namespace),fixture.root);
            MultimediaPrivateCache cache=new MultimediaPrivateCache(fixture.root,new InstallationStore(fault),
                    new AndroidStudioAudioInspector(fixture.target),fault::write);
            MultimediaPrivateCache.Prepared first=fixture.download();
            File pinned=first.resource(first.profile.resources.get(0).id);
            try(MultimediaCacheDirectories.Lease lease=first.pin()) {
                for(int i=1;i<10;i++){fixture.replacement();cache.download(fixture.client,fixture.binding);}
                assertEquals(2,sets(fixture.root));
                assertEquals(first.profile.resources.get(0).sha256,MultimediaDeliveryProfile.hash(Files.readAllBytes(pinned.toPath())));
            }
            awaitRemoved(pinned);
            MultimediaPrivateCache.Prepared retained=fixture.reopen().read();
            abandoned(fixture.root,"stage-00000000000000000000000000000001");
            abandoned(fixture.root,"set-00000000000000000000000000000002");
            fixture.replacement();
            int receipts=fixture.port.receipts;
            fixture.port.fault="corrupt";
            expectFailure(IllegalArgumentException.class,()->cache.download(fixture.client,fixture.binding));
            assertEquals(receipts,fixture.port.receipts);
            assertTrue(retained.binding.same(fixture.reopen().read().binding));
            fixture.port.fault="";
            fault.full=true;
            expectFailure(FileSystemException.class,()->cache.download(fixture.client,fixture.binding));
            assertEquals(0,stages(fixture.root));
            assertEquals(receipts,fixture.port.receipts);
            assertTrue(retained.binding.same(fixture.reopen().read().binding));
            fault.full=false;
            fault.rejectPointer=true;
            expectFailure(IllegalArgumentException.class,()->cache.download(fixture.client,fixture.binding));
            assertTrue(fault.sawUnpublishedDirectory);
            assertEquals(receipts,fixture.port.receipts);
            assertTrue(retained.binding.same(fixture.reopen().read().binding));
            fault.rejectPointer=false;
            cache.download(fixture.client,fixture.binding);
            assertEquals(receipts+1,fixture.port.receipts);
            assertTrue(fixture.binding.same(fixture.reopen().read().binding));
            assertEquals(1,sets(fixture.root));
        } finally {
            fixture.cleanup();
        }
    }

    /** Un renvoi vérifie l'autorisation et réutilise le cache valide, puis recharge si le cache est endommagé. */
    @Test public void privateResendReusesOnlyVerifiedMedia() throws Exception {
        requireEmulator();
        ManualNativeFixture fixture=new ManualNativeFixture();
        try {
            MultimediaPrivateCache.Prepared first=fixture.download();
            var port=fixture.port;
            int receipts=port.receipts;
            int packages=port.packageRequests;
            int manifests=port.manifestRequests;
            int audio=port.audioRequests;
            int validations=port.validations;
            assertTrue(first.binding.same(fixture.binding));
            assertEquals(1,receipts);
            assertTrue(packages>0 && manifests>0 && audio>0);

            fixture.replacement();
            MultimediaPrivateCache.Prepared reused=fixture.cache.download(fixture.client,fixture.binding,true);
            assertTrue(fixture.binding.same(reused.binding));
            assertEquals(first.binding.sha256,reused.binding.sha256);
            assertEquals(receipts+1,port.receipts);
            assertTrue(port.validations>validations);
            assertEquals(packages,port.packageRequests);
            assertEquals(manifests,port.manifestRequests);
            assertEquals(audio,port.audioRequests);

            fixture.replacement();
            port.fault="denied";
            expectFailure(IllegalArgumentException.class,()->fixture.cache.download(fixture.client,fixture.binding,true));
            assertEquals(receipts+1,port.receipts);
            assertEquals(packages,port.packageRequests);
            assertEquals(manifests,port.manifestRequests);
            assertEquals(audio,port.audioRequests);
            assertTrue(reused.binding.same(fixture.cache.read().binding));

            port.fault="";
            Files.delete(reused.resource(reused.profile.resources.get(0).id).toPath());
            fixture.replacement();
            MultimediaPrivateCache.Prepared recovered=fixture.cache.download(fixture.client,fixture.binding,true);
            assertTrue(fixture.binding.same(recovered.binding));
            assertEquals(receipts+2,port.receipts);
            assertEquals(packages*2,port.packageRequests);
            assertEquals(manifests*2,port.manifestRequests);
            assertEquals(audio*2,port.audioRequests);

            Files.write(recovered.resource(recovered.profile.resources.get(0).id).toPath(),new byte[]{0});
            fixture.replacement();
            assertTrue(fixture.binding.same(fixture.cache.download(fixture.client,fixture.binding,true).binding));
            assertEquals(receipts+3,port.receipts);
            assertEquals(packages*3,port.packageRequests);
            assertEquals(manifests*3,port.manifestRequests);
            assertEquals(audio*3,port.audioRequests);

            fixture.revisePublication();
            assertNotEquals(first.binding.sha256,fixture.binding.sha256);
            assertTrue(fixture.binding.same(fixture.cache.download(fixture.client,fixture.binding,true).binding));
            assertEquals(receipts+4,port.receipts);
            assertEquals(packages*4,port.packageRequests);
            assertEquals(manifests*4,port.manifestRequests);
            assertEquals(audio*4,port.audioRequests);
            HistoricalM5ContinuityTest.report(InstrumentationRegistry.getInstrumentation(),
                    "SV48_PRIVATE_PASS first="+audio+" reused=0 denied=0 missing="+audio+
                            " corrupt="+audio+" revised="+audio+" packageAndManifestOnReuse=0");
            assertEquals(1,sets(fixture.root));
        } finally {
            fixture.cleanup();
        }
    }

    /** Action du banc susceptible de lever une erreur de disque. */
    private interface CheckedAction {
        /** Exécute exactement une tentative. */
        void run() throws Exception;
    }

    /** Vérifie le type de refus sans dépendre d'une version JUnit spécifique au runner. */
    private static void expectFailure(Class<? extends Exception> type,CheckedAction action) throws Exception {
        try {
            action.run();
        } catch(Exception failure) {
            if(type.isInstance(failure))return;
            throw failure;
        }
        fail("Missing failure: "+type.getSimpleName());
    }

    /** Refuse un appareil physique et conserve les données dans des générations synthétiques. */
    private static void requireEmulator() throws Exception {
        assertEquals("1",UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
                .executeShellCommand("getprop ro.kernel.qemu").trim());
        assertTrue(BuildConfig.DEBUG || !BuildConfig.STUDIO_PRIVATE_ORIGIN.isEmpty()
                && "true".equals(InstrumentationRegistry.getArguments().getString("disposableQ2")));
    }

    /** Crée une commande isolée en réutilisant le même appareil associé. */
    private static PublicMultimediaCache.Prepared nextPublic(PublicNativeFixture fixture,
            PublicMultimediaCache cache,PublicCloudClient client) throws Exception {
        fixture.select();
        return cache.download(client,new PublicCatalogueCandidate.Binding(fixture.command,
                fixture.device,fixture.generation,System.currentTimeMillis()),()->false);
    }

    /** Produit une nouvelle identité éditoriale et un profil de taille variable sans modifier les MP3. */
    private static void changeTrack(PublicNativeFixture fixture,int number) throws Exception {
        JSONObject envelope=new JSONObject(new String(fixture.profile,StandardCharsets.UTF_8));
        JSONObject track=decode(envelope,"trackBase64");
        String id=fixture.publicIdentity.getString("trackId");
        String next=id.substring(0,id.length()-2)+String.format(java.util.Locale.ROOT,"%02x",number);
        JSONObject runtime=decode(envelope,"runtimeBase64");
        track.put("trackId",next).put("title","Track "+number+" "+new String(new char[number*7]).replace('\0','x'));
        runtime.put("trackId",next);
        byte[] trackBytes=encode(envelope,"trackBase64",track);
        byte[] runtimeBytes=encode(envelope,"runtimeBase64",runtime);
        envelope.put("runtimeSha256",MultimediaDeliveryProfile.hash(runtimeBytes));
        envelope.getJSONObject("identity").put("trackId",next).put("snapshotSha256",MultimediaDeliveryProfile.hash(trackBytes));
        fixture.publicIdentity.put("trackId",next);
        fixture.profile=envelope.toString().getBytes(StandardCharsets.UTF_8);
    }

    /** Lit une des pièces exactes de l'enveloppe synthétique. */
    private static JSONObject decode(JSONObject envelope,String key) throws Exception {
        return new JSONObject(new String(Base64.getDecoder().decode(envelope.getString(key)),StandardCharsets.UTF_8));
    }

    /** Conserve les octets utilisés pour le nouveau SHA-256. */
    private static byte[] encode(JSONObject envelope,String key,JSONObject document) throws Exception {
        byte[] data=document.toString().getBytes(StandardCharsets.UTF_8);
        envelope.put(key,Base64.getEncoder().encodeToString(data));
        return data;
    }

    /** Mesure l'espace logique occupé par les fichiers dans le seul namespace du test. */
    private static long bytes(File root) throws Exception {
        long total=0;
        try(var files=Files.walk(root.toPath())){
            for(java.nio.file.Path path:(Iterable<java.nio.file.Path>)files::iterator)
                if(Files.isRegularFile(path))total+=Files.size(path);
        }
        return total;
    }

    /** Attend la collecte automatique, sans relire ni réinstaller le cache. */
    private static void awaitRemoved(File file) throws Exception {
        long deadline=android.os.SystemClock.elapsedRealtime()+5000;
        while(file.exists() && android.os.SystemClock.elapsedRealtime()<deadline)Thread.sleep(20);
        assertFalse(file.exists());
    }

    /** Simule un dossier d'un processus interrompu avant la reprise. */
    private static void abandoned(File root,String name) throws Exception {
        File directory=new File(root,name);
        assertTrue(directory.mkdir());
        Files.write(new File(directory,"incomplete").toPath(),new byte[]{1});
    }

    /** Compte uniquement les ensembles finaux du namespace synthétique. */
    private static int sets(File root) {
        return root.listFiles((dir,name)->MultimediaCacheDirectories.isSet(name)).length;
    }

    /** Compte les formats de préparation des deux caches. */
    private static int stages(File root) {
        return root.listFiles((dir,name)->name.startsWith("stage-")||name.endsWith(".partial")).length;
    }

    /** Injecte les erreurs après un octet écrit ou après renommage, avant publication du pointeur. */
    private static final class Fault implements InstallationStore.Backend {
        private final InstallationStore.Backend backend;
        private final File root;
        boolean full,rejectPointer,sawUnpublishedDirectory;

        /** Préserve le même backend Android, avec des pannes activées seulement par le test. */
        Fault(InstallationStore.Backend backend,File root) {
            this.backend=backend;
            this.root=root;
        }

        /** Simule ENOSPC pendant une vraie écriture de fichier partiel. */
        void write(File file,byte[] data) throws Exception {
            try(FileOutputStream output=new FileOutputStream(file)) {
                if(full) {
                    output.write(data[0]);
                    throw new FileSystemException(file.getName(),null,"ENOSPC");
                }
                output.write(data);
                output.getFD().sync();
            }
        }

        /** Partage la sérialisation réelle du backend. */
        @Override public Object monitor() { return backend.monitor(); }

        /** Lit le pointeur réellement persistant. */
        @Override public String get(String key) { return backend.get(key); }

        /** Refuse le nouveau pointeur après observation du dossier final sur le système de fichiers. */
        @Override public boolean commit(Map<String,String> values,Set<String> removed,boolean clear) {
            if(!rejectPointer)return backend.commit(values,removed,clear);
            sawUnpublishedDirectory=sets(root)==2;
            return false;
        }
    }
}
