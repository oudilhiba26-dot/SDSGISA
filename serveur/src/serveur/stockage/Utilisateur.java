package serveur.stockage;

import serveur.commun.Role;

/** Un compte. Le mot de passe n'est jamais gardé : on garde seulement son empreinte et le sel utilisé. */
public class Utilisateur {
    private final String nom;
    private final Role role;
    private final String sel;
    private final String empreinte;

    public Utilisateur(String nom, Role role, String sel, String empreinte) {
        this.nom = nom;
        this.role = role;
        this.sel = sel;
        this.empreinte = empreinte;
    }

    public String getNom() {
        return nom;
    }

    public Role getRole() {
        return role;
    }

    public String getSel() {
        return sel;
    }

    public String getEmpreinte() {
        return empreinte;
    }
}
