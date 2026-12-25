package serveur;

import java.time.LocalDateTime;
import java.util.Locale;

/** Les mesures d'une serre à un instant donné. Une valeur est null si le capteur était en panne. */
public class Mesure {
    private final LocalDateTime reception;
    private final LocalDateTime date;
    private final String serreId;
    private final Double temperature;
    private final Double humiditeAir;
    private final Double humiditeSol;

    /** reception : heure du serveur ; date : heure écrite par l'agent. */
    public Mesure(LocalDateTime reception, LocalDateTime date, String serreId,
                  Double temperature, Double humiditeAir, Double humiditeSol) {
        this.reception = reception;
        this.date = date;
        this.serreId = serreId;
        this.temperature = temperature;
        this.humiditeAir = humiditeAir;
        this.humiditeSol = humiditeSol;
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

    public Double getTemperature() {
        return temperature;
    }

    public Double getHumiditeAir() {
        return humiditeAir;
    }

    public Double getHumiditeSol() {
        return humiditeSol;
    }

    @Override
    public String toString() {
        return date + " " + serreId + " temperature=" + texte(temperature)
                + " humiditeAir=" + texte(humiditeAir) + " humiditeSol=" + texte(humiditeSol);
    }

    private static String texte(Double valeur) {
        return valeur == null ? "panne" : String.format(Locale.US, "%.1f", valeur);
    }
}
