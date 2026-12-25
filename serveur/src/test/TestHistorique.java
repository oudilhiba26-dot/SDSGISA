package test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import serveur.Alerte;
import serveur.ConfigServeur;
import serveur.GestionnaireAlertes;
import serveur.Historique;
import serveur.JournalCsv;
import serveur.Message;
import serveur.RegistreSerres;
import serveur.StatutSerre;
import serveur.SurveillantAgents;

/** Teste l'enregistrement dans les fichiers et la relecture après un redémarrage du serveur. */
public class TestHistorique {
    private static int echecs = 0;
    private static Path dossier;
    private static Historique historique;
    private static GestionnaireAlertes alertes;
    private static RegistreSerres registre;

    public static void main(String[] args) throws Exception {
        textesSpeciaux();
        ecrituresSimultanees();
        redemarrage();
        agentInactifApresRedemarrage();
        ligneIncomplete();
        System.out.println(echecs == 0 ? "TOUS LES TESTS SONT REUSSIS" : echecs + " VERIFICATION(S) EN ECHEC");
        System.exit(echecs == 0 ? 0 : 1);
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
        dossier = Files.createTempDirectory("test-historique");
        demarrerServeur();
        registre.traiterEvenement(new Message("{\"type\":\"IDENTIFICATION\",\"serreId\":\"S1\","
                + "\"nom\":\"Serre; A\",\"site\":\"Agadir\",\"surface\":500.0," + date(0)));
        mesure("24.0", 0);
        mesure("36.0", 5);
        mesure("30.0", 10);
        mesure("37.0", 15);
        mesure("null", 20);
        String evenement = "{\"type\":\"DEPASSEMENT_SEUIL\",\"serreId\":\"S1\",\"capteur\":\"temperature\","
                + "\"valeur\":36.0,\"message\":\"Valeur hors des seuils\"," + date(5);
        registre.traiterEvenement(new Message(evenement));
        List<Alerte> avant = alertes.lister();

        demarrerServeur(); // sans fermer proprement : comme un arrêt brutal
        verifier("serre et derniere valeur retrouvees", "Serre; A".equals(registre.trouver("S1").getNom())
                && registre.trouver("S1").dernieresValeurs().get("temperature") == 37.0
                && registre.trouver("S1").toString().contains("(panne)"));
        verifier("alertes retrouvees a l'identique", avant.size() == 3 && avant.toString().equals(alertes.lister().toString()));
        verifier("evenement renvoye apres le redemarrage : doublon reconnu",
                !registre.traiterEvenement(new Message(evenement)));
        mesure("24.0", 25);
        mesure("36.0", 30);
        List<Alerte> apres = alertes.lister();
        verifier("les alertes ouvertes sont fermees, la numerotation continue", apres.size() == 4
                && !apres.get(1).estOuverte() && !apres.get(2).estOuverte() && apres.get(3).getNumero() == 4);
        verifier("recherche par serre et par periode",
                historique.chercherMesures("S1", seconde(5), seconde(15)).size() == 3
                        && historique.chercherMesures("S2", LocalDateTime.MIN, LocalDateTime.MAX).isEmpty());
    }

    private static void agentInactifApresRedemarrage() throws Exception {
        dossier = Files.createTempDirectory("test-historique");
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
        dossier = Files.createTempDirectory("test-historique");
        demarrerServeur();
        mesure("24.0", 0);
        Path fichier = dossier.resolve("mesures.csv");
        Files.write(fichier, "ligne abimee\n2026-12-25T10:3".getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
        demarrerServeur();
        mesure("25.0", 5);
        verifier("ligne coupee ou abimee : ignoree, le reste est conserve",
                historique.chercherMesures("S1", LocalDateTime.MIN, LocalDateTime.MAX).size() == 2);
    }

    // ---------- Outils ----------

    private static void demarrerServeur() throws IOException {
        historique = new Historique(dossier);
        alertes = new GestionnaireAlertes(new ConfigServeur("config/serveur.properties").seuils(), historique);
        registre = new RegistreSerres(alertes, historique);
        historique.ouvrir();
        registre.charger();
        alertes.charger();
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
        registre.traiterMesure(new Message("{\"serreId\":\"S1\",\"temperature\":" + temperature
                + ",\"humiditeAir\":60.0,\"humiditeSol\":50.0," + date(seconde)));
    }

    private static String date(int seconde) {
        return String.format("\"timestamp\":\"2026-12-25T10:30:%02d\"}", seconde);
    }

    private static LocalDateTime seconde(int seconde) {
        return LocalDateTime.of(2026, 12, 25, 10, 30, seconde);
    }

    private static void verifier(String description, boolean reussi) {
        System.out.println((reussi ? "  [REUSSI] " : "  [ECHEC]  ") + description);
        if (!reussi) {
            echecs++;
        }
    }
}
