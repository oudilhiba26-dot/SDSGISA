package serveur;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Les seuils d'alerte : des valeurs générales, et des exceptions possibles pour une serre.
 * L'objet ne change plus après sa création : plusieurs threads peuvent le lire sans verrou.
 */
public class Seuils {
    public static final List<String> CAPTEURS =
            Collections.unmodifiableList(Arrays.asList("temperature", "humiditeAir", "humiditeSol"));

    private static final String PREFIXE = "seuil.";
    private static final String CLE_MARGE = "seuil.margeRetour";

    /** Clé : « temperature.max » (général) ou « SERRE_02.temperature.max » (une seule serre). */
    private final Map<String, Double> valeurs = new HashMap<>();
    private final double margeRetour;

    /** Tout est vérifié ici, au démarrage, et non au moment de recevoir une mesure. */
    public Seuils(Properties props) {
        for (String cle : props.stringPropertyNames()) {
            if (cle.startsWith(PREFIXE) && !cle.equals(CLE_MARGE)) {
                String nom = cle.substring(PREFIXE.length());
                if (suffixe(nom) == null) {
                    throw new IllegalArgumentException("seuil inconnu : " + cle);
                }
                valeurs.put(nom, decimal(props, cle));
            }
        }
        margeRetour = decimal(props, CLE_MARGE);
        if (margeRetour < 0) {
            throw new IllegalArgumentException(CLE_MARGE + " doit etre positif");
        }
        for (String nom : valeurs.keySet()) {
            String serreId = nom.substring(0, nom.length() - suffixe(nom).length());
            verifierSerre(serreId.isEmpty() ? "" : serreId.substring(0, serreId.length() - 1));
        }
        verifierSerre("");
    }

    /** Renvoie la fin de la clé, par exemple « temperature.max », ou null si elle est inconnue. */
    private static String suffixe(String nom) {
        for (String capteur : CAPTEURS) {
            for (String limite : Arrays.asList(capteur + ".min", capteur + ".max")) {
                if (nom.equals(limite) || nom.endsWith("." + limite)) {
                    return limite;
                }
            }
        }
        return null;
    }

    private void verifierSerre(String serreId) {
        for (String capteur : CAPTEURS) {
            if (min(serreId, capteur) + margeRetour > max(serreId, capteur) - margeRetour) {
                throw new IllegalArgumentException("seuils incoherents pour " + capteur
                        + (serreId.isEmpty() ? "" : " de " + serreId) + " : min et max sont trop proches");
            }
        }
    }

    private static double decimal(Properties props, String cle) {
        String texte = props.getProperty(cle, "").trim();
        if (!texte.matches("-?\\d+(\\.\\d+)?")) {
            throw new IllegalArgumentException(cle + " doit etre un nombre : " + texte);
        }
        return Double.parseDouble(texte);
    }

    public double min(String serreId, String capteur) {
        return chercher(serreId, capteur + ".min");
    }

    public double max(String serreId, String capteur) {
        return chercher(serreId, capteur + ".max");
    }

    private double chercher(String serreId, String limite) {
        Double valeur = valeurs.get(serreId + "." + limite);
        if (valeur == null) {
            valeur = valeurs.get(limite);
        }
        if (valeur == null) {
            throw new IllegalArgumentException("parametre manquant : " + PREFIXE + limite);
        }
        return valeur;
    }

    public boolean estHorsSeuils(String serreId, String capteur, double valeur) {
        return valeur < min(serreId, capteur) || valeur > max(serreId, capteur);
    }

    /** Vrai si la valeur est revenue assez loin des seuils (même règle que l'agent). */
    public boolean estRevenueNormale(String serreId, String capteur, double valeur) {
        return valeur >= min(serreId, capteur) + margeRetour && valeur <= max(serreId, capteur) - margeRetour;
    }
}
