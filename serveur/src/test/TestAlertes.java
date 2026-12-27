package test;

import static test.OutilsTest.evenement;
import static test.OutilsTest.verifier;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import serveur.ConfigServeur;
import serveur.commun.Alerte;
import serveur.commun.StatutSerre;
import serveur.traitement.SurveillantAgents;

/** Teste les seuils (de 10 à 35 degrés), les pannes, les agents inactifs, le redémarrage et les réglages faux. */
public class TestAlertes {
    private static ServeurDeTest serveur;

    public static void main(String[] args) throws Exception {
        depassementEtRetour();
        capteurEnPanne();
        evenementsEnRetard();
        agentInactif();
        redemarrage();
        reglagesFaux();
        OutilsTest.terminer();
    }

    private static void depassementEtRetour() throws IOException {
        serveur = new ServeurDeTest(OutilsTest.nouveauDossier());
        serveur.mesure("S1", "35.0", 10);
        verifier("35.0 est encore permis", nombreOuvertes() == 0);
        serveur.mesure("S1", "36.0", 15);
        serveur.mesure("S1", "37.0", 20);
        serveur.evenement(evenement("S1", "DEPASSEMENT_SEUIL", "36.0", 15));
        verifier("une seule alerte pour deux mesures UDP et l'evenement TCP", serveur.alertes.lister().size() == 1);
        verifier("la serre est en ALERTE", statut() == StatutSerre.ALERTE);
        serveur.mesure("S1", "34.5", 25);
        verifier("34.5 est dans la marge : l'alerte reste ouverte", nombreOuvertes() == 1);
        serveur.mesure("S1", "34.0", 30);
        verifier("34.0 : l'alerte est fermee, la serre est NORMAL",
                nombreOuvertes() == 0 && statut() == StatutSerre.NORMAL);
        serveur.mesure("S1", "9.0", 35);
        verifier("trop froid : une nouvelle alerte", serveur.alertes.lister().size() == 2);
    }

    private static void capteurEnPanne() throws IOException {
        serveur = new ServeurDeTest(OutilsTest.nouveauDossier());
        serveur.mesure("S1", "null", 10);
        verifier("panne d'un capteur : une alerte", nombreOuvertes() == 1);
        serveur.evenement(evenement("S1", "CAPTEUR_REPARE", "24.0", 15));
        verifier("capteur repare : l'alerte est fermee", nombreOuvertes() == 0);
    }

    private static void evenementsEnRetard() throws IOException {
        serveur = new ServeurDeTest(OutilsTest.nouveauDossier());
        serveur.mesure("S1", "36.0", 30);
        serveur.evenement(evenement("S1", "RETOUR_NORMAL", "33.9", 10));
        verifier("un ancien retour a la normale ne ferme pas une alerte plus recente", nombreOuvertes() == 1);
        String retour = evenement("S1", "RETOUR_NORMAL", "33.9", 40);
        verifier("un evenement recu deux fois est reconnu", serveur.evenement(retour) && !serveur.evenement(retour));
        verifier("le retour a la normale recent ferme l'alerte", nombreOuvertes() == 0);
    }

    private static void agentInactif() throws Exception {
        serveur = new ServeurDeTest(OutilsTest.nouveauDossier());
        SurveillantAgents surveillant = new SurveillantAgents(serveur.registre, serveur.alertes, 1);
        serveur.mesure("S1", "24.0", 10);
        surveillant.verifier();
        verifier("agent actif : pas d'alerte", statut() == StatutSerre.NORMAL);
        Thread.sleep(2100);
        surveillant.verifier();
        surveillant.verifier();
        verifier("agent silencieux : INACTIF, avec une seule alerte",
                statut() == StatutSerre.INACTIF && nombreOuvertes() == 1);
        serveur.mesure("S1", "24.0", 15);
        verifier("l'agent est revenu : l'alerte est fermee", statut() == StatutSerre.NORMAL);
    }

    private static void redemarrage() throws IOException {
        String dossier = OutilsTest.nouveauDossier();
        serveur = new ServeurDeTest(dossier);
        serveur.evenement(OutilsTest.identification("S1"));
        serveur.mesure("S1", "36.0", 10);
        serveur = new ServeurDeTest(dossier);
        verifier("apres un redemarrage : serre, derniere valeur et alerte retrouvees",
                serveur.registre.lister().get(0).getNom().equals("Serre S1")
                        && serveur.registre.lister().get(0).getValeur("temperature") == 36.0 && nombreOuvertes() == 1);
        serveur.mesure("S1", "24.0", 15);
        verifier("l'alerte retrouvee peut etre fermee", nombreOuvertes() == 0);
    }

    private static void reglagesFaux() throws IOException {
        verifier("un delai negatif est refuse", refuse("inactivite.delaiSecondes", "-1"));
        verifier("un seuil min plus grand que le max est refuse", refuse("seuil.temperature.min", "50"));
        verifier("un seuil faux pour une seule serre est refuse", refuse("seuil.S1.temperature.max", "5"));
    }

    /** Ajoute une ligne à la fin du fichier de configuration (la dernière valeur gagne), puis essaie de le lire. */
    private static boolean refuse(String cle, String valeur) throws IOException {
        Path fichier = Files.createTempFile("serveur", ".properties");
        Files.writeString(fichier, Files.readString(Path.of("config/serveur.properties")) + "\n" + cle + "=" + valeur);
        try {
            new ConfigServeur(fichier.toString()).entier("inactivite.delaiSecondes");
            return false;
        } catch (IllegalArgumentException e) {
            System.out.println("  " + e.getMessage());
            return true;
        } finally {
            Files.delete(fichier);
        }
    }

    private static int nombreOuvertes() {
        int nombre = 0;
        for (Alerte a : serveur.alertes.lister()) {
            if (a.estOuverte()) {
                nombre++;
            }
        }
        return nombre;
    }

    private static StatutSerre statut() {
        return serveur.alertes.calculerStatut("S1");
    }
}
