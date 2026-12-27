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

    /** Les réglages sont vérifiés tout de suite, et non à la première mesure. */
    public ConfigServeur(String chemin) throws IOException {
        try (FileReader lecteur = new FileReader(chemin, StandardCharsets.UTF_8)) {
            props.load(lecteur);
        }
        decimal("seuil.margeRetour");
        for (String capteur : Mesure.CAPTEURS) {
            verifierSeuils("", capteur);
        }
        for (String cle : props.stringPropertyNames()) {
            String[] morceaux = cle.split("\\."); // seuil, SERRE_02, temperature, max
            if (morceaux.length == 4 && morceaux[0].equals("seuil")) {
                verifierSeuils(morceaux[1], morceaux[2]);
            }
        }
    }

    private void verifierSeuils(String serreId, String capteur) {
        if (seuil(serreId, capteur, "min") >= seuil(serreId, capteur, "max")) {
            throw new IllegalArgumentException("le seuil min doit etre plus petit que le seuil max : "
                    + capteur + " " + serreId);
        }
    }

    public String texte(String cle) {
        String valeur = props.getProperty(cle);
        if (valeur == null) {
            throw new IllegalArgumentException("parametre manquant : " + cle);
        }
        return valeur.trim();
    }

    /** Un port ou une durée : toujours plus grand que 0. */
    public int entier(String cle) {
        String texte = texte(cle);
        if (!texte.matches("[0-9]{1,9}") || Integer.parseInt(texte) == 0) {
            throw new IllegalArgumentException(cle + " doit etre un nombre entier positif : " + texte);
        }
        return Integer.parseInt(texte);
    }

    public double decimal(String cle) {
        String texte = texte(cle);
        if (!texte.matches("-?[0-9]+(\\.[0-9]+)?")) {
            throw new IllegalArgumentException(cle + " doit etre un nombre, avec un point : " + texte);
        }
        return Double.parseDouble(texte);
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
