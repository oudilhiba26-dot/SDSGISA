package serveur.stockage;

import serveur.commun.Csv;
import serveur.commun.ObjetCsv;
import serveur.commun.Role;

/** Un compte. On ne garde jamais le mot de passe, seulement son empreinte. */
public class Utilisateur implements ObjetCsv {
    public static final String COLONNES = "nom;role;empreinte";

    private final String nom;
    private final Role role;
    private final String empreinte;

    public Utilisateur(String nom, Role role, String empreinte) {
        this.nom = nom;
        this.role = role;
        this.empreinte = empreinte;
    }

    public String getNom() {
        return nom;
    }

    public Role getRole() {
        return role;
    }

    public String getEmpreinte() {
        return empreinte;
    }

    @Override
    public String toCsv() {
        return Csv.ligne(nom, role, empreinte);
    }
}
