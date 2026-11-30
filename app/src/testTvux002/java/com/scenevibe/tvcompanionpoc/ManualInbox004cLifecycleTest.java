package com.scenevibe.tvcompanionpoc;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.LooperMode;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

/**
 * Vérifie les déclencheurs réels Android du pilote et l'absence de découverte
 * sur réveil, remplacement APK et restauration d'Activity.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 31, qualifiers = "w960dp-h540dp-land-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
public final class ManualInbox004cLifecycleTest {
    /** Le retour de veille ne transforme pas le même Intent de lanceur en un second envoi. */
    @Test public void resumeDoesNotOpenTheInboxAgain() {
        assumeTrue(BuildConfig.MANUAL_INBOX_004C);
        var app = Shadows.shadowOf(RuntimeEnvironment.getApplication());
        var activity = Robolectric.buildActivity(MainActivity.class, launcher()).setup();
        assertAction("MANUAL_INBOX", app.getNextStartedService());
        assertNull(app.getNextStartedService());
        activity.pause().stop().restart().start().resume();
        assertNull(app.getNextStartedService());
        Button refresh = activity.get().findViewById(android.R.id.content).findViewWithTag("manual-inbox-0");
        assertNotNull(refresh);
        refresh.performClick();
        assertAction("MANUAL_INBOX", app.getNextStartedService());
        assertNull(app.getNextStartedService());
        activity.pause().stop().destroy();
    }

    /** Le système peut recréer la vue et le cache sans réutiliser l'ouverture du lanceur. */
    @Test public void restoredActivityOpensLocalLibraryOnly() {
        assumeTrue(BuildConfig.MANUAL_INBOX_004C);
        var app = Shadows.shadowOf(RuntimeEnvironment.getApplication());
        var activity = Robolectric.buildActivity(MainActivity.class, launcher()).create(new Bundle()).start().resume();
        assertAction("MANUAL_LIBRARY", app.getNextStartedService());
        assertNull(app.getNextStartedService());
        activity.pause().stop().destroy();
    }

    /** Démarrage système, mise à niveau et écran rallumé ne démarrent aucun récepteur Cloud. */
    @Test public void systemBroadcastsStartNoDiscoveryService() {
        assumeTrue(BuildConfig.MANUAL_INBOX_004C);
        var context = RuntimeEnvironment.getApplication();
        var app = Shadows.shadowOf(context);
        for (String action : new String[]{Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_SCREEN_ON}) {
            new BootReceiver().onReceive(context, new Intent(action));
            new PublicViewerBootReceiver().onReceive(context, new Intent(action));
            assertNull(app.getNextStartedService());
        }
    }

    /** Reproduit l'entrée créée par le lanceur Android TV. */
    private static Intent launcher() {
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
    }

    /** Vérifie le contrat d'Intent réellement reçu par le service. */
    private static void assertAction(String action, Intent request) {
        assertNotNull(request);
        assertEquals(PublicCompanionService.class.getName(), request.getComponent().getClassName());
        assertEquals("com.scenevibe.tvcompanionpoc." + action, request.getAction());
    }
}
