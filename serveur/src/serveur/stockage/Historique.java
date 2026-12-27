package serveur.stockage;

import java.io.File;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import serveur.commun.Alerte;
import serveur.commun.Csv;
import serveur.commun.EtatIntervention;
import serveur.commun.Evenement;
import serveur.commun.Filtre;
import serveur.commun.Heure;
import serveur.commun.Intervention;
import serveur.commun.Mesure;
import serveur.commun.Role;
import serveur.commun.Serre;
import serveur.commun.TypeAlerte;
import serveur.commun.TypeEvenement;

/** Enregistre tout dans des fichiers CSV, et les relit quand le serveur redémarre. */
public class Historique {
    private final FichierCsv serres;
    private final FichierCsv mesures;
    private final FichierCsv evenements;
    private final FichierCsv alertes;
    private final FichierCsv interventions;
    private final FichierCsv comptes;

    public Historique(String dossier) {
        new File(dossier).mkdirs();
        serres = new FichierCsv(new File(dossier, "serres.csv"), "serreId;nom;site;surface");
        mesures = new FichierCsv(new File(dossier, "mesures.csv"), Mesure.COLONNES);
        evenements = new FichierCsv(new File(dossier, "evenements.csv"), Evenement.COLONNES);
        alertes = new FichierCsv(new File(dossier, "alertes.csv"), Alerte.COLONNES);
        interventions = new FichierCsv(new File(dossier, "interventions.csv"), Intervention.COLONNES);
        comptes = new FichierCsv(new File(dossier, "comptes.csv"), Utilisateur.COLONNES);
    }

    // ---------- Écriture ----------

    public void enregistrerSerre(Serre s) {
        serres.ajouter(Csv.ligne(s.getId(), s.getNom(), s.getSite(), s.getSurface()));
    }

    public void enregistrerMesure(Mesure m) {
        mesures.ajouter(m.toCsv());
    }

    public void enregistrerEvenement(Evenement e) {
        evenements.ajouter(e.toCsv());
    }

    /** Une ligne quand l'alerte s'ouvre, puis une autre avec le même numéro quand elle se ferme. */
    public void enregistrerAlerte(Alerte a) {
        alertes.ajouter(a.toCsv());
    }

    /** Une ligne à chaque étape : le fichier garde tout le parcours de l'intervention. */
    public void enregistrerIntervention(Intervention i) {
        interventions.ajouter(i.toCsv());
    }

    public void enregistrerUtilisateur(Utilisateur u) {
        comptes.ajouter(u.toCsv());
    }

    // ---------- Lecture ----------

    public List<Serre> lireSerres() {
        List<Serre> liste = new ArrayList<>();
        for (String[] c : serres.lire()) {
            Serre serre = new Serre(c[0]);
            serre.identifier(c[1], c[2], Double.parseDouble(c[3]));
            liste.add(serre);
        }
        return liste;
    }

    /** serreId null : toutes les serres. Date null : pas de limite. */
    public List<Mesure> lireMesures(String serreId, LocalDateTime depuis, LocalDateTime jusqua) {
        Filtre filtre = new Filtre(serreId, depuis, jusqua);
        List<Mesure> liste = new ArrayList<>();
        for (String[] c : mesures.lire()) {
            LocalDateTime date = Heure.lire(c[1]);
            if (filtre.accepte(c[2], date)) {
                Map<String, Double> valeurs = new HashMap<>();
                valeurs.put("temperature", nombre(c[3]));
                valeurs.put("humiditeAir", nombre(c[4]));
                valeurs.put("humiditeSol", nombre(c[5]));
                liste.add(new Mesure(Heure.lire(c[0]), date, c[2], valeurs));
            }
        }
        return liste;
    }

    /** La période concerne la date de réception, pour ne pas manquer un événement arrivé en retard. */
    public List<Evenement> lireEvenements(String serreId, LocalDateTime depuis, LocalDateTime jusqua) {
        Filtre filtre = new Filtre(serreId, depuis, jusqua);
        List<Evenement> liste = new ArrayList<>();
        for (String[] c : evenements.lire()) {
            LocalDateTime reception = Heure.lire(c[0]);
            if (filtre.accepte(c[2], reception)) {
                liste.add(new Evenement(reception, Heure.lire(c[1]), c[2], TypeEvenement.valueOf(c[3]),
                        texte(c[4]), nombre(c[5]), c[6]));
            }
        }
        return liste;
    }

    /** Une alerte fermée apparaît deux fois : la dernière ligne est la bonne. */
    public List<Alerte> lireAlertes() {
        List<Alerte> liste = new ArrayList<>();
        for (String[] c : alertes.lire()) {
            liste.add(new Alerte(Integer.parseInt(c[0]), c[1], TypeAlerte.valueOf(c[2]), texte(c[3]), c[4],
                    Heure.lire(c[5]), date(c[6])));
        }
        return liste;
    }

    /** Une intervention apparaît une fois par étape : la dernière ligne est la bonne. */
    public List<Intervention> lireInterventions() {
        List<Intervention> liste = new ArrayList<>();
        for (String[] c : interventions.lire()) {
            liste.add(new Intervention(Integer.parseInt(c[0]), c[1], c[2], EtatIntervention.valueOf(c[3]),
                    texte(c[4]), Heure.lire(c[5]), Heure.lire(c[6])));
        }
        return liste;
    }

    public List<Utilisateur> lireUtilisateurs() {
        List<Utilisateur> liste = new ArrayList<>();
        for (String[] c : comptes.lire()) {
            liste.add(new Utilisateur(c[0], Role.valueOf(c[1]), c[2]));
        }
        return liste;
    }

    // Dans le fichier, une case vide veut dire null

    private static String texte(String contenu) {
        return contenu.isEmpty() ? null : contenu;
    }

    private static Double nombre(String contenu) {
        return contenu.isEmpty() ? null : Double.valueOf(contenu);
    }

    private static LocalDateTime date(String contenu) {
        return contenu.isEmpty() ? null : Heure.lire(contenu);
    }
}
