package serveur;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Tout ce que le serveur sait d'une serre.
 * Le thread UDP et les threads TCP modifient le même objet : les méthodes sont donc synchronized.
 */
public class EtatSerre {
    /** Nombre d'événements récents gardés en mémoire pour reconnaître un doublon. */
    private static final int MAX_EVENEMENTS_RECENTS = 200;
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final String id;
    private String nom;
    private String site;
    private double surface;
    private boolean identifiee = false;

    private final Capteur temperature = new Capteur();
    private final Capteur humiditeAir = new Capteur();
    private final Capteur humiditeSol = new Capteur();

    /** Heure du SERVEUR à la réception, et non l'heure écrite par l'agent. */
    private LocalDateTime dernierMessage;
    /** Même instant, mesuré avec un chronomètre : il ne saute pas si l'heure de l'ordinateur change. */
    private long chronoDernierMessage = System.nanoTime();
    private boolean vueDepuisDemarrage = false;

    /** Quand la limite est dépassée, le plus ancien événement est retiré automatiquement. */
    private final Map<String, Boolean> evenementsRecents = new LinkedHashMap<String, Boolean>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Boolean> plusAncien) {
            return size() > MAX_EVENEMENTS_RECENTS;
        }
    };

    /** Dernière valeur connue d'un capteur. */
    private static class Capteur {
        Double derniereValeur;
        boolean enPanne = false;

        /** null = capteur en panne : on garde alors la dernière valeur connue. */
        void recevoir(Double valeur) {
            enPanne = (valeur == null);
            if (valeur != null) {
                derniereValeur = valeur;
            }
        }

        @Override
        public String toString() {
            String texte = derniereValeur == null ? "?" : String.format(Locale.US, "%.1f", derniereValeur);
            return enPanne ? texte + " (panne)" : texte;
        }
    }

    public EtatSerre(String id) {
        this.id = id;
    }

    /** Renvoie true si l'identité est nouvelle ou a changé. */
    public synchronized boolean identifier(String nom, String site, double surface) {
        if (identifiee && nom.equals(this.nom) && site.equals(this.site) && surface == this.surface) {
            return false;
        }
        this.nom = nom;
        this.site = site;
        this.surface = surface;
        this.identifiee = true;
        return true;
    }

    public synchronized void recevoirMesures(Double temperature, Double humiditeAir, Double humiditeSol) {
        this.temperature.recevoir(temperature);
        this.humiditeAir.recevoir(humiditeAir);
        this.humiditeSol.recevoir(humiditeSol);
    }

    /** L'agent vient de donner signe de vie. */
    public synchronized void noterMessageRecu(LocalDateTime reception) {
        dernierMessage = reception;
        vueDepuisDemarrage = true;
        chronoDernierMessage = System.nanoTime();
    }

    /** Remet l'heure lue dans l'historique, au démarrage : ce n'est pas un nouveau message. */
    public synchronized void restaurerDernierMessage(LocalDateTime reception) {
        dernierMessage = reception;
    }

    /** Faux si la serre est connue seulement par l'historique. */
    public synchronized boolean estVueDepuisDemarrage() {
        return vueDepuisDemarrage;
    }

    /** Temps écoulé depuis le dernier message (ou depuis le démarrage du serveur), en millisecondes. */
    public synchronized long silenceMs() {
        return (System.nanoTime() - chronoDernierMessage) / 1_000_000;
    }

    /** Renvoie false si cet événement a déjà été reçu (l'agent renvoie quand le OK s'est perdu). */
    public synchronized boolean estNouveau(Evenement evenement) {
        return evenementsRecents.put(evenement.cle(), Boolean.TRUE) == null;
    }

    public String getId() {
        return id;
    }

    public synchronized boolean estIdentifiee() {
        return identifiee;
    }

    public synchronized String getNom() {
        return nom;
    }

    public synchronized LocalDateTime getDernierMessage() {
        return dernierMessage;
    }

    /** Dernières valeurs connues, dans l'ordre d'affichage. Une valeur est null si rien n'a été reçu. */
    public synchronized Map<String, Double> dernieresValeurs() {
        Map<String, Double> valeurs = new LinkedHashMap<>();
        valeurs.put("temperature", temperature.derniereValeur);
        valeurs.put("humiditeAir", humiditeAir.derniereValeur);
        valeurs.put("humiditeSol", humiditeSol.derniereValeur);
        return Collections.unmodifiableMap(valeurs);
    }

    @Override
    public synchronized String toString() {
        String identite = identifiee
                ? nom + ", " + site + String.format(Locale.US, ", %.0f m2", surface)
                : "pas encore identifiee";
        String heure = dernierMessage == null ? "jamais" : dernierMessage.format(HEURE);
        return id + " [" + identite + "] temperature=" + temperature + " humiditeAir=" + humiditeAir
                + " humiditeSol=" + humiditeSol + " | dernier message : " + heure;
    }
}
