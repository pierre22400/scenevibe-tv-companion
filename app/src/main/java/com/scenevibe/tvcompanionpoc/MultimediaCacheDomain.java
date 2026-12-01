package com.scenevibe.tvcompanionpoc;

import android.content.Context;
import com.scenevibe.tvcompanionpoc.installation.AndroidInstallationBackend;
import com.scenevibe.tvcompanionpoc.installation.InstallationStore;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.Collections;

/**
 * Un pointeur de génération par domaine sur l'appareil. Les anciens pointeurs
 * d'installation restent le format de lecture et de récupération des APK M5.
 * Une génération perd sa place seulement après vérification du nouvel ensemble.
 */
final class MultimediaCacheDomain {
    private final Context context;
    private final File root;
    private final boolean publicCache;
    private final AndroidInstallationBackend preference;
    private final AndroidInstallationBackend legacyPublic;
    final Object writer;
    private final PublicLocalAcquisition acquisition;

    /** Partage la sérialisation des installations et collectes de ce domaine Android. */
    MultimediaCacheDomain(Context context, boolean publicCache) throws IOException {
        this(context, publicCache, null);
    }

    /** Le domaine public expérimental protège sa copie acquise durant un transfert. */
    MultimediaCacheDomain(Context context, boolean publicCache, PublicLocalAcquisition acquisition) throws IOException {
        this(context, publicCache, acquisition, false);
    }

    /** Sépare les deux pointeurs privés pendant le pilote et son repli. */
    MultimediaCacheDomain(Context context, boolean publicCache, PublicLocalAcquisition acquisition, boolean private005) throws IOException {
        this.acquisition=acquisition;
        this.context=context.getApplicationContext();
        this.publicCache=publicCache;
        File candidate=new File(context.getFilesDir(), publicCache?"public001b":private005?"multimedia005":"multimedia003d");
        if(Files.isSymbolicLink(candidate.toPath()))throw new IOException("CACHE_DOMAIN_SYMLINK");
        root=candidate.getCanonicalFile();
        writer=MultimediaCacheDirectories.at(root).writer;
        legacyPublic=publicCache && BuildConfig.PROTOTYPE_005
                ? new AndroidInstallationBackend(this.context,"public001q3_current") : null;
        preference=new AndroidInstallationBackend(this.context,publicCache
                ? (BuildConfig.PROTOTYPE_005?"public005_current":"public001q3_current")
                : private005?"private005_current":"private001q3_current");
    }

    /** Identifie une génération appartenant au format historique de ce seul domaine. */
    private boolean generation(String name) {
        return publicCache?name.matches("[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}"):name.matches("[a-f0-9]{32}");
    }

    /** Une mise à jour sans marqueur laisse chaque ancien cache lisible jusqu'à sa reprise vérifiée. */
    boolean allows(File directory) {
        String current=current();
        return current==null || current.equals(directory.getName());
    }

    /** Distingue une première migration des lectures ordinaires. */
    boolean hasCurrent() {
        return current()!=null;
    }

    /** Capture le pointeur avant la transaction privée qui peut être annulée. */
    String current() {
        String active=preference.get("runtime");
        return active==null && legacyPublic!=null?legacyPublic.get("runtime"):active;
    }

    /** Restaure le pointeur précédent si la transaction privée échoue après publication. */
    boolean restore(String previous) {
        if(java.util.Objects.equals(previous,current()))return true;
        return preference.commit(previous==null?Collections.emptyMap():Collections.singletonMap("runtime",previous),
                previous==null?Collections.singleton("runtime"):Collections.emptySet(),false);
    }

    /** Publie la génération vérifiée avant toute suppression intergénération. */
    void publish(File directory) throws IOException {
        if(!Thread.holdsLock(writer) || !root.equals(directory.getParentFile()) || !generation(directory.getName()))
            throw new IllegalStateException("CACHE_DOMAIN_WRITER_REQUIRED");
        if(!restore(directory.getName()))
            throw new IOException("CACHE_DOMAIN_COMMIT_FAILED");
    }

    /** Gèle la collecte de ce domaine si le retour arrière ne peut être confirmé. */
    void holdRecovery() { MultimediaCacheDirectories.at(root).recoveryUncertain=true; }

    /** Retire les pointeurs obsolètes, puis les seuls dossiers possédés sans bail de lecture. */
    void collect() {
        if(!Thread.holdsLock(writer))throw new IllegalStateException("CACHE_DOMAIN_WRITER_REQUIRED");
        String current=current();
        if(current==null || !generation(current) || MultimediaCacheDirectories.at(root).recoveryUncertain)return;
        String acquiredGeneration=null;
        if (acquisition != null) {
            try {
                PublicLocalAcquisition.Receipt receipt=acquisition.read();
                if (receipt != null) acquiredGeneration=receipt.binding.generation;
            } catch (Exception uncertain) { return; }
        }
        String pilotGeneration=publicCache && BuildConfig.PROTOTYPE_005_ROLLBACK
                ? new AndroidInstallationBackend(context,"public005_current").get("runtime") : null;
        File[] children=root.listFiles();
        if(children==null)return;
        for(File child:children) {
            String name=child.getName();
            if(name.equals(current) || name.equals(acquiredGeneration) || name.equals(pilotGeneration) || !generation(name)
                    || publicCache && BuildConfig.PROTOTYPE_005 && PublicCompanionOwner.retainLegacyGeneration(context, name)
                    || !Files.isDirectory(child.toPath(),LinkOption.NOFOLLOW_LINKS))continue;
            try {
                MultimediaCacheDirectories directories=MultimediaCacheDirectories.at(child);
                synchronized(directories.writer) {
                    if(directories.recoveryUncertain)continue;
                    String namespace=(publicCache?"public001b_cache_":root.getName()+"_cache_")+name.replace("-","");
                    InstallationStore store=new InstallationStore(new AndroidInstallationBackend(context,namespace));
                    if(store.read().state()==InstallationStore.ReadState.EMPTY || store.clearAll())
                        directories.collect(null,publicCache);
                }
            } catch(RuntimeException unavailable) {
                // Une prochaine lecture ou publication réessaie le nettoyage.
            }
        }
    }
}
