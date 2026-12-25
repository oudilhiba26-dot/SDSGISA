package agent;

import java.io.IOException;
import java.util.Scanner;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Point d'entrée : lit la configuration, démarre les threads, écoute le clavier. */
public class AgentSerre {
    private static final int PERIODE_MAX_MS = 3600000; // une heure

    public static void main(String[] args) {
        if (args.length != 1) {
            System.out.println("Utilisation : java -cp out agent.AgentSerre config/serre1.properties");
            return;
        }
        try {
            demarrer(new ConfigAgent(args[0]));
        } catch (IOException e) {
            System.out.println("Impossible de lire le fichier " + args[0]);
        } catch (IllegalArgumentException e) {
            System.out.println("Configuration invalide : " + e.getMessage());
        }
    }

    private static void demarrer(ConfigAgent config) {
        Serre serre = new Serre(config);
        String hote = config.texte("serveur.hote");

        Thread simulation = new Thread(
                new SimulateurCapteurs(serre, config.entier("simulation.periodeMs", 1, PERIODE_MAX_MS)), "simulation");
        Thread udp = new Thread(
                new EmetteurUDP(serre, hote, config.entier("serveur.portUDP", 1, 65535),
                        config.entier("envoi.periodeMs", 1, PERIODE_MAX_MS)), "udp");
        Thread tcp = new Thread(
                new EmetteurTCP(serre, hote, config.entier("serveur.portTCP", 1, 65535),
                        config.entier("tcp.delaiMs", 1, PERIODE_MAX_MS),
                        config.entier("tcp.nouvelEssaiSecondes", 1, 3600)), "tcp");
        ScheduledExecutorService minuterie = Executors.newSingleThreadScheduledExecutor();

        serre.appliquerScenario(config.texte("scenario", "NORMAL"));
        programmerIncidents(config, serre, minuterie);

        simulation.start();
        udp.start();
        tcp.start();
        System.out.println("Agent " + serre.id + " demarre. Tapez aide pour voir les commandes.");

        boolean quitter = ecouterClavier(serre);
        if (quitter) {
            minuterie.shutdownNow();
            simulation.interrupt();
            udp.interrupt();
            tcp.interrupt();
        }
    }

    /** Incidents prévus dans le fichier de configuration (facultatifs). */
    private static void programmerIncidents(ConfigAgent config, Serre serre, ScheduledExecutorService minuterie) {
        // On lit et on vérifie tous les réglages avant de programmer le premier incident
        int panne = config.secondesFacultatives("panne.apresSecondes");
        String capteur = panne > 0 ? config.texte("panne.capteur") : "";
        int coupure = config.secondesFacultatives("coupure.apresSecondes");
        int duree = coupure > 0 ? config.entier("coupure.dureeSecondes", 1, ConfigAgent.SECONDES_MAX) : 0;
        int evenement = config.secondesFacultatives("evenement.apresSecondes");
        String message = evenement > 0 ? config.texte("evenement.message") : "";

        if (panne > 0) {
            minuterie.schedule(() -> serre.changerPanne(capteur, true), panne, TimeUnit.SECONDS);
        }
        if (coupure > 0) {
            minuterie.schedule(() -> serre.couperReseau(duree), coupure, TimeUnit.SECONDS);
        }
        if (evenement > 0) {
            minuterie.schedule(() -> serre.publier(TypeEvenement.EVENEMENT_CONFIGURE, null, message),
                    evenement, TimeUnit.SECONDS);
        }
    }

    /** Renvoie true si l'utilisateur a tapé quitter, false si le clavier n'est pas disponible. */
    private static boolean ecouterClavier(Serre serre) {
        Scanner clavier = new Scanner(System.in);
        while (clavier.hasNextLine()) {
            String[] mots = clavier.nextLine().trim().split("\\s+");
            String argument = mots.length > 1 ? mots[1] : "";
            switch (mots[0].toLowerCase()) {
                case "":
                    break;
                case "scenario":
                    serre.appliquerScenario(argument);
                    break;
                case "panne":
                    serre.changerPanne(argument, true);
                    break;
                case "reparer":
                    serre.changerPanne(argument, false);
                    break;
                case "coupure":
                    if (argument.matches("\\d{1,5}")) {
                        serre.couperReseau(Integer.parseInt(argument));
                    } else {
                        System.out.println("Exemple : coupure 20");
                    }
                    break;
                case "quitter":
                    return true;
                default:
                    System.out.println("Commandes : scenario NORMAL|CANICULE|SECHERESSE|GEL ; panne temperature ; "
                            + "reparer temperature ; coupure 20 ; quitter");
            }
        }
        return false;
    }
}
