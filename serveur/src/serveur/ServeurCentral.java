package serveur;

import java.io.IOException;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Point d'entrée : lit la configuration, démarre les récepteurs, écoute le clavier. */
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
        } catch (IOException e) {
            System.out.println("Demarrage impossible : " + e.getMessage()
                    + ". Un autre serveur (ServeurTest ?) utilise peut-etre deja ces ports.");
        }
    }

    private static void demarrer(ConfigServeur config) throws IOException {
        int portUdp = config.entier("serveur.portUDP", 1, 65535);
        int portTcp = config.entier("serveur.portTCP", 1, 65535);
        int nombreThreads = config.entier("tcp.nombreThreads", 1, 1000);
        int delaiLectureMs = config.entier("tcp.delaiLectureMs", 1, 60000);

        int delaiInactiviteMs = config.entier("inactivite.delaiMs", 1, 86_400_000);
        int verificationMs = config.entier("inactivite.verificationMs", 1, 60000);

        GestionnaireAlertes alertes = new GestionnaireAlertes(config.seuils());
        RegistreSerres registre = new RegistreSerres(alertes);
        RecepteurUDP udp = new RecepteurUDP(portUdp, registre);
        RecepteurTCP tcp;
        try {
            tcp = new RecepteurTCP(portTcp, nombreThreads, delaiLectureMs, registre);
        } catch (IOException e) {
            udp.arreter();
            throw e;
        }

        new Thread(udp, "reception-udp").start();
        new Thread(tcp, "reception-tcp").start();
        // Une minuterie lance la vérification des agents à intervalle régulier, dans son propre thread
        ScheduledExecutorService minuterie = Executors.newSingleThreadScheduledExecutor();
        minuterie.scheduleAtFixedRate(new SurveillantAgents(registre, alertes, delaiInactiviteMs),
                verificationMs, verificationMs, TimeUnit.MILLISECONDS);
        System.out.println("Serveur central demarre : UDP " + portUdp + ", TCP " + portTcp
                + ". Commandes : serres, alertes, quitter");

        if (ecouterClavier(registre, alertes)) {
            minuterie.shutdown();
            udp.arreter();
            tcp.arreter();
            System.out.println("Serveur arrete.");
        }
    }

    /** Renvoie true si l'utilisateur a tapé quitter, false si le clavier n'est pas disponible. */
    private static boolean ecouterClavier(RegistreSerres registre, GestionnaireAlertes alertes) {
        Scanner clavier = new Scanner(System.in);
        while (clavier.hasNextLine()) {
            switch (clavier.nextLine().trim().toLowerCase()) {
                case "":
                    break;
                case "serres":
                    afficherSerres(registre.lister(), alertes);
                    break;
                case "alertes":
                    afficherAlertes(alertes.lister());
                    break;
                case "quitter":
                    return true;
                default:
                    System.out.println("Commandes : serres, alertes, quitter");
            }
        }
        return false;
    }

    private static void afficherSerres(List<EtatSerre> serres, GestionnaireAlertes alertes) {
        System.out.println("--- " + serres.size() + " serre(s) connue(s) ---");
        for (EtatSerre serre : serres) {
            System.out.println(alertes.statut(serre.getId()) + " " + serre);
        }
    }

    private static void afficherAlertes(List<Alerte> alertes) {
        System.out.println("--- " + alertes.size() + " alerte(s) ---");
        for (Alerte alerte : alertes) {
            System.out.println(alerte);
        }
    }
}
