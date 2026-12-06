package com.scenevibe.tvcompanionpoc;

import android.app.Activity;
import android.content.Intent;
import android.os.SystemClock;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Commandes du pilote 004-C pour la télécommande. Le cache est présenté
 * indépendamment de la boîte de réception et aucune ligne ne s'active seule.
 */
final class ManualInboxControls004c {
    static final String DEACTIVATE="Désactiver temporairement la track active (nécessaire pour en télécharger une nouvelle)";
    static final String FILM_READY="Track sélectionnée : vous pouvez maintenant démarrer le film sur la plateforme de streaming en quittant cette application.";
    private final Activity activity;
    private final LinearLayout root, local, pending;
    private final TextView status;
    private final Button refreshButton, stop;
    private final TextView trackStatus, transferStatus, transferAdvice, pendingAdvice;
    private final ProgressBar progress;
    private final Runnable targetsChanged;
    private List<String> localLabels = new ArrayList<>();
    private final List<Button> localButtons=new ArrayList<>();
    private List<String> localCommands=List.of();
    private List<PublicCompanionService.ManualOffer> offers;

    /** Construit une bibliothèque locale, une boîte et des actions utilisables au D-pad. */
    ManualInboxControls004c(Activity activity, Runnable targetsChanged) {
        this.activity = activity;
        this.targetsChanged = targetsChanged;
        root = column();
        status = label(root, "");
        refreshButton=button(root, "Actualiser", () -> PublicCompanionService.openManualLibrary(activity, true));
        stop=button(root,BuildConfig.STABILIZATION_005A?DEACTIVATE:"Arrêter la restitution SceneVibe",
                () -> TvFirst009TextServiceOwner.requestStop(activity));
        if(BuildConfig.STABILIZATION_005A) {
            trackStatus=label(root,"");
            trackStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            transferStatus=label(root,"");
            transferStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            progress=new ProgressBar(activity,null,android.R.attr.progressBarStyleHorizontal);
            progress.setMax(100);
            progress.setVisibility(View.GONE);
            root.addView(progress,new LinearLayout.LayoutParams(-1,-2));
            transferAdvice=label(root,"Le téléchargement peut prendre jusqu'à 3 minutes selon votre connexion.");
            transferAdvice.setVisibility(View.GONE);
        } else {
            trackStatus=null;transferStatus=null;progress=null;transferAdvice=null;
        }
        label(root, "Tracks sur cette TV");
        local = column();
        root.addView(local);
        label(local, "Vérification des Tracks locales…");
        label(root, BuildConfig.STABILIZATION_005A?"Tracks en attente de téléchargement depuis le CLOUD":"Envois en attente");
        pendingAdvice=BuildConfig.STABILIZATION_005A?label(root,""):null;
        pending = column();
        root.addView(pending);
    }

    /** Fournit uniquement l'arbre de présentation du panneau Tracks. */
    LinearLayout view() { return root; }

    /** Distingue une ouverture du lanceur d'une reprise ou recréation de l'Activity. */
    static boolean launcher(boolean restored, Intent intent) {
        return !restored && intent != null && Intent.ACTION_MAIN.equals(intent.getAction())
                && (intent.hasCategory(Intent.CATEGORY_LEANBACK_LAUNCHER) || intent.hasCategory(Intent.CATEGORY_LAUNCHER))
                && (intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0;
    }

    /** Observe les résultats en mémoire et conserve le focus tant qu'une liste ne change pas. */
    void refresh() {
        String message = PublicCompanionService.manualStatus();
        if (!message.contentEquals(status.getText())) status.setText(message);
        if(BuildConfig.STABILIZATION_005A) {
            refreshActivation();
            refreshTransfer();
        }
        List<String> current = new ArrayList<>();
        List<String> commands = new ArrayList<>();
        for (PublicLibraryEntry entry : PublicCompanionService.library()) {
            if (entry.state == PublicLibraryEntry.State.VERIFIED) {
                commands.add(entry.command);
                current.add(BuildConfig.STABILIZATION_005A?entry.describeLocal005a():
                        entry.describe(TvFirst009TextServiceOwner.publicCommand(), SystemClock.elapsedRealtime()));
            }
        }
        List<PublicCompanionService.ManualOffer> available = PublicCompanionService.manualOffers();
        boolean changed = false;
        if (BuildConfig.STABILIZATION_005A) {
            changed=refreshLocalChoices(commands,current);
        } else if (!current.equals(localLabels)) {
            localLabels = current;
            local.removeAllViews();
            for (String track : current) button(local, "Jouer · " + track, () -> PublicCompanionService.resumeAcquired(activity));
            if (current.isEmpty()) label(local, "Aucune Track publique vérifiée sur cette TV.");
            changed = true;
        }
        if (offers != available) {
            offers = available;
            pending.removeAllViews();
            for (PublicCompanionService.ManualOffer offer : offers) {
                String action = offer.scope() == TvEventChannel.Scope.STUDIO ? "Préparer · Studio privé · " : "Jouer · ";
                if(BuildConfig.STABILIZATION_005A)
                    action=offer.scope()==TvEventChannel.Scope.STUDIO?"Télécharger · Track privée · ":"Télécharger · ";
                button(pending, action + offer.title(), () -> PublicCompanionService.chooseManual(offer));
            }
            changed = true;
        }
        if (changed) targetsChanged.run();
    }

    /** Met à jour la sélection sans recréer un bouton du D-pad lorsque seule son étiquette change. */
    private boolean refreshLocalChoices(List<String> commands,List<String> labels) {
        if(commands.equals(localCommands) && !localButtons.isEmpty()){
            for(int i=0;i<localButtons.size();i++) set(localButtons.get(i),"Jouer · "+labels.get(i));
            return false;
        }
        if(commands.equals(localCommands) && localLabels.isEmpty() && local.getChildCount()>0
                && "Aucune Track publique vérifiée sur cette TV.".contentEquals(((TextView)local.getChildAt(0)).getText()))return false;
        localCommands=commands;localLabels=labels;
        local.removeAllViews();localButtons.clear();
        for(int i=0;i<commands.size();i++){
            String command=commands.get(i);
            localButtons.add(button(local,"Jouer · "+labels.get(i),()->PublicCompanionService.chooseAcquired(activity,command)));
        }
        if(commands.isEmpty())label(local,"Aucune Track publique vérifiée sur cette TV.");
        return true;
    }

    /** Affiche uniquement les décisions et arrêts réellement observés par l'unique propriétaire MEDIA. */
    private void refreshActivation() {
        String title=TvFirst009TextServiceOwner.selectedTrackTitle();
        String deactivated=TvFirst009TextServiceOwner.manualDeactivatedTitle();
        String suspended=TvFirst009TextServiceOwner.manualSuspendedTitle();
        String refusal=TvFirst009TextServiceOwner.publicHandoffFailure();
        boolean active=!title.isEmpty();
        stop.setEnabled(active && !"STOP_REQUESTED".equals(TvFirst009TextServiceOwner.status().code));
        set(pendingAdvice,active?"Pour télécharger une track, appuyer sur le bouton “Désactiver temporairement la track active” puis sélectionner la track cible.":
                "Pour télécharger une Track, sélectionner la Track souhaitée.");
        String state=!suspended.isEmpty()?"Track à réactiver · "+suspended
                : active?"Track active · "+title+"\n"+TvFirst009TextServiceOwner.multimediaAvailability()
                    +(TvFirst009TextServiceOwner.status().positionMs<0?"\n"+FILM_READY:"")
                : !refusal.isEmpty()?"Activation refusée · "+refusal
                : !deactivated.isEmpty()?"Track désactivée · "+deactivated:"";
        set(trackStatus,state);
    }

    /** La barre suit les octets reçus, et reste visible au cours de la vérification effective. */
    private void refreshTransfer() {
        ManualTrackDownload005a.Snapshot transfer=ManualTrackDownload005a.current();
        refreshButton.setEnabled(transfer==null || !transfer.busy());
        if(transfer==null){set(transferStatus,"");return;}
        String phase=switch(transfer.stage()){
            case PREPARING -> "Préparation du téléchargement…";
            case DOWNLOADING -> "Votre track sélectionnée est en cours de téléchargement…";
            case VERIFYING -> "Vérification de la Track";
            case READY -> "Track vérifiée · disponible localement";
            case FAILED -> "Téléchargement en échec · sélectionne de nouveau la Track pour réessayer.";
        };
        boolean visible=transfer.stage()==ManualTrackDownload005a.Stage.DOWNLOADING
                || transfer.stage()==ManualTrackDownload005a.Stage.VERIFYING;
        progress.setVisibility(visible?View.VISIBLE:View.GONE);
        transferAdvice.setVisibility(visible?View.VISIBLE:View.GONE);
        int percent=transfer.percent();
        if(progress.isIndeterminate()!=(percent<0))progress.setIndeterminate(percent<0);
        if(percent>=0) progress.setProgress(percent);
        set(transferStatus,phase+" · "+transfer.title()+(percent<0?"":" · "+percent+" %"));
    }

    /** Évite un nouvel événement d'accessibilité tant que le texte n'a pas changé. */
    private static void set(TextView view,String value) {
        if(!value.contentEquals(view.getText()))view.setText(value);
    }

    /** Crée une section verticale compatible avec le gestionnaire de focus du shell. */
    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    /** Ajoute un libellé lisible avec les couleurs du thème TV. */
    private TextView label(LinearLayout parent, String text) {
        TextView label = new TextView(activity);
        label.setTextColor(activity.getColor(R.color.scenevibe_foreground));
        label.setTextSize(15);
        label.setText(text);
        parent.addView(label);
        return label;
    }

    /** Associe un clic explicite à un bouton natif, stylé par le shell. */
    private Button button(LinearLayout parent, String text, Runnable action) {
        Button control = new Button(activity);
        control.setText(text);
        control.setAllCaps(false);
        control.setOnClickListener(v -> action.run());
        parent.addView(control);
        return control;
    }
}
