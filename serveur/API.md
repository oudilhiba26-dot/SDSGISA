# API REST du serveur central

Ce document s'adresse à la personne qui développe l'interface Web.

- Adresse de base : `http://localhost:8080` (port réglable : `rest.port`)
- Les données envoyées et reçues sont en JSON (UTF-8), sauf l'export CSV.
- Les dates ont le format `2026-12-25T10:30:00`, à l'heure du serveur.
- Une valeur peut être `null` : nom d'une serre pas encore identifiée, mesure d'un capteur en panne, fin d'une alerte en cours.

## Se connecter

```
POST /api/connexion
{"nom": "admin", "motDePasse": "admin123"}
```

Réponse :

```json
{"jeton": "k3J...", "nom": "admin", "role": "ADMINISTRATEUR", "expiration": "2026-12-26T02:30:00"}
```

Il faut ensuite envoyer le jeton dans l'en-tête de **toutes** les autres requêtes :

```
Authorization: Bearer k3J...
```

Exemple en JavaScript :

```js
const reponse = await fetch("http://localhost:8080/api/serres", {
  headers: { Authorization: "Bearer " + jeton }
});
const serres = await reponse.json();
```

Comptes créés au premier démarrage : `admin` / `admin123` et `technicien` / `tech123`.

## Les adresses

Les paramètres après `?` sont tous facultatifs. « Admin » : réservé au rôle `ADMINISTRATEUR`.

| Méthode et adresse | Rôle | Effet |
|---|---|---|
| `POST /api/connexion` | tous | Ouvre une session. Corps : `nom`, `motDePasse` |
| `POST /api/deconnexion` | connecté | Ferme la session |
| `GET /api/serres?id=&site=&statut=` | connecté | Liste et recherche. `id` et `site` : une partie du texte suffit |
| `GET /api/serres/{id}` | connecté | Une serre |
| `GET /api/serres/{id}/mesures?depuis=&jusqua=` | connecté | Mesures d'une période. Sans `depuis` : la dernière heure |
| `GET /api/serres/{id}/statistiques?depuis=&jusqua=` | connecté | Minimum, maximum, moyenne. Sans dates : tout l'historique |
| `GET /api/alertes?serre=&ouvertes=true` | connecté | Alertes. Sans `ouvertes=true` : aussi les alertes terminées |
| `GET /api/evenements?serre=&depuis=&jusqua=` | connecté | Événements envoyés par les agents, selon leur date de réception. Sans `depuis` : la dernière heure |
| `GET /api/interventions?serre=&etat=` | connecté | Interventions |
| `POST /api/interventions` | connecté | Crée une intervention. Corps : `serreId`, `description` |
| `POST /api/interventions/{numero}/affectation` | Admin | Affecte une équipe. Corps : `equipe` |
| `POST /api/interventions/{numero}/prise-en-charge` | connecté | L'équipe commence |
| `POST /api/interventions/{numero}/cloture` | connecté | Termine l'intervention et libère l'équipe |
| `GET /api/equipes-libres` | connecté | Noms des équipes disponibles |
| `GET /api/export/{type}?serre=&depuis=&jusqua=` | connecté | Fichier CSV. `type` : `mesures`, `alertes` ou `interventions` |
| `GET /api/utilisateurs` | Admin | Nom et rôle de chaque compte |
| `PUT /api/utilisateurs/{nom}` | Admin | Crée ou modifie un compte. Corps : `motDePasse`, `role` |

## Les valeurs possibles

- `statut` d'une serre : `NORMAL`, `ALERTE`, `INACTIF`
- `type` d'une alerte : `SEUIL_DEPASSE`, `CAPTEUR_DEFAILLANT`, `AGENT_INACTIF`
- `type` d'un événement : `IDENTIFICATION`, `DEPASSEMENT_SEUIL`, `RETOUR_NORMAL`, `CAPTEUR_DEFAILLANT`, `CAPTEUR_REPARE`, `EVENEMENT_CONFIGURE`
- `etat` d'une intervention, toujours dans cet ordre : `CREEE`, `AFFECTEE`, `EN_COURS`, `CLOTUREE`
- `role` : `ADMINISTRATEUR`, `TECHNICIEN`

## Exemples de réponses

`GET /api/serres/SERRE_02`

```json
{"id": "SERRE_02", "nom": "Serre des fraises", "site": "Kenitra", "surface": 350.0,
 "statut": "ALERTE",
 "valeurs": {"temperature": 38.7, "humiditeAir": 35.0, "humiditeSol": 48.7},
 "capteursEnPanne": [], "dernierMessage": "2026-12-25T14:19:05"}
```

`valeurs` contient la dernière valeur connue, même si le capteur est maintenant en panne.

`GET /api/serres/SERRE_02/mesures`

```json
[{"reception": "2026-12-25T14:19:05", "date": "2026-12-25T14:19:05", "serreId": "SERRE_02",
  "temperature": 38.7, "humiditeAir": 35.0, "humiditeSol": 48.7}]
```

`GET /api/serres/SERRE_02/statistiques`

```json
{"serreId": "SERRE_02", "nombreMesures": 120,
 "capteurs": {"temperature": {"min": 23.8, "max": 41.4, "moyenne": 37.2}},
 "nombreAlertes": 2, "nombreInterventions": 1}
```

`GET /api/alertes?ouvertes=true`

```json
[{"numero": 2, "serreId": "SERRE_02", "type": "SEUIL_DEPASSE", "capteur": "temperature",
  "message": "valeur 35.3, seuils 10.0 a 35.0", "debut": "2026-12-25T14:18:51", "fin": null}]
```

`GET /api/evenements`

```json
[{"reception": "2026-12-25T14:18:47", "date": "2026-12-25T14:18:47", "serreId": "SERRE_02",
  "type": "EVENEMENT_CONFIGURE", "capteur": null, "valeur": null,
  "message": "Ouverture de la porte principale"}]
```

`reception` est l'heure du serveur, `date` celle de l'agent. Après une coupure du réseau, un événement arrive en retard : sa `date` est alors plus ancienne.

`GET /api/interventions`

```json
[{"numero": 1, "serreId": "SERRE_02", "description": "Verifier la ventilation", "etat": "AFFECTEE",
  "equipe": "EQUIPE_1", "creation": "2026-12-25T18:21:16", "dernierChangement": "2026-12-25T18:21:22"}]
```

`GET /api/utilisateurs`

```json
{"admin": "ADMINISTRATEUR", "technicien": "TECHNICIEN"}
```

## Les erreurs

Une erreur renvoie toujours `{"erreur": "explication"}`, à afficher à l'utilisateur.

| Code | Sens |
|---|---|
| 400 | Demande incorrecte (champ manquant, date mal écrite, équipe inconnue) |
| 401 | Pas connecté, ou session expirée : revenir à la page de connexion |
| 403 | Rôle insuffisant |
| 404 | Serre (aussi dans un filtre `serre=`), intervention ou adresse inconnue |
| 405 | Mauvaise méthode HTTP |
| 409 | Impossible maintenant : équipe déjà occupée, ou étape déjà passée |

`200` et `201` : réussi, avec une réponse JSON. `204` : réussi, sans contenu.

## Conseils

- Pour les notifications, redemander `/api/serres` et `/api/alertes?ouvertes=true` toutes les 5 secondes : c'est le rythme des agents.
- Pour les événements, garder la plus grande `reception` reçue et la donner dans `depuis` à la demande suivante. La borne est incluse : ne pas afficher deux fois un événement déjà reçu.
- Pour signaler un changement d'état d'une intervention, comparer son `etat` avec celui de la réponse précédente.
- Le serveur accepte les appels de n'importe quel site (`rest.origineAutorisee=*`). On peut mettre à la place l'adresse exacte de l'interface.
