package serveur;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Le format des dates affichées à l'écran, le même partout. */
class Heure {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd/MM HH:mm:ss");

    private Heure() {
    }

    static String afficher(LocalDateTime date) {
        return date.format(FORMAT);
    }
}
