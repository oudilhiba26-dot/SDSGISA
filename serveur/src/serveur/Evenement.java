package serveur;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Un événement reçu par TCP. capteur et valeur peuvent être null. */
public class Evenement implements Serializable {
    private static final long serialVersionUID = 1L;

    private final LocalDateTime reception;
    private final LocalDateTime date;
    private final String serreId;
    private final TypeEvenement type;
    private final String capteur;
    private final Double valeur;
    private final String message;

    /** reception : heure du serveur ; date : heure écrite par l'agent, plus ancienne après une coupure. */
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

    /** Deux événements d'une même serre avec la même clé sont le même événement, envoyé deux fois. */
    public String cle() {
        return date + "/" + type + "/" + capteur + "/" + valeur + "/" + message;
    }

    public LocalDateTime getReception() {
        return reception;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public String getSerreId() {
        return serreId;
    }

    public TypeEvenement getType() {
        return type;
    }

    public String getCapteur() {
        return capteur;
    }

    public Double getValeur() {
        return valeur;
    }

    public String getMessage() {
        return message;
    }
}
