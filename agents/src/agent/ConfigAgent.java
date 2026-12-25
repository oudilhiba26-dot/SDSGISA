package agent;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Properties;

/** Lit le fichier .properties : rien n'est écrit « en dur » dans le code. */
public class ConfigAgent {
    /** Une journée : assez pour toutes les durées de la simulation. */
    public static final int SECONDES_MAX = 86400;

    private final Properties props = new Properties();

    public ConfigAgent(String chemin) throws IOException {
        try (Reader lecteur = Files.newBufferedReader(Paths.get(chemin), StandardCharsets.UTF_8)) {
            props.load(lecteur);
        }
    }

    /** Valeur obligatoire : on arrête tout de suite avec un message clair si elle manque. */
    public String texte(String cle) {
        String valeur = props.getProperty(cle);
        if (valeur == null || valeur.trim().isEmpty()) {
            throw new IllegalArgumentException("Parametre manquant dans la configuration : " + cle);
        }
        return valeur.trim();
    }

    public String texte(String cle, String parDefaut) {
        return props.getProperty(cle, parDefaut).trim();
    }

    /** Nombre entier obligatoire, compris entre min et max. */
    public int entier(String cle, int min, int max) {
        String texte = texte(cle);
        int valeur;
        try {
            valeur = Integer.parseInt(texte);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(cle + " doit etre un nombre entier : " + texte);
        }
        if (valeur < min || valeur > max) {
            throw new IllegalArgumentException(cle + " doit etre entre " + min + " et " + max + " : " + texte);
        }
        return valeur;
    }

    /** Durée facultative en secondes : 0 (désactivé) si elle est absente. */
    public int secondesFacultatives(String cle) {
        return props.containsKey(cle) ? entier(cle, 0, SECONDES_MAX) : 0;
    }

    /** Nombre décimal obligatoire, écrit avec un point. */
    public double decimal(String cle) {
        String texte = texte(cle);
        try {
            double valeur = Double.parseDouble(texte);
            if (!Double.isNaN(valeur) && !Double.isInfinite(valeur)) {
                return valeur;
            }
        } catch (NumberFormatException e) {
            // même message que pour une valeur infinie
        }
        throw new IllegalArgumentException(cle + " doit etre un nombre, avec un point : " + texte);
    }

    /** Vérifie au démarrage toutes les valeurs scenario.NOM.capteur. */
    public void verifierScenarios() {
        for (String cle : props.stringPropertyNames()) {
            if (cle.startsWith("scenario.")) {
                decimal(cle);
            }
        }
    }
}
