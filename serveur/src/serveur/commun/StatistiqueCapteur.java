package serveur.commun;

import java.io.Serializable;

/** Le minimum, le maximum et la moyenne d'un capteur. On ajoute les valeurs une par une. */
public class StatistiqueCapteur implements ObjetJson, Serializable {
    private double min;
    private double max;
    private double somme = 0;
    private int nombre = 0;

    public void ajouter(double valeur) {
        if (nombre == 0 || valeur < min) {
            min = valeur;
        }
        if (nombre == 0 || valeur > max) {
            max = valeur;
        }
        somme += valeur;
        nombre++;
    }

    public int getNombre() {
        return nombre;
    }

    public double getMin() {
        return min;
    }

    public double getMax() {
        return max;
    }

    /** La moyenne, avec un chiffre après la virgule. */
    public double getMoyenne() {
        return Math.round(somme / nombre * 10) / 10.0;
    }

    @Override
    public String toJson() {
        return Json.objet("min", min, "max", max, "moyenne", getMoyenne());
    }

    @Override
    public String toString() {
        return "min " + min + ", max " + max + ", moyenne " + getMoyenne();
    }
}
