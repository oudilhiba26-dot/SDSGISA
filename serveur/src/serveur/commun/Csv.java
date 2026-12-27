package serveur.commun;

import java.time.LocalDateTime;
import java.util.List;

/** Écrit du CSV. */
public class Csv {

    /** Les valeurs sont séparées par des ; et null donne une case vide. */
    public static String ligne(Object... valeurs) {
        String ligne = "";
        for (int i = 0; i < valeurs.length; i++) {
            if (i > 0) {
                ligne += ";";
            }
            ligne += texte(valeurs[i]);
        }
        return ligne;
    }

    /** Le contenu d'un fichier CSV : les noms de colonnes, puis une ligne par objet. */
    public static String fichier(String colonnes, List<? extends ObjetCsv> objets) {
        StringBuilder csv = new StringBuilder(colonnes + "\n");
        for (ObjetCsv objet : objets) {
            csv.append(objet.toCsv()).append("\n");
        }
        return csv.toString();
    }

    private static String texte(Object valeur) {
        if (valeur == null) {
            return "";
        }
        if (valeur instanceof LocalDateTime) {
            return Heure.ecrire((LocalDateTime) valeur);
        }
        // Un ; ou un retour à la ligne dans un texte couperait la ligne au mauvais endroit
        return valeur.toString().replace(";", ",").replace("\n", " ").replace("\r", " ");
    }
}
