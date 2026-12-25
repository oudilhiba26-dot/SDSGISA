package serveur.acces;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import serveur.json.Message;
import serveur.traitement.RegistreSerres;

/**
 * THREAD TCP : accepte les connexions des agents. Chaque connexion est confiée
 * à un groupe de threads, pour qu'un agent lent ne bloque pas les autres.
 */
public class RecepteurTCP implements Runnable {
    private static final int LONGUEUR_MAX = 8192;

    private final ServerSocket serveur;
    private final RegistreSerres registre;
    private final int delaiLectureMs;
    private final ExecutorService groupe;

    public RecepteurTCP(int port, int nombreThreads, int delaiLectureMs, RegistreSerres registre) throws IOException {
        this.serveur = new ServerSocket(port);
        this.registre = registre;
        this.delaiLectureMs = delaiLectureMs;
        this.groupe = Executors.newFixedThreadPool(nombreThreads);
    }

    @Override
    public void run() {
        while (!serveur.isClosed()) {
            try {
                Socket agent = serveur.accept(); // bloque jusqu'à la connexion d'un agent
                groupe.execute(() -> traiter(agent));
            } catch (IOException e) {
                if (!serveur.isClosed()) {
                    System.out.println("[TCP] erreur de connexion : " + e.getMessage());
                }
            }
        }
        groupe.shutdown(); // plus de nouvelle connexion, mais celles déjà acceptées se terminent
        try {
            groupe.awaitTermination(2L * delaiLectureMs, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Une connexion = une ligne JSON reçue, puis une réponse. */
    private void traiter(Socket agent) {
        try (Socket socket = agent) {
            socket.setSoTimeout(delaiLectureMs);
            String ligne = lireLigne(new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8)));
            String reponse = repondre(ligne);
            socket.getOutputStream().write((reponse + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.out.println("[TCP] connexion interrompue : " + e.getMessage());
        }
    }

    /** Le OK est renvoyé seulement une fois le message traité, y compris pour un doublon. */
    private String repondre(String ligne) {
        try {
            boolean nouveau = registre.traiterEvenement(new Message(ligne));
            System.out.println((nouveau ? "[TCP] " : "[TCP] doublon ignore : ") + ligne);
            return "OK";
        } catch (IllegalArgumentException e) {
            System.out.println("[TCP] message refuse (" + e.getMessage() + ")");
            return "ERREUR " + e.getMessage();
        }
    }

    /** Lit jusqu'au \n. Un message coupé ou trop long est une erreur, pas un message valide. */
    private static String lireLigne(BufferedReader entree) throws IOException {
        StringBuilder ligne = new StringBuilder();
        int c;
        while ((c = entree.read()) != '\n') {
            if (c == -1) {
                throw new IOException("message incomplet");
            }
            if (ligne.length() == LONGUEUR_MAX) {
                throw new IOException("message trop long");
            }
            ligne.append((char) c);
        }
        return ligne.toString().trim();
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
