package agent;

/** THREAD 4 : déclenche les incidents prévus dans le fichier de configuration (0 = désactivé). */
public class IncidentsProgrammes implements Runnable {
    private final Serre serre;
    private final int panne;
    private final String capteur;
    private final int coupure;
    private final int dureeCoupure;
    private final int evenement;
    private final String message;

    /** Lit et vérifie tous les réglages avant le démarrage des threads. */
    public IncidentsProgrammes(Serre serre, ConfigAgent config) {
        this.serre = serre;
        panne = config.secondesFacultatives("panne.apresSecondes");
        capteur = panne > 0 ? config.texte("panne.capteur") : "";
        coupure = config.secondesFacultatives("coupure.apresSecondes");
        dureeCoupure = coupure > 0 ? config.entier("coupure.dureeSecondes", 1, ConfigAgent.SECONDES_MAX) : 0;
        evenement = config.secondesFacultatives("evenement.apresSecondes");
        message = evenement > 0 ? config.texte("evenement.message") : "";
    }

    @Override
    public void run() {
        int derniere = Math.max(panne, Math.max(coupure, evenement));
        try {
            for (int seconde = 1; seconde <= derniere; seconde++) {
                Thread.sleep(1000);
                if (seconde == panne) {
                    serre.changerPanne(capteur, true);
                }
                if (seconde == coupure) {
                    serre.couperReseau(dureeCoupure);
                }
                if (seconde == evenement) {
                    serre.publier(TypeEvenement.EVENEMENT_CONFIGURE, null, message);
                }
            }
        } catch (InterruptedException e) {
            // arrêt demandé
        }
    }
}
