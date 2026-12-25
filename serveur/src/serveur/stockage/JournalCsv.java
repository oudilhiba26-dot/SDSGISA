package serveur.stockage;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import serveur.commun.Heure;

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
    /** Nombre de lignes complètes, avec celle des noms de colonnes. */
    private long nombreLignes = 0;

    public JournalCsv(Path fichier, String... colonnes) {
        this.fichier = fichier;
        this.colonnes = colonnes;
    }

    /** Lance UncheckedIOException, avec une explication, si le fichier existant n'est pas lisible en UTF-8. */
    public synchronized void ouvrir() throws IOException {
        if (Files.exists(fichier)) {
            retirerLigneIncomplete();
        }
        if (Files.exists(fichier)) {
            try (Stream<String> lignes = Files.lines(fichier, StandardCharsets.UTF_8)) {
                nombreLignes = lignes.count();
            } catch (UncheckedIOException e) {
                throw new UncheckedIOException("le fichier " + fichier + " n'est pas lisible en UTF-8."
                        + " S'il a ete modifie avec Excel, l'enregistrer a nouveau au format CSV UTF-8", e.getCause());
            }
        }
        sortie = Files.newBufferedWriter(fichier, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        if (nombreLignes == 0) {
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
        try {
            sortie.write(ligne(champs));
            sortie.flush();
            nombreLignes++;
        } catch (IOException e) {
            System.out.println("[HISTORIQUE] ecriture impossible dans " + fichier + " : " + e.getMessage());
        }
    }

    /** Écrit une ligne de CSV, avec le \n final. */
    public static String ligne(Object... champs) {
        StringBuilder ligne = new StringBuilder();
        for (int i = 0; i < champs.length; i++) {
            if (i > 0) {
                ligne.append(SEPARATEUR);
            }
            ligne.append(proteger(champs[i]));
        }
        return ligne.append('\n').toString();
    }

    /** La ligne des noms de colonnes. */
    public String entete() {
        return ligne((Object[]) colonnes);
    }

    /**
     * Donne chaque ligne à l'action, dans l'ordre. Une ligne illisible est signalée et ignorée.
     * La lecture peut être longue : elle se fait sans verrou, pour ne pas bloquer la réception des
     * mesures. On s'arrête aux lignes déjà complètes au départ, et on n'en modifie jamais aucune.
     */
    public void parcourir(Consumer<String[]> action) throws IOException {
        long derniere;
        synchronized (this) {
            derniere = nombreLignes;
        }
        try (BufferedReader entree = Files.newBufferedReader(fichier, StandardCharsets.UTF_8)) {
            entree.readLine(); // les noms de colonnes
            for (long numero = 2; numero <= derniere; numero++) {
                String ligne = entree.readLine();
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
        String brut = valeur instanceof LocalDateTime ? Heure.ecrire((LocalDateTime) valeur) : valeur.toString();
        String texte = brut.replace('\n', ' ').replace('\r', ' ');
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
