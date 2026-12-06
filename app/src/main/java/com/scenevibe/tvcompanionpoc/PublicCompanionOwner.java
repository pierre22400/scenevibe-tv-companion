package com.scenevibe.tvcompanionpoc;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Propriétaire public Android : l'unique code TV associe le navigateur, puis
 * les commandes téléchargent et appliquent les préférences automatiquement.
 * Réseau/décodage restent hors UI ; service et moteurs restent sur le Looper.
 * Le transport 001-C relit uniquement la possession historique dans Keystore.
 * Ses reçus et préférences de commande restent dans les espaces publics.
 */
final class PublicCompanionOwner implements AutoCloseable {
    private static final long LIBRARY_RECHECK_MS = 120_000L;
    private static final long LIBRARY_OBSERVATION_MS = LIBRARY_RECHECK_MS + 15_000L;
    private final Context context;
    private final TvFirst008State state;
    private final PublicCloudClient client;
    private final PublicCloudClient manualClient;
    private final boolean historical;
    private final TvFirst008State commandMetadata;
    private String cacheGeneration;
    private final PublicViewerPreferences viewerPreferences;
    private final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private volatile boolean closed,revoked;
    private volatile String code="",status="Connexion au catalogue…";
    private volatile long codeExpires;
    private volatile String browserPairingStatus="";
    private JSONObject browserChallenge;
    private PublicMultimediaCache cache;
    private PublicMultimediaCache.Prepared prepared;
    private PublicRuntimeReference reference;
    private volatile long grantDeadline;
    private int failedPolls;
    private boolean followUp, activeReference, deliveryPending;
    private TvCloudGate gate = TvCloudGate.UNRESTRICTED;
    private TvCloudPollScheduler.Slot scheduledPoll;
    private boolean eventDiscovery;
    private final java.util.concurrent.atomic.AtomicReference<JSONObject> eventInbox = new java.util.concurrent.atomic.AtomicReference<>();
    private boolean retryDiscovery;
    private PublicLocalAcquisition acquisition;
    private boolean localRestored;
    private volatile boolean pairingRequested;
    private boolean armingDelivery;
    private String associationDevice, associationGeneration;
    private long associationCheckedAt = -1, associationWake = -1;
    private String qualificationStage = "idle";

    /** Trace une étape fermée sur le seul build debug du banc isolé, sans credential ni contenu. */
    private void qualificationTrace(String stage) {
        if (BuildConfig.DEBUG && "https://scenevibe-product-consolidation001q2-viewe-git-6ef46d-archc-ode.vercel.app"
                .equals(BuildConfig.PUBLIC_VIEWER_ORIGIN)) {
            qualificationStage = stage;
            android.util.Log.i("SceneVibePublic", (historical ? "historical " : "public ") + stage);
        }
    }
    private String reportedWait="";
    private volatile List<PublicLibraryEntry> library = Collections.emptyList();
    private PublicLibraryEntry cachedEntry, pendingEntry;
    private long libraryCheckedAt = -1L;

    /** Translate failures to a closed vocabulary. Never log exception text, URLs, IDs or payloads. */
    static String downloadFailureCode(Exception failure) {
        String message=failure.getMessage();
        if(message!=null)switch(message) {
            case "TEXT_ONLY_RESOURCE_MISMATCH": case "RESOURCE_BUDGET": case "RESOURCE_BYTE_BUDGET":
            case "PROFILE_BUDGET": case "PUBLIC_PACKAGE_INTEGRITY": case "SOURCE_DOCUMENT_INTEGRITY":
            case "RESOURCE_MANIFEST_INTEGRITY": case "RESOURCE_MANIFEST_MISMATCH": case "REQUIREMENT_MISMATCH":
            case "PUBLIC_RELEASE_MISMATCH": case "PUBLIC_SELECTION_MISMATCH": case "PUBLIC_SELECTION_UNAVAILABLE":
            case "PUBLIC_PAIR_REQUIRED": case "PUBLIC_ACTIVE_SESSION": case "PUBLIC_CACHE_CORRUPT":
            case "PUBLIC_MP3_INTEGRITY": case "MP3_INTEGRITY": case "AUDIO_RESOURCE_OR_OVERLAP_INVALID":
            case "INVALID_SUBTITLE_STYLE": case "PUBLIC_PACKAGE_PROFILE": return message;
            default: break;
        }
        if(failure instanceof TvCloudGate.Suspended)return "STANDBY";
        if(failure instanceof SecurityException)return "PERMISSION_REFUSED";
        if(failure instanceof org.json.JSONException)return "INVALID_JSON";
        if(failure instanceof java.io.IOException)return "IO_FAILURE";
        return "DOWNLOAD_REFUSED";
    }

    /** Emit at most one fixed-size message per failed acquisition, with no exception attached. */
    private static void logDownloadFailure(boolean manual,Exception failure) {
        android.util.Log.w("SceneVibePublic", (manual?"manual":"automatic")+" acquisition "+downloadFailureCode(failure));
    }

    /** Compose le stockage réel et le transport HTTPS déjà configuré, sans compte humain. */
    PublicCompanionOwner(Context context) {
        this(context,identityState(context),new PublicCloudClient.Https(
                BuildConfig.PUBLIC_VIEWER_001?BuildConfig.PUBLIC_VIEWER_ORIGIN:BuildConfig.CLOUD_ORIGIN));
    }
    /** Le démarrage et le service utilisent le même espace public de possession chiffrée. */
    static TvFirst008State identityState(Context context) {
        return BuildConfig.PROTOTYPE_005 ? TvFirst008State.studioQ2(context) : legacyIdentityState(context);
    }

    /** Relit les préférences publiques v43 pour conserver ses preuves de cache locales. */
    private static TvFirst008State legacyIdentityState(Context context) {
        return new TvFirst008State(context.getSharedPreferences("public001b_identity",0),
                new SecretStore.AndroidKeyStoreSecretStore(context));
    }

    /** Retient uniquement les générations déjà associées avant le pilote, sans ouvrir de secret. */
    static boolean retainLegacyGeneration(Context context, String generation) {
        try {
            JSONObject legacyViewer = legacyIdentityState(context).read("identity");
            JSONObject legacyHistorical = new TvFirst008State(context).read("identity");
            return (legacyViewer != null && generation.equals(legacyViewer.optString("generation")))
                    || (legacyHistorical != null && generation.equals(legacyHistorical.optString("generation")));
        } catch (SecretStore.Unavailable uncertain) {
            return true;
        }
    }
    /** La qualification native remplace seulement le port HTTP par un serveur de fixture. */
    PublicCompanionOwner(Context context,TvFirst008State state,PublicCloudClient.Transport transport){
        this(context,state,transport,false);
    }

    /** Réutilise le vrai service de réception avec la possession historique, sans chemin d'association. */
    static PublicCompanionOwner historical(Context context) {
        PublicCloudClient.Transport transport = BuildConfig.PROTOTYPE_005
                ? (action, body, token) -> { throw new IllegalStateException("LEGACY_CACHE_ONLY"); }
                : new PublicCloudClient.Https(BuildConfig.CLOUD_ORIGIN, true);
        return new PublicCompanionOwner(context,new TvFirst008State(context),
                transport,true);
    }

    /** Remplace uniquement le transport pour le banc Android contrôlé. */
    static PublicCompanionOwner ownedHistoricalFixture(Context context,TvFirst008State state,PublicCloudClient.Transport transport){
        if(!BuildConfig.DEBUG || !BuildConfig.CLOUD_ORIGIN.isEmpty())throw new IllegalStateException("OWNED_DEBUG_FIXTURE_ONLY");
        return new PublicCompanionOwner(context,state,transport,true);
    }

    /** Les écritures 001-C sont séparées du namespace privé utilisé pour lire la possession. */
    private PublicCompanionOwner(Context context,TvFirst008State state,PublicCloudClient.Transport transport,boolean historical){
        if(!BuildConfig.PUBLIC_AUTONOMOUS_001B)throw new IllegalStateException("PUBLIC_VARIANT_DISABLED");
        this.context=context.getApplicationContext();this.state=state;this.client=new PublicCloudClient(state,transport);
        this.manualClient=BuildConfig.DEBUG && BuildConfig.PUBLIC_ADMISSION_NATIVE_FIXTURE
                && BuildConfig.CLOUD_ORIGIN.isEmpty() && !(transport instanceof PublicCloudClient.Https) ? client
                : BuildConfig.MANUAL_INBOX_004C && !(BuildConfig.PROTOTYPE_005 && historical)
                ? new PublicCloudClient(state,new PublicCloudClient.Https(BuildConfig.EVENT_004_GATEWAY,historical,true)) : client;
        this.historical=historical;
        commandMetadata=historical?new TvFirst008State(context.getSharedPreferences("public001c_commands",Context.MODE_PRIVATE),
                new SecretStore.AndroidKeyStoreSecretStore(context)):state;
        viewerPreferences=BuildConfig.PUBLIC_VIEWER_001?new PublicViewerPreferences(this.context):null;
    }

    /** Configure le parcours autonome avant d'inscrire le slot réseau. */
    void useLocalAcquisition(PublicLocalAcquisition local, boolean pairing) {
        acquisition=local;
        pairingRequested=pairing;
    }

    /** Un code neuf n'apparaît que sur demande explicite en mode autonome. */
    void requestPairing() {
        pairingRequested=true;
        requestDiscovery();
    }

    /** Relit les octets avant toute requête et conserve l'arrêt volontaire du spectateur. */
    private void restoreLocalAcquisition(boolean explicit) throws Exception {
        restoreLocalAcquisition(explicit,null,0);
    }

    /** Vérifie le cache et le geste exact avant d'armer une Track, sans découvrir le Cloud. */
    private void restoreLocalAcquisition(boolean explicit,String selectedCommand,long epoch) throws Exception {
        PublicLocalAcquisition.Receipt receipt=acquisition.read();
        PublicMultimediaCache source;
        PublicMultimediaCache.Prepared ready;
        JSONObject legacyPreferences=null;
        if (receipt==null) {
            String generation=new MultimediaCacheDomain(context,true,acquisition).current();
            if (generation==null) return;
            source=new PublicMultimediaCache(context,generation,acquisition);
            ready=source.read();
            legacyPreferences=(BuildConfig.PROTOTYPE_005 && !historical ? legacyIdentityState(context) : commandMetadata)
                    .read("publicPreferences");
            if (ready==null || !PublicLocalAcquisition.legacyMatches(legacyPreferences,ready.binding)) return;
            acquisition.confirm(ready,historical,true);
        } else {
            if (receipt.historical!=historical) return;
            source=new PublicMultimediaCache(context,receipt.binding.generation,acquisition);
            ready=source.readAcquired(receipt);
        }
        if (ready==null) return;
        observeAcquired(ready);
        if (BuildConfig.MANUAL_INBOX_004C && !explicit) return;
        if (viewerPreferences==null) return;
        if(selectedCommand!=null && !selectedCommand.equals(ready.binding.command)) return;
        viewerPreferences.initialize(legacyPreferences);
        if(explicit)android.util.Log.i("SceneVibePublic","event=PUBLIC_LOCAL_CACHE_VERIFIED");
        String decision=playAcquired(ready,explicit,epoch);
        if(BuildConfig.STABILIZATION_005A && explicit) reportActivation("Track disponible localement",decision);
    }

    /** Arme seulement le cache choisi et conserve le motif de refus au retour du Looper. */
    private String playAcquired(PublicMultimediaCache.Prepared ready, boolean explicit,long epoch) throws Exception {
        return callOnMain(()->{
            if(BuildConfig.STABILIZATION_005A && (!explicit || !TvFirst009TextServiceOwner.acceptsManualChoice(epoch)))
                return "MANUAL_SELECTION_EXPIRED";
            if(BuildConfig.STABILIZATION_005A && !TvFirst009TextServiceOwner.manualLocalChoiceAvailable())return "SESSION_BUSY";
            android.content.SharedPreferences playback=context.getSharedPreferences("public001d_playback",0);
            if (explicit && ready.binding.command.equals(playback.getString("stoppedCommand",""))
                    && !playback.edit().remove("stoppedCommand").remove("stoppedVersion").commit()) return "LOCAL_PREFERENCE_WRITE_FAILED";
            if (ready.binding.command.equals(playback.getString("stoppedCommand","")))return "USER_STOPPED";
            if (!(viewerPreferences.text() || viewerPreferences.audio()))return "TEXT_AUDIO_DISABLED";
            if (!BuildConfig.STABILIZATION_005A && (TvFirst009TextServiceOwner.publicCommand()!=null
                    || BuildConfig.MANUAL_INBOX_004C && TvFirst009TextServiceOwner.controlBusy()))return "SESSION_BUSY";
            return TvFirst009TextServiceOwner.requestPublicStartResult(context,
                    new PublicRuntimeReference(ready,viewerPreferences,acquisition),BuildConfig.STABILIZATION_005A && explicit);
        },"PUBLIC_OWNER_UNAVAILABLE");
    }

    /** Distingue cache vérifié, demande d'activation et refus sans exposer l'exception ni la Track. */
    private void reportActivation(String cacheState,String refusal) {
        if(refusal.isEmpty())status=cacheState;
        else{
            status=cacheState+" · Activation refusée · "+refusal;
            android.util.Log.w("SceneVibePublic","event=PUBLIC_ACTIVATION_REFUSED stage=owner code="+refusal);
        }
    }

    /** Télécharge uniquement la commande sélectionnée au D-pad et ouvre la restitution après le vrai reçu. */
    void chooseManual(JSONObject choice, Runnable completed) {
        chooseManual(choice,null,0,completed);
    }

    /** Une réception commencée avant la veille peut se terminer sans armer automatiquement le cache. */
    void chooseManual(JSONObject choice,ManualTrackDownload005a progress,long epoch,Runnable completed) {
        if (closed || !BuildConfig.MANUAL_INBOX_004C) {
            if(progress!=null){progress.finish(false);main.post(completed);}
            return;
        }
        worker.execute(() -> {
            boolean available=false;
            try {
                JSONObject identity = client.identity();
                if (identity == null) throw new IllegalStateException("PUBLIC_PAIR_REQUIRED");
                if (onMain(TvFirst009TextServiceOwner::controlBusy)) {
                    status="Arrête les commentaires en cours avant de changer de Track.";
                    return;
                }
                if (!hasEffectPermissions()) { status="Autorisation Android de superposition ou MEDIA indisponible."; return; }
                var requested = new PublicCatalogueCandidate.Binding(choice,identity.getString("deviceId"),identity.getString("generation"),System.currentTimeMillis());
                JSONObject admitted = manualClient.json("device-selection",new JSONObject().put("commandId",requested.command));
                var binding = new PublicCatalogueCandidate.Binding(admitted,requested.device,requested.generation,System.currentTimeMillis());
                if (!requested.same(binding)) throw new IllegalStateException("PUBLIC_SELECTION_MISMATCH");
                status="Téléchargement et vérification TXT/AUDIO…";
                var source = new PublicMultimediaCache(context,binding.generation,acquisition);
                var ready = "requested".equals(admitted.getString("state"))
                        ? source.download(manualClient,binding,this::sessionBusy,historical,progress)
                        : source.confirmInstalled(binding,historical);
                if(ready == null) throw new IllegalStateException("PUBLIC_SELECTION_UNAVAILABLE");
                observeAcquired(ready);
                available=true;
                viewerPreferences.initialize(null);
                boolean downloaded="requested".equals(admitted.getString("state"));
                android.util.Log.i("SceneVibePublic",downloaded?"event=PUBLIC_CACHE_RECEIPT_CONFIRMED":"event=PUBLIC_LOCAL_CACHE_VERIFIED");
                String cacheState=downloaded?"Track téléchargée · disponible localement":"Track disponible localement";
                try { reportActivation(cacheState,playAcquired(ready,true,epoch)); }
                catch (Exception unavailable) { reportActivation(cacheState,"PUBLIC_ACTIVATION_UNAVAILABLE"); }
            } catch (Exception unavailable) {
                logDownloadFailure(true,unavailable);
                status="Envoi indisponible · actualise la boîte et réessaie.";
            }
            finally {
                if(progress!=null)progress.finish(available);
                main.post(completed);
            }
        });
    }

    /** Rouvre le fichier et la preuve depuis le worker sans déclencher son slot réseau. */
    void resumeLocalAcquisition() {
        if(BuildConfig.STABILIZATION_005A) {
            resumeLocalAcquisition(null,TvFirst009TextServiceOwner.manualChoiceEpoch(),()->{});
            return;
        }
        restoreOnly(true);
    }

    /** Rejoue exclusivement la ligne vérifiée choisie sur cette TV et publie le résultat observable. */
    void resumeLocalAcquisition(String command,long epoch,Runnable completed) {
        if(acquisition==null || closed) return;
        worker.execute(()->{
            try {restoreLocalAcquisition(true,command,epoch);}
            catch(Exception unavailable){
                logDownloadFailure(true,unavailable);
                status="Track locale indisponible · vérifie la Track et réessaie.";
            }
            finally {main.post(completed);}
        });
    }

    /** Restaure aussi au démarrage avant tout événement de distribution. */
    void restoreOnly(boolean explicit) {
        if (acquisition==null || closed) return;
        worker.execute(()->{
            try { restoreLocalAcquisition(explicit); }
            catch (Exception unavailable) { qualificationTrace("public-acquisition-local-start-refused"); }
        });
    }

    /** Le succès d'un rattrapage ne fractionne pas la preuve de restitution locale. */
    private void observeAcquired(PublicMultimediaCache.Prepared ready) {
        if (!acquisition.selected(ready)) return;
        cachedEntry=new PublicLibraryEntry(ready.binding.command,ready.track.title(),ready.track.revision,
                PublicLibraryEntry.State.VERIFIED,Long.MAX_VALUE,ready.track.publicLibraryDetails());
        publishLibrary();
    }

    /** Retire la carte de l'ancien cache quand une autre autorité a confirmé son remplacement. */
    void dropSupersededLocalTrack() {
        worker.execute(() -> {
            cachedEntry = null;
            publishLibrary();
        });
    }

    /** Démarre le suivi du grant existant ou affiche automatiquement un seul code temporaire. */
    void start(){
        qualificationTrace("worker-start");
        if(BuildConfig.PUBLIC_VIEWER_001)worker.execute(this::tickViewer);
        else worker.scheduleWithFixedDelay(this::tick,0,1500,TimeUnit.MILLISECONDS);
    }
    /** Inscrit les cycles Cloud sur le Looper du service et exécute le réseau sur le worker. */
    void start(TvCloudPollScheduler scheduler) { start(scheduler, false); }

    /** Le pilote garde les contrôles en restitution et attend un signal pour la découverte. */
    void start(TvCloudPollScheduler scheduler, boolean events) { start(scheduler,events,true); }

    /** Peut démarrer le service pour une restitution seule, sans rattrapage initial. */
    void start(TvCloudPollScheduler scheduler, boolean events, boolean discoverAtStart) {
        if (scheduler == null) { start(); return; }
        if (scheduledPoll != null) return;
        gate = scheduler.gate();
        client.useGate(gate);
        manualClient.useGate(gate);
        eventDiscovery = events || acquisition!=null;
        scheduledPoll = scheduler.registerRequested((requested, complete) -> {
            if (closed) { complete.accept(TvCloudPollingPolicy.IDLE_MS); return; }
            try {
                worker.execute(() -> {
                    try { tick(!eventDiscovery || requested || followUp || deliveryPending || retryDiscovery); }
                    finally {
                        long delay = coordinatedDelay();
                        main.post(() -> complete.accept(delay));
                    }
                });
            } catch (java.util.concurrent.RejectedExecutionException stopped) {
                complete.accept(TvCloudPollingPolicy.IDLE_MS);
            }
        },discoverAtStart);
    }

    /** Déclenche la récupération HTTPS existante après un indice. */
    void requestDiscovery() { if (scheduledPoll != null) scheduledPoll.requestNow(); }

    /** Consomme une boîte déjà authentifiée et réserve les autres appels aux opérations de livraison. */
    void offerEventInbox(JSONObject inbox) {
        if (closed || inbox.optJSONArray("commands") == null || inbox.optJSONArray("commands").length() == 0) return;
        eventInbox.set(inbox);
        requestDiscovery();
    }

    /** Distingue réception active, code, suivi et repos sans changer la durée des grants. */
    private long coordinatedDelay() {
        if (acquisition!=null && failedPolls>0 && !retryDiscovery && code.isEmpty()) return TvCloudPollScheduler.WAIT_FOR_EVENT;
        if (failedPolls > 0 && (!eventDiscovery || failedPolls < TvCloudPollingPolicy.MAX_FAILURES || acquisition==null && prepared != null))
            return TvCloudPollingPolicy.retryDelay(failedPolls);
        if (!code.isEmpty()) return 1_500L;
        if (followUp) return TvCloudPollingPolicy.PROGRESS_MS;
        if (deliveryPending || (acquisition==null && (activeReference || eventDiscovery && prepared != null))) return TvCloudPollingPolicy.ACTIVE_MS;
        if (eventDiscovery) return TvCloudPollScheduler.WAIT_FOR_EVENT;
        return TvCloudPollingPolicy.IDLE_MS;
    }

    /** Réserve les polls courts au code et à la fin d'une préparation. */
    private void tickViewer(){
        tick();
        if(closed)return;
        long delay=failedPolls>0?Math.min(120000L,10000L*(1L<<Math.min(failedPolls,4)))
                :!code.isEmpty()?1500L:followUp?3000L:10000L;
        try{worker.schedule(this::tickViewer,delay,TimeUnit.MILLISECONDS);}
        catch(java.util.concurrent.RejectedExecutionException stopped){if(!closed)throw stopped;}
    }
    /** Indique à l’écran si la TV peut autoriser un autre navigateur, sans consulter le réseau. */
    boolean canAddBrowser(){
        if (!BuildConfig.PUBLIC_VIEWER_001 || historical || closed || !gate.permitsNetwork() || !code.isEmpty()) return false;
        if (BuildConfig.PROTOTYPE_005) return state.read("identity") != null;
        return !revoked && grantDeadline>SystemClock.elapsedRealtime();
    }
    /** Lance un challenge explicite sur le worker propriétaire, en gardant la réception active. */
    void requestBrowserPairing(){
        if(closed)return;
        try{worker.execute(() -> {
            openBrowserChallenge();
            if (scheduledPoll != null) main.post(scheduledPoll::requestNow);
        });}
        catch(java.util.concurrent.RejectedExecutionException stopped){if(!closed)throw stopped;}
    }
    /** Le secret éphémère demeure en mémoire du worker et ne rejoint jamais l’écran. */
    private void openBrowserChallenge(){
        if(!canAddBrowser())return;
        try{
            byte[] entropy=new byte[32];
            new java.security.SecureRandom().nextBytes(entropy);
            String challengeId=java.util.UUID.randomUUID().toString();
            JSONObject request=new JSONObject().put("profile",TvFirst008Wire.PROFILE)
                    .put("mode","add-browser").put("challengeId",challengeId).put("installationId","tv008_"+challengeId)
                    .put("challengeSecret",java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(entropy));
            JSONObject displayed=client.browserChallenge(request);
            codeExpires=Instant.parse(displayed.getString("expiresAt")).toEpochMilli();
            browserChallenge=request;
            browserPairingStatus="Saisis ce code dans le navigateur à associer.";
            code=displayed.getString("userCode");
        }catch(Exception refused){browserPairingStatus="Code indisponible · réessaie « Associer un nouvel appareil ».";}
    }
    /** Contrôle l’expiration ou la consommation sans influer sur les commandes et le cache. */
    private void checkBrowserPairing(){
        if(browserChallenge==null)return;
        boolean expired=codeExpires<=System.currentTimeMillis();
        try{
            if(!expired && !client.browserClaimed(browserChallenge))return;
        }catch(Exception unavailable){return;}
        browserChallenge=null;
        code="";
        codeExpires=0;
        browserPairingStatus=expired?"Code expiré · demande un nouveau code.":"Nouvel appareil associé.";
    }
    /** Retourne uniquement le message de présentation de l’association supplémentaire. */
    String browserPairingStatus(){return browserPairingStatus;}

    /** Retourne un code d'affichage seulement ; aucun secret de possession n'atteint l'Activity. */
    String code(){return code;}
    /** Retourne l'expiration du code, distincte du grant et du cache. */
    long codeExpires(){return codeExpires;}
    /** Rend un état borné sans contenu, URL de stockage ou credential. */
    String status(){return status;}
    /** Expose les observations du worker sans accès au cache, au réseau ou au Keystore. */
    List<PublicLibraryEntry> library(){return library;}
    /** Les deux commandes locales restent accessibles même lorsque les commentaires sont arrêtés. */
    PublicViewerPreferences viewerPreferences(){return viewerPreferences;}
    /** Le banc peut déclencher un poll déterministe en gardant les vrais ports Android. */
    synchronized void pollOnce() throws Exception {step(true);}

    /** Exécute un seul cycle réseau ; une panne temporaire ne détruit ni association ni cache. */
    private void tick(){ tick(true); }

    /** Traite l’autorité et, sur demande, la découverte. */
    private synchronized void tick(boolean discover){
        if(closed)return;
        followUp=false;
        deliveryPending=false;
        try{step(discover);failedPolls=0;retryDiscovery=false;}
        catch(TvCloudGate.Suspended standby) { /* Admission resumes on the next native wake. */ }
        catch(Exception refused){
            failedPolls=Math.min(scheduledPoll==null?4:TvCloudPollingPolicy.MAX_FAILURES,failedPolls+1);
            retryDiscovery=eventDiscovery && discover && failedPolls<TvCloudPollingPolicy.MAX_FAILURES
                    && (acquisition==null || deliveryPending || armingDelivery);
            String reason=refused.getMessage();
            qualificationTrace("retry stage=" + qualificationStage.split(" ", 2)[0] + " count=" + failedPolls
                    + " exception=" + refused.getClass().getSimpleName()
                    + (reason != null && reason.matches("PUBLIC_[A-Z0-9_]+|REVOKED|[A-Z_]+_TIMEOUT") ? " code=" + reason : ""));
            if(reason!=null && (reason.contains("HTTP_401") || reason.contains("HTTP_403") || reason.equals("REVOKED"))){
                revoked=true;status="Association expirée ou révoquée.";
                if(acquisition==null && cachedEntry!=null)cachedEntry=cachedEntry.withState(PublicLibraryEntry.State.UNAVAILABLE,0);
                if(pendingEntry!=null)pendingEntry=pendingEntry.withState(PublicLibraryEntry.State.UNAVAILABLE,0);
            }else{
                status="Catalogue momentanément indisponible · cache conservé.";
                if(acquisition==null && cachedEntry!=null && cachedEntry.state==PublicLibraryEntry.State.VERIFIED)
                    cachedEntry=cachedEntry.withState(PublicLibraryEntry.State.CHECKING,0);
                libraryCheckedAt=-1L;
                if(pendingEntry!=null && pendingEntry.state==PublicLibraryEntry.State.DOWNLOADING)
                    pendingEntry=pendingEntry.withState(PublicLibraryEntry.State.CHECKING,0);
            }
            publishLibrary();
        }
    }

    /** Renouvelle uniquement un code encore non associé, jamais une seconde approbation. */
    private void pairing() throws Exception {
        JSONObject pending=state.read("displayChallenge");
        if(pending!=null && Instant.parse(pending.getString("expiresAt")).toEpochMilli()<=System.currentTimeMillis()){
            state.write("challenge",null);state.write("displayChallenge",null);pending=null;
        }
        if(pending==null)pending=client.challenge();
        code=pending.getString("userCode");codeExpires=Instant.parse(pending.getString("expiresAt")).toEpochMilli();status="Saisis ce code depuis le catalogue sur ton téléphone ou PC.";
        if(client.finishChallenge()){
            if(viewerPreferences!=null)viewerPreferences.initialize(null);
            code="";codeExpires=0;followUp=true;status="Télévision associée · sans compte.";
        }
    }

    /** Espace la lecture du bail sans retirer l'autorisation de chaque poll côté serveur. */
    private void refreshAssociation(JSONObject identity) throws Exception {
        String device = identity.getString("deviceId"), generation = identity.getString("generation");
        long now = SystemClock.elapsedRealtime(), wake = gate.wakeCount();
        if (scheduledPoll != null && !revoked && failedPolls == 0
                && !TvCloudPollingPolicy.recheckAssociation(now, associationCheckedAt, grantDeadline,
                    device.equals(associationDevice) && generation.equals(associationGeneration), wake == associationWake)) return;
        qualificationTrace("association-request");
        JSONObject association=client.json("association",new JSONObject());
        qualificationTrace("association-response");
        if(!identity.getString("deviceId").equals(association.optString("deviceId")) || !identity.getString("generation").equals(association.optString("generation")))throw new IllegalArgumentException("PUBLIC_ASSOCIATION_MISMATCH");
        long remaining=Instant.parse(association.getString("consentExpiresAt")).toEpochMilli()-System.currentTimeMillis();
        if(remaining<=0)throw new IllegalArgumentException("REVOKED");
        grantDeadline=SystemClock.elapsedRealtime()+remaining;revoked=false;
        associationCheckedAt=SystemClock.elapsedRealtime();
        associationDevice=device;
        associationGeneration=generation;
        associationWake=wake;
    }

    /** Revalide automatiquement possession et génération avant de traiter les commandes publiques. */
    private void step(boolean discover) throws Exception {
        if(closed)return;
        if (acquisition!=null && !localRestored) {
            localRestored=true;
            try { restoreLocalAcquisition(false); }
            catch (Exception invalidLocal) { qualificationTrace("public-acquisition-restore-refused"); }
        }
        if (acquisition!=null && !discover) return;
        qualificationTrace("identity");
        JSONObject identity=client.identity();
        if(identity==null){
            if (acquisition==null) cachedEntry=null;
            pendingEntry=null;publishLibrary();
            if(!historical && !BuildConfig.PROTOTYPE_005 && (acquisition==null || pairingRequested))pairing();
            else if (historical) {revoked=true;status="Association historique indisponible.";}
            else status="Télévision non associée.";
            return;
        }
        if (BuildConfig.MANUAL_INBOX_004C) {
            pairingRequested=false;
            checkBrowserPairing();
            return;
        }
        pairingRequested=false;
        refreshAssociation(identity);
        checkBrowserPairing();
        if(viewerPreferences!=null)viewerPreferences.initialize(historical
                ?identityState(context).read("publicPreferences"):commandMetadata.read("publicPreferences"));
        String generation=identity.getString("generation");
        boolean restored=false;
        if(cacheGeneration!=null && !generation.equals(cacheGeneration)){
            if(acquisition==null && reference!=null)reference.invalidate();
            reference=null;cache=null;prepared=null;
            if (acquisition==null) cachedEntry=null;
            pendingEntry=null;publishLibrary();
        }
        if(cache==null){
            qualificationTrace("cache-reopen");
            cache=new PublicMultimediaCache(context,generation,acquisition);cacheGeneration=generation;
            try { prepared=cache.read(); }
            catch (Exception invalidCache) {
                if (acquisition==null) throw invalidCache;
                prepared=null;
            }
            restored=prepared!=null;
        }
        if(prepared!=null && !cache.matches(prepared.binding)){
            if(acquisition==null)invalidateReference();
            else reference=null;
            prepared=null;if(acquisition==null)cachedEntry=null;publishLibrary();
        }
        activeReference=reference!=null && (scheduledPoll==null ||
                onMain(() -> reference.prepared.binding.command.equals(TvFirst009TextServiceOwner.publicCommand())));
        boolean validateForPlayback=activeReference && reference.viewerPreferences!=null;
        // Le cache inactif est contrôlé sans doubler les contrôles de lecture déjà planifiés.
        boolean validateForLibrary=viewerPreferences!=null && (libraryCheckedAt<0
                || SystemClock.elapsedRealtime()-libraryCheckedAt>=LIBRARY_RECHECK_MS);
        boolean validateBeforePoll=acquisition==null && (restored || validateForPlayback || validateForLibrary);
        if(prepared!=null && validateBeforePoll){
            if(historical && prepared.binding.expires<=System.currentTimeMillis()){
                observeCache(prepared,PublicLibraryEntry.State.UNAVAILABLE);
                invalidateReference();
                prepared=null;
            }else{
                try{
                    qualificationTrace("cache-validate");
                    validateCached(prepared);
                    if(restored){
                        qualificationTrace("restore-preferences");
                        restorePreferences();
                    }
                }
                catch(Exception refused){
                    if(!cacheRefused(refused))throw refused;
                    invalidateReference();
                    prepared=null;
                }
            }
        }
        if(reference!=null && acquisition==null)reference.renewed(effectDeadline(reference.prepared.binding));
        if (!discover) return;
        qualificationTrace("poll-request");
        JSONObject grouped=eventInbox.getAndSet(null);
        JSONObject polled=grouped==null?client.json("poll",new JSONObject()):grouped;
        qualificationTrace("poll-response");
        JSONArray commands=polled.getJSONArray("commands");
        JSONObject command=null;
        for(int i=commands.length()-1;i>=0;i--)if(!"failed".equals(commands.getJSONObject(i).optString("state"))){command=commands.getJSONObject(i);break;}
        if(command==null){
            pendingEntry=null;publishLibrary();
            if(prepared==null)status="Télévision associée · choisis une Track depuis le catalogue.";
            else if (acquisition==null)restorePreferences();
            armingDelivery=false;
            return;
        }
        deliveryPending=!"armed".equals(command.optString("state")) && !"cached".equals(command.optString("state"));
        PublicCatalogueCandidate.Binding binding=new PublicCatalogueCandidate.Binding(command,identity.getString("deviceId"),identity.getString("generation"),System.currentTimeMillis());
        qualificationTrace("selected " + binding.command);
        boolean supportsWait=polled.optBoolean("mediaWaitSupported",false);
        boolean automatic=viewerPreferences!=null && automaticCommand(polled.optJSONArray("automaticCommandIds"),binding.command);
        if(automatic && !hasEffectPermissions()){
            status="Autorisation Android de superposition ou MEDIA indisponible.";
            pendingEntry=null;publishLibrary();
            client.receipt(binding,"failed");
            return;
        }
        if("requested".equals(command.getString("state"))){
            boolean busy=onMain(()->TvFirst009TextServiceOwner.controlBusy());
            if(busy && (historical || BuildConfig.PUBLIC_HISTORICAL_VIEWER_001C || supportsWait && automatic)){
                String[] reason={""};
                onMain(()->{
                    if(!TvFirst009TextServiceOwner.controlBusy())return false;
                    String publicCommand=TvFirst009TextServiceOwner.publicCommand();
                    if(publicCommand!=null && TvFirst009TextServiceOwner.publicMayYield() && prefer(binding.command)){
                        TvFirst009TextServiceOwner.requestStop(context);
                        return true;
                    }
                    reason[0]=publicCommand==null?"private-media":"public-media";
                    return false;
                });
                if(!reason[0].isEmpty())reportWait(binding,reason[0],supportsWait && automatic);
                return;
            }
            if(busy && (prepared==null || prepared.binding.track.equals(binding.track))){
                if(onMain(TvFirst009TextServiceOwner::publicMediaEnded)){
                    onMain(()->{TvFirst009TextServiceOwner.requestStop(context);return true;});reference=null;
                }
                observePending(binding,PublicLibraryEntry.State.WAITING);
                status="Nouvelle révision en attente · lecture actuelle conservée.";return;
            }
            if(busy){
                if(!onMain(()->{if(TvFirst009TextServiceOwner.publicCommand()!=null){TvFirst009TextServiceOwner.requestStop(context);return true;}return false;})){
                    observePending(binding,PublicLibraryEntry.State.WAITING);
                    status="Track publique en attente · session privée conservée.";return;
                }
                reference=null;return;
            }
            reportedWait="";
            if((historical || BuildConfig.PUBLIC_HISTORICAL_VIEWER_001C) && !prefer(binding.command))return;
            qualificationTrace("download-start " + binding.command);
            status="Téléchargement et vérification TEXT/AUDIO…";
            observePending(binding,PublicLibraryEntry.State.DOWNLOADING);
            try{
                if(acquisition==null && automatic && cache.matches(binding)){
                    prepared=cache.read();validateCached(prepared);client.receipt(binding,"cached");
                }else prepared=cache.download(client,binding,this::sessionBusy,historical);
                qualificationTrace("cache-receipt " + binding.command);
                pendingEntry=null;
                if(acquisition==null)observeCache(prepared,PublicLibraryEntry.State.VERIFIED);
                else observeAcquired(prepared);
                armingDelivery=true;
                reference=null;
                followUp=true;status="Track téléchargée et vérifiée.";
            }catch(Exception refused){
                if(automatic && supportsWait && "PUBLIC_ACTIVE_SESSION".equals(refused.getMessage())){
                    String[] waitReason={null};
                    onMain(()->{
                        if(!TvFirst009TextServiceOwner.controlBusy())return false;
                        waitReason[0]=TvFirst009TextServiceOwner.publicCommand()==null?"private-media":"public-media";
                        return true;
                    });
                    if(waitReason[0]!=null){
                        reportWait(binding,waitReason[0],true);
                        return;
                    }
                }
                logDownloadFailure(false,refused);
                if(cacheRefused(refused))observePending(binding,PublicLibraryEntry.State.UNAVAILABLE);
                // Un ensemble installé peut déjà avoir un reçu Cloud dont la réponse s'est perdue.
                if(!automatic && (acquisition==null || !cache.matches(binding)))
                    try{client.receipt(binding,"failed");}catch(Exception ignored){/* A revoked grant cannot acknowledge even failure. */}
                throw refused;
            }
            return;
        }
        if(acquisition!=null && (prepared==null || !binding.same(prepared.binding) || !acquisition.selected(prepared))){
            // Récupère un reçu Cloud réellement confirmé dont la réponse avait été perdue.
            if(!"cached".equals(command.getString("state")) && !"armed".equals(command.getString("state")))return;
            if(!cache.matches(binding))return;
            prepared=cache.confirmInstalled(binding,historical);
            observeAcquired(prepared);
            armingDelivery="cached".equals(command.getString("state"));
        }
        if(prepared==null || !binding.same(prepared.binding))return;
        if(acquisition!=null && "armed".equals(command.getString("state")) && !armingDelivery)return;
        if((historical || supportsWait) && automatic && "cached".equals(command.getString("state"))){
            String[] reason={""};
            if(onMain(()->{
                String active=TvFirst009TextServiceOwner.publicCommand();
                if(!TvFirst009TextServiceOwner.controlBusy() || binding.command.equals(active))return false;
                reason[0]=active==null?"private-media":"public-media";
                return true;
            })){
                reportWait(binding,reason[0],supportsWait);
                return;
            }
        }
        pendingEntry=null;publishLibrary();
        if(acquisition==null && !validateBeforePoll && (reference==null || reference.viewerPreferences==null))validateCached(prepared);
        android.content.SharedPreferences playback=context.getSharedPreferences("public001d_playback",0);
        boolean stopped=binding.command.equals(playback.getString("stoppedCommand",""));
        if(stopped && "cached".equals(command.getString("state"))
                && (binding.version<0 || binding.version>playback.getLong("stoppedVersion",-1))){
            playback.edit().remove("stoppedCommand").remove("stoppedVersion").commit();stopped=false;
        }
        if(stopped){
            if("armed".equals(command.getString("state")) && (command.getBoolean("text") || command.getBoolean("audio"))){
                JSONObject preferences=new JSONObject().put("commandId",binding.command).put("text",false).put("audio",false);
                if(binding.version>=0)preferences.put("expectedVersion",binding.version);
                client.json("device-preferences",preferences);
            }
            if(!automatic)commandMetadata.write("publicPreferences",new JSONObject().put("commandId",binding.command).put("text",false).put("audio",false));
            status="Commentaires arrêtés · réactivation disponible depuis le catalogue.";return;
        }
        if(automatic){
            applyAutomatic(command,binding);
            return;
        }
        boolean text=command.getBoolean("text"),audio=command.getBoolean("audio");
        if("armed".equals(command.getString("state"))){
            boolean[] local={text,audio};boolean publicLive=onMain(()->{
                if(!binding.command.equals(TvFirst009TextServiceOwner.publicCommand()))return false;
                local[0]=TvFirst009TextServiceOwner.multimediaTextEnabled();local[1]=TvFirst009TextServiceOwner.multimediaAudioEnabled();return true;
            });
            if(publicLive && (local[0]!=text || local[1]!=audio)){
                JSONObject preferences=new JSONObject().put("commandId",binding.command).put("text",local[0]).put("audio",local[1]);
                if(binding.version>=0)preferences.put("expectedVersion",binding.version);
                client.json("device-preferences",preferences);
                text=local[0];audio=local[1];
            }
        }
        if(apply(text,audio,binding.version,false)){
            commandMetadata.write("publicPreferences",new JSONObject().put("commandId",binding.command).put("text",text).put("audio",audio));
            if(!"armed".equals(command.getString("state")))client.receipt(binding,"armed");
            armingDelivery=false;
            status="Réglages appliqués · TEXT "+(text?"ON":"OFF")+" · AUDIO "+(audio?"ON":"OFF");
        }
    }

    /** Conserve le motif local et transmet au plus un reçu par version de commande et motif. */
    private void reportWait(PublicCatalogueCandidate.Binding binding,String reason,boolean supported) throws Exception {
        status="private-media".equals(reason)?"Track publique en attente · session privée conservée."
                :"Track publique en attente · lecture publique en cours.";
        observePending(binding,PublicLibraryEntry.State.WAITING);
        String key=binding.command+":"+binding.version+":"+reason;
        if(supported && !key.equals(reportedWait)){
            client.mediaWait(binding,reason);
            reportedWait=key;
        }
    }

    /** L'indication du mode reste en dehors du JSON fermé de la commande v1. */
    private boolean automaticCommand(JSONArray ids,String command){
        if(ids==null)return false;
        for(int i=0;i<ids.length();i++)if(command.equals(ids.optString(i)))return true;
        return false;
    }

    /** L'activation automatique respecte les accès réellement accordés par Android. */
    private boolean hasEffectPermissions(){
        return android.provider.Settings.canDrawOverlays(context) && NotificationAccess.isGranted(context);
    }

    /** Retire la référence en mémoire quand le cache ne permet plus la restitution. */
    private void invalidateReference() {
        if(reference!=null)reference.invalidate();
        reference=null;
    }

    /** Réutilise le contrôle existant de publication, génération et empreinte. */
    private void validateCached(PublicMultimediaCache.Prepared value) throws Exception {
        try {
            client.validate(value.binding);
            observeCache(value,PublicLibraryEntry.State.VERIFIED);
        } catch(TvCloudGate.Suspended standby) {
            throw standby;
        } catch(Exception refused) {
            observeCache(value,cacheRefused(refused)?PublicLibraryEntry.State.UNAVAILABLE:PublicLibraryEntry.State.CHECKING);
            throw refused;
        }
    }

    /** Reconnaît le refus du cache sans confondre une coupure réseau avec un retrait. */
    private static boolean cacheRefused(Exception refused) {
        return "PUBLIC_HTTP_404".equals(refused.getMessage()) || "PUBLIC_HTTP_409".equals(refused.getMessage())
                || "PUBLIC_CACHE_AUTHORITY_REFUSED".equals(refused.getMessage());
    }

    /** Projette le pointeur complet revalidé sans ajouter de lecture Cloud ni de stockage. */
    private void observeCache(PublicMultimediaCache.Prepared value,PublicLibraryEntry.State observed) {
        long now=SystemClock.elapsedRealtime();
        if(observed==PublicLibraryEntry.State.VERIFIED)libraryCheckedAt=now;
        cachedEntry=new PublicLibraryEntry(value.binding.command,value.track.title(),value.track.revision,
                observed,Math.min(effectDeadline(value.binding),now+LIBRARY_OBSERVATION_MS),value.track.publicLibraryDetails());
        publishLibrary();
    }

    /** Une commande n'a de titre éditorial qu'une fois son paquet relu et vérifié. */
    private void observePending(PublicCatalogueCandidate.Binding binding,PublicLibraryEntry.State observed) {
        long deadline=Math.min(grantDeadline,SystemClock.elapsedRealtime()+Math.max(0,binding.expires-System.currentTimeMillis()));
        pendingEntry=cachedEntry!=null && binding.command.equals(cachedEntry.command)
                ?cachedEntry.withState(observed,deadline):new PublicLibraryEntry(binding.command,"",0,observed,deadline);
        publishLibrary();
    }

    /** Envoie un instantané immuable. Un différé du cache courant s'affiche sur sa seule ligne. */
    private void publishLibrary() {
        if(pendingEntry==null){
            library=cachedEntry==null?Collections.emptyList():Collections.singletonList(cachedEntry);
        }else if(cachedEntry==null || pendingEntry.command.equals(cachedEntry.command)){
            library=Collections.singletonList(pendingEntry);
        }else{
            library=Collections.unmodifiableList(Arrays.asList(cachedEntry,pendingEntry));
        }
    }

    /** Arme avec les choix TV réels puis renvoie le reçu, ou synchronise leur changement. */
    private void applyAutomatic(JSONObject command,PublicCatalogueCandidate.Binding binding) throws Exception {
        boolean text=viewerPreferences.text(),audio=viewerPreferences.audio();
        if(!apply(text,audio,binding.version,true))return;
        if("armed".equals(command.getString("state"))){
            if(text!=command.getBoolean("text") || audio!=command.getBoolean("audio")){
                JSONObject update=new JSONObject().put("commandId",binding.command).put("text",text).put("audio",audio);
                if(binding.version>=0)update.put("expectedVersion",binding.version);
                client.json("device-preferences",update);
            }
        }else {
            client.receipt(binding,"armed",text,audio);
            qualificationTrace("armed-receipt " + binding.command);
        }
        JSONObject saved=commandMetadata.read("publicPreferences");
        if(saved==null || !binding.command.equals(saved.optString("commandId"))
                || !saved.optBoolean("viewer",false) || text!=saved.optBoolean("text") || audio!=saved.optBoolean("audio"))
            commandMetadata.write("publicPreferences",new JSONObject().put("commandId",binding.command).put("viewer",true).put("text",text).put("audio",audio));
        armingDelivery=false;
        status="Track prête · TEXT "+(text?"ON":"OFF")+" · AUDIO "+(audio?"ON":"OFF");
    }

    /** Recontrôle aussi les sessions démarrées pendant le téléchargement ; une UI indisponible ferme le commit. */
    private boolean sessionBusy(){
        if(closed)return true;
        try{return onMain(TvFirst009TextServiceOwner::controlBusy);}catch(Exception unavailable){return true;}
    }

    /** Relit des préférences déjà choisies sur le Web, sans demander d'autorisation après redémarrage. */
    private void restorePreferences() throws Exception {
        JSONObject preferences=commandMetadata.read("publicPreferences");
        if(prepared.binding.command.equals(context.getSharedPreferences("public001d_playback",0).getString("stoppedCommand","")))return;
        if(preferences!=null && prepared.binding.command.equals(preferences.optString("commandId"))){
            boolean automatic=viewerPreferences!=null && preferences.optBoolean("viewer",false);
            apply(automatic?viewerPreferences.text():preferences.getBoolean("text"),
                    automatic?viewerPreferences.audio():preferences.getBoolean("audio"),prepared.binding.version,automatic);
        }
    }

    /** Mémorise le dernier nouvel envoi pour éviter qu'un autre transport ne réarme un ancien reçu. */
    private boolean prefer(String command){
        return context.getSharedPreferences("public001d_playback",Context.MODE_PRIVATE).edit()
                .putString("preferredCommand",command).commit();
    }

    /** L'échéance de la commande historique borne les effets, indépendamment du grant. */
    private long effectDeadline(PublicCatalogueCandidate.Binding binding){
        if(!historical)return grantDeadline;
        return Math.min(grantDeadline,SystemClock.elapsedRealtime()+Math.max(0,binding.expires-System.currentTimeMillis()));
    }

    /** Applique sur le propriétaire UI réel ; le reçu attend l'état natif effectivement pris en compte. */
    private boolean apply(boolean text,boolean audio,long version,boolean automatic) throws Exception {
        if(acquisition!=null && !acquisition.selected(prepared))return false;
        if(reference==null || !reference.prepared.binding.same(prepared.binding))reference=acquisition!=null
                ?new PublicRuntimeReference(prepared,automatic?viewerPreferences:null,acquisition)
                :new PublicRuntimeReference(prepared,cache,state,effectDeadline(prepared.binding),
                        ()->!closed && !revoked,automatic?viewerPreferences:null);
        return onMain(()->{
            android.content.SharedPreferences playback=context.getSharedPreferences("public001d_playback",0);
            if(prepared.binding.command.equals(playback.getString("stoppedCommand","")))return false;
            if(BuildConfig.PUBLIC_HISTORICAL_VIEWER_001C &&
                    !prepared.binding.command.equals(playback.getString("preferredCommand",prepared.binding.command)))return false;
            long observed=prepared.binding.command.equals(playback.getString("observedCommand",""))
                    ?Math.max(version,playback.getLong("observedVersion",-1)):version;
            if(!automatic || !prepared.binding.command.equals(playback.getString("observedCommand",""))
                    || observed!=playback.getLong("observedVersion",-1))
                playback.edit().putString("observedCommand",prepared.binding.command).putLong("observedVersion",observed).commit();
            String live=TvFirst009TextServiceOwner.publicCommand();
            if(TvFirst009TextServiceOwner.controlBusy() && !prepared.binding.command.equals(live)){status="Session actuelle conservée.";return false;}
            if(automatic && !hasEffectPermissions()){
                status="En attente des permissions Android nécessaires.";return false;
            }
            if(!text && !audio && live==null)return true;
            if(automatic)TvFirst009TextServiceOwner.applyViewerPreferences();
            else{
                TvFirst009TextServiceOwner.setMultimediaTextEnabled(text);
                TvFirst009TextServiceOwner.setMultimediaAudioEnabled(audio);
            }
            if(live==null){
                String decision=TvFirst009TextServiceOwner.requestPublicStartResult(context,reference,false);
                if(decision.isEmpty())followUp=true;
                else reportActivation("Track disponible localement",decision);
                return false;
            }
            return prepared.binding.command.equals(live) && TvFirst009TextServiceOwner.multimediaTextEnabled()==text && TvFirst009TextServiceOwner.multimediaAudioEnabled()==audio;
        });
    }

    /** Exécute une mutation bornée sur le vrai Looper, sans action tardive après timeout. */
    private boolean onMain(java.util.function.BooleanSupplier action) throws Exception {
        return callOnMain(action::getAsBoolean,false);
    }

    /** Transmet une valeur technique du Looper sans démarrer une action déjà expirée. */
    private <T> T callOnMain(java.util.function.Supplier<T> action,T fallback) throws Exception {
        if(Looper.myLooper()==Looper.getMainLooper())return action.get();
        CountDownLatch done=new CountDownLatch(1);
        var value=new java.util.concurrent.atomic.AtomicReference<>(fallback);
        var failure=new java.util.concurrent.atomic.AtomicReference<RuntimeException>();
        var live=new java.util.concurrent.atomic.AtomicBoolean(true);
        main.post(()->{try{if(live.get() && !closed)value.set(action.get());}
            catch(RuntimeException refused){failure.set(refused);}
            finally{done.countDown();}});
        if(!done.await(5,TimeUnit.SECONDS)){live.set(false);throw new IllegalStateException("PUBLIC_UI_TIMEOUT");}
        if(failure.get()!=null)throw failure.get();
        return value.get();
    }
    /** Invalide les callbacks de ce seul propriétaire, en laissant tous les fichiers de cache. */
    @Override public void close(){closed=true;worker.shutdownNow();}
}
