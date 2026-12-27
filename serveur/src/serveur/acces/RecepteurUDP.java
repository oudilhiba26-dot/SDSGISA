package serveur.acces;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.nio.charset.StandardCharsets;
import serveur.commun.Message;
import serveur.traitement.RegistreSerres;

/** THREAD UDP : reçoit les mesures de tous les agents. Il n'envoie aucune réponse. */
public class RecepteurUDP implements Runnable {
    private final DatagramSocket socket;
    private final RegistreSerres registre;

    public RecepteurUDP(int port, RegistreSerres registre) throws IOException {
        this.socket = new DatagramSocket(port);
        this.registre = registre;
    }

    @Override
    public void run() {
        while (true) {
            try {
                DatagramPacket paquet = new DatagramPacket(new byte[2048], 2048);
                socket.receive(paquet); // bloque jusqu'à l'arrivée d'un paquet
                String texte = new String(paquet.getData(), 0, paquet.getLength(), StandardCharsets.UTF_8);
                registre.traiterMesure(new Message(texte));
                System.out.println("[UDP] " + texte);
            } catch (IOException e) {
                System.out.println("[UDP] erreur de reception : " + e.getMessage());
            } catch (RuntimeException e) {
                // Un message incorrect ne doit pas arrêter la réception des autres
                System.out.println("[UDP] message ignore (" + e.getMessage() + ")");
            }
        }
    }
}
