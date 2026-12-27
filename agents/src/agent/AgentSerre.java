package agent;

import java.io.IOException;
import java.util.Scanner;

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
        Thread incidents = new Thread(new IncidentsProgrammes(serre, config), "incidents");

        serre.appliquerScenario(config.texte("scenario", "NORMAL"));

        simulation.start();
        udp.start();
        tcp.start();
        incidents.start();
        System.out.println("Agent " + serre.getId() + " demarre. Tapez aide pour voir les commandes.");

        boolean quitter = ecouterClavier(serre);
        if (quitter) {
            simulation.interrupt();
            udp.interrupt();
            tcp.interrupt();
            incidents.interrupt();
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
