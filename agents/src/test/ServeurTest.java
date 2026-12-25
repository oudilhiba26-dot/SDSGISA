package test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Mini-serveur qui affiche ce qu'il reçoit. Il sert SEULEMENT à tester l'agent
 * en attendant le vrai serveur central.
 */
public class ServeurTest {

    public static void main(String[] args) {
        int portUdp = args.length > 0 ? Integer.parseInt(args[0]) : 5000;
        int portTcp = args.length > 1 ? Integer.parseInt(args[1]) : 5001;
        new Thread(() -> ecouterUdp(portUdp), "serveur-udp").start();
        new Thread(() -> ecouterTcp(portTcp), "serveur-tcp").start();
    }

    private static void ecouterUdp(int port) {
        try (DatagramSocket socket = new DatagramSocket(port)) {
            System.out.println("UDP en ecoute sur le port " + port);
            while (true) {
                byte[] tampon = new byte[2048];
                DatagramPacket paquet = new DatagramPacket(tampon, tampon.length);
                socket.receive(paquet); // bloque jusqu'à l'arrivée d'un paquet
                System.out.println("UDP <- "
                        + new String(paquet.getData(), 0, paquet.getLength(), StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            System.out.println("Erreur UDP : " + e.getMessage());
        }
    }

    private static void ecouterTcp(int port) {
        ExecutorService pool = Executors.newFixedThreadPool(10); // jusqu'à 10 agents traités en même temps
        try (ServerSocket serveur = new ServerSocket(port)) {
            System.out.println("TCP en ecoute sur le port " + port);
            while (true) {
                Socket client = serveur.accept(); // bloque jusqu'à ce qu'un agent se connecte
                pool.submit(() -> traiter(client));
            }
        } catch (IOException e) {
            System.out.println("Erreur TCP : " + e.getMessage());
        }
    }

    private static void traiter(Socket client) {
        try (Socket socket = client) {
            socket.setSoTimeout(5000);
            BufferedReader entree = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            String ligne = entree.readLine();
            if (ligne != null) {
                System.out.println("TCP <- " + ligne);
                socket.getOutputStream().write("OK\n".getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            System.out.println("Erreur client TCP : " + e.getMessage());
        }
    }
}
