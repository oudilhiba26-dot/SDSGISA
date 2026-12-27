package serveur.acces;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import serveur.traitement.RegistreSerres;

/**
 * THREAD TCP : accepte les connexions des agents. Un nouveau thread traite chaque
 * connexion, pour qu'un agent lent ne bloque pas les autres.
 */
public class RecepteurTCP implements Runnable {
    private final ServerSocket serveur;
    private final RegistreSerres registre;
    private final int delaiLectureMs;
    /** Les threads des clients en cours, pour attendre leur fin à l'arrêt. Utilisée par ce thread seulement. */
    private final List<Thread> clients = new ArrayList<>();

    public RecepteurTCP(int port, int delaiLectureMs, RegistreSerres registre) throws IOException {
        this.serveur = new ServerSocket(port);
        this.registre = registre;
        this.delaiLectureMs = delaiLectureMs;
    }

    @Override
    public void run() {
        while (!serveur.isClosed()) {
            try {
                Socket socket = serveur.accept(); // bloque jusqu'à la connexion d'un agent
                Thread client = new Thread(new ClientHandler(socket, registre, delaiLectureMs), "client-tcp");
                client.start();
                clients.removeIf(ancien -> !ancien.isAlive());
                clients.add(client);
            } catch (IOException e) {
                if (!serveur.isClosed()) {
                    System.out.println("[TCP] erreur de connexion : " + e.getMessage());
                }
            }
        }
        attendreClients();
    }

    /** Plus de nouvelle connexion, mais celles déjà acceptées se terminent. */
    private void attendreClients() {
        try {
            for (Thread client : clients) {
                client.join(2L * delaiLectureMs);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public int getPort() {
        return serveur.getLocalPort();
    }

    /** Fermer le ServerSocket débloque accept() et termine la boucle. */
    public void arreter() {
        try {
            serveur.close();
        } catch (IOException e) {
            System.out.println("[TCP] erreur a la fermeture : " + e.getMessage());
        }
    }
}
