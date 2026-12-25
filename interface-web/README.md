# Interface Web : gestion intelligente de serres

Interface React + TypeScript du projet. Elle communique avec le serveur central par une API REST.

## Lancer

Il faut [Node.js](https://nodejs.org) 22.12 ou plus récent.

1. Démarrer le serveur Java et les agents (voir le [guide commun](../README.md)).
2. Dans un terminal ouvert dans ce dossier :

```
npm install
npm run dev
```

3. Ouvrir http://localhost:5173.

| Nom | Mot de passe | Rôle |
|---|---|---|
| `admin` | `admin123` | Administrateur |
| `technicien` | `tech123` | Technicien |

Ce sont les comptes créés par le serveur Java à son premier démarrage.

Si le serveur est sur une autre machine ou un autre port (`rest.port`), changer `VITE_SERVEUR` dans `.env` et relancer.

L'API est décrite dans [serveur/API.md](../serveur/API.md). Si elle change, on adapte `src/api/`.

## Travailler sans Java

`npm run demo` démarre l'interface et un serveur simulé, avec les mêmes comptes. Ses données repartent de zéro à chaque lancement. Il utilise aussi le port 8080 : l'arrêter avant de lancer le serveur Java.

## Organisation (MVC)

| Rôle | Dossier | Contenu |
|---|---|---|
| Modèle | `src/api/` | Types des données et appels REST |
| Contrôleur | `src/hooks/`, `src/auth/` | Actualisation périodique, session et rôles |
| Vue | `src/pages/`, `src/composants/`, `src/styles.css` | Écrans et éléments réutilisables |

`src/utils/` contient le formatage des textes et des dates. `mock-server/` contient le serveur simulé.

## Points à savoir expliquer

- **Actualisation** (`useActualisation.ts`) : l'interface redemande les données toutes les 5 secondes, le rythme des agents (`VITE_PERIODE_MS`). La requête suivante attend la fin de la précédente.
- **Notifications** (`useSupervision.ts`) : l'API n'a pas d'adresse pour elles. L'interface les construit avec les alertes ouvertes ou terminées depuis moins d'une heure, les événements des agents et les changements d'interventions. Une clé unique, avec la date, évite les doublons. Chaque compte a sa liste de notifications lues.
- **Session** : le jeton reçu à la connexion est envoyé dans l'en-tête `Authorization`. Un code 401 ramène à la page de connexion, avec une explication.
- **Panne du serveur** : un bandeau rouge s'affiche, les dernières valeurs restent visibles et l'interface réessaie seule.
- **Concurrence** : l'interface ne propose que les équipes libres, mais c'est le serveur qui décide. S'il répond 409, le message apparaît dans la fenêtre.
- **Rôles** : l'interface cache les actions interdites, et le serveur les refuse aussi (403). Cacher un bouton ne suffit pas à protéger une action.
- **Proxy** (`vite.config.ts`) : le navigateur appelle `/api` sur le port 5173 et Vite transmet au serveur, ce qui évite les problèmes de CORS.

## Scénarios de test avec le serveur simulé

1. **Alerte** : `SERRE_02` dépasse le seuil de température peu après le démarrage, puis redevient normale, en alternance toutes les 90 secondes.
2. **Capteur en panne** : `SERRE_04` n'a plus d'humidité de l'air.
3. **Agent inactif** : `SERRE_06` ne répond jamais et n'a pas de nom. `SERRE_05` se coupe une minute sur deux.
4. **Concurrence** : ouvrir deux fenêtres en `admin` et créer deux interventions. Ouvrir « Affecter une équipe » dans chaque fenêtre, choisir la **même** équipe, puis valider rapidement dans les deux. La seconde est refusée.
5. **Rôles** : `technicien` ne voit ni l'affectation ni la page Utilisateurs.
6. **Panne du serveur** : lancer `npm run mock` et `npm run dev` dans deux terminaux, puis arrêter le premier avec Ctrl+C.
