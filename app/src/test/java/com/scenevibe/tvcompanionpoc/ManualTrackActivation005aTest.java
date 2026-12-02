package com.scenevibe.tvcompanionpoc;

import org.junit.Test;
import static org.junit.Assert.*;

/** Rejoue l'ordre des événements de veille et la limite du remplacement MEDIA. */
public final class ManualTrackActivation005aTest {
    /** Un geste commencé avant la veille ne devient jamais une activation après le réveil. */
    @Test public void delayedChoiceCannotCrossStandby() {
        var activation=new ManualTrackActivation005a();
        long old=activation.epoch();
        assertTrue(activation.accepts(old));
        activation.powerChanged(true);
        assertFalse(activation.accepts(old));
        assertFalse(activation.accepts(activation.epoch()));
        activation.powerChanged(false);
        assertFalse(activation.accepts(old));
        assertTrue(activation.accepts(activation.epoch()));
    }

    /** Les états temporairement bloqués continuent de protéger leur session MEDIA. */
    @Test public void onlyDefinitiveRetirementPermitsReplacement() {
        assertTrue(ManualTrackActivation005a.retiredMedia("MEDIA_RESELECT_REQUIRED"));
        assertTrue(ManualTrackActivation005a.retiredMedia("MEDIA_STOPPED"));
        for(String state:new String[]{"MEDIA_PLAYING","MEDIA_PAUSED","MEDIA_BUFFERING","SESSION_UNAVAILABLE","AD_PROTECTION","SHORTCUT_NOT_READY"})
            assertFalse(state,ManualTrackActivation005a.retiredMedia(state));
    }
}
