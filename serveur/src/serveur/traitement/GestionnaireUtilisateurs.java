package serveur.traitement;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import serveur.commun.AccesRefuseException;
import serveur.commun.AuthentificationException;
import serveur.commun.Choix;
import serveur.commun.Role;
import serveur.commun.Session;
import serveur.stockage.Historique;
import serveur.stockage.Utilisateur;

/**
 * Les comptes, les connexions et la vérification des rôles.
 *
 * Changer un compte et ouvrir une session sont synchronized : sinon, une connexion faite pendant
 * le changement pourrait garder l'ancien rôle. Le calcul lent de l'empreinte reste hors du verrou.
 */
public class GestionnaireUtilisateurs {
    private static final int ITERATIONS = 100_000;
    private static final int LONGUEUR_MOT_DE_PASSE_MIN = 6;

    private final Historique historique;
    private final int dureeSessionMinutes;
    private final SecureRandom hasard = new SecureRandom();
    private final Map<String, Utilisateur> utilisateurs = new ConcurrentHashMap<>();
    /** Les sessions ouvertes, par jeton. */
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    public GestionnaireUtilisateurs(int dureeSessionMinutes, Historique historique) {
        this.dureeSessionMinutes = dureeSessionMinutes;
        this.historique = historique;
    }

    /** comptesInitiaux (« nom:ROLE:motDePasse ») sert seulement s'il n'existe encore aucun compte. */
    public void charger(List<String> comptesInitiaux) throws IOException {
        historique.relireUtilisateurs(u -> utilisateurs.put(u.getNom(), u));
        if (utilisateurs.isEmpty()) {
            // On vérifie tous les comptes avant d'enregistrer le premier : c'est tout ou rien
            List<Utilisateur> nouveaux = new ArrayList<>();
            for (String compte : comptesInitiaux) {
                String[] morceaux = compte.split(":", 3);
                if (morceaux.length < 3) {
                    throw new IllegalArgumentException("compte initial invalide, il faut nom:ROLE:motDePasse");
                }
                nouveaux.add(creer(morceaux[0], morceaux[2], Choix.lire(morceaux[1], Role.class)));
            }
            nouveaux.forEach(this::enregistrer);
        }
    }

    /** Crée le compte, ou remplace son mot de passe et son rôle s'il existe déjà. */
    public void enregistrer(String nom, String motDePasse, Role role) {
        enregistrer(creer(nom, motDePasse, role));
    }

    private synchronized void enregistrer(Utilisateur u) {
        utilisateurs.put(u.getNom(), u);
        historique.enregistrerUtilisateur(u);
        sessions.values().removeIf(s -> s.getNom().equals(u.getNom())); // l'ancien mot de passe ne sert plus
    }

    /** Vérifie les informations d'un compte et le prépare, sans l'enregistrer. */
    private Utilisateur creer(String nom, String motDePasse, Role role) {
        if (nom == null || !nom.matches("[A-Za-z0-9_.-]{1,30}")) {
            throw new IllegalArgumentException("nom d'utilisateur invalide (lettres, chiffres, _ . - ; 30 au plus)");
        }
        if (motDePasse == null || motDePasse.length() < LONGUEUR_MOT_DE_PASSE_MIN) {
            throw new IllegalArgumentException("mot de passe trop court (" + LONGUEUR_MOT_DE_PASSE_MIN + " au moins)");
        }
        if (role == null) {
            throw new IllegalArgumentException("role obligatoire");
        }
        String sel = texteAuHasard();
        return new Utilisateur(nom, role, sel, empreinte(motDePasse, sel));
    }

    /** Le message d'erreur ne dit pas si c'est le nom ou le mot de passe qui est faux. */
    public Session connecter(String nom, String motDePasse) {
        Utilisateur u = nom == null ? null : utilisateurs.get(nom);
        if (u == null || motDePasse == null || !MessageDigest.isEqual(
                empreinte(motDePasse, u.getSel()).getBytes(), u.getEmpreinte().getBytes())) {
            throw new AuthentificationException("nom ou mot de passe incorrect");
        }
        return ouvrirSession(u);
    }

    /** Refuse si le compte a changé depuis la vérification du mot de passe. */
    private synchronized Session ouvrirSession(Utilisateur u) {
        if (utilisateurs.get(u.getNom()) != u) {
            throw new AuthentificationException("le compte vient de changer, se connecter a nouveau");
        }
        LocalDateTime maintenant = LocalDateTime.now();
        sessions.values().removeIf(s -> s.getExpiration().isBefore(maintenant));
        Session session = new Session(texteAuHasard(), u.getNom(), u.getRole(),
                maintenant.plusMinutes(dureeSessionMinutes));
        sessions.put(session.getJeton(), session);
        return session;
    }

    public void deconnecter(String jeton) {
        sessions.remove(verifier(jeton).getJeton());
    }

    /** Renvoie la session, ou lance AuthentificationException si le jeton n'est pas valable. */
    public Session verifier(String jeton) {
        Session session = jeton == null ? null : sessions.get(jeton);
        if (session == null || session.getExpiration().isBefore(LocalDateTime.now())) {
            throw new AuthentificationException("connexion obligatoire ou expiree");
        }
        return session;
    }

    public Session verifierAdministrateur(String jeton) {
        Session session = verifier(jeton);
        if (session.getRole() != Role.ADMINISTRATEUR) {
            throw new AccesRefuseException("action reservee a l'administrateur");
        }
        return session;
    }

    /** Le rôle de chaque utilisateur, par ordre alphabétique. */
    public Map<String, Role> roles() {
        Map<String, Role> roles = new TreeMap<>();
        utilisateurs.values().forEach(u -> roles.put(u.getNom(), u.getRole()));
        return roles;
    }

    private String texteAuHasard() {
        byte[] octets = new byte[24];
        hasard.nextBytes(octets);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
    }

    /** Calcul volontairement lent : essayer des millions de mots de passe devient trop long. */
    private static String empreinte(String motDePasse, String sel) {
        try {
            PBEKeySpec cle = new PBEKeySpec(motDePasse.toCharArray(), sel.getBytes(), ITERATIONS, 256);
            byte[] octets = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(cle).getEncoded();
            return Base64.getEncoder().encodeToString(octets);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("calcul de l'empreinte impossible", e);
        }
    }
}
