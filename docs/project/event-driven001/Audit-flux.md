# B. Du bouton à la restitution

Références Cloud a374236799ff353ae5ec4d8d7d011e762a253a87 et Android 9c2f42ce47881924d29809dadf4584a6906226ac. Les différences de déploiement sont recensées dans 001-D. Le nouveau banc ne contacte pas les origines Sony. La qualification physique v43 demeure celle du propriétaire.

| Parcours | Geste et transport | Autorité et transaction durable | Lecture et preuve |
|---|---|---|---|
| PC, public autonome | apps/web/app/autonome/public-viewer-controls.tsx, PublicViewerControls.send et post, POST /api/autonomous/viewer-send | apps/web/app/api/autonomous/[action]/route.ts → packages/cloud/src/autonomous001/service.ts, viewerSend et issueDownload. Origine, session navigateur, TV, génération et publication sont vérifiées. PostgresAutonomousCommandStore.issue écrit la commande et l'intention automatique dans un seul statement idempotent. | PublicCompanionOwner.step lit poll, puis package et resource, valide le cache et enregistre les reçus par CAS de version. |
| QR smartphone et PC Q2 | apps/autonomous-qualification/app/[[...path]]/page.tsx → TrackDownloadPage, /t/{trackId}, même PublicViewerControls et POST viewer-q2-send | bridgeSend lie l'intention, session, génération, Track, révision, empreinte et échéance. Source et Récepteur passent par /api/autonomous/q2-bridge-source et cloud-bridge001.ts. | poll, validate-cache, paquet, AUDIO, cached puis armed. viewer-status indique la progression réelle ; le POST navigateur ne confirme pas l'arrivée. |
| Public historique | /autonome ou fiche historique, PublicViewerControls en mode historical et POST historical-viewer-send | La route de qualification retire le préfixe et choisit la composition historique. Journal historical_viewer_tv_commands et livraison distincts. | PublicCompanionOwner historique appelle historical-poll, historical-package, historical-validate-cache et historical-receipt. |
| Studio privé | StudioPrivateDeliveryPanel → privateDeliveryAction, POST /api/v1/studio-private/projects/{id}/revisions/{rev}/send | q2OwnerRoute → PrivateStudioDelivery.request. Consentement, self-assign, préparation et publication privée contrôlés ; transaction avec FOR UPDATE appareil/grant et INSERT idempotent q2_private_requests. | StudioPrivateReceiver appelle GET /api/v1/devices/{id}/multimedia/inbox ; états DEFERRED, DOWNLOADING, CACHE_CONFIRMED. Session et identité publiques ne confèrent aucun droit privé. |

L'événement existe déjà au commit de la commande. Aucun abonnement Android aux commandes, worker d'outbox ni signal adressé dans ces parcours. Une réponse HTTP suit une requête existante. L'UUID d'intention, l'autorité Neon et le CAS des reçus restent les invariants.

```mermaid
sequenceDiagram
    participant W as PC, smartphone ou Studio
    participant R as Autorité HTTPS
    participant N as Neon
    participant T as Companion
    W->>R: Geste explicite et destination
    R->>N: Commit de la commande
    R-->>W: Demande acceptée
    T->>R: Poll authentifié
    R->>N: Lire la commande éligible
    R-->>T: Manifeste et autorisations
    T->>R: Paquet, ressources et reçus
```

| Boucle | Cadence de référence et déclencheur |
|---|---|
| TV, trois propriétaires | TvCloudPowerMonitor combine écran et interactivité, TvCloudPollScheduler traite la veille et le réveil, TvCloudGate protège les transports. TvCloudPollingPolicy : 130 s repos, 10 s actif, 3 s progression. Interrogation immédiate au réveil. |
| Association et erreurs | PublicCompanionOwner à 1,5 s lorsque le code est affiché, backoff jusqu'à 120 s ; StudioPrivateReceiver à 2 s lors de son code. |
| Cache public | Bibliothèque recontrôlée sous condition à 120 s ; prévalidation et révision à l'occasion du poll, octets conservés localement. |
| Variante /api/v1 d'origine | OverlayService instancie CloudControlClient selon profil et activation, boucle distincte à partir de 15 s et backoff jusqu'à 120 s hors du TvCloudGate de PublicCompanionService. Le rôle et la présence effective Sony restent à mesurer séparément de l'API privée Q2. |
| Viewer historique et public | viewer.tsx : 1,5 s actif et 60 s visible au repos. PublicViewerControls : 3,5 s en attente et 60 s au repos. |
| Studio privé | 9 s si demande vivante et publication non expirée, 60 s visible sinon. Lecture initiale de l'inventaire TV. |
| Web partagé | visible-polling.ts annule ou suspend en onglet masqué, perte de réseau ou démontage ; une lecture en cours maximum. Les minuteries d'enregistrement et de média local ne sont pas des polls Cloud. |

Le temps de lecture entre deux polls n'indique pas une activité distante utile. Limiter le suivi Web à l'opération bornée, puis au geste, retour au premier plan ou à une notification de statut. Vérifier les associations, transitions J et états demandés/confirmés. Pour /api/v1, identifier l'activation réellement utilisée avec télémétrie locale expurgée et conserver la variante tant que ses usages ne sont pas qualifiés.

## Stockage et conservation des autorisations

Neon porte commandes, droits, révisions et métadonnées/références. Les artefacts de contenu et fichiers audio passent par le stockage objet R2 selon la projection et la configuration. remoteQ2Bridge effectue des appels signés à la Source pour des gardes et les octets, puis les fonctions transmettent certains octets au client. Le stockage R2 et ses frais d'egress ne déterminent donc pas le prix de transit Vercel. 001-D a mesuré, sur validate-cache en banc, Source **2→1**, binding **3→1**, profil complet **1→0** et lectures objets **4→0**. Le déploiement de référence ne prouve pas que ces réductions y sont servies. Conserver le contrôle léger et l'intégrité à l'activation avant d'envisager une URL R2 directe.

PublicCompanionOwner.effectDeadline prend grantDeadline pour le public et sa borne par l'expiration de la commande pour l'historique. Les garde-fous privés gardent leurs propres échéances. Les 10 s de poll actif en ligne ne donnent aucune borne de révocation hors ligne. Dans un candidat futur, séparer indice de commande, réception et autorisation de restitution. Valider à l'entrée, lier un bail signé à TV/génération, révision, empreinte et droits TEXT/AUDIO. Soumettre sa durée, maintenir ou resserrer la garantie existante et arrêter les effets à l'échéance locale même hors ligne. Sur révocation reçue, appliquer l'autorité immédiatement ; en perte d'indice, borne après commit ≤ durée du dernier bail + dérive/retard local à mesurer, sans renouvellement hors connexion. Un cache valide en octets n'est jamais un droit de lecture. Les hypothèses de coût 15/60/300 s ne changent aucun contrat.

[Référence Cloud](https://github.com/pierre22400/interface-scenevibe/tree/a374236799ff353ae5ec4d8d7d011e762a253a87) · [Référence Android](https://github.com/pierre22400/scenevibe-tv-companion/tree/9c2f42ce47881924d29809dadf4584a6906226ac)
