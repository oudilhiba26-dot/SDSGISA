package serveur.traitement;

import java.time.LocalDateTime;

/**
 * THREAD DE SURVEILLANCE : lancé à intervalle régulier par une minuterie,
 * il repère les agents silencieux et ceux qui sont revenus.
 */
public class SurveillantAgents implements Runnable {
    private final RegistreSerres registre;
    private final GestionnaireAlertes alertes;
    private final int delaiMs;

    public SurveillantAgents(RegistreSerres registre, GestionnaireAlertes alertes, int delaiMs) {
        this.registre = registre;
        this.alertes = alertes;
        this.delaiMs = delaiMs;
    }

    @Override
    public void run() {
        try {
            for (EtatSerre serre : registre.lister()) {
                boolean inactif = serre.silenceMs() > delaiMs;
                // Après un redémarrage, on attend un vrai message avant de déclarer l'agent actif
                if (inactif || serre.estVueDepuisDemarrage()) {
                    alertes.signalerActivite(serre.getId(), inactif, LocalDateTime.now());
                }
            }
        } catch (RuntimeException e) {
            // Sans ce catch, la minuterie arrêterait la surveillance à la première erreur
            System.out.println("[SURVEILLANCE] erreur : " + e);
        }
    }
}
