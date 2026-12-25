package serveur.commun;

/** L'utilisateur est connecté, mais son rôle ne permet pas cette action. */
public class AccesRefuseException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public AccesRefuseException(String message) {
        super(message);
    }
}
