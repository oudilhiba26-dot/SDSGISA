package serveur.acces;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import serveur.json.Message;
import serveur.traitement.RegistreSerres;

/** UN THREAD PAR CLIENT TCP : reçoit une ligne JSON d'un agent, la traite, répond, puis ferme le socket. */
class ClientHandler implements Runnable {
    private static final int LONGUEUR_MAX = 8192;

    private final Socket socket;
    private final RegistreSerres registre;
    private final int delaiLectureMs;

    ClientHandler(Socket socket, RegistreSerres registre, int delaiLectureMs) {
        this.socket = socket;
        this.registre = registre;
        this.delaiLectureMs = delaiLectureMs;
    }

    @Override
    public void run() {
        try {
            try {
                socket.setSoTimeout(delaiLectureMs); // un agent muet ne garde pas son thread pour toujours
                String ligne = lireLigne(new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8)));
                String reponse = repondre(ligne);
                socket.getOutputStream().write((reponse + "\n").getBytes(StandardCharsets.UTF_8));
            } finally {
                socket.close();
            }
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
}
