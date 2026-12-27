package test;

import static test.OutilsTest.evenement;
import static test.OutilsTest.identification;
import static test.OutilsTest.mesure;
import static test.OutilsTest.verifier;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import serveur.acces.RecepteurTCP;
import serveur.acces.RecepteurUDP;
import serveur.traitement.RegistreSerres;

/** Teste la réception avec de vrais sockets UDP et TCP. */
public class TestReception {
    private static final int PORT_UDP = 15000;
    private static final int PORT_TCP = 15001;

    private static RegistreSerres registre;

    public static void main(String[] args) throws Exception {
        registre = new ServeurDeTest(OutilsTest.nouveauDossier()).registre;
        new Thread(new RecepteurUDP(PORT_UDP, registre)).start();
        new Thread(new RecepteurTCP(PORT_TCP, registre)).start();

        mesuresUdp();
        evenementsTcp();
        centAgentsEnMemeTemps();
        OutilsTest.terminer();
    }

    private static void mesuresUdp() throws Exception {
        envoyerUdp(mesure("S1", "31.5", 10));
        verifier("mesure recue, meme avant l'identification", registre.lister().get(0).getValeur("temperature") == 31.5);
        envoyerUdp(mesure("S1", "null", 15));
        verifier("capteur en panne : la derniere valeur connue est gardee",
                registre.lister().get(0).getValeur("temperature") == 31.5);
        envoyerUdp("n'importe quoi");
        envoyerUdp(mesure("S1", "20.0", 20));
        verifier("un message invalide n'arrete pas la reception", registre.lister().get(0).getValeur("temperature") == 20.0);
    }

    private static void evenementsTcp() throws Exception {
        verifier("identification confirmee par OK", envoyerTcp(identification("S1")).equals("OK"));
        verifier("le nom est enregistre", registre.lister().get(0).getNom().equals("Serre S1"));
        verifier("un type inconnu est refuse", envoyerTcp(evenement("S1", "AUTRE", "20.0", 10)).startsWith("ERREUR"));
    }

    private static void centAgentsEnMemeTemps() throws Exception {
        Socket muet = new Socket("localhost", PORT_TCP); // un agent qui n'envoie rien ne doit pas bloquer les autres
        List<AgentDeTest> agents = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            AgentDeTest agent = new AgentDeTest(PORT_TCP, identification("AGENT_" + i));
            agents.add(agent);
            agent.start();
        }
        int confirmes = 0;
        for (AgentDeTest agent : agents) {
            agent.join();
            if ("OK".equals(agent.getReponse())) {
                confirmes++;
            }
        }
        muet.close();
        verifier("100 agents en meme temps : " + confirmes + " confirmes", confirmes == 100);
        verifier("les 100 serres sont enregistrees, avec S1", registre.lister().size() == 101);
    }

    private static void envoyerUdp(String texte) throws Exception {
        try (DatagramSocket socket = new DatagramSocket()) {
            byte[] octets = texte.getBytes();
            socket.send(new DatagramPacket(octets, octets.length, InetAddress.getByName("localhost"), PORT_UDP));
        }
        Thread.sleep(300); // UDP ne répond pas : on laisse au serveur le temps de traiter le paquet
    }

    private static String envoyerTcp(String json) throws Exception {
        AgentDeTest agent = new AgentDeTest(PORT_TCP, json);
        agent.start();
        agent.join();
        return agent.getReponse();
    }
}
