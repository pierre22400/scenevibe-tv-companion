package com.scenevibe.tvcompanionpoc;

import java.util.HashSet;

/**
 * Une seule sélection distante à la fois pour le pilote. Le modèle expose
 * uniquement le titre et les octets reçus par les ports déjà utilisés.
 * La vérification et le reçu du cache restent des étapes séparées.
 */
final class ManualTrackDownload005a {
    enum Stage { PREPARING, DOWNLOADING, VERIFYING, READY, FAILED }

    record Snapshot(String title, Stage stage, int percent) {
        /** La réservation dure jusqu'au résultat effectif du transfert. */
        boolean busy() {
            return stage == Stage.PREPARING || stage == Stage.DOWNLOADING || stage == Stage.VERIFYING;
        }
    }

    private static volatile ManualTrackDownload005a current;
    private final String title;
    private Stage stage=Stage.PREPARING;
    private long received, total=-1;

    /** Retient le titre affichable sans conserver d'adresse, d'identité ou de données média. */
    ManualTrackDownload005a(String title) { this.title=title; }

    /** Réserve la livraison initiée par un clic, pour les chemins public et privé. */
    static synchronized ManualTrackDownload005a begin(String title) {
        if(busy()) return null;
        current=new ManualTrackDownload005a(title);
        return current;
    }

    /** Observe le transfert en mémoire sans réveiller un service ou interroger le Cloud. */
    static Snapshot current() {
        ManualTrackDownload005a active=current;
        return active==null?null:active.snapshot();
    }

    /** Interdit une deuxième livraison tant que la première n'a pas terminé. */
    static boolean busy() {
        Snapshot state=current();
        return state!=null && state.busy();
    }

    /** Démarre la progression seulement lorsque le transport a accepté une réponse média. */
    synchronized void downloading() {
        if(stage==Stage.PREPARING) stage=Stage.DOWNLOADING;
    }

    /** Ajoute les octets réellement lus par le transport en cours. */
    synchronized void received(int count) {
        if(stage!=Stage.DOWNLOADING || count<=0)return;
        received+=count;
        if(total>0 && received>=total) stage=Stage.VERIFYING;
    }

    /** Déduit le total du manifeste vérifié, en suivant exactement les lectures du cache concerné. */
    synchronized void expectResources(MultimediaDeliveryProfile profile,boolean deduplicateReads) {
        if(stage!=Stage.DOWNLOADING)return;
        HashSet<String> counted=new HashSet<>();
        long remaining=0;
        for(MultimediaDeliveryProfile.Resource resource:profile.resources) {
            if(!deduplicateReads || counted.add(resource.sha256)) remaining+=resource.byteLength;
        }
        total=received+remaining;
        if(remaining==0) stage=Stage.VERIFYING;
    }

    /** Sépare validation, écriture atomique et reçu de la phase de lecture des octets. */
    synchronized void verifying() {
        if(stage==Stage.PREPARING || stage==Stage.DOWNLOADING) stage=Stage.VERIFYING;
    }

    /** Termine la réservation seulement après le vrai résultat, sans faire d'admission MEDIA. */
    synchronized void finish(boolean success) {
        if(snapshot().busy()) stage=success?Stage.READY:Stage.FAILED;
    }

    /** Un total inconnu donne un indicateur indéterminé, jamais un pourcentage simulé. */
    synchronized Snapshot snapshot() {
        int percent=stage==Stage.DOWNLOADING && total>0?(int)(received*100/total):-1;
        return new Snapshot(title,stage,percent);
    }
}
