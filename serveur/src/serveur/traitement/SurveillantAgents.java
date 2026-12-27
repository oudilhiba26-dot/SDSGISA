package serveur.traitement;

import java.time.LocalDateTime;
import serveur.commun.Heure;
import serveur.commun.Serre;

/** THREAD DE SURVEILLANCE : toutes les secondes, il cherche les agents qui n'envoient plus rien. */
public class SurveillantAgents implements Runnable {
    private final RegistreSerres registre;
    private final GestionnaireAlertes alertes;
    private final int delaiSecondes;

    /** delaiSecondes : durée de silence après laquelle un agent est déclaré inactif. */
    public SurveillantAgents(RegistreSerres registre, GestionnaireAlertes alertes, int delaiSecondes) {
        this.registre = registre;
        this.alertes = alertes;
        this.delaiSecondes = delaiSecondes;
    }

    @Override
    public void run() {
        try {
            Thread.sleep(delaiSecondes * 1000L); // au démarrage, on laisse aux agents le temps d'envoyer un message
            while (true) {
                verifier();
                Thread.sleep(1000);
            }
        } catch (InterruptedException e) {
            System.out.println("[SURVEILLANCE] arretee");
        }
    }

    /** L'alerte sera fermée par RegistreSerres au prochain message de l'agent. */
    public void verifier() {
        LocalDateTime limite = Heure.maintenant().minusSeconds(delaiSecondes);
        for (Serre serre : registre.lister()) {
            if (serre.getDernierMessage() == null || serre.getDernierMessage().isBefore(limite)) {
                alertes.signalerInactif(serre.getId());
            }
        }
    }
}
