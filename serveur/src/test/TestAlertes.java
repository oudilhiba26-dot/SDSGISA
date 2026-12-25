package test;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CountDownLatch;
import serveur.Alerte;
import serveur.GestionnaireAlertes;
import serveur.Historique;
import serveur.Message;
import serveur.RegistreSerres;
import serveur.Seuils;
import serveur.StatutSerre;
import serveur.SurveillantAgents;

/** Teste les seuils, les alertes et la détection des agents inactifs, sans réseau. */
public class TestAlertes {
    private static int echecs = 0;
    private static GestionnaireAlertes alertes;
    private static RegistreSerres registre;

    public static void main(String[] args) throws Exception {
        seuilsConfigurables();
        depassementEtRetour();
        capteurEnPanne();
        evenementsEnRetard();
        agentInactif();
        udpEtTcpEnMemeTemps();
        System.out.println(echecs == 0 ? "TOUS LES TESTS SONT REUSSIS" : echecs + " VERIFICATION(S) EN ECHEC");
        System.exit(echecs == 0 ? 0 : 1);
    }

    private static void seuilsConfigurables() throws IOException {
        recommencer("seuil.S2.temperature.max", "38");
        mesure("S1", "36.0", 0);
        mesure("S2", "36.0", 0);
        verifier("seuil general pour S1, seuil particulier pour S2", ouvertes("S1") == 1 && ouvertes("S2") == 0);
        verifier("seuils incoherents refuses au demarrage", refuse("seuil.S3.temperature.max", "5"));
        verifier("seuil mal ecrit refuse au demarrage", refuse("seuil.temperatur.max", "35"));
        verifier("seuil qui n'est pas un nombre refuse au demarrage", refuse("seuil.humiditeSol.min", "abc"));
    }

    private static void depassementEtRetour() throws IOException {
        recommencer();
        mesure("S1", "35.0", 0);
        verifier("35.0 est encore permis", ouvertes("S1") == 0);
        mesure("S1", "35.1", 1);
        mesure("S1", "36.0", 2);
        evenement("S1", "DEPASSEMENT_SEUIL", "36.0", 2);
        verifier("une seule alerte pour plusieurs mesures et l'evenement TCP", alertes.lister().size() == 1);
        verifier("la serre est en ALERTE", alertes.statut("S1") == StatutSerre.ALERTE);
        mesure("S1", "34.5", 3);
        verifier("34.5 : dans la marge, l'alerte reste ouverte", ouvertes("S1") == 1);
        mesure("S1", "34.0", 4);
        verifier("34.0 : l'alerte est fermee et conservee", ouvertes("S1") == 0 && alertes.lister().size() == 1
                && alertes.statut("S1") == StatutSerre.NORMAL);
        mesure("S1", "9.0", 5);
        verifier("trop froid : une nouvelle alerte est creee", alertes.lister().size() == 2);
    }

    private static void capteurEnPanne() throws IOException {
        recommencer();
        mesure("S1", "36.0", 0);
        mesure("S1", "null", 1);
        verifier("panne : nouvelle alerte, l'alerte de seuil reste ouverte", ouvertes("S1") == 2);
        mesure("S1", "24.0", 2);
        verifier("capteur repare et valeur normale : tout est ferme", ouvertes("S1") == 0);
    }

    private static void evenementsEnRetard() throws IOException {
        recommencer();
        mesure("S1", "36.0", 30);
        evenement("S1", "RETOUR_NORMAL", "33.9", 10);
        verifier("un ancien retour a la normale ne ferme pas une alerte plus recente", ouvertes("S1") == 1);
        evenement("S1", "RETOUR_NORMAL", "33.9", 40);
        verifier("un retour a la normale recent la ferme", ouvertes("S1") == 0);
        evenement("S1", "DEPASSEMENT_SEUIL", "35.4", 50);
        evenement("S1", "RETOUR_NORMAL", "33.9", 55);
        evenement("S1", "DEPASSEMENT_SEUIL", "35.4", 50);
        verifier("un evenement recu deux fois ne rouvre pas l'alerte", ouvertes("S1") == 0);
    }

    private static void agentInactif() throws Exception {
        recommencer();
        SurveillantAgents surveillant = new SurveillantAgents(registre, alertes, 200);
        mesure("S1", "24.0", 0);
        surveillant.run();
        verifier("agent actif : pas d'alerte", alertes.statut("S1") == StatutSerre.NORMAL);
        Thread.sleep(300);
        surveillant.run();
        surveillant.run();
        verifier("agent silencieux : INACTIF, une seule alerte",
                alertes.statut("S1") == StatutSerre.INACTIF && alertes.lister().size() == 1);
        mesure("S1", "24.0", 1);
        surveillant.run();
        verifier("agent revenu : l'alerte est fermee", alertes.statut("S1") == StatutSerre.NORMAL);
    }

    /** 200 fois : la mesure UDP et l'événement TCP arrivent exactement en même temps. */
    private static void udpEtTcpEnMemeTemps() throws Exception {
        recommencer();
        for (int i = 0; i < 200; i++) {
            String id = "C" + i;
            CountDownLatch depart = new CountDownLatch(1);
            Thread udp = new Thread(() -> {
                attendre(depart);
                mesure(id, "36.0", 0);
            });
            Thread tcp = new Thread(() -> {
                attendre(depart);
                evenement(id, "DEPASSEMENT_SEUIL", "36.0", 0);
            });
            udp.start();
            tcp.start();
            depart.countDown();
            udp.join();
            tcp.join();
        }
        verifier("UDP et TCP simultanes : 200 serres, 200 alertes, aucun doublon", alertes.lister().size() == 200);
    }

    // ---------- Outils ----------

    /** Nouveau serveur vide. exception : une clé et une valeur à ajouter à la configuration. */
    private static void recommencer(String... exception) throws IOException {
        Historique historique = new Historique(Files.createTempDirectory("test-alertes"));
        historique.ouvrir();
        alertes = new GestionnaireAlertes(new Seuils(config(exception)), historique);
        registre = new RegistreSerres(alertes, historique);
    }

    private static Properties config(String... exception) {
        Properties p = new Properties();
        p.setProperty("seuil.temperature.min", "10");
        p.setProperty("seuil.temperature.max", "35");
        p.setProperty("seuil.humiditeAir.min", "40");
        p.setProperty("seuil.humiditeAir.max", "85");
        p.setProperty("seuil.humiditeSol.min", "30");
        p.setProperty("seuil.humiditeSol.max", "80");
        p.setProperty("seuil.margeRetour", "1.0");
        if (exception.length == 2) {
            p.setProperty(exception[0], exception[1]);
        }
        return p;
    }

    private static boolean refuse(String cle, String valeur) {
        try {
            new Seuils(config(cle, valeur));
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    private static void mesure(String id, String temperature, int seconde) {
        registre.traiterMesure(new Message("{\"serreId\":\"" + id + "\",\"temperature\":" + temperature
                + ",\"humiditeAir\":60.0,\"humiditeSol\":50.0," + date(seconde)));
    }

    private static void evenement(String id, String type, String valeur, int seconde) {
        registre.traiterEvenement(new Message("{\"type\":\"" + type + "\",\"serreId\":\"" + id
                + "\",\"capteur\":\"temperature\",\"valeur\":" + valeur + ",\"message\":\"test\"," + date(seconde)));
    }

    private static String date(int seconde) {
        return String.format("\"timestamp\":\"2026-12-25T10:30:%02d\"}", seconde);
    }

    private static long ouvertes(String serreId) {
        List<Alerte> liste = alertes.lister();
        return liste.stream().filter(a -> a.estOuverte() && a.getSerreId().equals(serreId)).count();
    }

    private static void attendre(CountDownLatch depart) {
        try {
            depart.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void verifier(String description, boolean reussi) {
        System.out.println((reussi ? "  [REUSSI] " : "  [ECHEC]  ") + description);
        if (!reussi) {
            echecs++;
        }
    }
}
