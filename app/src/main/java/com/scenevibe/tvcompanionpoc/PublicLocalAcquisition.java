package com.scenevibe.tvcompanionpoc;

import android.content.Context;
import org.json.JSONObject;

/**
 * Preuve locale d'une acquisition publique. Le pointeur d'acquisition est
 * authentifié par AndroidKeyStore et indépendant des credentials de livraison.
 * Un autre ensemble peut attendre un reçu sans remplacer le dernier acquis.
 */
final class PublicLocalAcquisition {
    private static final String KEY = "public.acquire.003";
    private static final String LEGACY_KEY = "public.acquire.005.previous";
    private static final String FORMAT = "scenevibe.public-acquisition.v1";

    /** Dossier immuable et liaison complète du reçu confirmé. */
    static final class Receipt {
        final PublicCatalogueCandidate.Binding binding;
        final String directory;
        final boolean historical;
        final boolean verifiedLegacy;

        /** Valide la forme du pointeur, en ignorant seulement l'échéance de la commande passée. */
        Receipt(JSONObject value) throws Exception {
            MultimediaDeliveryProfile.closed(value, "format", "directory", "binding", "historical", "verifiedLegacy");
            MultimediaDeliveryProfile.require(FORMAT.equals(value.getString("format")), "PUBLIC_ACQUISITION_FORMAT");
            directory = value.getString("directory");
            MultimediaDeliveryProfile.require(MultimediaCacheDirectories.isSet(directory), "PUBLIC_ACQUISITION_DIRECTORY");
            JSONObject bound = value.getJSONObject("binding");
            binding = new PublicCatalogueCandidate.Binding(bound, TvFirst008Wire.uuid(bound.getString("deviceId")),
                    TvFirst008Wire.uuid(bound.getString("generation")), 0);
            historical = value.getBoolean("historical");
            verifiedLegacy = value.getBoolean("verifiedLegacy");
        }

        /** Identifie le dossier et son contenu, en ignorant les états mutables des commandes. */
        boolean matches(PublicMultimediaCache.Prepared prepared) {
            return prepared != null && binding.same(prepared.binding) && directory.equals(prepared.directory.getName());
        }
    }

    private final SecretStore secrets;
    private Context context;
    private volatile Receipt selected;
    private boolean loaded;

    /** Un magasin par service, partagé par les deux autorités publiques. */
    PublicLocalAcquisition(Context context) {
        this(new SecretStore.AndroidKeyStoreSecretStore(context));
        this.context = context.getApplicationContext();
    }

    /** Frontière de persistance injectable pour les bancs hors réseau. */
    PublicLocalAcquisition(SecretStore secrets) { this.secrets = secrets; }

    /** Indice de démarrage uniquement, sans accorder de droit ni ouvrir un credential Cloud. */
    static boolean canRestore(Context context) {
        return new SecretStore.AndroidKeyStoreSecretStore(context).contains(KEY);
    }

    /** Déchiffre le dernier acquis sur le worker. Une preuve corrompue ferme la lecture. */
    synchronized Receipt read() throws Exception {
        if (!loaded) {
            String stored = secrets.get(KEY);
            selected = stored == null ? null : new Receipt(new JSONObject(stored));
            loaded = true;
        }
        return selected;
    }

    /** Consulte la sélection validée sans I/O ni verrou de téléchargement sur le Looper MEDIA. */
    boolean selected(PublicMultimediaCache.Prepared prepared) {
        Receipt receipt = selected;
        return receipt != null && receipt.matches(prepared);
    }

    /** Publie seulement après succès du reçu Cloud, ou lecture du marqueur historique post-armement. */
    synchronized void confirm(PublicMultimediaCache.Prepared prepared, boolean historical, boolean legacy) throws Exception {
        if (legacy && read()!=null) return;
        if (BuildConfig.PROTOTYPE_005 && context != null) preservePrevious();
        JSONObject data = new JSONObject().put("format", FORMAT).put("directory", prepared.directory.getName())
                .put("binding", prepared.binding.json()).put("historical", historical).put("verifiedLegacy", legacy);
        Receipt receipt = new Receipt(data);
        if (!secrets.put(KEY, data.toString()) || !data.toString().equals(secrets.get(KEY)))
            throw new IllegalStateException("PUBLIC_ACQUISITION_NOT_DURABLE");
        selected = receipt;
        loaded = true;
    }

    /** Conserve la preuve chiffrée v43 avant de publier le premier pointeur 005. */
    private void preservePrevious() throws Exception {
        Receipt previous = read();
        if (previous == null || !PublicCompanionOwner.retainLegacyGeneration(context, previous.binding.generation)
                || secrets.contains(LEGACY_KEY)) return;
        String old = secrets.get(KEY);
        if (old == null || !secrets.put(LEGACY_KEY, old) || !old.equals(secrets.get(LEGACY_KEY)))
            throw new IllegalStateException("PUBLIC_ACQUISITION_PREVIOUS_NOT_DURABLE");
    }

    /** La v43 écrivait viewer=true uniquement après un état Cloud cached/armed et l'armement confirmé. */
    static boolean legacyMatches(JSONObject preference, PublicCatalogueCandidate.Binding binding) {
        return preference != null && Boolean.TRUE.equals(preference.opt("viewer"))
                && preference.opt("text") instanceof Boolean && preference.opt("audio") instanceof Boolean
                && binding.command.equals(preference.optString("commandId"));
    }
}
