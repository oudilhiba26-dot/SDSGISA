package agent;

import java.util.Random;

/**
 * Un capteur simulé (température, humidité de l'air ou humidité du sol).
 * Plusieurs threads utilisent le même capteur : les méthodes sont donc synchronized.
 */
public class Capteur {
    private final String nom;
    private final double cibleNormale;
    private final double variation;
    private final double seuilMin;
    private final double seuilMax;
    /** Marge pour éviter une rafale d'alertes quand la valeur oscille autour du seuil. */
    private final double margeRetour;
    private final Random hasard = new Random();

    private double valeur;
    private double cible;
    private boolean enPanne = false;
    private boolean enAlerte = false;

    public Capteur(String nom, double cibleNormale, double variation, double seuilMin, double seuilMax,
                   double margeRetour) {
        this.nom = nom;
        this.cibleNormale = cibleNormale;
        this.variation = variation;
        this.seuilMin = seuilMin;
        this.seuilMax = seuilMax;
        this.margeRetour = margeRetour;
        this.valeur = cibleNormale;
        this.cible = cibleNormale;
    }

    /** Fait avancer la simulation d'un pas : 10 % du chemin vers la cible + un peu de hasard. */
    public synchronized void evoluer() {
        if (enPanne) {
            return;
        }
        double bruit = (hasard.nextDouble() * 2 - 1) * variation;
        valeur = valeur + (cible - valeur) * 0.10 + bruit;
        if (!nom.equals("temperature")) {
            valeur = Math.max(0, Math.min(100, valeur)); // une humidité est un pourcentage
        }
    }

    /**
     * Compare la valeur aux seuils.
     * Renvoie un type d'événement seulement si la situation a CHANGÉ, sinon null.
     */
    public synchronized TypeEvenement verifierSeuils() {
        if (enPanne) {
            return null;
        }
        double mesure = lire(); // la valeur arrondie : la même que celle reçue par le serveur
        boolean horsSeuils = mesure < seuilMin || mesure > seuilMax;
        boolean bienRevenu = mesure >= seuilMin + margeRetour && mesure <= seuilMax - margeRetour;

        if (!enAlerte && horsSeuils) {
            enAlerte = true;
            return TypeEvenement.DEPASSEMENT_SEUIL;
        }
        if (enAlerte && bienRevenu) {
            enAlerte = false;
            return TypeEvenement.RETOUR_NORMAL;
        }
        return null;
    }

    /** Renvoie la valeur arrondie à 1 décimale, ou null si le capteur est en panne. */
    public synchronized Double lire() {
        return enPanne ? null : Math.round(valeur * 10) / 10.0;
    }

    /** Renvoie true si l'état a vraiment changé. */
    public synchronized boolean changerPanne(boolean panne) {
        boolean change = (enPanne != panne);
        enPanne = panne;
        return change;
    }

    public synchronized void changerCible(double nouvelleCible) {
        cible = nouvelleCible;
    }

    public synchronized void revenirCibleNormale() {
        cible = cibleNormale;
    }

    public String getNom() {
        return nom;
    }
}
