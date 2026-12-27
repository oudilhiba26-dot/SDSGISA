package test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

/** Un faux agent : il envoie un message TCP dans son propre thread et garde la réponse du serveur. */
public class AgentDeTest extends Thread {
    private final int port;
    private final String json;
    private String reponse;

    public AgentDeTest(int port, String json) {
        this.port = port;
        this.json = json;
    }

    @Override
    public void run() {
        try (Socket socket = new Socket("localhost", port)) {
            PrintWriter sortie = new PrintWriter(socket.getOutputStream(), true);
            BufferedReader entree = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            sortie.println(json);
            reponse = entree.readLine();
        } catch (IOException e) {
            reponse = "ECHEC " + e.getMessage();
        }
    }

    /** À lire après join(). */
    public String getReponse() {
        return reponse;
    }
}
