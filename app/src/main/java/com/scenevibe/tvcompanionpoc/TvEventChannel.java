package com.scenevibe.tvcompanionpoc;

import android.os.Handler;
import android.os.SystemClock;
import java.net.URI;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;
import org.json.JSONObject;

/**
 * Canal WebSocket du pilote. Le Looper possède les connexions et la déduplication.
 * Un indice déclenche le chemin HTTPS existant, dont les contrôles restent souverains.
 */
final class TvEventChannel implements AutoCloseable {
    static final long MAX_HINT_MS = 120_000L;
    private static final int MAX_ATTEMPTS = 5;
    private static final int MAX_SEEN = 64;

    enum Scope { VIEWER, HISTORICAL, STUDIO }

    /** Ticket synthétique provisionné en mémoire par la composition de qualification. */
    static final class Ticket {
        final String authorization;
        final long expiresAt;
        final long expiresElapsed;
        final String generation;
        final String deviceId;

        /** Capture la borne monotone pour interdire toute prolongation due à l'horloge système. */
        Ticket(String authorization, long expiresAt, String deviceId, String generation) {
            this.authorization = authorization;
            this.expiresAt = expiresAt;
            this.generation = generation;
            this.deviceId = deviceId;
            this.expiresElapsed = SystemClock.elapsedRealtime()
                    + Math.min(7_200_000L, Math.max(0L, expiresAt - System.currentTimeMillis()));
        }
    }

    private final Handler main;
    private final TvCloudGate gate;
    private final OkHttpClient client = new OkHttpClient.Builder()
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
            .connectTimeout(5, TimeUnit.SECONDS).pingInterval(25, TimeUnit.SECONDS).build();
    private final String endpoint;
    private final Ticket ticket;
    private final Runnable discover;
    private final java.util.function.BooleanSupplier sameGeneration;
    private final Runnable retry = this::connect;
    private final Runnable expire = this::expireTicket;
    private final Map<String, Long> seen = new LinkedHashMap<>();
    private WebSocket socket;
    private int attempts;
    private long openedAt = -1L;
    private boolean closed;

    /** Lie un récepteur à son unique canal, sans accès au renderer ni au cache. */
    TvEventChannel(Handler main, TvCloudGate gate, String endpoint, Ticket ticket,
                   java.util.function.BooleanSupplier sameGeneration, Runnable discover) {
        URI uri = URI.create(endpoint);
        String host = uri.getHost();
        if (!"wss".equals(uri.getScheme()) || host == null || !host.endsWith(".workers.dev")
                || uri.getUserInfo() != null || uri.getPort() != -1 || !"/listen".equals(uri.getRawPath())
                || uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw new IllegalArgumentException("EVENT_PILOT_ENDPOINT");
        }
        this.main = main;
        this.gate = gate;
        this.endpoint = endpoint;
        this.ticket = ticket;
        this.sameGeneration = sameGeneration;
        this.discover = discover;
    }

    /** Nettoie les tentatives en veille et répartit le premier essai après réveil. */
    void powerChanged(boolean standby) {
        disconnect();
        if (!standby && !closed) {
            attempts = 0;
            main.postDelayed(retry, ThreadLocalRandom.current().nextLong(1_500L));
        }
    }

    /** Ouvre le canal si la génération, l'énergie et la fenêtre du ticket le permettent. */
    private void connect() {
        if (closed || socket != null || !admitted() || attempts >= MAX_ATTEMPTS) return;
        attempts++;
        Request request = new Request.Builder().url(endpoint).header("Authorization", ticket.authorization).build();
        socket = client.newWebSocket(request, new WebSocketListener() {
            /** Rattrape un signal perdu après reconnexion. */
            @Override public void onOpen(WebSocket ws, Response response) { main.post(() -> opened(ws)); }
            /** Livre seulement un message texte provenant de la connexion courante. */
            @Override public void onMessage(WebSocket ws, String text) { main.post(() -> receive(ws, text)); }
            /** Ferme la connexion courante et privilégie le backoff. */
            @Override public void onClosing(WebSocket ws, int code, String reason) {
                main.post(() -> interrupted(ws, code == 1008));
            }
            /** Distingue un refus d'autorité d'une erreur de transport. */
            @Override public void onFailure(WebSocket ws, Throwable error, Response response) {
                boolean denied = response != null && (response.code() == 401 || response.code() == 403);
                main.post(() -> interrupted(ws, denied));
            }
        });
    }

    /** Confirme l'admission à la livraison et prépare une expiration locale unique. */
    private void opened(WebSocket ws) {
        if (ws != socket) return;
        if (!admitted()) { disconnect(); return; }
        main.postDelayed(expire, Math.max(1L, ticket.expiresElapsed - SystemClock.elapsedRealtime()));
        openedAt = SystemClock.elapsedRealtime();
        // Une lecture après abonnement couvre la fenêtre entre le réveil et la confirmation du socket.
        discover.run();
    }

    /** Rejette un signal obsolète, rejoué ou hors schéma avant toute récupération HTTPS. */
    private void receive(WebSocket ws, String text) {
        if (ws != socket || !admitted() || text.length() > 160) return;
        try {
            JSONObject hint = new JSONObject(text);
            String id = hint.optString("id");
            Object version = hint.opt("v");
            Object expiry = hint.opt("exp");
            if (hint.length() != 3 || !(version instanceof Number) || ((Number) version).doubleValue() != 1.0
                    || !(expiry instanceof Long) || !id.matches("[0-9a-f]{64}")) return;
            long exp = (Long) expiry;
            long now = System.currentTimeMillis();
            if (exp <= now || exp > now + MAX_HINT_MS) return;
            long elapsed = SystemClock.elapsedRealtime();
            for (Iterator<Long> it = seen.values().iterator(); it.hasNext();) {
                if (it.next() <= elapsed) it.remove();
            }
            if (seen.containsKey(id) || seen.size() >= MAX_SEEN) return;
            seen.put(id, elapsed + exp - now);
            discover.run();
        } catch (org.json.JSONException invalid) {
            // Le broker ne transmet aucun autre format.
        }
    }

    /** Autorise l'indice uniquement pour l'installation en cours, avec deux dates limites. */
    private boolean admitted() {
        return gate.permitsNetwork() && sameGeneration.getAsBoolean()
                && SystemClock.elapsedRealtime() < ticket.expiresElapsed
                && System.currentTimeMillis() < ticket.expiresAt;
    }

    /** Termine toute activité lorsque le ticket approche de son échéance locale. */
    private void expireTicket() { disconnect(); }

    /** Limite les reprises à cinq tentatives par réveil, avec gigue et sans repli automatique. */
    private void interrupted(WebSocket ws, boolean denied) {
        if (ws != socket) return;
        if (!BuildConfig.PUBLIC_ACQUISITION_003 && openedAt >= 0
                && SystemClock.elapsedRealtime() - openedAt >= 30_000L) attempts = 1;
        disconnect();
        if (denied || !admitted() || attempts >= MAX_ATTEMPTS) return;
        long cap = 2_000L << (attempts - 1);
        main.postDelayed(retry, cap / 2 + ThreadLocalRandom.current().nextLong(cap / 2));
    }

    /** Coupe l'admission, y compris les callbacks obsolètes et les reprises planifiées. */
    private void disconnect() {
        main.removeCallbacks(retry);
        main.removeCallbacks(expire);
        openedAt = -1L;
        WebSocket previous = socket;
        socket = null;
        if (previous != null) previous.cancel();
    }

    /** Libère le transport sans effacer les données métier du Companion. */
    @Override public void close() {
        closed = true;
        disconnect();
        client.dispatcher().executorService().shutdown();
        client.connectionPool().evictAll();
    }
}
