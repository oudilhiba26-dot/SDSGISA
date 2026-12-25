package agent;

/** Les types de messages que l'agent envoie au serveur par TCP. */
public enum TypeEvenement {
    IDENTIFICATION,
    DEPASSEMENT_SEUIL,
    RETOUR_NORMAL,
    CAPTEUR_DEFAILLANT,
    CAPTEUR_REPARE,
    EVENEMENT_CONFIGURE
}
