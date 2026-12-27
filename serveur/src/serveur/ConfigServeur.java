package serveur;

import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import serveur.commun.Mesure;

/** Lit le fichier de configuration du serveur. */
public class ConfigServeur {
    private final Properties props = new Properties();

    /** Les seuils sont vérifiés tout de suite, et non à la première mesure. */
    public ConfigServeur(String chemin) throws IOException {
        try (FileReader lecteur = new FileReader(chemin, StandardCharsets.UTF_8)) {
            props.load(lecteur);
        }
        decimal("seuil.margeRetour");
        for (String capteur : Mesure.CAPTEURS) {
            decimal("seuil." + capteur + ".min");
            decimal("seuil." + capteur + ".max");
        }
    }

    public String texte(String cle) {
        String valeur = props.getProperty(cle);
        if (valeur == null) {
            throw new IllegalArgumentException("parametre manquant : " + cle);
        }
        return valeur.trim();
    }

    public int entier(String cle) {
        return Integer.parseInt(texte(cle));
    }

    public double decimal(String cle) {
        return Double.parseDouble(texte(cle));
    }

    /** Des valeurs séparées par des virgules. */
    public List<String> liste(String cle) {
        return Arrays.asList(texte(cle).split("\\s*,\\s*"));
    }

    /** limite : min ou max. Le seuil particulier d'une serre remplace le seuil général. */
    public double seuil(String serreId, String capteur, String limite) {
        String particulier = "seuil." + serreId + "." + capteur + "." + limite;
        if (props.containsKey(particulier)) {
            return decimal(particulier);
        }
        return decimal("seuil." + capteur + "." + limite);
    }
}
