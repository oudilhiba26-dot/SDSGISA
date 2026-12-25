package serveur;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Map;

/** Un message JSON reçu d'un agent, avec des méthodes qui vérifient chaque champ. */
public class Message {
    private final String brut;
    private final Map<String, Object> champs;

    /** Lance IllegalArgumentException si le JSON est invalide ou sans serreId. */
    public Message(String brut) {
        this.brut = brut;
        this.champs = LecteurJson.lire(brut);
        texte("serreId");
    }

    public String brut() {
        return brut;
    }

    public String serreId() {
        return texte("serreId");
    }

    /** Texte obligatoire. */
    public String texte(String nom) {
        Object valeur = champs.get(nom);
        if (!(valeur instanceof String) || ((String) valeur).trim().isEmpty()) {
            throw new IllegalArgumentException("champ texte manquant ou invalide : " + nom);
        }
        return (String) valeur;
    }

    /** Nombre, ou null si l'agent a envoyé null (capteur en panne). Le champ doit être présent. */
    public Double nombreOuNull(String nom) {
        if (!champs.containsKey(nom)) {
            throw new IllegalArgumentException("champ manquant : " + nom);
        }
        Object valeur = champs.get(nom);
        if (valeur != null && !(valeur instanceof Double)) {
            throw new IllegalArgumentException("nombre attendu : " + nom);
        }
        return (Double) valeur;
    }

    /** Nombre obligatoire. */
    public double nombre(String nom) {
        Double valeur = nombreOuNull(nom);
        if (valeur == null) {
            throw new IllegalArgumentException("nombre attendu : " + nom);
        }
        return valeur;
    }

    public LocalDateTime date(String nom) {
        try {
            return LocalDateTime.parse(texte(nom));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("date invalide : " + nom);
        }
    }
}
