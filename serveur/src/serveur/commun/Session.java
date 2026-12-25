package serveur.commun;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** Une connexion réussie. Le jeton prouve l'identité de l'utilisateur à chaque demande suivante. */
public class Session implements Exportable, Serializable {
    private static final long serialVersionUID = 1L;

    private final String jeton;
    private final String nom;
    private final Role role;
    private final LocalDateTime expiration;

    public Session(String jeton, String nom, Role role, LocalDateTime expiration) {
        this.jeton = jeton;
        this.nom = nom;
        this.role = role;
        this.expiration = expiration;
    }

    public String getJeton() {
        return jeton;
    }

    public String getNom() {
        return nom;
    }

    public Role getRole() {
        return role;
    }

    public LocalDateTime getExpiration() {
        return expiration;
    }

    @Override
    public Map<String, Object> champs() {
        Map<String, Object> champs = new LinkedHashMap<>();
        champs.put("jeton", jeton);
        champs.put("nom", nom);
        champs.put("role", role);
        champs.put("expiration", expiration);
        return champs;
    }
}
