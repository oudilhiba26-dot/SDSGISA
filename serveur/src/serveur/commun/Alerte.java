package serveur.commun;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Une alerte sur une serre. Elle est ouverte tant que fin vaut null. */
public class Alerte implements ObjetJson, ObjetCsv, Serializable {
    public static final String COLONNES = "numero;serreId;type;capteur;message;debut;fin";

    private final int numero;
    private final String serreId;
    private final TypeAlerte type;
    private final String capteur; // null pour un agent inactif
    private final String message;
    private final LocalDateTime debut;
    private final LocalDateTime fin;

    public Alerte(int numero, String serreId, TypeAlerte type, String capteur, String message,
                  LocalDateTime debut, LocalDateTime fin) {
        this.numero = numero;
        this.serreId = serreId;
        this.type = type;
        this.capteur = capteur;
        this.message = message;
        this.debut = debut;
        this.fin = fin;
    }

    /** Renvoie une copie fermée : un objet déjà donné à un autre thread ne change jamais. */
    public Alerte fermer(LocalDateTime dateFin) {
        return new Alerte(numero, serreId, type, capteur, message, debut, dateFin);
    }

    public boolean estOuverte() {
        return fin == null;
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

    public LocalDateTime getDebut() {
        return debut;
    }

    @Override
    public String toJson() {
        return Json.objet("numero", numero, "serreId", serreId, "type", type, "capteur", capteur,
                "message", message, "debut", debut, "fin", fin);
    }

    @Override
    public String toCsv() {
        return Csv.ligne(numero, serreId, type, capteur, message, debut, fin);
    }

    @Override
    public String toString() {
        return "n" + numero + " " + serreId + " " + type + " " + (capteur == null ? "" : capteur + " ")
                + ": " + message + " | debut " + debut + (fin == null ? ", en cours" : ", fin " + fin);
    }
}
