package agent;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** THREAD 3 : envoie les événements par TCP et recommence jusqu'à recevoir « OK ». */
public class EmetteurTCP implements Runnable {
    private static final int DELAI_MAX_MS = 3000;
    private static final int ATTENTE_AVANT_NOUVEL_ESSAI_MS = 3000;

    private final Serre serre;
    private final String hote;
    private final int port;

    public EmetteurTCP(Serre serre, String hote, int port) {
        this.serre = serre;
        this.hote = hote;
        this.port = port;
    }

    @Override
    public void run() {
        try {
            envoyerJusquAuSucces(Json.identification(serre)); // toujours le premier message
            while (!Thread.currentThread().isInterrupted()) {
                String evenement = serre.fileEvenements.take(); // dort tant que la file est vide
                envoyerJusquAuSucces(evenement);
            }
        } catch (InterruptedException e) {
            // arrêt demandé
        }
    }

    private void envoyerJusquAuSucces(String json) throws InterruptedException {
        while (true) {
            if (!serre.reseauCoupe()) {
                try {
                    envoyer(json);
                    System.out.println("[TCP] confirme : " + json);
                    return;
                } catch (IOException e) {
                    System.out.println("[TCP] echec (" + e.getMessage() + "), nouvel essai dans 3 s");
                }
            }
            Thread.sleep(ATTENTE_AVANT_NOUVEL_ESSAI_MS);
        }
    }

    /** Une connexion par message : se connecter, envoyer une ligne, lire OK, fermer. */
    private void envoyer(String json) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(hote, port), DELAI_MAX_MS);
            socket.setSoTimeout(DELAI_MAX_MS);

            PrintWriter sortie = new PrintWriter(
                    new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8));
            BufferedReader entree = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));

            sortie.print(json + "\n");
            sortie.flush();

            String reponse = entree.readLine();
            if (!"OK".equals(reponse)) {
                throw new IOException("reponse inattendue du serveur : " + reponse);
            }
        }
    }
}
