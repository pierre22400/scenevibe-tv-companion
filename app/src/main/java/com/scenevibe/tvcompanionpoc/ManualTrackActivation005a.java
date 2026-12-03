package com.scenevibe.tvcompanionpoc;

/**
 * Garde locale des choix explicites. Une transition de veille invalide tout
 * ancien clic sans créer de permission, d'activité réseau ou de reprise.
 * Toutes les lectures et écritures appartiennent au Looper principal.
 */
final class ManualTrackActivation005a {
    private long epoch;
    private boolean standby;

    /** Invalide les demandes asynchrones commencées avant une veille confirmée. */
    void powerChanged(boolean standby) {
        if (standby && !this.standby) ++epoch;
        this.standby = standby;
    }

    /** Capture la génération du geste courant, jamais un droit MEDIA. */
    long epoch() { return epoch; }

    /** Vérifie qu'une validation tardive appartient encore au geste du spectateur. */
    boolean accepts(long choice) { return !standby && choice == epoch; }

    /** Seuls les états définitifs de l'ancien jeton peuvent céder à un nouveau choix local. */
    static boolean retiredMedia(String state) {
        return "MEDIA_RESELECT_REQUIRED".equals(state) || "MEDIA_STOPPED".equals(state);
    }
}
