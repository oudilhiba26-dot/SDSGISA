package serveur;

import java.util.HashMap;
import java.util.Map;

/**
 * Lit un objet JSON simple (sans objet ni tableau imbriqué), comme ceux des agents.
 * Les valeurs obtenues sont des String, des Double, des Boolean ou null.
 */
public class LecteurJson {
    private final String texte;
    private int position = 0;

    private LecteurJson(String texte) {
        this.texte = texte;
    }

    /** Lance IllegalArgumentException si le texte n'est pas un JSON valide. */
    public static Map<String, Object> lire(String texte) {
        return new LecteurJson(texte).lireObjet();
    }

    private Map<String, Object> lireObjet() {
        Map<String, Object> champs = new HashMap<>();
        attendre('{');
        if (prochain() == '}') {
            position++;
        } else {
            char separateur;
            do {
                prochain();
                String nom = lireTexte();
                attendre(':');
                champs.put(nom, lireValeur());
                separateur = prochain();
                position++;
            } while (separateur == ',');
            if (separateur != '}') {
                throw erreur("virgule ou } attendue");
            }
        }
        if (!texte.substring(position).trim().isEmpty()) {
            throw erreur("texte en trop apres l'objet");
        }
        return champs;
    }

    private Object lireValeur() {
        if (prochain() == '"') {
            return lireTexte();
        }
        int debut = position;
        while (position < texte.length() && ",} \t\r\n".indexOf(texte.charAt(position)) < 0) {
            position++;
        }
        String mot = texte.substring(debut, position);
        switch (mot) {
            case "null":
                return null;
            case "true":
                return Boolean.TRUE;
            case "false":
                return Boolean.FALSE;
            default:
                if (!mot.matches("-?\\d+(\\.\\d+)?([eE][+-]?\\d+)?")) {
                    throw erreur("valeur inattendue : " + mot);
                }
                return Double.valueOf(mot);
        }
    }

    private String lireTexte() {
        attendre('"');
        StringBuilder resultat = new StringBuilder();
        while (true) {
            char c = suivant();
            if (c == '"') {
                return resultat.toString();
            }
            resultat.append(c == '\\' ? lireEchappement() : c);
        }
    }

    /** Lit ce qui suit un antislash dans un texte JSON. */
    private char lireEchappement() {
        char c = suivant();
        switch (c) {
            case '"':
            case '\\':
            case '/':
                return c;
            case 'n':
                return '\n';
            case 'r':
                return '\r';
            case 't':
                return '\t';
            case 'b':
                return '\b';
            case 'f':
                return '\f';
            case 'u':
                int code = 0;
                for (int i = 0; i < 4; i++) {
                    int chiffre = Character.digit(suivant(), 16);
                    if (chiffre < 0) {
                        throw erreur("code unicode invalide");
                    }
                    code = code * 16 + chiffre;
                }
                return (char) code;
            default:
                throw erreur("echappement inconnu");
        }
    }

    /** Saute les espaces et renvoie le prochain caractère sans le consommer. */
    private char prochain() {
        while (position < texte.length() && Character.isWhitespace(texte.charAt(position))) {
            position++;
        }
        if (position >= texte.length()) {
            throw erreur("message incomplet");
        }
        return texte.charAt(position);
    }

    private char suivant() {
        if (position >= texte.length()) {
            throw erreur("message incomplet");
        }
        return texte.charAt(position++);
    }

    private void attendre(char attendu) {
        if (prochain() != attendu) {
            throw erreur(attendu + " attendu");
        }
        position++;
    }

    private IllegalArgumentException erreur(String detail) {
        return new IllegalArgumentException("JSON invalide, position " + position + " : " + detail);
    }
}
