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
    private final ConfigAgent config;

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
        this.config = config;
        id = config.texte("serre.id");
        nom = config.texte("serre.nom");
        site = config.texte("serre.site");
        surface = config.decimal("serre.surface");
        temperature = creerCapteur(config, "temperature");
        humiditeAir = creerCapteur(config, "humiditeAir");
        humiditeSol = creerCapteur(config, "humiditeSol");
        config.verifierScenarios();
    }

    private static Capteur creerCapteur(ConfigAgent config, String nom) {
        double seuilMin = config.decimal(nom + ".seuilMin");
        double seuilMax = config.decimal(nom + ".seuilMax");
        if (seuilMin >= seuilMax) {
            throw new IllegalArgumentException(nom + ".seuilMin doit etre plus petit que " + nom + ".seuilMax");
        }
        return new Capteur(nom,
                config.decimal(nom + ".normale"),
                config.decimal(nom + ".variation"),
                seuilMin,
                seuilMax,
                config.decimal("alerte.margeRetour"));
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
        String nomScenario = scenario.toUpperCase();

        // 1. Vérifier que le scénario existe
        boolean existe = nomScenario.equals("NORMAL");
        for (Capteur c : capteurs()) {
            if (!lireCible(nomScenario, c).isEmpty()) {
                existe = true;
            }
        }
        if (!existe) {
            System.out.println("Scenario inconnu : " + scenario);
            return;
        }

        // 2. Donner sa cible à chaque capteur
        for (Capteur c : capteurs()) {
            String cible = lireCible(nomScenario, c);
            if (cible.isEmpty()) {
                c.revenirCibleNormale();
            } else {
                c.changerCible(Double.parseDouble(cible));
            }
        }
        System.out.println("[SCENARIO] " + nomScenario);
    }

    /** Exemple : cherche scenario.CANICULE.temperature dans les réglages. */
    private String lireCible(String nomScenario, Capteur c) {
        return config.texte("scenario." + nomScenario + "." + c.getNom(), "");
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
