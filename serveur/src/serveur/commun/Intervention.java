package serveur.commun;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Une demande d'intervention sur une serre.
 * L'objet ne change jamais : passer à l'étape suivante crée une copie.
 */
public class Intervention implements Exportable, Serializable {
    private static final long serialVersionUID = 1L;

    private final int numero;
    private final String serreId;
    private final String description;
    private final EtatIntervention etat;
    private final String equipe;
    private final LocalDateTime creation;
    private final LocalDateTime dernierChangement;

    /** equipe vaut null tant que l'intervention n'est pas affectée. */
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

    public Intervention passerA(EtatIntervention nouvelEtat, String nouvelleEquipe, LocalDateTime date) {
        return new Intervention(numero, serreId, description, nouvelEtat, nouvelleEquipe, creation, date);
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

    public String getDescription() {
        return description;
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

    public LocalDateTime getDernierChangement() {
        return dernierChangement;
    }

    @Override
    public Map<String, Object> champs() {
        Map<String, Object> champs = new LinkedHashMap<>();
        champs.put("numero", numero);
        champs.put("serreId", serreId);
        champs.put("description", description);
        champs.put("etat", etat);
        champs.put("equipe", equipe);
        champs.put("creation", creation);
        champs.put("dernierChangement", dernierChangement);
        return champs;
    }

    @Override
    public String toString() {
        return "n" + numero + " " + serreId + " " + etat + (equipe == null ? "" : " " + equipe)
                + " : " + description + " | creee " + Heure.afficher(creation)
                + ", dernier changement " + Heure.afficher(dernierChangement);
    }
}
