package com.scenevibe.tvcompanionpoc;

import android.content.Context;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/**
 * Vérifie la réutilisation et la fermeture du ticket à travers le vrai
 * port Android de qualification, avec un SecretStore contrôlé et sans réseau.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28)
public final class TvEventTicketReuseTest {
    private static final String LEGACY_ORIGIN = "https://scenevibe-operator-disposable-fixture-archc-ode.vercel.app";
    private static final String ORIGIN = BuildConfig.PROTOTYPE_005 ? BuildConfig.EVENT_004_GATEWAY : LEGACY_ORIGIN;
    private static final TvEventChannel.Scope VIEWER = TvEventChannel.Scope.VIEWER;
    private final SecretStore.InMemorySecretStore secrets = new SecretStore.InMemorySecretStore();
    private final TvFirst008State state = new TvFirst008State(RuntimeEnvironment.getApplication()
            .getSharedPreferences("ticket-004b-test", Context.MODE_PRIVATE), secrets);

    /** Observe la même capacité après reconstruction du port réseau, à partir de la seule persistance. */
    @Test public void resumeSameTicketAcrossTwoGatewayInstances() throws Exception {
        JSONObject identity = identity();
        long expiry = System.currentTimeMillis() + 180_000;
        store(identity, expiry);
        for (int attempt = 0; attempt < 2; attempt++) {
            try (TvEventGateway004 gateway = new TvEventGateway004(ORIGIN, TvCloudGate.UNRESTRICTED, secrets)) {
                var ticket = gateway.ticket(VIEWER, state, identity, false);
                assertEquals(expiry, ticket.connectUntil);
                assertEquals(identity.getString("generation"), ticket.generation);
                assertTrue(ticket.authorization.startsWith("Bearer VALID."));
            }
        }
    }

    /** Une association arrivée à expiration ne redemande pas un ticket à chaque réveil. */
    @Test public void expiredTicketStopsWithoutContactingGateway() throws Exception {
        JSONObject identity = identity();
        store(identity, System.currentTimeMillis() - 1);
        try (TvEventGateway004 gateway = new TvEventGateway004(ORIGIN, TvCloudGate.UNRESTRICTED, secrets)) {
            var failure = assertThrows(IllegalStateException.class, () -> gateway.ticket(VIEWER, state, identity, false));
            assertEquals("EVENT_004_ASSOCIATION_EXPIRED", failure.getMessage());
        }
    }

    /** Refuse une origine de l’autre profil avant de charger une preuve d’association. */
    @Test public void rejectsAnOriginOutsideTheCompiledProfile() {
        String other = BuildConfig.PROTOTYPE_005 ? LEGACY_ORIGIN
                : "https://scenevibe-operator-disposable-git-other-archc-ode.vercel.app";
        assertThrows(IllegalArgumentException.class, () -> new TvEventGateway004(other, TvCloudGate.UNRESTRICTED, secrets));
    }

    /** Conserve une génération persistée sous la forme réellement utilisée par v43. */
    private JSONObject identity() throws Exception {
        JSONObject identity = new JSONObject().put("deviceId", "19b08bc5-afbd-4445-91df-d845c83ba83a")
                .put("generation", "4dcaa889-0961-4f4e-9f75-ef6ae581ccaf");
        state.write("identity", identity);
        return identity;
    }

    /** Simule le seul résultat déjà validé et conservé sous forme chiffrée en production. */
    private void store(JSONObject identity, long expiry) throws Exception {
        JSONObject proof = new JSONObject().put("endpoint", TvEventGateway004.BROKER)
                .put("ticket", "VALID." + "a".repeat(64)).put("resume", true)
                .put("connectUntil", expiry).put("sessionUntil", expiry);
        JSONObject record = new JSONObject(identity.toString()).put("origin", ORIGIN).put("proof", proof);
        assertTrue(secrets.put("event004b.viewer", record.toString()));
    }
}
