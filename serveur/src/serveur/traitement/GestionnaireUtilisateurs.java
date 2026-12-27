package serveur.traitement;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import serveur.commun.AccesRefuseException;
import serveur.commun.AuthentificationException;
import serveur.commun.Heure;
import serveur.commun.Role;
import serveur.commun.Session;
import serveur.stockage.Historique;
import serveur.stockage.Utilisateur;

/** Les comptes, les connexions et la vérification des rôles. */
public class GestionnaireUtilisateurs {
    private final int dureeSessionMinutes;
    private final Historique historique;
    private final Map<String, Utilisateur> utilisateurs = new TreeMap<>(); // par nom
    private final Map<String, Session> sessions = new HashMap<>();         // par jeton

    /** comptesInitiaux (« nom:ROLE:motDePasse ») sert seulement s'il n'existe encore aucun compte. */
    public GestionnaireUtilisateurs(List<String> comptesInitiaux, int dureeSessionMinutes, Historique historique) {
        this.dureeSessionMinutes = dureeSessionMinutes;
        this.historique = historique;
        for (Utilisateur u : historique.lireUtilisateurs()) {
            utilisateurs.put(u.getNom(), u);
        }
        if (utilisateurs.isEmpty()) {
            for (String compte : comptesInitiaux) {
                String[] morceaux = compte.split(":");
                enregistrer(morceaux[0], morceaux[2], Role.valueOf(morceaux[1]));
            }
        }
    }

    /** Crée le compte, ou remplace son mot de passe et son rôle s'il existe déjà. */
    public synchronized void enregistrer(String nom, String motDePasse, Role role) {
        if (nom == null || !nom.matches("[A-Za-z0-9_.-]+")) {
            throw new IllegalArgumentException("nom d'utilisateur invalide (lettres, chiffres, _ . -)");
        }
        if (motDePasse == null || motDePasse.length() < 6) {
            throw new IllegalArgumentException("mot de passe trop court (6 caracteres au moins)");
        }
        if (role == null) {
            throw new IllegalArgumentException("role obligatoire");
        }
        Utilisateur u = new Utilisateur(nom, role, calculerEmpreinte(nom, motDePasse));
        utilisateurs.put(nom, u);
        historique.enregistrerUtilisateur(u);
        fermerSessions(nom);
    }

    /** Après un changement de compte, l'utilisateur doit se reconnecter avec son nouveau rôle. */
    private void fermerSessions(String nom) {
        for (Session session : new ArrayList<>(sessions.values())) {
            if (session.getNom().equals(nom)) {
                sessions.remove(session.getJeton());
            }
        }
    }

    public synchronized Session connecter(String nom, String motDePasse) {
        Utilisateur u = nom == null ? null : utilisateurs.get(nom);
        if (u == null || !u.getEmpreinte().equals(calculerEmpreinte(nom, motDePasse))) {
            throw new AuthentificationException("nom ou mot de passe incorrect");
        }
        String jeton = UUID.randomUUID().toString(); // un texte au hasard, impossible à deviner
        LocalDateTime expiration = Heure.maintenant().plusMinutes(dureeSessionMinutes);
        Session session = new Session(jeton, nom, u.getRole(), expiration);
        sessions.put(jeton, session);
        return session;
    }

    public synchronized void deconnecter(String jeton) {
        verifier(jeton);
        sessions.remove(jeton);
    }

    /** Renvoie la session, ou refuse si le jeton est inconnu ou expiré. */
    public synchronized Session verifier(String jeton) {
        Session session = sessions.get(jeton);
        if (session == null || session.getExpiration().isBefore(Heure.maintenant())) {
            throw new AuthentificationException("connexion obligatoire ou expiree");
        }
        return session;
    }

    public synchronized Session verifierAdministrateur(String jeton) {
        Session session = verifier(jeton);
        if (session.getRole() != Role.ADMINISTRATEUR) {
            throw new AccesRefuseException("action reservee a l'administrateur");
        }
        return session;
    }

    /** Le rôle de chaque utilisateur, par ordre alphabétique. */
    public synchronized Map<String, Role> listerRoles() {
        Map<String, Role> roles = new TreeMap<>();
        for (Utilisateur u : utilisateurs.values()) {
            roles.put(u.getNom(), u.getRole());
        }
        return roles;
    }

    /** SHA-256 ne marche que dans un sens : l'empreinte ne permet pas de retrouver directement le mot de passe. */
    private static String calculerEmpreinte(String nom, String motDePasse) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] empreinte = sha.digest((nom + ":" + motDePasse).getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(empreinte);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 absent de ce Java", e);
        }
    }
}
