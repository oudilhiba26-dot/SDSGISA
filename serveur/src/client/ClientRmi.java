package client;

import java.net.MalformedURLException;
import java.rmi.Naming;
import java.rmi.NotBoundException;
import java.rmi.RemoteException;
import java.util.List;
import serveur.commun.Alerte;
import serveur.commun.FicheSerre;
import serveur.commun.Intervention;
import serveur.commun.Role;
import serveur.commun.ServiceSerres;
import serveur.commun.Session;
import serveur.commun.Statistiques;

/**
 * Démonstration des services RMI : consulter les serres, puis (avec un compte administrateur)
 * deux responsables affectent la même équipe au même moment. Le serveur en refuse un.
 */
public class ClientRmi {

    public static void main(String[] args) throws InterruptedException {
        if (args.length != 4) {
            System.out.println("Utilisation : java -cp out client.ClientRmi localhost 1099 admin admin123");
            return;
        }
        try {
            // Le service s'utilise comme un objet local, mais ses méthodes s'exécutent sur le serveur
            ServiceSerres service = (ServiceSerres) Naming.lookup(
                    "rmi://" + args[0] + ":" + args[1] + "/" + ServiceSerres.NOM);
            Session session = service.connecter(args[2], args[3]);
            System.out.println("Connecte : " + session.getNom() + " (" + session.getRole() + ")");
            String serreId = consulter(service, session.getJeton());
            // Seul un administrateur a le droit d'affecter une équipe
            if (serreId != null && session.getRole() == Role.ADMINISTRATEUR) {
                demontrerConcurrence(service, session.getJeton(), serreId);
            }
            service.deconnecter(session.getJeton());
        } catch (MalformedURLException e) {
            System.out.println("Adresse ou port incorrect : " + e.getMessage());
        } catch (RemoteException | NotBoundException e) {
            System.out.println("Serveur RMI inaccessible : " + e.getMessage());
        } catch (RuntimeException e) {
            System.out.println("Refuse par le serveur : " + e.getMessage());
        }
    }

    /** Affiche l'état des serres et renvoie l'identifiant de la première, ou null s'il n'y en a pas. */
    private static String consulter(ServiceSerres service, String jeton) throws RemoteException {
        List<FicheSerre> serres = service.listerSerres(jeton, null, null, null);
        System.out.println("\n--- Serres ---");
        serres.forEach(System.out::println);
        System.out.println("\n--- Alertes ouvertes ---");
        for (Alerte alerte : service.listerAlertes(jeton, null, true)) {
            System.out.println(alerte);
        }
        if (serres.isEmpty()) {
            System.out.println("Aucune serre : lancer d'abord un agent.");
            return null;
        }
        String serreId = serres.get(0).getId();
        Statistiques stats = service.calculerStatistiques(jeton, serreId, null, null);
        System.out.println("\n--- Statistiques de " + serreId + " : " + stats.getNombreMesures() + " mesures ---");
        stats.getCapteurs().forEach((capteur, valeurs) -> System.out.println(capteur + " : " + valeurs));
        return serreId;
    }

    private static void demontrerConcurrence(ServiceSerres service, String jeton, String serreId)
            throws RemoteException, InterruptedException {
        System.out.println("\n--- Deux responsables, une seule equipe ---");
        List<String> equipes = service.listerEquipesLibres(jeton);
        if (equipes.isEmpty()) {
            System.out.println("Aucune equipe libre.");
            return;
        }
        int premiere = service.creerIntervention(jeton, serreId, "Demonstration RMI 1").getNumero();
        int deuxieme = service.creerIntervention(jeton, serreId, "Demonstration RMI 2").getNumero();
        Thread a = new Thread(() -> affecter(service, jeton, premiere, equipes.get(0)), "responsable A");
        Thread b = new Thread(() -> affecter(service, jeton, deuxieme, equipes.get(0)), "responsable B");
        a.start();
        b.start();
        a.join();
        b.join();

        System.out.println("\n--- L'equipe termine, puis fait l'autre intervention ---");
        for (Intervention i : service.listerInterventions(jeton, serreId, null)) {
            if ((i.getNumero() == premiere || i.getNumero() == deuxieme) && i.getEquipe() != null) {
                terminer(service, jeton, i.getNumero());
                int autre = i.getNumero() == premiere ? deuxieme : premiere;
                affecter(service, jeton, autre, equipes.get(0));
                terminer(service, jeton, autre);
            }
        }
    }

    private static void affecter(ServiceSerres service, String jeton, int numero, String equipe) {
        String qui = Thread.currentThread().getName();
        try {
            System.out.println("[" + qui + "] accepte : " + service.affecterIntervention(jeton, numero, equipe));
        } catch (RemoteException | IllegalStateException e) {
            System.out.println("[" + qui + "] refuse : " + e.getMessage());
        }
    }

    private static void terminer(ServiceSerres service, String jeton, int numero) throws RemoteException {
        service.prendreEnCharge(jeton, numero);
        System.out.println(service.cloturerIntervention(jeton, numero));
    }
}
