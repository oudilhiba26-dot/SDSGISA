package serveur.traitement;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import serveur.ConfigServeur;
import serveur.commun.Alerte;
import serveur.commun.Heure;
import serveur.commun.Mesure;
import serveur.commun.StatutSerre;
import serveur.commun.TypeAlerte;
import serveur.stockage.Historique;

/**
 * Ouvre et ferme les alertes. Règle : une seule alerte ouverte par serre, type et capteur.
 *
 * Plusieurs threads l'utilisent. Les méthodes sont synchronized pour que « vérifier que l'alerte
 * n'existe pas » et « la créer » forment une seule opération, sinon on aurait deux alertes.
 */
public class GestionnaireAlertes {
    private final ConfigServeur config;
    private final Historique historique;
    private final Map<Integer, Alerte> alertes = new TreeMap<>(); // par numéro
    private int dernierNumero = 0;

    /** Relit l'historique, pour retrouver les alertes d'avant l'arrêt du serveur. */
    public GestionnaireAlertes(ConfigServeur config, Historique historique) {
        this.config = config;
        this.historique = historique;
        for (Alerte a : historique.lireAlertes()) {
            alertes.put(a.getNumero(), a);
            dernierNumero = Math.max(dernierNumero, a.getNumero());
        }
    }

    public synchronized void verifierMesure(Mesure m) {
        for (String capteur : Mesure.CAPTEURS) {
            verifierValeur(m.getSerreId(), capteur, m.getValeur(capteur), m.getDate());
        }
    }

    /** Ouvre ou ferme les alertes d'un capteur selon sa valeur. null veut dire que le capteur est en panne. */
    public synchronized void verifierValeur(String serreId, String capteur, Double valeur, LocalDateTime date) {
        if (valeur == null) {
            ouvrir(serreId, TypeAlerte.CAPTEUR_DEFAILLANT, capteur, "le capteur ne repond plus", date);
            return;
        }
        fermer(serreId, TypeAlerte.CAPTEUR_DEFAILLANT, capteur, date);

        double min = config.seuil(serreId, capteur, "min");
        double max = config.seuil(serreId, capteur, "max");
        double marge = config.decimal("seuil.margeRetour");
        if (valeur < min || valeur > max) {
            ouvrir(serreId, TypeAlerte.SEUIL_DEPASSE, capteur,
                    "valeur " + valeur + ", seuils " + min + " a " + max, date);
        } else if (valeur >= min + marge && valeur <= max - marge) {
            // La marge évite d'ouvrir et de fermer sans arrêt une alerte quand la valeur reste proche du seuil
            fermer(serreId, TypeAlerte.SEUIL_DEPASSE, capteur, date);
        }
    }

    public synchronized void signalerInactif(String serreId) {
        ouvrir(serreId, TypeAlerte.AGENT_INACTIF, null, "l'agent n'envoie plus rien", Heure.maintenant());
    }

    public synchronized void signalerActif(String serreId, LocalDateTime date) {
        fermer(serreId, TypeAlerte.AGENT_INACTIF, null, date);
    }

    private void ouvrir(String serreId, TypeAlerte type, String capteur, String message, LocalDateTime date) {
        if (trouverOuverte(serreId, type, capteur) == null) {
            dernierNumero++;
            enregistrer(new Alerte(dernierNumero, serreId, type, capteur, message, date, null));
        }
    }

    /** Un ancien événement, arrivé en retard, ne doit pas fermer une alerte plus récente que lui. */
    private void fermer(String serreId, TypeAlerte type, String capteur, LocalDateTime date) {
        Alerte ouverte = trouverOuverte(serreId, type, capteur);
        if (ouverte != null && !date.isBefore(ouverte.getDebut())) {
            enregistrer(ouverte.fermer(date));
        }
    }

    private void enregistrer(Alerte a) {
        alertes.put(a.getNumero(), a);
        historique.enregistrerAlerte(a);
        System.out.println("[ALERTE] " + a);
    }

    private Alerte trouverOuverte(String serreId, TypeAlerte type, String capteur) {
        for (Alerte a : alertes.values()) {
            // Objects.equals accepte null : une alerte d'inactivité n'a pas de capteur
            if (a.estOuverte() && a.getSerreId().equals(serreId) && a.getType() == type
                    && Objects.equals(a.getCapteur(), capteur)) {
                return a;
            }
        }
        return null;
    }

    public synchronized StatutSerre calculerStatut(String serreId) {
        StatutSerre statut = StatutSerre.NORMAL;
        for (Alerte a : alertes.values()) {
            if (a.estOuverte() && a.getSerreId().equals(serreId)) {
                if (a.getType() == TypeAlerte.AGENT_INACTIF) {
                    return StatutSerre.INACTIF;
                }
                statut = StatutSerre.ALERTE;
            }
        }
        return statut;
    }

    /** Renvoie une copie de la liste : l'appelant peut la parcourir pendant que d'autres threads la modifient. */
    public synchronized List<Alerte> lister() {
        return new ArrayList<>(alertes.values());
    }
}
