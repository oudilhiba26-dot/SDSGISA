package test;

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
    private static final String DATE = "\"timestamp\":\"2026-12-25T10:30:00\"}";

    private static RegistreSerres registre;
    private static RecepteurUDP udp;
    private static RecepteurTCP tcp;
    private static int echecs = 0;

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
        System.out.println(echecs == 0 ? "TOUS LES TESTS SONT REUSSIS" : echecs + " VERIFICATION(S) EN ECHEC");
        System.exit(echecs == 0 ? 0 : 1);
    }

    private static void mesureAvantIdentification() throws Exception {
        envoyerUdp(mesure("S1", "31.5", "42.0", "28.0"));
        verifier("mesure UDP recue, fiche provisoire creee",
                attendre(() -> registre.trouver("S1") != null && valeur("S1", "temperature") != null)
                        && valeur("S1", "temperature") == 31.5 && !registre.trouver("S1").estIdentifiee());
        verifier("identification confirmee par OK", "OK".equals(envoyerTcp(identification("S1", "Serre \\\"A\\\""))));
        EtatSerre serre = registre.trouver("S1");
        verifier("identification enregistree sans perdre la mesure",
                "Serre \"A\"".equals(serre.getNom()) && valeur("S1", "temperature") == 31.5);
    }

    private static void capteurEnPanne() throws Exception {
        envoyerUdp(mesure("S1", "null", "43.0", "28.0"));
        verifier("valeur null acceptee, derniere valeur connue conservee",
                attendre(() -> valeur("S1", "humiditeAir") == 43.0) && valeur("S1", "temperature") == 31.5
                        && registre.trouver("S1").toString().contains("31.5 (panne)"));
    }

    private static void messagesInvalides() throws Exception {
        envoyerUdp("n'importe quoi");
        envoyerUdp("{\"serreId\":\"S_INVALIDE\",\"temperature\":31.5}");
        envoyerUdp(mesure("S1", "20.0", "50.0", "50.0"));
        verifier("le thread UDP continue apres un message invalide",
                attendre(() -> valeur("S1", "temperature") == 20.0));
        verifier("TCP refuse un type inconnu",
                envoyerTcp("{\"type\":\"AUTRE\",\"serreId\":\"S_INVALIDE\"," + DATE).startsWith("ERREUR"));
        verifier("TCP refuse un JSON incomplet", envoyerTcp("{\"type\":").startsWith("ERREUR"));
        verifier("un message invalide ne cree pas de serre", registre.trouver("S_INVALIDE") == null);
    }

    private static void doublon() throws Exception {
        String json = "{\"type\":\"DEPASSEMENT_SEUIL\",\"serreId\":\"S1\",\"capteur\":\"temperature\","
                + "\"valeur\":35.4,\"message\":\"Valeur hors des seuils\"," + DATE;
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

    private static String mesure(String id, String temperature, String air, String sol) {
        return "{\"serreId\":\"" + id + "\",\"temperature\":" + temperature + ",\"humiditeAir\":" + air
                + ",\"humiditeSol\":" + sol + "," + DATE;
    }

    private static String identification(String id, String nom) {
        return "{\"type\":\"IDENTIFICATION\",\"serreId\":\"" + id + "\",\"nom\":\"" + nom
                + "\",\"site\":\"Agadir\",\"surface\":500.0," + DATE;
    }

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

    private static void verifier(String description, boolean reussi) {
        System.out.println((reussi ? "  [REUSSI] " : "  [ECHEC]  ") + description);
        if (!reussi) {
            echecs++;
        }
    }
}
