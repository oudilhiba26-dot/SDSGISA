package serveur;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import serveur.traitement.Seuils;

/** Lit le fichier de configuration du serveur. */
public class ConfigServeur {
    private final Properties props = new Properties();

    public ConfigServeur(String chemin) throws IOException {
        try (Reader lecteur = Files.newBufferedReader(Paths.get(chemin), StandardCharsets.UTF_8)) {
            props.load(lecteur);
        }
    }

    /** Texte obligatoire. */
    public String texte(String cle) {
        String texte = props.getProperty(cle);
        if (texte == null || texte.trim().isEmpty()) {
            throw new IllegalArgumentException("parametre manquant : " + cle);
        }
        return texte.trim();
    }

    /** Valeur entière obligatoire, comprise entre min et max. */
    public int entier(String cle, int min, int max) {
        String texte = texte(cle);
        int valeur;
        try {
            valeur = Integer.parseInt(texte);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(cle + " doit etre un nombre entier : " + texte);
        }
        if (valeur < min || valeur > max) {
            throw new IllegalArgumentException(cle + " doit etre entre " + min + " et " + max);
        }
        return valeur;
    }

    /** Liste obligatoire de noms différents, séparés par des virgules. */
    public List<String> liste(String cle) {
        List<String> noms = Arrays.asList(texte(cle).split("\\s*,\\s*"));
        if (noms.contains("") || new HashSet<>(noms).size() < noms.size()) {
            throw new IllegalArgumentException(cle + " contient un nom vide ou en double");
        }
        return noms;
    }

    public Seuils seuils() {
        return new Seuils(props);
    }
}
