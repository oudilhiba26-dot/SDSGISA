package serveur;

import java.rmi.Naming;
import java.rmi.registry.LocateRegistry;
import serveur.acces.ApiRest;
import serveur.acces.RecepteurTCP;
import serveur.acces.RecepteurUDP;
import serveur.commun.ServiceSerres;
import serveur.stockage.Historique;
import serveur.traitement.GestionnaireAlertes;
import serveur.traitement.GestionnaireInterventions;
import serveur.traitement.GestionnaireUtilisateurs;
import serveur.traitement.RegistreSerres;
import serveur.traitement.ServiceSerresImpl;
import serveur.traitement.SurveillantAgents;

/** Point d'entrée du serveur : lit la configuration, crée les objets, puis démarre les threads. */
public class ServeurCentral {

    public static void main(String[] args) {
        if (args.length != 1) {
            System.out.println("Utilisation : java -cp out serveur.ServeurCentral config/serveur.properties");
            return;
        }
        try {
            demarrer(new ConfigServeur(args[0]));
        } catch (Exception e) {
            // Le plus souvent : un port déjà utilisé par un autre serveur, ou une erreur dans la configuration
            System.out.println("Demarrage impossible : " + e.getMessage());
            System.exit(1);
        }
    }

    private static void demarrer(ConfigServeur config) throws Exception {
        // 1. Les objets partagés par tous les threads. Ils relisent l'historique
        Historique historique = new Historique(config.texte("historique.dossier"));
        GestionnaireAlertes alertes = new GestionnaireAlertes(config, historique);
        RegistreSerres registre = new RegistreSerres(alertes, historique);
        GestionnaireInterventions interventions =
                new GestionnaireInterventions(config.liste("interventions.equipes"), registre, historique);
        GestionnaireUtilisateurs utilisateurs = new GestionnaireUtilisateurs(
                config.liste("utilisateurs.initiaux"), config.entier("utilisateurs.dureeSessionMinutes"), historique);

        // 2. Les threads qui parlent avec les agents, et celui qui surveille leur silence
        new Thread(new RecepteurUDP(config.entier("serveur.portUDP"), registre), "udp").start();
        new Thread(new RecepteurTCP(config.entier("serveur.portTCP"), registre), "tcp").start();
        new Thread(new SurveillantAgents(registre, alertes, config.entier("inactivite.delaiSecondes")),
                "surveillance").start();

        // 3. Les services pour les utilisateurs : le même objet pour RMI et pour REST
        System.setProperty("java.rmi.server.hostname", config.texte("rmi.hote"));
        ServiceSerres service =
                new ServiceSerresImpl(registre, alertes, interventions, utilisateurs, historique);
        LocateRegistry.createRegistry(config.entier("rmi.port"));
        Naming.rebind("rmi://localhost:" + config.entier("rmi.port") + "/" + ServiceSerres.NOM, service);
        new ApiRest(config.entier("rest.port"), service).demarrer();

        System.out.println("Serveur central demarre, " + registre.lister().size() + " serre(s) deja connue(s)");
        new Console(registre, alertes, interventions).ecouter();
    }
}
