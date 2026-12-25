package serveur.traitement;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import serveur.commun.Evenement;
import serveur.commun.FicheSerre;
import serveur.commun.Heure;
import serveur.commun.Mesure;
import serveur.commun.StatutSerre;

/**
 * Tout ce que le serveur sait d'une serre.
 * Le thread UDP et les threads TCP modifient le même objet : les méthodes sont donc synchronized.
 */
public class EtatSerre {
    /** Nombre d'événements récents gardés en mémoire pour reconnaître un doublon. */
    private static final int MAX_EVENEMENTS_RECENTS = 200;

    private final String id;
    private String nom;
    private String site;
    private double surface;
    private boolean identifiee = false;

    /** Un capteur par nom, dans l'ordre d'affichage. */
    private final Map<String, Capteur> capteurs = new LinkedHashMap<>();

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
        for (String nomCapteur : Mesure.CAPTEURS) {
            capteurs.put(nomCapteur, new Capteur());
        }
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

    public synchronized void recevoirMesure(Mesure mesure) {
        capteurs.forEach((nomCapteur, capteur) -> capteur.recevoir(mesure.valeur(nomCapteur)));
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

    public synchronized String getNom() {
        return nom;
    }

    public synchronized LocalDateTime getDernierMessage() {
        return dernierMessage;
    }

    /** Dernières valeurs connues, dans l'ordre d'affichage. Une valeur est null si rien n'a été reçu. */
    public synchronized Map<String, Double> dernieresValeurs() {
        Map<String, Double> valeurs = new LinkedHashMap<>();
        capteurs.forEach((nomCapteur, capteur) -> valeurs.put(nomCapteur, capteur.derniereValeur));
        return Collections.unmodifiableMap(valeurs);
    }

    /** Copie l'état actuel pour l'envoyer à une interface. */
    public synchronized FicheSerre fiche(StatutSerre statut) {
        List<String> enPanne = new ArrayList<>();
        capteurs.forEach((nomCapteur, capteur) -> {
            if (capteur.enPanne) {
                enPanne.add(nomCapteur);
            }
        });
        return new FicheSerre(id, nom, site, surface, statut, dernieresValeurs(), enPanne, dernierMessage);
    }

    @Override
    public synchronized String toString() {
        String identite = identifiee
                ? nom + ", " + site + String.format(Locale.US, ", %.0f m2", surface)
                : "pas encore identifiee";
        String heure = dernierMessage == null ? "jamais" : Heure.afficher(dernierMessage);
        StringBuilder texte = new StringBuilder(id + " [" + identite + "]");
        capteurs.forEach((nomCapteur, capteur) -> texte.append(' ').append(nomCapteur).append('=').append(capteur));
        return texte + " | dernier message : " + heure;
    }
}
