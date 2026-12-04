package com.scenevibe.tvcompanionpoc;

import android.content.Context;
import com.scenevibe.tvcompanionpoc.installation.AndroidInstallationBackend;
import com.scenevibe.tvcompanionpoc.installation.InstallationStore;
import java.io.File;

/**
 * Façade Companion : réutilise l'association chiffrée TV-FIRST, HTTPS, le cache
 * privé et l'inspecteur MP3 Android existant. Elle rend un paquet inerte au
 * runtime ; aucun Service, Activity, permis MEDIA ou lecteur Prime n'est lancé.
 * L'appel doit appartenir au worker de sélection, jamais au thread d'interface.
 */
final class MultimediaAndroidBridge {
    private final TvFirst008Source source;private final MultimediaCloudClient client;private final MultimediaPrivateCache cache;
    private final MultimediaCloudClient.Session session;
    /** Compose existing Android owners in a dedicated association-generation cache namespace. */
    MultimediaAndroidBridge(Context context,TvFirst008Source source,String origin) throws Exception {
        this(context,source,new MultimediaHttpsPort(origin));
    }
    /** Bind only a qualification network seam while retaining actual Android storage and MediaCodec. */
    MultimediaAndroidBridge(Context context,TvFirst008Source source,MultimediaCloudClient.Port port) throws Exception {
        this(context,source,port,null);
    }

    /** Transmet la progression optionnelle au même client privé validé. */
    MultimediaAndroidBridge(Context context,TvFirst008Source source,MultimediaCloudClient.Port port,
            ManualTrackDownload005a progress) throws Exception {
        this.source=source;session=source.multimediaSession();
        client=new MultimediaCloudClient(session,port,progress);
        cache=cache(context,session.generation(),source.usesPrototype005Cache());
    }

    /** Ouvre un cache de génération sans partager son pointeur avec la v43. */
    private static MultimediaPrivateCache cache(Context context,String generation,boolean pilot) throws Exception {
        String generationKey=TvFirst008Wire.uuid(generation).replace("-","");
        String domain=pilot?"multimedia005":"multimedia003d";
        InstallationStore store=new InstallationStore(new AndroidInstallationBackend(context,domain+"_cache_"+generationKey));
        return new MultimediaPrivateCache(context,new File(context.getFilesDir(),domain+"/"+generationKey),store,
                new AndroidStudioAudioInspector(context),pilot);
    }
    /** Complete the actual private transfer, then offer the verified calendar without admitting MEDIA. */
    MultimediaPrivateCache.Prepared prepare(String publicationId,StudioMultimediaRuntime runtime) throws Exception {
        MultimediaCloudClient.Binding binding=client.select(source.pendingMultimedia(publicationId,client.currentRevision()));
        MultimediaPrivateCache.Prepared prepared=cache.download(client,binding);
        source.multimediaCached(binding,session,()->runtime.prepareFromVerifiedCloudCache(prepared));return prepared;
    }
    /** Download through the same bridge for the existing TV screen, without constructing a renderer. */
    MultimediaPrivateCache.Prepared fetch(String publicationId) throws Exception {
        MultimediaCloudClient.Binding binding=client.select(source.pendingMultimedia(publicationId,client.currentRevision()));
        MultimediaPrivateCache.Prepared prepared=cache.download(client,binding);
        source.multimediaCached(binding,session,()->{});
        return prepared;
    }
    /** Retry the same owner request through the historical assignment, cache and receipt contracts. */
    MultimediaPrivateCache.Prepared receive(StudioPrivateCommand command) throws Exception {
        if(command.cacheConfirmed) {
            MultimediaPrivateCache.Prepared existing=cache.read();
            if(existing!=null && command.id.equals(existing.binding.intention) && source.studioReceiptMatches(existing.binding))return existing;
        }
        if(!TvFirst009TextServiceOwner.beginStudioCacheSwitch()) {
            client.studioInbox(command.progress("DEFERRED"));
            return null;
        }
        try {
            client.studioInbox(command.progress("DOWNLOADING"));
            MultimediaCloudClient.Binding binding=client.select(source.pendingStudioPrivate(command,client.currentRevision()));
            MultimediaPrivateCache.Prepared prepared=cache.download(client,binding,source.usesPrototype005Cache());
            source.multimediaCached(binding,session,()->{});
            return prepared;
        } finally {TvFirst009TextServiceOwner.endStudioCacheSwitch();}
    }

    /** Reopen private data after restart without a credential, HTTP request or playback admission. */
    static MultimediaPrivateCache.Prepared restoreCache(Context context,TvFirst008Source source) throws Exception {
        return cache(context,source.multimediaCachedGeneration(),source.usesPrototype005Cache()).read();
    }
    /** Restore verified inert bytes after restart; no credential, receipt or admission is restored. */
    MultimediaPrivateCache.Prepared restore(StudioMultimediaRuntime runtime) throws Exception {
        MultimediaPrivateCache.Prepared prepared=cache.read();if(prepared!=null)runtime.prepareFromVerifiedCloudCache(prepared);return prepared;
    }
    /** Restore the known generation offline without constructing an authenticated client or extending consent. */
    static MultimediaPrivateCache.Prepared restoreInert(Context context,TvFirst008Source source,StudioMultimediaRuntime runtime) throws Exception {
        MultimediaPrivateCache.Prepared prepared=restoreCache(context,source);
        if(prepared!=null)runtime.prepareFromVerifiedCloudCache(prepared);return prepared;
    }
}
