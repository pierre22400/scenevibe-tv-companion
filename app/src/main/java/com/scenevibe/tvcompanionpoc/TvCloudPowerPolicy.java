package com.scenevibe.tvcompanionpoc;

/** Conservative interpretation of independent local TV power signals. */
final class TvCloudPowerPolicy {
    enum DisplayPower { ON, INACTIVE, UNKNOWN }

    /** Treats uncertainty and possible audio as reasons to stay available. */
    static boolean confirmedStandby(boolean interactive, DisplayPower display, boolean audioMayBePlaying) {
        return !interactive && display == DisplayPower.INACTIVE && !audioMayBePlaying;
    }
}
