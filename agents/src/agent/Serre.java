package agent;

import java.util.Arrays;
import java.util.List;

/**
 * L'état partagé entre tous les threads de l'agent :
 * l'identité de la serre, ses 3 capteurs, la file des événements et l'état du réseau.
 */
public class Serre {
    private final ConfigAgent config;

    private final String id;
    private final String nom;
    private final String site;
    private final double surface;

    private final Capteur temperature;
    private final Capteur humiditeAir;
    private final Capteur humiditeSol;

    /** Boîte aux lettres entre les threads qui créent des événements et le thread TCP. */
    private final FileEvenements fileEvenements = new FileEvenements();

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
        if (surface <= 0) {
            throw new IllegalArgumentException("serre.surface doit etre plus grande que 0");
        }
    }

    private static Capteur creerCapteur(ConfigAgent config, String nom) {
        double seuilMin = config.decimal(nom + ".seuilMin");
        double seuilMax = config.decimal(nom + ".seuilMax");
        if (seuilMin >= seuilMax) {
            throw new IllegalArgumentException(nom + ".seuilMin doit etre plus petit que " + nom + ".seuilMax");
        }
        double variation = config.decimal(nom + ".variation");
        double marge = config.decimal("alerte.margeRetour");
        if (variation < 0) {
            throw new IllegalArgumentException(nom + ".variation doit etre positive");
        }
        if (marge < 0 || marge * 2 >= seuilMax - seuilMin) {
            throw new IllegalArgumentException("alerte.margeRetour est negative ou trop grande pour " + nom);
        }
        return new Capteur(nom,
                config.decimal(nom + ".normale"),
                variation,
                seuilMin,
                seuilMax,
                marge);
    }

    public String getId() {
        return id;
    }

    public String getNom() {
        return nom;
    }

    public String getSite() {
        return site;
    }

    public double getSurface() {
        return surface;
    }

    public Capteur getTemperature() {
        return temperature;
    }

    public Capteur getHumiditeAir() {
        return humiditeAir;
    }

    public Capteur getHumiditeSol() {
        return humiditeSol;
    }

    public FileEvenements getFileEvenements() {
        return fileEvenements;
    }

    public List<Capteur> capteurs() {
        return Arrays.asList(temperature, humiditeAir, humiditeSol);
    }

    // ---------- Événements ----------

    /** Dépose un événement dans la file. Le thread TCP l'enverra. */
    public void publier(TypeEvenement type, Capteur capteur, String message) {
        String nomCapteur = (capteur == null) ? null : capteur.getNom();
        Double valeur = (capteur == null) ? null : capteur.lire();
        fileEvenements.deposer(Json.evenement(id, type, nomCapteur, valeur, message));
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
