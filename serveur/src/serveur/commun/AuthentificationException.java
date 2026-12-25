package serveur.commun;

/** L'utilisateur n'est pas connecté : mauvais mot de passe, jeton inconnu ou expiré. */
public class AuthentificationException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public AuthentificationException(String message) {
        super(message);
    }
}
