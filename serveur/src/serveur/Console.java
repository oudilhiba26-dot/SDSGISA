package serveur;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;

/** Les commandes tapées dans la fenêtre du serveur, et l'affichage de leurs résultats. */
public class Console {
    private static final String AIDE = "Commandes : serres, alertes, historique SERRE_01, interventions, "
            + "creer SERRE_01 description, affecter 1 EQUIPE_1, prendre 1, cloturer 1, quitter";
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
            // Au plus 3 morceaux : la commande, son premier argument, puis tout le reste
            String[] mots = clavier.nextLine().trim().split("\\s+", 3);
            if (mots[0].equalsIgnoreCase("quitter")) {
                return true;
            }
            try {
                executer(mots[0].toLowerCase(), mots.length > 1 ? mots[1] : "", mots.length > 2 ? mots[2] : "");
            } catch (IllegalArgumentException | IllegalStateException | NoSuchElementException e) {
                System.out.println("Refuse : " + e.getMessage());
            }
        }
        return false;
    }

    private void executer(String commande, String argument, String reste) {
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
            case "creer":
                interventions.creer(argument, reste);
                break;
            case "affecter":
                interventions.affecter(numero(argument), reste);
                break;
            case "prendre":
                interventions.prendreEnCharge(numero(argument));
                break;
            case "cloturer":
                interventions.cloturer(numero(argument));
                break;
            default:
                System.out.println(AIDE);
        }
    }

    private static int numero(String texte) {
        try {
            return Integer.parseInt(texte);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("numero d'intervention attendu : " + texte);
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
