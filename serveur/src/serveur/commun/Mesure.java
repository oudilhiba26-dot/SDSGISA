package serveur.commun;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Les valeurs des trois capteurs d'une serre à un instant donné. */
public class Mesure implements ObjetJson, ObjetCsv, Serializable {
    public static final String COLONNES = "reception;date;serreId;temperature;humiditeAir;humiditeSol";

    public static final List<String> CAPTEURS = Arrays.asList("temperature", "humiditeAir", "humiditeSol");

    private final LocalDateTime reception; // heure du serveur
    private final LocalDateTime date;      // heure de l'agent
    private final String serreId;
    private final Map<String, Double> valeurs;

    /** valeurs : une valeur par capteur, null si le capteur est en panne. */
    public Mesure(LocalDateTime reception, LocalDateTime date, String serreId, Map<String, Double> valeurs) {
        this.reception = reception;
        this.date = date;
        this.serreId = serreId;
        this.valeurs = valeurs;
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

    public Double getValeur(String capteur) {
        return valeurs.get(capteur);
    }

    @Override
    public String toJson() {
        return Json.objet("reception", reception, "date", date, "serreId", serreId,
                "temperature", getValeur("temperature"),
                "humiditeAir", getValeur("humiditeAir"),
                "humiditeSol", getValeur("humiditeSol"));
    }

    @Override
    public String toCsv() {
        return Csv.ligne(reception, date, serreId,
                getValeur("temperature"), getValeur("humiditeAir"), getValeur("humiditeSol"));
    }
}
