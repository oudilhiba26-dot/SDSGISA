package test;

import java.io.IOException;
import java.nio.file.Files;

/** Ce que les classes de test ont en commun. */
public class OutilsTest {
    private static int echecs = 0;

    public static void verifier(String description, boolean reussi) {
        System.out.println((reussi ? "  [REUSSI] " : "  [ECHEC]  ") + description);
        if (!reussi) {
            echecs++;
        }
    }

    /** Affiche le bilan et arrête le programme, avec ses threads. */
    public static void terminer() {
        System.out.println(echecs == 0 ? "TOUS LES TESTS SONT REUSSIS" : echecs + " TEST(S) EN ECHEC");
        System.exit(echecs == 0 ? 0 : 1);
    }

    /** Un dossier vide, pour ne pas toucher au vrai historique. */
    public static String nouveauDossier() throws IOException {
        return Files.createTempDirectory("test-serveur").toString();
    }

    /** Le message JSON d'une mesure. temperature peut être "null" : capteur en panne. */
    public static String mesure(String serreId, String temperature, int seconde) {
        return "{\"serreId\":\"" + serreId + "\",\"temperature\":" + temperature
                + ",\"humiditeAir\":60.0,\"humiditeSol\":50.0,\"timestamp\":\"" + date(seconde) + "\"}";
    }

    public static String identification(String serreId) {
        return "{\"type\":\"IDENTIFICATION\",\"serreId\":\"" + serreId + "\",\"nom\":\"Serre " + serreId
                + "\",\"site\":\"Agadir\",\"surface\":500.0,\"timestamp\":\"" + date(0) + "\"}";
    }

    /** Un événement du capteur de température. */
    public static String evenement(String serreId, String type, String valeur, int seconde) {
        return "{\"type\":\"" + type + "\",\"serreId\":\"" + serreId + "\",\"capteur\":\"temperature\",\"valeur\":"
                + valeur + ",\"message\":\"test\",\"timestamp\":\"" + date(seconde) + "\"}";
    }

    /** seconde : entre 10 et 59, ou 0. */
    private static String date(int seconde) {
        return "2026-12-25T10:30:" + (seconde == 0 ? "00" : "" + seconde);
    }

}
