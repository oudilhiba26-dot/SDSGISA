package serveur.acces;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import serveur.traitement.RegistreSerres;

/** THREAD TCP : accepte les connexions des agents et lance un nouveau thread pour chacune. */
public class RecepteurTCP implements Runnable {
    private final ServerSocket serveur;
    private final RegistreSerres registre;

    public RecepteurTCP(int port, RegistreSerres registre) throws IOException {
        this.serveur = new ServerSocket(port);
        this.registre = registre;
    }

    @Override
    public void run() {
        while (true) {
            try {
                Socket socket = serveur.accept(); // bloque jusqu'à la connexion d'un agent
                new Thread(new ClientHandler(socket, registre), "client-tcp").start();
            } catch (IOException e) {
                System.out.println("[TCP] erreur de connexion : " + e.getMessage());
            }
        }
    }
}
