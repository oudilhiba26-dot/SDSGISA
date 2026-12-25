package serveur;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;
import serveur.commun.Alerte;
import serveur.commun.Intervention;
import serveur.commun.Mesure;
import serveur.stockage.Historique;
import serveur.traitement.EtatSerre;
import serveur.traitement.GestionnaireAlertes;
import serveur.traitement.GestionnaireInterventions;
import serveur.traitement.RegistreSerres;

/**
 * Les commandes tapées dans la fenêtre du serveur. Elles affichent seulement : pour agir sur une
 * intervention, il faut un compte, donc passer par l'API REST ou par RMI.
 */
public class Console {
    private static final String AIDE = "Commandes : serres, alertes, interventions, historique SERRE_01, quitter";
    private static final int MESURES_AFFICHEES = 10;

    private final RegistreSerres registre;
    private final GestionnaireAlertes alertes;
    private final GestionnaireInterventions interventions;
    private final Historique historique;

    public Console(RegistreSerres registre, GestionnaireAlertes alertes, GestionnaireInterventions interventions,
                   Historique historique) {
        this.registre = registre;
        this.alertes = alertes;
        this.interventions = interventions;
        this.historique = historique;
    }

    /** Renvoie true si l'utilisateur a tapé quitter, false si le clavier n'est pas disponible. */
    public boolean ecouter() {
        System.out.println(AIDE);
        Scanner clavier = new Scanner(System.in);
        while (clavier.hasNextLine()) {
            String[] mots = clavier.nextLine().trim().split("\\s+");
            if (mots[0].equalsIgnoreCase("quitter")) {
                return true;
            }
            executer(mots[0].toLowerCase(), mots.length > 1 ? mots[1] : "");
        }
        return false;
    }

    private void executer(String commande, String argument) {
        switch (commande) {
            case "":
                break;
            case "serres":
                afficherSerres();
                break;
            case "alertes":
                afficherAlertes();
                break;
            case "historique":
                afficherHistorique(argument);
                break;
            case "interventions":
                afficherInterventions();
                break;
            default:
                System.out.println(AIDE);
        }
    }

    private void afficherSerres() {
        List<EtatSerre> serres = registre.lister();
        System.out.println("--- " + serres.size() + " serre(s) connue(s) ---");
        for (EtatSerre serre : serres) {
            System.out.println(alertes.statut(serre.getId()) + " " + serre);
        }
    }

    private void afficherAlertes() {
        List<Alerte> liste = alertes.lister();
        System.out.println("--- " + liste.size() + " alerte(s) ---");
        for (Alerte alerte : liste) {
            System.out.println(alerte);
        }
    }

    private void afficherInterventions() {
        List<Intervention> liste = interventions.lister();
        System.out.println("--- " + liste.size() + " intervention(s), equipes libres : "
                + interventions.equipesLibres() + " ---");
        for (Intervention intervention : liste) {
            System.out.println(intervention);
        }
    }

    /** Affiche les dernières mesures d'une serre. */
    private void afficherHistorique(String serreId) {
        try {
            List<Mesure> mesures = new ArrayList<>();
            historique.parcourirMesures(serreId, null, null, mesures::add);
            int debut = Math.max(0, mesures.size() - MESURES_AFFICHEES);
            System.out.println("--- " + mesures.size() + " mesure(s) pour " + serreId
                    + ", les " + MESURES_AFFICHEES + " dernieres ---");
            for (Mesure m : mesures.subList(debut, mesures.size())) {
                System.out.println(m);
            }
        } catch (IOException e) {
            System.out.println("Historique illisible : " + e.getMessage());
        }
    }
}
