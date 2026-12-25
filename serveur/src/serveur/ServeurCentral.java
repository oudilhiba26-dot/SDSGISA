package serveur;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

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
        } catch (IllegalArgumentException e) {
            System.out.println("Configuration invalide : " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            System.out.println("Demarrage impossible : " + e.getMessage());
        }
    }

    private static void demarrer(ConfigServeur config) throws IOException, InterruptedException {
        int portUdp = config.entier("serveur.portUDP", 1, 65535);
        int portTcp = config.entier("serveur.portTCP", 1, 65535);
        int nombreThreads = config.entier("tcp.nombreThreads", 1, 1000);
        int delaiLectureMs = config.entier("tcp.delaiLectureMs", 1, 60000);

        int delaiInactiviteMs = config.entier("inactivite.delaiMs", 1, 86_400_000);
        int verificationMs = config.entier("inactivite.verificationMs", 1, 60000);

        Historique historique = new Historique(Paths.get(config.texte("historique.dossier")));
        GestionnaireAlertes alertes = new GestionnaireAlertes(config.seuils(), historique);
        RegistreSerres registre = new RegistreSerres(alertes, historique);
        GestionnaireInterventions interventions =
                new GestionnaireInterventions(config.liste("interventions.equipes"), registre, historique);
        RecepteurUDP udp;
        try {
            udp = new RecepteurUDP(portUdp, registre);
        } catch (IOException e) {
            throw portIndisponible("UDP " + portUdp, e);
        }
        RecepteurTCP tcp;
        try {
            tcp = new RecepteurTCP(portTcp, nombreThreads, delaiLectureMs, registre);
        } catch (IOException e) {
            udp.arreter();
            throw portIndisponible("TCP " + portTcp, e);
        }

        // Les ports sont à nous : aucun autre serveur n'utilise ces fichiers. On relit l'historique
        // avant de démarrer les threads, pour partir d'un état complet.
        try {
            historique.ouvrir();
            registre.charger();
            alertes.charger();
            interventions.charger();
        } catch (IOException e) {
            udp.arreter();
            tcp.arreter();
            throw new IOException("historique illisible : " + e, e);
        }
        System.out.println("Historique relu : " + registre.lister().size() + " serre(s), "
                + alertes.lister().size() + " alerte(s), "
                + interventions.lister().size() + " intervention(s)");

        Thread threadUdp = new Thread(udp, "reception-udp");
        Thread threadTcp = new Thread(tcp, "reception-tcp");
        threadUdp.start();
        threadTcp.start();
        // Une minuterie lance la vérification des agents à intervalle régulier, dans son propre thread
        ScheduledExecutorService minuterie = Executors.newSingleThreadScheduledExecutor();
        minuterie.scheduleAtFixedRate(new SurveillantAgents(registre, alertes, delaiInactiviteMs),
                verificationMs, verificationMs, TimeUnit.MILLISECONDS);
        System.out.println("Serveur central demarre : UDP " + portUdp + ", TCP " + portTcp);

        if (new Console(registre, alertes, interventions, historique).ecouter()) {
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

    private static IOException portIndisponible(String port, IOException cause) {
        return new IOException("port " + port + " indisponible (" + cause.getMessage()
                + "). Un autre serveur (ServeurTest ?) l'utilise peut-etre deja.", cause);
    }
}
