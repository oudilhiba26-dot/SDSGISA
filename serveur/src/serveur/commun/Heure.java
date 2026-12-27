package serveur.commun;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/** Les dates du projet, au format 2026-12-25T10:30:00. */
public class Heure {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    /** L'heure actuelle, à la seconde près. */
    public static LocalDateTime maintenant() {
        return LocalDateTime.now().withNano(0);
    }

    public static String ecrire(LocalDateTime date) {
        return date.format(FORMAT);
    }

    public static LocalDateTime lire(String texte) {
        try {
            return LocalDateTime.parse(texte);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("date invalide : " + texte);
        }
    }

    /** Vrai si la date est dans la période. Une borne null veut dire « sans limite ». */
    public static boolean estEntre(LocalDateTime date, LocalDateTime depuis, LocalDateTime jusqua) {
        if (depuis != null && date.isBefore(depuis)) {
            return false;
        }
        return jusqua == null || !date.isAfter(jusqua);
    }
}
