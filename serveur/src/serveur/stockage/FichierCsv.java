package serveur.stockage;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Un fichier CSV où l'on ajoute des lignes à la fin.
 * Plusieurs threads utilisent le même fichier : les méthodes sont synchronized
 * pour que deux lignes ne se mélangent pas.
 */
public class FichierCsv {
    private final File fichier;
    private final String colonnes;

    /** colonnes : la première ligne du fichier, par exemple « nom;role;empreinte ». */
    public FichierCsv(File fichier, String colonnes) {
        this.fichier = fichier;
        this.colonnes = colonnes;
        if (!fichier.exists()) {
            ajouter(colonnes);
        }
    }

    public String getColonnes() {
        return colonnes;
    }

    /** true dans FileWriter veut dire : ajouter à la fin, sans effacer le fichier. */
    public synchronized void ajouter(String ligne) {
        try (FileWriter sortie = new FileWriter(fichier, StandardCharsets.UTF_8, true)) {
            sortie.write(ligne + "\n");
        } catch (IOException e) {
            System.out.println("[HISTORIQUE] ecriture impossible : " + e.getMessage());
        }
    }

    /** Renvoie toutes les lignes, sauf celle des noms de colonnes. Une ligne incomplète est ignorée. */
    public synchronized List<String[]> lire() {
        List<String[]> lignes = new ArrayList<>();
        int nombreColonnes = colonnes.split(";").length;
        try (BufferedReader entree = new BufferedReader(new FileReader(fichier, StandardCharsets.UTF_8))) {
            entree.readLine(); // les noms de colonnes
            String ligne;
            while ((ligne = entree.readLine()) != null) {
                String[] cases = ligne.split(";", -1); // -1 pour garder les cases vides à la fin
                if (cases.length == nombreColonnes) {
                    lignes.add(cases);
                }
            }
        } catch (IOException e) {
            System.out.println("[HISTORIQUE] lecture impossible : " + e.getMessage());
        }
        return lignes;
    }
}
