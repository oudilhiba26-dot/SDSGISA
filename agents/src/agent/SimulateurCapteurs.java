package agent;

/** THREAD 1 : fait évoluer les capteurs et détecte les dépassements de seuil. */
public class SimulateurCapteurs implements Runnable {
    private final Serre serre;
    private final int periodeMs;

    public SimulateurCapteurs(Serre serre, int periodeMs) {
        this.serre = serre;
        this.periodeMs = periodeMs;
    }

    @Override
    public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                for (Capteur capteur : serre.capteurs()) {
                    capteur.evoluer();
                    TypeEvenement type = capteur.verifierSeuils();
                    if (type == TypeEvenement.DEPASSEMENT_SEUIL) {
                        serre.publier(type, capteur, "Valeur hors des seuils");
                    } else if (type == TypeEvenement.RETOUR_NORMAL) {
                        serre.publier(type, capteur, "Valeur revenue a la normale");
                    }
                }
                Thread.sleep(periodeMs);
            }
        } catch (InterruptedException e) {
            // interrupt() a été appelé pendant le sleep : le thread se termine proprement
        }
    }
}
