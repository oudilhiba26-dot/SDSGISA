package serveur.commun;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Les mesures d'une serre à un instant donné. Une valeur est null si le capteur était en panne. */
public class Mesure implements Exportable, Serializable {
    private static final long serialVersionUID = 1L;
    public static final List<String> CAPTEURS =
            Collections.unmodifiableList(Arrays.asList("temperature", "humiditeAir", "humiditeSol"));

    private static final double TEMPERATURE_MIN = -50;
    private static final double TEMPERATURE_MAX = 80;

    private final LocalDateTime reception;
    private final LocalDateTime date;
    private final String serreId;
    /** Une valeur par capteur, dans l'ordre de CAPTEURS. */
    private final Map<String, Double> valeurs = new LinkedHashMap<>();

    /**
     * reception : heure du serveur ; date : heure écrite par l'agent.
     * Lance IllegalArgumentException si une valeur est physiquement impossible.
     */
    public Mesure(LocalDateTime reception, LocalDateTime date, String serreId, Map<String, Double> valeurs) {
        this.reception = reception;
        this.date = date;
        this.serreId = serreId;
        for (String capteur : CAPTEURS) {
            Double valeur = valeurs.get(capteur);
            if (valeur != null && !estPossible(capteur, valeur)) {
                throw new IllegalArgumentException("valeur impossible pour " + capteur + " : " + valeur);
            }
            this.valeurs.put(capteur, valeur);
        }
    }

    /** Une humidité est un pourcentage ; la température doit rester dans une plage réaliste. */
    public static boolean estPossible(String capteur, double valeur) {
        if (capteur.equals("temperature")) {
            return valeur >= TEMPERATURE_MIN && valeur <= TEMPERATURE_MAX;
        }
        return valeur >= 0 && valeur <= 100;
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

    /** Valeur d'un capteur, ou null s'il était en panne. */
    public Double valeur(String capteur) {
        return valeurs.get(capteur);
    }

    @Override
    public Map<String, Object> champs() {
        Map<String, Object> champs = new LinkedHashMap<>();
        champs.put("reception", reception);
        champs.put("date", date);
        champs.put("serreId", serreId);
        champs.putAll(valeurs);
        return champs;
    }

    @Override
    public String toString() {
        StringBuilder texte = new StringBuilder(date + " " + serreId);
        valeurs.forEach((capteur, valeur) -> texte.append(' ').append(capteur).append('=')
                .append(valeur == null ? "panne" : String.format(Locale.US, "%.1f", valeur)));
        return texte.toString();
    }
}
