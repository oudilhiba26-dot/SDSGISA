package serveur.json;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import serveur.commun.Exportable;
import serveur.commun.Heure;

/** Transforme les objets du serveur en JSON pour l'API REST, avec les noms décrits dans API.md. */
public class EcrivainJson {
    private EcrivainJson() {
    }

    public static String ecrire(Object valeur) {
        if (valeur == null || valeur instanceof Number) {
            return String.valueOf(valeur);
        }
        if (valeur instanceof String || valeur instanceof Enum) {
            return texte(valeur.toString());
        }
        if (valeur instanceof LocalDateTime) {
            return texte(Heure.ecrire((LocalDateTime) valeur));
        }
        if (valeur instanceof Collection) {
            return ((Collection<?>) valeur).stream().map(EcrivainJson::ecrire)
                    .collect(Collectors.joining(",", "[", "]"));
        }
        if (valeur instanceof Map) {
            return ((Map<?, ?>) valeur).entrySet().stream()
                    .map(e -> texte(e.getKey().toString()) + ":" + ecrire(e.getValue()))
                    .collect(Collectors.joining(",", "{", "}"));
        }
        if (valeur instanceof Exportable) {
            return ecrire(((Exportable) valeur).champs());
        }
        throw new IllegalArgumentException("objet sans format JSON : " + valeur.getClass());
    }

    private static String texte(String valeur) {
        StringBuilder json = new StringBuilder("\"");
        for (char c : valeur.toCharArray()) {
            if (c == '"' || c == '\\') {
                json.append('\\').append(c);
            } else if (c < 0x20) {
                json.append(String.format("\\u%04x", (int) c));
            } else {
                json.append(c);
            }
        }
        return json.append('"').toString();
    }
}
