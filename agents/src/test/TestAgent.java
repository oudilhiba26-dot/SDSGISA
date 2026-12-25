package test;

import agent.Capteur;
import agent.ConfigAgent;
import agent.EmetteurTCP;
import agent.Json;
import agent.Serre;
import agent.TypeEvenement;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Tests automatiques de l'agent. À lancer depuis le dossier agents, sans serveur. */
public class TestAgent {
    private static int echecs = 0;

    public static void main(String[] args) throws Exception {
        testerScenarios();
        testerAlertes();
        testerMessages();
        testerReglages();
        testerEnvoiTcp();
        System.out.println(echecs == 0 ? "TOUS LES TESTS SONT REUSSIS" : echecs + " VERIFICATION(S) EN ECHEC");
        System.exit(echecs == 0 ? 0 : 1);
    }

    private static void testerScenarios() throws IOException {
        Serre serre = new Serre(config("temperature.variation=0\nscenario.INONDATION.humiditeSol=95"));
        Capteur temperature = serre.capteurs().get(0);
        serre.appliquerScenario("CANICULE");
        temperature.evoluer();
        verifier("canicule : 24 devient 25.8", temperature.lire() == 25.8);
        serre.appliquerScenario("CANICUL");
        temperature.evoluer();
        verifier("faute de frappe : la canicule continue", temperature.lire() == 27.4);

        Capteur sol = serre.capteurs().get(2);
        serre.appliquerScenario("inondation");
        for (int i = 0; i < 20; i++) {
            sol.evoluer();
        }
        verifier("scenario ajoute dans les reglages : le sol depasse 80", sol.lire() > 80);
    }

    private static void testerAlertes() throws IOException {
        Serre serre = new Serre(config("temperature.variation=0"));
        Capteur temperature = serre.capteurs().get(0);
        serre.appliquerScenario("CANICULE");
        List<Double> alertes = avancer(temperature, 60, TypeEvenement.DEPASSEMENT_SEUIL);
        verifier("une seule alerte, avec une valeur au-dessus de 35", alertes.size() == 1 && alertes.get(0) > 35);
        serre.appliquerScenario("NORMAL");
        List<Double> retours = avancer(temperature, 60, TypeEvenement.RETOUR_NORMAL);
        verifier("un seul retour a la normale, a 34 ou moins", retours.size() == 1 && retours.get(0) <= 34);
    }

    /** Fait avancer le capteur et renvoie sa valeur à chaque événement du type demandé. */
    private static List<Double> avancer(Capteur capteur, int pas, TypeEvenement type) {
        List<Double> valeurs = new ArrayList<>();
        for (int i = 0; i < pas; i++) {
            capteur.evoluer();
            if (capteur.verifierSeuils() == type) {
                valeurs.add(capteur.lire());
            }
        }
        return valeurs;
    }

    private static void testerMessages() throws IOException {
        Locale.setDefault(Locale.FRANCE);
        Serre serre = new Serre(config(""));
        verifier("nombres avec un point, meme en francais", Json.mesure(serre).contains("\"temperature\":24.0,"));
        serre.changerPanne("temperature", true);
        verifier("capteur en panne : null", Json.mesure(serre).contains("\"temperature\":null,"));
    }

    private static void testerReglages() throws IOException {
        verifier("virgule refusee, avec le nom du reglage", refuse("temperature.seuilMax", "35,5"));
        verifier("scenario incorrect refuse, avec le nom du reglage", refuse("scenario.GEL.temperature", "abc"));
        String erreur = "";
        try {
            config("envoi.periodeMs=-1").entier("envoi.periodeMs", 1, 1000);
        } catch (IllegalArgumentException e) {
            erreur = e.getMessage();
        }
        verifier("duree negative refusee, avec le nom du reglage", erreur.contains("envoi.periodeMs"));
    }

    private static boolean refuse(String cle, String valeur) throws IOException {
        try {
            new Serre(config(cle + "=" + valeur));
            return false;
        } catch (IllegalArgumentException e) {
            return e.getMessage().contains(cle);
        }
    }

    /** Le faux serveur accepte l'identification, refuse A, coupe la connexion pour B, puis accepte B. */
    private static void testerEnvoiTcp() throws Exception {
        String[] reponses = {"OK\n", "ERREUR test\n", "", "OK\n"};
        StringBuilder recus = new StringBuilder();
        Serre serre = new Serre(config(""));
        serre.publier(TypeEvenement.EVENEMENT_CONFIGURE, null, "A");
        serre.publier(TypeEvenement.EVENEMENT_CONFIGURE, null, "B");
        try (ServerSocket serveur = new ServerSocket(0)) {
            serveur.setSoTimeout(10000);
            Thread tcp = new Thread(new EmetteurTCP(serre, "localhost", serveur.getLocalPort(), 2000, 1));
            tcp.start();
            for (String reponse : reponses) {
                try (Socket agent = serveur.accept()) {
                    String ligne = new BufferedReader(
                            new InputStreamReader(agent.getInputStream(), StandardCharsets.UTF_8)).readLine();
                    recus.append(ligne.contains("IDENTIFICATION") ? "I" : ligne.contains("\"A\"") ? "A" : "B");
                    agent.getOutputStream().write(reponse.getBytes(StandardCharsets.UTF_8));
                }
            }
            tcp.interrupt();
            tcp.join(5000); // son dernier message s'affiche avant le bilan
        }
        verifier("message refuse abandonne, reseau coupe reessaye", recus.toString().equals("IABB"));
    }

    /** Les réglages de serre1, avec des lignes ajoutées à la fin (la dernière valeur gagne). */
    private static ConfigAgent config(String lignes) throws IOException {
        String modele = new String(Files.readAllBytes(Paths.get("config/serre1.properties")), StandardCharsets.UTF_8);
        Path fichier = Files.createTempFile("agent", ".properties");
        try {
            Files.write(fichier, (modele + "\n" + lignes + "\n").getBytes(StandardCharsets.UTF_8));
            return new ConfigAgent(fichier.toString());
        } finally {
            Files.delete(fichier);
        }
    }

    private static void verifier(String description, boolean reussi) {
        System.out.println((reussi ? "  [REUSSI] " : "  [ECHEC]  ") + description);
        if (!reussi) {
            echecs++;
        }
    }
}
