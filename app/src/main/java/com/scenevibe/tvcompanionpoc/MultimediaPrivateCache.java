package com.scenevibe.tvcompanionpoc;

import android.content.Context;
import com.scenevibe.tvcompanionpoc.installation.InstallRequest;
import com.scenevibe.tvcompanionpoc.installation.InstallationSnapshot;
import com.scenevibe.tvcompanionpoc.installation.InstallationStore;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.json.JSONObject;

/**
 * Cache privé transactionnel : un répertoire immuable contient profil et MP3,
 * puis InstallationStore publie atomiquement un seul descripteur. Les ressources
 * ne sont jamais ajoutées aux artifacts Video/Banner. L'ancien ensemble reste
 * lisible si téléchargement, validation, commit ou reçu échouent. Restaurer ces
 * données ne restaure aucun permis MEDIA et ne lance aucun renderer.
 */
final class MultimediaPrivateCache {
    private final File root;private final InstallationStore store;private final StudioMultimediaPackage.Decoder decoder;private final MultimediaCacheDirectories directories;
    private final MultimediaCacheDomain domain;

    private final MultimediaCacheDirectories.Writer writer;

    /** Inert, fully verified runtime input; no activate/render/ACK method is exposed. */
    static final class Prepared {
        final StudioMultimediaPackage track;final MultimediaCloudClient.Binding binding;final MultimediaDeliveryProfile profile;
        private final File directory;
        private final Runnable collect;
        private java.util.function.BooleanSupplier selected=()->true;
        /** Retain only an immutable package and its validated private directory. */
        Prepared(StudioMultimediaPackage track,MultimediaCloudClient.Binding binding,MultimediaDeliveryProfile profile,File directory,Runnable collect) {
            this.track=track;this.binding=binding;this.profile=profile;this.directory=directory;this.collect=collect;
        }
        /** Vérifie le pointeur privé global avant une nouvelle admission ou un effet MEDIA. */
        boolean cacheSelected() {return selected.getAsBoolean();}
        /** Épingle le dossier tant que la session MEDIA peut ouvrir ses fichiers. */
        MultimediaCacheDirectories.Lease pin() {
            return MultimediaCacheDirectories.at(directory.getParentFile()).pin(directory,collect);
        }
        /** Resolve an existing logical MP3 through a content-addressed file and recheck its actual bytes. */
        File resource(String id) throws Exception {
            MultimediaDeliveryProfile.Resource row=null;for(MultimediaDeliveryProfile.Resource value:profile.resources)if(value.id.equals(id))row=value;
            MultimediaDeliveryProfile.require(row!=null,"RESOURCE_NOT_FOUND");File file=new File(directory,row.sha256+".mp3");
            byte[] data=readFile(file,MultimediaDeliveryProfile.MAX_AUDIO);
            MultimediaDeliveryProfile.require(data.length==row.byteLength && MultimediaDeliveryProfile.hash(data).equals(row.sha256),"PRIVATE_MP3_INTEGRITY_REFUSED");return file;
        }
    }

    /** Bind an application-private root and a dedicated existing InstallationStore backend. */
    MultimediaPrivateCache(File privateRoot,InstallationStore store,StudioMultimediaPackage.Decoder decoder) throws Exception {
        this(privateRoot,store,decoder,MultimediaPrivateCache::writeFile);
    }

    /** Utilise le même parcours atomique avec une frontière d’écriture instrumentable. */
    MultimediaPrivateCache(File privateRoot,InstallationStore store,StudioMultimediaPackage.Decoder decoder,MultimediaCacheDirectories.Writer writer) throws Exception {
        this(privateRoot,store,decoder,writer,null);
    }

    /** Associe le namespace Android à son pointeur global privé. */
    MultimediaPrivateCache(Context context,File root,InstallationStore store,StudioMultimediaPackage.Decoder decoder) throws Exception {
        this(root,store,decoder,MultimediaPrivateCache::writeFile,new MultimediaCacheDomain(context,false));
    }

    /** Garde les mêmes contrôles et la même transaction dans le domaine privé 005. */
    MultimediaPrivateCache(Context context,File root,InstallationStore store,StudioMultimediaPackage.Decoder decoder,boolean pilot) throws Exception {
        this(root,store,decoder,MultimediaPrivateCache::writeFile,new MultimediaCacheDomain(context,false,null,pilot));
    }

    /** Conserve le même stockage et son éventuelle coordination de domaine. */
    private MultimediaPrivateCache(File privateRoot,InstallationStore store,StudioMultimediaPackage.Decoder decoder,MultimediaCacheDirectories.Writer writer,MultimediaCacheDomain domain) throws Exception {
        this.domain=domain;
        this.writer=writer;
        if(privateRoot==null || store==null || decoder==null)throw new IllegalArgumentException("PRIVATE_CACHE_PORTS_REQUIRED");
        if(!privateRoot.isDirectory() && !privateRoot.mkdirs())throw new IllegalArgumentException("PRIVATE_CACHE_UNAVAILABLE");
        MultimediaDeliveryProfile.require(!Files.isSymbolicLink(privateRoot.toPath()),"PRIVATE_CACHE_SYMLINK_REFUSED");
        this.root=privateRoot.getCanonicalFile();this.store=store;this.decoder=decoder;
        directories=MultimediaCacheDirectories.at(root);
        InstallationStore.ReadResult before=store.read();
        MultimediaDeliveryProfile.require(before.state()!=InstallationStore.ReadState.CORRUPT && before.acknowledgedRevision()==0
                && (before.snapshot()==null || MultimediaDeliveryProfile.CODEC.equals(before.snapshot().codecId())),"DEDICATED_MULTIMEDIA_STORE_REQUIRED");
    }

    /** Relit la version courante et autorise la réutilisation uniquement pour le même appareil, la même publication et le même contenu. */
    private Prepared reusableRelease(InstallationStore.ReadResult previous, MultimediaCloudClient.Binding binding) {
        try {
            Prepared cached=readPointer(previous);
            if(cached==null || !cached.binding.device.equals(binding.device)
                    || !cached.binding.generation.equals(binding.generation)
                    || !cached.binding.publication.equals(binding.publication)
                    || !cached.binding.sha256.equals(binding.sha256))return null;
            return cached;
        } catch(Exception unusableCache) {return null;}
    }

    /** Download the whole set, publish one atomic pointer, read back, then emit only a cache receipt. */
    Prepared download(MultimediaCloudClient client,MultimediaCloudClient.Binding binding) throws Exception {
        return download(client,binding,false);
    }

    /** Installe l'intention courante du Studio 005 en réutilisant si possible les octets déjà vérifiés. */
    Prepared download(MultimediaCloudClient client,MultimediaCloudClient.Binding binding,boolean reuseCurrentRelease) throws Exception {
        synchronized(domain==null?directories.writer:domain.writer) {
            synchronized(directories.writer) {
                if(directories.recoveryUncertain)throw new IllegalStateException("CACHE_ROLLBACK_FAILED");
                client.check();InstallationStore.ReadResult previous=store.read();
                File previousDirectory=pointedDirectory(previous);
                String previousGeneration=domain==null?null:domain.current();
                if(!directories.recoveryUncertain)directories.collect(previousDirectory,false);
                if(previous.snapshot()!=null) {
                    MultimediaDeliveryProfile.require(binding.revision>=previous.snapshot().revision(),"STALE_ASSIGNMENT");
                    if(binding.revision==previous.snapshot().revision()) {
                        client.verifyingMedia();
                        Prepared existing=readPointer(previous);
                        MultimediaDeliveryProfile.require(existing!=null && binding.same(existing.binding),"IMMUTABLE_CACHE_CONFLICT");
                        client.verify(binding);client.check();
                        if(domain!=null)domain.publish(root);
                        try {
                            client.receipt(binding);client.check();
                        } catch(Exception failedReceipt) {
                            if(domain!=null && !domain.restore(previousGeneration))domain.holdRecovery();
                            throw failedReceipt;
                        }
                        if(domain!=null)domain.collect();
                        return existing;
                    }
                }
                File stage=new File(root,"stage-"+UUID.randomUUID().toString().replace("-",""));
                File committed=new File(root,"set-"+UUID.randomUUID().toString().replace("-",""));boolean pointed=false,success=false;
                MultimediaDeliveryProfile.require(stage.mkdir(),"STAGING_UNAVAILABLE");
                try {
                    Prepared reusable=reuseCurrentRelease?reusableRelease(previous,binding):null;
                    if(reusable!=null) {
                        client.verify(binding);
                        client.verifyingMedia();
                    }
                    MultimediaDeliveryProfile profile=reusable==null?client.profile(binding):reusable.profile;
                    if(reusable==null)client.expectMedia(profile);
                    byte[] bindingBytes=binding.json().toString().getBytes(StandardCharsets.UTF_8);
                    directories.requireSpace(profile,profile.encoded.length+bindingBytes.length);
                    Map<String,byte[]> physical=new LinkedHashMap<>();
                    for(MultimediaDeliveryProfile.Resource row:profile.resources) {
                        client.check();byte[] bytes=physical.get(row.sha256);
                        if(bytes==null) {
                            bytes=reusable==null?client.resource(binding,row):readFile(new File(reusable.directory,row.sha256+".mp3"),MultimediaDeliveryProfile.MAX_AUDIO);
                            MultimediaDeliveryProfile.require(bytes.length==row.byteLength && MultimediaDeliveryProfile.hash(bytes).equals(row.sha256),"MP3_INTEGRITY");
                            physical.put(row.sha256,bytes);
                            writer.write(new File(stage,row.sha256+".mp3"),bytes);
                        }
                    }
                    client.verifyingMedia();
                    profile.prepare(physical,decoder);writer.write(new File(stage,"profile.json"),profile.encoded);
                    writer.write(new File(stage,"binding.json"),bindingBytes);
                    client.verify(binding);client.check();
                    Files.move(stage.toPath(),committed.toPath(),StandardCopyOption.ATOMIC_MOVE);
                    JSONObject descriptor=new JSONObject().put("format","scenevibe.multimedia-cache.v1").put("directory",committed.getName())
                            .put("packageSha256",binding.sha256).put("binding",binding.json());
                    InstallRequest request=new InstallRequest(binding.revision,MultimediaDeliveryProfile.CODEC,
                            Collections.singletonMap("cache",descriptor.toString().getBytes(StandardCharsets.UTF_8)));
                    InstallationSnapshot snapshot=new InstallationSnapshot(request,MultimediaDeliveryProfile.CODEC);
                    MultimediaDeliveryProfile.require(store.commit(snapshot)==InstallationStore.CommitState.COMMITTED,"CACHE_COMMIT_FAILED");pointed=true;
                    Prepared readback=readPointer(store.read());MultimediaDeliveryProfile.require(readback!=null && binding.same(readback.binding),"CACHE_READBACK_FAILED");
                    client.verify(binding);client.check();
                    if(domain!=null)domain.publish(root);
                    client.receipt(binding);client.check();success=true;return readback;
                } finally {
                    if(!success && pointed) {
                        boolean restored=previous.snapshot()==null?store.clearAll():store.commit(previous.snapshot())==InstallationStore.CommitState.COMMITTED;
                        if(restored && domain!=null)restored=domain.restore(previousGeneration);
                        if(!restored) {
                            directories.recoveryUncertain=true;
                            if(domain!=null)domain.holdRecovery();
                        }
                        MultimediaDeliveryProfile.require(restored,"CACHE_ROLLBACK_FAILED");
                    }
                    if(!directories.recoveryUncertain) {
                        directories.collect(success?committed:previousDirectory,false);
                        if(success && domain!=null)domain.collect();
                    }
                }
            }
        }
    }

    /** Restore only verified data, never a runtime activation, permission, network request or ACK. */
    Prepared read() throws Exception {
        synchronized(domain==null?directories.writer:domain.writer) {
            synchronized(directories.writer) {
                if(domain!=null && !domain.allows(root))return null;
                Prepared prepared=readPointer(store.read());
                if(prepared!=null && domain!=null && !domain.hasCurrent())domain.publish(root);
                if(!directories.recoveryUncertain)directories.collect(prepared==null?null:prepared.directory,false);
                if(prepared!=null && domain!=null)domain.collect();
                return prepared;
            }
        }
    }

    /** Après libération du lecteur, relit le pointeur avant de collecter hors du Looper. */
    private void collect() {
        synchronized(domain==null?directories.writer:domain.writer) {
            synchronized(directories.writer) {
                if(directories.recoveryUncertain)return;
                try {
                    if(domain==null || domain.allows(root))directories.collect(pointedDirectory(store.read()),false);
                    if(domain!=null)domain.collect();
                } catch(Exception refused) {
                    // Conserver les dossiers tant que le pointeur ne peut être établi.
                }
            }
        }
    }

    /** Localise le pointeur valide avant toute collecte, même si aucun dossier n'est installé. */
    private File pointedDirectory(InstallationStore.ReadResult read) throws Exception {
        MultimediaDeliveryProfile.require(read.state()!=InstallationStore.ReadState.CORRUPT && read.acknowledgedRevision()==0,"PRIVATE_CACHE_CORRUPT");
        if(read.state()==InstallationStore.ReadState.EMPTY)return null;
        InstallationSnapshot snapshot=read.snapshot();
        MultimediaDeliveryProfile.require(MultimediaDeliveryProfile.CODEC.equals(snapshot.codecId()) && MultimediaDeliveryProfile.CODEC.equals(snapshot.handlerId())
                && snapshot.canonical().artifactCount()==1,"CACHE_DESCRIPTOR_REFUSED");
        JSONObject descriptor=new JSONObject(TvFirst008Wire.utf8(snapshot.canonical().artifact("cache")));
        MultimediaDeliveryProfile.closed(descriptor,"format","directory","packageSha256","binding");
        String name=descriptor.getString("directory");
        MultimediaDeliveryProfile.require("scenevibe.multimedia-cache.v1".equals(descriptor.getString("format")) && MultimediaCacheDirectories.isSet(name),"CACHE_DIRECTORY_REFUSED");
        File directory=new File(root,name);
        MultimediaDeliveryProfile.require(Files.isDirectory(directory.toPath(),LinkOption.NOFOLLOW_LINKS),"CACHE_DIRECTORY_REFUSED");
        return directory;
    }

    /** Vérifie l'installation publiée sans libérer le dossier nécessaire à un retour arrière. */
    private Prepared readPointer(InstallationStore.ReadResult read) throws Exception {
        File directory=pointedDirectory(read);
        if(directory==null)return null;
        InstallationSnapshot snapshot=read.snapshot();
        JSONObject descriptor=new JSONObject(TvFirst008Wire.utf8(snapshot.canonical().artifact("cache")));
        MultimediaCloudClient.Binding binding=new MultimediaCloudClient.Binding(descriptor.getJSONObject("binding"));
        MultimediaDeliveryProfile.require(binding.revision==snapshot.revision() && binding.sha256.equals(descriptor.get("packageSha256")),"CACHE_BINDING_MISMATCH");
        MultimediaCloudClient.Binding persisted=new MultimediaCloudClient.Binding(new JSONObject(TvFirst008Wire.utf8(readFile(new File(directory,"binding.json"),16_384))));
        MultimediaDeliveryProfile.require(binding.same(persisted),"CACHE_BINDING_MISMATCH");
        MultimediaDeliveryProfile profile=new MultimediaDeliveryProfile(readFile(new File(directory,"profile.json"),MultimediaDeliveryProfile.MAX_PROFILE));
        MultimediaDeliveryProfile.require(profile.packageSha256.equals(binding.sha256),"CACHE_PACKAGE_INTEGRITY");Map<String,byte[]> physical=new LinkedHashMap<>();
        for(MultimediaDeliveryProfile.Resource row:profile.resources)if(!physical.containsKey(row.sha256))physical.put(row.sha256,readFile(new File(directory,row.sha256+".mp3"),MultimediaDeliveryProfile.MAX_AUDIO));
        StudioMultimediaPackage track=profile.prepare(physical,decoder);Prepared result=new Prepared(track,binding,profile,directory,this::collect);
        if(domain!=null)result.selected=()->domain.allows(root);
        return result;
    }

    /** Flush a new immutable file; no existing committed content is ever overwritten. */
    private static void writeFile(File file,byte[] bytes) throws Exception {
        MultimediaDeliveryProfile.require(!file.exists(),"IMMUTABLE_CACHE_FILE_EXISTS");
        try(FileOutputStream stream=new FileOutputStream(file)){stream.write(bytes);stream.getFD().sync();}
    }
    /** Check symlink/type/size before allocating memory for a private cache object. */
    private static byte[] readFile(File file,int maximum) throws Exception {
        MultimediaDeliveryProfile.require(!Files.isSymbolicLink(file.toPath()) && Files.isRegularFile(file.toPath(),LinkOption.NOFOLLOW_LINKS)
                && file.length()>0 && file.length()<=maximum,"PRIVATE_CACHE_FILE_REFUSED");
        byte[] bytes=Files.readAllBytes(file.toPath());MultimediaDeliveryProfile.require(bytes.length<=maximum,"PRIVATE_CACHE_FILE_REFUSED");return bytes;
    }
}
