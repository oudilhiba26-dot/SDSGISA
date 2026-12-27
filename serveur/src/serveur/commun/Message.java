package serveur.commun;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Un message JSON simple, reçu d'un agent ou de l'interface Web. */
public class Message {
    /**
     * Cherche les morceaux "nom": valeur.
     * Groupe 1 : le nom. Groupe 2 : la valeur si c'est un texte. Groupe 3 : la valeur si c'est un nombre ou null.
     */
    private static final Pattern CHAMP =
            Pattern.compile("\"(\\w+)\"\\s*:\\s*(?:\"([^\"\\\\]*(?:\\\\.[^\"\\\\]*)*)\"|([^\\s,}\"]+))");

    private final Map<String, String> champs = new HashMap<>();

    public Message(String json) {
        Matcher champ = CHAMP.matcher(json);
        while (champ.find()) {
            if (champ.group(2) != null) {
                champs.put(champ.group(1), enleverAntislash(champ.group(2)));
            } else if (champ.group(3).equals("null")) {
                champs.put(champ.group(1), null);
            } else {
                champs.put(champ.group(1), champ.group(3));
            }
        }
    }

    /** Dans un texte JSON, \" veut dire " et \n veut dire retour à la ligne. */
    private static String enleverAntislash(String texte) {
        StringBuilder resultat = new StringBuilder();
        for (int i = 0; i < texte.length(); i++) {
            char c = texte.charAt(i);
            if (c == '\\') {
                i++;
                c = texte.charAt(i);
                if (c == 'n' || c == 'r' || c == 't') {
                    c = ' ';
                }
            }
            resultat.append(c);
        }
        return resultat.toString();
    }

    /** Le champ doit être présent, mais il peut valoir null. */
    public String texteOuNull(String nom) {
        if (!champs.containsKey(nom)) {
            throw new IllegalArgumentException("champ manquant : " + nom);
        }
        return champs.get(nom);
    }

    public String texte(String nom) {
        String valeur = texteOuNull(nom);
        if (valeur == null || valeur.trim().isEmpty()) {
            throw new IllegalArgumentException("champ vide : " + nom);
        }
        return valeur;
    }

    /** Un capteur en panne envoie null. */
    public Double nombreOuNull(String nom) {
        String valeur = texteOuNull(nom);
        return valeur == null ? null : Double.valueOf(valeur);
    }

    public LocalDateTime date(String nom) {
        return Heure.lire(texte(nom));
    }
}
