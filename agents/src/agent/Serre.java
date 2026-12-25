package agent;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * L'état partagé entre tous les threads de l'agent :
 * l'identité de la serre, ses 3 capteurs, la file des événements et l'état du réseau.
 */
public class Serre {
    final String id;
    final String nom;
    final String site;
    final double surface;

    final Capteur temperature;
    final Capteur humiditeAir;
    final Capteur humiditeSol;

    /** Boîte aux lettres entre les threads qui créent des événements et le thread TCP. */
    final BlockingQueue<String> fileEvenements = new LinkedBlockingQueue<>();

    /** volatile : un changement fait par un thread est vu tout de suite par les autres. */
    private volatile long finCoupure = 0;

    public Serre(ConfigAgent config) {
        id = config.texte("serre.id");
        nom = config.texte("serre.nom");
        site = config.texte("serre.site");
        surface = config.decimal("serre.surface");
        temperature = creerCapteur(config, "temperature");
        humiditeAir = creerCapteur(config, "humiditeAir");
        humiditeSol = creerCapteur(config, "humiditeSol");
    }

    private static Capteur creerCapteur(ConfigAgent config, String nom) {
        return new Capteur(nom,
                config.decimal(nom + ".normale"),
                config.decimal(nom + ".variation"),
                config.decimal(nom + ".seuilMin"),
                config.decimal(nom + ".seuilMax"));
    }

    public List<Capteur> capteurs() {
        return Arrays.asList(temperature, humiditeAir, humiditeSol);
    }

    // ---------- Événements ----------

    /** Dépose un événement dans la file. Le thread TCP l'enverra. */
    public void publier(TypeEvenement type, Capteur capteur, String message) {
        String nomCapteur = (capteur == null) ? null : capteur.getNom();
        Double valeur = (capteur == null) ? null : capteur.lire();
        fileEvenements.add(Json.evenement(id, type, nomCapteur, valeur, message));
    }

    // ---------- Panne de capteur ----------

    public void changerPanne(String nomCapteur, boolean panne) {
        for (Capteur c : capteurs()) {
            if (c.getNom().equalsIgnoreCase(nomCapteur)) {
                if (c.changerPanne(panne)) {
                    publier(panne ? TypeEvenement.CAPTEUR_DEFAILLANT : TypeEvenement.CAPTEUR_REPARE, c,
                            panne ? "Le capteur ne repond plus" : "Le capteur fonctionne a nouveau");
                }
                return;
            }
        }
        System.out.println("Capteur inconnu : " + nomCapteur + " (temperature, humiditeAir, humiditeSol)");
    }

    // ---------- Scénarios ----------

    public void appliquerScenario(String scenario) {
        for (Capteur c : capteurs()) {
            c.revenirCibleNormale();
        }
        switch (scenario.toUpperCase()) {
            case "NORMAL":
                break;
            case "CANICULE":
                temperature.changerCible(42);
                humiditeAir.changerCible(30);
                break;
            case "SECHERESSE":
                humiditeSol.changerCible(12);
                break;
            case "GEL":
                temperature.changerCible(1);
                break;
            default:
                System.out.println("Scenario inconnu : " + scenario + " (NORMAL, CANICULE, SECHERESSE, GEL)");
                return;
        }
        System.out.println("[SCENARIO] " + scenario.toUpperCase());
    }

    // ---------- Coupure réseau simulée ----------

    public void couperReseau(int secondes) {
        finCoupure = System.currentTimeMillis() + secondes * 1000L;
        System.out.println("[RESEAU] coupure simulee pendant " + secondes + " s");
    }

    public boolean reseauCoupe() {
        return System.currentTimeMillis() < finCoupure;
    }
}
