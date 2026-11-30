package com.scenevibe.tvcompanionpoc;

import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.EnumMap;
import java.util.Map;
import org.json.JSONObject;

/**
 * Propriétaire persistant des commandes publiques après fermeture de l'Activity.
 * En v40, le même service héberge aussi le récepteur privé Q2 indépendant.
 * Notification passive et même permission FGS déjà présente ; aucun lecteur
 * tiers n'est lancé, pausé ou contrôlé. Le renderer reste OverlayService v31.
 */
public final class PublicCompanionService extends Service {
    private static volatile PublicCompanionOwner current;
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
        if(!BuildConfig.PUBLIC_HISTORICAL_VIEWER_001C)return;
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
            context.startForegroundService(new Intent(context,PublicCompanionService.class).setAction(RESUME_ACQUIRED));
        } catch (RuntimeException unavailable) {
            android.util.Log.i("SceneVibePublic","PUBLIC_ACQUISITION_START_UNAVAILABLE");
        }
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
            polling.setStandby(standby);
            for (TvEventChannel channel : eventChannels.values()) channel.powerChanged(standby);
        });
    }

    /** Crée une connexion seulement pour une identité synthétique inscrite au banc. */
    private boolean attachEventChannel(TvEventChannel.Scope scope, TvFirst008State identity, Runnable discover) {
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

    /** Démarre les transports présents et n'ouvre un code public que sur demande explicite. */
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(!BuildConfig.PUBLIC_AUTONOMOUS_001B){stopSelf();return START_NOT_STICKY;}
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("public001b","SceneVibe · catalogue public",NotificationManager.IMPORTANCE_LOW));
        startForeground(1032,new Notification.Builder(this,"public001b").setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("SceneVibe · télévision associée").setContentText("Réception des commentaires du catalogue").setOngoing(true).build());
        if (BuildConfig.PUBLIC_ACQUISITION_003 && acquisition==null) acquisition=new PublicLocalAcquisition(this);
        startPowerMonitoring();
        boolean pair=intent!=null && SHOW_PUBLIC_PAIRING.equals(intent.getAction());
        boolean localOnly=acquisition!=null && intent!=null && RESUME_ACQUIRED.equals(intent.getAction());
        try{
            if(historical==null && (hasHistoricalIdentity(this) || acquisition!=null && BuildConfig.PUBLIC_HISTORICAL_VIEWER_001C)){
                historical=PublicCompanionOwner.historical(this);
                historical.useLocalAcquisition(acquisition,false);
                historical.start(polling, !localOnly && attachEventChannel(TvEventChannel.Scope.HISTORICAL,
                        new TvFirst008State(this), historical::requestDiscovery),!localOnly);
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
                        PublicCompanionOwner.identityState(this), owner::requestDiscovery),!localOnly);
            } else if (owner!=null && acquisition!=null && !localOnly) {
                attachEventChannel(TvEventChannel.Scope.VIEWER,PublicCompanionOwner.identityState(this),owner::requestDiscovery);
                if(pair)owner.requestPairing();
            }
        }catch(RuntimeException refused){
            failure="Catalogue public non configuré dans cet environnement.";
        }
        if (localOnly) {
            if (historical!=null) historical.resumeLocalAcquisition();
            if (owner!=null) owner.resumeLocalAcquisition();
        }
        try {
            if(!localOnly && studio==null && !BuildConfig.STUDIO_PRIVATE_ORIGIN.isEmpty()
                    && (intent!=null && SHOW_STUDIO_PAIRING.equals(intent.getAction()) || StudioPrivateReceiver.hasIdentity(this))) {
                boolean eventStudio = attachEventChannel(TvEventChannel.Scope.STUDIO, TvFirst008State.studioQ2(this),
                        () -> { if (studio != null) studio.requestDiscovery(); });
                studio=new StudioPrivateReceiver(this,polling,eventStudio);
            }
        } catch(RuntimeException refused){android.util.Log.i("SceneVibePublic","STUDIO_Q2_RECEIVER_UNAVAILABLE");}
        current=owner!=null?owner:historical;
        if(current==null && studio==null){stopSelf();return START_NOT_STICKY;}
        libraryOwners=current==null?Collections.emptyList():owner!=null && historical!=null?Arrays.asList(owner,historical):Collections.singletonList(current);
        failure="";
        return START_STICKY;
    }
    /** Aucun client externe ne peut se lier au service ou récupérer son credential. */
    @Override public IBinder onBind(Intent intent){return null;}
    /** Ferme le worker avant de retirer le propriétaire observable. */
    @Override public void onDestroy(){for (TvEventChannel channel : eventChannels.values()) channel.close();eventChannels.clear();if(polling!=null)polling.close();if(power!=null)power.close();if(owner!=null)owner.close();if(historical!=null)historical.close();if(studio!=null){studio.close();studio=null;}if(current==owner || current==historical){current=null;libraryOwners=Collections.emptyList();}super.onDestroy();}
}
