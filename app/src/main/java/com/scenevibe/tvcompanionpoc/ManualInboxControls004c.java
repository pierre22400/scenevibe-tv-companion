package com.scenevibe.tvcompanionpoc;

import android.app.Activity;
import android.content.Intent;
import android.os.SystemClock;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Commandes du pilote 004-C pour la télécommande. Le cache est présenté
 * indépendamment de la boîte de réception et aucune ligne ne s'active seule.
 */
final class ManualInboxControls004c {
    private final Activity activity;
    private final LinearLayout root, local, pending;
    private final TextView status;
    private final Runnable targetsChanged;
    private List<String> localLabels = new ArrayList<>();
    private List<PublicCompanionService.ManualOffer> offers;

    /** Construit une bibliothèque locale, une boîte et des actions utilisables au D-pad. */
    ManualInboxControls004c(Activity activity, Runnable targetsChanged) {
        this.activity = activity;
        this.targetsChanged = targetsChanged;
        root = column();
        status = label(root, "");
        button(root, "Actualiser", () -> PublicCompanionService.openManualLibrary(activity, true));
        button(root, "Arrêter la restitution SceneVibe", () -> TvFirst009TextServiceOwner.requestStop(activity));
        label(root, "Tracks sur cette TV");
        local = column();
        root.addView(local);
        label(local, "Vérification des Tracks locales…");
        label(root, "Envois en attente");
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
        List<String> current = new ArrayList<>();
        for (PublicLibraryEntry entry : PublicCompanionService.library()) {
            if (entry.state == PublicLibraryEntry.State.VERIFIED)
                current.add(entry.describe(TvFirst009TextServiceOwner.publicCommand(), SystemClock.elapsedRealtime()));
        }
        List<PublicCompanionService.ManualOffer> available = PublicCompanionService.manualOffers();
        boolean changed = false;
        if (!current.equals(localLabels)) {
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
                button(pending, action + offer.title(), () -> PublicCompanionService.chooseManual(offer));
            }
            changed = true;
        }
        if (changed) targetsChanged.run();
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
    private void button(LinearLayout parent, String text, Runnable action) {
        Button control = new Button(activity);
        control.setText(text);
        control.setAllCaps(false);
        control.setOnClickListener(v -> action.run());
        parent.addView(control);
    }
}
