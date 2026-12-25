package serveur;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Une alerte sur une serre. Elle est ouverte tant que fin vaut null.
 * L'objet ne change jamais : fermer une alerte crée une copie avec une date de fin.
 */
public class Alerte {
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final int numero;
    private final String serreId;
    private final TypeAlerte type;
    private final String capteur;
    private final String message;
    private final LocalDateTime debut;
    private final LocalDateTime fin;

    /** capteur vaut null pour un agent inactif. */
    public Alerte(int numero, String serreId, TypeAlerte type, String capteur, String message, LocalDateTime debut) {
        this(numero, serreId, type, capteur, message, debut, null);
    }

    private Alerte(int numero, String serreId, TypeAlerte type, String capteur, String message,
                   LocalDateTime debut, LocalDateTime fin) {
        this.numero = numero;
        this.serreId = serreId;
        this.type = type;
        this.capteur = capteur;
        this.message = message;
        this.debut = debut;
        this.fin = fin;
    }

    public Alerte fermer(LocalDateTime dateFin) {
        return new Alerte(numero, serreId, type, capteur, message, debut, dateFin);
    }

    public int getNumero() {
        return numero;
    }

    public String getSerreId() {
        return serreId;
    }

    public TypeAlerte getType() {
        return type;
    }

    public String getCapteur() {
        return capteur;
    }

    public String getMessage() {
        return message;
    }

    public LocalDateTime getDebut() {
        return debut;
    }

    public LocalDateTime getFin() {
        return fin;
    }

    public boolean estOuverte() {
        return fin == null;
    }

    @Override
    public String toString() {
        return "n" + numero + " " + serreId + " " + type + (capteur == null ? "" : " " + capteur)
                + " : " + message + " | debut " + debut.format(HEURE)
                + (fin == null ? ", en cours" : ", fin " + fin.format(HEURE));
    }
}
