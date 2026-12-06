package com.scenevibe.tvcompanionpoc;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import java.io.FileDescriptor;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Propriétaire persistant des commandes publiques après fermeture de l'Activity.
 * En v40, le même service héberge aussi le récepteur privé Q2 indépendant.
 * Notification passive et même permission FGS déjà présente ; aucun lecteur
 * tiers n'est lancé, pausé ou contrôlé. Le renderer reste OverlayService v31.
 */
public final class PublicCompanionService extends Service {
    private static final String MANUAL_LIBRARY = "com.scenevibe.tvcompanionpoc.MANUAL_LIBRARY";
    private static final String MANUAL_INBOX = "com.scenevibe.tvcompanionpoc.MANUAL_INBOX";
    private static final String LOCAL_TRACK_COMMAND = "scenevibe.localTrackCommand";
    private static final String LOCAL_TRACK_EPOCH = "scenevibe.localTrackEpoch";
    private static PublicCompanionService manualService;
    private static List<ManualOffer> manualOffers = Collections.emptyList();
    private static String inboxStatus = "";
    private PublicCompanionOwner selecting;
    private static volatile PublicCompanionOwner current;

    /** Offre vérifiée de la boîte pour une seule autorité, sans URL de contenu ni credential. */
    record ManualOffer(TvEventChannel.Scope scope, String id, String title, JSONObject payload) {}

    /** Initialise le cache seul ou lit la boîte sur une demande explicite de l'interface. */
    static void openManualLibrary(Context context, boolean readInbox) {
        if (!BuildConfig.MANUAL_INBOX_004C) return;
        try {
            context.startForegroundService(new Intent(context, PublicCompanionService.class)
                    .setAction(readInbox ? MANUAL_INBOX : MANUAL_LIBRARY));
        } catch (RuntimeException unavailable) { inboxStatus = "SceneVibe indisponible."; }
    }

    /** Rend la boîte actuelle sans lire le réseau. */
    static List<ManualOffer> manualOffers() { return manualOffers; }

    /** Résume la dernière action explicite sans relancer de requête. */
    static String manualStatus() { return inboxStatus; }

    /** Sélectionne une offre affichée et attend son traitement par l'autorité d'origine. */
    static void chooseManual(ManualOffer offer) {
        if (manualService != null && manualService.selecting == null && manualOffers.contains(offer))
            manualService.selectOffer(offer);
    }

    /** Préserve la sélection active jusqu'à son arrêt demandé par le spectateur. */
    private void selectOffer(ManualOffer offer) {
        if (TvFirst009TextServiceOwner.controlBusy()) {
            inboxStatus = "Arrête les commentaires en cours avant de changer de Track.";
            return;
        }
        if (BuildConfig.STABILIZATION_005A && !TvFirst009TextServiceOwner.acceptsManualChoice(TvFirst009TextServiceOwner.manualChoiceEpoch())) return;
        TvFirst009TextServiceOwner.clearPublicHandoffFailure();
        if (offer.scope() == TvEventChannel.Scope.STUDIO) {
            if (studio != null) {
                if(!BuildConfig.STABILIZATION_005A) studio.chooseManual(offer.payload());
                else {
                    ManualTrackDownload005a progress=ManualTrackDownload005a.begin(offer.title());
                    if(progress==null)return;
                    inboxStatus="";
                    studio.chooseManual(offer.payload(),progress,ready->{
                        if(serviceDestroyed)return;
                        if(ready)removeManualOffer(offer);
                    });
                }
            }
            return;
        }
        PublicCompanionOwner receiver = offer.scope() == TvEventChannel.Scope.HISTORICAL ? historical : owner;
        if (receiver == null) return;
        ManualTrackDownload005a progress=BuildConfig.STABILIZATION_005A?ManualTrackDownload005a.begin(offer.title()):null;
        if (BuildConfig.STABILIZATION_005A && progress==null)return;
        selecting = receiver;
        inboxStatus = BuildConfig.STABILIZATION_005A?"":"Préparation de la Track…";
        receiver.chooseManual(offer.payload(),progress,TvFirst009TextServiceOwner.manualChoiceEpoch(), () -> {
            if (serviceDestroyed) return;
            selecting = null;
            inboxStatus = receiver.status();
            if (receiver.library().stream().anyMatch(entry -> entry.command.equals(offer.id())
                    && entry.state == PublicLibraryEntry.State.VERIFIED)) {
                PublicCompanionOwner previous = receiver == owner ? historical : owner;
                if (previous != null) previous.dropSupersededLocalTrack();
                removeManualOffer(offer);
            }
        });
    }

    /** Retire seulement l'offre dont le cache a été authentiquement confirmé. */
    private static void removeManualOffer(ManualOffer offer) {
        List<ManualOffer> remaining=new ArrayList<>(manualOffers);
        remaining.remove(offer);
        manualOffers=Collections.unmodifiableList(remaining);
    }
    private static volatile List<PublicCompanionOwner> libraryOwners=Collections.emptyList();
    private static volatile String failure="";
    private PublicCompanionOwner owner;
    private PublicCompanionOwner historical;
    private PublicLocalAcquisition acquisition;
    private static volatile StudioPrivateReceiver studio;
    static final String SHOW_STUDIO_PAIRING="com.scenevibe.tvcompanionpoc.SHOW_STUDIO_PAIRING";
    static final String SHOW_PUBLIC_PAIRING="com.scenevibe.tvcompanionpoc.SHOW_PUBLIC_PAIRING";
    private static final String RESUME_ACQUIRED="com.scenevibe.tvcompanionpoc.RESUME_ACQUIRED";
    private static PublicCompanionOwner ownedFixture;
    private static volatile PilotFixture eventFixture;
    private final Map<TvEventChannel.Scope, TvEventChannel> eventChannels = new EnumMap<>(TvEventChannel.Scope.class);
    private final Map<TvEventChannel.Scope, TvFirst008State> eventIdentities = new EnumMap<>(TvEventChannel.Scope.class);
    private final Map<TvEventChannel.Scope, JSONObject> eventBindings = new EnumMap<>(TvEventChannel.Scope.class);
    private final EnumSet<TvEventChannel.Scope> wakeScopes = EnumSet.noneOf(TvEventChannel.Scope.class);
    private final Handler eventMain = new Handler(Looper.getMainLooper());
    private final Runnable groupedWake = this::readEventInbox;
    private TvEventGateway004 gateway;
    private ExecutorService eventWorker;
    private boolean eventBusy;
    private long eventJitter = ThreadLocalRandom.current().nextLong(1_500L);
    private boolean serviceDestroyed;

    /** Composition de test en mémoire, jamais distribuée par Intent. */
    private static final class PilotFixture {
        final String endpoint;
        final Map<TvEventChannel.Scope, TvEventChannel.Ticket> tickets;

        /** Lie chaque ticket à une autorité indépendante. */
        PilotFixture(String endpoint, Map<TvEventChannel.Scope, TvEventChannel.Ticket> tickets) {
            this.endpoint = endpoint;
            Map<TvEventChannel.Scope, TvEventChannel.Ticket> copy = new EnumMap<>(TvEventChannel.Scope.class);
            copy.putAll(tickets);
            this.tickets = Collections.unmodifiableMap(copy);
        }
    }

    /** Active ou retire le mode événementiel dans le seul banc de qualification. */
    static void useEventFixture(String endpoint, Map<TvEventChannel.Scope, TvEventChannel.Ticket> tickets) {
        if (!BuildConfig.DEBUG || !BuildConfig.EVENT_DRIVEN_002_LOCAL || !BuildConfig.CLOUD_ORIGIN.isEmpty()
                || !BuildConfig.PUBLIC_VIEWER_ORIGIN.isEmpty() || !BuildConfig.STUDIO_PRIVATE_ORIGIN.isEmpty())
            throw new IllegalStateException("EVENT_PILOT_ISOLATED_FIXTURE_ONLY");
        eventFixture = endpoint == null ? null : new PilotFixture(endpoint, tickets);
    }
    /** Le banc utilise son seul réseau synthétique ; l'APK signé interdit cette substitution. */
    static void useOwnedFixture(PublicCompanionOwner fixture){
        if(!BuildConfig.DEBUG || !BuildConfig.PUBLIC_AUTONOMOUS_001B || !BuildConfig.CLOUD_ORIGIN.isEmpty())throw new IllegalStateException("OWNED_DEBUG_FIXTURE_ONLY");
        ownedFixture=fixture;
    }
    /** Banc isolé : remplace seulement la réponse de boîte, puis passe par les cartes et leurs vrais clics. */
    static void offerOwnedManualInboxFixture(JSONObject response){
        if(!BuildConfig.DEBUG || !BuildConfig.PUBLIC_ADMISSION_NATIVE_FIXTURE || !BuildConfig.MANUAL_INBOX_004C
                || !BuildConfig.CLOUD_ORIGIN.isEmpty() || ownedFixture==null || manualService==null
                || manualService.owner!=ownedFixture || Looper.myLooper()!=Looper.getMainLooper())
            throw new IllegalStateException("OWNED_DEBUG_INBOX_ONLY");
        manualOffers=Collections.unmodifiableList(manualService.collectOffers(Collections.singletonMap(TvEventChannel.Scope.VIEWER,response)));
    }
    /** Expose seulement le code et l'état d'affichage du propriétaire public. */
    static PublicCompanionOwner current(){return current;}
    /** Lit les deux récepteurs sans confondre leurs générations ou prendre leur possession. */
    static List<PublicLibraryEntry> library(){
        List<PublicLibraryEntry> entries=new ArrayList<>();
        for(PublicCompanionOwner receiver:libraryOwners)entries.addAll(receiver.library());
        return entries;
    }
    /** Retourne un échec borné si l'origine Cloud publique n'est pas configurée. */
    static String failure(){return failure;}
    /** Vérifie la présence locale sans lire le credential ni démarrer un écran. */
    static boolean hasHistoricalIdentity(android.content.Context context){
        return BuildConfig.PUBLIC_HISTORICAL_VIEWER_001C && new TvFirst008State(context).read("identity")!=null;
    }
    /** Reprend uniquement le service depuis le parcours historique déjà associé. */
    static void resumeHistorical(android.content.Context context){
        if(BuildConfig.MANUAL_INBOX_004C || !BuildConfig.PUBLIC_HISTORICAL_VIEWER_001C)return;
        try{
            if((hasHistoricalIdentity(context) || BuildConfig.PUBLIC_ACQUISITION_003 && PublicLocalAcquisition.canRestore(context))
                    && android.provider.Settings.canDrawOverlays(context)
                    && NotificationAccess.isGranted(context))
                context.startForegroundService(new Intent(context,PublicCompanionService.class));
        }catch(RuntimeException unavailable){
            android.util.Log.i("SceneVibePublic","HISTORICAL_RECEIVER_START_UNAVAILABLE");
        }
    }
    /** Démarre uniquement la restitution du dernier acquis depuis les réglages TV. */
    static void resumeAcquired(android.content.Context context) {
        if (!BuildConfig.PUBLIC_ACQUISITION_003) return;
        try {
            Intent request=new Intent(context,PublicCompanionService.class).setAction(RESUME_ACQUIRED);
            if(BuildConfig.STABILIZATION_005A)request.putExtra(LOCAL_TRACK_EPOCH,TvFirst009TextServiceOwner.manualChoiceEpoch());
            context.startForegroundService(request);
        } catch (RuntimeException unavailable) {
            android.util.Log.i("SceneVibePublic","PUBLIC_ACQUISITION_START_UNAVAILABLE");
        }
    }

    /** Arme une ligne précise après un clic explicite et transmet seulement une génération locale. */
    static void chooseAcquired(Context context,String command) {
        if(!BuildConfig.STABILIZATION_005A){resumeAcquired(context);return;}
        if(ManualTrackDownload005a.busy() || !TvFirst009TextServiceOwner.manualLocalChoiceAvailable()){
            inboxStatus="Une autre Track est active ou en préparation. Réessaie après sa désactivation.";
            return;
        }
        try {
            TvFirst009TextServiceOwner.clearPublicHandoffFailure();
            inboxStatus="";
            context.startForegroundService(new Intent(context,PublicCompanionService.class).setAction(RESUME_ACQUIRED)
                    .putExtra(LOCAL_TRACK_COMMAND,command).putExtra(LOCAL_TRACK_EPOCH,TvFirst009TextServiceOwner.manualChoiceEpoch()));
        } catch(RuntimeException refused) {inboxStatus="Sélection locale indisponible · réessaie.";}
    }

    /** Expose le repli local séparé des réglages d'association ou de cache. */
    static boolean eventChannelEnabled(android.content.Context context) {
        return !BuildConfig.MANUAL_INBOX_004C && !BuildConfig.EVENT_004_GATEWAY.isEmpty()
                && context.getSharedPreferences("scenevibe_event_004", 0).getBoolean("enabled", true);
    }

    /** Coupe ou rétablit la réception, sans revenir automatiquement au polling. */
    static void setEventChannelEnabled(android.content.Context context, boolean value) {
        if (BuildConfig.EVENT_004_GATEWAY.isEmpty()) return;
        if (context.getSharedPreferences("scenevibe_event_004", 0).edit().putBoolean("enabled", value).commit())
            context.startForegroundService(new Intent(context, PublicCompanionService.class));
    }

    /** Accède uniquement au récepteur Q2 de cette instance, sans lire de secret. */
    static StudioPrivateReceiver studio(){return studio;}

    /** Réveille le service existant seulement après sélection de Q2 ou quand sa TV est déjà associée. */
    static void resumeStudio(android.content.Context context,boolean pair) {
        if(BuildConfig.STUDIO_PRIVATE_ORIGIN.isEmpty())return;
        try {
            if(pair || StudioPrivateReceiver.hasIdentity(context)) {
                Intent action=new Intent(context,PublicCompanionService.class);
                if(pair)action.setAction(SHOW_STUDIO_PAIRING);
                context.startForegroundService(action);
            }
        }catch(RuntimeException unavailable){android.util.Log.i("SceneVibePublic","STUDIO_Q2_RECEIVER_START_UNAVAILABLE");}
    }

    private TvCloudPollScheduler polling;
    private TvCloudPowerMonitor power;
    private ConnectivityManager connectivity;
    private ConnectivityManager.NetworkCallback networkCallback;

    /** Installe un seul observateur local et un seul ordonnanceur pour le service. */
    private void startPowerMonitoring() {
        if (polling != null || !(BuildConfig.CLOUD_RESOURCE_001B || BuildConfig.PUBLIC_ACQUISITION_003 || BuildConfig.DEBUG && BuildConfig.EVENT_DRIVEN_002_LOCAL)) return;
        Handler main = new Handler(Looper.getMainLooper());
        polling = new TvCloudPollScheduler(new TvCloudPollScheduler.Loop() {
            /** L'horloge monotone reste cohérente après veille. */
            @Override public long now() { return SystemClock.elapsedRealtime(); }
            /** Réserve la prochaine échéance sur le Looper du service. */
            @Override public void post(Runnable task, long delay) { main.postDelayed(task, delay); }
            /** Retire une échéance sans affecter les autres tâches du service. */
            @Override public void remove(Runnable task) { main.removeCallbacks(task); }
        });
        power = new TvCloudPowerMonitor(this, main, standby -> {
            polling.setStandby(standby, BuildConfig.EVENT_004_GATEWAY.isEmpty());
            TvFirst009TextServiceOwner.manualPowerChanged(standby);
            if (BuildConfig.MANUAL_INBOX_004C) return;
            if (standby) {
                eventMain.removeCallbacks(groupedWake);
                wakeScopes.clear();
            }
            if (BuildConfig.EVENT_004_GATEWAY.isEmpty()) {
                for (TvEventChannel channel : eventChannels.values()) channel.powerChanged(standby);
            } else {
                eventJitter = standby ? 0 : ThreadLocalRandom.current().nextLong(1_500L);
                if (!standby && gateway != null) {
                    Map<TvEventChannel.Scope, TvFirst008State> states = new EnumMap<>(eventIdentities);
                    states.forEach(this::attachGatewayChannel);
                }
                for (TvEventChannel channel : eventChannels.values()) channel.powerChanged(standby, eventJitter);
            }
        });
    }

    /** Crée une connexion seulement pour une identité synthétique inscrite au banc. */
    private boolean attachEventChannel(TvEventChannel.Scope scope, TvFirst008State identity, Runnable discover) {
        if (BuildConfig.MANUAL_INBOX_004C) return true;
        if (!BuildConfig.EVENT_004_GATEWAY.isEmpty()) {
            if (eventChannelEnabled(this)) attachGatewayChannel(scope, identity);
            return true;
        }
        PilotFixture fixture = eventFixture;
        if (polling == null || fixture == null || eventChannels.containsKey(scope)) return eventChannels.containsKey(scope);
        TvEventChannel.Ticket ticket = fixture.tickets.get(scope);
        if (ticket == null) return false;
        TvEventChannel channel = new TvEventChannel(new Handler(Looper.getMainLooper()), polling.gate(), fixture.endpoint, ticket,
                () -> {
                    JSONObject currentIdentity = identity.read("identity");
                    return currentIdentity != null && ticket.deviceId.equals(currentIdentity.optString("deviceId"))
                            && ticket.generation.equals(currentIdentity.optString("generation"));
                }, discover);
        eventChannels.put(scope, channel);
        channel.powerChanged(!polling.gate().permitsNetwork());
        return true;
    }

    /** Provisionne le canal uniquement pour une identité déjà enregistrée dans son propre namespace. */
    private void attachGatewayChannel(TvEventChannel.Scope scope, TvFirst008State state) {
        if (polling == null) return;
        JSONObject previousBinding = eventBindings.get(scope);
        if (previousBinding != null && TvEventGateway004.unchanged(state, previousBinding)) return;
        TvEventChannel previous = eventChannels.remove(scope);
        if (previous != null) previous.close();
        eventIdentities.remove(scope);
        eventBindings.remove(scope);
        wakeScopes.remove(scope);
        JSONObject binding = state.read("identity");
        if (binding == null) return;
        if (gateway == null) {
            gateway = new TvEventGateway004(BuildConfig.EVENT_004_GATEWAY, polling.gate(),
                    new SecretStore.AndroidKeyStoreSecretStore(this));
            eventWorker = Executors.newSingleThreadExecutor();
            watchEventNetwork();
        }
        TvEventGateway004 currentGateway = gateway;
        eventIdentities.put(scope, state);
        eventBindings.put(scope, binding);
        TvEventChannel channel = new TvEventChannel(eventMain, polling.gate(), TvEventGateway004.BROKER,
                replace -> currentGateway.ticket(scope, state, binding, replace),
                () -> TvEventGateway004.unchanged(state, binding),
                null, () -> queueEventWake(scope));
        eventChannels.put(scope, channel);
        channel.powerChanged(!polling.gate().permitsNetwork(), eventJitter);
    }

    /** Réarme les canaux au retour du réseau et attend le marqueur d'abonnement avant tout accès Cloud. */
    private void watchEventNetwork() {
        connectivity = getSystemService(ConnectivityManager.class);
        if (connectivity == null) return;
        Network initial = connectivity.getActiveNetwork();
        networkCallback = new ConnectivityManager.NetworkCallback() {
            private Network last = initial;

            /** Un retour de réseau relance uniquement les canaux inactifs, sans polling. */
            @Override public void onAvailable(Network network) {
                if (network.equals(last)) return;
                last = network;
                eventMain.post(() -> {
                    if (gateway == null || !polling.gate().permitsNetwork()) return;
                    long delay = ThreadLocalRandom.current().nextLong(1_500L);
                    for (TvEventChannel channel : eventChannels.values()) channel.networkAvailable(delay);
                });
            }

            /** Permet de reconnaître le retour d'une interface qui vient de disparaître. */
            @Override public void onLost(Network network) {
                if (network.equals(last)) last = null;
            }
        };
        try { connectivity.registerDefaultNetworkCallback(networkCallback); }
        catch (RuntimeException unavailable) { networkCallback = null; }
    }

    /** Limite les indices ordinaires et les reconnexions à leur seule autorité. */
    private void queueEventWake(TvEventChannel.Scope scope) {
        if (gateway == null || !polling.gate().permitsNetwork() || serviceDestroyed) return;
        wakeScopes.add(scope);
        if (!eventBusy) {
            eventMain.removeCallbacks(groupedWake);
            eventMain.postDelayed(groupedWake, 100L);
        }
    }

    /** Réutilise les réponses groupées sans appeler à nouveau les routes individuelles de découverte. */
    private void readEventInbox() {
        if (eventBusy || gateway == null || !polling.gate().permitsNetwork() || wakeScopes.isEmpty()) return;
        TvEventGateway004 admittedGateway = gateway;
        Map<TvEventChannel.Scope, TvFirst008State> sources = new EnumMap<>(TvEventChannel.Scope.class);
        for (TvEventChannel.Scope scope : wakeScopes) sources.put(scope, eventIdentities.get(scope));
        wakeScopes.clear();
        eventBusy = true;
        eventWorker.execute(() -> {
            Map<TvEventChannel.Scope, JSONObject> result;
            try { result = admittedGateway.wake(sources); }
            catch (Exception unavailable) { result = Collections.emptyMap(); }
            Map<TvEventChannel.Scope, JSONObject> replies = result;
            eventMain.post(() -> {
                if (serviceDestroyed || gateway != admittedGateway) return;
                eventBusy = false;
                if (!polling.gate().permitsNetwork()) return;
                if (owner != null && replies.containsKey(TvEventChannel.Scope.VIEWER))
                    owner.offerEventInbox(replies.get(TvEventChannel.Scope.VIEWER));
                if (historical != null && replies.containsKey(TvEventChannel.Scope.HISTORICAL))
                    historical.offerEventInbox(replies.get(TvEventChannel.Scope.HISTORICAL));
                if (studio != null && replies.containsKey(TvEventChannel.Scope.STUDIO))
                    studio.offerEventInbox(replies.get(TvEventChannel.Scope.STUDIO));
                if (!wakeScopes.isEmpty()) eventMain.post(groupedWake);
            });
        });
    }

    /** Réunit une seule fois les identités locales, uniquement à l'ouverture ou à l'actualisation. */
    private void readManualInbox() {
        if (eventBusy || selecting != null || BuildConfig.STABILIZATION_005A && ManualTrackDownload005a.busy()) return;
        if (!polling.gate().permitsNetwork()) {
            inboxStatus = "Connexion indisponible · tu peux jouer une Track locale.";
            return;
        }
        Map<TvEventChannel.Scope, TvFirst008State> sources = new EnumMap<>(TvEventChannel.Scope.class);
        if (owner != null) sources.put(TvEventChannel.Scope.VIEWER, PublicCompanionOwner.identityState(this));
        if (!BuildConfig.PROTOTYPE_005 && historical != null)
            sources.put(TvEventChannel.Scope.HISTORICAL, new TvFirst008State(this));
        if (studio != null) sources.put(TvEventChannel.Scope.STUDIO, TvFirst008State.studioQ2(this));
        sources.values().removeIf(state -> state.read("identity") == null);
        if (sources.isEmpty()) {
            manualOffers = Collections.emptyList();
            inboxStatus = "Aucun envoi pour cette TV.";
            return;
        }
        if (gateway == null) {
            gateway = new TvEventGateway004(BuildConfig.EVENT_004_GATEWAY, polling.gate(),
                    new SecretStore.AndroidKeyStoreSecretStore(this));
            eventWorker = Executors.newSingleThreadExecutor();
        }
        TvEventGateway004 transport = gateway;
        eventBusy = true;
        inboxStatus = "Lecture des envois…";
        eventWorker.execute(() -> {
            Map<TvEventChannel.Scope, JSONObject> replies;
            try { replies = transport.inbox(sources); }
            catch (Exception unavailable) { replies = Collections.emptyMap(); }
            List<ManualOffer> result = collectOffers(replies);
            boolean complete = replies.size() == sources.size();
            eventMain.post(() -> {
                if (serviceDestroyed) return;
                eventBusy = false;
                manualOffers = Collections.unmodifiableList(result);
                inboxStatus = complete ? (result.isEmpty() ? "Aucun envoi en attente." : "")
                        : "Boîte partiellement indisponible · utilise Actualiser pour réessayer.";
            });
        });
    }

    /** Retient uniquement les cartes que leur autorité a authentifiées, avec leur commande exacte. */
    private List<ManualOffer> collectOffers(Map<TvEventChannel.Scope, JSONObject> replies) {
        List<ManualOffer> result = new ArrayList<>();
        replies.forEach((scope, body) -> {
            if (scope == TvEventChannel.Scope.STUDIO) {
                try {
                    StudioPrivateCommand command = new StudioPrivateCommand(body);
                    if (command.id != null && !command.cacheConfirmed)
                        result.add(new ManualOffer(scope, command.id, command.title, body));
                } catch (Exception invalid) { /* Refus de la carte. */ }
                return;
            }
            JSONArray items = body.optJSONArray("items");
            if (items == null) return;
            for (int index = 0; index < Math.min(items.length(), 25); index++) {
                JSONObject item = items.optJSONObject(index);
                JSONObject command = item == null ? null : item.optJSONObject("command");
                if (command == null || !"requested".equals(command.optString("state"))) continue;
                try {
                    String id = MultimediaDeliveryProfile.identifier(command.get("commandId"));
                    String title = item.optString("title").trim();
                    if (!title.isEmpty() && title.length() <= 500) result.add(new ManualOffer(scope, id, title, command));
                } catch (Exception invalid) { /* Refus de la carte. */ }
            }
        });
        return result;
    }

    /** Annule les canaux et lectures en cours sans toucher à la lecture locale. */
    private void closeEventTransports() {
        for (TvEventChannel channel : eventChannels.values()) channel.close();
        eventChannels.clear();
        eventIdentities.clear();
        eventBindings.clear();
        if (connectivity != null && networkCallback != null) connectivity.unregisterNetworkCallback(networkCallback);
        networkCallback = null;
        eventMain.removeCallbacks(groupedWake);
        wakeScopes.clear();
        if (gateway != null) gateway.close();
        if (eventWorker != null) eventWorker.shutdownNow();
        gateway = null;
        eventWorker = null;
        eventBusy = false;
    }

    /** Démarre les transports présents et n'ouvre un code public que sur demande explicite. */
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(!BuildConfig.PUBLIC_AUTONOMOUS_001B || BuildConfig.MANUAL_INBOX_004C && intent==null){stopSelf();return START_NOT_STICKY;}
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("public001b","SceneVibe · catalogue public",NotificationManager.IMPORTANCE_LOW));
        startForeground(1032,new Notification.Builder(this,"public001b").setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("SceneVibe · télévision associée").setContentText("Réception des commentaires du catalogue").setOngoing(true).build());
        if (BuildConfig.PUBLIC_ACQUISITION_003 && acquisition==null) acquisition=new PublicLocalAcquisition(this);
        startPowerMonitoring();
        boolean pair=intent!=null && SHOW_PUBLIC_PAIRING.equals(intent.getAction());
        boolean localOnly=acquisition!=null && intent!=null && RESUME_ACQUIRED.equals(intent.getAction());
        boolean grouped=!BuildConfig.EVENT_004_GATEWAY.isEmpty();
        if (grouped && !BuildConfig.MANUAL_INBOX_004C && !eventChannelEnabled(this)) closeEventTransports();
        try{
            if(historical==null && (hasHistoricalIdentity(this) || acquisition!=null && BuildConfig.PUBLIC_HISTORICAL_VIEWER_001C)){
                historical=PublicCompanionOwner.historical(this);
                historical.useLocalAcquisition(acquisition,false);
                historical.start(polling, !localOnly && attachEventChannel(TvEventChannel.Scope.HISTORICAL,
                        new TvFirst008State(this), historical::requestDiscovery),!localOnly && !grouped);
                if(grouped && !localOnly)historical.restoreOnly(false);
            }else if(historical!=null && acquisition!=null && !localOnly){
                attachEventChannel(TvEventChannel.Scope.HISTORICAL,new TvFirst008State(this),historical::requestDiscovery);
            }
        }catch(RuntimeException refused){
            failure="Réception historique indisponible.";
        }
        try{
            if(owner==null && (!BuildConfig.PUBLIC_HISTORICAL_VIEWER_001C || pair || ownedFixture!=null || acquisition!=null
                    || PublicCompanionOwner.identityState(this).read("identity")!=null)){
                owner=ownedFixture!=null?ownedFixture:new PublicCompanionOwner(this);
                owner.useLocalAcquisition(acquisition,pair);
                owner.start(polling, !localOnly && attachEventChannel(TvEventChannel.Scope.VIEWER,
                        PublicCompanionOwner.identityState(this), owner::requestDiscovery),!localOnly && (!grouped || pair));
                if(grouped && !localOnly)owner.restoreOnly(false);
            } else if (owner!=null && acquisition!=null && !localOnly) {
                attachEventChannel(TvEventChannel.Scope.VIEWER,PublicCompanionOwner.identityState(this),owner::requestDiscovery);
                if(pair)owner.requestPairing();
            }
        }catch(RuntimeException refused){
            failure="Catalogue public non configuré dans cet environnement.";
        }
        if (localOnly) {
            if(BuildConfig.STABILIZATION_005A) {
                String command=intent.getStringExtra(LOCAL_TRACK_COMMAND);
                long epoch=intent.getLongExtra(LOCAL_TRACK_EPOCH,-1);
                if(TvFirst009TextServiceOwner.acceptsManualChoice(epoch)){
                    for(PublicCompanionOwner receiver:Arrays.asList(owner,historical)){
                        if(receiver!=null && (command==null || receiver.library().stream().anyMatch(entry->entry.command.equals(command))))
                            receiver.resumeLocalAcquisition(command,epoch,()->{if(!serviceDestroyed)inboxStatus=receiver.status();});
                    }
                }
            } else {
                if (historical!=null) historical.resumeLocalAcquisition();
                if (owner!=null) owner.resumeLocalAcquisition();
            }
        }
        try {
            if(!localOnly && studio==null && !BuildConfig.STUDIO_PRIVATE_ORIGIN.isEmpty()
                    && (intent!=null && SHOW_STUDIO_PAIRING.equals(intent.getAction()) || StudioPrivateReceiver.hasIdentity(this))) {
                boolean eventStudio = attachEventChannel(TvEventChannel.Scope.STUDIO, TvFirst008State.studioQ2(this),
                        () -> { if (studio != null) studio.requestDiscovery(); });
                studio=new StudioPrivateReceiver(this,polling,eventStudio,grouped);
            }else if(!localOnly && studio!=null && grouped){
                attachEventChannel(TvEventChannel.Scope.STUDIO,TvFirst008State.studioQ2(this),studio::requestDiscovery);
            }
        } catch(RuntimeException refused){android.util.Log.i("SceneVibePublic","STUDIO_Q2_RECEIVER_UNAVAILABLE");}
        current=owner!=null?owner:historical;
        if(current==null && studio==null){stopSelf();return START_NOT_STICKY;}
        libraryOwners=current==null?Collections.emptyList():owner!=null && historical!=null?Arrays.asList(owner,historical):Collections.singletonList(current);
        failure="";
        if (BuildConfig.MANUAL_INBOX_004C) {
            manualService = this;
            if (MANUAL_INBOX.equals(intent.getAction())) readManualInbox();
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }
    /** Aucun client externe ne peut se lier au service ou récupérer son credential. */
    @Override public IBinder onBind(Intent intent){return null;}

    /** Mesure le UID propriétaire directement, à travers la commande Android dumpsys existante. */
    @Override protected void dump(FileDescriptor fd,PrintWriter writer,String[] args) {
        if(BuildConfig.STABILIZATION_005A && args!=null && args.length==1 && "scenevibe-network-005a".equals(args[0]))
            SceneVibeNetwork005a.dump(writer);
        else super.dump(fd,writer,args);
    }
    /** Ferme le worker avant de retirer le propriétaire observable. */
    @Override public void onDestroy(){serviceDestroyed=true;
        if (manualService == this) { manualService = null; manualOffers = Collections.emptyList(); inboxStatus = ""; }
        closeEventTransports();if(polling!=null)polling.close();if(power!=null)power.close();if(owner!=null)owner.close();if(historical!=null)historical.close();if(studio!=null){studio.close();studio=null;}if(current==owner || current==historical){current=null;libraryOwners=Collections.emptyList();}super.onDestroy();}
}
