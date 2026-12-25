package agent;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * THREAD 3 : envoie les événements par TCP. Si le réseau échoue, il recommence.
 * Si le serveur refuse le message, il l'abandonne et passe au suivant.
 */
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
            envoyerJusquaReponse(Json.identification(serre)); // toujours le premier message
            while (!Thread.currentThread().isInterrupted()) {
                String evenement = serre.fileEvenements.take(); // dort tant que la file est vide
                envoyerJusquaReponse(evenement);
            }
        } catch (InterruptedException e) {
            // arrêt demandé
        }
    }

    private void envoyerJusquaReponse(String json) throws InterruptedException {
        while (true) {
            if (!serre.reseauCoupe()) {
                try {
                    String reponse = envoyer(json);
                    if (reponse.equals("OK")) {
                        System.out.println("[TCP] confirme : " + json);
                    } else {
                        // Renvoyer le même message donnerait le même refus et bloquerait les suivants
                        System.out.println("[TCP] refuse par le serveur (" + reponse + "), abandonne : " + json);
                    }
                    return;
                } catch (IOException e) {
                    System.out.println("[TCP] echec (" + e.getMessage() + "), nouvel essai dans 3 s");
                }
            }
            Thread.sleep(ATTENTE_AVANT_NOUVEL_ESSAI_MS);
        }
    }

    /** Une connexion par message : se connecter, envoyer une ligne, lire la réponse, fermer. */
    private String envoyer(String json) throws IOException {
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
            if (reponse == null) {
                throw new IOException("connexion fermee sans reponse");
            }
            return reponse;
        }
    }
}
