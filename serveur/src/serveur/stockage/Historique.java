package serveur.stockage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import serveur.commun.Alerte;
import serveur.commun.EtatIntervention;
import serveur.commun.Evenement;
import serveur.commun.Exportable;
import serveur.commun.Heure;
import serveur.commun.Intervention;
import serveur.commun.Mesure;
import serveur.commun.Role;
import serveur.commun.TypeAlerte;
import serveur.commun.TypeEvenement;
import serveur.commun.TypeExport;

/** Enregistre tout dans des fichiers CSV, et les relit quand le serveur redémarre. */
public class Historique {
    private final Path dossier;
    private final JournalCsv serres;
    private final JournalCsv mesures;
    private final JournalCsv evenements;
    private final JournalCsv alertes;
    private final JournalCsv interventions;
    private final JournalCsv utilisateurs;
    private final List<JournalCsv> tous;

    public Historique(Path dossier) {
        this.dossier = dossier;
        serres = new JournalCsv(dossier.resolve("serres.csv"), "serreId", "nom", "site", "surface");
        mesures = new JournalCsv(dossier.resolve("mesures.csv"),
                "reception", "date", "serreId", "temperature", "humiditeAir", "humiditeSol");
        evenements = new JournalCsv(dossier.resolve("evenements.csv"),
                "reception", "date", "serreId", "type", "capteur", "valeur", "message");
        alertes = new JournalCsv(dossier.resolve("alertes.csv"),
                "numero", "serreId", "type", "capteur", "message", "debut", "fin");
        interventions = new JournalCsv(dossier.resolve("interventions.csv"),
                "numero", "serreId", "description", "etat", "equipe", "creation", "dernierChangement");
        utilisateurs = new JournalCsv(dossier.resolve("utilisateurs.csv"), "nom", "role", "sel", "empreinte");
        tous = Arrays.asList(serres, mesures, evenements, alertes, interventions, utilisateurs);
    }

    public void ouvrir() throws IOException {
        Files.createDirectories(dossier);
        for (JournalCsv journal : tous) {
            journal.ouvrir();
        }
    }

    public void fermer() {
        tous.forEach(JournalCsv::fermer);
    }

    // ---------- Écriture ----------

    public void enregistrerSerre(String serreId, String nom, String site, double surface) {
        serres.ecrire(serreId, nom, site, surface);
    }

    public void enregistrerMesure(Mesure m) {
        mesures.ecrire(valeurs(m));
    }

    public void enregistrerEvenement(Evenement e) {
        evenements.ecrire(valeurs(e));
    }

    /** Une alerte a une ligne à son ouverture, puis une deuxième, avec le même numéro, à sa fermeture. */
    public void enregistrerAlerte(Alerte a) {
        alertes.ecrire(valeurs(a));
    }

    /** Une ligne à chaque étape : le fichier garde tout le parcours de l'intervention. */
    public void enregistrerIntervention(Intervention i) {
        interventions.ecrire(valeurs(i));
    }

    public void enregistrerUtilisateur(Utilisateur u) {
        utilisateurs.ecrire(u.getNom(), u.getRole(), u.getSel(), u.getEmpreinte());
    }

    private static Object[] valeurs(Exportable objet) {
        return objet.champs().values().toArray();
    }

    /** Le contenu d'un fichier CSV à exporter, avec les mêmes colonnes que les fichiers de l'historique. */
    public String exporter(TypeExport type, List<? extends Exportable> objets) {
        StringBuilder csv = new StringBuilder(journal(type).entete());
        objets.forEach(objet -> csv.append(JournalCsv.ligne(valeurs(objet))));
        return csv.toString();
    }

    private JournalCsv journal(TypeExport type) {
        switch (type) {
            case ALERTES:
                return alertes;
            case INTERVENTIONS:
                return interventions;
            default:
                return mesures;
        }
    }

    // ---------- Lecture ----------

    /** Recrée les fiches des serres : la dernière ligne d'une serre est la bonne. */
    public void relireSerres(Consumer<String[]> action) throws IOException {
        serres.parcourir(action);
    }

    public void relireMesures(Consumer<Mesure> action) throws IOException {
        parcourirMesures(null, null, null, action);
    }

    /** Donne à l'action les mesures d'une serre (null = toutes) entre deux dates incluses (null = sans limite). */
    public void parcourirMesures(String serreId, LocalDateTime depuis, LocalDateTime jusqua,
                                 Consumer<Mesure> action) throws IOException {
        mesures.parcourir(c -> {
            if (serreId != null && !c[2].equals(serreId)) {
                return;
            }
            LocalDateTime date = LocalDateTime.parse(c[1]);
            if (!Heure.estEntre(date, depuis, jusqua)) {
                return;
            }
            Map<String, Double> valeurs = new HashMap<>();
            for (int i = 0; i < Mesure.CAPTEURS.size(); i++) {
                valeurs.put(Mesure.CAPTEURS.get(i), nombre(c[3 + i])); // après reception, date et serreId
            }
            action.accept(new Mesure(LocalDateTime.parse(c[0]), date, c[2], valeurs));
        });
    }

    /**
     * Comme parcourirMesures, mais les dates sont celles de la RÉCEPTION : un événement retardé
     * par une coupure n'est pas oublié par une interface qui demande seulement les nouveaux.
     */
    public void parcourirEvenements(String serreId, LocalDateTime depuis, LocalDateTime jusqua,
                                    Consumer<Evenement> action) throws IOException {
        evenements.parcourir(c -> {
            LocalDateTime reception = LocalDateTime.parse(c[0]);
            if ((serreId == null || c[2].equals(serreId)) && Heure.estEntre(reception, depuis, jusqua)) {
                action.accept(new Evenement(reception, LocalDateTime.parse(c[1]), c[2],
                        TypeEvenement.valueOf(c[3]), vide(c[4]), nombre(c[5]), c[6]));
            }
        });
    }

    /** Renvoie chaque alerte une seule fois, dans son dernier état. */
    public Collection<Alerte> relireAlertes() throws IOException {
        Map<Integer, Alerte> parNumero = new TreeMap<>();
        alertes.parcourir(c -> {
            Alerte a = new Alerte(Integer.parseInt(c[0]), c[1], TypeAlerte.valueOf(c[2]), vide(c[3]), c[4],
                    LocalDateTime.parse(c[5]));
            parNumero.put(a.getNumero(), c[6].isEmpty() ? a : a.fermer(LocalDateTime.parse(c[6])));
        });
        return parNumero.values();
    }

    /** Renvoie chaque intervention une seule fois, dans son dernier état. */
    public Collection<Intervention> relireInterventions() throws IOException {
        Map<Integer, Intervention> parNumero = new TreeMap<>();
        interventions.parcourir(c -> {
            int numero = Integer.parseInt(c[0]);
            parNumero.put(numero, new Intervention(numero, c[1], c[2], EtatIntervention.valueOf(c[3]), vide(c[4]),
                    LocalDateTime.parse(c[5]), LocalDateTime.parse(c[6])));
        });
        return parNumero.values();
    }

    /** Dans l'ordre : la dernière ligne d'un compte est la bonne. */
    public void relireUtilisateurs(Consumer<Utilisateur> action) throws IOException {
        utilisateurs.parcourir(c -> action.accept(new Utilisateur(c[0], Role.valueOf(c[1]), c[2], c[3])));
    }

    private static Double nombre(String texte) {
        return texte.isEmpty() ? null : Double.valueOf(texte);
    }

    private static String vide(String texte) {
        return texte.isEmpty() ? null : texte;
    }
}
