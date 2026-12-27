package serveur.commun;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Une demande d'intervention sur une serre. */
public class Intervention implements ObjetJson, ObjetCsv, Serializable {
    public static final String COLONNES = "numero;serreId;description;etat;equipe;creation;dernierChangement";

    private final int numero;
    private final String serreId;
    private final String description;
    private final EtatIntervention etat;
    private final String equipe; // null tant que l'intervention n'est pas affectée
    private final LocalDateTime creation;
    private final LocalDateTime dernierChangement;

    public Intervention(int numero, String serreId, String description, EtatIntervention etat, String equipe,
                        LocalDateTime creation, LocalDateTime dernierChangement) {
        this.numero = numero;
        this.serreId = serreId;
        this.description = description;
        this.etat = etat;
        this.equipe = equipe;
        this.creation = creation;
        this.dernierChangement = dernierChangement;
    }

    /** Renvoie une copie à l'étape suivante : un objet déjà donné à un autre thread ne change jamais. */
    public Intervention passerA(EtatIntervention nouvelEtat, String nouvelleEquipe) {
        return new Intervention(numero, serreId, description, nouvelEtat, nouvelleEquipe, creation, Heure.maintenant());
    }

    /** Vrai si l'intervention occupe son équipe. */
    public boolean occupeEquipe() {
        return etat == EtatIntervention.AFFECTEE || etat == EtatIntervention.EN_COURS;
    }

    public int getNumero() {
        return numero;
    }

    public String getSerreId() {
        return serreId;
    }

    public EtatIntervention getEtat() {
        return etat;
    }

    public String getEquipe() {
        return equipe;
    }

    public LocalDateTime getCreation() {
        return creation;
    }

    @Override
    public String toJson() {
        return Json.objet("numero", numero, "serreId", serreId, "description", description, "etat", etat,
                "equipe", equipe, "creation", creation, "dernierChangement", dernierChangement);
    }

    @Override
    public String toCsv() {
        return Csv.ligne(numero, serreId, description, etat, equipe, creation, dernierChangement);
    }

    @Override
    public String toString() {
        return "n" + numero + " " + serreId + " " + etat + " " + (equipe == null ? "" : equipe + " ")
                + ": " + description + " | dernier changement " + dernierChangement;
    }
}
