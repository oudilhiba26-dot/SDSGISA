package serveur.commun;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Un événement envoyé par un agent en TCP. capteur et valeur peuvent être null. */
public class Evenement implements ObjetJson, ObjetCsv, Serializable {
    public static final String COLONNES = "reception;date;serreId;type;capteur;valeur;message";

    private final LocalDateTime reception; // heure du serveur
    private final LocalDateTime date;      // heure de l'agent, plus ancienne après une coupure
    private final String serreId;
    private final TypeEvenement type;
    private final String capteur;
    private final Double valeur;
    private final String message;

    public Evenement(LocalDateTime reception, LocalDateTime date, String serreId, TypeEvenement type,
                     String capteur, Double valeur, String message) {
        this.reception = reception;
        this.date = date;
        this.serreId = serreId;
        this.type = type;
        this.capteur = capteur;
        this.valeur = valeur;
        this.message = message;
    }

    /** Deux événements avec la même clé sont le même événement, envoyé deux fois. */
    public String getCle() {
        return Csv.ligne(date, serreId, type, capteur, valeur, message);
    }

    public LocalDateTime getDate() {
        return date;
    }

    public String getSerreId() {
        return serreId;
    }

    public String getCapteur() {
        return capteur;
    }

    public Double getValeur() {
        return valeur;
    }

    @Override
    public String toJson() {
        return Json.objet("reception", reception, "date", date, "serreId", serreId, "type", type,
                "capteur", capteur, "valeur", valeur, "message", message);
    }

    @Override
    public String toCsv() {
        return Csv.ligne(reception, date, serreId, type, capteur, valeur, message);
    }
}
