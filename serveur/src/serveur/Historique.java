package serveur;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/** Enregistre tout dans des fichiers CSV, et les relit quand le serveur redémarre. */
public class Historique {
    private static final DateTimeFormatter FORMAT_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final Path dossier;
    private final JournalCsv serres;
    private final JournalCsv mesures;
    private final JournalCsv evenements;
    private final JournalCsv alertes;
    private final JournalCsv interventions;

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
    }

    public void ouvrir() throws IOException {
        Files.createDirectories(dossier);
        serres.ouvrir();
        mesures.ouvrir();
        evenements.ouvrir();
        alertes.ouvrir();
        interventions.ouvrir();
    }

    public void fermer() {
        serres.fermer();
        mesures.fermer();
        evenements.fermer();
        alertes.fermer();
        interventions.fermer();
    }

    // ---------- Écriture ----------

    public void enregistrerSerre(String serreId, String nom, String site, double surface) {
        serres.ecrire(serreId, nom, site, surface);
    }

    public void enregistrerMesure(Mesure m) {
        List<Object> champs = new ArrayList<>(
                Arrays.asList(texte(m.getReception()), texte(m.getDate()), m.getSerreId()));
        for (String capteur : Seuils.CAPTEURS) {
            champs.add(m.valeur(capteur));
        }
        mesures.ecrire(champs.toArray());
    }

    public void enregistrerEvenement(LocalDateTime reception, Evenement e) {
        evenements.ecrire(texte(reception), texte(e.getDate()), e.getSerreId(), e.getType(),
                e.getCapteur(), e.getValeur(), e.getMessage());
    }

    /** Une alerte a une ligne à son ouverture, puis une deuxième, avec le même numéro, à sa fermeture. */
    public void enregistrerAlerte(Alerte a) {
        alertes.ecrire(a.getNumero(), a.getSerreId(), a.getType(), a.getCapteur(), a.getMessage(),
                texte(a.getDebut()), texte(a.getFin()));
    }

    /** Une ligne à chaque étape : le fichier garde tout le parcours de l'intervention. */
    public void enregistrerIntervention(Intervention i) {
        interventions.ecrire(i.getNumero(), i.getSerreId(), i.getDescription(), i.getEtat(), i.getEquipe(),
                texte(i.getCreation()), texte(i.getDernierChangement()));
    }

    // ---------- Lecture ----------

    /** Recrée les fiches des serres : la dernière ligne d'une serre est la bonne. */
    public void relireSerres(Consumer<String[]> action) throws IOException {
        serres.parcourir(action);
    }

    public void relireMesures(Consumer<Mesure> action) throws IOException {
        mesures.parcourir(c -> {
            Map<String, Double> valeurs = new HashMap<>();
            for (int i = 0; i < Seuils.CAPTEURS.size(); i++) {
                valeurs.put(Seuils.CAPTEURS.get(i), nombre(c[3 + i])); // après reception, date et serreId
            }
            action.accept(new Mesure(LocalDateTime.parse(c[0]), LocalDateTime.parse(c[1]), c[2], valeurs));
        });
    }

    public void relireEvenements(Consumer<Evenement> action) throws IOException {
        evenements.parcourir(c -> action.accept(new Evenement(LocalDateTime.parse(c[1]), c[2],
                TypeEvenement.valueOf(c[3]), vide(c[4]), nombre(c[5]), c[6])));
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

    /** Les mesures d'une serre entre deux dates (incluses), dans l'ordre de réception. */
    public List<Mesure> chercherMesures(String serreId, LocalDateTime depuis, LocalDateTime jusqua)
            throws IOException {
        List<Mesure> resultat = new ArrayList<>();
        relireMesures(m -> {
            if (m.getSerreId().equals(serreId) && !m.getDate().isBefore(depuis) && !m.getDate().isAfter(jusqua)) {
                resultat.add(m);
            }
        });
        return resultat;
    }

    private static String texte(LocalDateTime date) {
        return date == null ? null : date.format(FORMAT_DATE);
    }

    private static Double nombre(String texte) {
        return texte.isEmpty() ? null : Double.valueOf(texte);
    }

    private static String vide(String texte) {
        return texte.isEmpty() ? null : texte;
    }
}
