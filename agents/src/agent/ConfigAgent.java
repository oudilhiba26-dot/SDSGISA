package agent;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Properties;

/** Lit le fichier .properties : rien n'est écrit « en dur » dans le code. */
public class ConfigAgent {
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

    public int entier(String cle) {
        return Integer.parseInt(texte(cle));
    }

    public int entier(String cle, int parDefaut) {
        return Integer.parseInt(texte(cle, String.valueOf(parDefaut)));
    }

    public double decimal(String cle) {
        return Double.parseDouble(texte(cle));
    }
}
