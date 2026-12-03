package com.scenevibe.tvcompanionpoc;

import android.os.Handler;
import android.os.SystemClock;
import java.net.URI;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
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

    /** Charge un ticket jetable avec le credential de TV déjà présent dans le magasin. */
    interface TicketIssuer {
        /** Interroge l'autorité seulement au départ d'une nouvelle connexion. */
        Ticket request(boolean replace) throws Exception;
    }

    /** Ticket synthétique provisionné en mémoire par la composition de qualification. */
    static final class Ticket {
        final String authorization;
        final long connectUntil;
        final long expiresAt;
        final long expiresElapsed;
        final String generation;
        final String deviceId;

        /** Capture la borne monotone pour interdire toute prolongation due à l'horloge système. */
        Ticket(String authorization, long expiresAt, String deviceId, String generation) {
            this(authorization, expiresAt, expiresAt, deviceId, generation, 7_200_000L);
        }

        /** Distingue l'ouverture courte de la durée réelle du consentement, sans plafond de 24 h. */
        Ticket(String authorization, long connectUntil, long sessionUntil, String deviceId, String generation) {
            this(authorization, connectUntil, sessionUntil, deviceId, generation, Long.MAX_VALUE);
        }

        /** Calcule l'échéance locale à partir des bornes utilisées par chaque composition. */
        private Ticket(String authorization, long connectUntil, long sessionUntil, String deviceId, String generation, long cap) {
            this.authorization = authorization;
            this.connectUntil = connectUntil;
            this.expiresAt = sessionUntil;
            this.generation = generation;
            this.deviceId = deviceId;
            this.expiresElapsed = SystemClock.elapsedRealtime()
                    + Math.min(cap, Math.max(0L, sessionUntil - System.currentTimeMillis()));
        }
    }

    private final Handler main;
    private final TvCloudGate gate;
    private final OkHttpClient client = new OkHttpClient.Builder()
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
            .connectTimeout(5, TimeUnit.SECONDS).pingInterval(25, TimeUnit.SECONDS).build();
    private final String endpoint;
    private Ticket ticket;
    private final TicketIssuer issuer;
    private final ExecutorService ticketWorker;
    private final Runnable discover;
    private final Runnable afterOpen;
    private final java.util.function.BooleanSupplier sameGeneration;
    private final Runnable retry = this::connect;
    private final Runnable expire = this::expireTicket;
    private final Map<String, Long> seen = new LinkedHashMap<>();
    private WebSocket socket;
    private int attempts;
    private long openedAt = -1L;
    private boolean closed;
    private long attemptVersion;
    private boolean refreshUsed;
    private boolean replaceTicket;

    /** Lie un récepteur à son unique canal, sans accès au renderer ni au cache. */
    TvEventChannel(Handler main, TvCloudGate gate, String endpoint, Ticket ticket,
                   java.util.function.BooleanSupplier sameGeneration, Runnable discover) {
        this(main, gate, endpoint, ticket, null, sameGeneration, discover, discover);
    }

    /** Compose le canal 004 avec émission à la reconnexion et l'unique rattrapage après abonnement. */
    TvEventChannel(Handler main, TvCloudGate gate, String endpoint, TicketIssuer issuer,
                   java.util.function.BooleanSupplier sameGeneration, Runnable afterOpen, Runnable discover) {
        this(main, gate, endpoint, null, issuer, sameGeneration, afterOpen, discover);
    }

    /** Vérifie l'origine avant d'admettre un ticket synthétique ou une capacité demandée à l'autorité. */
    private TvEventChannel(Handler main, TvCloudGate gate, String endpoint, Ticket ticket, TicketIssuer issuer,
                   java.util.function.BooleanSupplier sameGeneration, Runnable afterOpen, Runnable discover) {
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
        this.issuer = issuer;
        this.ticketWorker = issuer == null ? null : Executors.newSingleThreadExecutor();
        this.sameGeneration = sameGeneration;
        this.afterOpen = afterOpen;
        this.discover = discover;
    }

    /** Nettoie les tentatives en veille et répartit le premier essai après réveil. */
    void powerChanged(boolean standby) {
        powerChanged(standby, standby ? 0 : ThreadLocalRandom.current().nextLong(1_500L));
    }

    /** Réutilise la même gigue pour les autorités réveillées sur une seule TV. */
    void powerChanged(boolean standby, long openingDelay) {
        disconnect();
        if (!standby && !closed) {
            attempts = 0;
            refreshUsed = false;
            replaceTicket = false;
            main.postDelayed(retry, openingDelay);
        }
    }

    /** Ouvre le canal si la génération, l'énergie et la fenêtre du ticket le permettent. */
    private void connect() {
        if (closed || socket != null || !canConnect() || attempts >= MAX_ATTEMPTS) return;
        attempts++;
        if (issuer != null) {
            long version = ++attemptVersion;
            boolean replace = replaceTicket;
            replaceTicket = false;
            ticketWorker.execute(() -> fetchTicket(version, replace));
        } else startSocket();
    }

    /** Rejette une réponse devenue obsolète après une veille ou un changement de génération. */
    private void fetchTicket(long version, boolean replace) {
        Ticket issued;
        try { issued = issuer.request(replace); }
        catch (Exception unavailable) { issued = null; }
        Ticket answer = issued;
        main.post(() -> {
            if (version != attemptVersion || closed || !canConnect()) return;
            ticket = answer;
            if (ticket == null || System.currentTimeMillis() >= ticket.connectUntil) scheduleRetry();
            else startSocket();
        });
    }

    /** Ouvre uniquement une socket fraîche avec la capacité lue sur le worker. */
    private void startSocket() {
        if (!admitted() || System.currentTimeMillis() >= ticket.connectUntil) {
            if (issuer != null) scheduleRetry();
            return;
        }
        Request request = new Request.Builder().url(endpoint).header("Authorization", ticket.authorization).build();
        socket = client.newWebSocket(request, new WebSocketListener() {
            /** Rattrape un signal perdu après reconnexion. */
            @Override public void onOpen(WebSocket ws, Response response) {
                String pending = response.header("x-scenevibe-pending");
                main.post(() -> opened(ws, pending));
            }
            /** Livre seulement un message texte provenant de la connexion courante. */
            @Override public void onMessage(WebSocket ws, String text) { main.post(() -> receive(ws, text)); }
            /** Ferme la connexion courante et privilégie le backoff. */
            @Override public void onClosing(WebSocket ws, int code, String reason) {
                main.post(() -> interrupted(ws, code == 1008));
            }
            /** Distingue un refus d'autorité d'une erreur de transport. */
            @Override public void onFailure(WebSocket ws, Throwable error, Response response) {
                int status = response == null ? 0 : response.code();
                main.post(() -> rejected(ws, status));
            }
        });
    }

    /** Confirme l'admission à la livraison et prépare une expiration locale unique. */
    private void opened(WebSocket ws, String pending) {
        if (ws != socket) return;
        if (!admitted()) { disconnect(); return; }
        main.postDelayed(expire, Math.max(1L, ticket.expiresElapsed - SystemClock.elapsedRealtime()));
        openedAt = SystemClock.elapsedRealtime();
        // Le banc 004 conserve son rappel. La reprise 004-B ne lit que si l'ouverture contient un indice.
        if (afterOpen != null) afterOpen.run();
        if (pending != null) receive(ws, pending, true);
    }

    /** Rejette un signal obsolète, rejoué ou hors schéma avant toute récupération HTTPS. */
    private void receive(WebSocket ws, String text) {
        receive(ws, text, false);
    }

    /** Une reprise peut retenter un indice dont la récupération précédente a été interrompue. */
    private void receive(WebSocket ws, String text, boolean recovery) {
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
            if (!recovery && (seen.containsKey(id) || seen.size() >= MAX_SEEN)) return;
            if (seen.size() >= MAX_SEEN && !seen.containsKey(id)) seen.remove(seen.keySet().iterator().next());
            seen.put(id, elapsed + exp - now);
            discover.run();
        } catch (org.json.JSONException invalid) {
            // Le broker ne transmet aucun autre format.
        }
    }

    /** Autorise une seule réémission après rotation de clé et maintient l'interdiction lors d'une révocation. */
    private void rejected(WebSocket ws, int status) {
        if (ws != socket) return;
        if (status == 401 && issuer != null && !refreshUsed) {
            refreshUsed = true;
            replaceTicket = true;
            interrupted(ws, false);
            return;
        }
        interrupted(ws, status == 401 || status == 403);
    }

    /** Réarme seulement une socket coupée lorsqu'Android signale un nouveau réseau utilisable. */
    void networkAvailable(long openingDelay) {
        if (socket == null && canConnect() && !closed) powerChanged(false, openingDelay);
    }

    /** Autorise l'indice uniquement pour l'installation en cours, avec deux dates limites. */
    private boolean admitted() {
        return ticket != null && canConnect()
                && SystemClock.elapsedRealtime() < ticket.expiresElapsed
                && System.currentTimeMillis() < ticket.expiresAt;
    }

    /** Avant émission, seule la possession locale et l'admission réseau sont nécessaires. */
    private boolean canConnect() {
        return gate.permitsNetwork() && sameGeneration.getAsBoolean();
    }

    /** Termine toute activité lorsque le ticket approche de son échéance locale. */
    private void expireTicket() { disconnect(); }

    /** Limite les reprises à cinq tentatives par réveil, avec gigue et sans repli automatique. */
    private void interrupted(WebSocket ws, boolean denied) {
        if (ws != socket) return;
        if (!BuildConfig.PUBLIC_ACQUISITION_003 && openedAt >= 0
                && SystemClock.elapsedRealtime() - openedAt >= 30_000L) attempts = 1;
        disconnect();
        if (denied || !(issuer == null ? admitted() : canConnect())) return;
        scheduleRetry();
    }

    /** Applique un nombre borné d'essais au seul cycle réveillé. */
    private void scheduleRetry() {
        if (attempts >= MAX_ATTEMPTS || !canConnect()) return;
        long cap = 2_000L << (attempts - 1);
        main.postDelayed(retry, cap / 2 + ThreadLocalRandom.current().nextLong(cap / 2));
    }

    /** Coupe l'admission, y compris les callbacks obsolètes et les reprises planifiées. */
    private void disconnect() {
        attemptVersion++;
        if (issuer != null) ticket = null;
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
        if (ticketWorker != null) ticketWorker.shutdownNow();
        client.dispatcher().executorService().shutdown();
        client.connectionPool().evictAll();
    }
}
