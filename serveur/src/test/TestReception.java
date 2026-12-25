package test;

import static test.OutilsTest.evenement;
import static test.OutilsTest.identification;
import static test.OutilsTest.mesure;
import static test.OutilsTest.terminer;
import static test.OutilsTest.verifier;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.BooleanSupplier;
import serveur.ConfigServeur;
import serveur.EtatSerre;
import serveur.GestionnaireAlertes;
import serveur.Historique;
import serveur.Message;
import serveur.RecepteurTCP;
import serveur.RecepteurUDP;
import serveur.RegistreSerres;

/** Teste la réception avec de vrais sockets, sur des ports libres choisis par le système (port 0). */
public class TestReception {
    private static RegistreSerres registre;
    private static RecepteurUDP udp;
    private static RecepteurTCP tcp;

    public static void main(String[] args) throws Exception {
        Historique historique = new Historique(Files.createTempDirectory("test-reception"));
        historique.ouvrir();
        registre = new RegistreSerres(new GestionnaireAlertes(
                new ConfigServeur("config/serveur.properties").seuils(), historique), historique);
        udp = new RecepteurUDP(0, registre);
        tcp = new RecepteurTCP(0, 10, 1000, registre);
        new Thread(udp).start();
        new Thread(tcp).start();
        try {
            mesureAvantIdentification();
            capteurEnPanne();
            messagesInvalides();
            doublon();
            agentsSimultanes();
            agentsMuets();
        } finally {
            udp.arreter();
            tcp.arreter();
        }
        terminer();
    }

    private static void mesureAvantIdentification() throws Exception {
        envoyerUdp(mesure("S1", "31.5", "42.0", "28.0", 0));
        verifier("mesure UDP recue, fiche provisoire creee",
                attendre(() -> registre.trouver("S1") != null && valeur("S1", "temperature") != null)
                        && valeur("S1", "temperature") == 31.5 && !registre.trouver("S1").estIdentifiee());
        verifier("identification confirmee par OK", "OK".equals(envoyerTcp(identification("S1", "Serre \\\"A\\\""))));
        EtatSerre serre = registre.trouver("S1");
        verifier("identification enregistree sans perdre la mesure",
                "Serre \"A\"".equals(serre.getNom()) && valeur("S1", "temperature") == 31.5);
    }

    private static void capteurEnPanne() throws Exception {
        envoyerUdp(mesure("S1", "null", "43.0", "28.0", 0));
        verifier("valeur null acceptee, derniere valeur connue conservee",
                attendre(() -> valeur("S1", "humiditeAir") == 43.0) && valeur("S1", "temperature") == 31.5
                        && registre.trouver("S1").toString().contains("31.5 (panne)"));
    }

    private static void messagesInvalides() throws Exception {
        envoyerUdp("n'importe quoi");
        envoyerUdp("{\"serreId\":\"S_INVALIDE\",\"temperature\":31.5}");
        envoyerUdp(mesure("S_INVALIDE", "1e999", "50.0", "50.0", 0));
        envoyerUdp(mesure("S_INVALIDE", "24.0", "500", "50.0", 0));
        envoyerUdp(mesure("S_INVALIDE", "24.0", "50.0", "-20", 0));
        envoyerUdp(mesure("S1", "20.0", "50.0", "50.0", 0));
        verifier("le thread UDP continue apres un message invalide",
                attendre(() -> valeur("S1", "temperature") == 20.0));
        verifier("TCP refuse un type inconnu",
                envoyerTcp(evenement("S_INVALIDE", "AUTRE", "20.0", 0)).startsWith("ERREUR"));
        verifier("TCP refuse un JSON incomplet", envoyerTcp("{\"type\":").startsWith("ERREUR"));
        verifier("message invalide ou valeur impossible : aucune serre creee", registre.trouver("S_INVALIDE") == null);
    }

    private static void doublon() throws Exception {
        String json = evenement("S1", "DEPASSEMENT_SEUIL", "35.4", 0);
        verifier("evenement et doublon recoivent OK",
                "OK".equals(envoyerTcp(json)) && "OK".equals(envoyerTcp(json)));
        verifier("le doublon est reconnu", !registre.traiterEvenement(new Message(json)));
    }

    /** 100 agents s'identifient en même temps, avec deux messages chacun. */
    private static void agentsSimultanes() throws Exception {
        ExecutorService agents = Executors.newFixedThreadPool(50);
        List<Callable<String>> envois = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            String json = identification("MULTI_" + (i % 100), "Serre " + (i % 100));
            envois.add(() -> envoyerTcp(json));
        }
        boolean tousOk = true;
        for (Future<String> reponse : agents.invokeAll(envois)) {
            tousOk &= "OK".equals(reponse.get());
        }
        agents.shutdown();
        long nombre = registre.lister().stream().filter(s -> s.getId().startsWith("MULTI_")).count();
        verifier("100 agents simultanes : tous confirmes, 100 fiches", tousOk && nombre == 100);
    }

    /** Des connexions qui n'envoient rien occupent tous les threads : elles doivent être coupées. */
    private static void agentsMuets() throws Exception {
        List<Socket> muets = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            muets.add(new Socket("localhost", tcp.getPort()));
        }
        verifier("le serveur repond encore apres 10 connexions muettes",
                "OK".equals(envoyerTcp(identification("S2", "Serre B"))));
        for (Socket muet : muets) {
            muet.close();
        }
    }

    // ---------- Outils ----------

    private static Double valeur(String id, String capteur) {
        return registre.trouver(id).dernieresValeurs().get(capteur);
    }

    private static void envoyerUdp(String texte) throws IOException {
        try (DatagramSocket socket = new DatagramSocket()) {
            byte[] donnees = texte.getBytes(StandardCharsets.UTF_8);
            socket.send(new DatagramPacket(donnees, donnees.length, InetAddress.getByName("localhost"), udp.getPort()));
        }
    }

    private static String envoyerTcp(String texte) throws IOException {
        try (Socket socket = new Socket("localhost", tcp.getPort())) {
            socket.setSoTimeout(5000);
            socket.getOutputStream().write((texte + "\n").getBytes(StandardCharsets.UTF_8));
            return new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8)).readLine();
        }
    }

    /** UDP ne répond pas : on attend jusqu'à 2 secondes que la condition devienne vraie. */
    private static boolean attendre(BooleanSupplier condition) throws InterruptedException {
        for (int i = 0; i < 100 && !condition.getAsBoolean(); i++) {
            Thread.sleep(20);
        }
        return condition.getAsBoolean();
    }
}
