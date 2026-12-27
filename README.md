# SDSGISA : surveillance et gestion de serres agricoles

Projet de Programmation Systèmes Distribués, 2026-2027. Des agents Java simulent les capteurs de plusieurs serres. Un serveur central reçoit leurs mesures, ouvre des alertes et organise les interventions des équipes. Une interface Web et un client Java utilisent ses services.

```
Agents (un programme par serre)              Serveur central              Utilisateurs
  mesures toutes les 5 s  ---- UDP 5000 ---->                <-- HTTP 8080 ---  Interface Web (API REST)
  événements importants   ---- TCP 5001 ---->                <-- RMI 1099 ----  Client Java
```

## Installer

- **Agents et serveur** : un JDK, version 11 ou plus récente. Pour vérifier : `javac -version`. Aucune bibliothèque et aucune base de données ne sont nécessaires.
- **Interface Web** : [Node.js](https://nodejs.org), version 22.12 ou plus récente. Pour vérifier : `node -v`. Le premier lancement télécharge les bibliothèques : il faut une connexion Internet.

## Lancer

**Windows :** double-clic sur `lancer-tout.bat`. Il compile le projet, puis ouvre cinq fenêtres : le serveur, les 3 agents et l'interface Web. Le navigateur s'ouvre quand l'interface est prête. Sans Node.js, le serveur et les agents démarrent quand même. Pour relancer le serveur seul, après la compilation : `serveur/lancer.bat`.

**À la main**, avec un terminal par programme :

| Terminal | Dossier | Commandes |
|---|---|---|
| 1 | `serveur` | `sh compiler.sh` (Windows : `compiler.bat`), puis `java -cp out serveur.ServeurCentral config/serveur.properties` |
| 2 | `agents` | `sh compiler.sh` (Windows : `compiler.bat`), puis `java -cp out agent.AgentSerre config/serre1.properties` |
| 3 et 4 | `agents` | La même commande `java`, avec `serre2.properties`, puis `serre3.properties` |
| 5 | `interface-web` | `npm install`, puis `npm run dev`. Ouvrir ensuite http://localhost:5173 |

## Utiliser

**Interface Web.** Se connecter sur http://localhost:5173 avec un des comptes ci-dessous. Elle affiche les serres, leurs mesures, les alertes et les notifications, et permet de gérer les interventions. Plus de détails dans [interface-web/README.md](interface-web/README.md).

**Fenêtre du serveur.** Elle affiche les messages reçus. Commandes : `serres`, `alertes`, `interventions`, `quitter`.

**Fenêtre d'un agent.** Elle sert à provoquer une situation :

| Commande | Effet |
|---|---|
| `scenario CANICULE` | La température monte et dépasse le seuil. Autres choix : `NORMAL`, `SECHERESSE`, `GEL` |
| `panne temperature`, puis `reparer temperature` | Simule une panne de capteur |
| `coupure 20` | Coupe le réseau de l'agent pendant 20 secondes |
| `quitter` | Arrête l'agent |

**API REST.** Toutes les adresses sont dans [serveur/API.md](serveur/API.md).

**Client RMI.** Avec le serveur et un agent lancés, dans le dossier `serveur` : double-clic sur `client-rmi.bat`, ou
`java -cp out client.ClientRmi localhost 1099 admin admin123`. Il montre aussi deux responsables qui demandent la même équipe au même moment.

**Comptes créés au premier démarrage :** `admin` / `admin123` (administrateur) et `technicien` / `tech123`. Le technicien ne peut ni affecter une équipe, ni gérer les comptes. Il faut changer ces mots de passe avant d'utiliser le serveur ailleurs que sur son ordinateur.

## Configurer

- **Serveur** : `serveur/config/serveur.properties` (ports, seuils, délai d'inactivité, équipes, comptes initiaux, durée d'une session).
- **Agents** : un fichier par serre dans `agents/config`. Pour ajouter une serre, copier un fichier, changer `serre.id`, puis lancer un agent avec ce fichier. Chaque identifiant doit être unique. Les scénarios sont aussi dans ces fichiers : `scenario.CANICULE.temperature=42` fixe la température visée en canicule. Pour ajouter un scénario, il suffit d'ajouter une ligne avec un nouveau nom, en majuscules.
- **Plusieurs ordinateurs** : mettre l'adresse IP du serveur dans `serveur.hote` pour chaque agent et dans `rmi.hote` pour le serveur. Si l'interface n'est pas sur l'ordinateur du serveur, changer aussi `VITE_SERVEUR` dans `interface-web/.env`.
- **Réglage faux** : le serveur ne démarre pas et affiche le nom du réglage à corriger.
- **Seuils** : ceux du serveur décident. Si un agent a d'autres seuils, ses événements sont gardés dans l'historique mais n'ouvrent pas d'alerte.

L'historique est dans `serveur/donnees`, en fichiers CSV. Ne pas les enregistrer depuis Excel : utiliser l'export CSV. Pour repartir de zéro : arrêter le serveur et les agents, supprimer ce dossier, puis tout relancer.

## Tester

Dans le dossier `serveur`, après la compilation :

```
java -cp out test.TestReception
java -cp out test.TestAlertes
java -cp out test.TestInterventions
java -cp out test.TestServices
```

Dans le dossier `agents`, après la compilation : `java -cp out test.TestAgent`.

Les tests à montrer en démonstration sont dans [docs/scenarios-de-tests.md](docs/scenarios-de-tests.md).

## Organisation du code

| Dossier | Contenu |
|---|---|
| `agents` | Les agents de surveillance |
| `serveur/src/serveur` | Le démarrage du serveur, sa configuration et sa console |
| `serveur/src/serveur/acces` | Réception UDP et TCP, API REST |
| `serveur/src/serveur/traitement` | Les règles : serres, alertes, interventions, comptes, agents inactifs, et l'objet distant RMI |
| `serveur/src/serveur/stockage` | L'historique dans les fichiers CSV |
| `serveur/src/serveur/commun` | L'interface RMI, les objets échangés, le JSON et le CSV |
| `serveur/src/client` | Le client RMI de démonstration |
| `serveur/src/test` | Les tests automatiques |
| `interface-web` | L'interface Web (React et TypeScript) |
| `docs` | Scénarios de tests et diagrammes UML |

## Comprendre ou refaire le serveur

Lire les classes dans cet ordre. Chaque étape peut être écrite et essayée avant la suivante.

| Étape | Classes | Notion du cours |
|---|---|---|
| 1. Les objets | `Mesure`, `Serre`, `Evenement`, `Message` | Classes simples, `Serializable` |
| 2. Recevoir les mesures | `RecepteurUDP`, `RegistreSerres` | `DatagramSocket` (TP5), `synchronized` (TP2) |
| 3. Recevoir les événements | `RecepteurTCP`, `ClientHandler` | `ServerSocket`, un thread par client (TP3) |
| 4. Les alertes | `Alerte`, `GestionnaireAlertes`, `SurveillantAgents` | Section critique, `Thread.sleep` |
| 5. L'historique | `Csv`, `Filtre`, `FichierCsv`, `Historique` | Flux `java.io`, `synchronized` |
| 6. Les interventions | `Intervention`, `GestionnaireInterventions` | Même problème que l'exercice des tickets |
| 7. RMI | `ServiceSerres`, `ServiceSerresImpl`, `ClientRmi` | `Remote`, `UnicastRemoteObject`, `Naming` (TP6) |
| 8. Les comptes et REST | `GestionnaireUtilisateurs`, `Json`, `ApiRest` | HTTP (TP3), un thread par requête |

`ServeurCentral` crée tous les objets et démarre les threads : c'est la classe à montrer en premier au professeur.

## Problèmes fréquents

| Message | Solution |
|---|---|
| `Demarrage impossible : Address already in use` | Un autre serveur est déjà lancé : le fermer |
| `[TCP] echec` dans un agent | Le serveur n'est pas lancé. L'agent réessaie seul toutes les 3 secondes |
| `javac` n'est pas reconnu | Installer un JDK et ajouter son dossier `bin` à la variable `PATH` |
| `npm` n'est pas reconnu | Installer Node.js, puis ouvrir un nouveau terminal |
| Une serre reste « pas encore identifiee », ou sans nom dans l'interface | Redémarrer son agent : il s'identifie seulement au démarrage |
