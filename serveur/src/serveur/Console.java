package serveur;

import java.util.List;
import java.util.Scanner;
import serveur.traitement.GestionnaireAlertes;
import serveur.traitement.GestionnaireInterventions;
import serveur.traitement.RegistreSerres;

/** Les commandes tapées dans la fenêtre du serveur. */
public class Console {
    private final RegistreSerres registre;
    private final GestionnaireAlertes alertes;
    private final GestionnaireInterventions interventions;

    public Console(RegistreSerres registre, GestionnaireAlertes alertes, GestionnaireInterventions interventions) {
        this.registre = registre;
        this.alertes = alertes;
        this.interventions = interventions;
    }

    public void ecouter() {
        String aide = "Commandes : serres, alertes, interventions, quitter";
        System.out.println(aide);
        Scanner clavier = new Scanner(System.in);
        while (clavier.hasNextLine()) {
            switch (clavier.nextLine().trim().toLowerCase()) {
                case "serres":
                    afficher("serre(s)", registre.lister());
                    break;
                case "alertes":
                    afficher("alerte(s)", alertes.lister());
                    break;
                case "interventions":
                    afficher("intervention(s)", interventions.lister());
                    System.out.println("Equipes libres : " + interventions.equipesLibres());
                    break;
                case "quitter":
                    System.exit(0); // arrête tous les threads ; tout est déjà enregistré dans les fichiers
                    break;
                default:
                    System.out.println(aide);
            }
        }
    }

    private static void afficher(String titre, List<?> liste) {
        System.out.println("--- " + liste.size() + " " + titre + " ---");
        for (Object element : liste) {
            System.out.println(element);
        }
    }
}
