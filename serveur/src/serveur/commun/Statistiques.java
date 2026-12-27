package serveur.commun;

import java.io.Serializable;
import java.util.Map;

/** Les statistiques d'une serre sur une période. */
public class Statistiques implements ObjetJson, Serializable {
    private final String serreId;
    private final int nombreMesures;
    private final Map<String, StatistiqueCapteur> capteurs;
    private final int nombreAlertes;
    private final int nombreInterventions;

    /** capteurs : un capteur sans aucune valeur sur la période n'y figure pas. */
    public Statistiques(String serreId, int nombreMesures, Map<String, StatistiqueCapteur> capteurs,
                        int nombreAlertes, int nombreInterventions) {
        this.serreId = serreId;
        this.nombreMesures = nombreMesures;
        this.capteurs = capteurs;
        this.nombreAlertes = nombreAlertes;
        this.nombreInterventions = nombreInterventions;
    }

    public int getNombreMesures() {
        return nombreMesures;
    }

    public Map<String, StatistiqueCapteur> getCapteurs() {
        return capteurs;
    }

    @Override
    public String toJson() {
        return Json.objet("serreId", serreId, "nombreMesures", nombreMesures, "capteurs", capteurs,
                "nombreAlertes", nombreAlertes, "nombreInterventions", nombreInterventions);
    }
}
