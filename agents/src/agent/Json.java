package agent;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Fabrique les messages JSON. C'est le « contrat » entre l'agent et le serveur. */
public class Json {
    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    /** Message UDP : exactement le format donné dans le sujet. */
    public static String mesure(Serre s) {
        return "{"
                + "\"serreId\":" + texte(s.getId()) + ","
                + "\"temperature\":" + nombre(s.getTemperature().lire()) + ","
                + "\"humiditeAir\":" + nombre(s.getHumiditeAir().lire()) + ","
                + "\"humiditeSol\":" + nombre(s.getHumiditeSol().lire()) + ","
                + "\"timestamp\":" + texte(maintenant())
                + "}";
    }

    /** Premier message TCP : l'agent se présente. */
    public static String identification(Serre s) {
        return "{"
                + "\"type\":" + texte(TypeEvenement.IDENTIFICATION.name()) + ","
                + "\"serreId\":" + texte(s.getId()) + ","
                + "\"nom\":" + texte(s.getNom()) + ","
                + "\"site\":" + texte(s.getSite()) + ","
                + "\"surface\":" + nombre(s.getSurface()) + ","
                + "\"timestamp\":" + texte(maintenant())
                + "}";
    }

    /** Message TCP : un événement important. */
    public static String evenement(String serreId, TypeEvenement type, String capteur, Double valeur, String message) {
        return "{"
                + "\"type\":" + texte(type.name()) + ","
                + "\"serreId\":" + texte(serreId) + ","
                + "\"capteur\":" + texte(capteur) + ","
                + "\"valeur\":" + nombre(valeur) + ","
                + "\"message\":" + texte(message) + ","
                + "\"timestamp\":" + texte(maintenant())
                + "}";
    }

    private static String maintenant() {
        return LocalDateTime.now().format(FORMAT_DATE);
    }

    /** Locale.US impose le point : en français Java écrirait 31,5 et le JSON serait invalide. */
    private static String nombre(Double valeur) {
        return valeur == null ? "null" : String.format(Locale.US, "%.1f", valeur);
    }

    private static String texte(String valeur) {
        if (valeur == null) {
            return "null";
        }
        return "\"" + valeur.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", " ").replace("\r", " ").replace("\t", " ") + "\"";
    }
}
