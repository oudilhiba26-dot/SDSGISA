package serveur;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Ouvre et ferme les alertes. Règle : une seule alerte ouverte par serre, type et capteur.
 *
 * Le même dépassement est vu deux fois : dans la mesure UDP et dans l'événement TCP.
 * Les méthodes sont synchronized pour que « vérifier qu'elle n'existe pas » et
 * « la créer » forment une seule opération, sinon on aurait deux alertes.
 */
public class GestionnaireAlertes {
    private final Seuils seuils;

    /** Toutes les alertes, par numéro. Une alerte fermée remplace sa version ouverte. */
    private final Map<Integer, Alerte> toutes = new TreeMap<>();
    /** Les alertes ouvertes seulement, pour les retrouver sans parcourir tout l'historique. */
    private final Map<String, Alerte> ouvertes = new HashMap<>();
    private int dernierNumero = 0;

    public GestionnaireAlertes(Seuils seuils) {
        this.seuils = seuils;
    }

    /** Vérifie une mesure reçue par UDP. valeur est null si le capteur est en panne. */
    public synchronized void verifierMesure(String serreId, String capteur, Double valeur, LocalDateTime date) {
        if (valeur == null) {
            ouvrir(serreId, TypeAlerte.CAPTEUR_DEFAILLANT, capteur, "le capteur ne repond plus", date);
            return; // sans valeur, on ne sait rien des seuils : une alerte de seuil reste ouverte
        }
        fermer(serreId, TypeAlerte.CAPTEUR_DEFAILLANT, capteur, date);
        if (seuils.estHorsSeuils(serreId, capteur, valeur)) {
            ouvrir(serreId, TypeAlerte.SEUIL_DEPASSE, capteur, decrire(serreId, capteur, valeur), date);
        } else if (seuils.estRevenueNormale(serreId, capteur, valeur)) {
            fermer(serreId, TypeAlerte.SEUIL_DEPASSE, capteur, date);
        }
    }

    /** Traite un événement reçu par TCP. valeur peut être null. */
    public synchronized void traiterEvenement(String serreId, TypeEvenement type, String capteur, Double valeur,
                                              LocalDateTime date) {
        switch (type) {
            case DEPASSEMENT_SEUIL:
                ouvrir(serreId, TypeAlerte.SEUIL_DEPASSE, capteur, decrire(serreId, capteur, valeur), date);
                break;
            case RETOUR_NORMAL:
                fermerSiPlusRecent(serreId, TypeAlerte.SEUIL_DEPASSE, capteur, date);
                break;
            case CAPTEUR_DEFAILLANT:
                ouvrir(serreId, TypeAlerte.CAPTEUR_DEFAILLANT, capteur, "le capteur ne repond plus", date);
                break;
            case CAPTEUR_REPARE:
                fermerSiPlusRecent(serreId, TypeAlerte.CAPTEUR_DEFAILLANT, capteur, date);
                break;
            default:
                break; // IDENTIFICATION et EVENEMENT_CONFIGURE ne sont pas des alertes
        }
    }

    /** Appelée régulièrement par SurveillantAgents, avec l'heure du serveur. */
    public synchronized void signalerActivite(String serreId, boolean inactif, LocalDateTime date) {
        if (inactif) {
            ouvrir(serreId, TypeAlerte.AGENT_INACTIF, null, "l'agent n'envoie plus rien", date);
        } else {
            fermer(serreId, TypeAlerte.AGENT_INACTIF, null, date);
        }
    }

    private void ouvrir(String serreId, TypeAlerte type, String capteur, String message, LocalDateTime date) {
        if (trouverOuverte(serreId, type, capteur) == null) {
            Alerte alerte = new Alerte(++dernierNumero, serreId, type, capteur, message, date);
            toutes.put(alerte.getNumero(), alerte);
            ouvertes.put(cle(serreId, type, capteur), alerte);
            System.out.println("[ALERTE] ouverte  " + alerte);
        }
    }

    private void fermer(String serreId, TypeAlerte type, String capteur, LocalDateTime date) {
        Alerte ouverte = trouverOuverte(serreId, type, capteur);
        if (ouverte != null) {
            Alerte fermee = ouverte.fermer(date);
            toutes.put(fermee.getNumero(), fermee);
            ouvertes.remove(cle(serreId, type, capteur));
            System.out.println("[ALERTE] fermee   " + fermee);
        }
    }

    /**
     * Après une coupure, un ancien « retour à la normale » peut arriver en retard.
     * Il ne doit pas fermer une alerte qui a commencé après lui.
     */
    private void fermerSiPlusRecent(String serreId, TypeAlerte type, String capteur, LocalDateTime date) {
        Alerte ouverte = trouverOuverte(serreId, type, capteur);
        if (ouverte != null && !date.isBefore(ouverte.getDebut())) {
            fermer(serreId, type, capteur, date);
        }
    }

    private Alerte trouverOuverte(String serreId, TypeAlerte type, String capteur) {
        return ouvertes.get(cle(serreId, type, capteur));
    }

    private static String cle(String serreId, TypeAlerte type, String capteur) {
        return type + "/" + capteur + "/" + serreId;
    }

    private String decrire(String serreId, String capteur, Double valeur) {
        return String.format(Locale.US, "valeur %s, seuils %.1f a %.1f",
                valeur == null ? "inconnue" : String.format(Locale.US, "%.1f", valeur),
                seuils.min(serreId, capteur), seuils.max(serreId, capteur));
    }

    public synchronized StatutSerre statut(String serreId) {
        StatutSerre statut = StatutSerre.NORMAL;
        for (Alerte a : ouvertes.values()) {
            if (a.getSerreId().equals(serreId)) {
                if (a.getType() == TypeAlerte.AGENT_INACTIF) {
                    return StatutSerre.INACTIF;
                }
                statut = StatutSerre.ALERTE;
            }
        }
        return statut;
    }

    /** Renvoie une copie : l'appelant peut la parcourir pendant que d'autres threads ajoutent des alertes. */
    public synchronized List<Alerte> lister() {
        return new ArrayList<>(toutes.values());
    }
}
