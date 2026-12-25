package test;

import static test.OutilsTest.date;
import static test.OutilsTest.evenement;
import static test.OutilsTest.identification;
import static test.OutilsTest.terminer;
import static test.OutilsTest.verifier;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import serveur.commun.Alerte;
import serveur.commun.Mesure;
import serveur.commun.StatutSerre;
import serveur.stockage.JournalCsv;
import serveur.traitement.GestionnaireAlertes;
import serveur.traitement.RegistreSerres;
import serveur.traitement.SurveillantAgents;

/** Teste l'enregistrement dans les fichiers et la relecture après un redémarrage du serveur. */
public class TestHistorique {
    private static Path dossier;
    private static ServeurDeTest serveur;
    private static GestionnaireAlertes alertes;
    private static RegistreSerres registre;

    public static void main(String[] args) throws Exception {
        textesSpeciaux();
        ecrituresSimultanees();
        redemarrage();
        agentInactifApresRedemarrage();
        ligneIncomplete();
        fichierMalEncode();
        terminer();
    }

    private static void textesSpeciaux() throws IOException {
        JournalCsv journal = nouveauJournal();
        journal.ecrire("a;b", "dit \"oui\"");
        journal.ecrire(null, "deux\nlignes é");
        List<String[]> lignes = lire(journal);
        verifier("point-virgule et guillemets relus correctement",
                lignes.get(0)[0].equals("a;b") && lignes.get(0)[1].equals("dit \"oui\""));
        verifier("case vide, accent et retour a la ligne",
                lignes.size() == 2 && lignes.get(1)[0].isEmpty() && lignes.get(1)[1].equals("deux lignes é"));
    }

    /** 10 threads écrivent 300 lignes chacun dans le même fichier. */
    private static void ecrituresSimultanees() throws Exception {
        JournalCsv journal = nouveauJournal();
        List<Thread> threads = new ArrayList<>();
        for (int t = 0; t < 10; t++) {
            String nom = "thread" + t;
            Thread thread = new Thread(() -> {
                for (int i = 0; i < 300; i++) {
                    journal.ecrire(nom, nom + "-" + i);
                }
            });
            threads.add(thread);
            thread.start();
        }
        for (Thread thread : threads) {
            thread.join();
        }
        List<String[]> lignes = lire(journal);
        verifier("3000 lignes ecrites par 10 threads, aucune melangee", lignes.size() == 3000
                && lignes.stream().allMatch(l -> l[1].startsWith(l[0] + "-")));
    }

    private static void redemarrage() throws IOException {
        dossier = ServeurDeTest.nouveauDossier();
        demarrerServeur();
        serveur.evenement(identification("S1", "Serre; A"));
        mesure("24.0", 0);
        mesure("36.0", 5);
        mesure("30.0", 10);
        mesure("37.0", 15);
        mesure("null", 20);
        String depassement = evenement("S1", "DEPASSEMENT_SEUIL", "36.0", 5);
        serveur.evenement(depassement);
        List<Alerte> avant = alertes.lister();

        demarrerServeur(); // sans fermer proprement : comme un arrêt brutal
        verifier("serre et derniere valeur retrouvees", "Serre; A".equals(registre.trouver("S1").getNom())
                && registre.trouver("S1").dernieresValeurs().get("temperature") == 37.0
                && registre.trouver("S1").toString().contains("(panne)"));
        verifier("alertes retrouvees a l'identique", avant.size() == 3 && avant.toString().equals(alertes.lister().toString()));
        verifier("evenement renvoye apres le redemarrage : doublon reconnu",
                !serveur.evenement(depassement));
        mesure("24.0", 25);
        mesure("36.0", 30);
        List<Alerte> apres = alertes.lister();
        verifier("les alertes ouvertes sont fermees, la numerotation continue", apres.size() == 4
                && !apres.get(1).estOuverte() && !apres.get(2).estOuverte() && apres.get(3).getNumero() == 4);
        verifier("recherche par serre et par periode",
                nombreMesures("S1", date(5), date(15)) == 3
                        && nombreMesures("S2", null, null) == 0);
    }

    private static void agentInactifApresRedemarrage() throws Exception {
        dossier = ServeurDeTest.nouveauDossier();
        demarrerServeur();
        mesure("24.0", 0);
        Thread.sleep(150);
        new SurveillantAgents(registre, alertes, 100).run();
        demarrerServeur();
        SurveillantAgents surveillant = new SurveillantAgents(registre, alertes, 60000);
        surveillant.run();
        verifier("agent deja inactif : il le reste apres le redemarrage", alertes.statut("S1") == StatutSerre.INACTIF);
        mesure("24.0", 5);
        surveillant.run();
        verifier("il redevient actif a son premier message", alertes.statut("S1") == StatutSerre.NORMAL
                && alertes.lister().size() == 1);
    }

    private static void ligneIncomplete() throws IOException {
        dossier = ServeurDeTest.nouveauDossier();
        demarrerServeur();
        mesure("24.0", 0);
        Path fichier = dossier.resolve("mesures.csv");
        Files.write(fichier, "ligne abimee\n2026-12-25T10:3".getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
        demarrerServeur();
        mesure("25.0", 5);
        verifier("ligne coupee ou abimee : ignoree, le reste est conserve",
                nombreMesures("S1", null, null) == 2);
    }

    /** Comme un fichier modifié avec Excel puis enregistré sans choisir UTF-8. */
    private static void fichierMalEncode() throws IOException {
        dossier = ServeurDeTest.nouveauDossier();
        demarrerServeur();
        serveur.evenement(identification("S1", "Serre é"));
        Path fichier = dossier.resolve("serres.csv");
        String contenu = new String(Files.readAllBytes(fichier), StandardCharsets.UTF_8);
        byte[] malEncode = contenu.getBytes(StandardCharsets.ISO_8859_1);
        Files.write(fichier, malEncode);
        String erreur = "";
        try {
            demarrerServeur();
        } catch (UncheckedIOException e) {
            erreur = e.getMessage();
        }
        verifier("fichier mal encode : l'erreur nomme le fichier, qui n'est pas modifie",
                erreur.contains("serres.csv") && Arrays.equals(malEncode, Files.readAllBytes(fichier)));
        Files.write(fichier, contenu.getBytes(StandardCharsets.UTF_8));
        demarrerServeur();
        verifier("fichier remis en UTF-8 : la serre est retrouvee",
                "Serre é".equals(registre.trouver("S1").getNom()));
    }

    // ---------- Outils ----------

    private static void demarrerServeur() throws IOException {
        serveur = new ServeurDeTest(dossier);
        alertes = serveur.alertes;
        registre = serveur.registre;
    }

    private static int nombreMesures(String serreId, LocalDateTime depuis, LocalDateTime jusqua) throws IOException {
        List<Mesure> mesures = new ArrayList<>();
        serveur.historique.parcourirMesures(serreId, depuis, jusqua, mesures::add);
        return mesures.size();
    }

    private static JournalCsv nouveauJournal() throws IOException {
        JournalCsv journal = new JournalCsv(Files.createTempDirectory("test-journal").resolve("j.csv"), "a", "b");
        journal.ouvrir();
        return journal;
    }

    private static List<String[]> lire(JournalCsv journal) throws IOException {
        List<String[]> lignes = new ArrayList<>();
        journal.parcourir(lignes::add);
        return lignes;
    }

    private static void mesure(String temperature, int seconde) {
        serveur.mesure("S1", temperature, seconde);
    }
}
