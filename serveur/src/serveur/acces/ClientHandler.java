package serveur.acces;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import serveur.commun.Message;
import serveur.traitement.RegistreSerres;

/** UN THREAD PAR CLIENT TCP : reçoit une ligne JSON d'un agent, la traite, répond, puis ferme le socket. */
public class ClientHandler implements Runnable {
    private final Socket socket;
    private final RegistreSerres registre;

    public ClientHandler(Socket socket, RegistreSerres registre) {
        this.socket = socket;
        this.registre = registre;
    }

    @Override
    public void run() {
        try {
            try {
                socket.setSoTimeout(5000); // un agent muet ne garde pas son thread pour toujours
                BufferedReader entree = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                PrintWriter sortie = new PrintWriter(
                        new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
                String ligne = entree.readLine();
                if (ligne != null) {
                    sortie.println(traiter(ligne));
                }
            } finally {
                socket.close();
            }
        } catch (IOException e) {
            System.out.println("[TCP] connexion interrompue : " + e.getMessage());
        }
    }

    /** Un doublon reçoit aussi OK, sinon l'agent le renverrait encore. */
    private String traiter(String ligne) {
        try {
            if (registre.traiterEvenement(new Message(ligne))) {
                System.out.println("[TCP] " + ligne);
            } else {
                System.out.println("[TCP] doublon ignore : " + ligne);
            }
            return "OK";
        } catch (IllegalArgumentException e) {
            System.out.println("[TCP] message refuse (" + e.getMessage() + ")");
            return "ERREUR " + e.getMessage();
        }
    }
}
