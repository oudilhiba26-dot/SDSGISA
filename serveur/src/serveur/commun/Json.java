package serveur.commun;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Écrit du JSON. Pour la lecture, voir la classe Message. */
public class Json {

    /** Exemple : objet("numero", 1, "equipe", null) donne {"numero":1,"equipe":null}. */
    public static String objet(Object... nomsEtValeurs) {
        String json = "";
        for (int i = 0; i < nomsEtValeurs.length; i += 2) {
            if (i > 0) {
                json += ",";
            }
            json += texte(nomsEtValeurs[i].toString()) + ":" + ecrire(nomsEtValeurs[i + 1]);
        }
        return "{" + json + "}";
    }

    /** Écrit n'importe quelle valeur du projet : nombre, texte, date, liste, map ou objet. */
    public static String ecrire(Object valeur) {
        if (valeur == null || valeur instanceof Number) {
            return "" + valeur;
        }
        if (valeur instanceof ObjetJson) {
            return ((ObjetJson) valeur).toJson();
        }
        if (valeur instanceof LocalDateTime) {
            return texte(Heure.ecrire((LocalDateTime) valeur));
        }
        if (valeur instanceof List) {
            return liste((List<?>) valeur);
        }
        if (valeur instanceof Map) {
            return map((Map<?, ?>) valeur);
        }
        return texte(valeur.toString());
    }

    private static String liste(List<?> liste) {
        StringBuilder json = new StringBuilder("[");
        for (Object element : liste) {
            if (json.length() > 1) {
                json.append(",");
            }
            json.append(ecrire(element));
        }
        return json.append("]").toString();
    }

    private static String map(Map<?, ?> map) {
        StringBuilder json = new StringBuilder("{");
        for (Object nom : map.keySet()) {
            if (json.length() > 1) {
                json.append(",");
            }
            json.append(texte(nom.toString())).append(":").append(ecrire(map.get(nom)));
        }
        return json.append("}").toString();
    }

    /** Met le texte entre guillemets. Un guillemet ou un \ dans le texte doit être précédé d'un \. */
    private static String texte(String texte) {
        return "\"" + texte.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", " ").replace("\r", " ").replace("\t", " ") + "\"";
    }
}
