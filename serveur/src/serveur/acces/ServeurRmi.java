package serveur.acces;

import java.io.IOException;
import java.rmi.Naming;
import java.rmi.NoSuchObjectException;
import java.rmi.Remote;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import serveur.commun.ServiceSerres;

/** Publie les services dans un annuaire RMI. L'annuaire et le service partagent le même port. */
public class ServeurRmi {
    private final int port;
    private final Registry annuaire;
    private Remote service;

    /** hote : l'adresse de cet ordinateur, que RMI donne aux clients pour les appels suivants. */
    public ServeurRmi(int port, String hote) throws RemoteException {
        System.setProperty("java.rmi.server.hostname", hote);
        this.port = port;
        this.annuaire = LocateRegistry.createRegistry(port);
    }

    public void demarrer(ServiceSerres nouveauService) throws IOException {
        service = nouveauService;
        Naming.rebind("rmi://localhost:" + port + "/" + ServiceSerres.NOM,
                UnicastRemoteObject.exportObject(nouveauService, port));
    }

    public void arreter() {
        try {
            UnicastRemoteObject.unexportObject(service, true);
            UnicastRemoteObject.unexportObject(annuaire, true);
        } catch (NoSuchObjectException e) {
            System.out.println("[RMI] deja arrete : " + e.getMessage());
        }
    }
}
