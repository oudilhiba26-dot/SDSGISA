package test;

import static test.OutilsTest.verifier;

import java.util.ArrayList;
import java.util.List;
import serveur.commun.EtatIntervention;
import serveur.traitement.GestionnaireInterventions;

/** Teste les étapes d'une intervention et l'affectation simultanée d'une même équipe. */
public class TestInterventions {
    private static GestionnaireInterventions interventions;

    public static void main(String[] args) throws Exception {
        String dossier = OutilsTest.nouveauDossier();
        demarrer(dossier);
        etapes();
        demarrer(dossier);
        verifier("apres un redemarrage : EQUIPE_1 est toujours occupee",
                interventions.equipesLibres().equals(List.of("EQUIPE_2")));

        boolean toujoursUn = true;
        for (int essai = 0; essai < 50; essai++) {
            demarrer(OutilsTest.nouveauDossier());
            if (demanderMemeEquipe(20) != 1) {
                toujoursUn = false;
            }
        }
        verifier("20 responsables veulent la meme equipe : un seul accepte (50 essais)", toujoursUn);
        OutilsTest.terminer();
    }

    private static void demarrer(String dossier) throws Exception {
        ServeurDeTest serveur = new ServeurDeTest(dossier);
        serveur.evenement(OutilsTest.identification("S1"));
        interventions = serveur.interventions;
    }

    private static void etapes() {
        int n1 = interventions.creer("S1", "Verifier le chauffage").getNumero();
        int n2 = interventions.creer("S1", "Changer un capteur").getNumero();
        verifier("impossible de cloturer avant l'affectation", etat(n1) == EtatIntervention.CREEE && clotureRefusee(n1));
        interventions.affecter(n1, "EQUIPE_1");
        verifier("affectation : l'equipe n'est plus libre", interventions.equipesLibres().equals(List.of("EQUIPE_2")));
        verifier("la meme equipe est refusee pour une autre intervention", affectationRefusee(n2));
        interventions.prendreEnCharge(n1);
        verifier("prise en charge", etat(n1) == EtatIntervention.EN_COURS);
        interventions.cloturer(n1);
        verifier("cloture : l'equipe est de nouveau libre",
                etat(n1) == EtatIntervention.CLOTUREE && interventions.equipesLibres().size() == 2);
        interventions.affecter(n2, "EQUIPE_1");
        verifier("elle peut etre affectee ailleurs", etat(n2) == EtatIntervention.AFFECTEE);
    }

    /** Chaque responsable a son intervention, mais tous veulent EQUIPE_1. Renvoie le nombre d'acceptés. */
    private static int demanderMemeEquipe(int nombre) throws InterruptedException {
        List<ResponsableDeTest> responsables = new ArrayList<>();
        for (int i = 0; i < nombre; i++) {
            int numero = interventions.creer("S1", "Test " + i).getNumero();
            responsables.add(new ResponsableDeTest(interventions, numero, "EQUIPE_1"));
        }
        for (ResponsableDeTest responsable : responsables) {
            responsable.start();
        }
        int acceptes = 0;
        for (ResponsableDeTest responsable : responsables) {
            responsable.join();
            if (responsable.estAccepte()) {
                acceptes++;
            }
        }
        return acceptes;
    }

    private static EtatIntervention etat(int numero) {
        return interventions.lister().get(numero - 1).getEtat();
    }

    private static boolean clotureRefusee(int numero) {
        try {
            interventions.cloturer(numero);
            return false;
        } catch (IllegalStateException e) {
            return true;
        }
    }

    private static boolean affectationRefusee(int numero) {
        try {
            interventions.affecter(numero, "EQUIPE_1");
            return false;
        } catch (IllegalStateException e) {
            return true;
        }
    }
}
