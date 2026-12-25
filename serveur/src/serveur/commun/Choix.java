package serveur.commun;

import java.util.Arrays;
import java.util.Locale;

/** Transforme un texte reçu (JSON, adresse, configuration) en valeur d'une énumération. */
public class Choix {
    private Choix() {
    }

    /** Lance IllegalArgumentException, avec la liste des valeurs possibles, si le texte est inconnu. */
    public static <T extends Enum<T>> T lire(String texte, Class<T> type) {
        try {
            return Enum.valueOf(type, texte.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("valeur inconnue : " + texte + ", il faut une de celles-ci : "
                    + Arrays.toString(type.getEnumConstants()));
        }
    }
}
