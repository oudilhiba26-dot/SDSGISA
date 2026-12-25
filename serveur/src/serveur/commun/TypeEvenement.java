package serveur.commun;

/** Les types de messages que les agents envoient par TCP (mêmes noms que côté agent). */
public enum TypeEvenement {
    IDENTIFICATION,
    DEPASSEMENT_SEUIL,
    RETOUR_NORMAL,
    CAPTEUR_DEFAILLANT,
    CAPTEUR_REPARE,
    EVENEMENT_CONFIGURE
}
