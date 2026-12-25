package serveur;

import java.io.IOException;
import java.nio.file.Paths;
import java.time.LocalDateTime;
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
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException e) {
            System.out.println("Demarrage impossible : " + e.getMessage()
                    + ". Un autre serveur (ServeurTest ?) utilise peut-etre deja ces ports.");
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
        RecepteurUDP udp = new RecepteurUDP(portUdp, registre);
        RecepteurTCP tcp;
        try {
            tcp = new RecepteurTCP(portTcp, nombreThreads, delaiLectureMs, registre);
        } catch (IOException e) {
            udp.arreter();
            throw e;
        }

        // Les ports sont à nous : aucun autre serveur n'utilise ces fichiers. On relit l'historique
        // avant de démarrer les threads, pour partir d'un état complet.
        try {
            historique.ouvrir();
            registre.charger();
            alertes.charger();
        } catch (IOException e) {
            udp.arreter();
            tcp.arreter();
            throw new IllegalArgumentException("historique illisible : " + e);
        }
        System.out.println("Historique relu : " + registre.lister().size() + " serre(s), "
                + alertes.lister().size() + " alerte(s)");

        Thread threadUdp = new Thread(udp, "reception-udp");
        Thread threadTcp = new Thread(tcp, "reception-tcp");
        threadUdp.start();
        threadTcp.start();
        // Une minuterie lance la vérification des agents à intervalle régulier, dans son propre thread
        ScheduledExecutorService minuterie = Executors.newSingleThreadScheduledExecutor();
        minuterie.scheduleAtFixedRate(new SurveillantAgents(registre, alertes, delaiInactiviteMs),
                verificationMs, verificationMs, TimeUnit.MILLISECONDS);
        System.out.println("Serveur central demarre : UDP " + portUdp + ", TCP " + portTcp
                + ". Commandes : serres, alertes, historique SERRE_01, quitter");

        if (ecouterClavier(registre, alertes, historique)) {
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

    /** Renvoie true si l'utilisateur a tapé quitter, false si le clavier n'est pas disponible. */
    private static boolean ecouterClavier(RegistreSerres registre, GestionnaireAlertes alertes,
                                          Historique historique) {
        Scanner clavier = new Scanner(System.in);
        while (clavier.hasNextLine()) {
            String[] mots = clavier.nextLine().trim().split("\\s+");
            switch (mots[0].toLowerCase()) {
                case "":
                    break;
                case "serres":
                    afficherSerres(registre.lister(), alertes);
                    break;
                case "alertes":
                    afficherAlertes(alertes.lister());
                    break;
                case "historique":
                    afficherHistorique(historique, mots.length > 1 ? mots[1] : "");
                    break;
                case "quitter":
                    return true;
                default:
                    System.out.println("Commandes : serres, alertes, historique SERRE_01, quitter");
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

    /** Affiche les 10 dernières mesures d'une serre. */
    private static void afficherHistorique(Historique historique, String serreId) {
        try {
            List<Mesure> mesures = historique.chercherMesures(serreId, LocalDateTime.MIN, LocalDateTime.MAX);
            System.out.println("--- " + mesures.size() + " mesure(s) pour " + serreId + ", les 10 dernieres ---");
            for (Mesure m : mesures.subList(Math.max(0, mesures.size() - 10), mesures.size())) {
                System.out.println(m);
            }
        } catch (IOException e) {
            System.out.println("Historique illisible : " + e.getMessage());
        }
    }

    private static void afficherAlertes(List<Alerte> alertes) {
        System.out.println("--- " + alertes.size() + " alerte(s) ---");
        for (Alerte alerte : alertes) {
            System.out.println(alerte);
        }
    }
}
