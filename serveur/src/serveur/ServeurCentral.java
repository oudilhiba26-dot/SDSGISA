package serveur;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Paths;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import serveur.acces.ApiRest;
import serveur.acces.RecepteurTCP;
import serveur.acces.RecepteurUDP;
import serveur.acces.ServeurRmi;
import serveur.services.ServiceSerresImpl;
import serveur.stockage.Historique;
import serveur.traitement.GestionnaireAlertes;
import serveur.traitement.GestionnaireInterventions;
import serveur.traitement.GestionnaireUtilisateurs;
import serveur.traitement.RegistreSerres;
import serveur.traitement.SurveillantAgents;

/** Point d'entrée : lit la configuration, démarre les threads, puis les arrête proprement. */
public class ServeurCentral {

    public static void main(String[] args) {
        if (args.length != 1) {
            System.out.println("Utilisation : java -cp out serveur.ServeurCentral config/serveur.properties");
            return;
        }
        ConfigServeur config;
        try {
            config = new ConfigServeur(args[0]);
        } catch (IOException e) {
            System.out.println("Impossible de lire le fichier " + args[0]);
            return;
        }
        try {
            demarrer(config);
            return;
        } catch (IllegalArgumentException e) {
            System.out.println("Configuration invalide : " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | UncheckedIOException e) {
            System.out.println("Demarrage impossible : " + e.getMessage());
        }
        System.exit(1); // libère les ports déjà ouverts
    }

    private static void demarrer(ConfigServeur config) throws IOException, InterruptedException {
        // 1. Les objets partagés par tous les threads
        Historique historique = new Historique(Paths.get(config.texte("historique.dossier")));
        GestionnaireAlertes alertes = new GestionnaireAlertes(config.seuils(), historique);
        RegistreSerres registre = new RegistreSerres(alertes, historique);
        GestionnaireInterventions interventions =
                new GestionnaireInterventions(config.liste("interventions.equipes"), registre, historique);
        GestionnaireUtilisateurs utilisateurs = new GestionnaireUtilisateurs(
                config.entier("utilisateurs.dureeSessionMinutes", 1, 100_000), historique);
        ServiceSerresImpl service =
                new ServiceSerresImpl(registre, alertes, interventions, utilisateurs, historique);
        SurveillantAgents surveillant =
                new SurveillantAgents(registre, alertes, config.entier("inactivite.delaiMs", 1, 86_400_000));
        int verificationMs = config.entier("inactivite.verificationMs", 1, 60000);

        // 2. Les ports. Une fois ouverts, on est sûr qu'aucun autre serveur n'utilise les fichiers
        int portUdp = port(config, "serveur.portUDP");
        int portTcp = port(config, "serveur.portTCP");
        int portRmi = port(config, "rmi.port");
        int portRest = port(config, "rest.port");
        RecepteurUDP udp = ouvrir("UDP " + portUdp, () -> new RecepteurUDP(portUdp, registre));
        RecepteurTCP tcp = ouvrir("TCP " + portTcp, () -> new RecepteurTCP(portTcp,
                config.entier("tcp.nombreThreads", 1, 1000), config.entier("tcp.delaiLectureMs", 1, 60000), registre));
        ServeurRmi rmi = ouvrir("RMI " + portRmi, () -> new ServeurRmi(portRmi, config.texte("rmi.hote")));
        ApiRest rest = ouvrir("REST " + portRest, () -> new ApiRest(portRest,
                config.entier("rest.nombreThreads", 1, 1000), config.texte("rest.origineAutorisee"), service));

        // 3. L'historique, relu avant de démarrer les threads pour partir d'un état complet
        try {
            historique.ouvrir();
            registre.charger();
            alertes.charger();
            interventions.charger();
            utilisateurs.charger(config.liste("utilisateurs.initiaux"));
        } catch (IOException e) {
            throw new IOException("historique illisible : " + e, e);
        }
        System.out.println("Historique relu : " + registre.lister().size() + " serre(s), "
                + alertes.lister().size() + " alerte(s), "
                + interventions.lister().size() + " intervention(s)");

        // 4. Les threads
        Thread threadUdp = new Thread(udp, "reception-udp");
        Thread threadTcp = new Thread(tcp, "reception-tcp");
        threadUdp.start();
        threadTcp.start();
        // Une minuterie lance la vérification des agents à intervalle régulier, dans son propre thread
        ScheduledExecutorService minuterie = Executors.newSingleThreadScheduledExecutor();
        minuterie.scheduleAtFixedRate(surveillant, verificationMs, verificationMs, TimeUnit.MILLISECONDS);
        rmi.demarrer(service);
        rest.demarrer();
        System.out.println("Serveur central demarre : UDP " + portUdp + ", TCP " + portTcp
                + ", RMI " + portRmi + ", REST " + portRest);

        if (new Console(registre, alertes, interventions, historique).ecouter()) {
            rest.arreter();
            rmi.arreter();
            minuterie.shutdown();
            udp.arreter();
            tcp.arreter();
            // On attend la fin des threads avant de fermer les fichiers, pour ne rien perdre
            threadUdp.join();
            threadTcp.join();
            minuterie.awaitTermination(5, TimeUnit.SECONDS);
            historique.fermer();
            System.out.println("Serveur arrete.");
        }
    }

    private static int port(ConfigServeur config, String cle) {
        return config.entier(cle, 1, 65535);
    }

    private interface Ouverture<T> {
        T ouvrir() throws IOException;
    }

    /** Ouvre un port, avec un message d'erreur clair s'il est déjà utilisé. */
    private static <T> T ouvrir(String port, Ouverture<T> ouverture) throws IOException {
        try {
            return ouverture.ouvrir();
        } catch (IOException e) {
            throw new IOException("port " + port + " indisponible (" + e.getMessage()
                    + "). Le serveur est peut-etre deja lance, ou un autre programme utilise ce port.", e);
        }
    }
}
