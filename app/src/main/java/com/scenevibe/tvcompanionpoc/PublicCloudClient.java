package com.scenevibe.tvcompanionpoc;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/**
 * Transport public anonyme côté humain, authentifié par possession côté TV.
 * Le bearer provient de TV-FIRST et reste dans AndroidKeyStore. Aucun cookie
 * humain, compte navigateur, redirect ou relâchement TLS n'est introduit.
 */
final class PublicCloudClient {
    /** Seul le transport réseau peut être remplacé dans les tests, pas les validateurs. */
    interface Transport {
        /** Retourne des octets bornés ; les erreurs ne doivent contenir aucun secret. */
        byte[] request(String action,JSONObject body,String token) throws Exception;

        /** Les ports historiques ne changent pas ; la progression est accessoire au transfert. */
        default byte[] request(String action,JSONObject body,String token,ManualTrackDownload005a progress) throws Exception {
            byte[] data=request(action,body,token);
            if(progress!=null){progress.downloading();progress.received(data.length);}
            return data;
        }
    }
    /** Signal de banc après réception d'octets sur le vrai flux HTTPS. */
    interface TransferObserver {
        /** Observe le premier bloc d'une ressource sans accéder au bearer ni aux octets. */
        void firstResourceBytes() throws Exception;
    }
    private static volatile TransferObserver ownedTransferObserver;

    /** Réservé au build debug du Viewer isolé et à son test d'interruption. */
    static void observeOwnedTransfer(TransferObserver observer) {
        if(!BuildConfig.DEBUG || !"https://scenevibe-product-consolidation001q2-viewe-git-6ef46d-archc-ode.vercel.app"
                .equals(BuildConfig.PUBLIC_VIEWER_ORIGIN))throw new IllegalStateException("OWNED_TRANSFER_ONLY");
        ownedTransferObserver=observer;
    }
    private final TvFirst008State state;
    private final Transport transport;
    private volatile TvCloudGate gate = TvCloudGate.UNRESTRICTED;

    /** Shares admission with the owning service without changing transport credentials. */
    void useGate(TvCloudGate gate) { this.gate = gate; }

    /** Separately admits each HTTP operation, including blocks and receipts. */
    private byte[] request(String action, JSONObject body, String token) throws Exception {
        gate.requireNetwork();
        return transport.request(action, body, token);
    }

    /** Réutilise l'identité chiffrée 008 dans son namespace public dédié. */
    PublicCloudClient(TvFirst008State state,Transport transport){this.state=state;this.transport=transport;}

    /** Implémentation HTTPS de l'APK signé : origine exacte, TLS natif, budgets et délais. */
    static final class Https implements Transport {
        private final String origin;
        private final boolean historical;
        private final boolean manual;
        /** Refuse une origine manquante, un chemin ou un port non qualifié avant tout socket. */
        Https(String origin){this(origin,false);}

        /** Choisit une famille de routes fixe sur l'origine historique compilée. */
        Https(String origin,boolean historical){
            this(origin,historical,false);
        }

        /** N'admet la sélection et les transferts 004-C que sur sa Preview exacte. */
        Https(String origin, boolean historical, boolean manual) {
            if(origin==null || !origin.matches("https://[A-Za-z0-9.-]+") || URI.create(origin).getHost()==null)
                throw new IllegalArgumentException("PUBLIC_CLOUD_UNCONFIGURED");
            if (manual && !origin.equals(BuildConfig.EVENT_004_GATEWAY)) throw new IllegalArgumentException("PUBLIC_CLOUD_UNCONFIGURED");
            this.origin=origin;this.historical=historical;
            this.manual=manual;
        }
        /** Envoie une action fermée et vérifie MIME, taille, longueur et octets chunked. */
        @Override public byte[] request(String action,JSONObject body,String token) throws Exception {
            return request(action,body,token,null);
        }

        /** Observateur optionnel des seuls octets médias effectivement lus. */
        @Override public byte[] request(String action,JSONObject body,String token,ManualTrackDownload005a progress) throws Exception {
            if(!(manual ? action.matches("device-selection|package|resource|receipt|validate-cache")
                    : action.matches("challenge|challenge-status|association|poll|package|resource|receipt|validate-cache|device-preferences|media-wait")))throw new IllegalArgumentException("PUBLIC_ROUTE_REFUSED");
            if (manual && token == null) throw new IllegalArgumentException("PUBLIC_PAIR_REQUIRED");
            if(historical && (action.startsWith("challenge") || token==null))
                throw new IllegalArgumentException("HISTORICAL_POSSESSION_REQUIRED");
            byte[] request=body.toString().getBytes(StandardCharsets.UTF_8);
            if(request.length>16_384)throw new IllegalArgumentException("PUBLIC_REQUEST_BUDGET");
            String route = manual ? "/api/event-driven004/" + (historical ? "historical-" : "viewer-")
                    : "/api/autonomous/" + (historical ? "historical-" : "");
            HttpsURLConnection connection=(HttpsURLConnection)URI.create(origin+route+action).toURL().openConnection();
            try{
                connection.setInstanceFollowRedirects(false);connection.setRequestMethod("POST");connection.setConnectTimeout(15_000);connection.setReadTimeout(60_000);
                connection.setRequestProperty("Origin",origin);connection.setRequestProperty("Content-Type","application/json");connection.setRequestProperty("Accept-Encoding","identity");
                if(token!=null)connection.setRequestProperty("Authorization","Bearer "+token);
                connection.setDoOutput(true);connection.setFixedLengthStreamingMode(request.length);
                SceneVibeNetwork005a.attempt("public-"+action);
                try(java.io.OutputStream output=connection.getOutputStream()){output.write(request);}
                int status=connection.getResponseCode();
                SceneVibeNetwork005a.reply("public-"+action,status);
                if(status!=200)throw new IllegalArgumentException("PUBLIC_HTTP_"+status);
                String expected=action.equals("resource")?"audio/mpeg":action.equals("package")?"application/vnd.scenevibe.public-multimedia+json":"application/json";
                String mime=connection.getContentType();if(mime==null || !expected.equals(mime.split(";",2)[0].trim()))throw new IllegalArgumentException("PUBLIC_HTTP_MIME");
                int maximum=action.equals("resource")?MultimediaDeliveryProfile.MAX_AUDIO:MultimediaDeliveryProfile.MAX_PROFILE;
                long length=connection.getContentLengthLong();if(length < -1 || length>maximum)throw new IllegalArgumentException("PUBLIC_HTTP_BUDGET");
                try(InputStream input=connection.getInputStream();ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
                    if(progress!=null)progress.downloading();
                    byte[] buffer=new byte[8192];for(int n;(n=input.read(buffer))!=-1;){
                        if(Thread.currentThread().isInterrupted() || bytes.size()+n>maximum)throw new IllegalArgumentException("PUBLIC_DOWNLOAD_CANCELLED");
                        TransferObserver observer=ownedTransferObserver;
                        if(observer!=null && n>0 && bytes.size()==0 && action.equals("resource")) {
                            ownedTransferObserver=null;
                            observer.firstResourceBytes();
                        }
                        bytes.write(buffer,0,n);
                        if(progress!=null)progress.received(n);
                    }
                    if(length>=0 && bytes.size()!=length)throw new IllegalArgumentException("PUBLIC_HTTP_TRUNCATED");return bytes.toByteArray();
                }
            }finally{connection.disconnect();}
        }
    }

    /** Expose seulement une copie de la génération et l'identifiant d'appareil, jamais le bearer. */
    JSONObject identity(){return state.read("identity");}
    /** Ajoute la possession à chaque requête sans permettre à un appelant de la remplacer. */
    byte[] bytes(String action,JSONObject extra) throws Exception {
        return bytes(action,extra,null);
    }

    /** Produit le même échange authentifié et projette localement le flux média lu. */
    byte[] bytes(String action,JSONObject extra,ManualTrackDownload005a progress) throws Exception {
        JSONObject id=identity();if(id==null)throw new IllegalStateException("PUBLIC_PAIR_REQUIRED");
        JSONObject body=new JSONObject(extra.toString()).put("deviceId",id.getString("deviceId")).put("generation",id.getString("generation"));
        if(progress==null)return request(action,body,state.token(id));
        gate.requireNetwork();
        return transport.request(action,body,state.token(id),progress);
    }
    /** Décode strictement les réponses de contrôle, séparément des paquets et des MP3. */
    JSONObject json(String action,JSONObject extra) throws Exception {return new JSONObject(TvFirst008Wire.utf8(bytes(action,extra)));}
    /** Démarre/reprend le même challenge chiffré jusqu'à son expiration explicite. */
    JSONObject challenge() throws Exception {
        JSONObject value=state.challenge("new");JSONObject body=new JSONObject(value.toString()).put("profile",TvFirst008Wire.PROFILE).put("challengeSecret",state.challengeSecret(value));
        JSONObject result=new JSONObject(TvFirst008Wire.utf8(request("challenge",body,null)));
        if(!value.getString("challengeId").equals(result.optString("challengeId")) || !result.optString("userCode").matches("[0-9]{6}"))throw new IllegalArgumentException("PUBLIC_CHALLENGE_REFUSED");
        state.write("displayChallenge",result);return result;
    }
    /** Ouvre le challenge HTTPS existant sans remplacer l’installation ni la possession de la TV. */
    JSONObject browserChallenge(JSONObject challenge) throws Exception {
        JSONObject result=json("challenge",challenge);
        if(!challenge.getString("challengeId").equals(result.optString("challengeId"))
                || !result.optString("userCode").matches("[0-9]{6}"))throw new IllegalArgumentException("PUBLIC_CHALLENGE_REFUSED");
        return result;
    }
    /** Vérifie la consommation du code sans importer ni écrire un nouveau credential TV. */
    boolean browserClaimed(JSONObject pending) throws Exception {
        JSONObject request=new JSONObject().put("challengeId",pending.getString("challengeId"))
                .put("challengeSecret",pending.getString("challengeSecret"));
        JSONObject result=new JSONObject(TvFirst008Wire.utf8(request("challenge-status",request,null)));
        if(!"claimed".equals(result.optString("status")))return false;
        JSONObject current=identity();
        if(current==null || !current.getString("deviceId").equals(result.optString("deviceId"))
                || !current.getString("generation").equals(result.optString("generation"))
                || result.has("deviceToken"))throw new IllegalArgumentException("PUBLIC_ASSOCIATION_MISMATCH");
        return true;
    }
    /** Seule la possession du secret TV reçoit le credential après saisie du code Web. */
    boolean finishChallenge() throws Exception {
        JSONObject c=state.read("challenge");if(c==null)return identity()!=null;
        JSONObject body=new JSONObject().put("challengeId",c.getString("challengeId")).put("challengeSecret",state.challengeSecret(c));
        JSONObject result=new JSONObject(TvFirst008Wire.utf8(request("challenge-status",body,null)));
        if("expired".equals(result.optString("status"))){state.write("challenge",null);state.write("displayChallenge",null);return false;}
        if(!"claimed".equals(result.optString("status")))return false;
        state.claimed(result);state.write("publicGrant",new JSONObject().put("expiresAt",result.getString("consentExpiresAt")));
        state.write("displayChallenge",null);return true;
    }
    /** Valide toute la liaison après redémarrage, sans redemander un code ni consentement utilisateur. */
    void validate(PublicCatalogueCandidate.Binding binding) throws Exception {
        JSONObject input = new JSONObject().put("trackId",binding.track).put("revisionId",binding.revision).put("packageSha256",binding.digest);
        if (transport instanceof Https && ((Https)transport).manual) input.put("commandId", binding.command);
        JSONObject result=json("validate-cache",input);
        if(!"VALIDATED".equals(result.optString("status")) || !binding.device.equals(result.optString("deviceId"))
                || !binding.generation.equals(result.optString("generation")) || !binding.track.equals(result.optString("trackId"))
                || !binding.revision.equals(result.optString("revisionId")) || !binding.digest.equals(result.optString("packageSha256")))throw new IllegalArgumentException("PUBLIC_CACHE_AUTHORITY_REFUSED");
    }
    /** Une commande ne devient un reçu qu'après le vrai commit local ou les préférences appliquées. */
    void receipt(PublicCatalogueCandidate.Binding binding,String status) throws Exception {
        receipt(binding,status,null,null);
    }
    /** Le reçu d'armement automatique porte les deux choix effectivement appliqués. */
    void receipt(PublicCatalogueCandidate.Binding binding,String status,Boolean text,Boolean audio) throws Exception {
        JSONObject body=new JSONObject().put("commandId",binding.command).put("revisionId",binding.revision).put("packageSha256",binding.digest).put("state",status);
        if(binding.version>=0)body.put("expectedVersion",binding.version);
        if(text!=null && audio!=null)body.put("text",text).put("audio",audio);
        JSONObject value=json("receipt",body);
        PublicCatalogueCandidate.Binding received=new PublicCatalogueCandidate.Binding(value,binding.device,binding.generation,0);
        if(!binding.same(received) || !status.equals(value.optString("state")))throw new IllegalArgumentException("PUBLIC_RECEIPT_MISMATCH");
    }
    /** Signale un différé MEDIA sans déclarer un cache installé ou un rendu actif. */
    void mediaWait(PublicCatalogueCandidate.Binding binding,String reason) throws Exception {
        JSONObject body=new JSONObject().put("commandId",binding.command).put("revisionId",binding.revision)
                .put("packageSha256",binding.digest).put("expectedVersion",binding.version).put("waitReason",reason);
        JSONObject received=json("media-wait",body);
        if(!"WAITING".equals(received.optString("status")) || !binding.command.equals(received.optString("commandId"))
                || !reason.equals(received.optString("waitReason")))
            throw new IllegalArgumentException("PUBLIC_WAIT_RECEIPT_MISMATCH");
    }

}
