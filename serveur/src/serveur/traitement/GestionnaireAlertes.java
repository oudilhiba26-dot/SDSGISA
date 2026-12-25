package serveur.traitement;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import serveur.commun.Alerte;
import serveur.commun.Evenement;
import serveur.commun.Mesure;
import serveur.commun.StatutSerre;
import serveur.commun.TypeAlerte;
import serveur.stockage.Historique;

/**
 * Ouvre et ferme les alertes. Règle : une seule alerte ouverte par serre, type et capteur.
 *
 * Le même dépassement est vu deux fois : dans la mesure UDP et dans l'événement TCP.
 * Les méthodes sont synchronized pour que « vérifier qu'elle n'existe pas » et
 * « la créer » forment une seule opération, sinon on aurait deux alertes.
 */
public class GestionnaireAlertes {
    private final Seuils seuils;
    private final Historique historique;

    /** Toutes les alertes, par numéro. Une alerte fermée remplace sa version ouverte. */
    private final Map<Integer, Alerte> toutes = new TreeMap<>();
    /** Les alertes ouvertes seulement, pour les retrouver sans parcourir tout l'historique. */
    private final Map<String, Alerte> ouvertes = new HashMap<>();
    private int dernierNumero = 0;

    public GestionnaireAlertes(Seuils seuils, Historique historique) {
        this.seuils = seuils;
        this.historique = historique;
    }

    /** Retrouve les alertes d'avant l'arrêt du serveur. La numérotation continue. */
    public synchronized void charger() throws IOException {
        for (Alerte a : historique.relireAlertes()) {
            toutes.put(a.getNumero(), a);
            if (a.estOuverte()) {
                ouvertes.put(cle(a.getSerreId(), a.getType(), a.getCapteur()), a);
            }
            dernierNumero = Math.max(dernierNumero, a.getNumero());
        }
    }

    /** Vérifie les trois capteurs d'une mesure reçue par UDP. */
    public synchronized void verifierMesure(Mesure m) {
        for (String capteur : Mesure.CAPTEURS) {
            verifierValeur(m.getSerreId(), capteur, m.valeur(capteur), m.getDate());
        }
    }

    /** valeur est null si le capteur est en panne. */
    private void verifierValeur(String serreId, String capteur, Double valeur, LocalDateTime date) {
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

    /** Traite un événement reçu par TCP. */
    public synchronized void traiterEvenement(Evenement e) {
        String serreId = e.getSerreId();
        String capteur = e.getCapteur();
        LocalDateTime date = e.getDate();
        switch (e.getType()) {
            case DEPASSEMENT_SEUIL:
                if (depasseVraiment(serreId, capteur, e.getValeur())) {
                    ouvrir(serreId, TypeAlerte.SEUIL_DEPASSE, capteur, decrire(serreId, capteur, e.getValeur()), date);
                }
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

    /**
     * Les seuils du serveur font foi : si l'agent a d'autres seuils, son événement reste
     * dans l'historique mais n'ouvre pas de fausse alerte.
     */
    private boolean depasseVraiment(String serreId, String capteur, Double valeur) {
        return valeur != null && Mesure.estPossible(capteur, valeur) && seuils.estHorsSeuils(serreId, capteur, valeur);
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
            historique.enregistrerAlerte(alerte);
            System.out.println("[ALERTE] ouverte  " + alerte);
        }
    }

    private void fermer(String serreId, TypeAlerte type, String capteur, LocalDateTime date) {
        Alerte ouverte = trouverOuverte(serreId, type, capteur);
        if (ouverte != null) {
            Alerte fermee = ouverte.fermer(date);
            toutes.put(fermee.getNumero(), fermee);
            ouvertes.remove(cle(serreId, type, capteur));
            historique.enregistrerAlerte(fermee);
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

    private String decrire(String serreId, String capteur, double valeur) {
        return String.format(Locale.US, "valeur %.1f, seuils %.1f a %.1f", valeur,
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
