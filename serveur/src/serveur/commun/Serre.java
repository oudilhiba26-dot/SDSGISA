package serveur.commun;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tout ce que le serveur sait d'une serre.
 * Cette classe n'a pas de verrou : c'est RegistreSerres qui protège ses serres.
 */
public class Serre implements ObjetJson, Serializable {
    private final String id;
    private String nom;  // null tant que l'agent ne s'est pas identifié
    private String site;
    private double surface;
    private StatutSerre statut = StatutSerre.NORMAL;
    private LocalDateTime dernierMessage; // heure du serveur
    /** La dernière valeur connue de chaque capteur. */
    private final Map<String, Double> valeurs = new LinkedHashMap<>();
    private final List<String> capteursEnPanne = new ArrayList<>();

    public Serre(String id) {
        this.id = id;
        for (String capteur : Mesure.CAPTEURS) {
            valeurs.put(capteur, null);
        }
    }

    /** Copie une serre, pour la donner à un autre thread sans danger. */
    public Serre(Serre autre) {
        id = autre.id;
        nom = autre.nom;
        site = autre.site;
        surface = autre.surface;
        statut = autre.statut;
        dernierMessage = autre.dernierMessage;
        valeurs.putAll(autre.valeurs);
        capteursEnPanne.addAll(autre.capteursEnPanne);
    }

    public void identifier(String nouveauNom, String nouveauSite, double nouvelleSurface) {
        nom = nouveauNom;
        site = nouveauSite;
        surface = nouvelleSurface;
    }

    /** Si un capteur est en panne (valeur null), on garde sa dernière valeur connue. */
    public void recevoirMesure(Mesure mesure) {
        capteursEnPanne.clear();
        for (String capteur : Mesure.CAPTEURS) {
            if (mesure.getValeur(capteur) == null) {
                capteursEnPanne.add(capteur);
            } else {
                valeurs.put(capteur, mesure.getValeur(capteur));
            }
        }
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

    public Double getValeur(String capteur) {
        return valeurs.get(capteur);
    }

    public StatutSerre getStatut() {
        return statut;
    }

    public void setStatut(StatutSerre statut) {
        this.statut = statut;
    }

    public LocalDateTime getDernierMessage() {
        return dernierMessage;
    }

    public void setDernierMessage(LocalDateTime dernierMessage) {
        this.dernierMessage = dernierMessage;
    }

    @Override
    public String toJson() {
        return Json.objet("id", id, "nom", nom, "site", site, "surface", surface, "statut", statut,
                "valeurs", valeurs, "capteursEnPanne", capteursEnPanne, "dernierMessage", dernierMessage);
    }

    @Override
    public String toString() {
        String identite = nom == null ? "(pas encore identifiee)" : nom + " (" + site + ")";
        return id + " " + statut + " " + identite + " " + valeurs + " en panne : " + capteursEnPanne
                + " | dernier message : " + dernierMessage;
    }
}
