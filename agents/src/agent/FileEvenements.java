package agent;

import java.util.LinkedList;

/** La file des événements à envoyer : les autres threads déposent, le thread TCP prend. */
public class FileEvenements {
    private final LinkedList<String> evenements = new LinkedList<>();

    public synchronized void deposer(String evenement) {
        evenements.addLast(evenement);
        notifyAll(); // réveille le thread TCP s'il attend
    }

    /** Attend tant que la file est vide. */
    public synchronized String prendre() throws InterruptedException {
        while (evenements.isEmpty()) {
            wait(); // rend le verrou pendant l'attente
        }
        return evenements.removeFirst();
    }
}
