package serveur;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/** Transforme les objets du serveur en JSON pour l'API REST. */
class EcrivainJson {
    private EcrivainJson() {
    }

    static String ecrire(Object valeur) {
        if (valeur == null || valeur instanceof Number || valeur instanceof Boolean) {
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
        return ecrire(champs(valeur));
    }

    /** Les champs de chaque objet, avec les noms décrits dans API.md. */
    private static Map<String, Object> champs(Object objet) {
        Map<String, Object> c = new LinkedHashMap<>();
        if (objet instanceof Session) {
            Session s = (Session) objet;
            c.put("jeton", s.getJeton());
            c.put("nom", s.getNom());
            c.put("role", s.getRole());
            c.put("expiration", s.getExpiration());
        } else if (objet instanceof FicheSerre) {
            FicheSerre f = (FicheSerre) objet;
            c.put("id", f.getId());
            c.put("nom", f.getNom());
            c.put("site", f.getSite());
            c.put("surface", f.getSurface());
            c.put("statut", f.getStatut());
            c.put("valeurs", f.getValeurs());
            c.put("capteursEnPanne", f.getCapteursEnPanne());
            c.put("dernierMessage", f.getDernierMessage());
        } else if (objet instanceof Mesure) {
            Mesure m = (Mesure) objet;
            c.put("date", m.getDate());
            Seuils.CAPTEURS.forEach(capteur -> c.put(capteur, m.valeur(capteur)));
        } else if (objet instanceof Alerte) {
            Alerte a = (Alerte) objet;
            c.put("numero", a.getNumero());
            c.put("serreId", a.getSerreId());
            c.put("type", a.getType());
            c.put("capteur", a.getCapteur());
            c.put("message", a.getMessage());
            c.put("debut", a.getDebut());
            c.put("fin", a.getFin());
        } else if (objet instanceof Evenement) {
            Evenement e = (Evenement) objet;
            c.put("reception", e.getReception());
            c.put("date", e.getDate());
            c.put("serreId", e.getSerreId());
            c.put("type", e.getType());
            c.put("capteur", e.getCapteur());
            c.put("valeur", e.getValeur());
            c.put("message", e.getMessage());
        } else if (objet instanceof Intervention) {
            Intervention i = (Intervention) objet;
            c.put("numero", i.getNumero());
            c.put("serreId", i.getSerreId());
            c.put("description", i.getDescription());
            c.put("etat", i.getEtat());
            c.put("equipe", i.getEquipe());
            c.put("creation", i.getCreation());
            c.put("dernierChangement", i.getDernierChangement());
        } else if (objet instanceof Statistiques) {
            Statistiques s = (Statistiques) objet;
            c.put("serreId", s.getSerreId());
            c.put("nombreMesures", s.getNombreMesures());
            c.put("capteurs", s.getCapteurs());
            c.put("nombreAlertes", s.getNombreAlertes());
            c.put("nombreInterventions", s.getNombreInterventions());
        } else if (objet instanceof Statistiques.Capteur) {
            Statistiques.Capteur s = (Statistiques.Capteur) objet;
            c.put("min", s.getMin());
            c.put("max", s.getMax());
            c.put("moyenne", s.getMoyenne());
        } else {
            throw new IllegalArgumentException("objet sans format JSON : " + objet.getClass());
        }
        return c;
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
