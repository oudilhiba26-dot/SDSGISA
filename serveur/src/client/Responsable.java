package client;

import java.rmi.RemoteException;
import serveur.commun.ServiceSerres;

/** Un responsable qui affecte une équipe à une intervention, dans son propre thread. */
public class Responsable implements Runnable {
    private final ServiceSerres service;
    private final String jeton;
    private final int numero;
    private final String equipe;

    public Responsable(ServiceSerres service, String jeton, int numero, String equipe) {
        this.service = service;
        this.jeton = jeton;
        this.numero = numero;
        this.equipe = equipe;
    }

    @Override
    public void run() {
        String nom = Thread.currentThread().getName();
        try {
            System.out.println("[" + nom + "] accepte : " + service.affecterIntervention(jeton, numero, equipe));
        } catch (RemoteException | RuntimeException e) {
            System.out.println("[" + nom + "] refuse : " + e.getMessage());
        }
    }
}
