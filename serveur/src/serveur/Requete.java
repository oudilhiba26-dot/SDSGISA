package serveur;

import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;

/** Une requête HTTP reçue par l'API REST, avec des méthodes simples pour lire son contenu. */
class Requete {
    private static final int TAILLE_MAX = 65536;
    private static final String PREFIXE_JETON = "Bearer ";

    private final HttpExchange echange;
    private final Matcher chemin;
    private final Map<String, String> parametres = new HashMap<>();

    /** chemin : l'adresse déjà comparée au modèle de la route. */
    Requete(HttpExchange echange, Matcher chemin) {
        this.echange = echange;
        this.chemin = chemin;
        String texte = echange.getRequestURI().getRawQuery();
        if (texte != null) {
            for (String parametre : texte.split("&")) {
                String[] morceaux = parametre.split("=", 2);
                if (morceaux.length == 2 && !morceaux[1].isEmpty()) {
                    parametres.put(decoder(morceaux[0]), decoder(morceaux[1]));
                }
            }
        }
    }

    /** Le jeton de l'en-tête « Authorization: Bearer ... », ou null. */
    String jeton() {
        String entete = echange.getRequestHeaders().getFirst("Authorization");
        return entete != null && entete.startsWith(PREFIXE_JETON) ? entete.substring(PREFIXE_JETON.length()) : null;
    }

    /** La partie variable de l'adresse, par exemple SERRE_01 dans /api/serres/SERRE_01. */
    String variable() {
        return decoder(chemin.group(1).replace("+", "%2B")); // dans un chemin, + n'est pas un espace
    }

    int numero() {
        try {
            return Integer.parseInt(variable());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("numero invalide : " + variable());
        }
    }

    /** Un paramètre après le ? de l'adresse, ou null s'il est absent. */
    String parametre(String nom) {
        return parametres.get(nom);
    }

    LocalDateTime date(String nom) {
        String texte = parametre(nom);
        try {
            return texte == null ? null : LocalDateTime.parse(texte);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("date invalide, il faut 2026-12-25T10:30:00 : " + nom);
        }
    }

    <T extends Enum<T>> T choix(String nom, Class<T> type) {
        String texte = parametre(nom);
        return texte == null ? null : lireChoix(texte, type);
    }

    static <T extends Enum<T>> T lireChoix(String texte, Class<T> type) {
        try {
            return Enum.valueOf(type, texte.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("valeur inconnue : " + texte);
        }
    }

    /** Le corps JSON de la requête. */
    Message corps() throws IOException {
        byte[] octets = echange.getRequestBody().readNBytes(TAILLE_MAX + 1);
        if (octets.length > TAILLE_MAX) {
            throw new IllegalArgumentException("requete trop longue");
        }
        return new Message(new String(octets, StandardCharsets.UTF_8));
    }

    private static String decoder(String texte) {
        return URLDecoder.decode(texte, StandardCharsets.UTF_8);
    }
}
