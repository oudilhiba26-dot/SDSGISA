package test;

import java.time.LocalDateTime;
import java.util.Locale;

/** Ce que les classes de test ont en commun : compter les échecs et fabriquer les messages des agents. */
class OutilsTest {
    private static int echecs = 0;

    private OutilsTest() {
    }

    static void verifier(String description, boolean reussi) {
        System.out.println((reussi ? "  [REUSSI] " : "  [ECHEC]  ") + description);
        if (!reussi) {
            echecs++;
        }
    }

    /** Affiche le bilan et termine le programme (code 1 s'il y a un échec). */
    static void terminer() {
        System.out.println(echecs == 0 ? "TOUS LES TESTS SONT REUSSIS" : echecs + " VERIFICATION(S) EN ECHEC");
        System.exit(echecs == 0 ? 0 : 1);
    }

    /** L'heure des messages de test : 10:30 et le nombre de secondes donné. */
    static LocalDateTime date(int seconde) {
        return LocalDateTime.of(2026, 12, 25, 10, 30, seconde);
    }

    static String mesure(String id, String temperature, String air, String sol, int seconde) {
        return "{\"serreId\":\"" + id + "\",\"temperature\":" + temperature + ",\"humiditeAir\":" + air
                + ",\"humiditeSol\":" + sol + "," + fin(seconde);
    }

    /** Une mesure où seule la température est intéressante. */
    static String mesure(String id, String temperature, int seconde) {
        return mesure(id, temperature, "60.0", "50.0", seconde);
    }

    static String identification(String id, String nom) {
        return "{\"type\":\"IDENTIFICATION\",\"serreId\":\"" + id + "\",\"nom\":\"" + nom
                + "\",\"site\":\"Agadir\",\"surface\":500.0," + fin(0);
    }

    /** Un événement du capteur de température. */
    static String evenement(String id, String type, String valeur, int seconde) {
        return "{\"type\":\"" + type + "\",\"serreId\":\"" + id + "\",\"capteur\":\"temperature\",\"valeur\":"
                + valeur + ",\"message\":\"test\"," + fin(seconde);
    }

    /** Un événement qui concerne la serre entière. */
    static String evenementConfigure(String id, String message, int seconde) {
        return "{\"type\":\"EVENEMENT_CONFIGURE\",\"serreId\":\"" + id + "\",\"capteur\":null,\"valeur\":null,"
                + "\"message\":\"" + message + "\"," + fin(seconde);
    }

    private static String fin(int seconde) {
        return String.format(Locale.US, "\"timestamp\":\"2026-12-25T10:30:%02d\"}", seconde);
    }
}
