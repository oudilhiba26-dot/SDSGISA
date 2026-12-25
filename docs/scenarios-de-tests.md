# Scénarios de tests

Tests faits le 25 décembre 2026 sous Linux, avec le vrai serveur et les 3 agents. Tous les résultats sont conformes. Les heures et les valeurs changent à chaque exécution, car les capteurs varient au hasard.

Avant de commencer : arrêter le serveur et supprimer `serveur/donnees`. Le [README](../README.md) explique comment lancer les programmes.

**À faire par le groupe :** refaire ces tests sur l'ordinateur de la démonstration et ajouter une capture d'écran pour chacun.

## 1. Communications

| N° | Action | Résultat attendu | Résultat obtenu |
|---|---|---|---|
| 1.1 | Lancer un agent avant le serveur, puis le serveur | L'agent réessaie, puis s'identifie | `[TCP] echec (Connection refused...), nouvel essai dans 3 s`, puis `[TCP] confirme` |
| 1.2 | Laisser tourner un agent | Une mesure UDP toutes les 5 s | Mesures reçues à 20:37:58, 20:38:03 et 20:38:08 |
| 1.3 | Envoyer au port UDP un texte incorrect, puis une humidité de 500 % | Messages ignorés, la réception continue | `message ignore (JSON invalide...)`, puis `message ignore (valeur impossible pour humiditeAir : 500.0)` |

## 2. Plusieurs agents en même temps

| N° | Action | Résultat attendu | Résultat obtenu |
|---|---|---|---|
| 2.1 | Lancer les 3 agents, puis taper `serres` dans le serveur | 3 serres identifiées, avec leurs mesures | 3 messages `IDENTIFICATION`, `3 serre(s) connue(s)` |
| 2.2 | Lancer `test.TestReception` | 100 agents simultanés, tous confirmés | `100 agents simultanes : tous confirmes, 100 fiches` |

## 3. Alertes

| N° | Action | Résultat attendu | Résultat obtenu |
|---|---|---|---|
| 3.1 | SERRE_02 démarre en canicule | Une seule alerte de température au-dessus de 35 °C | Alerte n2 ouverte à 35,6 °C, sans doublon |
| 3.2 | Taper `scenario NORMAL` dans son agent | L'alerte se ferme à 34 °C ou moins | Alerte n2 fermée à 33,9 °C |
| 3.3 | Taper `panne temperature`, puis `reparer temperature` | Une alerte de panne s'ouvre, puis se ferme | Alerte n1 `CAPTEUR_DEFAILLANT` ouverte, puis fermée 7 s après |
| 3.4 | Attendre 15 s après le démarrage de SERRE_02 | L'événement configuré est enregistré, sans alerte | `EVENEMENT_CONFIGURE` : « Ouverture de la porte principale » |

## 4. Agent inactif

| N° | Action | Résultat attendu | Résultat obtenu |
|---|---|---|---|
| 4.1 | Taper `coupure 20` dans l'agent de SERRE_01 | Alerte `AGENT_INACTIF` après 15 s sans message | Alerte n6 ouverte 15 s après la dernière mesure |
| 4.2 | Pendant la coupure, taper `panne humiditeAir` | L'événement attend, puis arrive au retour du réseau | Panne de 20:38:11 reçue après la coupure, avec son heure d'origine |
| 4.3 | Attendre la fin de la coupure | L'alerte d'inactivité se ferme | Alerte n6 fermée 7 s après son ouverture |

## 5. Interventions et concurrence

| N° | Action | Résultat attendu | Résultat obtenu |
|---|---|---|---|
| 5.1 | Lancer `client-rmi.bat` : deux responsables demandent la même équipe | Un seul est accepté | Responsable A accepté, B refusé : `EQUIPE_1 est deja occupee par une autre intervention` |
| 5.2 | Le même client termine la première intervention, puis affecte la seconde | L'équipe redevient libre après la clôture | Seconde affectation acceptée, puis clôturée |
| 5.3 | Lancer `test.TestInterventions` | 20 responsables, une seule affectation | Réussi 50 fois de suite |

## 6. Services et droits (API REST)

| N° | Action | Résultat attendu | Résultat obtenu |
|---|---|---|---|
| 6.1 | Demander `/api/serres` sans jeton | Refus 401 | 401 |
| 6.2 | Un technicien crée une intervention, puis veut l'affecter | Création 201, affectation refusée 403 | 201, puis 403 |
| 6.3 | L'administrateur affecte une équipe libre, puis la même équipe ailleurs | 200, puis refus 409 | 200, puis 409 |
| 6.4 | Créer une intervention pour une serre inconnue | Refus 404 | 404 |
| 6.5 | Exporter les interventions | Un fichier CSV avec leur état | 4 interventions exportées |

## 7. Arrêt brutal du serveur

| N° | Action | Résultat attendu | Résultat obtenu |
|---|---|---|---|
| 7.1 | Fermer brutalement le serveur, puis le relancer | Tout est retrouvé | `Historique relu : 3 serre(s), 7 alerte(s), 4 intervention(s)` |
| 7.2 | Taper `interventions` | L'équipe affectée est toujours occupée | Équipes libres : `EQUIPE_2` et `EQUIPE_3` |

## Tests automatiques

| Classe | Vérifications | Sujet |
|---|---|---|
| `TestReception` | 12 | UDP, TCP, messages invalides, 100 agents |
| `TestAlertes` | 22 | Seuils, pannes, agents inactifs, UDP et TCP simultanés |
| `TestHistorique` | 11 | Fichiers CSV, redémarrage, écritures simultanées |
| `TestInterventions` | 12 | Étapes, équipes, demandes simultanées |
| `TestServices` | 31 | RMI, API REST, événements, comptes et rôles |

Les 88 vérifications réussissent.

Pour les agents, `TestAgent` (dossier `agents`) fait 11 vérifications : scénarios, alertes, réglages faux, messages refusés et coupures. Elles réussissent aussi.
