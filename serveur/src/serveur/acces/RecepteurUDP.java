package serveur.acces;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import serveur.json.Message;
import serveur.traitement.RegistreSerres;

/** THREAD UDP : reçoit les mesures de tous les agents. Il n'envoie aucune réponse. */
public class RecepteurUDP implements Runnable {
    private static final int TAILLE_MAX = 2048;

    private final DatagramSocket socket;
    private final RegistreSerres registre;

    /** Le port est ouvert ici, pour signaler tout de suite s'il est déjà utilisé. */
    public RecepteurUDP(int port, RegistreSerres registre) throws SocketException {
        this.socket = new DatagramSocket(port);
        this.registre = registre;
    }

    @Override
    public void run() {
        while (!socket.isClosed()) {
            try {
                DatagramPacket paquet = new DatagramPacket(new byte[TAILLE_MAX], TAILLE_MAX);
                socket.receive(paquet); // bloque jusqu'à l'arrivée d'un paquet
                traiter(new String(paquet.getData(), 0, paquet.getLength(), StandardCharsets.UTF_8));
            } catch (IOException e) {
                if (!socket.isClosed()) {
                    System.out.println("[UDP] erreur de reception : " + e.getMessage());
                }
            }
        }
    }

    /** Un message incorrect est ignoré : il ne doit pas arrêter le thread. */
    private void traiter(String texte) {
        try {
            registre.traiterMesure(new Message(texte));
            System.out.println("[UDP] " + texte);
        } catch (IllegalArgumentException e) {
            System.out.println("[UDP] message ignore (" + e.getMessage() + ")");
        } catch (RuntimeException e) {
            // Une erreur imprévue ne doit pas arrêter la réception de toutes les serres
            System.out.println("[UDP] erreur imprevue : " + e);
        }
    }

    public int getPort() {
        return socket.getLocalPort();
    }

    /** Fermer le socket débloque receive() et termine la boucle. */
    public void arreter() {
        socket.close();
    }
}
