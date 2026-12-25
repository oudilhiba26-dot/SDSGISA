package test;

import static test.OutilsTest.identification;
import static test.OutilsTest.terminer;
import static test.OutilsTest.verifier;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import serveur.ConfigServeur;
import serveur.EtatIntervention;
import serveur.GestionnaireAlertes;
import serveur.GestionnaireInterventions;
import serveur.Historique;
import serveur.Message;
import serveur.RegistreSerres;

/** Teste les étapes d'une intervention et l'affectation simultanée d'une même équipe. */
public class TestInterventions {
    private static final int RESPONSABLES = 20;

    private static Path dossier;
    private static GestionnaireInterventions interventions;

    public static void main(String[] args) throws Exception {
        etapes();
        demandesImpossibles();
        memeEquipeEnMemeTemps();
        memeInterventionEnMemeTemps();
        redemarrage();
        terminer();
    }

    private static void etapes() throws IOException {
        recommencer();
        int n = creer();
        verifier("creation", etat(n) == EtatIntervention.CREEE && libres() == RESPONSABLES);
        interventions.affecter(n, "E0");
        verifier("affectation : l'equipe est occupee", etat(n) == EtatIntervention.AFFECTEE
                && !interventions.equipesLibres().contains("E0"));
        interventions.prendreEnCharge(n);
        int autre = creer();
        verifier("prise en charge : l'equipe est toujours occupee", etat(n) == EtatIntervention.EN_COURS
                && refuse(() -> interventions.affecter(autre, "E0")) && etat(autre) == EtatIntervention.CREEE);
        interventions.cloturer(n);
        interventions.affecter(autre, "E0");
        verifier("cloture : l'equipe peut etre affectee ailleurs", etat(n) == EtatIntervention.CLOTUREE
                && etat(autre) == EtatIntervention.AFFECTEE);
    }

    private static void demandesImpossibles() throws IOException {
        recommencer();
        int n = creer();
        verifier("serre inconnue, description vide, equipe inconnue et numero inconnu refuses",
                refuse(() -> interventions.creer("INCONNUE", "test")) && refuse(() -> interventions.creer("S1", " "))
                        && refuse(() -> interventions.affecter(n, "INCONNUE"))
                        && refuse(() -> interventions.affecter(99, "E0")));
        verifier("impossible de sauter une etape",
                refuse(() -> interventions.prendreEnCharge(n)) && refuse(() -> interventions.cloturer(n)));
        verifier("un refus ne change rien", interventions.lister().size() == 1
                && etat(n) == EtatIntervention.CREEE && libres() == RESPONSABLES);
    }

    /** Chaque responsable a son intervention, mais tous veulent la même équipe. */
    private static void memeEquipeEnMemeTemps() throws Exception {
        boolean toujoursUne = true;
        for (int essai = 0; essai < 50; essai++) {
            recommencer();
            for (int i = 0; i < RESPONSABLES; i++) {
                creer();
            }
            int reussites = enMemeTemps(i -> interventions.affecter(i + 1, "E0"));
            long affectees = interventions.lister().stream().filter(i -> i.occupeEquipe()).count();
            toujoursUne &= reussites == 1 && affectees == 1;
        }
        verifier("meme equipe demandee par 20 responsables : une seule affectation (50 essais)", toujoursUne);
    }

    /** Tous les responsables affectent la même intervention, chacun à une équipe différente. */
    private static void memeInterventionEnMemeTemps() throws Exception {
        boolean toujoursUne = true;
        for (int essai = 0; essai < 50; essai++) {
            recommencer();
            int n = creer();
            int reussites = enMemeTemps(i -> interventions.affecter(n, "E" + i));
            toujoursUne &= reussites == 1 && libres() == RESPONSABLES - 1;
        }
        verifier("meme intervention affectee par 20 responsables : une seule equipe (50 essais)", toujoursUne);
    }

    private static void redemarrage() throws IOException {
        recommencer();
        int n = creer();
        interventions.affecter(n, "E0");
        interventions.cloturer(interventions.prendreEnCharge(creerEtAffecter("E1")).getNumero());
        demarrerServeur();
        verifier("apres un redemarrage : E0 toujours occupee, E1 libre", etat(n) == EtatIntervention.AFFECTEE
                && !interventions.equipesLibres().contains("E0") && interventions.equipesLibres().contains("E1"));
        verifier("la numerotation continue", creer() == 3);
        verifier("chaque etape a sa ligne dans l'historique",
                Files.readAllLines(dossier.resolve("interventions.csv")).size() == 1 + 2 + 4 + 1);
    }

    // ---------- Outils ----------

    private interface Affectation {
        void essayer(int responsable);
    }

    /** Lance tous les responsables au même signal et renvoie le nombre de demandes acceptées. */
    private static int enMemeTemps(Affectation affectation) throws InterruptedException {
        CountDownLatch depart = new CountDownLatch(1);
        AtomicInteger reussites = new AtomicInteger();
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < RESPONSABLES; i++) {
            int responsable = i;
            Thread thread = new Thread(() -> {
                try {
                    depart.await();
                    affectation.essayer(responsable);
                    reussites.incrementAndGet();
                } catch (IllegalStateException e) {
                    // refus attendu : l'équipe ou l'intervention est déjà prise
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
            threads.add(thread);
            thread.start();
        }
        depart.countDown();
        for (Thread thread : threads) {
            thread.join();
        }
        return reussites.get();
    }

    private static boolean refuse(Runnable demande) {
        try {
            demande.run();
            return false;
        } catch (IllegalArgumentException | IllegalStateException | NoSuchElementException e) {
            return true;
        }
    }

    private static int creer() {
        return interventions.creer("S1", "Verifier le chauffage").getNumero();
    }

    private static int creerEtAffecter(String equipe) {
        return interventions.affecter(creer(), equipe).getNumero();
    }

    private static EtatIntervention etat(int numero) {
        return interventions.lister().get(numero - 1).getEtat();
    }

    private static int libres() {
        return interventions.equipesLibres().size();
    }

    private static void recommencer() throws IOException {
        dossier = Files.createTempDirectory("test-interventions");
        demarrerServeur();
    }

    private static void demarrerServeur() throws IOException {
        Historique historique = new Historique(dossier);
        historique.ouvrir();
        RegistreSerres registre = new RegistreSerres(new GestionnaireAlertes(
                new ConfigServeur("config/serveur.properties").seuils(), historique), historique);
        registre.traiterEvenement(new Message(identification("S1", "Serre A")));
        String[] equipes = new String[RESPONSABLES];
        for (int i = 0; i < RESPONSABLES; i++) {
            equipes[i] = "E" + i;
        }
        interventions = new GestionnaireInterventions(Arrays.asList(equipes), registre, historique);
        interventions.charger();
    }
}
