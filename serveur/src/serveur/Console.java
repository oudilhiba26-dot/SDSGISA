package serveur;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Scanner;

/** Les commandes tapées dans la fenêtre du serveur, et l'affichage de leurs résultats. */
public class Console {
    private static final String AIDE = "Commandes : serres, alertes, historique SERRE_01, quitter";
    private static final int MESURES_AFFICHEES = 10;

    private final RegistreSerres registre;
    private final GestionnaireAlertes alertes;
    private final Historique historique;

    public Console(RegistreSerres registre, GestionnaireAlertes alertes, Historique historique) {
        this.registre = registre;
        this.alertes = alertes;
        this.historique = historique;
    }

    /** Renvoie true si l'utilisateur a tapé quitter, false si le clavier n'est pas disponible. */
    public boolean ecouter() {
        System.out.println(AIDE);
        Scanner clavier = new Scanner(System.in);
        while (clavier.hasNextLine()) {
            String[] mots = clavier.nextLine().trim().split("\\s+");
            switch (mots[0].toLowerCase()) {
                case "":
                    break;
                case "serres":
                    afficherSerres();
                    break;
                case "alertes":
                    afficherAlertes();
                    break;
                case "historique":
                    afficherHistorique(mots.length > 1 ? mots[1] : "");
                    break;
                case "quitter":
                    return true;
                default:
                    System.out.println(AIDE);
            }
        }
        return false;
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

    /** Affiche les dernières mesures d'une serre. */
    private void afficherHistorique(String serreId) {
        try {
            List<Mesure> mesures = historique.chercherMesures(serreId, LocalDateTime.MIN, LocalDateTime.MAX);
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
