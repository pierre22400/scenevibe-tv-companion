package com.scenevibe.tvcompanionpoc;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.util.function.LongConsumer;
import com.scenevibe.tvcompanionpoc.presentation.TvAccountSource;
import org.json.JSONObject;

/**
 * Cycle de réception Q2 hébergé par le service existant. Un redémarrage
 * rétablit la possession et relit les octets, puis cherche une nouvelle
 * demande. Aucune de ces opérations ne lance le moteur MEDIA.
 */
final class StudioPrivateReceiver {
    final TvFirst008Source source;
    private final boolean eventDiscovery;
    private final boolean groupedDiscovery;
    private boolean catchUp;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Runnable tick=this::poll;
    private boolean closed, cacheChecked, refreshAtStart;
    private TvCloudGate gate = TvCloudGate.UNRESTRICTED;
    private TvCloudPollScheduler.Slot scheduledPoll;
    private int failures;
    private MultimediaPrivateCache.Prepared prepared;
    private StudioPrivateCommand pending;
    private StudioPrivateCommand offered;
    private String message="Vérification du cache privé Q2…";

    /** Construit un seul propriétaire de la réception avec sa propre identité. */
    StudioPrivateReceiver(Context context) {
        this(context, null);
    }

    /** Registers Studio with the shared suspension and retry policy when enabled. */
    StudioPrivateReceiver(Context context, TvCloudPollScheduler scheduler) {
        this(context, scheduler, false);
    }

    /** Conserve la restauration et associe la boîte privée au mode expérimental si demandé. */
    StudioPrivateReceiver(Context context, TvCloudPollScheduler scheduler, boolean events) {
        this(context, scheduler, events, false);
    }

    /** Maintient les validations du Studio en séparant l'inbox groupée du suivi d'une livraison. */
    StudioPrivateReceiver(Context context, TvCloudPollScheduler scheduler, boolean events, boolean grouped) {
        eventDiscovery = events && scheduler != null;
        groupedDiscovery = grouped && eventDiscovery;
        source=TvFirst008Source.studioQ2(context);
        if (scheduler == null) {
            source.resume();
            main.post(tick);
        } else {
            gate = scheduler.gate();
            refreshAtStart = true;
            source.resumeScheduled(gate, () -> scheduledPoll.requestNow());
            scheduledPoll = scheduler.registerRequested(this::pollScheduled, !BuildConfig.MANUAL_INBOX_004C);
            if (BuildConfig.MANUAL_INBOX_004C) {
                source.restoreMultimedia(value -> {
                    prepared = value;
                    message = value == null ? "Aucune Track Q2 dans le cache courant."
                            : "Cache privé Q2 vérifié · " + value.track.title();
                });
            }
        }
    }

    /** Demande une lecture authentifiée de la boîte privée. */
    void requestDiscovery() { if (scheduledPoll != null) scheduledPoll.requestNow(); }

    /** Prépare la demande Q2 choisie avec la validation de compte et de cache existante. */
    void chooseManual(JSONObject payload) {
        if (closed || source.busy() || !gate.permitsNetwork()) return;
        try {
            StudioPrivateCommand command = new StudioPrivateCommand(payload);
            if (command.id == null || command.cacheConfirmed) return;
            if (prepared() != null && command.id.equals(prepared.binding.intention) && source.studioReceiptMatches(prepared.binding)) {
                message = "Track Q2 déjà préparée · sélectionne-la dans Studio privé.";
                return;
            }
            message = "Vérification de la Track privée Studio Q2…";
            source.refreshScheduled(ok -> {
                if (ok && source.accountStage() == TvAccountSource.AccountStage.ASSOCIATED) received(command);
                else message = "Association privée Q2 indisponible.";
            });
        } catch (Exception invalid) { message = "Envoi privé Q2 indisponible."; }
    }

    /** Suit la livraison privée déjà autorisée, sans changer ses reçus ni déclencher la restitution. */
    void chooseManual(JSONObject payload,ManualTrackDownload005a progress,java.util.function.Consumer<Boolean> completed) {
        try {
            StudioPrivateCommand command=new StudioPrivateCommand(payload);
            if(closed || source.busy() || !gate.permitsNetwork() || command.id==null || command.cacheConfirmed) {
                finishManual(progress,completed,false);return;
            }
            if(prepared()!=null && command.id.equals(prepared.binding.intention) && source.studioReceiptMatches(prepared.binding)){
                finishManual(progress,completed,true);return;
            }
            long epoch=TvFirst009TextServiceOwner.manualChoiceEpoch();
            source.refreshScheduled(ok->{
                if(!ok || closed || !TvFirst009TextServiceOwner.acceptsManualChoice(epoch)
                        || source.accountStage()!=TvAccountSource.AccountStage.ASSOCIATED){
                    finishManual(progress,completed,false);return;
                }
                source.receiveStudioPrivate(command,this::downloaded,progress,finished->{
                    MultimediaPrivateCache.Prepared local=prepared();
                    finishManual(progress,completed,finished && local!=null && command.id.equals(local.binding.intention)
                            && source.studioReceiptMatches(local.binding));
                });
            });
        } catch(Exception invalid) {finishManual(progress,completed,false);}
    }

    /** Termine la barre uniquement quand le cache et son reçu sont confirmés. */
    private void finishManual(ManualTrackDownload005a progress,java.util.function.Consumer<Boolean> completed,boolean ready) {
        progress.finish(ready);
        completed.accept(ready);
    }

    /** Reprend seulement une boîte privée réellement authentifiée et décodée. */
    void offerEventInbox(JSONObject payload) {
        try {
            StudioPrivateCommand command = new StudioPrivateCommand(payload);
            if (command.id != null) {
                offered = command;
                requestDiscovery();
            }
        } catch (Exception invalid) { /* La réception historique n'accepte aucun paquet de substitution. */ }
    }

    /** Confirme l'existence locale de l'identité, sans lire ni renouveler le credential. */
    static boolean hasIdentity(Context context) {
        return !BuildConfig.STUDIO_PRIVATE_ORIGIN.isEmpty() && TvFirst008State.studioQ2(context).read("identity")!=null;
    }

    /** Ferme le polling avant de libérer les leases du transport. */
    void close() {
        closed=true;
        main.removeCallbacks(tick);
        source.close();
    }

    /** Renvoie seulement un cache encore sélectionné par le pointeur privé global. */
    MultimediaPrivateCache.Prepared prepared() {
        return prepared!=null && prepared.cacheSelected()?prepared:null;
    }

    /** Résume la progression sans confondre cache, sélection et restitution effective. */
    String status() {
        if(pending!=null && !pending.cacheConfirmed && TvFirst009TextServiceOwner.controlBusy()) {
            String active=TvFirst009TextServiceOwner.selectedTrackTitle();
            return (active.isEmpty()?"Commentaires en cours":"« "+active+" » est en cours")
                    +" · « "+pending.title+" » r"+pending.revision+(BuildConfig.MEDIA_UNIVERSAL?" · Studio Q2":"")
                    +" en attente. Arrêter les commentaires permet le téléchargement. L’activation reste manuelle.";
        }
        return message;
    }

    /** Actualise une fois le cache inerte et cadence les demandes sans réassocier la TV. */
    private void poll() {
        if(closed)return;
        main.postDelayed(tick,10_000L);
        if(source.busy())return;
        if(!cacheChecked && source.accountStage()!=TvAccountSource.AccountStage.UNASSOCIATED
                && source.accountStage()!=TvAccountSource.AccountStage.CODE) {
            cacheChecked=true;
            source.restoreMultimedia(value->{
                prepared=value;
                message=value==null?"Aucune Track Q2 dans le cache courant.":"Cache privé Q2 vérifié · "+value.track.title();
            });
            return;
        }
        if(source.accountStage()==TvAccountSource.AccountStage.ASSOCIATED) source.pollStudioPrivate(this::received);
        else if(source.accountStage()==TvAccountSource.AccountStage.ERROR)source.refresh();
    }

    /** Performs one inbox, association or inert-cache step under the common scheduler. */
    private void pollScheduled(boolean requested, LongConsumer complete) {
        if (eventDiscovery && requested && !groupedDiscovery) catchUp = true;
        if (closed || !gate.permitsNetwork() || source.busy()) {
            complete.accept(TvCloudPollingPolicy.PROGRESS_MS);
            return;
        }
        TvAccountSource.AccountStage stage = source.accountStage();
        if (refreshAtStart || stage == TvAccountSource.AccountStage.ERROR
                || stage == TvAccountSource.AccountStage.CONNECTING || stage == TvAccountSource.AccountStage.CODE) {
            refreshAtStart = false;
            source.refreshScheduled(ok -> finishScheduled(complete, ok,
                    source.accountStage() == TvAccountSource.AccountStage.CODE ? 2_000L : 1L));
        } else if (BuildConfig.MANUAL_INBOX_004C || stage != TvAccountSource.AccountStage.ASSOCIATED) {
            complete.accept(idleDelay());
        } else if (!cacheChecked) {
            source.restoreMultimedia(value -> {
                prepared = value;
                message = value == null ? "Aucune Track Q2 dans le cache courant." : "Cache privé Q2 vérifié · " + value.track.title();
            }, ok -> {
                cacheChecked = ok;
                finishScheduled(complete, ok, 1L);
            });
        } else if (offered != null) {
            StudioPrivateCommand command = offered;
            offered = null;
            received(command);
            complete.accept(pending != null && !pending.cacheConfirmed ? TvCloudPollingPolicy.PROGRESS_MS : idleDelay());
        } else if (!eventDiscovery || catchUp || pending != null && !pending.cacheConfirmed) {
            source.pollStudioPrivate(this::received, ok -> {
                if (ok) catchUp = false;
                finishScheduled(complete, ok, source.busy() || eventDiscovery && pending != null && !pending.cacheConfirmed
                        ? TvCloudPollingPolicy.PROGRESS_MS : idleDelay());
            });
        } else {
            complete.accept(idleDelay());
        }
    }

    /** Parke la découverte hors livraison lorsque le canal est sélectionné. */
    private long idleDelay() {
        return eventDiscovery ? TvCloudPollScheduler.WAIT_FOR_EVENT : TvCloudPollingPolicy.IDLE_MS;
    }

    /** Distinguishes a real failure from an interruption by confirmed standby. */
    private void finishScheduled(LongConsumer complete, boolean ok, long next) {
        if (!gate.permitsNetwork()) {
            complete.accept(TvCloudPollingPolicy.IDLE_MS);
        } else if (ok) {
            failures = 0;
            complete.accept(next);
        } else {
            failures = Math.min(TvCloudPollingPolicy.MAX_FAILURES, failures + 1);
            complete.accept(eventDiscovery && failures >= TvCloudPollingPolicy.MAX_FAILURES
                    ? idleDelay() : TvCloudPollingPolicy.retryDelay(failures));
        }
    }

    /** Remet au même bridge la dernière demande et publie seulement le cache relu. */
    private void received(StudioPrivateCommand command) {
        if(closed || !gate.permitsNetwork())return;
        if(command.id==null){pending=null;return;}
        pending=command;
        if(command.cacheConfirmed && prepared()!=null && !command.id.equals(prepared.binding.intention)) return;
        if(command.cacheConfirmed && prepared()==null && !source.studioPendingMatches(command.id)) return;
        if(prepared()!=null && command.id.equals(prepared.binding.intention)
                && source.studioReceiptMatches(prepared.binding))return;
        if(!TvFirst009TextServiceOwner.controlBusy())message="Téléchargement et vérification · "+command.title+" r"+command.revision;
        source.receiveStudioPrivate(command,this::downloaded);
    }

    /** Conserve la référence reçue après validation et reçu, sans l'activer. */
    void downloaded(MultimediaPrivateCache.Prepared value) {
        if(value==null || closed)return;
        prepared=value;pending=null;
        message="Prête pour sélection · "+value.track.title()+" · révision "+value.profile.identity.optLong("editorialRevision");
    }
}
