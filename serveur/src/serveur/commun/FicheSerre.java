package serveur.commun;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Une photo de l'état d'une serre à un instant donné, envoyée aux interfaces. */
public class FicheSerre implements Exportable, Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private final String nom;
    private final String site;
    private final double surface;
    private final StatutSerre statut;
    private final Map<String, Double> valeurs;
    private final List<String> capteursEnPanne;
    private final LocalDateTime dernierMessage;

    /** nom et site valent null tant que l'agent ne s'est pas identifié. valeurs : dernière valeur connue. */
    public FicheSerre(String id, String nom, String site, double surface, StatutSerre statut,
                      Map<String, Double> valeurs, List<String> capteursEnPanne, LocalDateTime dernierMessage) {
        this.id = id;
        this.nom = nom;
        this.site = site;
        this.surface = surface;
        this.statut = statut;
        this.valeurs = valeurs;
        this.capteursEnPanne = capteursEnPanne;
        this.dernierMessage = dernierMessage;
    }

    public String getId() {
        return id;
    }

    public String getNom() {
        return nom;
    }

    public String getSite() {
        return site;
    }

    public double getSurface() {
        return surface;
    }

    public StatutSerre getStatut() {
        return statut;
    }

    public Map<String, Double> getValeurs() {
        return valeurs;
    }

    public List<String> getCapteursEnPanne() {
        return capteursEnPanne;
    }

    public LocalDateTime getDernierMessage() {
        return dernierMessage;
    }

    @Override
    public Map<String, Object> champs() {
        Map<String, Object> champs = new LinkedHashMap<>();
        champs.put("id", id);
        champs.put("nom", nom);
        champs.put("site", site);
        champs.put("surface", surface);
        champs.put("statut", statut);
        champs.put("valeurs", valeurs);
        champs.put("capteursEnPanne", capteursEnPanne);
        champs.put("dernierMessage", dernierMessage);
        return champs;
    }

    @Override
    public String toString() {
        return id + " " + statut + " " + nom + " (" + site + ") " + valeurs
                + (capteursEnPanne.isEmpty() ? "" : " en panne : " + capteursEnPanne);
    }
}
