# G. Préparer un pilote sans détacher la v43 de sa référence

## Contrat et périmètre communs

Le bouton, les routes d'envoi, la transaction, les contrôles de destination et la distribution existante restent en place. Ajouter à l'INSERT de commande la création atomique d'une petite ligne d'outbox ou un append équivalent dans la même transaction. Champs minimaux : événement unique, lane d'autorité, destination routable opaque, epoch/génération, nature (commande ou invalidation), commit et échéance. Index unique (autorité, commande/version, nature), scan borné indexé par disponibilité et ordre. Pour étude, le schéma existe seulement dans la fixture PostgreSQL. Aucun droit direct DB n'est donné au broker ni à la TV.

Dispatcher amorcé sur envoi ou signal de file, reprises bornées par échéance, livraison **au moins une fois** et preuve de commit. L'acceptation d'envoi reste indépendante de l'indisponibilité du broker. Un échec entre commit et premier dispatch ne doit ni annuler la commande ni forger un reçu. Le rattrapage local couvre réveil, reconnexion et geste même si aucun signal n'a été envoyé. Le dernier watermark de l'autorité ne peut pas devenir la seule preuve d'absence de commande si la publication du watermark a pu échouer.

| Couche | Emplacements à examiner lors d'un GO distinct | Contrôles attendus |
|---|---|---|
| Envoi public / historique | packages/cloud/src/autonomous001/service.ts, command-store.ts, cloud-bridge001.ts ; apps/autonomous-qualification/app/api/autonomous/[action]/route.ts | Postcommit, aucun signal sur lecture, échec ou éligibilité invalide. Un seul événement logique par intention, pas de duplication 001/002. |
| Envoi privé | packages/cloud/src/studio-private/delivery.ts et route q2-private.ts | Outbox seulement sur demande privée autorisée. Clé de routage et journal séparés ; aucune publication ni projection de donnée privée au broker public. |
| Réception Android | PublicCompanionService.java, TvCloudPowerMonitor.java, TvCloudGate.java, TvCloudPollScheduler.java, PublicCompanionOwner.java et StudioPrivateReceiver.java ; adaptateur indépendant du média | Souscrire après l'état TV actif ; fermer et annuler reprise en veille ; en vol, aucune confirmation prématurée. Réveil, réseau et reboot idempotents ; pas de wake artificiel, pas de service dupliqué. |
| Expérience et sécurité | apps/web/lib/control-plane/visible-polling.ts, public-viewer-controls.tsx, viewer.tsx, studio-private-delivery.tsx | Statut borné et réactif pendant l'opération ; rien à ouvrir dans le navigateur. Expiration d'une intention, signaux inversés, génération changée, tentative interdite, révocation et THROTTLED. |
| Restitution locale | PublicRuntimeReference.java, autorité de grants et service validate-cache | Garder intégrité, revocation, MUTE, recalage, TXT/AUDIO, session native. Mesurer puis soumettre la borne du bail par domaine. Une annulation de notification ne revalide jamais un cache. |

La sémantique se résume à un port de publication et un port d'abonnement, avec une enveloppe indépendante de la technologie. Le dernier mot reste à l'autorité HTTPS. Les adaptateurs convertissent secrets/clients et les erreurs sans les propager. Les credentials du broker n'ouvrent aucun pouvoir d'exécution. Journal par compte et générations avec métriques agrégées, jamais une liste globale souscrite par Android.

## 1. Cloudflare Durable Objects hibernants

```mermaid
flowchart LR
    A["Autorités SceneVibe"] --> N["Neon et outbox"]
    N --> D["Dispatcher"]
    D --> B["DO hibernant"]
    B --> T["Companion actif"]
    T --> A
```

```mermaid
sequenceDiagram
    participant A as Autorité
    participant D as Dispatcher
    participant O as Durable Object
    participant T as TV active
    A->>D: Événement du commit
    D->>O: Indice pour un canal opaque
    O-->>T: WebSocket authentifié
    T->>A: Lire et appliquer sous contrôle
```

Shard pilote par identifiant dérivé, quotas par shard/canal, aucun journal durable global dans DO. L'API Hibernation et auto-response protocole assurent le repos, mesurer connexion, sortie d'hibernation, redémarrage et souscriptions proches du pic. Vérifier preuve de possession à chaque changement de liaison et connexion. Les clés d'appareil sont indépendantes des cookies navigateur, scoped au canal et sans droits de commande. Pas de réauthentification Vercel périodique qui recréerait un coût au repos.

Prérequis ultérieurs : accord d'utiliser Workers/DO et clé d'authentification bornée, namespace free/isolé si admissible, garde de branchage, application Android de qualification. Noms probables futures unités : adaptateur émetteur Cloud et client WebSocket Android séparés ; aucun fichier de produit créé ici. Réduction des risques : pas de flags partagés avec la v43, transport historique disponible, détection de perte et double traitement dédupliqué. Estimation **12–20 jours-ingénieur** communs (incluant vérification des trois lanes et du bail si approuvé) + **5–8** DO, sans attente de recette Sony. GO pilote seulement après métriques d'hibernation et quota, essai de fuite mémoire, reconnexion avec jitter et coupure réelle testée.

## 2. FCM, adaptateur facultatif

```mermaid
flowchart LR
    A["Autorité HTTPS"] --> N["Neon et outbox"]
    N --> D["Dispatcher FCM"]
    D --> G["GMS et FCM"]
    G --> T["Companion Android"]
    T --> A
```

```mermaid
sequenceDiagram
    participant D as Dispatcher
    participant F as FCM
    participant T as Companion
    participant A as Autorité
    D->>F: Indice normal et TTL bornée
    F-->>T: Callback asynchrone
    T->>T: Vérifier gate et epoch
    T->>A: Récupérer si TV active
```

Pour un GO distinct, autoriser un projet de test et expéditeur limité. Adapter la liaison à Firebase Installation ID/registration disponible et sa rotation, contexte Sony Play Services à vérifier. Ajouter uniquement pour flavor/flag expérimental le service de messages dans le Manifest et la dépendance dans Gradle. Pas d'accès aux IDs Firebase pour un autre utilisateur, d'inscription par simple passage de navigateur, de priorité haute, ni d'annonce de réception après acceptation FCM. Expirer un indice au plus tard à l'échéance de la commande ; callback réveillé, première ouverture, reprise Wi-Fi, Doze, fournisseur hors ligne et force-stop sont des cas distincts. Estimation **commun + 4–7 jours**, conditionnée par les outils Google et les essais sur Sony. Faire monter FCM en premier si p95 attente et reprise sont acceptables sur parc GMS et si la politique commerciale est tolérable.

## 3. MQTT managé, portable et borné pour parc spécifique

```mermaid
flowchart LR
    A["Autorité HTTPS"] --> N["Neon et outbox"]
    N --> D["Dispatcher MQTT"]
    D --> M["Broker, topics unicast"]
    M --> T["Companion actif"]
    T --> A
```

```mermaid
sequenceDiagram
    participant D as Dispatcher
    participant B as Broker
    participant T as TV active
    participant A as Autorité
    T->>B: Session TLS et ACL de canal
    D->>B: Publish QoS 1, TTL court
    B-->>T: Indice, possiblement dupliqué
    T->>A: Récupérer sous contrôle
```

Prérequis ultérieurs : compte/broker isolé autorisé, clef avec rotation et ACL topic/génération, limites de connexions et débit, choix de fournisseur explicite. Route résolue par courtier sans nomenclature éditoriale. QoS 1 et doublons testés, capacité et frais actifs recalculés, client Android de remplacement sans dépendance GMS. Préférer session expirante et aucun retained command ; un broker auto-hébergé de secours requiert capacité provisionnée, patchs et mesure egress. Estimation **commun + 5–9 jours managé**, ou **8–15 supplémentaires** pour exploitation autonome HA. Le repli est le transport v43, avec modalités communes ci-dessous.

## Progression et recette

1. Banc contrat : intentions PC et smartphone, échec simulé avant/après commit, perte, double, retard, ordre, appareil/génération erronés, public/privé, expiration et retrait. Inclure downgrade du broker, réglages désactivés et auth révoquée pendant restitution.
2. Candidat isolé : activer seulement pour des TV de fixture, parallélisme à blanc ou observation du signal qui ne peut appliquer de commande. Mesurer clic→commit, commit→signal, signal→fetch, temps des octets, cached/armed ; mesurer CPU, SQL, transferts et churn. Seuil d'étude proposé : p95 signal→détection <10 s quand la TV est allumée et sur réseau sain ; rejeter si retard silencieux sans recours vérifiable. Comparer à la v43 de référence, sans redéployer son origine.
3. Qualification physique après GO : association PC et smartphone existante ; unique envoi public puis fixture privée autorisée ; réceptions TXT/AUDIO sous Prime et Netflix selon parc existant ; MUTE, recalage, caches plafonnés ; veille courte et longue mesurée réseau, commande valide/expirée, réveil, redémarrage, changement Wi-Fi et perte de signal. Effectuer une provocation de déconnexion uniquement de la fixture ou du pilote ; couper l'adaptateur et vérifier le repli. Signaler séparément téléphone, navigateur, signal réseau, reçus, restitution.
4. Pilote borné : opt-in par installation et versions reconnues, flags Cloud/Android fermés par défaut, événements typés invisibles pour v43. Le flag désactive admission et dispatch, la TV garde son circuit précédent sous TvCloudGate. Ne pas désactiver le polling historique tant que la couverture et le retour arrière ne sont pas démontrés. Un recul de fournisseur ne prolonge ni consentement, ni lease, ni commande. Fin de pilote : conserver les preuves et supprimer par TTL prévue seulement les données de fixture.

Observabilité légère : compteur par route/transport (admis, filtré, 429), histogrammes délai et taille, nombre de lectures cache légères et de récupérations utiles, snapshots agrégés, échantillon tracé sans identifiant direct, IP, cookie ni bearer. Mesurer les transitions plutôt qu'une ping périodique de TV. Repli immédiat si requête en veille confirmée, `cached` sans octets valides, droits affaiblis ou coût/repos hors budget. Toutes les étapes ci-dessus relèvent d'une décision future.
