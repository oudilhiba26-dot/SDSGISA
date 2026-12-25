package serveur;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Un fichier CSV où l'on ajoute des lignes, sans jamais modifier les anciennes.
 * Plusieurs threads écrivent dans le même fichier : les méthodes sont synchronized
 * pour que deux lignes ne se mélangent pas.
 */
public class JournalCsv {
    private static final char SEPARATEUR = ';';

    private final Path fichier;
    private final String[] colonnes;
    private Writer sortie;

    public JournalCsv(Path fichier, String... colonnes) {
        this.fichier = fichier;
        this.colonnes = colonnes;
    }

    public synchronized void ouvrir() throws IOException {
        if (Files.exists(fichier)) {
            retirerLigneIncomplete();
        }
        boolean nouveau = !Files.exists(fichier) || Files.size(fichier) == 0;
        sortie = Files.newBufferedWriter(fichier, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        if (nouveau) {
            ecrire((Object[]) colonnes);
        }
    }

    /** Si le serveur a été coupé pendant une écriture, la dernière ligne n'a pas de \n : on la retire. */
    private void retirerLigneIncomplete() throws IOException {
        try (RandomAccessFile f = new RandomAccessFile(fichier.toFile(), "rw")) {
            long fin = f.length();
            while (fin > 0) {
                f.seek(fin - 1);
                if (f.read() == '\n') {
                    break;
                }
                fin--;
            }
            if (fin < f.length()) {
                f.setLength(fin);
            }
        }
    }

    /**
     * Ajoute une ligne et l'envoie tout de suite au fichier (flush).
     * Si le disque refuse, on le signale mais le serveur continue à surveiller les serres.
     */
    public synchronized void ecrire(Object... champs) {
        if (champs.length != colonnes.length) {
            throw new IllegalArgumentException("nombre de colonnes incorrect pour " + fichier);
        }
        StringBuilder ligne = new StringBuilder();
        for (int i = 0; i < champs.length; i++) {
            if (i > 0) {
                ligne.append(SEPARATEUR);
            }
            ligne.append(proteger(champs[i]));
        }
        try {
            sortie.write(ligne.append('\n').toString());
            sortie.flush();
        } catch (IOException e) {
            System.out.println("[HISTORIQUE] ecriture impossible dans " + fichier + " : " + e.getMessage());
        }
    }

    /** Donne chaque ligne à l'action, dans l'ordre. Une ligne illisible est signalée et ignorée. */
    public synchronized void parcourir(Consumer<String[]> action) throws IOException {
        try (BufferedReader entree = Files.newBufferedReader(fichier, StandardCharsets.UTF_8)) {
            entree.readLine(); // les noms de colonnes
            int numero = 1;
            String ligne;
            while ((ligne = entree.readLine()) != null) {
                numero++;
                try {
                    String[] champs = decouper(ligne);
                    if (champs.length != colonnes.length) {
                        throw new IllegalArgumentException("nombre de colonnes incorrect");
                    }
                    action.accept(champs);
                } catch (RuntimeException e) {
                    System.out.println("[HISTORIQUE] " + fichier + ", ligne " + numero + " ignoree : " + e.getMessage());
                }
            }
        }
    }

    public synchronized void fermer() {
        try {
            sortie.close();
        } catch (IOException e) {
            System.out.println("[HISTORIQUE] fermeture impossible : " + e.getMessage());
        }
    }

    /** Met entre guillemets un texte qui contient un ; ou un guillemet. null devient une case vide. */
    private static String proteger(Object valeur) {
        if (valeur == null) {
            return "";
        }
        String texte = valeur.toString().replace('\n', ' ').replace('\r', ' ');
        if (texte.indexOf(SEPARATEUR) < 0 && texte.indexOf('"') < 0) {
            return texte;
        }
        return "\"" + texte.replace("\"", "\"\"") + "\"";
    }

    private static String[] decouper(String ligne) {
        List<String> champs = new ArrayList<>();
        StringBuilder champ = new StringBuilder();
        boolean entreGuillemets = false;
        for (int i = 0; i < ligne.length(); i++) {
            char c = ligne.charAt(i);
            if (c == '"') {
                if (entreGuillemets && i + 1 < ligne.length() && ligne.charAt(i + 1) == '"') {
                    champ.append('"'); // deux guillemets de suite = un vrai guillemet
                    i++;
                } else {
                    entreGuillemets = !entreGuillemets;
                }
            } else if (c == SEPARATEUR && !entreGuillemets) {
                champs.add(champ.toString());
                champ.setLength(0);
            } else {
                champ.append(c);
            }
        }
        champs.add(champ.toString());
        return champs.toArray(new String[0]);
    }
}
