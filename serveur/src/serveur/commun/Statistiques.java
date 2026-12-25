package serveur.commun;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/** Les statistiques d'une serre sur une période. */
public class Statistiques implements Exportable, Serializable {
    private static final long serialVersionUID = 1L;

    /** Le minimum, le maximum et la moyenne d'un capteur. */
    public static class Capteur implements Exportable, Serializable {
        private static final long serialVersionUID = 1L;

        private final double min;
        private final double max;
        private final double moyenne;

        public Capteur(double min, double max, double moyenne) {
            this.min = min;
            this.max = max;
            this.moyenne = moyenne;
        }

        public double getMin() {
            return min;
        }

        public double getMax() {
            return max;
        }

        public double getMoyenne() {
            return moyenne;
        }

        @Override
        public Map<String, Object> champs() {
            Map<String, Object> champs = new LinkedHashMap<>();
            champs.put("min", min);
            champs.put("max", max);
            champs.put("moyenne", moyenne);
            return champs;
        }

        @Override
        public String toString() {
            return "min " + min + ", max " + max + ", moyenne " + moyenne;
        }
    }

    private final String serreId;
    private final long nombreMesures;
    private final Map<String, Capteur> capteurs;
    private final long nombreAlertes;
    private final long nombreInterventions;

    /** capteurs : un capteur sans aucune valeur sur la période n'y figure pas. */
    public Statistiques(String serreId, long nombreMesures, Map<String, Capteur> capteurs, long nombreAlertes,
                        long nombreInterventions) {
        this.serreId = serreId;
        this.nombreMesures = nombreMesures;
        this.capteurs = capteurs;
        this.nombreAlertes = nombreAlertes;
        this.nombreInterventions = nombreInterventions;
    }

    public String getSerreId() {
        return serreId;
    }

    public long getNombreMesures() {
        return nombreMesures;
    }

    public Map<String, Capteur> getCapteurs() {
        return capteurs;
    }

    public long getNombreAlertes() {
        return nombreAlertes;
    }

    public long getNombreInterventions() {
        return nombreInterventions;
    }

    @Override
    public Map<String, Object> champs() {
        Map<String, Object> champs = new LinkedHashMap<>();
        champs.put("serreId", serreId);
        champs.put("nombreMesures", nombreMesures);
        champs.put("capteurs", capteurs);
        champs.put("nombreAlertes", nombreAlertes);
        champs.put("nombreInterventions", nombreInterventions);
        return champs;
    }
}
