package test;

import serveur.traitement.GestionnaireInterventions;

/** Un responsable qui affecte une équipe à une intervention, dans son propre thread. */
public class ResponsableDeTest extends Thread {
    private final GestionnaireInterventions interventions;
    private final int numero;
    private final String equipe;
    private boolean accepte = false;

    public ResponsableDeTest(GestionnaireInterventions interventions, int numero, String equipe) {
        this.interventions = interventions;
        this.numero = numero;
        this.equipe = equipe;
    }

    @Override
    public void run() {
        try {
            interventions.affecter(numero, equipe);
            accepte = true;
        } catch (IllegalStateException e) {
            accepte = false; // l'équipe est déjà occupée
        }
    }

    /** À lire après join(). */
    public boolean estAccepte() {
        return accepte;
    }
}
