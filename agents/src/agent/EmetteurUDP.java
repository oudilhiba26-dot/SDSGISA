package agent;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;

/** THREAD 2 : envoie les mesures par UDP à intervalle régulier. */
public class EmetteurUDP implements Runnable {
    private final Serre serre;
    private final String hote;
    private final int port;
    private final int periodeMs;

    public EmetteurUDP(Serre serre, String hote, int port, int periodeMs) {
        this.serre = serre;
        this.hote = hote;
        this.port = port;
        this.periodeMs = periodeMs;
    }

    @Override
    public void run() {
        try (DatagramSocket socket = new DatagramSocket()) {
            while (!Thread.currentThread().isInterrupted()) {
                if (serre.reseauCoupe()) {
                    System.out.println("[UDP] reseau coupe : mesure perdue");
                } else {
                    envoyer(socket, Json.mesure(serre));
                }
                Thread.sleep(periodeMs);
            }
        } catch (InterruptedException e) {
            // arrêt demandé
        } catch (IOException e) {
            System.out.println("[UDP] impossible d'ouvrir le socket : " + e.getMessage());
        }
    }

    private void envoyer(DatagramSocket socket, String json) {
        try {
            byte[] donnees = json.getBytes(StandardCharsets.UTF_8);
            InetAddress adresse = InetAddress.getByName(hote);
            socket.send(new DatagramPacket(donnees, donnees.length, adresse, port));
            System.out.println("[UDP] " + json);
        } catch (IOException e) {
            // Une mesure perdue n'est pas grave : la suivante arrive dans quelques secondes
            System.out.println("[UDP] envoi impossible : " + e.getMessage());
        }
    }
}
