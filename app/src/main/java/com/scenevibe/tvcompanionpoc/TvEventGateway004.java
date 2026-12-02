package com.scenevibe.tvcompanionpoc;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.json.JSONObject;

/**
 * Port de qualification 004. Réemploie chaque namespace TV-FIRST et n'envoie
 * ses preuves qu'à l'origine SceneVibe dédiée. Le broker ne reçoit qu'un ticket.
 */
final class TvEventGateway004 implements AutoCloseable {
    private static final String PROTOTYPE_005_PREVIEW =
            "https://scenevibe-operator-disposable-git-work-scenevi-799196-archc-ode.vercel.app";
    static final String BROKER = "wss://snowy-darkness-cc96.pierredenisfr.workers.dev/listen";
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final int RESPONSE_LIMIT = 1_048_576;
    private static final long MAX_RESUME_MS = 7L * 24L * 60L * 60L * 1_000L;
    private final String origin;
    private final TvCloudGate gate;
    private final SecretStore ticketStore;
    private final Object ticketsLock = new Object();
    private final ScheduledExecutorService ticketBatch = Executors.newSingleThreadScheduledExecutor();
    private final Map<TvEventChannel.Scope, Admission> pending = new EnumMap<>(TvEventChannel.Scope.class);
    private boolean closed;
    private final OkHttpClient client = new OkHttpClient.Builder().followRedirects(false)
            .followSslRedirects(false).retryOnConnectionFailure(false)
            .callTimeout(12, TimeUnit.SECONDS).build();

    /** Lie une attente au seul credential local de son autorité. */
    private static final class Admission {
        final TvFirst008State state;
        final JSONObject binding;
        final CompletableFuture<TvEventChannel.Ticket> result = new CompletableFuture<>();

        /** Capture la génération nécessaire à cette ouverture. */
        Admission(TvFirst008State state, JSONObject binding) {
            this.state = state;
            this.binding = binding;
        }
    }

    /** Limite les credentials persistés au seul Preview désigné. */
    TvEventGateway004(String origin, TvCloudGate gate, SecretStore ticketStore) {
        if (BuildConfig.PROTOTYPE_005
                ? !BuildConfig.EVENT_004_GATEWAY.equals(origin) || !PROTOTYPE_005_PREVIEW.equals(origin)
                : !origin.matches("https://scenevibe-operator-disposable-[a-z0-9]+-archc-ode\\.vercel\\.app"))
            throw new IllegalArgumentException("SCENEVIBE_004_GATEWAY");
        this.origin = origin;
        this.gate = gate;
        this.ticketStore = ticketStore;
    }

    /** Conserve la représentation serveur de chacune des trois autorités. */
    private static String key(TvEventChannel.Scope scope) { return scope.name().toLowerCase(Locale.ROOT); }

    /** Réutilise le bearer local et valide les bornes de l'ouverture sans demander d'appairage. */
    TvEventChannel.Ticket ticket(TvEventChannel.Scope scope, TvFirst008State state, JSONObject binding, boolean replace) throws Exception {
        Admission admission = new Admission(state, binding);
        if (!replace) {
            TvEventChannel.Ticket saved = storedTicket(scope, admission);
            if (saved != null) return saved;
        }
        synchronized (ticketsLock) {
            if (closed || pending.containsKey(scope)) throw new IllegalStateException("EVENT_004_UNAVAILABLE");
            if (pending.isEmpty()) ticketBatch.schedule(this::issueBatch, 150, TimeUnit.MILLISECONDS);
            pending.put(scope, admission);
        }
        return admission.result.get(13, TimeUnit.SECONDS);
    }

    /** Lie un ticket stocké à l'origine et à la même association chiffrée, même après redémarrage. */
    private TvEventChannel.Ticket storedTicket(TvEventChannel.Scope scope, Admission admission) throws Exception {
        String raw = ticketStore.get("event004b." + key(scope));
        if (raw == null) return null;
        JSONObject record = new JSONObject(raw);
        if (!origin.equals(record.optString("origin")) || !admission.binding.optString("deviceId").equals(record.optString("deviceId"))
                || !admission.binding.optString("generation").equals(record.optString("generation"))
                || !unchanged(admission.state, admission.binding)) return null;
        JSONObject proof = record.optJSONObject("proof");
        if (proof == null || proof.optLong("sessionUntil") <= System.currentTimeMillis())
            throw new IllegalStateException("EVENT_004_ASSOCIATION_EXPIRED");
        return verifiedTicket(proof, admission);
    }

    /** Persiste la réponse sans modifier les préférences, l'identité ni le cache de Track. */
    private void saveTicket(TvEventChannel.Scope scope, Admission admission, JSONObject proof) throws Exception {
        JSONObject record = new JSONObject().put("origin", origin)
                .put("deviceId", admission.binding.getString("deviceId"))
                .put("generation", admission.binding.getString("generation"))
                .put("proof", proof == null ? JSONObject.NULL : proof);
        if (!ticketStore.put("event004b." + key(scope), record.toString()))
            throw new IllegalStateException("EVENT_004_TICKET_DURABILITY");
    }

    /** Regroupe les ouvertures simultanées et laisse chaque refus dans sa seule autorité. */
    private void issueBatch() {
        Map<TvEventChannel.Scope, Admission> batch = new EnumMap<>(TvEventChannel.Scope.class);
        synchronized (ticketsLock) {
            if (closed) return;
            batch.putAll(pending);
            pending.clear();
        }
        JSONObject payload = new JSONObject();
        try {
            for (Map.Entry<TvEventChannel.Scope, Admission> item : batch.entrySet()) {
                Admission admission = item.getValue();
                try { payload.put(key(item.getKey()), possession(admission.state, admission.binding)); }
                catch (Exception denied) { admission.result.completeExceptionally(denied); }
            }
            if (payload.length() == 0) return;
            JSONObject response = request("tickets", payload);
            for (Map.Entry<TvEventChannel.Scope, Admission> item : batch.entrySet()) {
                Admission admission = item.getValue();
                if (admission.result.isDone()) continue;
                try {
                    JSONObject row = response.optJSONObject(key(item.getKey()));
                    JSONObject proof = admitted(response, item.getKey());
                    if (row != null && "denied".equals(row.optString("state")) && unchanged(admission.state, admission.binding))
                        saveTicket(item.getKey(), admission, null);
                    TvEventChannel.Ticket ticket = verifiedTicket(proof, admission);
                    if (proof.optBoolean("resume")) saveTicket(item.getKey(), admission, proof);
                    admission.result.complete(ticket);
                }
                catch (Exception denied) { admission.result.completeExceptionally(denied); }
            }
        } catch (Exception unavailable) {
            for (Admission admission : batch.values()) admission.result.completeExceptionally(unavailable);
        }
    }

    /** Vérifie le seul ticket promis à cette génération et à l'origine propriétaire. */
    private TvEventChannel.Ticket verifiedTicket(JSONObject result, Admission admission) throws Exception {
        JSONObject binding = admission.binding;
        if (result == null || !unchanged(admission.state, binding)) throw new IllegalStateException("EVENT_004_UNAVAILABLE");
        boolean reusable = Boolean.TRUE.equals(result.opt("resume"));
        if (reusable) MultimediaDeliveryProfile.closed(result, "endpoint", "ticket", "connectUntil", "sessionUntil", "resume");
        else MultimediaDeliveryProfile.closed(result, "endpoint", "ticket", "connectUntil", "sessionUntil");
        String token = result.getString("ticket");
        long connect = result.getLong("connectUntil");
        long session = result.getLong("sessionUntil");
        long now = System.currentTimeMillis();
        if (!BROKER.equals(result.getString("endpoint")) || !token.matches("[A-Za-z0-9+/]{1,720}\\.[a-f0-9]{64}")
                || connect <= now || connect > now + (reusable ? MAX_RESUME_MS : 120_000L)
                || session < connect || session > 9_007_199_254_740_991L || reusable && session != connect)
            throw new IllegalArgumentException("EVENT_004_TICKET_REFUSED");
        return new TvEventChannel.Ticket("Bearer " + token, connect, session,
                binding.getString("deviceId"), binding.getString("generation"));
    }

    /** Lit une fois les boîtes des autorités demandées et ignore les réponses pour une ancienne identité. */
    Map<TvEventChannel.Scope, JSONObject> wake(Map<TvEventChannel.Scope, TvFirst008State> sources) throws Exception {
        return readMailbox("wake", sources);
    }

    /** Lit une fois la boîte sur action du spectateur, sans ticket ni canal Cloudflare. */
    Map<TvEventChannel.Scope, JSONObject> inbox(Map<TvEventChannel.Scope, TvFirst008State> sources) throws Exception {
        return readMailbox("inbox", sources);
    }

    /** Vérifie chaque identité avant et après la lecture groupée des autorités. */
    private Map<TvEventChannel.Scope, JSONObject> readMailbox(String phase, Map<TvEventChannel.Scope, TvFirst008State> sources) throws Exception {
        Map<TvEventChannel.Scope, JSONObject> snapshots = new EnumMap<>(TvEventChannel.Scope.class);
        Map<TvEventChannel.Scope, JSONObject> delivered = new EnumMap<>(TvEventChannel.Scope.class);
        JSONObject payload = new JSONObject();
        for (Map.Entry<TvEventChannel.Scope, TvFirst008State> item : sources.entrySet()) {
            try {
                JSONObject identity = item.getValue().read("identity");
                if (identity != null) {
                    payload.put(key(item.getKey()), possession(item.getValue(), identity));
                    snapshots.put(item.getKey(), identity);
                }
            } catch (Exception refused) {
                // Ne pas déplacer le credential d'une autre autorité pour remplacer celui-ci.
            }
        }
        if (snapshots.isEmpty()) return delivered;
        JSONObject response = request(phase, payload);
        for (Map.Entry<TvEventChannel.Scope, JSONObject> item : snapshots.entrySet()) {
            JSONObject value = admitted(response, item.getKey());
            if (value != null && unchanged(sources.get(item.getKey()), item.getValue())) delivered.put(item.getKey(), value);
        }
        return delivered;
    }

    /** Compare appareil et génération sans modifier leur persistance ni leurs cookies navigateur. */
    static boolean unchanged(TvFirst008State state, JSONObject previous) {
        JSONObject current = state.read("identity");
        return current != null && previous.optString("deviceId").equals(current.optString("deviceId"))
                && previous.optString("generation").equals(current.optString("generation"));
    }

    /** Résout le credential original lié à la même identité au moment du départ. */
    private static JSONObject possession(TvFirst008State state, JSONObject binding) throws Exception {
        if (!unchanged(state, binding)) throw new IllegalStateException("EVENT_004_GENERATION_CHANGED");
        return new JSONObject().put("deviceId", TvFirst008Wire.uuid(binding.getString("deviceId")))
                .put("generation", TvFirst008Wire.uuid(binding.getString("generation"))).put("token", state.token(binding));
    }

    /** Distingue une lecture valide d'un refus ou d'une panne sans fabriquer de boîte vide. */
    private static JSONObject admitted(JSONObject response, TvEventChannel.Scope scope) {
        JSONObject item = response.optJSONObject(key(scope));
        return item != null && "read".equals(item.optString("state")) ? item.optJSONObject("inbox") : null;
    }

    /** Télécharge un JSON borné, sans redirection et sans accès réseau si la TV dort. */
    private JSONObject request(String phase, JSONObject data) throws Exception {
        gate.requireNetwork();
        Request request = new Request.Builder().url(origin + "/api/event-driven004/" + phase)
                .header("Origin", origin).post(RequestBody.create(data.toString(), JSON)).build();
        String transport="inbox".equals(phase)?"inbox":"gateway";
        SceneVibeNetwork005a.attempt(transport);
        try (Response response = client.newCall(request).execute()) {
            SceneVibeNetwork005a.reply(transport,response.code());
            if (!response.isSuccessful() || response.body() == null || response.body().contentLength() > RESPONSE_LIMIT)
                throw new IllegalStateException("EVENT_004_HTTP_" + response.code());
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = response.body().byteStream()) {
                byte[] chunk = new byte[4096];
                for (int size; (size = in.read(chunk)) != -1;) {
                    gate.requireNetwork();
                    if (out.size() + size > RESPONSE_LIMIT) throw new IllegalStateException("EVENT_004_JSON_LIMIT");
                    out.write(chunk, 0, size);
                }
            }
            return new JSONObject(TvFirst008Wire.utf8(out.toByteArray()));
        }
    }

    /** Annule les seules opérations réseau du canal, sans effacer la possession. */
    @Override public void close() {
        synchronized (ticketsLock) {
            closed = true;
            for (Admission admission : pending.values()) admission.result.cancel(false);
            pending.clear();
        }
        ticketBatch.shutdownNow();
        client.dispatcher().cancelAll();
        client.connectionPool().evictAll();
        client.dispatcher().executorService().shutdown();
    }
}
