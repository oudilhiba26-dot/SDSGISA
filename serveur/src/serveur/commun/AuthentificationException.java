package serveur.commun;

/** L'utilisateur n'est pas connecté : mauvais mot de passe, jeton inconnu ou expiré. */
public class AuthentificationException extends RuntimeException {
    public AuthentificationException(String message) {
        super(message);
    }
}
