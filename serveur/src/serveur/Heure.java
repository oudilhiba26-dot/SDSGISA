package serveur;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Le format des dates : court pour l'écran, complet pour les fichiers et le JSON. */
class Heure {
    private static final DateTimeFormatter ECRAN = DateTimeFormatter.ofPattern("dd/MM HH:mm:ss");
    private static final DateTimeFormatter COMPLET = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private Heure() {
    }

    static String afficher(LocalDateTime date) {
        return date.format(ECRAN);
    }

    static String ecrire(LocalDateTime date) {
        return date.format(COMPLET);
    }

    /** Bornes incluses. Une borne null veut dire « sans limite ». */
    static boolean estEntre(LocalDateTime date, LocalDateTime depuis, LocalDateTime jusqua) {
        return (depuis == null || !date.isBefore(depuis)) && (jusqua == null || !date.isAfter(jusqua));
    }
}
