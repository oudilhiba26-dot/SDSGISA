package serveur.commun;

import java.util.Map;

/**
 * Un objet qui donne lui-même la liste de ses champs. Le JSON de l'API REST et les fichiers CSV
 * utilisent cette même liste : chaque nom de champ est donc écrit une seule fois.
 */
public interface Exportable {
    /** Nom et valeur de chaque champ, dans l'ordre des colonnes. */
    Map<String, Object> champs();
}
